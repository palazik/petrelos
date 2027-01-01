// SPDX-License-Identifier: GPL-3.0-or-later
//! Starts what the image brings, so that PetrelOS needs no PC: first drivers, then programs, which
//! are started again when they end.
//!
//! `/petrel/start` has one step in each line, and `#` begins a comment:
//!
//!   modules GROUP             load a group of drivers
//!   program NAME ARGUMENTS    keep a program from /petrel/system running
//!   extra GROUP               load drivers that no program needs, once the programs run
//!
//! A step that fails ends it: programs may rely on every step before them. Only an extra may fail.

use std::fs;
use std::io::{self, BufRead, BufReader};
use std::os::unix::fs::PermissionsExt;
use std::path::Path;
use std::process::{Command, Stdio};
use std::sync::atomic::{AtomicBool, Ordering};
use std::sync::{Condvar, Mutex, MutexGuard, PoisonError};
use std::thread;
use std::time::{Duration, Instant};

use rustix::process::{Pid, Signal, kill_process};

use crate::interface::{self, Watch};
use crate::log::log;
use crate::{gpu, modules, wifi};

const STEPS: &str = "/petrel/start";
const SYSTEM: &str = "/petrel/system";
/// Where programs run and drivers find their firmware. New versions from a PC go there too.
pub const PLACE: &str = "/run/dev";
/// A program that fails this often within `WINDOW` is not started again.
const FAILURES: usize = 5;
const WINDOW: Duration = Duration::from_secs(60);
/// A program that ran for this long has worked. One that hangs takes too long to fail `FAILURES` times
/// within `WINDOW`, so what counts there is how often it hung without having worked in between.
const STEADY: Duration = Duration::from_secs(120);

struct Program {
    name: String,
    arguments: Vec<String>,
    process: Option<u32>,
    /// When it may start again.
    after: Instant,
    failures: Vec<Instant>,
    /// When its last process started.
    started: Instant,
    /// That process was stopped because it hung.
    hung: bool,
    /// How often that happened in a row.
    hangs: usize,
    given_up: bool,
}

struct State {
    programs: Vec<Program>,
    /// Processes that ended and belong to no program, the newest last. A program can end before it
    /// is known which process it is.
    strays: Vec<(u32, bool)>,
}

/// Only held for moments, and never while something is started: the main thread needs it too.
static STATE: Mutex<State> = Mutex::new(State {
    programs: Vec::new(),
    strays: Vec::new(),
});

/// A program has ended.
static ENDED: Condvar = Condvar::new();

/// How often it looks whether the interface still gives signs, if nothing happens.
const LOOK: Duration = Duration::from_secs(2);

/// The interface cannot be started, or not any more.
static GIVEN_UP: AtomicBool = AtomicBool::new(false);

fn state() -> MutexGuard<'static, State> {
    STATE.lock().unwrap_or_else(PoisonError::into_inner)
}

pub fn given_up() -> bool {
    GIVEN_UP.load(Ordering::Relaxed)
}

#[derive(Debug, PartialEq, Eq)]
enum Step<'a> {
    Modules(&'a str),
    Program(&'a str, Vec<&'a str>),
    Extra(&'a str),
}

fn parse(text: &str) -> io::Result<Vec<Step<'_>>> {
    let lines = text
        .lines()
        .map(|line| line.split('#').next().unwrap_or(""));
    let steps = lines.map(|line| line.split_whitespace().collect::<Vec<_>>());
    steps
        .filter(|words| !words.is_empty())
        .map(|words| match words[..] {
            ["modules", group] => Ok(Step::Modules(group)),
            ["extra", group] => Ok(Step::Extra(group)),
            ["program", name, ref arguments @ ..] if !name.contains('/') => {
                Ok(Step::Program(name, arguments.to_vec()))
            }
            _ => Err(io::Error::other(format!("{STEPS}: {}", words.join(" ")))),
        })
        .collect()
}

/// Does all steps. An image without any is fine.
pub fn all() {
    let text = match fs::read_to_string(STEPS) {
        Ok(text) => text,
        Err(error) if error.kind() == io::ErrorKind::NotFound => return,
        Err(error) => return log!("{STEPS}: {error}"),
    };
    if let Err(error) = steps(&text) {
        log!("start: {error}");
        GIVEN_UP.store(true, Ordering::Relaxed);
    }
}

