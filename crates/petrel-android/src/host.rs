// SPDX-License-Identifier: GPL-3.0-or-later
//! The shell's side: starts the processes, passes on what the shell says, and checks what comes back.

use std::collections::HashMap;
use std::io::{self, Read, Write};
use std::path::{Path, PathBuf};
use std::process::{Child, ChildStdout, Command, Stdio};
use std::sync::atomic::{AtomicBool, Ordering::Relaxed};
use std::sync::mpsc::{Receiver, Sender, channel};
use std::sync::{Arc, Condvar, Mutex, MutexGuard, PoisonError};
use std::thread;
use std::time::{Duration, Instant};

use petrel_shell::{
    ANDROID_SIZE, AndroidCommand, AndroidDraw, AndroidFile, AndroidFrame, AndroidInfo,
    AndroidLooks, AndroidNews, Phase, Shell, Stamp,
};
use rustix::event::{PollFd, PollFlags, Timespec, poll};
use rustix::fs::{CWD, Mode, OFlags, ResolveFlags, openat, openat2};

use crate::ASKED;
use crate::net::{Connect, Lines, NetAsk, Tell, read_ask, write_news};
use crate::wire::{MOST_IN, MOST_OUT, Message, Parts, draw, from, to};

/// Pixels in a point, on the phone.
const DENSITY: f32 = 1440.0 / 396.0;
/// How long an app may take to begin, and to answer.
const BEGINS: Duration = Duration::from_secs(40);
const ANSWERS: Duration = Duration::from_secs(10);
/// How long it may take to save when it shall end.
const ENDS: Duration = Duration::from_secs(2);
/// The most that all pictures of an app may take, in bytes.
const PICTURES: usize = 64 << 20;
const MOST_DRAWN: u32 = 6000;
const MOST_CLIPS: usize = 64;
/// How large a file may be that an app reads, in bytes, and how many one can have.
const DOCUMENT: u64 = 16 << 20;
const DOCUMENTS: usize = 1000;

fn lock<T>(mutex: &Mutex<T>) -> MutexGuard<'_, T> {
    mutex.lock().unwrap_or_else(PoisonError::into_inner)
}

/// What apps keep, by their package names. It is gone when the phone restarts, like all files.
#[derive(Default)]
struct Saved {
    bytes: HashMap<String, Vec<u8>>,
    /// The processes that may still save something: a package, and the process of it.
    writers: Vec<(String, Arc<State>)>,
}

impl Saved {
    fn writers<'a>(&'a self, package: &'a str) -> impl Iterator<Item = &'a State> {
        let same = self
            .writers
            .iter()
            .filter(move |writer| writer.0 == package);
        same.map(|writer| &*writer.1)
    }
}

struct Shared {
    /// What is new, and which process it comes from.
    news: Mutex<Vec<(u64, AndroidNews)>>,
    saved: Mutex<Saved>,
    /// The files that apps may use, by their package names.
    chosen: Mutex<HashMap<String, Vec<Chosen>>>,
    /// A process is not among the writers any more.
    written: Condvar,
    wake: Box<dyn Fn() + Send + Sync>,
    root: PathBuf,
    empty: PathBuf,
    program: PathBuf,
    /// Who makes connections, if anybody does.
    connect: Mutex<Option<Connect>>,
}

/// A file that the user has chosen for an app. Its number is its place among those of the app.
struct Chosen {
    path: PathBuf,
    writes: bool,
}

/// An app's process, as long as anybody is interested in it.
struct Running {
    number: u64,
    say: Sender<Message>,
    state: Arc<State>,
}

struct State {
    seen: AtomicBool,
    /// It was told to end, and nothing that it says matters any more, except for what it saves.
    ends: AtomicBool,
    /// It is uninstalled, or another process has gone on from what it saved. What it saves now does not
    /// matter either.
    gone: AtomicBool,
    /// Its connections, while the user lets it have any.
    lines: Mutex<Option<Box<dyn Lines>>>,
}

impl Running {
    fn say(&self, message: Message) {
        // If its thread is gone, the news say so.
        let _ = self.say.send(message);
    }
}

impl Drop for Running {
    fn drop(&mut self) {
        self.state.ends.store(true, Relaxed);
        lock(&self.state.lines).take();
        self.say(Message::new(to::QUIT));
    }
}

/// What an app is started for.
enum Aim {
    Look,
    Run {
        slot: usize,
        looks: AndroidLooks,
        /// A file that it shall open.
        opens: Option<Opens>,
    },
}

