// SPDX-License-Identifier: GPL-3.0-or-later
//! Wi-Fi, from the scan to the address, with nothing but the kernel below.
//!
//! The driver authenticates and associates by itself ("full MAC"). This crate does the rest: the
//! WPA2 handshake, the keys, DHCP, the route and the name servers, and it comes back after a lost
//! connection. A thread of its own does all that, so no call here waits for a network.
//!
//! Passwords and keys stay in memory. They are not logged and not written anywhere.

mod crypto;
mod dhcp;
mod elements;
mod handshake;
mod netlink;
mod nl80211;
mod route;
mod sys;
mod time;
pub mod tool;
mod worker;

use std::fmt;
use std::os::fd::{AsFd, BorrowedFd, OwnedFd};
use std::sync::mpsc::{self, Sender};
use std::sync::{Arc, Mutex, PoisonError};
use std::thread::{self, JoinHandle};

use rustix::event::{EventfdFlags, eventfd};

#[derive(Debug, Clone, Copy, PartialEq, Eq, PartialOrd, Ord)]
pub enum Security {
    Open,
    /// WPA2 with a password.
    Personal,
    /// WPA3 only, with user names, or too old to be safe.
    Unsupported,
}

/// All access points with the same name and security are one network.
#[derive(Debug, Clone, PartialEq, Eq)]
pub struct Network {
    /// Names are any bytes; those that are no text are written as `\xff`.
    pub name: String,
    /// 0 to 4
    pub bars: u8,
    pub security: Security,
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub enum Problem {
    WrongPassword,
    /// It is not there, or too far away.
    NoAnswer,
    /// Connected, but nobody gives out addresses.
    NoAddress,
    Failed(String),
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub enum Link {
    None,
    Joining(String),
    Joined {
        name: String,
        bars: u8,
        address: String,
    },
    /// If it was joined before, it is still being tried, with pauses.
    Problem {
        name: String,
        problem: Problem,
    },
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct State {
    /// There is a Wi-Fi device.
    pub present: bool,
    pub on: bool,
    pub scanning: bool,
    /// The strongest first.
    pub networks: Vec<Network>,
    pub link: Link,
    /// The clock was set by the internet, or was right already, since this program started.
    pub timed: bool,
}

#[derive(Clone, PartialEq, Eq)]
pub enum Command {
    /// Off at the start. The network that was joined last is joined again.
    On(bool),
    Scan,
    Join {
        name: String,
        /// None for an open network. With a password no open network is joined, even if it has the
        /// right name.
        password: Option<String>,
    },
    /// Also forgets the network.
    Leave,
}

/// Without the password.
impl fmt::Debug for Command {
    fn fmt(&self, f: &mut fmt::Formatter) -> fmt::Result {
        match self {
            Command::On(on) => write!(f, "On({on})"),
            Command::Scan => write!(f, "Scan"),
            Command::Join { name, .. } => write!(f, "Join({name:?})"),
            Command::Leave => write!(f, "Leave"),
        }
    }
}

/// What the thread and the interface have in common.
struct Shared {
    /// The state, and whether it was not fetched yet.
    state: Mutex<(State, bool)>,
    /// Readable when it was not fetched yet.
    changed: OwnedFd,
    /// Tells the thread that there is a command.
    wake: OwnedFd,
}

impl Shared {
    fn publish(&self, state: State) {
        let mut shared = self.state.lock().unwrap_or_else(PoisonError::into_inner);
        if shared.0 != state {
            *shared = (state, true);
            signal(&self.changed);
        }
    }
}

fn signal(event: &OwnedFd) {
    // It can only fail if it is readable already.
    let _ = rustix::io::write(event, &1u64.to_ne_bytes());
}

fn clear(event: &OwnedFd) {
    // It fails if nothing was signalled.
    let _ = rustix::io::read(event, &mut [0; 8]);
}

/// Wi-Fi on `wlan0`. It is readable (for `poll`) when `state` has something new. Dropping it
/// disconnects.
pub struct Wifi {
    shared: Arc<Shared>,
    /// None only while it is dropped.
    commands: Option<Sender<Command>>,
    thread: Option<JoinHandle<()>>,
}

impl Wifi {
    /// The device may appear later.
    pub fn start() -> Self {
        let event = || {
            let flags = EventfdFlags::CLOEXEC | EventfdFlags::NONBLOCK;
            eventfd(0, flags).expect("two descriptors are free when the program starts")
        };
        let state = State {
            present: false,
            on: false,
            scanning: false,
            networks: Vec::new(),
            link: Link::None,
            timed: false,
        };
        let shared = Arc::new(Shared {
            state: Mutex::new((state, true)),
            changed: event(),
            wake: event(),
        });
        signal(&shared.changed);
        let (commands, received) = mpsc::channel();
        let theirs = shared.clone();
        let thread = thread::Builder::new()
            .name("wifi".into())
            .spawn(move || {
                if let Err(error) = worker::run(&theirs, &received) {
                    eprintln!("wifi: stopped: {error}");
                }
            })
            .inspect_err(|error| eprintln!("wifi: no thread: {error}"))
            .ok();
        Self {
            shared,
            commands: Some(commands),
            thread,
        }
    }

    pub fn send(&self, command: Command) {
        if let Some(commands) = &self.commands {
            // Without a listener the state says that there is no Wi-Fi.
            let _ = commands.send(command);
            signal(&self.shared.wake);
        }
    }

    /// Only if it changed since the last call. The first call always has one.
    pub fn state(&self) -> Option<State> {
        let mut shared = self
            .shared
            .state
            .lock()
            .unwrap_or_else(PoisonError::into_inner);
        clear(&self.shared.changed);
        std::mem::take(&mut shared.1).then(|| shared.0.clone())
    }
}

impl AsFd for Wifi {
    fn as_fd(&self) -> BorrowedFd<'_> {
        self.shared.changed.as_fd()
    }
}

impl Drop for Wifi {
    fn drop(&mut self) {
        self.commands = None;
        signal(&self.shared.wake);
        if let Some(thread) = self.thread.take() {
            let _ = thread.join();
        }
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn passwords_are_not_printed() {
        let password = Some("a secret".into());
        let join = Command::Join {
            name: "Home".into(),
            password,
        };
        assert_eq!(format!("{join:?}"), "Join(\"Home\")");
    }

    #[test]
    fn the_first_state_is_there_at_once() {
        let wifi = Wifi::start();
        assert!(wifi.state().is_some());
        // Not switched on, so it changes nothing on this machine.
        drop(wifi);
    }
}
