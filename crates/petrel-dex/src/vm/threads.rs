// SPDX-License-Identifier: GPL-3.0-or-later
//! Java threads. They take turns on one real thread.
use super::*;
use run::Ended;

/// No app may have more threads than this.
const MOST: usize = 64;
/// How long a turn is, in instructions.
const TURN: i64 = 50_000;
/// How many instructions threads may run in the background before the host gets its turn: about 3 ms.
/// A frame waits for that long at most.
const BEHIND: u64 = 600_000;
/// An app that runs for longer than this at once is waiting for a clock that stands still.
const PATIENCE: u64 = 20_000_000;

#[derive(Clone, Copy, Debug, PartialEq)]
pub(super) enum State {
    Ready,
    /// Sleeps until a time.
    Until(i64),
    /// Rests until a time, or until somebody says that it may go on.
    Park(i64),
    /// Waits for news about an object that it held this often.
    Wait(u32, i64, u32),
    /// Wants an object back after waiting for it.
    Regain(u32, u32),
    /// Waits until an object is free.
    Free(u32),
    /// Waits for its partner in a library.
    Native,
}

impl State {
    pub fn waits_for(&self) -> Option<i64> {
        match *self {
            Self::Wait(id, ..) | Self::Regain(id, _) | Self::Free(id) => Some(i64::from(id)),
            _ => None,
        }
    }
}

pub(super) struct Thread {
    /// Its `java.lang.Thread`.
    pub object: i64,
    pub frames: Vec<Frame>,
    pub stack: Vec<i64>,
    /// How much of the stack is in use.
    pub top: usize,
    pub state: State,
    pub result: i64,
    /// It may go on once without resting.
    pub permit: bool,
    pub interrupted: bool,
}

impl Vm {
    /// The time in milliseconds since the host began to count.
    pub(super) fn clock(&self) -> i64 {
        self.now + self.spent.saturating_sub(PATIENCE) as i64 / 400_000
    }

    /// Starts a thread that runs a method of an object.
    pub(super) fn spawn(&mut self, object: i64, method: u32, args: &[i64]) -> Out<usize> {
        let spot = match self.threads.iter().position(Option::is_none) {
            Some(spot) => spot,
            None if self.threads.len() < MOST => {
                self.threads.push(None);
                self.threads.len() - 1
            }
            None => return raise("java/lang/OutOfMemoryError", "too many threads"),
        };
        let running = std::mem::take(&mut self.frames);
        let mut stack = vec![];
        let entered = self.enter_method(method, args, &mut stack, 0, 0);
        let frames = std::mem::replace(&mut self.frames, running);
        entered?;
        self.threads[spot] = Some(Thread {
            object,
            frames,
            top: stack.len(),
            stack,
            state: State::Ready,
            result: 0,
            permit: false,
            interrupted: false,
        });
        Ok(spot)
    }

    /// Whether a thread can run now. One that waited for an object takes it here.
    fn wakes(&mut self, i: usize) -> bool {
        let Some(thread) = &self.threads[i] else {
            return false;
        };
        let now = self.clock();
        let free = |id: u32| self.locks.get(&id).is_none_or(|l| l.0 as usize == i);
        let state = match thread.state {
            State::Ready => return true,
            State::Until(at) if now >= at => State::Ready,
            // The first thread only does what is due when the host says that it may.
            State::Park(at) if now >= at && (i > 0 || self.ticking) => State::Ready,
            State::Wait(id, at, count) if now >= at => State::Regain(id, count),
            State::Free(id) if free(id) => State::Ready,
            State::Native if self.jni.ready(i) => State::Ready,
            state => state,
        };
        let state = match state {
            State::Regain(id, count) if free(id) => {
                self.locks.insert(id, (i as u32, count));
                State::Ready
            }
            state => state,
        };
        if let Some(thread) = &mut self.threads[i] {
            thread.state = state;
        }
        state == State::Ready
    }

    /// Lets all threads run until they rest. True if some have more to do.
    pub(super) fn pump(&mut self, ticking: bool) -> Result<bool, Error> {
        self.ticking = ticking;
        self.welcome().map_err(|stop| self.describe(stop))?;
        self.spent = 0;
        let mut behind = 0;
        let mut next = 0;
        loop {
            let count = self.threads.len();
            let Some(i) = (0..count)
                .map(|k| (next + k) % count)
                .find(|&i| self.wakes(i))
            else {
                // Others may have come meanwhile.
                if self.welcome().map_err(|stop| self.describe(stop))? {
                    continue;
                }
                return Ok(false);
            };
            next = i + 1;
            let main = i == 0;
            if !main && behind >= BEHIND {
                // The first thread may still have something to do.
                if self.wakes(0) {
                    next = 0;
                    continue;
                }
                return Ok(true);
            }
            self.current = i;
            let before = self.spent;
            let long = main && self.places.is_none();
            let ended = self.run(if long { 20 * TURN } else { TURN });
            self.look(i);
            let thread = self.threads[i].as_mut().ok_or(BAD)?;
            match ended {
                Ok(Ended::Turn) => thread.state = State::Ready,
                Ok(Ended::Rests(state)) => {
                    let permit = matches!(state, State::Park(_)) && thread.permit;
                    thread.state = if permit { State::Ready } else { state };
                    thread.permit &= !permit;
                }
                Ok(Ended::Over) => self.end(i),
                Err(stop) => {
                    let text = self.describe(stop);
                    return Err(text + &self.trail(i));
                }
            }
            if main && self.threads[0].is_none() {
                return Err("its main thread ended".into());
            }
            if main {
                if self.spent - behind > self.budget {
                    return Err("step limit".to_owned() + &self.trail(i));
                }
            } else {
                behind += self.spent - before;
            }
        }
    }

