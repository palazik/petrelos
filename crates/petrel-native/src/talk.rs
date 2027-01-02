// SPDX-License-Identifier: GPL-3.0-or-later
//! Each Java thread that calls into a library has a thread here, its partner, on which that code runs.
//! While it does, it asks the machine for everything that has to do with Java, and waits for the
//! answer. So the machine never runs code that it does not know on a stack of its own.

use std::cell::{Cell, RefCell};
use std::collections::{HashMap, HashSet};
use std::sync::atomic::{AtomicBool, AtomicU64, Ordering};
use std::sync::{Arc, Condvar, Mutex, MutexGuard, OnceLock};
use std::time::{Duration, Instant};

use petrel_dex::{Answer, Ask, Bridge, Reply, Start};

/// How often a waiting thread looks before it goes to sleep. An answer mostly comes within a
/// microsecond, and waking a thread takes longer than that.
const LOOKS: u32 = 3000;
/// Like that of an app's first thread on Android, and like that of its others.
const FIRST_STACK: usize = 8 << 20;
const STACK: usize = 1 << 20;

pub fn lock<T>(what: &Mutex<T>) -> MutexGuard<'_, T> {
    what.lock().unwrap_or_else(|broken| broken.into_inner())
}

/// A place for one thing that one thread leaves for another.
struct Slot<T> {
    full: AtomicBool,
    thing: Mutex<Option<T>>,
    left: Condvar,
}

impl<T> Slot<T> {
    const fn new() -> Self {
        Self {
            full: AtomicBool::new(false),
            thing: Mutex::new(None),
            left: Condvar::new(),
        }
    }

    fn leave(&self, thing: T) {
        *lock(&self.thing) = Some(thing);
        self.full.store(true, Ordering::SeqCst);
        self.left.notify_one();
    }

    fn look(&self) -> bool {
        for _ in 0..LOOKS {
            if self.full.load(Ordering::Acquire) {
                return true;
            }
            std::hint::spin_loop();
        }
        false
    }

    /// Waits for it, at most this long.
    fn take_within(&self, time: Duration) -> Option<T> {
        self.look();
        let mut thing = lock(&self.thing);
        if thing.is_none() && !time.is_zero() {
            let waited = self
                .left
                .wait_timeout_while(thing, time, |thing| thing.is_none());
            thing = waited.unwrap_or_else(|broken| broken.into_inner()).0;
        }
        let out = thing.take();
        if out.is_some() {
            self.full.store(false, Ordering::Release);
        }
        out
    }

    fn take(&self) -> T {
        self.look();
        let mut thing = lock(&self.thing);
        loop {
            if let Some(out) = thing.take() {
                self.full.store(false, Ordering::Release);
                return out;
            }
            thing = self
                .left
                .wait(thing)
                .unwrap_or_else(|broken| broken.into_inner());
        }
    }
}

enum Word {
    Start(Start),
    Reply(Reply),
    End,
}

/// What a Java thread and its partner talk over.
pub struct Line {
    asks: Slot<Ask>,
    /// The machine has looked and found nothing, and does not look again before it is woken.
    missed: AtomicBool,
    words: Slot<Word>,
}

thread_local! {
    static LINE: Cell<Option<&'static Line>> = const { Cell::new(None) };
    /// This thread has only asked for something of ours, and does not know that it can talk to Java.
    static QUIET: Cell<bool> = const { Cell::new(false) };
    static LEAVES: RefCell<Option<Leaves>> = const { RefCell::new(None) };
}

/// Says goodbye when a thread ends that a library has made.
struct Leaves;
impl Drop for Leaves {
    fn drop(&mut self) {
        detach();
    }
}

impl Line {
    fn new() -> &'static Self {
        // A thread may still hold on to it when everybody else has forgotten it.
        Box::leak(Box::new(Self {
            asks: Slot::new(),
            missed: AtomicBool::new(false),
            words: Slot::new(),
        }))
    }

    fn say(&self, ask: Ask) {
        self.asks.leave(ask);
        if self.missed.swap(false, Ordering::SeqCst) {
            wake();
        }
    }

    /// Asks for something, and runs other functions of libraries meanwhile if Java calls them.
    fn ask(&self, ask: Ask) -> Reply {
        self.say(ask);
        loop {
            match self.words.take() {
                Word::Reply(reply) => return reply,
                Word::Start(start) => {
                    let result = run(start);
                    self.say(Ask::Done(result));
                }
                // The Java thread is gone, and with it everybody who could answer.
                Word::End => rest(),
            }
        }
    }
}

