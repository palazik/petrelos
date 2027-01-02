// SPDX-License-Identifier: GPL-3.0-or-later
//! What PetrelOS asks the internet for, on threads of its own, so that no frame waits for it. Nothing
//! is asked before somebody wants to see it.

mod apps;
#[cfg(test)]
mod chance;
pub mod html;
pub mod http;
mod signs;
mod tags;
pub mod trouble;
mod weather;
mod web;

use std::collections::HashMap;
use std::panic::{AssertUnwindSafe, catch_unwind};
use std::path::PathBuf;
use std::sync::atomic::{AtomicBool, Ordering};
use std::sync::mpsc::{Receiver, Sender, channel};
use std::sync::{Arc, Mutex, MutexGuard, PoisonError};
use std::thread;
use std::time::Duration;

use petrel_android::{Connect, Lines, Tell};
use petrel_shell::{Asker, NetAnswer, NetCommand, Shell};
use url::Url;

use http::{Client, Rules, Stop};
use trouble::{Result, Trouble};

/// So many questions of each sort are answered at the same time. A slow download does not hold up a
/// page, and pictures do not either.
const READERS: usize = 3;
const PAINTERS: usize = 4;
const SAVERS: usize = 2;

/// Small answers from a service that is known.
const DATA: Rules = Rules {
    accept: "application/json",
    packed: true,
    time: Some(Duration::from_secs(20)),
    local: false,
    secure: true,
};

type Question = (Asker, NetCommand, Stop);

pub struct Net {
    /// For pages and data, for pictures, and for files.
    readers: Sender<Question>,
    painters: Sender<Question>,
    savers: Sender<Question>,
    answers: Receiver<(Asker, NetAnswer)>,
    desk: Arc<Desk>,
}

/// What the threads share.
struct Desk {
    client: std::result::Result<Client, rustls::Error>,
    /// Whether the time is known.
    clock: Arc<AtomicBool>,
    /// What is asked and not answered yet, by its number.
    open: Mutex<HashMap<u64, Stop>>,
    /// The folder that the shell knows as "/".
    root: PathBuf,
    tell: Sender<(Asker, NetAnswer)>,
    wake: Box<dyn Fn() + Send + Sync>,
}

impl Net {
    /// `root` is the folder that the shell knows as "/", and downloads go to one in it. `wake` is
    /// called from other threads whenever there is something for `exchange`.
    pub fn start(root: PathBuf, wake: impl Fn() + Send + Sync + 'static) -> Self {
        let clock = Arc::new(AtomicBool::new(false));
        let (tell, answers) = channel();
        let desk = Arc::new(Desk {
            client: Client::new(Arc::clone(&clock)),
            clock,
            open: Mutex::default(),
            root,
            tell,
            wake: Box::new(wake),
        });
        Self {
            readers: start_threads(READERS, &desk),
            painters: start_threads(PAINTERS, &desk),
            savers: start_threads(SAVERS, &desk),
            answers,
            desk,
        }
    }

    /// Makes connections for Android apps, with the same trust and the same clock. `None` if there can
    /// be no safe ones.
    pub fn for_apps(&self) -> Option<Connect> {
        let tls = self.desk.client.as_ref().ok()?.tls();
        let clock = Arc::clone(&self.desk.clock);
        Some(Arc::new(move |tell: Tell| {
            let (tls, clock) = (Arc::clone(&tls), Arc::clone(&clock));
            Box::new(apps::AppLines::new(tls, clock, tell)) as Box<dyn Lines>
        }))
    }

    /// Whether somebody still waits for an answer.
    pub fn is_busy(&self) -> bool {
        !self.desk.open().is_empty()
    }

    /// Hands over what is new on both sides. True if the picture changes with it.
    pub fn exchange(&self, shell: &mut Shell) -> bool {
        self.desk
            .clock
            .store(shell.is_time_good(), Ordering::Relaxed);
        for (asker, command) in shell.net_commands() {
            if let NetCommand::Cancel(number) = command {
                if let Some(stop) = self.desk.open().remove(&number) {
                    stop.stop();
                }
                continue;
            }
            let stop = Stop::default();
            self.desk.open().insert(asker.number, stop.clone());
            let threads = match command {
                NetCommand::Picture(..) => &self.painters,
                NetCommand::Save(_) => &self.savers,
                _ => &self.readers,
            };
            // If all threads are gone, the interface goes on without them.
            let _ = threads.send((asker, command, stop));
        }
        shell.set_net(self.answers.try_iter().collect())
    }
}