/// A file that the user opens with an app, or sends to it.
struct Opens {
    path: PathBuf,
    writes: bool,
    kind: String,
    sent: bool,
}

/// All Android apps.
pub struct Android {
    shared: Arc<Shared>,
    running: HashMap<usize, Running>,
    looks: Option<Running>,
    /// Files for apps that do not run yet.
    opens: HashMap<usize, Opens>,
    started: u64,
}

impl Android {
    /// `root` is the folder that the shell sees as "/", `empty` a folder without anything in it, and
    /// `program` one that calls `run_if_asked`. `wake` is called from other threads whenever there is
    /// something for `exchange`.
    pub fn new(
        root: PathBuf,
        empty: PathBuf,
        program: PathBuf,
        wake: impl Fn() + Send + Sync + 'static,
    ) -> Self {
        Self {
            shared: Arc::new(Shared {
                news: Mutex::new(Vec::new()),
                saved: Mutex::default(),
                chosen: Mutex::default(),
                written: Condvar::new(),
                wake: Box::new(wake),
                root,
                empty,
                program,
                connect: Mutex::default(),
            }),
            running: HashMap::new(),
            looks: None,
            opens: HashMap::new(),
            started: 0,
        }
    }

    /// Who makes connections for the apps. Without it they have none.
    pub fn set_net(&mut self, connect: Connect) {
        *lock(&self.shared.connect) = Some(connect);
    }

    /// Hands over what is new on both sides. True if the picture changes with it.
    pub fn exchange(&mut self, shell: &mut Shell) -> bool {
        let news = self.pass(shell.android_commands());
        shell.set_android(news)
    }

    /// Does what is asked for, and returns what is new.
    pub fn pass(&mut self, commands: Vec<AndroidCommand>) -> Vec<AndroidNews> {
        for command in commands {
            self.obey(command);
        }
        let news = std::mem::take(&mut *lock(&self.shared.news));
        let mut told = Vec::new();
        for (number, news) in news {
            let of = |running: &Running| running.number == number;
            if number == INSTALLER {
                told.push(news);
            } else if self.looks.as_ref().is_some_and(of) {
                self.looks = None;
                told.push(news);
            } else if let Some(slot) = self
                .running
                .iter()
                .find_map(|(slot, running)| of(running).then_some(*slot))
            {
                match news {
                    AndroidNews::Frame { .. } => self.say(slot, Message::new(to::NEXT)),
                    AndroidNews::Over { .. } => drop(self.running.remove(&slot)),
                    _ => {}
                }
                told.push(news);
            }
        }
        told
    }

    fn say(&self, slot: usize, message: Message) {
        if let Some(running) = self.running.get(&slot) {
            running.say(message);
        }
    }