fn rest() -> ! {
    loop {
        std::thread::park();
    }
}

fn run(start: Start) -> u64 {
    let env = crate::jni::env();
    // SAFETY: the code is that of a library of the app, which says itself what its functions take.
    unsafe {
        match start {
            Start::Plain(code) => crate::call::call(code, &[], b"V"),
            Start::Load(code) => crate::call::call(code, &[crate::jni::machine(), 0], b"LLI"),
            Start::Method { code, args, kinds } => {
                let mut all = vec![env];
                all.extend(args);
                crate::call::call(code, &all, &[b"L", &kinds[..]].concat())
            }
        }
    }
}

/// Whether the thread that asks may talk to Java.
pub fn attached() -> bool {
    LINE.get().is_some() && !QUIET.get()
}

/// What a library wants to know, on the thread that it runs on.
pub fn ask(ask: Ask) -> Reply {
    let line = LINE.get().unwrap_or_else(|| {
        QUIET.set(true);
        join("native")
    });
    line.ask(ask)
}

/// Ends the app, because a library cannot go on.
pub fn give_up(why: &str) -> ! {
    if let Some(line) = LINE.get() {
        line.say(Ask::Fatal(why.to_owned()));
    } else {
        *lock(&shared().last) = Some(why.to_owned());
        wake();
    }
    rest()
}

/// Tells whoever runs the app that there is news.
fn wake() {
    if let Some(wake) = shared().wake.get() {
        wake();
    }
}

/// What all threads share.
#[derive(Default)]
struct Shared {
    /// Threads that want to talk to Java and have no Java thread yet.
    guests: Mutex<Vec<(u64, String, &'static Line)>>,
    /// Why a thread that is not attached has given up.
    last: Mutex<Option<String>>,
    /// What such threads have to say.
    said: Mutex<Vec<(u8, String, String)>>,
    count: AtomicU64,
    wake: OnceLock<Box<dyn Fn() + Send + Sync>>,
}

fn shared() -> &'static Shared {
    static SHARED: OnceLock<Shared> = OnceLock::new();
    SHARED.get_or_init(Shared::default)
}

/// A line for the log, from any thread.
pub fn say(level: u8, tag: &str, text: &str) {
    if LINE.get().is_some() {
        ask(Ask::Log(level, tag.to_owned(), text.to_owned()));
    } else {
        let mut said = lock(&shared().said);
        if said.len() < 1000 {
            said.push((level, tag.to_owned(), text.to_owned()));
        }
    }
}

/// Lets a thread of a library talk to Java. True if it could not before.
pub fn attach(name: &str) -> bool {
    if attached() {
        return false;
    }
    if !QUIET.replace(false) {
        join(name);
    }
    true
}

fn join(name: &str) -> &'static Line {
    let (shared, line) = (shared(), Line::new());
    LINE.set(Some(line));
    LEAVES.with_borrow_mut(|leaves| *leaves = Some(Leaves));
    // The numbers of the machine's own threads count from the other end.
    let number = u64::MAX / 2 - shared.count.fetch_add(1, Ordering::Relaxed);
    lock(&shared.guests).push((number, name.to_owned(), line));
    wake();
    // From here on there is somebody to talk to: the Java thread starts to listen.
    line
}

pub fn detach() {
    QUIET.set(false);
    if let Some(line) = LINE.take() {
        line.say(Ask::Gone);
    }
}

/// The libraries of an app, and the threads that run them.
pub struct Native {
    libraries: Arc<crate::Libraries>,
    lines: HashMap<u64, &'static Line>,
    /// The libraries whose `JNI_OnLoad` has been asked for.
    entered: HashSet<String>,
}

impl Native {
    pub(crate) fn new(libraries: Arc<crate::Libraries>) -> Self {
        Self {
            libraries,
            lines: HashMap::new(),
            entered: HashSet::new(),
        }
    }

    /// Who is told that an app wants its next tick now: nobody has to look for it then.
    pub fn wake_with(&self, wake: Box<dyn Fn() + Send + Sync>) {
        let _ = shared().wake.set(wake);
    }

    /// What is missing in Android's own libraries, by the library that wants it.
    pub fn missing(&self) -> Vec<(String, Vec<String>)> {
        self.libraries.missing()
    }

