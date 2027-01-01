// SPDX-License-Identifier: GPL-3.0-or-later
//! What the battery did since the start, how long it may last, and the battery saver.
//!
//! Only what the gauge said is in here. How long it lasts is worked out from the moments when the
//! level really changed, and there is no answer before there are enough of them.

use crate::system::Charge;

/// What else the phone knows about its battery.
#[derive(Clone, Copy, Debug, Default, PartialEq)]
pub struct Cell {
    pub millivolts: Option<u32>,
    pub celsius: Option<f32>,
}

/// The level from a moment on. `None`: the gauge said nothing any more.
#[derive(Clone, Copy, Debug, PartialEq)]
pub(crate) struct Point {
    pub at: f64,
    pub charge: Option<Charge>,
}

/// The screen was on from one moment to the other, or still is.
#[derive(Clone, Copy, Debug, PartialEq)]
pub(crate) struct Span {
    pub from: f64,
    pub to: Option<f64>,
}

/// More than this is not kept of either.
const MOST: usize = 800;
/// Farther back nobody looks, in seconds.
const LONGEST: f64 = 24.0 * 3600.0;
/// So many whole percent, and so much time, have to pass before there is an estimate.
const STEPS: usize = 3;
const WHILE: (f64, f64) = (900.0, 180.0);
/// How many of the last percent it goes by.
const WINDOW: usize = 12;
/// Above this it charges more and more slowly, and nobody can say how long it takes.
pub(crate) const EASY: u8 = 80;

#[derive(Clone, Debug, Default)]
pub(crate) struct Log {
    pub points: Vec<Point>,
    pub lit: Vec<Span>,
    /// UTC minus the clock that never jumps. It stays the same until the time is set.
    epoch: Option<f64>,
}

impl Log {
    /// The time was told. The first time also begins the record: the screen is on then.
    pub fn tick(&mut self, now: f64, utc: Option<i64>) {
        if let Some(utc) = utc {
            let epoch = utc as f64 - now;
            if self.epoch.is_none_or(|old| (old - epoch).abs() > 2.0) {
                self.epoch = Some(epoch);
            }
        }
        if self.lit.is_empty() {
            self.light(now, true);
        }
    }

    pub fn hear(&mut self, now: f64, charge: Option<Charge>) {
        let last = self.points.last().map(|point| point.charge);
        if last != Some(charge) && (charge.is_some() || last.is_some()) {
            self.points.push(Point { at: now, charge });
            if self.points.len() > MOST {
                self.points.remove(0);
            }
        }
    }

    /// The screen goes on or off.
    pub fn light(&mut self, now: f64, on: bool) {
        match self.lit.last_mut().filter(|span| span.to.is_none()) {
            Some(span) if !on => span.to = Some(now),
            None if on => {
                self.lit.push(Span {
                    from: now,
                    to: None,
                });
                if self.lit.len() > MOST {
                    self.lit.remove(0);
                }
            }
            _ => {}
        }
    }

    /// From where on there is something to show.
    pub fn start(&self, now: f64) -> Option<f64> {
        let first = self.points.iter().find(|point| point.charge.is_some())?;
        Some(first.at.max(now - LONGEST))
    }

    /// The level at a moment, and whether it charged.
    pub fn level(&self, at: f64) -> Option<(f32, bool)> {
        let next = self.points.partition_point(|point| point.at <= at);
        let point = self.points.get(next.checked_sub(1)?)?;
        let charge = point.charge?;
        let level = f32::from(charge.percent);
        // Between two changes it went from one to the other.
        let after = self.points.get(next).and_then(|after| {
            let to = f32::from(after.charge?.percent);
            let t = (at - point.at) / (after.at - point.at).max(0.001);
            Some(level + (to - level) * t as f32)
        });
        Some((after.unwrap_or(level), charge.charging))
    }