    fn obey(&mut self, command: AndroidCommand) {
        match command {
            AndroidCommand::Look(path) => self.looks = Some(self.start(path, Aim::Look)),
            AndroidCommand::Install { path, package, .. } => {
                let shared = Arc::clone(&self.shared);
                thread::spawn(move || {
                    let result = install(&shared.root, &path, &package);
                    let result = result.map_err(|error| error.to_string());
                    lock(&shared.news).push((INSTALLER, AndroidNews::Installed(result)));
                    (shared.wake)();
                });
            }
            AndroidCommand::Uninstall { slot, package } => {
                self.opens.remove(&slot);
                let running = self.running.remove(&slot);
                lock(&self.shared.chosen).remove(&package);
                let mut saved = lock(&self.shared.saved);
                if let Some(running) = &running {
                    running.state.gone.store(true, Relaxed);
                }
                // One that was stopped just now can still be on its way.
                for writer in saved.writers(&package) {
                    writer.gone.store(true, Relaxed);
                }
                saved.bytes.remove(&package);
                // If there is no copy, there is nothing to remove.
                if let Ok(copy) = copy_of(&package) {
                    let _ = std::fs::remove_file(below(&self.shared.root, &copy));
                }
            }
            AndroidCommand::Start {
                slot,
                path,
                looks,
                online,
            } => {
                // The old one goes first.
                self.running.remove(&slot);
                let opens = self.opens.remove(&slot);
                let running = self.start(path, Aim::Run { slot, looks, opens });
                self.running.insert(slot, running);
                self.online(slot, online);
            }
            AndroidCommand::Touch { slot, phase, x, y } => {
                let phase = match phase {
                    Phase::Down => 0,
                    Phase::Move => 1,
                    Phase::Up => 2,
                    Phase::Cancel => 3,
                };
                let message = Message::new(to::TOUCH).byte(phase).numbers(&[x, y]);
                self.say(slot, message);
            }
            AndroidCommand::Type { slot, text } => {
                self.say(slot, Message::new(to::TYPE).bytes(text.as_bytes()));
            }
            AndroidCommand::Delete(slot) => self.say(slot, Message::new(to::DELETE)),
            AndroidCommand::Back(slot) => self.say(slot, Message::new(to::BACK)),
            AndroidCommand::Show { slot, seen, clip } => {
                if let Some(running) = self.running.get(&slot) {
                    running.state.seen.store(seen, Relaxed);
                    let message = Message::new(to::SHOW).byte(u8::from(seen));
                    running.say(message.byte(u8::from(clip)));
                }
            }
            AndroidCommand::OpenNotice { slot, key } => {
                self.say(slot, Message::new(to::NOTICE).bytes(key.as_bytes()));
            }
            AndroidCommand::Clip { slot, text } => {
                let message = Message::new(to::CLIP).byte(u8::from(text.is_some()));
                self.say(slot, message.bytes(text.unwrap_or_default().as_bytes()));
            }
            AndroidCommand::Give {
                slot,
                package,
                file,
            } => {
                let Some(say) = self.running.get(&slot).map(|own| own.say.clone()) else {
                    return;
                };
                let shared = Arc::clone(&self.shared);
                let give = move || {
                    let given = file.and_then(|file| shared.choose(package, file));
                    let message = Message::new(to::GIVEN);
                    let message = match given {
                        Some((id, name)) => message.long(id).bytes(name.as_bytes()),
                        None => message,
                    };
                    // If its process is gone, nobody has to know.
                    let _ = say.send(message);
                };
                thread::spawn(give);
            }
            AndroidCommand::Open {
                slot,
                package,
                path,
                writes,
                kind,
                sent,
            } => {
                let opens = Opens {
                    path,
                    writes,
                    kind,
                    sent,
                };
                if let Some(running) = self.running.get(&slot) {
                    if let Some(tell) = self.shared.opens(package, opens) {
                        running.say(tell(Message::new(to::OPENS)));
                    }
                } else {
                    self.opens.insert(slot, opens);
                }
            }
            AndroidCommand::Online { slot, on } => self.online(slot, on),
            AndroidCommand::Stop(slot) => drop(self.running.remove(&slot)),
        }
    }

    fn start(&mut self, path: PathBuf, aim: Aim) -> Running {
        self.started += 1;
        let (say, said) = channel();
        let state = Arc::new(State {
            seen: AtomicBool::new(true),
            ends: AtomicBool::new(false),
            gone: AtomicBool::new(false),
            lines: Mutex::default(),
        });
        let teller = Teller {
            number: self.started,
            shared: Arc::clone(&self.shared),
            path,
            aim,
            say: say.clone(),
            state: Arc::clone(&state),
            pictures: HashMap::new(),
            bytes: 0,
            package: String::new(),
            looked: None,
            told: false,
        };
        thread::spawn(move || {
            if let Some((teller, why)) = teller.run(said) {
                teller.over(Some(&why));
            }
        });
        Running {
            number: self.started,
            say,
            state,
        }
    }

    /// Lets an app into the internet, or keeps it out.
    fn online(&self, slot: usize, on: bool) {
        let Some(running) = self.running.get(&slot) else {
            return;
        };
        let connect = lock(&self.shared.connect).clone().filter(|_| on);
        let say = Mutex::new(running.say.clone());
        // If its process is gone, nobody has to know.
        let tell: Tell = Arc::new(move |news| {
            let _ = lock(&say).send(write_news(&news));
        });
        let lines = connect.map(|connect| connect(tell));
        let on = lines.is_some();
        // What was open is closed here, whatever its process does.
        *lock(&running.state.lines) = lines;
        running.say(Message::new(to::ONLINE).byte(u8::from(on)));
    }
}

impl Shared {
    /// Lets an app use a file that is opened with it. What comes back adds that to a message. An app can
    /// have so many files that there is no room for this one.
    fn opens(&self, package: String, opens: Opens) -> Option<impl FnOnce(Message) -> Message> {
        let Opens { path, writes, .. } = opens;
        let (id, name) = self.choose(package, AndroidFile::There { path, writes })?;
        Some(move |message: Message| {
            let message = message.byte(u8::from(opens.sent)).long(id);
            message.bytes(name.as_bytes()).bytes(opens.kind.as_bytes())
        })
    }