/// Nobody hears an answer any more.
impl Drop for Net {
    fn drop(&mut self) {
        for stop in self.desk.open().values() {
            stop.stop();
        }
    }
}

/// Starts threads that take one question after the other.
fn start_threads(count: usize, desk: &Arc<Desk>) -> Sender<Question> {
    let (ask, asked) = channel::<Question>();
    let asked = Arc::new(Mutex::new(asked));
    for _ in 0..count {
        let (asked, desk) = (Arc::clone(&asked), Arc::clone(desk));
        let thread = thread::Builder::new().name("net".into());
        // With fewer threads it takes longer, and without any nothing is answered.
        let _ = thread.spawn(move || {
            loop {
                let next = asked.lock().unwrap_or_else(PoisonError::into_inner).recv();
                let Ok((asker, command, stop)) = next else {
                    return;
                };
                let answer = desk.answer(asker, command, &stop);
                let wanted = desk.open().remove(&asker.number).is_some();
                if wanted && let Some(answer) = answer {
                    desk.say(asker, answer);
                }
            }
        });
    }
    ask
}

impl Desk {
    fn open(&self) -> MutexGuard<'_, HashMap<u64, Stop>> {
        self.open.lock().unwrap_or_else(PoisonError::into_inner)
    }

    fn say(&self, asker: Asker, answer: NetAnswer) {
        // If nobody listens any more, there is nobody to tell.
        let _ = self.tell.send((asker, answer));
        (self.wake)();
    }

    fn answer(&self, asker: Asker, command: NetCommand, stop: &Stop) -> Option<NetAnswer> {
        Some(match command {
            NetCommand::Places(name) => NetAnswer::Places(said(|| {
                let bytes = self.data(&weather::ask_places(&name)?, stop)?;
                weather::read_places(&bytes)
            })),
            NetCommand::Weather(latitude, longitude) => NetAnswer::Weather(said(|| {
                let bytes = self.data(&weather::ask_weather(latitude, longitude)?, stop)?;
                weather::read_weather(&bytes).map(Arc::new)
            })),
            NetCommand::Page(url) => {
                NetAnswer::Page(said(|| web::page(self.client_for(stop)?, &url, stop)))
            }
            NetCommand::Picture(url, local) => NetAnswer::Picture(said(|| {
                web::picture(self.client_for(stop)?, &url, local, stop)
            })),
            NetCommand::Save(url) => NetAnswer::Saved(said(|| {
                let tell = |done, all| self.say(asker, NetAnswer::Saving(done, all));
                web::save(self.client_for(stop)?, &self.root, &url, stop, tell)
            })),
            NetCommand::Cancel(_) => return None,
        })
    }

    /// None for a question that nobody has any more when its turn comes.
    fn client_for(&self, stop: &Stop) -> Result<&Client> {
        stop.check()?;
        let failed = |error: &rustls::Error| Trouble::Other(error.to_string());
        self.client.as_ref().map_err(failed)
    }

    fn data(&self, url: &Url, stop: &Stop) -> Result<Vec<u8>> {
        let mut answer = self.client_for(stop)?.get(url, DATA, stop)?;
        match answer.body.read_all(weather::MOST)? {
            (_, true) => Err(Trouble::TooLarge),
            (bytes, false) => Ok(bytes),
        }
    }
}

/// Does it, and says what went wrong in words that end with a full stop. A mistake in our own code
/// counts as one of those things: the thread has to go on.
fn said<T>(work: impl FnOnce() -> Result<T>) -> std::result::Result<T, String> {
    let failed = || Trouble::Other("PetrelOS made a mistake".to_owned());
    let result = catch_unwind(AssertUnwindSafe(work)).unwrap_or_else(|_| Err(failed()));
    result.map_err(|trouble| format!("{trouble}."))
}
