// SPDX-License-Identifier: GPL-3.0-or-later
//! Fingers on the touch panel, the phone's own keys, and keyboards and mice from outside, through the kernel's evdev interface.

mod desk;
mod keys;

pub use desk::{Desk, DeskEvent, Stroke};
pub use keys::{Key, KeyEvent, Keys, PowerKey};

use std::io;
use std::os::fd::{AsFd, BorrowedFd};
use std::time::{Duration, Instant, SystemTime};

use evdev::{AbsoluteAxisCode, Device, EventSummary, SynchronizationCode};

/// A finger, in fractions of the panel: 0 to 1 from the left and from the top.
#[derive(Debug, Clone, Copy, PartialEq)]
pub struct Finger {
    pub slot: usize,
    pub x: f32,
    pub y: f32,
}

/// All fingers that are on the panel at one moment.
#[derive(Debug, Clone, PartialEq)]
pub struct Report {
    /// When the kernel got it.
    pub time: Instant,
    pub fingers: Vec<Finger>,
}

/// Movements closer together than this become one. A finger that comes or goes never does.
const TOGETHER: Duration = Duration::from_millis(8);

pub struct Touch {
    device: Device,
    tracker: Tracker,
}

impl Touch {
    pub fn open() -> io::Result<Self> {
        for (_, device) in evdev::enumerate() {
            if !desk::is_outside(&device)
                && let Some(tracker) = Tracker::new(&device)?
            {
                device.set_nonblocking(true)?;
                return Ok(Self { device, tracker });
            }
        }
        Err(io::Error::new(
            io::ErrorKind::NotFound,
            "there is no touch panel",
        ))
    }

    pub fn name(&self) -> &str {
        self.device.name().unwrap_or("unnamed")
    }

    /// What happened since the last call, in order. Does not wait.
    pub fn reports(&mut self) -> io::Result<Vec<Report>> {
        let mut reports = Reports::default();
        let (wall, now) = (SystemTime::now(), Instant::now());
        loop {
            match self.device.fetch_events() {
                Ok(events) => {
                    for event in events {
                        if self.tracker.take(event.destructure()) {
                            let time = moment(event.timestamp(), wall, now);
                            reports.add(&self.tracker, time);
                        }
                    }
                }
                Err(error) if error.kind() == io::ErrorKind::WouldBlock => return Ok(reports.all),
                Err(error) => return Err(error),
            }
        }
    }

    /// The fingers after the last report.
    pub fn fingers(&self) -> impl Iterator<Item = Finger> {
        self.tracker.fingers()
    }
}

/// The kernel's times are wall clock times, which can jump later on. `wall` and `now` are the same
/// moment.
fn moment(time: SystemTime, wall: SystemTime, now: Instant) -> Instant {
    let age = wall.duration_since(time).unwrap_or_default();
    now.checked_sub(age).unwrap_or(now)
}

#[derive(Default)]
struct Reports {
    all: Vec<Report>,
    /// When the movements began that the last report stands for, if they are all that is in it.
    moves: Option<Instant>,
}

impl Reports {
    /// Adds what the tracker has just completed.
    fn add(&mut self, tracker: &Tracker, time: Instant) {
        let fingers = tracker.fingers().collect();
        let report = Report { time, fingers };
        let together = |since: Instant| time.saturating_duration_since(since) < TOGETHER;
        if tracker.moved
            && self.moves.is_some_and(together)
            && let Some(last) = self.all.last_mut()
        {
            *last = report;
            return;
        }
        self.moves = tracker.moved.then_some(time);
        self.all.push(report);
    }
}

/// Readable when `reports` has something to take in.
impl AsFd for Touch {
    fn as_fd(&self) -> BorrowedFd<'_> {
        self.device.as_fd()
    }
}

#[derive(Debug, Clone, Copy, Default)]
struct Slot {
    down: bool,
    x: i32,
    y: i32,
}

/// The kernel's multi-touch protocol B: events change the current slot, a report ends a frame.
struct Tracker {
    x: (i32, i32),
    y: (i32, i32),
    slot: usize,
    slots: Vec<Slot>,
    /// `slots` at the last report.
    reported: Vec<Slot>,
    /// In the last report no finger came or went.
    moved: bool,
}

