// SPDX-License-Identifier: GPL-3.0-or-later
//! Alarms: when they ring, and for how long.

use std::sync::atomic::{AtomicU32, Ordering};

const DAY: i64 = 86_400;
/// How many there can be.
pub(crate) const MOST: usize = 12;
/// An alarm that nobody stops comes back after this many seconds.
pub(crate) const SNOOZE: i64 = 600;
/// It gives up after ringing for this many seconds, so that it does not empty the battery.
const PATIENCE: f64 = 300.0;
/// The clock was set if it moved on by more seconds than this at once. Nothing rings because of that.
const JUMP: i64 = 150;

#[derive(Clone, Debug)]
pub(crate) struct Alarm {
    /// Tells it apart from the others as long as the interface runs.
    pub key: u32,
    /// Minutes after midnight.
    pub minute: u32,
    /// From Monday on. Without any it rings once.
    pub days: [bool; 7],
    pub on: bool,
    /// When it comes back after it was put off.
    pub again: Option<i64>,
}

/// 0 is Monday.
fn weekday(day: i64) -> usize {
    (day + 3).rem_euclid(7) as usize
}

/// Two that ring at the same times are the same.
impl PartialEq for Alarm {
    fn eq(&self, other: &Self) -> bool {
        let all = |own: &Self| (own.minute, own.days, own.on, own.again);
        all(self) == all(other)
    }
}

impl Alarm {
    pub fn new(minute: u32) -> Self {
        static MADE: AtomicU32 = AtomicU32::new(0);
        Self {
            key: MADE.fetch_add(1, Ordering::Relaxed),
            minute,
            days: [false; 7],
            on: true,
            again: None,
        }
    }

    pub fn repeats(&self) -> bool {
        self.days.contains(&true)
    }

    /// The next time it rings after `wall`, both in local time.
    pub fn next(&self, wall: i64) -> Option<i64> {
        if !self.on {
            return None;
        }
        let today = wall.div_euclid(DAY);
        let regular = (today..=today + 7)
            .filter(|&day| !self.repeats() || self.days[weekday(day)])
            .map(|day| day * DAY + i64::from(self.minute) * 60)
            .find(|&time| time > wall);
        let again = self.again.filter(|&time| time > wall);
        regular.into_iter().chain(again).min()
    }

    pub fn switch(&mut self, on: bool) {
        (self.on, self.again) = (on, None);
    }

    /// "Once", "Every day", "Mon, Wed"
    pub fn when(&self) -> String {
        const NAMES: [&str; 7] = ["Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"];
        match self.days {
            [false, false, false, false, false, false, false] => "Once".to_owned(),
            [true, true, true, true, true, true, true] => "Every day".to_owned(),
            [true, true, true, true, true, false, false] => "Weekdays".to_owned(),
            [false, false, false, false, false, true, true] => "Weekends".to_owned(),
            days => {
                let chosen = NAMES.iter().zip(days).filter(|day| day.1);
                chosen.map(|day| *day.0).collect::<Vec<_>>().join(", ")
            }
        }
    }
}

/// "in 7 h 20 min", from one time to another.
pub(crate) fn until(from: i64, to: i64) -> String {
    let minutes = (to - from + 59).div_euclid(60).max(0);
    let (days, hours, minutes) = (minutes / 1440, minutes / 60 % 24, minutes % 60);
    match (days, hours, minutes) {
        (0, 0, 0 | 1) => "in a minute".to_owned(),
        (0, 0, _) => format!("in {minutes} min"),
        (0, _, 0) => format!("in {hours} h"),
        (0, ..) => format!("in {hours} h {minutes} min"),
        (1, ..) => format!("in 1 day {hours} h"),
        _ => format!("in {days} days"),
    }
}

#[derive(Default)]
pub(crate) struct Alarms {
    pub list: Vec<Alarm>,
    pub rings: Option<Ring>,
}

/// What rings.
#[derive(Clone, Debug)]
pub(crate) struct Ring {
    /// What the newest one is set to.
    pub minute: u32,
    /// All that ring: another one can begin before the first one is stopped.
    pub keys: Vec<u32>,
    /// Since when, on the clock that never jumps.
    pub since: f64,
}

/// What came of looking at the clock.
#[derive(Debug, PartialEq, Eq)]
pub(crate) enum News {
    Nothing,
    Rings,
    /// This one rang for long enough, and nobody came.
    Missed(u32),
}

impl Alarms {
    /// The `i`th one rings, for tests.
    #[cfg(test)]
    pub fn ring(&mut self, i: usize, since: f64) {
        let alarm = &self.list[i];
        self.rings = Some(Ring {
            minute: alarm.minute,
            keys: vec![alarm.key],
            since,
        });
    }

    /// The clock went on from `before` to `wall`. `now` is the time on the clock that never jumps.
    pub fn check(&mut self, before: Option<i64>, wall: Option<i64>, now: f64) -> News {
        if let Some(ring) = &self.rings
            && now - ring.since > PATIENCE
        {
            let minute = ring.minute;
            self.stop();
            return News::Missed(minute);
        }
        let (Some(before), Some(wall)) = (before, wall) else {
            return News::Nothing;
        };
        if !(1..=JUMP).contains(&(wall - before)) {
            return News::Nothing;
        }
        let mut news = News::Nothing;
        for alarm in &mut self.list {
            if alarm.next(before).is_some_and(|time| time <= wall) {
                alarm.again = None;
                let before = self.rings.take().map(|ring| ring.keys);
                let mut keys = before.unwrap_or_default();
                keys.retain(|&key| key != alarm.key);
                keys.push(alarm.key);
                self.rings = Some(Ring {
                    minute: alarm.minute,
                    keys,
                    since: now,
                });
                news = News::Rings;
            }
        }
        news
    }