    /// Lets an app use a file, and makes it if it is a new one. Returns its number and its name.
    fn choose(&self, package: String, file: AndroidFile) -> Option<(u64, String)> {
        let (path, writes) = match file {
            AndroidFile::There { path, writes } => (path, writes),
            AndroidFile::New { folder, name } => {
                let made = petrel_files::make_document(&self.root, &folder, &name);
                (made.ok()?, true)
            }
        };
        let name = path.file_name()?.to_string_lossy().into_owned();
        let mut all = lock(&self.chosen);
        let all = all.entry(package).or_default();
        let at = match all.iter().position(|one| one.path == path) {
            Some(at) => at,
            None if all.len() >= DOCUMENTS => return None,
            None => {
                all.push(Chosen { path, writes });
                all.len() - 1
            }
        };
        Some((at as u64 + 1, name))
    }

    /// Where the file with this number is, if the app may use it.
    fn document(&self, package: &str, id: u64, writes: bool) -> Result<PathBuf, String> {
        let all = lock(&self.chosen);
        let at = usize::try_from(id).ok().and_then(|id| id.checked_sub(1));
        let one = all.get(package).zip(at).and_then(|(all, at)| all.get(at));
        let one = one.ok_or("No such file was chosen")?;
        if writes && !one.writes {
            return Err("This file can only be read".to_owned());
        }
        Ok(one.path.clone())
    }
}

/// Speaks for one process.
struct Teller {
    number: u64,
    shared: Arc<Shared>,
    path: PathBuf,
    aim: Aim,
    say: Sender<Message>,
    state: Arc<State>,
    pictures: HashMap<u64, Arc<Stamp>>,
    bytes: usize,
    package: String,
    /// What it says about itself, until its icon is there as well.
    looked: Option<AndroidInfo>,
    /// The shell has heard how it ended.
    told: bool,
}

/// Something came that an app's process never says.
struct Nonsense;

impl Teller {
    fn answer_document(&self, ask: u64, answer: Result<(String, Vec<u8>), String>) {
        let message = Message::new(to::DOCUMENT).long(ask);
        let message = match answer {
            Ok((name, bytes)) => message.byte(1).bytes(name.as_bytes()).bytes(&bytes),
            Err(why) => message.byte(0).bytes(why.as_bytes()).bytes(&[]),
        };
        // If nobody writes to its process any more, it is over.
        let _ = self.say.send(message);
    }

    /// Starts the process and passes on what is said to it. Returns why that did not work.
    fn run(self, said: Receiver<Message>) -> Option<(Self, String)> {
        let bytes = match read(&self.shared.root, &self.path) {
            Ok(bytes) => bytes,
            Err(error) => return Some((self, format!("the file cannot be read ({error})"))),
        };
        let child = Command::new(&self.shared.program)
            .arg(ASKED)
            .arg(&self.shared.empty)
            .env_clear()
            .stdin(Stdio::piped())
            .stdout(Stdio::piped())
            .spawn();
        let mut child = match child {
            Ok(child) => child,
            Err(error) => return Some((self, format!("it cannot be started ({error})"))),
        };
        let (Some(mut line), Some(answers)) = (child.stdin.take(), child.stdout.take()) else {
            return Some((self, "it cannot be started".to_owned()));
        };
        thread::spawn(move || self.listen(child, answers));
        let package = Message::new(to::PACKAGE).raw(&bytes);
        drop(bytes);
        // It fails when the process is gone.
        let _ = package
            .send(&mut line)
            .and_then(|()| pass_on(&said, &mut line));
        None
    }

    fn tell(&self, news: AndroidNews) {
        if !self.state.ends.load(Relaxed) {
            lock(&self.shared.news).push((self.number, news));
            (self.shared.wake)();
        }
    }

    fn over(mut self, why: Option<&str>) {
        self.end(why);
    }

    fn end(&mut self, why: Option<&str>) {
        if std::mem::replace(&mut self.told, true) {
            return;
        }
        let why = why.map(str::to_owned);
        let news = match self.aim {
            Aim::Look => AndroidNews::Looked {
                path: self.path.clone(),
                // An app without an icon is one all the same.
                info: self.looked.take().ok_or_else(|| {
                    why.unwrap_or_else(|| "it says nothing about itself".to_owned())
                }),
            },
            Aim::Run { slot, .. } => AndroidNews::Over { slot, why },
        };
        self.tell(news);
    }

