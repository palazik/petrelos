// SPDX-License-Identifier: GPL-3.0-or-later
//! The kernel's management of Bluetooth: commands go in, answers and events come out.
//!
//! Some of them carry keys. They stay in memory that is wiped, and are never printed.

use std::collections::VecDeque;
use std::fmt;
use std::io;
use std::os::fd::{AsFd, BorrowedFd, OwnedFd};
use std::time::{Duration, Instant};

use rustix::event::{PollFd, PollFlags, Timespec, poll};
use rustix::io::Errno;
use zeroize::Zeroizing;

use crate::address::Address;
use crate::sys;

/// Commands. The numbers are the kernel's.
pub mod command {
    pub const INDEX_LIST: u16 = 0x03;
    pub const INFO: u16 = 0x04;
    pub const POWERED: u16 = 0x05;
    pub const CONNECTABLE: u16 = 0x07;
    pub const BONDABLE: u16 = 0x09;
    pub const SIMPLE_PAIRING: u16 = 0x0b;
    pub const LOW_ENERGY: u16 = 0x0d;
    pub const CLASS: u16 = 0x0e;
    pub const NAME: u16 = 0x0f;
    pub const LOAD_LINK_KEYS: u16 = 0x12;
    pub const LOAD_LONG_TERM_KEYS: u16 = 0x13;
    pub const DISCONNECT: u16 = 0x14;
    pub const PIN: u16 = 0x16;
    pub const NO_PIN: u16 = 0x17;
    pub const ABILITIES: u16 = 0x18;
    pub const PAIR: u16 = 0x19;
    pub const CANCEL_PAIR: u16 = 0x1a;
    pub const UNPAIR: u16 = 0x1b;
    pub const CONFIRM: u16 = 0x1c;
    pub const DENY: u16 = 0x1d;
    pub const PASSKEY: u16 = 0x1e;
    pub const NO_PASSKEY: u16 = 0x1f;
    pub const DISCOVER: u16 = 0x23;
    pub const STOP_DISCOVERING: u16 = 0x24;
    pub const CONFIRM_NAME: u16 = 0x25;
    pub const SECURE_CONNECTIONS: u16 = 0x2d;
    pub const LOAD_IDENTITIES: u16 = 0x30;
    pub const ADD_DEVICE: u16 = 0x33;
    pub const REMOVE_DEVICE: u16 = 0x34;
    pub const DEVICE_FLAGS: u16 = 0x50;
}

/// Why the kernel did not do something.
#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub struct Status(pub u8);

impl Status {
    pub const FAILED: Self = Self(0x03);
    pub const CONNECT_FAILED: Self = Self(0x04);
    pub const AUTHENTICATION_FAILED: Self = Self(0x05);
    pub const TIMEOUT: Self = Self(0x08);
    pub const REJECTED: Self = Self(0x0b);
    pub const NOT_SUPPORTED: Self = Self(0x0c);
    pub const DISCONNECTED: Self = Self(0x0e);
}

impl fmt::Display for Status {
    fn fmt(&self, f: &mut fmt::Formatter) -> fmt::Result {
        let text = match self.0 {
            0x01 => "the kernel does not know this command",
            0x02 => "not connected",
            0x03 => "it failed",
            0x04 => "no connection",
            0x05 => "authentication failed",
            0x06 => "not paired",
            0x07 => "out of resources",
            0x08 => "no answer in time",
            0x09 => "already connected",
            0x0a => "busy",
            0x0b => "rejected",
            0x0c => "not supported",
            0x0d => "wrong values",
            0x0e => "disconnected",
            0x0f => "not switched on",
            0x10 => "cancelled",
            0x11 => "there is no such controller",
            0x12 => "switched off by rfkill",
            0x13 => "already paired",
            0x14 => "not permitted",
            code => return write!(f, "code {code}"),
        };
        write!(f, "{text}")
    }
}

/// A key as the kernel gives it and takes it back, with the address it belongs to. We never need to
/// look inside.
#[derive(Clone, PartialEq, Eq)]
pub struct Key<const N: usize>(Zeroizing<[u8; N]>);

pub type LinkKey = Key<25>;
pub type LongTermKey = Key<36>;
/// For finding out who is behind a made-up address.
pub type IdentityKey = Key<23>;

impl<const N: usize> Key<N> {
    fn read(bytes: &[u8]) -> Option<Self> {
        Some(Self(Zeroizing::new(bytes.try_into().ok()?)))
    }

    pub fn address(&self) -> Option<Address> {
        Address::read(&self.0[..])
    }

    pub fn bytes(&self) -> &[u8] {
        &self.0[..]
    }
}

