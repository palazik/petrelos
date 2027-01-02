// SPDX-License-Identifier: GPL-3.0-or-later
//! The phone's files, and the Android apps among them. They are in memory, like everything PetrelOS
//! runs from: `/home` is a folder of the root file system. Nothing here opens a block device or mounts
//! anything.

use std::ffi::OsStr;
use std::mem::MaybeUninit;
use std::os::fd::{AsFd, BorrowedFd};
use std::os::unix::ffi::OsStrExt;
use std::os::unix::fs::DirBuilderExt;
use std::path::{Path, PathBuf};
use std::sync::Arc;

use petrel_android::{Android, Connect};
use petrel_shell::{DOWNLOADS, Shell};
use rustix::event::{EventfdFlags, eventfd};
use rustix::fs::inotify;
use rustix::io::{read, write};

pub struct Files {
    files: petrel_files::Files,
    /// `None` if apps cannot be locked in here. Then none is offered.
    android: Option<Android>,
    /// Readable when a thread has something to tell.
    news: Arc<rustix::fd::OwnedFd>,
}

impl Files {
    /// `root` is what the shell sees as "/".
    pub fn new(root: PathBuf) -> rustix::io::Result<Self> {
        let news = eventfd(0, EventfdFlags::CLOEXEC | EventfdFlags::NONBLOCK)?;
        let news = Arc::new(news);
        let ring = || {
            let bell = Arc::clone(&news);
            move || {
                // It fails only if it rings already.
                let _ = write(&*bell, &1_u64.to_ne_bytes());
            }
        };
        let files = petrel_files::Files::start(root.clone(), ring());
        let android = match nothing().and_then(|empty| Ok((empty, std::env::current_exe()?))) {
            Ok((empty, program)) => {
                if let Some(beside) = program.parent() {
                    bring_apps(beside, &root);
                }
                Some(Android::new(root, empty, program, ring()))
            }
            Err(error) => {
                println!("no Android apps: {error}");
                None
            }
        };
        Ok(Self {
            files,
            android,
            news,
        })
    }

    /// Who makes connections for Android apps.
    pub fn set_net(&mut self, connect: Option<Connect>) {
        if let (Some(android), Some(connect)) = (&mut self.android, connect) {
            android.set_net(connect);
        }
    }

    /// Hands over what is new on both sides. True if the picture changes with it.
    pub fn exchange(&mut self, shell: &mut Shell) -> bool {
        let _ = read(&*self.news, &mut [0_u8; 8]);
        let files = self.files.exchange(shell);
        let android = self.android.as_mut();
        files | android.is_some_and(|android| android.exchange(shell))
    }
}

/// An empty folder, which is all that an Android app's process has of the files.
fn nothing() -> std::io::Result<PathBuf> {
    nothing_in(&std::env::temp_dir())
}

fn nothing_in(folder: &Path) -> std::io::Result<PathBuf> {
    // The phone starts without a folder for temporary files.
    std::fs::create_dir_all(folder)?;
    let empty = folder.join("petrel-nothing");
    match std::fs::DirBuilder::new().mode(0o555).create(&empty) {
        Err(error) if error.kind() != std::io::ErrorKind::AlreadyExists => Err(error),
        _ => Ok(empty),
    }
}

/// Apps that came with the image lie beside this program, and a PC puts more there over the cable. In
/// Downloads somebody finds them.
fn bring_apps(beside: &Path, root: &Path) {
    let downloads = root.join(DOWNLOADS.trim_start_matches('/'));
    // It listens before it looks, so that none is missed.
    let arrivals = inotify::init(inotify::CreateFlags::CLOEXEC).and_then(|arrivals| {
        inotify::add_watch(&arrivals, beside, inotify::WatchFlags::MOVED_TO)?;
        Ok(arrivals)
    });
    for entry in beside.read_dir().into_iter().flatten().flatten() {
        bring(&entry.path(), &downloads);
    }
    let arrivals = match arrivals {
        Ok(arrivals) => arrivals,
        Err(error) => return println!("apps from a PC will not be seen: {error}"),
    };
    let beside = beside.to_owned();
    std::thread::spawn(move || {
        let mut buffer = [const { MaybeUninit::uninit() }; 4096];
        let mut arrivals = inotify::Reader::new(arrivals, &mut buffer);
        loop {
            match arrivals.next() {
                Ok(event) => {
                    if let Some(name) = event.file_name() {
                        bring(&beside.join(OsStr::from_bytes(name.to_bytes())), &downloads);
                    }
                }
                Err(rustix::io::Errno::INTR) => {}
                Err(error) => return println!("apps from a PC are not seen any more: {error}"),
            }
        }
    });
}