impl Tracker {
    fn new(device: &Device) -> io::Result<Option<Self>> {
        let (mut x, mut y, mut slots) = (None, None, None);
        for (axis, info) in device.get_absinfo()? {
            match axis {
                AbsoluteAxisCode::ABS_MT_POSITION_X => x = Some((info.minimum(), info.maximum())),
                AbsoluteAxisCode::ABS_MT_POSITION_Y => y = Some((info.minimum(), info.maximum())),
                AbsoluteAxisCode::ABS_MT_SLOT => slots = Some(info.maximum()),
                _ => {}
            }
        }
        let (Some(x), Some(y), Some(last)) = (x, y, slots) else {
            return Ok(None);
        };
        Ok(Some(Self::with(
            x,
            y,
            usize::try_from(last).unwrap_or(0) + 1,
        )))
    }

    fn with(x: (i32, i32), y: (i32, i32), slots: usize) -> Self {
        Self {
            x,
            y,
            slot: 0,
            slots: vec![Slot::default(); slots],
            reported: vec![Slot::default(); slots],
            moved: true,
        }
    }

    /// Returns whether this event completed a report.
    fn take(&mut self, event: EventSummary) -> bool {
        match event {
            EventSummary::AbsoluteAxis(_, AbsoluteAxisCode::ABS_MT_SLOT, slot) => {
                self.slot = usize::try_from(slot).unwrap_or(usize::MAX);
            }
            EventSummary::AbsoluteAxis(_, axis, value) => {
                let Some(slot) = self.slots.get_mut(self.slot) else {
                    return false;
                };
                // Only a finger on the panel has a position. One that was there before the device
                // was opened gets no new tracking ID.
                match axis {
                    AbsoluteAxisCode::ABS_MT_TRACKING_ID => slot.down = value >= 0,
                    AbsoluteAxisCode::ABS_MT_POSITION_X => (slot.x, slot.down) = (value, true),
                    AbsoluteAxisCode::ABS_MT_POSITION_Y => (slot.y, slot.down) = (value, true),
                    _ => {}
                }
            }
            EventSummary::Synchronization(_, SynchronizationCode::SYN_REPORT, _) => {
                let mut pairs = self.slots.iter().zip(&self.reported);
                self.moved = pairs.all(|(now, before)| now.down == before.down);
                self.reported.clone_from(&self.slots);
                return true;
            }
            _ => {}
        }
        false
    }

    fn fingers(&self) -> impl Iterator<Item = Finger> {
        let fraction = |value: i32, (low, high): (i32, i32)| {
            let range = (high - low).max(1);
            ((value - low) as f32 / range as f32).clamp(0.0, 1.0)
        };
        let slots = self.reported.iter().enumerate();
        slots
            .filter(|(_, slot)| slot.down)
            .map(move |(index, slot)| Finger {
                slot: index,
                x: fraction(slot.x, self.x),
                y: fraction(slot.y, self.y),
            })
    }
}

#[cfg(test)]
mod tests {
    use evdev::{AbsoluteAxisEvent, SynchronizationEvent};

    use super::*;

    fn send(tracker: &mut Tracker, axis: AbsoluteAxisCode, value: i32) {
        let event = AbsoluteAxisEvent::new(axis, value);
        assert!(!tracker.take(EventSummary::AbsoluteAxis(event, axis, value)));
    }

    fn report(tracker: &mut Tracker) {
        let code = SynchronizationCode::SYN_REPORT;
        let event = SynchronizationEvent::new(code, 0);
        assert!(tracker.take(EventSummary::Synchronization(event, code, 0)));
    }

    #[test]
    fn sees_a_finger_that_was_already_down() {
        let mut tracker = Tracker::with((0, 100), (0, 200), 2);
        send(&mut tracker, AbsoluteAxisCode::ABS_MT_POSITION_X, 50);
        report(&mut tracker);
        assert_eq!(tracker.fingers().count(), 1);
        send(&mut tracker, AbsoluteAxisCode::ABS_MT_TRACKING_ID, -1);
        report(&mut tracker);
        assert_eq!(tracker.fingers().count(), 0);
    }