impl LongTermKey {
    /// One device can have two: for when we connect, and for when it does.
    pub fn same_use(&self, other: &Self) -> bool {
        self.0[7..9] == other.0[7..9]
    }
}

/// Without the key itself.
impl<const N: usize> fmt::Debug for Key<N> {
    fn fmt(&self, f: &mut fmt::Formatter) -> fmt::Result {
        write!(f, "Key")
    }
}

/// What a device says about itself when it is found: a list of values with their kinds.
pub type Details = Vec<u8>;

#[derive(Debug, Clone, PartialEq, Eq)]
pub enum Event {
    /// A command is done.
    Done {
        command: u16,
        result: Result<(), Status>,
        data: Vec<u8>,
    },
    Added,
    Removed,
    Settings(u32),
    LinkKey {
        keep: bool,
        key: LinkKey,
    },
    LongTermKey {
        keep: bool,
        key: LongTermKey,
    },
    Identity {
        /// The address that it used until now.
        before: [u8; 6],
        key: IdentityKey,
    },
    Connected(Address, Details),
    Disconnected(Address, u8),
    ConnectFailed(Address, Status),
    /// It wants a PIN. Some want all 16 digits.
    WantsPin {
        address: Address,
        long: bool,
    },
    /// Both show this number, or one of them could not show any.
    WantsConfirmation {
        address: Address,
        number: Option<u32>,
    },
    WantsPasskey(Address),
    /// To be typed on the device.
    ShowPasskey(Address, u32),
    AuthenticationFailed(Address, Status),
    Found {
        address: Address,
        /// In dBm.
        signal: Option<i8>,
        flags: u32,
        details: Details,
    },
    Discovering(bool),
    Unpaired(Address),
}

fn short(bytes: &[u8]) -> Option<u16> {
    Some(u16::from_le_bytes(*bytes.first_chunk()?))
}

fn number(bytes: &[u8]) -> Option<u32> {
    Some(u32::from_le_bytes(*bytes.first_chunk()?))
}

fn details(bytes: &[u8]) -> Option<Details> {
    let length = short(bytes)?.into();
    Some(bytes.get(2..)?.get(..length)?.to_vec())
}

/// None for events that do not matter here, and for broken ones.
fn event(code: u16, data: &[u8]) -> Option<Event> {
    let address = || Address::read(data);
    let after = |at: usize| data.get(at..);
    let status = |at: usize| data.get(at).map(|code| Status(*code));
    Some(match code {
        0x01 | 0x02 => Event::Done {
            command: short(data)?,
            result: match status(2)? {
                Status(0) => Ok(()),
                status => Err(status),
            },
            data: after(3)?.to_vec(),
        },
        0x04 => Event::Added,
        0x05 => Event::Removed,
        0x06 => Event::Settings(number(data)?),
        0x09 => Event::LinkKey {
            keep: *data.first()? != 0,
            key: Key::read(after(1)?)?,
        },
        0x0a => Event::LongTermKey {
            keep: *data.first()? != 0,
            key: Key::read(after(1)?)?,
        },
        0x0b => Event::Connected(address()?, details(after(11)?)?),
        0x0c => Event::Disconnected(address()?, *data.get(7)?),
        0x0d => Event::ConnectFailed(address()?, status(7)?),
        0x0e => Event::WantsPin {
            address: address()?,
            long: *data.get(7)? != 0,
        },
        0x0f => Event::WantsConfirmation {
            address: address()?,
            number: if *data.get(7)? == 0 {
                Some(number(after(8)?)?)
            } else {
                None
            },
        },
        0x10 => Event::WantsPasskey(address()?),
        0x11 => Event::AuthenticationFailed(address()?, status(7)?),
        0x12 => Event::Found {
            address: address()?,
            // 127 means that it is not known.
            signal: Some(data.get(7)?.cast_signed()).filter(|signal| *signal != 127),
            flags: number(after(8)?)?,
            details: details(after(12)?)?,
        },
        0x13 => Event::Discovering(*data.get(1)? != 0),
        0x16 => Event::Unpaired(address()?),
        0x17 => Event::ShowPasskey(address()?, number(after(7)?)?),
        0x18 => Event::Identity {
            before: *after(1)?.first_chunk()?,
            key: Key::read(after(7)?)?,
        },
        _ => return None,
    })
}

/// A message with its header: the code, the controller, and the length of the rest.
fn message(code: u16, index: u16, contents: &[u8]) -> Zeroizing<Vec<u8>> {
    let length = u16::try_from(contents.len()).expect("commands are short");
    let head = [code, index, length].map(u16::to_le_bytes).concat();
    let mut message = Zeroizing::new(Vec::with_capacity(head.len() + contents.len()));
    message.extend(head);
    message.extend(contents);
    message
}