    /// Hears what the process says until it is gone, and ends it if it does not answer.
    fn listen(mut self, mut child: Child, mut answers: ChildStdout) {
        let why = self.hear(&mut answers);
        // All that it saved has arrived.
        let same = |state: &Arc<State>| Arc::ptr_eq(state, &self.state);
        lock(&self.shared.saved)
            .writers
            .retain(|writer| !same(&writer.1));
        self.shared.written.notify_all();
        // It may have ended by itself already. Otherwise it has no right to go on.
        lock(&self.state.lines).take();
        let _ = child.kill();
        let _ = child.wait();
        self.end(Some(why));
    }

    fn hear(&mut self, answers: &mut ChildStdout) -> &'static str {
        const GONE: &str = "It stopped and did not say why.";
        const STUCK: &str = "It did not answer any more.";
        const WRONG: &str = "It sent something that makes no sense.";
        let mut waiting = Vec::new();
        let mut chunk = vec![0; 256 << 10];
        let mut began = Some(Instant::now());
        let mut asked: Option<Instant> = None;
        let mut ends: Option<Instant> = None;
        loop {
            let now = Instant::now();
            if self.state.ends.load(Relaxed) {
                ends.get_or_insert(now);
            }
            let late = |since: Option<Instant>, most| since.is_some_and(|at| now - at > most);
            let slow = if began.is_some() { BEGINS } else { ANSWERS };
            if late(ends, ENDS) || late(began, BEGINS) || late(asked, slow) {
                return STUCK;
            }
            // Out of sight it rests, and there is nothing to ask.
            let watched = self.state.seen.load(Relaxed) || began.is_some() || ends.is_some();
            let wait = Timespec {
                tv_sec: if watched { 2 } else { 60 },
                tv_nsec: 0,
            };
            let mut sources = [PollFd::new(&*answers, PollFlags::IN)];
            match poll(&mut sources, Some(&wait)) {
                Ok(0) => {
                    if watched && asked.is_none() && began.is_none() {
                        asked = Some(now);
                        let _ = self.say.send(Message::new(to::PING));
                    }
                    continue;
                }
                Ok(_) => {}
                Err(rustix::io::Errno::INTR) => continue,
                Err(_) => return GONE,
            }
            let count = match answers.read(&mut chunk) {
                Ok(0) | Err(_) => return GONE,
                Ok(count) => count,
            };
            waiting.extend_from_slice(&chunk[..count]);
            asked = None;
            let mut from = 0;
            while let Some(head) = waiting.get(from..from + 4) {
                let long = u32::from_le_bytes([head[0], head[1], head[2], head[3]]) as usize;
                if long == 0 || long > MOST_OUT {
                    return WRONG;
                }
                let Some(message) = waiting.get(from + 4..from + 4 + long) else {
                    break;
                };
                if message[0] == from::FRAME {
                    began = None;
                }
                if self.take(message[0], &mut Parts(&message[1..])).is_err() {
                    return WRONG;
                }
                from += 4 + long;
            }
            waiting.drain(..from);
        }
    }

    /// Does what one message says, if it can be true.
    fn take(&mut self, kind: u8, parts: &mut Parts) -> Result<(), Nonsense> {
        self.understand(kind, parts).ok_or(Nonsense)
    }

    fn understand(&mut self, kind: u8, parts: &mut Parts) -> Option<()> {
        let slot = match self.aim {
            Aim::Run { slot, .. } => slot,
            Aim::Look => 0,
        };
        match kind {
            from::INFO if self.package.is_empty() => {
                let info = information(parts)?;
                self.package.clone_from(&info.package);
                match &mut self.aim {
                    Aim::Look => {
                        self.looked = Some(info);
                        let _ = self.say.send(Message::new(to::LOOK));
                    }
                    Aim::Run { looks, opens, .. } => {
                        let (looks, opens) = (*looks, opens.take());
                        let saved = self.take_over();
                        let message = Message::new(to::START)
                            .numbers(&[ANDROID_SIZE.0, ANDROID_SIZE.1, DENSITY])
                            .byte(u8::from(looks.dark))
                            .byte(u8::from(looks.bold))
                            .byte(u8::from(lock(&self.state.lines).is_some()))
                            .number(looks.zone as i32 as u32)
                            .bytes(&saved.unwrap_or_default());
                        let package = self.package.clone();
                        let opens = opens.and_then(|opens| self.shared.opens(package, opens));
                        let message = match opens {
                            Some(tell) => tell(message),
                            None => message,
                        };
                        let _ = self.say.send(message);
                    }
                }
            }
            from::ICON if matches!(self.aim, Aim::Look) => {
                let whole = color(parts)?;
                let icon = picture(parts)?;
                let info = self.looked.as_mut()?;
                info.whole = icon.as_ref().and((whole[3] > 0.0).then_some(whole));
                info.icon = icon;
                self.end(None);
                let _ = self.say.send(Message::new(to::QUIT));
            }
            from::NET => {
                let ask: NetAsk = read_ask(parts)?;
                // If it may not, its side knows that already, or it should.
                if let Some(lines) = &mut *lock(&self.state.lines) {
                    lines.ask(ask);
                }
            }
            from::NOTICE => {
                let quiet = parts.byte()? != 0;
                let key = parts.text()?;
                let (title, text) = (clean(&parts.text()?), clean(&parts.text()?));
                self.tell(AndroidNews::Notice {
                    slot,
                    key,
                    title,
                    text,
                    quiet,
                });
            }
            from::WITHDRAW => self.tell(AndroidNews::Withdrawn {
                slot,
                key: parts.text()?,
            }),
            from::COPY => self.tell(AndroidNews::Copies {
                slot,
                text: parts.text()?,
            }),
            from::PICK => {
                let saves = parts.byte()? != 0;
                let (types, name) = (parts.text()?, clean(&parts.text()?));
                self.tell(AndroidNews::Picks {
                    slot,
                    types,
                    saves: saves.then_some(name),
                });
            }
            // The app waits for this, so nothing else does.
            from::READ => {
                let (ask, id) = (parts.long()?, parts.long()?);
                let path = self.shared.document(&self.package, id, false);
                let read = path.and_then(|path| {
                    let name = path.file_name().unwrap_or_default();
                    let name = name.to_string_lossy().into_owned();
                    let bytes = petrel_files::read_document(&self.shared.root, &path, DOCUMENT);
                    bytes.map(|bytes| (name, bytes))
                });
                self.answer_document(ask, read);
            }
            from::WRITE => {
                let (ask, id) = (parts.long()?, parts.long()?);
                let path = self.shared.document(&self.package, id, true);
                let bytes = parts.bytes()?;
                let written = path.and_then(|path| {
                    petrel_files::write_document(&self.shared.root, &path, bytes)?;
                    let name = path.file_name().unwrap_or_default();
                    Ok((name.to_string_lossy().into_owned(), Vec::new()))
                });
                self.answer_document(ask, written);
            }
            from::PASTE => self.tell(AndroidNews::Pastes { slot }),
            from::BROWSE => self.tell(AndroidNews::Browses {
                slot,
                url: clean(&parts.text()?),
            }),
            from::PICTURE => {
                let number = parts.long()?;
                let picture = picture(parts)??;
                let (w, h) = picture.size();
                self.bytes += (w * h * 4) as usize;
                if self.bytes > PICTURES {
                    return None;
                }
                self.pictures.insert(number, picture);
            }
            from::FORGET => {
                self.pictures.clear();
                self.bytes = 0;
            }
            from::FRAME => {
                let frame = Arc::new(self.frame(parts)?);
                self.tell(AndroidNews::Frame { slot, frame });
            }
            from::SAYS => self.tell(AndroidNews::Says {
                slot,
                text: parts.text()?,
            }),
            from::VIBRATES => self.tell(AndroidNews::Vibrates {
                slot,
                long: parts.byte()? != 0,
            }),
            from::SAVED if !self.package.is_empty() => {
                let bytes = parts.bytes()?.to_vec();
                let mut saved = lock(&self.shared.saved);
                if !self.state.gone.load(Relaxed) {
                    saved.bytes.insert(self.package.clone(), bytes);
                }
            }
            from::PONG => {}
            from::OVER => {
                let why = parts.text()?;
                self.end((!why.is_empty()).then_some(&why));
            }
            _ => return None,
        }
        parts.is_empty().then_some(())
    }

    /// What the app saved last. Its process before this one gets the time to do that.
    fn take_over(&self) -> Option<Vec<u8>> {
        let ends = |state: &&State| state.ends.load(Relaxed);
        let saved = lock(&self.shared.saved);
        let busy = |saved: &mut Saved| saved.writers(&self.package).any(|state| ends(&state));
        let waited = self.shared.written.wait_timeout_while(saved, ENDS, busy);
        let (mut saved, _) = waited.unwrap_or_else(PoisonError::into_inner);
        for late in saved.writers(&self.package).filter(ends) {
            late.gone.store(true, Relaxed);
        }
        let writer = (self.package.clone(), Arc::clone(&self.state));
        saved.writers.push(writer);
        saved.bytes.get(&self.package).cloned()
    }

    fn frame(&self, parts: &mut Parts) -> Option<AndroidFrame> {
        let flags = parts.byte()?;
        let count = parts.number()?;
        if count > MOST_DRAWN {
            return None;
        }
        let mut draws = Vec::new();
        let mut clips = 0_usize;
        for _ in 0..count {
            let thing = self.thing(parts)?;
            match thing {
                AndroidDraw::Clip { .. } => clips += 1,
                AndroidDraw::Pop => clips = clips.checked_sub(1)?,
                _ => {}
            }
            if clips > MOST_CLIPS {
                return None;
            }
            draws.push(thing);
        }
        Some(AndroidFrame {
            draws,
            types: flags & 1 != 0,
            turned: flags & 2 != 0,
        })
    }

    fn thing(&self, parts: &mut Parts) -> Option<AndroidDraw> {
        Some(match parts.byte()? {
            draw::SHAPE => {
                let [x, y, w, h, radius] = parts.numbers()?;
                AndroidDraw::Shape {
                    x,
                    y,
                    w: w.max(0.0),
                    h: h.max(0.0),
                    radius: radius.max(0.0),
                    color: color(parts)?,
                }
            }
            draw::OUTLINE => {
                let [x, y, w, h, radius, width] = parts.numbers()?;
                AndroidDraw::Outline {
                    x,
                    y,
                    w: w.max(0.0),
                    h: h.max(0.0),
                    radius: radius.max(0.0),
                    width: width.clamp(0.0, 200.0),
                    color: color(parts)?,
                }
            }
            draw::SHADOW => {
                let [x, y, w, h, radius, soft] = parts.numbers()?;
                AndroidDraw::Shadow {
                    x,
                    y,
                    w: w.max(0.0),
                    h: h.max(0.0),
                    radius: radius.max(0.0),
                    soft: soft.clamp(0.1, 1000.0),
                    color: color(parts)?,
                }
            }
            draw::TEXT => {
                let [x, baseline, size, spacing] = parts.numbers()?;
                AndroidDraw::Text {
                    x,
                    baseline,
                    size: size.clamp(1.0, 160.0),
                    bold: parts.byte()? != 0,
                    spacing: spacing.clamp(-160.0, 160.0),
                    color: color(parts)?,
                    text: clean(&parts.text()?),
                }
            }
            draw::PICTURE => {
                let [x, y, w, h, alpha] = parts.numbers()?;
                AndroidDraw::Picture {
                    x,
                    y,
                    w: w.max(0.0),
                    h: h.max(0.0),
                    alpha: alpha.clamp(0.0, 1.0),
                    picture: Arc::clone(self.pictures.get(&parts.long()?)?),
                }
            }
            draw::CLIP => {
                let [x, y, w, h] = parts.numbers()?;
                AndroidDraw::Clip {
                    x,
                    y,
                    w: w.max(0.0),
                    h: h.max(0.0),
                }
            }
            draw::POP => AndroidDraw::Pop,
            draw::LINE => {
                let [x, y, x2, y2, width] = parts.numbers()?;
                AndroidDraw::Line {
                    from: (x, y),
                    to: (x2, y2),
                    width: width.clamp(0.0, 200.0),
                    color: color(parts)?,
                }
            }
            _ => return None,
        })
    }
}