    /// How long the screen was on since a moment.
    pub fn lit_since(&self, since: f64, now: f64) -> f64 {
        let long = |span: &Span| (span.to.unwrap_or(now) - span.from.max(since)).max(0.0);
        self.lit.iter().map(long).sum()
    }

    /// The points since it was plugged in or unplugged last.
    fn run(&self) -> &[Point] {
        let same = |a: &Point, b: &Point| match (a.charge, b.charge) {
            (Some(a), Some(b)) => a.charging == b.charging,
            _ => false,
        };
        self.points.chunk_by(same).last().unwrap_or(&[])
    }

    /// Since when it goes on battery, if it does and that was seen.
    pub fn unplugged(&self) -> Option<f64> {
        let first = self.run().first()?;
        let seen = self.points.first()? != first;
        (seen && !first.charge?.charging).then_some(first.at)
    }

    /// About how many seconds are left: until it is empty, or while it charges until `EASY` percent.
    pub fn left(&self, now: f64) -> Option<f64> {
        let charging = self.points.last()?.charge?.charging;
        // The moments when the level reached a new percent. When it began nobody knows how far into
        // its percent it was.
        let mut steps: Vec<(f64, u8)> = Vec::new();
        for point in self.run() {
            let percent = point.charge?.percent;
            let new = steps.last().is_none_or(|last| match charging {
                true => percent > last.1,
                false => percent < last.1,
            });
            if new {
                steps.push((point.at, percent));
            }
        }
        let steps = steps.get(1..)?;
        let steps = &steps[steps.len().saturating_sub(WINDOW)..];
        let (first, last) = (steps.first()?, steps.last()?);
        let (whole, time) = (first.1.abs_diff(last.1), last.0 - first.0);
        let least = if charging { WHILE.1 } else { WHILE.0 };
        if usize::from(whole) < STEPS || time < least {
            return None;
        }
        let each = time / f64::from(whole);
        let more = match charging {
            true if last.1 >= EASY => return None,
            true => EASY - last.1,
            false => last.1,
        };
        // It may have become slower since the last step.
        let since = now - last.0;
        let each = each.max(since);
        Some(f64::from(more) * each - since)
    }

    /// Both lists on one line each, in seconds of UTC. Nothing if the time is not known.
    pub fn keep(&self) -> Option<(String, String)> {
        let epoch = self.epoch?;
        let time = |at: f64| (at + epoch).round() as i64;
        let point = |point: &Point| {
            let charge = match point.charge {
                Some(charge) => format!(
                    "{}{}",
                    charge.percent,
                    ["", "+"][usize::from(charge.charging)]
                ),
                None => "-".to_owned(),
            };
            format!("{}:{charge}", time(point.at))
        };
        let span = |span: &Span| {
            let to = span.to.map_or(String::new(), |to| time(to).to_string());
            format!("{}:{to}", time(span.from))
        };
        let points: Vec<_> = self.points.iter().map(point).collect();
        let lit: Vec<_> = self.lit.iter().map(span).collect();
        Some((points.join(" "), lit.join(" ")))
    }

    /// A moment that an earlier shell wrote, on this one's clock.
    fn moment(&self, text: &str, now: f64) -> Option<f64> {
        let at = text.parse::<i64>().ok()? as f64 - self.epoch?;
        (at <= now + 1.0 && at > now - 30.0 * LONGEST).then_some(at.min(now))
    }

    pub fn restore_points(&mut self, kept: &str, now: f64) {
        let mut all: Vec<Point> = Vec::new();
        for word in kept.split_whitespace() {
            let Some((at, level)) = word.split_once(':') else {
                return;
            };
            let percent = level.trim_end_matches('+');
            let charge = match percent.parse().ok().filter(|&percent: &u8| percent <= 100) {
                Some(percent) => Some(Charge {
                    percent,
                    charging: level.ends_with('+'),
                }),
                None if level == "-" => None,
                None => return,
            };
            let Some(at) = self.moment(at, now) else {
                return;
            };
            if all.last().is_some_and(|last| last.at > at) || all.len() == MOST {
                return;
            }
            all.push(Point { at, charge });
        }
        if !all.is_empty() {
            self.points = all;
        }
    }