fn steps(text: &str) -> io::Result<()> {
    let steps = parse(text)?;
    move_files(Path::new(SYSTEM), Path::new(PLACE))?;
    fs::write("/sys/module/firmware_class/parameters/path", PLACE)?;
    let mut extras = Vec::new();
    for step in steps {
        match step {
            Step::Modules(group) => {
                modules::load_group(group)?;
                if group == "gpu" {
                    log!("{}", gpu::limit()?);
                }
            }
            Step::Extra(group) => extras.push(group.to_owned()),
            Step::Program(name, arguments) => state().programs.push(Program::new(name, arguments)),
        }
    }
    // On a thread of its own: starting a program can hang, and the main thread must not.
    let keeper = thread::Builder::new().name("programs".into()).spawn(|| {
        let mut watch = Watch::new();
        loop {
            if watch.is_silent(process_of(interface::PROGRAM)) {
                stop(interface::PROGRAM);
            }
            keep_running();
            wait();
        }
    });
    keeper?;
    let extras = move || {
        for group in extras {
            let mut result = modules::load_group(&group).map(drop);
            if result.is_ok() && group == "wifi" {
                result = wifi::start();
            }
            if let Err(error) = result {
                log!("extra {group}: {error}");
            }
        }
    };
    // Without them the phone still works.
    if let Err(error) = thread::Builder::new().name("extras".into()).spawn(extras) {
        log!("extras: {error}");
    }
    Ok(())
}

/// Both places are in memory, so each file is only there twice for a moment.
fn move_files(from: &Path, to: &Path) -> io::Result<()> {
    fs::create_dir_all(to)?;
    for entry in fs::read_dir(from)? {
        let entry = entry?;
        let new = to.join(entry.file_name());
        if entry.file_type()?.is_dir() {
            move_files(&entry.path(), &new)?;
            fs::remove_dir(entry.path())?;
            continue;
        }
        fs::copy(entry.path(), &new)?;
        fs::set_permissions(&new, fs::Permissions::from_mode(0o755))?;
        fs::remove_file(entry.path())?;
    }
    Ok(())
}

fn process_of(name: &str) -> Option<u32> {
    let state = state();
    let program = state.programs.iter().find(|program| program.name == name);
    program.and_then(|program| program.process)
}

/// Ends a program that hangs. As that is a failure, it is started again.
fn stop(name: &str) {
    log!("{name}: silent for too long, stopping it");
    if let Some(program) = signal(&mut state(), name, Signal::KILL) {
        program.hung = true;
    }
}

/// Holds the interface where it is, so that it switches nothing on any more while the phone restarts.
/// The last picture stays on the screen.
pub fn freeze_interface() {
    signal(&mut state(), interface::PROGRAM, Signal::STOP);
}

/// Returns the program if it runs.
fn signal<'a>(state: &'a mut State, name: &str, signal: Signal) -> Option<&'a mut Program> {
    let program = state.programs.iter_mut().find(|p| p.name == name)?;
    // The state is locked, so nobody can have been told yet that it ended.
    let process = Pid::from_raw(program.process?.cast_signed())?;
    if let Err(error) = kill_process(process, signal) {
        log!("{name}: {error}");
    }
    Some(program)
}

/// Until a program has to be started, but not for long.
fn wait() {
    // Not since the state was locked last: a program that ended in between is among these.
    let state = state();
    let now = Instant::now();
    let idle = state
        .programs
        .iter()
        .filter(|p| p.process.is_none() && !p.given_up);
    let next = idle.map(|p| p.after.saturating_duration_since(now)).min();
    let time = next.map_or(LOOK, |next| next.min(LOOK));
    drop(ENDED.wait_timeout(state, time));
}

/// Starts what does not run.
fn keep_running() {
    let now = Instant::now();
    let due =
        |program: &Program| program.process.is_none() && !program.given_up && now >= program.after;
    let due: Vec<_> = (state().programs.iter().enumerate())
        .filter(|(_, program)| due(program))
        .map(|(i, program)| (i, program.name.clone(), program.arguments.clone()))
        .collect();
    for (i, name, arguments) in due {
        let started = spawn(&name, &arguments);
        let mut state = state();
        match started {
            Ok(process) => {
                log!("{name}: started as process {process}");
                let over = state.strays.iter().position(|stray| stray.0 == process);
                let over = over.map(|at| state.strays.remove(at));
                let program = &mut state.programs[i];
                (program.started, program.hung) = (Instant::now(), false);
                match over {
                    Some((_, fine)) => program.ended(fine),
                    None => program.process = Some(process),
                }
            }
            Err(error) => {
                log!("{name}: {error}");
                state.programs[i].failed(Instant::now());
            }
        }
    }
}

/// Tells that a process ended, and whether it did so without a failure.
pub fn ended(process: u32, fine: bool) {
    let mut state = state();
    let program = (state.programs.iter_mut()).find(|p| p.process == Some(process));
    match program {
        Some(program) => {
            program.ended(fine);
            ENDED.notify_all();
        }
        None => {
            state.strays.insert(0, (process, fine));
            state.strays.truncate(16);
        }
    }
}

