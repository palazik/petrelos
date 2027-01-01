// SPDX-License-Identifier: GPL-3.0-or-later
//! Asks the fuel gauge through the audio processor, which looks after the battery on this phone.
//!
//! Only questions are ever sent. The same channel takes orders too, for charging and for cutting the
//! battery off, so nothing here can make any other message than `question` does.

use std::fs::{self, File, OpenOptions};
use std::io::{self, Read, Write};
use std::os::unix::fs::OpenOptionsExt;
use std::path::Path;
use std::time::{Duration, Instant};

use rustix::event::{PollFd, PollFlags, Timespec, poll};

use crate::{Battery, State};

const CHANNEL: &str = "PMIC_RTR_ADSP_APPS";
/// The kernel's driver that hands a channel to a program.
const DRIVER: &str = "rpmsg_chrdev";
const OWNER: u32 = 32778;
const REQUEST: u32 = 1;
const GET_BATTERY: u32 = 0x30;
const PATIENCE: Duration = Duration::from_millis(500);

/// What can be asked, by the firmware's numbers.
#[derive(Clone, Copy)]
enum Property {
    Status = 0,
    Capacity = 4,
    Voltage = 7,
    Temperature = 12,
}

pub struct Gauge(File);

impl Gauge {
    /// `None` while the audio processor does not run, or has not opened the channel yet.
    pub fn open() -> io::Result<Option<Self>> {
        let bus = Path::new("/sys/bus/rpmsg");
        let Some(channel) = crate::entries(&bus.join("devices"))
            .find(|device| crate::text(&device.join("name")).as_deref() == Some(CHANNEL))
        else {
            return Ok(None);
        };
        if !channel.join("driver").exists() {
            let name = channel.file_name().unwrap_or_default().as_encoded_bytes();
            fs::write(channel.join("driver_override"), DRIVER)?;
            fs::write(bus.join("drivers").join(DRIVER).join("bind"), name)?;
        }
        let device = crate::entries(&channel.join("rpmsg"))
            .find_map(|node| Some(Path::new("/dev").join(node.file_name()?)))
            .ok_or_else(|| io::Error::other("another driver has the battery's channel"))?;
        let nonblock = rustix::fs::OFlags::NONBLOCK.bits().cast_signed();
        let file = OpenOptions::new()
            .read(true)
            .write(true)
            .custom_flags(nonblock)
            .open(device)?;
        Ok(Some(Self(file)))
    }

    /// Asks for everything. This can take a second or two if the firmware is silent.
    pub fn battery(&mut self) -> io::Result<Battery> {
        let percent = self.ask(Property::Capacity)?;
        Ok(Battery {
            percent: percent.and_then(level),
            state: self.ask(Property::Status)?.and_then(state),
            // In microvolts.
            millivolts: self
                .ask(Property::Voltage)?
                .and_then(|value| crate::positive(i64::from(value) / 1000)),
            // In hundredths of a degree.
            celsius: self
                .ask(Property::Temperature)?
                .map(|value| value.cast_signed() as f32 / 100.0)
                .filter(|value| (-40.0..120.0).contains(value)),
            ..Battery::default()
        })
    }

    /// `None` if the firmware refuses, or does not answer in time.
    fn ask(&mut self, property: Property) -> io::Result<Option<u32>> {
        let end = Instant::now() + PATIENCE;
        let mut message = [0; 1024];
        // What came too late for an earlier question is no answer to this one.
        while Instant::now() < end && self.receive(&mut message)?.is_some_and(|got| got > 0) {}
        self.0.write_all(&question(property))?;
        // Messages about other things arrive on their own, and may never end.
        loop {
            let left = end.saturating_duration_since(Instant::now());
            if left.is_zero() || !self.wait(left)? {
                return Ok(None);
            }
            if let Some(length) = self.receive(&mut message)?
                && let Some(answer) = answer(&message[..length], property)
            {
                return Ok(answer);
            }
        }
    }

    /// The length of the next message, if there is one.
    fn receive(&mut self, message: &mut [u8]) -> io::Result<Option<usize>> {
        match self.0.read(message) {
            Err(error) if error.kind() == io::ErrorKind::WouldBlock => Ok(None),
            result => result.map(Some),
        }
    }

    fn wait(&self, time: Duration) -> io::Result<bool> {
        let time = Timespec::try_from(time).map_err(io::Error::other)?;
        let mut files = [PollFd::new(&self.0, PollFlags::IN)];
        match poll(&mut files, Some(&time)) {
            Err(rustix::io::Errno::INTR) => Ok(true),
            result => Ok(result? > 0),
        }
    }
}