    pub fn restore_lit(&mut self, kept: &str, now: f64) {
        let mut all: Vec<Span> = Vec::new();
        let words: Vec<&str> = kept.split_whitespace().collect();
        for (i, word) in words.iter().enumerate() {
            let Some((from, to)) = word.split_once(':') else {
                return;
            };
            let Some(from) = self.moment(from, now) else {
                return;
            };
            let to = match (to, self.moment(to, now)) {
                (_, Some(to)) if to >= from => Some(to),
                // Only the last one can still go on.
                ("", _) if i + 1 == words.len() => None,
                _ => return,
            };
            if all.last().is_some_and(|last| last.to > Some(from)) || all.len() == MOST {
                return;
            }
            all.push(Span { from, to });
        }
        if !all.is_empty() {
            let lit = self.lit.last().is_some_and(|span| span.to.is_none());
            self.lit = all;
            self.light(now, lit);
        }
    }

    /// Made up, for pictures.
    pub fn pose(&mut self, now: f64) {
        let hour = 3600.0;
        let mut add = |ago: f64, percent, charging| {
            self.points.push(Point {
                at: now - ago * hour,
                charge: Some(Charge { percent, charging }),
            });
        };
        for i in 0..17 {
            add(9.0 - f64::from(i) * 0.11, 71 - i, false);
        }
        for i in 0..38 {
            add(7.0 - f64::from(i) * 0.032, 54 + i, true);
        }
        for i in 0..28 {
            let slow = if i > 12 { 1.9 } else { 0.0 };
            add(5.7 - f64::from(i) * 0.13 - slow, 92 - i, false);
        }
        let span = |from: f64, to: f64| Span {
            from: now - from * hour,
            to: (to > 0.0).then_some(now - to * hour),
        };
        self.lit = vec![
            span(9.0, 8.2),
            span(7.9, 7.3),
            span(5.5, 4.9),
            span(4.7, 3.9),
            span(1.9, 1.1),
            span(0.5, 0.0),
        ];
    }
}

/// An estimate in words, never more exact than it can be.
pub(crate) fn about(seconds: f64) -> String {
    let minutes = (seconds / 60.0).max(1.0);
    let whole = |step: f64| ((minutes / step).round() * step) as u64;
    match minutes {
        ..10.0 => "less than 10 min".to_owned(),
        10.0..57.5 => format!("about {} min", whole(5.0)),
        57.5..175.0 => match (whole(10.0) / 60, whole(10.0) % 60) {
            (0, minutes) => format!("about {minutes} min"),
            (hours, 0) => format!("about {hours} h"),
            (hours, minutes) => format!("about {hours} h {minutes} min"),
        },
        175.0..2880.0 => format!("about {} h", whole(60.0) / 60),
        _ => "more than 2 days".to_owned(),
    }
}

/// A length of time that is known.
pub(crate) fn long(seconds: f64) -> String {
    let minutes = (seconds.max(0.0) / 60.0) as u64;
    match (minutes / 60, minutes % 60) {
        (0, minutes) => format!("{minutes} min"),
        (hours, minutes) => format!("{hours} h {minutes} min"),
    }
}

/// When the saver begins by itself.
pub(crate) const LEVELS: [(&str, u8); 4] = [("Never", 0), ("15%", 15), ("20%", 20), ("30%", 30)];
/// The screen is at most so bright then, as a part of what the slider says.
pub(crate) const DIM: f64 = 0.75;
pub(crate) const REST: u64 = 30;

/// Uses less without changing what was chosen: everything asks it before it asks the settings. So
/// there is nothing to put back when it ends.
#[derive(Clone, Copy, Debug, Default, PartialEq, Eq)]
pub(crate) struct Saver {
    pub on: bool,
    /// Which of `LEVELS`.
    pub at: usize,
    /// It began by itself, and ends by itself on the charger.
    pub own: bool,
    /// Somebody switched it off although the battery is low. It does not come back before the charger.
    pub refused: bool,
    /// What somebody chose anew while it was on: the refresh rate, the blur and the time until the
    /// screen goes off. That counts more.
    pub freed: [bool; 3],
}