    fn look(&mut self, i: usize) {
        if let (Some(places), Some(thread)) = (&mut self.places, &self.threads[i]) {
            let path = thread.frames.iter().rev().take(40);
            *places.entry(path.map(|f| f.method).collect()).or_default() += 1;
        }
    }

    /// Where a thread is, for the lists of problems.
    fn trail(&self, i: usize) -> String {
        let frames = self.threads.get(i).into_iter().flatten();
        let places = frames.flat_map(|t| t.frames.iter().rev().take(24));
        let mut out = String::new();
        for frame in places {
            let method = &self.methods[frame.method as usize];
            let class = class::plain(&self.classes[method.class as usize].name);
            out += &format!("\n\tat {class}.{}", method.name);
        }
        out
    }

    fn end(&mut self, i: usize) {
        self.threads[i] = None;
        self.jni.end(i);
        self.locks.retain(|_, lock| lock.0 as usize != i);
    }

    /// Whether a thread in the background has something to do now.
    pub(super) fn works(&self) -> bool {
        self.threads
            .iter()
            .skip(1)
            .flatten()
            .any(|t| match t.state {
                State::Ready => true,
                State::Until(at) | State::Park(at) | State::Wait(_, at, _) => at <= self.now,
                State::Regain(id, _) | State::Free(id) => !self.locks.contains_key(&id),
                State::Native => false,
            })
    }

    /// When something wants to run again, if ever.
    pub(super) fn next_time(&self) -> Option<i64> {
        let all = self.threads.iter().enumerate();
        let all = all.filter_map(|(i, t)| Some((i, t.as_ref()?)));
        let times = all.filter_map(|(i, t)| match t.state {
            State::Ready => Some(0),
            State::Until(at) | State::Park(at) | State::Wait(_, at, _) => Some(at),
            State::Regain(id, _) | State::Free(id) => (!self.locks.contains_key(&id)).then_some(0),
            State::Native if self.jni.ready(i) => Some(0),
            State::Native => (!self.jni.wakes()).then_some(self.now + 1),
        });
        times.min().filter(|&at| at < i64::MAX)
    }

    /// Lets a thread go on that rests, or that is about to.
    pub(super) fn unpark(&mut self, i: usize) {
        if let Some(Some(thread)) = self.threads.get_mut(i) {
            if matches!(thread.state, State::Park(_)) {
                thread.state = State::Ready;
            } else {
                thread.permit = true;
            }
        }
    }

    /// Wakes a thread from whatever it waits for. It is told when it asks.
    pub(super) fn interrupt(&mut self, i: usize) {
        if let Some(Some(thread)) = self.threads.get_mut(i) {
            thread.interrupted = true;
            thread.state = match thread.state {
                State::Until(_) | State::Park(_) => State::Ready,
                State::Wait(id, _, count) => State::Regain(id, count),
                state => state,
            };
        }
    }

    pub(super) fn enter(&mut self, id: i64) -> Out<()> {
        self.obj(id)?;
        if self.locks.len() > 1 << 16 {
            return Err("monitor limit".into());
        }
        let me = self.current as u32;
        let lock = self.locks.entry(id as u32).or_insert((me, 0));
        if lock.0 != me {
            return Err(Stop::Again(State::Free(id as u32)));
        }
        lock.1 = lock.1.saturating_add(1);
        Ok(())
    }

    pub(super) fn leave(&mut self, id: i64) -> Out<()> {
        let me = self.current as u32;
        match self.locks.get_mut(&(id as u32)) {
            Some(lock) if lock.0 == me => {
                lock.1 -= 1;
                if lock.1 == 0 {
                    self.locks.remove(&(id as u32));
                }
                Ok(())
            }
            _ => raise("java/lang/IllegalMonitorStateException", String::new()),
        }
    }

    /// Gives an object free and rests until there is news about it.
    pub(super) fn wait(&mut self, id: i64, millis: i64) -> Out {
        let me = self.current as u32;
        let count = match self.locks.get(&(id as u32)) {
            Some(lock) if lock.0 == me => lock.1,
            _ => return raise("java/lang/IllegalMonitorStateException", String::new()),
        };
        self.locks.remove(&(id as u32));
        let until = if millis <= 0 {
            i64::MAX
        } else {
            self.clock().saturating_add(millis)
        };
        Err(Stop::Wait(State::Wait(id as u32, until, count)))
    }

    pub(super) fn notify(&mut self, id: i64, all: bool) -> Out {
        for thread in self.threads.iter_mut().flatten() {
            if let State::Wait(object, _, count) = thread.state
                && i64::from(object) == id
            {
                thread.state = State::Regain(object, count);
                if !all {
                    break;
                }
            }
        }
        Ok(0)
    }
}