/// Passes on what is said, until nobody has anything to say any more. A process listens only once it
/// has started, and everything before that waits. Only the end does not.
fn pass_on(said: &Receiver<Message>, line: &mut impl Write) -> io::Result<()> {
    let mut early = Vec::new();
    for message in said {
        let kind = message.kind();
        if !matches!(kind, to::START | to::LOOK | to::QUIT) {
            early.push(message);
            continue;
        }
        message.send(line)?;
        break;
    }
    early
        .into_iter()
        .chain(said)
        .try_for_each(|message| message.send(line))
}

/// Android's colours have the opacity in front.
fn color(parts: &mut Parts) -> Option<[f32; 4]> {
    let argb = parts.number()?;
    let part = |shift: u32| ((argb >> shift) & 255) as f32 / 255.0;
    Some([part(16), part(8), part(0), part(24)])
}

/// `Some(None)` is no picture.
fn picture(parts: &mut Parts) -> Option<Option<Arc<Stamp>>> {
    let size = (parts.number()?, parts.number()?);
    let pixels = parts.bytes()?;
    if pixels.is_empty() {
        return Some(None);
    }
    Stamp::new(size, pixels.to_vec()).map(|stamp| Some(Arc::new(stamp)))
}

fn information(parts: &mut Parts) -> Option<AndroidInfo> {
    let mut text = || Some(clean(&parts.text()?));
    let (package, name, version) = (text()?, text()?, text()?);
    let count = parts.number()?;
    if count > 1000 || package.is_empty() {
        return None;
    }
    let mut wants = Vec::new();
    for _ in 0..count {
        let want = wish(&parts.text()?);
        if !wants.contains(&want) {
            wants.push(want);
        }
    }
    let mut types = || {
        let count = parts.number().filter(|&count| count <= 1000)?;
        let texts = (0..count).map(|_| Some(clean(&parts.text()?)));
        texts.collect::<Option<Vec<_>>>()
    };
    let (opens, takes) = (types()?, types()?);
    Some(AndroidInfo {
        package,
        name,
        version,
        icon: None,
        whole: None,
        wants,
        opens,
        takes,
    })
}