impl Saver {
    /// By hand.
    pub fn switch(&mut self, on: bool) {
        self.refused = !on;
        (self.on, self.own, self.freed) = (on, false, [false; 3]);
    }

    /// True if it begins now.
    pub fn watch(&mut self, charge: Option<Charge>) -> bool {
        let Some(charge) = charge else {
            return false;
        };
        if charge.charging {
            self.refused = false;
            if self.own {
                self.switch(false);
                self.refused = false;
            }
            return false;
        }
        let low = LEVELS[self.at].1 > 0 && charge.percent <= LEVELS[self.at].1;
        let begins = low && !self.on && !self.refused;
        if begins {
            self.switch(true);
            self.own = true;
        }
        begins
    }

    pub fn keep(&self) -> String {
        let flags = [self.on, self.own, self.refused];
        let flags = flags.iter().chain(&self.freed);
        let flags: String = flags.map(|&on| if on { '1' } else { '0' }).collect();
        format!("{} {flags}", self.at)
    }

    pub fn restore(kept: &str) -> Option<Self> {
        let (at, flags) = kept.split_once(' ')?;
        let at = at.parse().ok().filter(|&at: &usize| at < LEVELS.len())?;
        let flags: Vec<bool> = flags.bytes().map(|flag| flag == b'1').collect();
        let [on, own, refused, rate, blur, rest] = flags.try_into().ok()?;
        Some(Self {
            on,
            at,
            own: on && own,
            refused: !on && refused,
            freed: [rate, blur, rest],
        })
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    fn charge(percent: u8, charging: bool) -> Option<Charge> {
        Some(Charge { percent, charging })
    }

    /// Falls by a percent every five minutes.
    fn falling(count: u8) -> Log {
        let mut log = Log::default();
        for i in 0..=count {
            log.hear(f64::from(i) * 300.0, charge(80 - i, false));
        }
        log
    }

    #[test]
    fn no_estimate_before_there_is_enough() {
        assert_eq!(Log::default().left(5.0), None);
        // The first percent does not count: it was not whole.
        assert_eq!(falling(3).left(900.0), None);
        let left = falling(4).left(1200.0).unwrap();
        assert_eq!(left, 76.0 * 300.0);
        // Two minutes later, two minutes less.
        assert_eq!(falling(4).left(1320.0).unwrap(), left - 120.0);
        // Nothing happens for an hour: it became much slower.
        assert!(falling(4).left(4800.0).unwrap() > 70.0 * 3600.0);
        // Percents that fall within seconds say nothing.
        let mut log = Log::default();
        for i in 0..10 {
            log.hear(f64::from(i), charge(80 - i, false));
        }
        assert_eq!(log.left(10.0), None);
    }

    #[test]
    fn charging_begins_anew_and_ends_at_eighty() {
        let mut log = falling(8);
        assert!(log.left(2400.0).is_some());
        for i in 0..5 {
            log.hear(2500.0 + f64::from(i) * 60.0, charge(72 + i, true));
            assert_eq!(log.left(2500.0).is_some(), i == 4);
        }
        assert_eq!(log.left(2740.0), Some(4.0 * 60.0));
        for i in 0..8 {
            log.hear(3000.0 + f64::from(i) * 60.0, charge(77 + i, true));
        }
        assert_eq!(log.left(3600.0), None, "nobody knows that");
        assert_eq!(log.unplugged(), None);
        log.hear(4000.0, charge(84, false));
        assert_eq!(log.unplugged(), Some(4000.0));
        assert_eq!(log.left(4000.0), None);
    }

    #[test]
    fn a_silent_gauge_leaves_a_gap() {
        let mut log = Log::default();
        log.hear(0.0, None);
        assert!(log.points.is_empty());
        log.hear(10.0, charge(50, false));
        log.hear(20.0, charge(50, false));
        log.hear(110.0, charge(40, false));
        log.hear(200.0, None);
        log.hear(300.0, charge(39, false));
        assert_eq!(log.points.len(), 4);
        assert_eq!(log.level(5.0), None);
        assert_eq!(log.level(60.0), Some((45.0, false)));
        assert_eq!(log.level(250.0), None);
        assert_eq!(log.level(900.0), Some((39.0, false)));
        assert_eq!(log.unplugged(), Some(300.0), "what was before is not known");
    }

    #[test]
    fn the_record_outlives_the_shell() {
        let mut log = falling(5);
        log.tick(0.0, Some(1_800_000_000));
        log.light(100.0, false);
        log.light(400.0, true);
        log.hear(1600.0, None);
        log.hear(1700.0, charge(75, true));
        assert_eq!(log.lit_since(0.0, 1000.0), 700.0);
        assert_eq!(log.lit_since(50.0, 1000.0), 650.0);
        let (points, lit) = log.keep().unwrap();
        let mut next = Log::default();
        // Its clock began ten seconds ago.
        next.tick(10.0, Some(1_800_001_800));
        next.restore_points(&points, 10.0);
        next.restore_lit(&lit, 10.0);
        assert_eq!(next.points.len(), log.points.len());
        assert_eq!(next.points[0].at, -1790.0);
        assert_eq!(next.lit_since(-9e9, 10.0), 1500.0);
        assert_eq!(next.keep(), Some((points, lit)));
        // The same file each time, although the seconds go on.
        next.tick(11.7, Some(1_800_001_801));
        assert_eq!(next.keep(), log.keep());
        for nonsense in [
            "x",
            "5:5",
            "99999999999999:5",
            "1800001799:101",
            "1800001700:5 1800001600:5",
        ] {
            let mut log = Log::default();
            log.tick(10.0, Some(1_800_001_800));
            log.restore_points(nonsense, 10.0);
            assert!(log.points.is_empty(), "{nonsense}");
            let before = log.lit.clone();
            log.restore_lit(nonsense, 10.0);
            assert_eq!(log.lit, before, "{nonsense}");
        }
    }

    #[test]
    fn words_are_as_vague_as_the_estimate() {
        for (minutes, text) in [
            (3.0, "less than 10 min"),
            (42.0, "about 40 min"),
            (59.0, "about 1 h"),
            (94.0, "about 1 h 30 min"),
            (176.0, "about 3 h"),
            (500.0, "about 8 h"),
            (4000.0, "more than 2 days"),
        ] {
            assert_eq!(about(minutes * 60.0), text);
        }
        assert_eq!(
            (long(59.0), long(3700.0)),
            ("0 min".into(), "1 h 1 min".into())
        );
    }

    #[test]
    fn the_saver_comes_once_and_goes_on_the_charger() {
        let mut saver = Saver {
            at: 2,
            ..Saver::default()
        };
        assert!(!saver.watch(charge(21, false)) && !saver.watch(None));
        assert!(saver.watch(charge(20, false)) && saver.on && saver.own);
        assert!(!saver.watch(charge(19, false)), "only once");
        assert_eq!(Saver::restore(&saver.keep()), Some(saver));
        saver.switch(false);
        assert!(
            !saver.watch(charge(18, false)) && !saver.on,
            "it was refused"
        );
        saver.watch(charge(18, true));
        assert!(saver.watch(charge(19, false)));
        saver.watch(charge(20, true));
        assert!(!saver.on);
        // By hand it stays until it is switched off.
        saver.switch(true);
        saver.watch(charge(20, true));
        assert!(saver.on);
        for nonsense in ["", "9 000000", "1 01", "x 000000"] {
            assert_eq!(Saver::restore(nonsense), None);
        }
    }
}