    /// Ends what rings. One that does not repeat is switched off.
    pub fn stop(&mut self) {
        for alarm in self.rang() {
            alarm.on &= alarm.repeats();
            alarm.again = None;
        }
    }

    /// Lets it ring again a little later.
    pub fn put_off(&mut self, wall: Option<i64>) {
        for alarm in self.rang().filter(|alarm| alarm.on) {
            alarm.again = wall.map(|wall| wall + SNOOZE);
        }
    }

    /// Those that rang. They do not any more.
    fn rang(&mut self) -> impl Iterator<Item = &mut Alarm> {
        let keys = self.rings.take().map_or(Vec::new(), |ring| ring.keys);
        let all = self.list.iter_mut();
        all.filter(move |alarm| keys.contains(&alarm.key))
    }

    /// The next time any of them rings.
    pub fn next(&self, wall: i64) -> Option<i64> {
        self.list.iter().filter_map(|alarm| alarm.next(wall)).min()
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    /// Thursday, 31 December 2026, midnight.
    const THURSDAY: i64 = 1_798_675_200;

    fn at(day: i64, hour: i64, minute: i64) -> i64 {
        THURSDAY + day * DAY + hour * 3600 + minute * 60
    }

    #[test]
    fn the_next_time() {
        let mut alarm = Alarm::new(7 * 60);
        assert_eq!(alarm.next(at(0, 6, 59)), Some(at(0, 7, 0)));
        assert_eq!(alarm.next(at(0, 7, 0)), Some(at(1, 7, 0)));
        alarm.days[0] = true;
        assert_eq!(alarm.when(), "Mon");
        assert_eq!(alarm.next(at(0, 6, 0)), Some(at(4, 7, 0)));
        // The same day a week later.
        assert_eq!(alarm.next(at(4, 7, 0)), Some(at(11, 7, 0)));
        alarm.switch(false);
        assert_eq!(alarm.next(at(0, 6, 0)), None);
    }

    #[test]
    fn it_rings_once_and_comes_back_if_it_is_put_off() {
        let mut alarms = Alarms::default();
        alarms.list.push(Alarm::new(7 * 60));
        let seven = at(0, 7, 0);
        let look = |alarms: &mut Alarms, wall: i64| {
            alarms.check(Some(wall - 1), Some(wall), (wall - THURSDAY) as f64)
        };
        assert_eq!(look(&mut alarms, seven - 1), News::Nothing);
        assert_eq!(look(&mut alarms, seven), News::Rings);
        assert_eq!(look(&mut alarms, seven + 1), News::Nothing);
        alarms.put_off(Some(seven + 1));
        assert!(alarms.rings.is_none() && alarms.list[0].on);
        assert_eq!(look(&mut alarms, seven + 1 + SNOOZE), News::Rings);
        alarms.stop();
        assert!(!alarms.list[0].on);
        assert_eq!(look(&mut alarms, seven + DAY), News::Nothing);
    }

    #[test]
    fn each_alarm_is_its_own() {
        // Two at the same time on different days, and one a minute later.
        let mut alarms = Alarms::default();
        for (minute, day) in [(420, 4), (420, 3), (421, 3)] {
            let mut alarm = Alarm::new(minute);
            alarm.days[day] = true;
            alarms.list.push(alarm);
        }
        alarms.list[2].days = [false; 7];
        let seven = at(0, 7, 0);
        assert_eq!(alarms.check(Some(seven - 1), Some(seven), 0.0), News::Rings);
        alarms.put_off(Some(seven));
        let again: Vec<bool> = alarms.list.iter().map(|own| own.again.is_some()).collect();
        assert_eq!(again, [false, true, false], "only the one of today");
        // The next one begins while this one still rings.
        alarms.list[1].again = None;
        alarms.list[1].days = [false; 7];
        alarms.check(Some(seven - 1), Some(seven), 0.0);
        alarms.check(Some(seven + 59), Some(seven + 60), 60.0);
        alarms.stop();
        let on: Vec<bool> = alarms.list.iter().map(|own| own.on).collect();
        assert_eq!(on, [true, false, false], "both are over");
    }

    #[test]
    fn it_gives_up_when_nobody_comes() {
        let mut alarms = Alarms::default();
        alarms.list.push(Alarm::new(0));
        alarms.list[0].days = [true; 7];
        let midnight = at(1, 0, 0);
        assert_eq!(
            alarms.check(Some(midnight - 1), Some(midnight), 50.0),
            News::Rings
        );
        let wall = Some(midnight + 400);
        assert_eq!(alarms.check(wall, wall, 450.0), News::Missed(0));
        assert!(alarms.rings.is_none() && alarms.list[0].on);
    }

    #[test]
    fn setting_the_clock_rings_nothing() {
        let mut alarms = Alarms::default();
        alarms.list.push(Alarm::new(7 * 60));
        for (before, wall) in [
            (None, Some(at(0, 7, 0))),
            (Some(at(0, 6, 0)), Some(at(0, 8, 0))),
            (Some(at(0, 8, 0)), Some(at(0, 6, 0))),
        ] {
            assert_eq!(alarms.check(before, wall, 1.0), News::Nothing);
        }
    }

    #[test]
    fn words() {
        assert_eq!(until(0, 30), "in a minute");
        assert_eq!(until(0, 26_400), "in 7 h 20 min");
        assert_eq!(until(0, 7200), "in 2 h");
        assert_eq!(until(0, 90_000), "in 1 day 1 h");
        let mut alarm = Alarm::new(0);
        alarm.days = [true, true, true, true, true, false, false];
        assert_eq!(alarm.when(), "Weekdays");
    }
}