/// Text without anything that turns it around, hides or breaks lines.
fn clean(text: &str) -> String {
    let odd = |c: char| {
        c.is_control()
            || matches!(c, '\u{200B}'..='\u{200F}' | '\u{2028}'..='\u{202E}' | '\u{2060}'..='\u{206F}' | '\u{FEFF}')
    };
    text.chars().filter(|&c| !odd(c)).take(600).collect()
}

/// "android.permission.READ_CONTACTS" is "read contacts".
fn wish(permission: &str) -> String {
    let name = permission.rsplit('.').next().unwrap_or(permission);
    clean(name).replace('_', " ").to_lowercase()
}

/// The folder of the copies of installed apps, as the shell sees it.
const APPS: &str = "/apps";
/// In the place of a process's number. Processes count from 1.
const INSTALLER: u64 = 0;

/// Where the copy of an app is. An app chooses its package name itself, so that is not trusted.
fn copy_of(package: &str) -> io::Result<PathBuf> {
    let fits = |c: u8| c.is_ascii_alphanumeric() || c == b'.' || c == b'_';
    let start = package.as_bytes().first();
    if package.len() > 200
        || !start.is_some_and(u8::is_ascii_alphabetic)
        || !package.bytes().all(fits)
    {
        return Err(io::Error::other("its package name is not allowed"));
    }
    Ok(Path::new(APPS).join(format!("{package}.apk")))
}

