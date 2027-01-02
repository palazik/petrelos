// SPDX-License-Identifier: GPL-3.0-or-later
//! The internet, as the main loop sees it: something that wakes it up when there is an answer.

use std::os::fd::{AsFd, BorrowedFd};
use std::path::PathBuf;
use std::sync::Arc;

use petrel_android::Connect;
use petrel_shell::Shell;
use rustix::event::{EventfdFlags, eventfd};
use rustix::io::{read, write};

pub struct Net {
    net: petrel_net::Net,
    /// Readable when a thread has something to tell.
    news: Arc<rustix::fd::OwnedFd>,
}

impl Net {
    /// `root` is the folder that is shown as "/".
    pub fn new(root: PathBuf) -> rustix::io::Result<Self> {
        let news = Arc::new(eventfd(0, EventfdFlags::CLOEXEC | EventfdFlags::NONBLOCK)?);
        let bell = Arc::clone(&news);
        let net = petrel_net::Net::start(root, move || {
            // It fails only if it rings already.
            let _ = write(&*bell, &1_u64.to_ne_bytes());
        });
        Ok(Self { net, news })
    }

    /// The same for Android apps.
    pub fn for_apps(&self) -> Option<Connect> {
        self.net.for_apps()
    }

    /// Hands over what is new on both sides. True if the picture changes with it.
    pub fn exchange(&self, shell: &mut Shell) -> bool {
        let _ = read(&*self.news, &mut [0_u8; 8]);
        self.net.exchange(shell)
    }
}

impl AsFd for Net {
    fn as_fd(&self) -> BorrowedFd<'_> {
        self.news.as_fd()
    }
}
