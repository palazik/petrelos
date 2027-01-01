// SPDX-License-Identifier: GPL-3.0-or-later
//! Keyboards, mice and game controllers. Each connection has a thread of its own, from the first
//! word until the device is gone or it is told to stop.

mod attributes;
mod channel;
pub mod classic;
mod low_energy;
mod sdp;
mod uhid;

use std::io;
use std::os::fd::OwnedFd;
use std::sync::Arc;
use std::thread::{self, JoinHandle};

use crate::address::Address;
use crate::sys::Input;

/// What a thread has to say.
pub enum News {
    /// Its input arrives. Classic devices are asked for their description only once.
    Up(Option<Input>),
    /// Nothing more comes from this thread.
    Over(io::Result<()>),
}

pub enum Start {
    /// We call.
    Call,
    /// It has called: two connections, for control and for its reports.
    Called(OwnedFd, OwnedFd),
}

pub struct Job {
    pub own: Address,
    pub device: Address,
    pub name: String,
    /// From the last time.
    pub known: Option<Input>,
    pub start: Start,
}

/// A running thread.
pub struct Connection {
    stop: Arc<OwnedFd>,
    thread: Option<JoinHandle<()>>,
}

impl Connection {
    pub fn start(job: Job, tell: impl Fn(News) + Send + 'static) -> io::Result<Self> {
        let stop = Arc::new(crate::event()?);
        let theirs = stop.clone();
        let run = move || {
            let up = |input| tell(News::Up(input));
            let result = if job.device.low_energy() {
                low_energy::run(&job, &theirs, up)
            } else {
                classic::run(job, &theirs, up)
            };
            tell(News::Over(result));
        };
        let thread = thread::Builder::new().name("input".into()).spawn(run)?;
        Ok(Self {
            stop,
            thread: Some(thread),
        })
    }

    /// One that does nothing.
    #[cfg(test)]
    pub fn idle() -> Self {
        Self {
            stop: Arc::new(crate::event().unwrap()),
            thread: None,
        }
    }

    /// It ends soon, and says so.
    pub fn stop(&self) {
        crate::signal(&self.stop);
    }
}

/// Waits until the thread is done.
impl Drop for Connection {
    fn drop(&mut self) {
        self.stop();
        if let Some(thread) = self.thread.take() {
            let _ = thread.join();
        }
    }
}
