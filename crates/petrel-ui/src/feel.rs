// SPDX-License-Identifier: GPL-3.0-or-later
//! The motor and the camera's light. Both may be missing, or come later when their drivers are loaded.
//! They are looked for and used on a thread of their own, so that a frame never waits for them.

use std::sync::mpsc::{Receiver, RecvTimeoutError, Sender, channel};
use std::thread::{self, JoinHandle};
use std::time::{Duration, Instant};

use petrel_haptics::Haptics;
use petrel_shell::Feel;
use petrel_torch::Torch;

enum Task {
    Feel(Feel),
    /// On or off, and the number of this wish.
    Light(bool, u64),
}

/// What was found.
#[derive(Debug, PartialEq, Eq)]
pub enum Found {
    Motor,
    Light,
    /// Switching failed, and this is how the light is now.
    Lit(bool),
}

/// Something that was found. After a failure also which wish it was.
type Answer = (Found, Option<u64>);

/// How long a driver may take to finish when this ends. The motor is still after some milliseconds,
/// and the light takes even less.
const PATIENCE: Duration = Duration::from_secs(1);

pub struct Hardware {
    /// None only while it is dropped.
    tasks: Option<Sender<Task>>,
    found: Receiver<Answer>,
    /// How often the light was wished for.
    wishes: u64,
    thread: Option<JoinHandle<()>>,
}

impl Hardware {
    pub fn new() -> Self {
        let (tasks, todo) = channel();
        let (tell, found) = channel();
        Self {
            tasks: Some(tasks),
            found,
            wishes: 0,
            thread: Some(thread::spawn(move || work(&todo, &tell))),
        }
    }

    pub fn found(&self) -> impl Iterator<Item = Found> {
        // A failure that the user has answered with another wish already is none any more.
        let newest = |answer: &Answer| answer.1.is_none_or(|wish| wish == self.wishes);
        self.found.try_iter().filter(newest).map(|answer| answer.0)
    }

    pub fn feel(&self, feel: Feel) {
        self.send(Task::Feel(feel));
    }

    pub fn light(&mut self, on: bool) {
        self.wishes += 1;
        self.send(Task::Light(on, self.wishes));
    }

    fn send(&self, task: Task) {
        // If the thread is gone, the interface goes on without it.
        if let Some(tasks) = &self.tasks {
            let _ = tasks.send(task);
        }
    }
}

impl Drop for Hardware {
    /// Waits, so that the light is off and the motor stands still afterwards. But not for a driver
    /// that hangs: the phone could not even be switched off then.
    fn drop(&mut self) {
        self.tasks = None;
        let end = Instant::now() + PATIENCE;
        while self
            .thread
            .as_ref()
            .is_some_and(|thread| !thread.is_finished())
        {
            if Instant::now() >= end {
                return println!("the motor or the light does not answer");
            }
            thread::sleep(Duration::from_millis(2));
        }
    }
}

fn work(todo: &Receiver<Task>, tell: &Sender<Answer>) {
    let (mut motor, mut light): (Option<Haptics>, Option<Torch>) = (None, None);
    // Drivers may come a little later, but looking for them wakes the phone up.
    let start = Instant::now();
    loop {
        let looks = start.elapsed() < Duration::from_secs(60);
        if motor.is_none() && looks {
            motor = Haptics::open().ok();
            if motor.is_some() && tell.send((Found::Motor, None)).is_err() {
                return;
            }
        }
        if light.is_none() && looks {
            light = Torch::open().ok();
            if light.is_some() && tell.send((Found::Light, None)).is_err() {
                return;
            }
        }
        match todo.recv_timeout(Duration::from_secs(if looks { 5 } else { 3600 })) {
            Ok(Task::Feel(feel)) => {
                if let Some(motor) = &motor {
                    match feel {
                        Feel::Tick => motor.tap(),
                        Feel::Click => motor.click(),
                        Feel::Heavy => motor.heavy(),
                    }
                    if let Some(error) = motor.take_error() {
                        println!("the motor: {error}");
                    }
                }
            }
            Ok(Task::Light(on, wish)) => {
                let Some(light) = &mut light else { continue };
                let tried = light.set(on).or_else(|_| light.set(on));
                if let Err(error) = tried {
                    println!("the light: {error}");
                    if tell.send((Found::Lit(light.is_on()), Some(wish))).is_err() {
                        return;
                    }
                }
            }
            Err(RecvTimeoutError::Timeout) => {}
            Err(RecvTimeoutError::Disconnected) => return,
        }
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    /// With a thread that only does this.
    fn with(work: impl FnOnce(Receiver<Task>, Sender<Answer>) + Send + 'static) -> Hardware {
        let (tasks, todo) = channel();
        let (tell, found) = channel();
        Hardware {
            tasks: Some(tasks),
            found,
            wishes: 0,
            thread: Some(thread::spawn(move || work(todo, tell))),
        }
    }

    #[test]
    fn a_driver_that_hangs_holds_nothing_up() {
        let (end, hangs) = channel::<()>();
        let hardware = with(move |_, _| {
            let _ = hangs.recv();
        });
        let start = Instant::now();
        drop(hardware);
        assert!((PATIENCE..PATIENCE * 5).contains(&start.elapsed()));
        drop(end);
    }

    #[test]
    fn what_is_still_to_do_is_done_first() {
        let (done, seen) = channel();
        let hardware = with(move |todo, _| {
            for task in todo {
                thread::sleep(Duration::from_millis(5));
                let _ = done.send(matches!(task, Task::Feel(_)));
            }
        });
        hardware.feel(Feel::Tick);
        hardware.feel(Feel::Tick);
        drop(hardware);
        assert_eq!(seen.try_iter().count(), 2);
    }

    #[test]
    fn an_old_failure_does_not_answer_a_new_wish() {
        // Only the first wish fails.
        let mut hardware = with(|todo, tell| {
            let _ = tell.send((Found::Light, None));
            for task in todo {
                if let Task::Light(on, wish @ 1) = task {
                    let _ = tell.send((Found::Lit(!on), Some(wish)));
                }
            }
        });
        hardware.light(false);
        hardware.light(true);
        hardware.light(false);
        // Nothing more to do: now all answers are there.
        hardware.tasks = None;
        hardware.thread.take().unwrap().join().unwrap();
        assert_eq!(hardware.found().collect::<Vec<_>>(), [Found::Light]);
    }

    #[test]
    fn a_failure_of_the_newest_wish_is_told() {
        let mut hardware = with(|todo, tell| {
            for task in todo {
                if let Task::Light(on, wish) = task {
                    let _ = tell.send((Found::Lit(!on), Some(wish)));
                }
            }
        });
        hardware.light(true);
        hardware.light(false);
        hardware.tasks = None;
        hardware.thread.take().unwrap().join().unwrap();
        assert_eq!(hardware.found().collect::<Vec<_>>(), [Found::Lit(true)]);
    }
}
