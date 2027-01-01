// SPDX-License-Identifier: GPL-3.0-or-later
//! What is written in the calendar, and when it reminds of it.

use crate::time;

const DAY: i64 = 86_400;
pub(crate) const MOST: usize = 300;
/// The most that a title has, in bytes.
pub(crate) const LONGEST: usize = 90;
/// An event for a whole day reminds at nine in the morning.
const MORNING: i64 = 9 * 3600;
/// The clock was set if it moved on by more seconds than this at once.
const JUMP: i64 = 150;

/// How long before, in seconds, and what that is called. The first one does not remind.
pub(crate) const REMINDS: [(&str, i64); 5] = [
    ("No", 0),
    ("On time", 0),
    ("10 min", 600),
    ("1 hour", 3600),
    ("1 day", DAY),
];

#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub(crate) enum Repeat {
    Once,
    Daily,
    Weekly,
    Yearly,
}

pub(crate) const REPEATS: [(&str, Repeat); 4] = [
    ("Once", Repeat::Once),
    ("Daily", Repeat::Daily),
    ("Weekly", Repeat::Weekly),
    ("Yearly", Repeat::Yearly),
];

#[derive(Clone, Debug, PartialEq, Eq)]
pub(crate) struct Event {
    pub title: String,
    /// The first day it is on, in days since 1970.
    pub day: i64,
    /// Minutes after midnight, or none if it is all day.
    pub minute: Option<u32>,
    /// One of `REMINDS`.
    pub reminds: usize,
    pub repeat: Repeat,
}

impl Event {
    pub fn is_on(&self, day: i64) -> bool {
        if day < self.day {
            return false;
        }
        match self.repeat {
            Repeat::Once => day == self.day,
            Repeat::Daily => true,
            Repeat::Weekly => (day - self.day) % 7 == 0,
            Repeat::Yearly => {
                let of = |day: i64| time::date(day * DAY);
                let ((d, m, _), (day, month, year)) = (of(self.day), of(day));
                // Somebody born on 29 February has a birthday every year.
                let leaps = time::length(year, 2) == 29;
                let (d, m) = if (d, m) == (29, 2) && !leaps {
                    (28, 2)
                } else {
                    (d, m)
                };
                (d, m) == (day, month)
            }
        }
    }

    /// When it reminds of the one on this day, in local time.
    fn reminder(&self, day: i64) -> Option<i64> {
        let before = REMINDS.get(self.reminds).filter(|_| self.reminds > 0)?.1;
        let at = self.minute.map_or(MORNING, |minute| i64::from(minute) * 60);
        Some(day * DAY + at - before)
    }
}

#[derive(Default)]
pub(crate) struct Events {
    pub list: Vec<Event>,
}

impl Events {
    /// What is on a day, by its number in the list: all day first, and then by time.
    pub fn on(&self, day: i64) -> Vec<usize> {
        let there = self.list.iter().enumerate();
        let mut there: Vec<usize> = there
            .filter(|(_, event)| event.is_on(day))
            .map(|(i, _)| i)
            .collect();
        there.sort_by_key(|&i| self.list[i].minute);
        there
    }

    pub fn any_on(&self, day: i64) -> bool {
        self.list.iter().any(|event| event.is_on(day))
    }

    /// What comes next, today or tomorrow, and on which day. What began an hour ago still counts.
    pub fn next(&self, wall: i64) -> Option<(&Event, i64)> {
        let today = wall.div_euclid(DAY);
        let begins = |event: &Event, day: i64| {
            day * DAY
                + event
                    .minute
                    .map_or(DAY - 1, |minute| i64::from(minute) * 60)
        };
        let all = (today..=today + 1).flat_map(|day| {
            let there = self.list.iter().filter(move |event| event.is_on(day));
            there.map(move |event| (event, day))
        });
        // Something with a time comes before what lasts all day.
        all.filter(|&(event, day)| begins(event, day) > wall - 3600)
            .min_by_key(|&(event, day)| begins(event, day))
    }

    /// The same in words: "Dentist, tomorrow 10:00".
    pub fn next_text(&self, wall: i64, long: bool) -> Option<(String, i64)> {
        let (event, day) = self.next(wall)?;
        let tomorrow = day > wall.div_euclid(DAY);
        let when = match event.minute {
            Some(minute) => {
                let time = i64::from(minute) * 60;
                let half = if long { "" } else { &time::half(time)[2..] };
                let space = if long { "" } else { " " };
                format!("{}{space}{half}", time::minute(time, long))
            }
            None if tomorrow => String::new(),
            None => "today".to_owned(),
        };
        let before = if tomorrow { "tomorrow " } else { "" };
        let text = format!("{}, {before}{when}", event.title);
        Some((text.trim_end().to_owned(), day))
    }