/// Copies an app to Downloads. It appears there when it is complete.
fn bring(from: &Path, downloads: &Path) {
    let Some(name) = from.file_name() else { return };
    if from.extension().is_none_or(|end| end != "apk") {
        return;
    }
    let partial = downloads.join(Path::new(name).with_extension("part"));
    let copied = std::fs::create_dir_all(downloads)
        .and_then(|()| std::fs::copy(from, &partial))
        .and_then(|_| std::fs::rename(&partial, downloads.join(name)));
    match copied {
        Ok(()) => println!("{} is in Downloads", name.display()),
        Err(error) => println!("{} is not in Downloads: {error}", name.display()),
    }
}

impl AsFd for Files {
    fn as_fd(&self) -> BorrowedFd<'_> {
        self.news.as_fd()
    }
}

#[cfg(test)]
mod tests {
    use petrel_render::{Scene, Text};
    use rustix::event::{PollFd, PollFlags, Timespec, poll};

    use super::*;

    /// Whether the main loop would wake up within so many seconds.
    fn wakes(files: &Files, seconds: i64) -> bool {
        let wait = Timespec {
            tv_sec: seconds,
            tv_nsec: 0,
        };
        let mut sources = [PollFd::new(files, PollFlags::IN)];
        poll(&mut sources, Some(&wait)).unwrap() > 0
    }

    #[test]
    fn the_empty_folder_needs_no_other_folder() {
        let name = format!("petrel-ui-nothing-{}", std::process::id());
        let missing = std::env::temp_dir().join(name);
        for _ in 0..2 {
            let empty = nothing_in(&missing.join("tmp")).unwrap();
            assert_eq!(empty.read_dir().unwrap().count(), 0);
        }
        std::fs::remove_dir_all(&missing).unwrap();
    }

    #[test]
    fn apps_come_to_downloads_also_later() {
        let name = format!("petrel-ui-apps-{}", std::process::id());
        let place = std::env::temp_dir().join(name);
        let beside = place.join("beside");
        let downloads = place.join(DOWNLOADS.trim_start_matches('/'));
        std::fs::create_dir_all(&beside).unwrap();
        std::fs::write(beside.join("Early.apk"), "early").unwrap();
        std::fs::write(beside.join("library.so"), "no app").unwrap();
        bring_apps(&beside, &place);
        assert_eq!(
            std::fs::read(downloads.join("Early.apk")).unwrap(),
            b"early"
        );
        // As the development channel does it: written under another name, then renamed.
        std::fs::write(beside.join("Late.part"), "late").unwrap();
        std::fs::rename(beside.join("Late.part"), beside.join("Late.apk")).unwrap();
        let there = (0..500).any(|_| {
            std::thread::sleep(std::time::Duration::from_millis(10));
            downloads.join("Late.apk").exists()
        });
        assert!(there);
        assert_eq!(std::fs::read(downloads.join("Late.apk")).unwrap(), b"late");
        assert_eq!(downloads.read_dir().unwrap().count(), 2);
        std::fs::remove_dir_all(&place).unwrap();
    }

    #[test]
    fn an_answer_wakes_the_loop_and_then_it_is_quiet() {
        let name = format!("petrel-ui-files-{}", std::process::id());
        let root = std::env::temp_dir().join(name);
        std::fs::create_dir(&root).unwrap();
        let mut files = Files::new(root.clone()).unwrap();
        let mut shell = Shell::new();
        files.exchange(&mut shell);
        assert!(!wakes(&files, 0));
        shell.pose("files");
        let (mut scene, mut text) = (Scene::default(), Text::new());
        shell.frame(1.0 / 120.0, &mut scene, &mut text, (1440, 3168));
        // The answer may be there at once. Otherwise the bell rings, but the part for Android apps has
        // the same one, so the first time may be for that.
        let (mut woke, mut news) = (true, files.exchange(&mut shell));
        while woke && !news {
            woke = wakes(&files, 10);
            news = files.exchange(&mut shell);
        }
        // It may ring once more for what was fetched already, but then it is quiet.
        let mut rings = 0;
        while wakes(&files, 1) && rings < 9 {
            files.exchange(&mut shell);
            rings += 1;
        }
        std::fs::remove_dir_all(&root).unwrap();
        assert!(woke && news && rings < 3, "{woke} {news} {rings}");
    }
}