fn refused(command: u16, status: Status) -> io::Error {
    io::Error::other(format!(
        "the kernel refuses command {command:#04x}: {status}"
    ))
}

pub const NO_INDEX: u16 = 0xffff;

/// One controller, through the kernel's management socket.
pub struct Manager {
    fd: OwnedFd,
    pub index: u16,
    /// Arrived while an answer was waited for.
    early: VecDeque<Event>,
    buffer: Zeroizing<Vec<u8>>,
}

/// What a controller says about itself.
#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub struct Info {
    pub address: [u8; 6],
    pub supported: u32,
    pub current: u32,
}

pub const POWERED: u32 = 1;
pub const CLASSIC: u32 = 1 << 7;
pub const LOW_ENERGY: u32 = 1 << 9;

impl Manager {
    pub fn open(index: u16) -> io::Result<Self> {
        Ok(Self {
            fd: sys::control()?,
            index,
            early: VecDeque::new(),
            buffer: Zeroizing::new(vec![0; 1 << 16]),
        })
    }

    /// One that nobody listens to, so it takes no command.
    #[cfg(test)]
    pub fn deaf() -> Self {
        let (ours, _) = std::os::unix::net::UnixDatagram::pair().unwrap();
        ours.set_nonblocking(true).unwrap();
        Self {
            fd: ours.into(),
            index: 0,
            early: VecDeque::new(),
            buffer: Zeroizing::new(vec![0; 64]),
        }
    }

    /// Without waiting for the answer, which comes as an event.
    pub fn send(&self, command: u16, contents: &[u8]) -> io::Result<()> {
        self.send_to(self.index, command, contents)
    }

    fn send_to(&self, index: u16, command: u16, contents: &[u8]) -> io::Result<()> {
        rustix::io::write(&self.fd, &message(command, index, contents))?;
        Ok(())
    }

    /// The next event of our controller, if one has arrived.
    fn receive(&mut self) -> io::Result<Option<Event>> {
        loop {
            let got = match rustix::io::read(&self.fd, &mut self.buffer[..]) {
                Ok(got) => got,
                Err(Errno::AGAIN) => return Ok(None),
                Err(Errno::INTR) => continue,
                Err(error) => return Err(error.into()),
            };
            let Some((head, data)) = self.buffer[..got].split_first_chunk::<6>() else {
                continue;
            };
            let [a, b, c, d, ..] = *head;
            let index = u16::from_le_bytes([c, d]);
            if (index == self.index || index == NO_INDEX)
                && let Some(event) = event(u16::from_le_bytes([a, b]), data)
            {
                return Ok(Some(event));
            }
        }
    }

    /// Everything that has arrived. Never waits.
    pub fn events(&mut self) -> io::Result<Vec<Event>> {
        let mut events: Vec<_> = self.early.drain(..).collect();
        while let Some(event) = self.receive()? {
            events.push(event);
        }
        Ok(events)
    }

    fn wait(&self, until: Instant) -> io::Result<()> {
        let left = until.saturating_duration_since(Instant::now());
        if left.is_zero() {
            return Err(io::ErrorKind::TimedOut.into());
        }
        let left = Timespec {
            tv_sec: left.as_secs().try_into().unwrap_or(i64::MAX),
            tv_nsec: left.subsec_nanos().into(),
        };
        match poll(&mut [PollFd::new(&self.fd, PollFlags::IN)], Some(&left)) {
            Ok(_) | Err(Errno::INTR) => Ok(()),
            Err(error) => Err(error.into()),
        }
    }

    fn request_at(
        &mut self,
        index: u16,
        command: u16,
        contents: &[u8],
    ) -> io::Result<Result<Vec<u8>, Status>> {
        self.send_to(index, command, contents)?;
        // Switching on takes the longest: dozens of commands for the chip.
        let until = Instant::now() + Duration::from_secs(15);
        loop {
            match self.receive()? {
                Some(Event::Done {
                    command: done,
                    result,
                    data,
                }) if done == command => return Ok(result.map(|()| data)),
                Some(event) => self.early.push_back(event),
                None => self.wait(until)?,
            }
        }
    }

    /// Sends it and waits for the answer.
    pub fn request(&mut self, command: u16, contents: &[u8]) -> io::Result<Vec<u8>> {
        self.request_at(self.index, command, contents)?
            .map_err(|status| refused(command, status))
    }

    /// For what not every chip can do.
    pub fn request_if_supported(&mut self, command: u16, contents: &[u8]) -> io::Result<bool> {
        match self.request_at(self.index, command, contents)? {
            Ok(_) => Ok(true),
            Err(Status::NOT_SUPPORTED) => Ok(false),
            Err(status) => Err(refused(command, status)),
        }
    }