/// Owner, type, what to do, which battery, which property, and a value that a question leaves empty.
fn question(property: Property) -> [u8; 24] {
    let mut message = [0; 24];
    let words = [OWNER, REQUEST, GET_BATTERY, 0, property as u32, 0];
    for (bytes, word) in message.chunks_exact_mut(4).zip(words) {
        bytes.copy_from_slice(&word.to_le_bytes());
    }
    message
}

/// The outer `None`: this message is not the answer. The inner one: the firmware refuses.
fn answer(message: &[u8], property: Property) -> Option<Option<u32>> {
    if message.len() != 24 {
        return None;
    }
    let word = |i: usize| u32::from_le_bytes(std::array::from_fn(|byte| message[i * 4 + byte]));
    let ours = word(0) == OWNER && word(1) == REQUEST && word(2) == GET_BATTERY;
    (ours && word(3) == property as u32).then(|| (word(5) == 0).then(|| word(4)))
}

/// From hundredths of a percent.
fn level(value: u32) -> Option<u8> {
    u8::try_from(value.checked_add(50)? / 100)
        .ok()
        .filter(|level| *level <= 100)
}

fn state(value: u32) -> Option<State> {
    match value {
        1 => Some(State::Charging),
        2 => Some(State::Discharging),
        3 => Some(State::NotCharging),
        4 => Some(State::Full),
        _ => None,
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use std::os::fd::OwnedFd;
    use std::os::unix::net::UnixDatagram;

    fn message(words: [u32; 6]) -> Vec<u8> {
        words.iter().flat_map(|word| word.to_le_bytes()).collect()
    }

    /// Plays the firmware: every question gets these answers, after a message nobody asked for.
    fn firmware(reply: impl Fn(u32) -> Option<(u32, u32)> + Send + 'static) -> Gauge {
        let (ours, theirs) = UnixDatagram::pair().unwrap();
        ours.set_nonblocking(true).unwrap();
        std::thread::spawn(move || {
            let mut asked = [0; 64];
            while let Ok(length @ 1..) = theirs.recv(&mut asked) {
                assert_eq!(asked[..12], message([OWNER, 1, 0x30, 0, 0, 0])[..12]);
                assert_eq!(length, 24);
                let property = u32::from(asked[16]);
                let _ = theirs.send(&message([OWNER, 2, 7, 0x30, 0, 0])[..20]);
                if let Some((value, refused)) = reply(property) {
                    let _ = theirs.send(&message([OWNER, 1, 0x30, property, value, refused]));
                }
            }
        });
        Gauge(File::from(OwnedFd::from(ours)))
    }

    #[test]
    fn asks_and_understands() {
        let mut gauge = firmware(|property| match property {
            0 => Some((1, 0)),
            4 => Some((6_449, 0)),
            7 => Some((4_020_000, 0)),
            12 => Some((3_160, 0)),
            _ => None,
        });
        let battery = gauge.battery().unwrap();
        assert_eq!(battery.percent, Some(64));
        assert_eq!(battery.state, Some(State::Charging));
        assert_eq!(battery.millivolts, Some(4020));
        assert_eq!(battery.celsius, Some(31.6));
    }

    #[test]
    fn a_firmware_that_only_talks_about_other_things_gives_nothing() {
        let (ours, theirs) = UnixDatagram::pair().unwrap();
        ours.set_nonblocking(true).unwrap();
        // Until the gauge is gone.
        std::thread::spawn(move || while theirs.send(&[7; 20]).is_ok() {});
        let mut gauge = Gauge(File::from(OwnedFd::from(ours)));
        let start = Instant::now();
        assert_eq!(gauge.ask(Property::Capacity).unwrap(), None);
        assert!(start.elapsed() < PATIENCE * 4, "{:?}", start.elapsed());
    }

    #[test]
    fn an_answer_that_came_too_late_is_not_taken() {
        let (ours, theirs) = UnixDatagram::pair().unwrap();
        ours.set_nonblocking(true).unwrap();
        let answer = |value| message([OWNER, 1, 0x30, Property::Capacity as u32, value, 0]);
        theirs.send(&answer(9_000)).unwrap();
        std::thread::spawn(move || {
            let _ = theirs.recv(&mut [0; 64]);
            let _ = theirs.send(&answer(2_000));
        });
        let mut gauge = Gauge(File::from(OwnedFd::from(ours)));
        assert_eq!(gauge.ask(Property::Capacity).unwrap(), Some(2_000));
    }

    #[test]
    fn a_silent_or_refusing_firmware_gives_nothing() {
        let mut gauge = firmware(|property| (property != 4).then_some((5, 1)));
        assert_eq!(gauge.battery().unwrap(), Battery::default());
        assert_eq!(level(20_000), None);
        assert_eq!(level(u32::MAX), None);
    }
}