    /// What it has to remind of since the last look: the events, and the day of each.
    pub fn check(&self, before: Option<i64>, wall: Option<i64>) -> Vec<(Event, i64)> {
        let (Some(before), Some(wall)) = (before, wall) else {
            return Vec::new();
        };
        if !(1..=JUMP).contains(&(wall - before)) {
            return Vec::new();
        }
        let today = wall.div_euclid(DAY);
        let due = self.list.iter().flat_map(|event| {
            // A reminder can be the day before, and the last look was perhaps yesterday.
            (before.div_euclid(DAY)..=today + 1)
                .filter(|&day| event.is_on(day))
                .filter(|&day| {
                    let at = event.reminder(day);
                    at.is_some_and(|at| at > before && at <= wall)
                })
                .map(|day| (event.clone(), day))
        });
        due.collect()
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    /// 31 December 2026, a Thursday.
    const TODAY: i64 = 20_818;

    fn event(repeat: Repeat) -> Event {
        Event {
            title: "Example".to_owned(),
            day: TODAY,
            minute: Some(600),
            reminds: 2,
            repeat,
        }
    }

    #[test]
    fn it_is_on_some_days() {
        assert_eq!(time::date(TODAY * DAY), (31, 12, 2026));
        let days = |repeat: Repeat| -> Vec<i64> {
            let event = event(repeat);
            let all = (-8..=366).filter(|by| event.is_on(TODAY + by));
            all.take(3).collect()
        };
        assert_eq!(days(Repeat::Once), [0]);
        assert_eq!(days(Repeat::Daily), [0, 1, 2]);
        assert_eq!(days(Repeat::Weekly), [0, 7, 14]);
        assert_eq!(days(Repeat::Yearly), [0, 365]);
        let leap = Event {
            day: time::start(2024, 2) + 28,
            ..event(Repeat::Yearly)
        };
        assert!(leap.is_on(time::start(2027, 2) + 27));
        assert!(leap.is_on(time::start(2028, 2) + 28) && !leap.is_on(time::start(2028, 2) + 27));
    }

    #[test]
    fn it_knows_what_comes_next() {
        let mut events = Events::default();
        for (title, by, minute) in [
            ("All day", 0, None),
            ("Dentist", 1, Some(600)),
            ("Ferry", 0, Some(1200)),
            ("Far", 2, Some(0)),
        ] {
            events.list.push(Event {
                title: title.to_owned(),
                day: TODAY + by,
                minute,
                ..event(Repeat::Once)
            });
        }
        let at = |minute: i64| {
            let wall = TODAY * DAY + minute * 60;
            events.next_text(wall, true).map(|next| next.0)
        };
        assert_eq!(at(600).as_deref(), Some("Ferry, 20:00"));
        assert_eq!(at(1250).as_deref(), Some("Ferry, 20:00"));
        assert_eq!(at(1261).as_deref(), Some("All day, today"));
        assert_eq!(at(1440 + 30).as_deref(), Some("Dentist, 10:00"));
        let text = events.next_text((TODAY + 1) * DAY - 1, false);
        assert_eq!(text.unwrap().0, "All day, today");
        events.list.remove(0);
        let text = events.next_text((TODAY + 1) * DAY - 1, false);
        assert_eq!(text.unwrap().0, "Dentist, tomorrow 10:00 AM");
    }

    #[test]
    fn it_reminds_once() {
        let mut events = Events::default();
        events.list.push(event(Repeat::Once));
        let ten = TODAY * DAY + 36_000;
        let look = |events: &Events, at: i64| events.check(Some(at - 1), Some(at)).len();
        assert_eq!(look(&events, ten - 601), 0);
        assert_eq!(look(&events, ten - 600), 1);
        assert_eq!(look(&events, ten - 599), 0);
        // The day before, across midnight.
        events.list[0].minute = Some(0);
        events.list[0].reminds = 3;
        assert_eq!(look(&events, TODAY * DAY - 3600), 1);
        events.list[0].minute = Some(1439);
        events.list[0].reminds = 1;
        let midnight = (TODAY + 1) * DAY;
        let late = events.check(Some(midnight - 70), Some(midnight + 10));
        assert_eq!(late.len(), 1);
        events.list[0].minute = None;
        events.list[0].reminds = 1;
        assert_eq!(look(&events, TODAY * DAY + MORNING), 1);
        events.list[0].reminds = 0;
        assert_eq!(look(&events, TODAY * DAY + MORNING), 0);
    }

    #[test]
    fn the_whole_day_comes_first() {
        let mut events = Events::default();
        for minute in [Some(900), None, Some(30)] {
            events.list.push(Event {
                minute,
                ..event(Repeat::Once)
            });
        }
        assert_eq!(events.on(TODAY), [1, 2, 0]);
        assert!(events.any_on(TODAY) && !events.any_on(TODAY + 1));
    }
}