    /// Waits until the kernel has made friends with the controller.
    pub fn wait_for_controller(&mut self, patience: Duration) -> io::Result<()> {
        let until = Instant::now() + patience;
        loop {
            let list = self.request_at(NO_INDEX, command::INDEX_LIST, &[])?;
            let list = list.map_err(|status| refused(command::INDEX_LIST, status))?;
            let mut numbers = list.chunks_exact(2).skip(1).filter_map(short);
            if numbers.any(|number| number == self.index) {
                return Ok(());
            }
            self.wait(until)?;
            // Whatever woke us is not needed: nothing has been asked for yet.
            while self.receive()?.is_some() {}
        }
    }

    pub fn info(&mut self) -> io::Result<Info> {
        let data = self.request(command::INFO, &[])?;
        let info = || {
            Some(Info {
                address: *data.first_chunk()?,
                supported: number(data.get(9..)?)?,
                current: number(data.get(13..)?)?,
            })
        };
        info().ok_or_else(|| io::Error::other("the kernel's answer is too short"))
    }
}

impl AsFd for Manager {
    fn as_fd(&self) -> BorrowedFd<'_> {
        self.fd.as_fd()
    }
}

/// The contents of `command::NAME`.
pub fn name(name: &str) -> Vec<u8> {
    let mut bytes = vec![0; 249 + 11];
    let end = name.floor_char_boundary(248);
    bytes[..end].copy_from_slice(&name.as_bytes()[..end]);
    bytes
}

#[cfg(test)]
mod tests {
    use super::*;

    const WHO: [u8; 7] = [1, 2, 3, 4, 5, 6, 1];

    fn who() -> Address {
        Address::read(&WHO).unwrap()
    }

    #[test]
    fn events_are_read() {
        let read = |code, parts: &[&[u8]]| event(code, &parts.concat());
        assert_eq!(
            read(0x01, &[&[0x19, 0, 5], &WHO]),
            Some(Event::Done {
                command: command::PAIR,
                result: Err(Status::AUTHENTICATION_FAILED),
                data: WHO.into(),
            })
        );
        assert_eq!(
            read(0x0b, &[&WHO, &[0; 4], &[2, 0], &[1, 6]]),
            Some(Event::Connected(who(), vec![1, 6]))
        );
        let found = |signal: i8| read(0x12, &[&WHO, &[signal as u8, 1, 0, 0, 0, 1, 0, 9]]);
        let expected = |signal| Event::Found {
            address: who(),
            signal,
            flags: 1,
            details: vec![9],
        };
        assert_eq!(found(-60), Some(expected(Some(-60))));
        assert_eq!(found(127), Some(expected(None)));
        let confirm = |hint| read(0x0f, &[&WHO, &[hint, 0x40, 0xe2, 1, 0]]);
        let expected = |number| Event::WantsConfirmation {
            address: who(),
            number,
        };
        assert_eq!(confirm(0), Some(expected(Some(123_456))));
        assert_eq!(confirm(1), Some(expected(None)));
        assert_eq!(
            read(0x17, &[&WHO, &[7, 0, 0, 0, 0]]),
            Some(Event::ShowPasskey(who(), 7))
        );
    }

    #[test]
    fn broken_events_are_left_out() {
        for code in 0..0x40 {
            for length in 0..48 {
                for value in [0, 1, 0x7f, 0xff] {
                    let _ = event(code, &vec![value; length]);
                }
            }
        }
        // The list is longer than the message.
        assert_eq!(event(0x0b, &[&WHO[..], &[0; 4], &[3, 0, 1]].concat()), None);
        assert_eq!(event(0x09, &[0; 25]), None);
    }

    #[test]
    fn keys_are_not_printed() {
        let secret = [&WHO[..], &[4], &[0xab; 16], &[0]].concat();
        let event = event(0x09, &[&[1], &secret[..]].concat()).unwrap();
        let Event::LinkKey { keep: true, key } = &event else {
            panic!()
        };
        assert_eq!(key.address(), Some(who()));
        assert_eq!(key.bytes(), secret);
        assert_eq!(format!("{event:?}"), "LinkKey { keep: true, key: Key }");
    }

    #[test]
    fn messages_have_a_header() {
        assert_eq!(*message(0x19, 2, &[7, 8]), [0x19, 0, 2, 0, 2, 0, 7, 8]);
        assert_eq!(name("ab").len(), 260);
        let long = name(&"é".repeat(200));
        assert!(str::from_utf8(&long[..248]).is_ok());
        assert_eq!(long[248..], [0; 12]);
    }
}