    /// The reports after these: milliseconds, and where the finger is, if it is down.
    fn reports(steps: &[(u64, Option<i32>)]) -> Vec<(u64, Vec<f32>)> {
        let mut tracker = Tracker::with((0, 100), (0, 100), 2);
        let (start, mut reports) = (Instant::now(), Reports::default());
        for &(time, x) in steps {
            match x {
                Some(x) => send(&mut tracker, AbsoluteAxisCode::ABS_MT_POSITION_X, x),
                None => send(&mut tracker, AbsoluteAxisCode::ABS_MT_TRACKING_ID, -1),
            }
            report(&mut tracker);
            reports.add(&tracker, start + Duration::from_millis(time));
        }
        let all = reports.all.into_iter().map(|report| {
            let time = (report.time - start).as_millis() as u64;
            (
                time,
                report
                    .fingers
                    .iter()
                    .map(|f| (f.x * 100.0).round())
                    .collect(),
            )
        });
        all.collect()
    }

    #[test]
    fn a_quick_tap_is_two_reports() {
        let tap = [(0, Some(50)), (3, None), (5, Some(20)), (7, None)];
        let all = reports(&tap);
        assert_eq!(
            all,
            [(0, vec![50.0]), (3, vec![]), (5, vec![20.0]), (7, vec![])]
        );
    }

    #[test]
    fn only_movements_become_one() {
        let mut steps = vec![(0, Some(10)), (4, Some(11)), (8, Some(12)), (11, Some(13))];
        steps.extend([(12, Some(14)), (16, Some(15)), (17, None), (18, None)]);
        // Where the finger came down and where it was last stay, and so does the newest movement.
        let all = reports(&steps);
        let expected = [
            (0, vec![10.0]),
            (11, vec![13.0]),
            (16, vec![15.0]),
            (17, vec![]),
            (18, vec![]),
        ];
        assert_eq!(all, expected);
    }

    #[test]
    fn times_of_the_wall_clock() {
        let (wall, now) = (SystemTime::now(), Instant::now());
        let before = Duration::from_millis(30);
        assert_eq!(moment(wall - before, wall, now), now - before);
        assert_eq!(moment(wall + before, wall, now), now, "the clock was set");
    }

    #[test]
    fn follows_two_fingers() {
        let mut tracker = Tracker::with((0, 100), (0, 200), 2);
        send(&mut tracker, AbsoluteAxisCode::ABS_MT_TRACKING_ID, 7);
        send(&mut tracker, AbsoluteAxisCode::ABS_MT_POSITION_X, 50);
        send(&mut tracker, AbsoluteAxisCode::ABS_MT_POSITION_Y, 50);
        assert_eq!(tracker.fingers().count(), 0, "not before the report");
        send(&mut tracker, AbsoluteAxisCode::ABS_MT_SLOT, 1);
        send(&mut tracker, AbsoluteAxisCode::ABS_MT_TRACKING_ID, 8);
        send(&mut tracker, AbsoluteAxisCode::ABS_MT_POSITION_X, 100);
        report(&mut tracker);
        let finger = |slot, x, y| Finger { slot, x, y };
        let fingers: Vec<_> = tracker.fingers().collect();
        assert_eq!(fingers, [finger(0, 0.5, 0.25), finger(1, 1.0, 0.0)]);

        send(&mut tracker, AbsoluteAxisCode::ABS_MT_SLOT, 0);
        send(&mut tracker, AbsoluteAxisCode::ABS_MT_TRACKING_ID, -1);
        // A slot the panel did not announce must not end the program.
        send(&mut tracker, AbsoluteAxisCode::ABS_MT_SLOT, 9);
        send(&mut tracker, AbsoluteAxisCode::ABS_MT_POSITION_X, 1);
        report(&mut tracker);
        let fingers: Vec<_> = tracker.fingers().collect();
        assert_eq!(fingers, [finger(1, 1.0, 0.0)]);
    }
}