impl Program {
    fn new(name: &str, arguments: Vec<&str>) -> Self {
        Self {
            name: name.to_owned(),
            arguments: arguments.into_iter().map(str::to_owned).collect(),
            process: None,
            after: Instant::now(),
            failures: Vec::new(),
            started: Instant::now(),
            hung: false,
            hangs: 0,
            given_up: false,
        }
    }

    fn ended(&mut self, fine: bool) {
        self.ended_at(fine, Instant::now());
    }

    fn ended_at(&mut self, fine: bool, now: Instant) {
        self.process = None;
        if fine || now.duration_since(self.started) >= STEADY {
            self.hangs = 0;
        }
        self.hangs += usize::from(!fine && self.hung);
        if fine {
            // It made room for a new version.
            self.after = now + Duration::from_millis(100);
        } else {
            self.failed(now);
        }
    }

    fn failed(&mut self, now: Instant) {
        self.after = now + Duration::from_secs(1);
        self.failures.retain(|&at| now.duration_since(at) < WINDOW);
        self.failures.push(now);
        if self.failures.len() >= FAILURES || self.hangs >= FAILURES {
            log!("{}: failed {FAILURES} times, giving up", self.name);
            self.given_up = true;
            GIVEN_UP.store(true, Ordering::Relaxed);
        }
    }
}

/// What the program prints goes to the kernel log.
fn spawn(name: &str, arguments: &[String]) -> io::Result<u32> {
    let (reader, writer) = io::pipe()?;
    let child = Command::new(Path::new(PLACE).join(name))
        .args(arguments)
        .stdin(Stdio::null())
        .stdout(writer.try_clone()?)
        .stderr(writer)
        .spawn()?;
    let name = name.to_owned();
    let words = thread::Builder::new().spawn(move || {
        for line in BufReader::new(reader).lines().map_while(Result::ok) {
            log!("{name}: {line}");
        }
    });
    if let Err(error) = words {
        log!("a program's words are lost: {error}");
    }
    Ok(child.id())
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn reads_steps() {
        let text = "# first\nmodules display\n\nprogram ui a=1 b  # last\n";
        let steps = [
            Step::Modules("display"),
            Step::Program("ui", vec!["a=1", "b"]),
        ];
        assert_eq!(parse(text).unwrap(), steps);
        for wrong in ["modules", "modules a b", "program", "program ../x", "erase"] {
            assert!(parse(wrong).is_err(), "{wrong:?}");
        }
    }

    #[test]
    fn gives_up_only_after_failures_in_a_row() {
        let start = Instant::now();
        let mut program = Program::new("test", Vec::new());
        for minute in 0..10 {
            program.failed(start + WINDOW * minute);
        }
        assert!(!program.given_up);
        let later = start + WINDOW * 20;
        for second in 0..5 {
            assert!(!program.given_up);
            program.failed(later + Duration::from_secs(second));
        }
        assert!(program.given_up);
    }

    /// Starts it `start` seconds after the beginning, and ends it after `ran` seconds.
    fn run(program: &mut Program, start: u64, ran: u64, hung: bool, fine: bool) {
        let begin = program.after.max(Instant::now()) + Duration::from_secs(start);
        (program.started, program.hung) = (begin, hung);
        program.ended_at(fine, begin + Duration::from_secs(ran));
    }

    #[test]
    fn gives_up_when_it_only_ever_hangs() {
        // Some hang at the start and some a little later, and one just fails in between.
        let mut program = Program::new("test", Vec::new());
        for (ran, hung) in [(40, true), (25, true), (1, false), (60, true), (40, true)] {
            run(&mut program, 1, ran, hung, false);
            assert!(!program.given_up);
        }
        run(&mut program, 1, 40, true, false);
        assert!(program.given_up);
    }

    #[test]
    fn a_hang_now_and_then_is_no_reason_to_give_up() {
        let mut program = Program::new("test", Vec::new());
        for _ in 0..20 {
            for _ in 0..4 {
                run(&mut program, 1, 40, true, false);
            }
            // It works again, until it hangs, too, or makes room for a new version.
            run(&mut program, 1, 600, true, false);
            run(&mut program, 1, 5, false, true);
        }
        assert!(!program.given_up);
    }

    #[test]
    fn moves_files() {
        let work = std::env::temp_dir().join(format!("petrel-start-{}", std::process::id()));
        let (from, to) = (work.join("from"), work.join("to"));
        fs::create_dir_all(from.join("chip")).unwrap();
        fs::write(from.join("a"), "text").unwrap();
        fs::write(from.join("chip/firmware"), "code").unwrap();
        move_files(&from, &to).unwrap();
        assert_eq!(fs::read_to_string(to.join("a")).unwrap(), "text");
        assert_eq!(
            fs::read_to_string(to.join("chip/firmware")).unwrap(),
            "code"
        );
        assert_eq!(fs::read_dir(&from).unwrap().count(), 0);
        fs::remove_dir_all(&work).unwrap();
    }
}
