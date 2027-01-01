// SPDX-License-Identifier: GPL-3.0-or-later
//! What the keys at the side mean. They are heard of late when a picture takes long, so everything
//! goes by the times of the events.

use std::time::{Duration, Instant};

use petrel_input::{Key, KeyEvent};

/// What the power key did.
#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum Press {
    Short,
    /// It may still be down.
    Long,
    /// Together with volume down.
    Both,
}

/// A key held for this long is not a press any more.
const LONG: Duration = Duration::from_millis(500);

#[derive(Default)]
pub struct Buttons {
    /// Since when the power key is down, as long as nothing came of it.
    held: Option<Instant>,
    /// Volume down is down.
    low: bool,
}

impl Buttons {
    /// Whether it has to be looked at soon without any event.
    pub fn is_held(&self) -> bool {
        self.held.is_some()
    }

    /// Nothing comes of a press that began. True if there was one.
    pub fn forget(&mut self) -> bool {
        self.held.take().is_some()
    }

    /// All presses in `events`, in order. `stops` is asked at each key that goes down, and says
    /// whether that was all it does.
    pub fn take(
        &mut self,
        events: Vec<KeyEvent>,
        now: Instant,
        mut stops: impl FnMut() -> bool,
    ) -> Vec<Press> {
        let mut presses = Vec::new();
        for event in events {
            presses.extend(self.long(event.time));
            let low = event.key == Key::VolumeDown;
            if low {
                self.low = event.pressed;
            }
            if event.pressed && stops() {
                continue;
            }
            let both = low && self.is_held() || event.key == Key::Power && self.low;
            if event.pressed && both {
                // Whichever came first. Letting go of them does nothing more.
                self.held = None;
                presses.push(Press::Both);
            } else if event.key == Key::Power {
                if event.pressed {
                    self.held = Some(event.time);
                } else if self.forget() {
                    presses.push(Press::Short);
                }
            }
        }
        presses.extend(self.long(now));
        presses
    }

    fn long(&mut self, now: Instant) -> Option<Press> {
        let long = |since: Instant| now.saturating_duration_since(since) >= LONG;
        self.held.take_if(|since| long(*since)).map(|_| Press::Long)
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use Press::{Both, Long, Short};

    const POWER: Key = Key::Power;
    const LOW: Key = Key::VolumeDown;

    /// What comes of events at these milliseconds, all heard of at `now`.
    fn presses(buttons: &mut Buttons, events: &[(u64, Key, bool)], now: u64) -> Vec<Press> {
        let start = Instant::now();
        let at = |time| start + Duration::from_millis(time);
        let event = |&(time, key, pressed)| KeyEvent {
            key,
            pressed,
            time: at(time),
        };
        buttons.take(events.iter().map(event).collect(), at(now), || false)
    }

    #[test]
    fn a_late_look_changes_nothing() {
        let mut buttons = Buttons::default();
        let press = [(0, POWER, true), (100, POWER, false)];
        assert_eq!(presses(&mut buttons, &press, 800), [Short]);
        let press = [(0, POWER, true), (600, POWER, false)];
        assert_eq!(presses(&mut buttons, &press, 800), [Long]);
        let twice = [
            (0, POWER, true),
            (100, POWER, false),
            (250, POWER, true),
            (330, POWER, false),
        ];
        assert_eq!(presses(&mut buttons, &twice, 800), [Short, Short]);
        let then = [(0, POWER, true), (600, POWER, false), (700, LOW, true)];
        assert_eq!(presses(&mut buttons, &then, 800), [Long]);
        assert!(!buttons.is_held());
    }

    #[test]
    fn a_held_key_is_long_once() {
        let mut buttons = Buttons::default();
        assert_eq!(presses(&mut buttons, &[(0, POWER, true)], 499), []);
        assert!(buttons.is_held());
        assert!(buttons.forget());
        assert_eq!(presses(&mut buttons, &[(0, POWER, true)], 500), [Long]);
        assert!(!buttons.is_held());
        assert_eq!(presses(&mut buttons, &[(900, POWER, false)], 900), []);
    }

    #[test]
    fn two_keys_together() {
        for (first, second) in [(POWER, LOW), (LOW, POWER)] {
            let mut buttons = Buttons::default();
            let events = [
                (0, first, true),
                (80, second, true),
                (200, first, false),
                (220, second, false),
            ];
            assert_eq!(presses(&mut buttons, &events, 900), [Both]);
        }
    }

    #[test]
    fn a_key_that_stops_something_does_nothing_else() {
        let (mut buttons, now) = (Buttons::default(), Instant::now());
        let event = |pressed| KeyEvent {
            key: POWER,
            pressed,
            time: now,
        };
        assert_eq!(buttons.take(vec![event(true)], now, || true), []);
        assert_eq!(buttons.take(vec![event(false)], now, || false), []);
    }
}
