// SPDX-License-Identifier: GPL-3.0-or-later
//! Everything the shell does with files, on threads of its own, so that no frame waits for one.
//!
//! What may be done is decided here and not in the interface. Only what is in the home folder can be
//! changed. The kernel itself keeps to that: it opens every folder that something is written to
//! relative to the home folder, and refuses "..", links and other file systems on the way
//! (`openat2`). Nothing outside is ever opened for writing.

mod carry;
mod disk;
mod document;
mod film;
mod look;
mod picture;
mod saving;
mod trouble;

use std::path::{Path, PathBuf};
use std::sync::atomic::{AtomicBool, Ordering};
use std::sync::mpsc::{Receiver, Sender, channel};
use std::sync::{Arc, Mutex, PoisonError};
use std::thread;

use petrel_shell::{Asker, FileAnswer, FileCommand, PICTURES, Shell, Verb, Work};

use carry::Carrier;
use disk::Disk;
pub use document::{make_document, read_document, write_document};
pub use film::FilmFile;
pub use picture::read_small;
pub use saving::Saving;

type Question = (Asker, FileCommand);

/// The two threads behind it: one for what is quick, and one that copies, moves and deletes, so that
/// folders can still be looked at meanwhile.
pub struct Files {
    quick: Sender<Question>,
    slow: Sender<Question>,
    answers: Receiver<(Asker, FileAnswer)>,
    work: Arc<Mutex<Option<Work>>>,
    stop: Arc<AtomicBool>,
}

/// How threads tell what they did.
#[derive(Clone)]
struct Teller {
    answers: Sender<(Asker, FileAnswer)>,
    work: Arc<Mutex<Option<Work>>>,
    wake: Arc<dyn Fn() + Send + Sync>,
}

impl Teller {
    fn answer(&self, asker: Asker, answer: FileAnswer) {
        // If nobody listens any more, there is nobody to tell.
        let _ = self.answers.send((asker, trouble::finish(answer)));
        (self.wake)();
    }

    fn work(&self, work: Option<Work>) {
        *self.work.lock().unwrap_or_else(PoisonError::into_inner) = work;
        (self.wake)();
    }
}

impl Files {
    /// `root` is the folder that is shown as "/". The home folder in it is made when it is needed.
    /// `wake` is called from other threads whenever there is something for `exchange`.
    pub fn start(root: PathBuf, wake: impl Fn() + Send + Sync + 'static) -> Self {
        let (quick, quickly) = channel::<Question>();
        let (slow, slowly) = channel::<Question>();
        let (tell, answers) = channel();
        let work = Arc::new(Mutex::new(None));
        let stop = Arc::new(AtomicBool::new(false));
        let teller = Teller {
            answers: tell,
            work: Arc::clone(&work),
            wake: Arc::new(wake),
        };
        let disk = Arc::new(Disk::new(root));
        let (other, others) = (Arc::clone(&disk), teller.clone());
        thread::spawn(move || {
            for (asker, command) in quickly {
                teller.answer(asker, look::answer(&disk, command));
            }
        });
        let stops = Arc::clone(&stop);
        thread::spawn(move || {
            for (asker, command) in slowly {
                let carrier = Carrier::new(&other, &stops, |work| others.work(Some(work)));
                let result = match command {
                    FileCommand::Copy { paths, to } => carrier.carry(&paths, &to, Verb::Copy),
                    FileCommand::Move { paths, to } => carrier.carry(&paths, &to, Verb::Move),
                    FileCommand::Delete(paths) => carrier.delete(&paths),
                    _ => Ok(None),
                };
                others.work(None);
                others.answer(asker, FileAnswer::Over(result));
            }
        });
        Self {
            quick,
            slow,
            answers,
            work,
            stop,
        }
    }

    /// Hands over what is new on both sides. True if the picture changes with it.
    pub fn exchange(&self, shell: &mut Shell) -> bool {
        for question in shell.file_commands() {
            // If a thread is gone, the interface goes on without it.
            match &question.1 {
                FileCommand::Cancel => self.stop.store(true, Ordering::Relaxed),
                FileCommand::Copy { .. } | FileCommand::Move { .. } | FileCommand::Delete(_) => {
                    self.stop.store(false, Ordering::Relaxed);
                    let _ = self.slow.send(question);
                }
                _ => {
                    let _ = self.quick.send(question);
                }
            }
        }
        let work = *self.work.lock().unwrap_or_else(PoisonError::into_inner);
        shell.set_files(self.answers.try_iter().collect(), work)
    }
}

#[cfg(test)]
mod tests;

/// Saves a picture among the user's, and returns where it is, as the shell knows it. `pixels` are red,
/// green and blue, row by row. Takes a while: not for the thread that draws.
pub fn save_picture(
    root: PathBuf,
    name: &str,
    size: (u32, u32),
    pixels: &[u8],
) -> Result<PathBuf, String> {
    let disk = Disk::new(root);
    let folder = Path::new(PICTURES);
    let file = picture::pack(size, pixels)?;
    disk.need(folder)
        .and_then(|()| look::save_bytes(&disk, folder, name.as_ref(), file))
        .map_err(|trouble| trouble::about(name.as_ref(), &trouble))
}