    fn line(&mut self, thread: u64) -> Option<&'static Line> {
        if let Some(line) = self.lines.get(&thread) {
            return Some(line);
        }
        let line = Line::new();
        let size = if self.lines.is_empty() {
            FIRST_STACK
        } else {
            STACK
        };
        let partner = move || {
            crate::tls::keep_apart();
            LINE.set(Some(line));
            loop {
                match line.words.take() {
                    Word::Start(start) => {
                        let result = run(start);
                        line.say(Ask::Done(result));
                    }
                    Word::Reply(_) => {}
                    Word::End => break,
                }
            }
        };
        let name = format!("native-{thread}");
        let thread_made = std::thread::Builder::new().name(name).stack_size(size);
        thread_made.spawn(partner).ok()?;
        self.lines.insert(thread, line);
        Some(line)
    }
}

impl Bridge for Native {
    fn load(&mut self, name: &str) -> Result<Option<u64>, String> {
        let libraries = &self.libraries;
        if let Some(why) = libraries.broken(name) {
            return Err(format!("dlopen failed: \"{name}\": {why}"));
        }
        if crate::SYSTEM.contains(&name) {
            return Ok(None);
        }
        if libraries.number(name).is_none() {
            return Err(format!("dlopen failed: library \"{name}\" not found"));
        }
        if !self.entered.insert(name.to_owned()) {
            return Ok(None);
        }
        let entry = libraries.with(name, |library| library.find("JNI_OnLoad"));
        Ok(Some(entry.flatten().unwrap_or_default() as u64))
    }

    fn first(&mut self, name: &str) -> Vec<u64> {
        self.libraries.first(name)
    }

    fn find(&mut self, symbol: &str) -> Option<u64> {
        self.libraries.find_begun(symbol).map(|at| at as u64)
    }

    fn start(&mut self, thread: u64, start: Start) {
        match self.line(thread) {
            Some(line) => line.words.leave(Word::Start(start)),
            None => *lock(&shared().last) = Some("there is no room for another thread".into()),
        }
    }

    fn ask(&mut self, thread: u64, wait: Duration) -> Option<Ask> {
        let end = Instant::now() + wait;
        loop {
            if let Some(why) = lock(&shared().last).take() {
                return Some(Ask::Fatal(why));
            }
            let said = std::mem::take(&mut *lock(&shared().said));
            if let Some((level, tag, text)) = said.first().cloned() {
                // The rest is said the next time. Nobody waits for an answer to these.
                lock(&shared().said).splice(0..0, said.into_iter().skip(1));
                return Some(Ask::Said(level, tag, text));
            }
            let line = self.lines.get(&thread)?;
            let left = end.saturating_duration_since(Instant::now());
            let found = line.asks.take_within(left);
            if found.is_some() {
                line.missed.store(false, Ordering::SeqCst);
                return found;
            }
            if left.is_zero() {
                // It may say something just now: then there is a last look.
                line.missed.store(true, Ordering::SeqCst);
                return line.asks.take_within(Duration::ZERO);
            }
        }
    }

    fn ready(&self, thread: u64) -> bool {
        let line = self.lines.get(&thread);
        line.is_some_and(|line| line.asks.full.load(Ordering::SeqCst))
            || lock(&shared().last).is_some()
    }

    fn wakes(&self) -> bool {
        shared().wake.get().is_some()
    }

    fn reply(&mut self, thread: u64, reply: Reply) {
        if let Some(line) = self.lines.get(&thread) {
            line.words.leave(Word::Reply(reply));
        }
    }

    fn end(&mut self, thread: u64) {
        if let Some(line) = self.lines.remove(&thread) {
            line.words.leave(Word::End);
        }
    }

    fn guests(&mut self) -> Vec<(u64, String)> {
        let guests = std::mem::take(&mut *lock(&shared().guests));
        let take = |(number, name, line)| {
            self.lines.insert(number, line);
            (number, name)
        };
        guests.into_iter().map(take).collect()
    }

    fn peek(&mut self, address: u64, out: &mut [u8]) {
        let from = std::ptr::with_exposed_provenance::<u8>(address as usize);
        // SAFETY: a library has given this memory to Java as a buffer, whose size was checked. That
        // it is really there is the promise that JNI asks for.
        unsafe { std::ptr::copy(from, out.as_mut_ptr(), out.len()) };
    }

    fn poke(&mut self, address: u64, bytes: &[u8]) {
        let to = std::ptr::with_exposed_provenance_mut::<u8>(address as usize);
        // SAFETY: as above.
        unsafe { std::ptr::copy(bytes.as_ptr(), to, bytes.len()) };
    }
}

/// The value of an answer, or 0.
pub fn value(reply: &Reply) -> u64 {
    match reply.answer {
        Answer::Value(value) => value,
        _ => 0,
    }
}