fn below(root: &Path, path: &Path) -> PathBuf {
    root.join(path.strip_prefix("/").unwrap_or(path))
}

/// Keeps a copy of an app. The old one is there until the new one is complete.
fn install(root: &Path, path: &Path, package: &str) -> io::Result<PathBuf> {
    let copy = copy_of(package)?;
    let bytes = read(root, path)?;
    let place = below(root, &copy);
    let partial = place.with_extension("part");
    std::fs::create_dir_all(below(root, Path::new(APPS)))?;
    let written = std::fs::write(&partial, bytes).and_then(|()| std::fs::rename(&partial, &place));
    if let Err(error) = written {
        let _ = std::fs::remove_file(&partial);
        return Err(error);
    }
    Ok(copy)
}

/// Reads a file that must be below `root`, wherever links lead.
fn read(root: &Path, path: &Path) -> io::Result<Vec<u8>> {
    let folder = OFlags::DIRECTORY | OFlags::CLOEXEC;
    let root = openat(CWD, root, folder, Mode::empty())?;
    let flags = OFlags::RDONLY | OFlags::CLOEXEC | OFlags::NONBLOCK;
    let resolve = ResolveFlags::IN_ROOT | ResolveFlags::NO_MAGICLINKS;
    let file = std::fs::File::from(openat2(root, path, flags, Mode::empty(), resolve)?);
    let about = file.metadata()?;
    if !about.is_file() {
        return Err(io::Error::other("it is not a file"));
    }
    let most = MOST_IN as u64 - 1;
    if about.len() > most {
        return Err(io::Error::other("it is larger than 128 MB"));
    }
    let mut bytes = Vec::with_capacity(about.len() as usize);
    file.take(most).read_to_end(&mut bytes)?;
    Ok(bytes)
}
