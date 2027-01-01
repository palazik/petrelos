// SPDX-License-Identifier: GPL-3.0-or-later
//! The power key and the volume keys.

use std::io;
use std::os::fd::{AsFd, BorrowedFd};
use std::time::{Instant, SystemTime};

use evdev::{Device, EventSummary, KeyCode};

use crate::desk::is_outside;
use crate::moment;

#[derive(Debug, Clone, Copy, PartialEq, Eq, Hash)]
pub enum Key {
    Power,
    VolumeUp,
    VolumeDown,
}

impl Key {
    const ALL: [Self; 3] = [Self::Power, Self::VolumeUp, Self::VolumeDown];

    fn code(self) -> KeyCode {
        match self {
            Self::Power => KeyCode::KEY_POWER,
            Self::VolumeUp => KeyCode::KEY_VOLUMEUP,
            Self::VolumeDown => KeyCode::KEY_VOLUMEDOWN,
        }
    }

    fn from_code(code: KeyCode) -> Option<Self> {
        Self::ALL.into_iter().find(|key| key.code() == code)
    }
}

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub struct KeyEvent {
    pub key: Key,
    /// False when it was let go.
    pub pressed: bool,
    /// When the kernel saw it.
    pub time: Instant,
}

/// The keys at the phone's side. Each is a device of its own there, so they are found by what they
/// can send.
pub struct Keys {
    devices: Vec<Source>,
}

struct Source {
    device: Device,
    held: Held,
}

impl Keys {
    pub fn open() -> io::Result<Self> {
        let mut devices = Vec::new();
        for (_, device) in evdev::enumerate() {
            let has = |keys: &evdev::AttributeSetRef<KeyCode>| {
                Key::ALL.iter().any(|key| keys.contains(key.code()))
            };
            if !is_outside(&device) && device.supported_keys().is_some_and(has) {
                device.set_nonblocking(true)?;
                let held = Held::default();
                devices.push(Source { device, held });
            }
        }
        if devices.is_empty() {
            return Err(io::Error::new(io::ErrorKind::NotFound, "there are no keys"));
        }
        Ok(Self { devices })
    }

    /// What happened since the last call, in order. Does not wait.
    pub fn events(&mut self) -> io::Result<Vec<KeyEvent>> {
        let mut found = Vec::new();
        let (wall, now) = (SystemTime::now(), Instant::now());
        for Source { device, held } in &mut self.devices {
            loop {
                match device.fetch_events() {
                    Ok(events) => {
                        for event in events {
                            let time = moment(event.timestamp(), wall, now);
                            found.extend(held.take(event.destructure(), time));
                        }
                    }
                    Err(error) if error.kind() == io::ErrorKind::WouldBlock => break,
                    Err(error) => return Err(error),
                }
            }
        }
        found.sort_by_key(|event| event.time);
        Ok(found)
    }

    /// Whether there is a device with this key.
    pub fn has(&self, key: Key) -> bool {
        self.devices.iter().any(|source| {
            let keys = source.device.supported_keys();
            keys.is_some_and(|keys| keys.contains(key.code()))
        })
    }

    /// One of them is readable when `events` has something to take in.
    pub fn fds(&self) -> impl Iterator<Item = BorrowedFd<'_>> {
        self.devices.iter().map(|source| source.device.as_fd())
    }
}

/// The keys of one device that are down.
#[derive(Default)]
struct Held(Vec<Key>);

impl Held {
    /// Only changes are events: the kernel also repeats a key that is held.
    fn take(&mut self, event: EventSummary, time: Instant) -> Option<KeyEvent> {
        let EventSummary::Key(_, code, value) = event else {
            return None;
        };
        let key = Key::from_code(code)?;
        let pressed = match value {
            0 => false,
            1 => true,
            _ => return None,
        };
        if pressed == self.0.contains(&key) {
            return None;
        }
        if pressed {
            self.0.push(key);
        } else {
            self.0.retain(|&other| other != key);
        }
        Some(KeyEvent { key, pressed, time })
    }
}

/// The power key alone, for programs that only count its presses.
pub struct PowerKey {
    device: Device,
}

impl PowerKey {
    pub fn open() -> io::Result<Self> {
        for (_, device) in evdev::enumerate() {
            let has = |keys: &evdev::AttributeSetRef<KeyCode>| keys.contains(KeyCode::KEY_POWER);
            if device.supported_keys().is_some_and(has) {
                device.set_nonblocking(true)?;
                return Ok(Self { device });
            }
        }
        Err(io::Error::new(
            io::ErrorKind::NotFound,
            "there is no power key",
        ))
    }

    /// How often it was pressed since the last call. Does not wait.
    pub fn presses(&mut self) -> io::Result<usize> {
        let mut presses = 0;
        loop {
            match self.device.fetch_events() {
                Ok(events) => {
                    presses += events
                        .filter(|event| {
                            matches!(
                                event.destructure(),
                                EventSummary::Key(_, KeyCode::KEY_POWER, 1)
                            )
                        })
                        .count();
                }
                Err(error) if error.kind() == io::ErrorKind::WouldBlock => return Ok(presses),
                Err(error) => return Err(error),
            }
        }
    }
}

/// Readable when `presses` has something to take in.
impl AsFd for PowerKey {
    fn as_fd(&self) -> BorrowedFd<'_> {
        self.device.as_fd()
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    fn take(held: &mut Held, code: KeyCode, value: i32) -> Option<(Key, bool)> {
        let event = EventSummary::Key(evdev::KeyEvent::new(code, value), code, value);
        let event = held.take(event, Instant::now())?;
        Some((event.key, event.pressed))
    }

    #[test]
    fn reports_changes_only() {
        let mut held = Held::default();
        let (up, down) = (KeyCode::KEY_VOLUMEUP, KeyCode::KEY_VOLUMEDOWN);
        assert_eq!(take(&mut held, up, 0), None, "it was not down");
        assert_eq!(take(&mut held, up, 1), Some((Key::VolumeUp, true)));
        assert_eq!(take(&mut held, up, 2), None, "autorepeat");
        assert_eq!(take(&mut held, up, 1), None, "it is down already");
        assert_eq!(take(&mut held, down, 1), Some((Key::VolumeDown, true)));
        assert_eq!(take(&mut held, up, 0), Some((Key::VolumeUp, false)));
        assert_eq!(take(&mut held, down, 0), Some((Key::VolumeDown, false)));
    }

    #[test]
    fn knows_three_keys() {
        let mut held = Held::default();
        assert_eq!(
            take(&mut held, KeyCode::KEY_POWER, 1),
            Some((Key::Power, true))
        );
        assert_eq!(take(&mut held, KeyCode::KEY_A, 1), None);
    }
}
