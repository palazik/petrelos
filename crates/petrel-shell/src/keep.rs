// SPDX-License-Identifier: GPL-3.0-or-later
//! What the shell hands to the one that comes after it. When the interface starts again, because there
//! is a new version or because it failed, nobody has to choose, write or lock anything once more.
//!
//! It is a text with a name and a value on each line. Whoever reads it ignores what it does not know,
//! and takes nothing that is out of range: an older or a newer version may have written it.

use std::path::PathBuf;
use std::str::{FromStr, SplitWhitespace};

use crate::alarm::{self, Alarm, Ring};
use crate::android::{AndroidCommand, GUESTS};
use crate::apps::APPS;
use crate::battery::Saver;
use crate::controls::{KINDS, SLOTS};
use crate::events::{self, Event, REMINDS, REPEATS};
use crate::files::FileCommand;
use crate::keyboard::LAYOUTS;
use crate::shortcuts::{PLACES, Shortcut};
use crate::system::{ACCENTS, LANDS, LIGHTS, PACES, System, TEXT_SIZES, Timer};
use crate::taste::{CLOCKS, PAINTS, SHAPES, SIZES, TONES, WHENS};
use crate::{Shell, WALLPAPER, folder};

/// Puts a value on one line.
pub(crate) fn fold(text: &str) -> String {
    text.replace('\\', "\\\\")
        .replace('\n', "\\n")
        .replace('\r', "\\r")
}

pub(crate) fn unfold(text: &str) -> String {
    let mut all = String::with_capacity(text.len());
    let mut chars = text.chars();
    while let Some(c) = chars.next() {
        all.push(match c {
            '\\' => match chars.next() {
                Some('n') => '\n',
                Some('r') => '\r',
                Some(other) => other,
                None => break,
            },
            c => c,
        });
    }
    all
}

struct Page(String);

impl Page {
    fn put(&mut self, name: &str, value: impl ToString) {
        self.0.push_str(name);
        self.0.push(' ');
        self.0.push_str(&fold(&value.to_string()));
        self.0.push('\n');
    }
}

fn next<T: FromStr>(words: &mut SplitWhitespace) -> Option<T> {
    words.next()?.parse().ok()
}

/// A choice from a list, if there is such a one.
fn choice(value: &str, all: usize) -> Option<usize> {
    value.parse().ok().filter(|&i| i < all)
}

fn flag(value: &str) -> Option<bool> {
    value.parse().ok()
}

/// Sets something if there is a value for it.
fn set<T>(place: &mut T, value: Option<T>) {
    if let Some(value) = value {
        *place = value;
    }
}

fn system(s: &System, page: &mut Page) {
    page.put("dark", s.dark);
    page.put("stay-on", s.stay_on);
    page.put("frames", s.frames);
    page.put("slow", s.slow);
    page.put("touches", s.touches);
    page.put("hertz", s.hertz);
    page.put("blur", s.blur);
    page.put("timeout", s.timeout);
    page.put("zone", s.zone);
    page.put("long-hours", s.long_hours);
    page.put("accent", s.accent);
    page.put("land", s.land);
    if let Some(light) = s.light {
        page.put("light", light);
    }
    page.put("pace", s.pace);
    page.put("saver", s.saver.keep());
    if let Some((points, lit)) = s.battery.keep() {
        page.put("battery", points);
        page.put("screen-on", lit);
    }
    page.put("vibrate", s.vibrate);
    if let Some(code) = &s.passcode {
        page.put("passcode", code);
    }
    let taste = &s.taste;
    page.put("shape", taste.shape);
    page.put("size", taste.size);
    page.put("paint", taste.paint);
    page.put("names", taste.names);
    if let Some(hue) = taste.hue {
        page.put("hue", hue);
    }
    page.put("clock", taste.clock);
    page.put("message", &taste.message);
    page.put("percent", taste.percent);
    page.put("tone", taste.tone);
    page.put("warmth", taste.warmth);
    let warm = WHENS.iter().position(|when| when.1 == taste.warm);
    page.put("warm", warm.unwrap_or(0));
    page.put("follows-night", taste.follows_night);
    page.put("tiles", taste.tiles.map(|i| i.to_string()).join(" "));
    page.put(
        "keyboards",
        taste.layouts.map(|on| u8::from(on).to_string()).join(" "),
    );
    page.put("keyboard", taste.layout);
    page.put("full-stop", taste.full_stop);
    page.put("quiet", taste.quiet);
    page.put("text-size", s.text_size);
    page.put("bold", s.bold);
    page.put("calm", s.calm);
    page.put("double-tap", s.shortcuts.taps);
    for (i, app) in APPS.iter().enumerate() {
        if s.private[i] {
            page.put("private", app.name);
        }
        if s.silent[i] {
            page.put("silent", app.name);
        }
    }
    for (i, (_, place)) in PLACES.iter().enumerate() {
        page.put(&format!("shortcut-{place}"), s.shortcuts.of[i].name());
    }
    page.put("film-full", s.film.full);
    page.put("film-fingers", s.film.fingers);
    page.put("tells-locked", taste.tells_locked);
    if let (Some(path), Some(_)) = (&taste.picture_path, &taste.picture) {
        page.put("picture", path.to_string_lossy());
    }
    for alarm in &s.alarms.list {
        let days = alarm.days.iter().map(|&day| if day { '1' } else { '0' });
        let days: String = days.collect();
        let again = alarm.again.unwrap_or(0);
        page.put(
            "alarm",
            format!("{} {days} {} {again}", alarm.minute, alarm.on),
        );
    }
    for event in &s.events.list {
        let repeat = REPEATS.iter().position(|own| own.1 == event.repeat);
        let minute = event.minute.map_or(-1, i64::from);
        let (day, reminds) = (event.day, event.reminds);
        let repeat = repeat.unwrap_or(0);
        page.put(
            "event",
            format!("{day} {minute} {reminds} {repeat} {}", event.title),
        );
    }
    // The clock that never jumps begins anew, so these go by the other one.
    let wall = |time: f64| Some(s.wall? as f64 + time - s.now);
    match s.timer {
        Timer::Runs { until, whole } => {
            if let Some(until) = wall(until) {
                page.put("timer", format!("runs {until} {whole}"));
            }
        }
        Timer::Paused { left, whole } => page.put("timer", format!("paused {left} {whole}")),
        // It goes on ringing.
        Timer::Rings { .. } => page.put("timer", "rings 0 0"),
        Timer::Off => {}
    }
    if let Some(ring) = &s.alarms.rings {
        let all = s.alarms.list.iter().enumerate();
        let rings = all.filter(|(_, alarm)| ring.keys.contains(&alarm.key));
        let rings: String = rings.map(|(i, _)| format!(" {i}")).collect();
        page.put("rings", format!("{}{rings}", ring.minute));
    }
    let watch = &s.stopwatch;
    let since = watch.since.and_then(wall).unwrap_or(0.0);
    if watch.since.is_some() || watch.before > 0.0 {
        let laps: String = watch.laps.iter().map(|lap| format!(" {lap}")).collect();
        page.put("stopwatch", format!("{since} {}{laps}", watch.before));
    }
    for (slot, guest) in s.android.all.iter().enumerate() {
        if let Some(guest) = guest {
            page.put("guest", format!("{slot} {}", guest.path.to_string_lossy()));
        }
    }
    for (slot, _) in s.android.kept_off.iter().enumerate().filter(|own| *own.1) {
        page.put("kept-off", slot);
    }
    for (slot, _) in s.android.muted.iter().enumerate().filter(|own| *own.1) {
        page.put("muted", slot);
    }
    // Their files are still looked at.
    for (slot, path) in &s.android.returns {
        page.put("guest", format!("{slot} {}", path.to_string_lossy()));
    }
}

/// A moment or a length that a clock can have.
fn time(value: Option<f64>) -> Option<f64> {
    value.filter(|time| time.is_finite() && (0.0..1e11).contains(time))
}

fn take(s: &mut System, name: &str, value: &str) {
    let taste = &mut s.taste;
    let part = || value.parse().ok().filter(|v| (0.0..=1.0).contains(v));
    let mut words = value.split_whitespace();
    let (now, wall) = (s.now, s.wall);
    let own = |time: f64| Some(now + time - wall? as f64);
    match name {
        "dark" => set(&mut s.dark, flag(value)),
        "stay-on" => set(&mut s.stay_on, flag(value)),
        "frames" => set(&mut s.frames, flag(value)),
        "slow" => set(&mut s.slow, flag(value)),
        "touches" => set(&mut s.touches, flag(value)),
        "hertz" => {
            let known = |hertz: &u32| crate::system::RATES.iter().any(|rate| rate.1 == *hertz);
            set(&mut s.hertz, value.parse().ok().filter(known));
        }
        "blur" => set(&mut s.blur, flag(value)),
        "timeout" => {
            let known = |time: &u64| crate::system::TIMES.iter().any(|own| own.1 == *time);
            set(&mut s.timeout, value.parse().ok().filter(known));
        }
        "zone" => {
            let known = |zone: &i64| (-12 * 60..=14 * 60).contains(zone);
            let utc = s.utc();
            set(&mut s.zone, value.parse().ok().filter(known));
            // What follows goes by local time.
            s.wall = utc.map(|utc| utc + s.zone * 60);
        }
        "long-hours" => set(&mut s.long_hours, flag(value)),
        "accent" => set(&mut s.accent, choice(value, ACCENTS.len())),
        "land" => set(&mut s.land, choice(value, LANDS.len())),
        "light" => s.light = choice(value, LIGHTS.len()),
        "pace" => set(&mut s.pace, choice(value, PACES.len())),
        "vibrate" => set(&mut s.vibrate, flag(value)),
        "saver" => set(&mut s.saver, Saver::restore(value)),
        "battery" => s.battery.restore_points(value, now),
        "screen-on" => s.battery.restore_lit(value, now),
        "passcode" => {
            let whole =
                (4..=8).contains(&value.len()) && value.bytes().all(|digit| digit.is_ascii_digit());
            s.passcode = whole.then(|| value.to_owned());
        }
        "shape" => set(&mut taste.shape, choice(value, SHAPES.len())),
        "size" => set(&mut taste.size, choice(value, SIZES.len())),
        "paint" => set(&mut taste.paint, choice(value, PAINTS.len())),
        "names" => set(&mut taste.names, flag(value)),
        "hue" => taste.hue = part(),
        "clock" => set(&mut taste.clock, choice(value, CLOCKS.len())),
        "message" => value.clone_into(&mut taste.message),
        "percent" => set(&mut taste.percent, flag(value)),
        "tone" => set(&mut taste.tone, choice(value, TONES.len())),
        "warmth" => set(&mut taste.warmth, part()),
        "warm" => {
            let when = choice(value, WHENS.len()).map(|i| WHENS[i].1);
            set(&mut taste.warm, when);
        }
        "follows-night" => set(&mut taste.follows_night, flag(value)),
        "tiles" => {
            let known = |i: &usize| KINDS.contains(i);
            let mut tiles: Vec<usize> =
                words.filter_map(|i| i.parse().ok()).filter(known).collect();
            if let Ok(all) = <[usize; SLOTS]>::try_from(tiles.as_slice()) {
                tiles.sort_unstable();
                tiles.dedup();
                // None can be there twice.
                if tiles.len() == SLOTS {
                    taste.tiles = all;
                }
            }
        }
        "keyboards" => {
            let on: Vec<bool> = words.map(|word| word == "1").collect();
            if let Ok(all) = <[bool; LAYOUTS.len()]>::try_from(on)
                && all.contains(&true)
            {
                taste.layouts = all;
            }
        }
        "keyboard" => {
            let known = choice(value, LAYOUTS.len()).filter(|&i| taste.layouts[i]);
            let first = taste.layouts.iter().position(|&on| on);
            taste.layout = known.or(first).unwrap_or(0);
        }
        "full-stop" => set(&mut taste.full_stop, flag(value)),
        "quiet" => set(&mut taste.quiet, flag(value)),
        "private" | "silent" => {
            if let Some(app) = APPS.iter().position(|app| app.name == value) {
                let all = if name == "private" {
                    &mut s.private
                } else {
                    &mut s.silent
                };
                all[app] = true;
            }
        }
        "text-size" => set(&mut s.text_size, choice(value, TEXT_SIZES.len())),
        "bold" => set(&mut s.bold, flag(value)),
        "calm" => set(&mut s.calm, flag(value)),
        "double-tap" => set(&mut s.shortcuts.taps, flag(value)),
        name if let Some(place) = name.strip_prefix("shortcut-") => {
            let i = PLACES.iter().position(|own| own.1 == place);
            if let (Some(i), Some(shortcut)) = (i, Shortcut::by_name(value)) {
                s.shortcuts.of[i] = shortcut;
            }
        }
        "film-full" => set(&mut s.film.full, flag(value)),
        "film-fingers" => set(&mut s.film.fingers, flag(value)),
        "tells-locked" => set(&mut taste.tells_locked, flag(value)),
        "picture" => {
            taste.picture_path = Some(value.into());
            s.ask_files(WALLPAPER, FileCommand::Open(value.into()));
        }
        "alarm" => {
            let minute = next(&mut words).filter(|&minute: &u32| minute < 1440);
            let days = words.next().filter(|days| days.len() == 7);
            let (Some(minute), Some(days), Some(on)) = (minute, days, next(&mut words)) else {
                return;
            };
            if s.alarms.list.len() < alarm::MOST {
                let mut alarm = Alarm::new(minute);
                for (own, day) in alarm.days.iter_mut().zip(days.bytes()) {
                    *own = day == b'1';
                }
                alarm.on = on;
                alarm.again = next(&mut words).filter(|&time: &i64| time > 0);
                s.alarms.list.push(alarm);
            }
        }
        "event" => {
            let mut parts = value.splitn(5, ' ');
            let mut number = || parts.next()?.parse::<i64>().ok();
            let (Some(day), Some(minute)) = (number(), number()) else {
                return;
            };
            let (Some(reminds), Some(repeat)) = (number(), number()) else {
                return;
            };
            let reminds = usize::try_from(reminds).ok().filter(|&i| i < REMINDS.len());
            let repeat = usize::try_from(repeat).ok().and_then(|i| REPEATS.get(i));
            let title = parts.next().unwrap_or_default();
            let short = !title.is_empty() && title.len() <= events::LONGEST;
            let known = (-200_000..200_000).contains(&day) && minute < 1440;
            if let (Some(reminds), Some(repeat), true, true) = (reminds, repeat, short, known)
                && s.events.list.len() < events::MOST
            {
                s.events.list.push(Event {
                    title: title.to_owned(),
                    day,
                    minute: u32::try_from(minute).ok(),
                    reminds,
                    repeat: repeat.1,
                });
            }
        }
        "rings" => {
            let minute = next(&mut words).filter(|minute| (0..1440).contains(minute));
            let keys = words.filter_map(|i| Some(s.alarms.list.get(i.parse::<usize>().ok()?)?.key));
            let keys: Vec<u32> = keys.collect();
            if let Some(minute) = minute.filter(|_| !keys.is_empty()) {
                s.alarms.rings = Some(Ring {
                    minute: minute as u32,
                    keys,
                    since: now,
                });
            }
        }
        "timer" => {
            let kind = words.next();
            let (first, whole) = (time(next(&mut words)), time(next(&mut words)));
            let (Some(first), Some(whole)) = (first, whole) else {
                return;
            };
            s.timer = match (kind, own(first)) {
                (Some("runs"), Some(until)) => Timer::Runs { until, whole },
                (Some("paused"), _) => Timer::Paused { left: first, whole },
                (Some("rings"), _) => Timer::Rings { since: now },
                _ => return,
            };
        }
        "stopwatch" => {
            let (since, before) = (time(next(&mut words)), time(next(&mut words)));
            let (Some(since), Some(before)) = (since, before) else {
                return;
            };
            s.stopwatch.since = Some(since).filter(|&since| since > 0.0).and_then(own);
            s.stopwatch.before = before;
            let laps = words.map_while(|lap| time(lap.parse().ok()));
            s.stopwatch.laps = laps.take(999).collect();
        }
        "muted" => {
            if let Some(slot) = choice(value, GUESTS) {
                s.android.muted[slot] = true;
            }
        }
        "kept-off" => {
            if let Some(slot) = choice(value, GUESTS) {
                s.android.kept_off[slot] = true;
            }
        }
        "guest" => {
            let Some((slot, path)) = value.split_once(' ') else {
                return;
            };
            if let Some(slot) = choice(slot, GUESTS) {
                let path = PathBuf::from(path);
                s.android.comes_back(slot, path);
            }
        }
        _ => {}
    }
}

/// An app as `keep` calls it.
fn app_by_name(name: &str) -> Option<usize> {
    match name.strip_prefix("guest-") {
        Some(slot) => Some(APPS.len() + choice(slot, GUESTS)?),
        None => APPS.iter().position(|app| app.name == name),
    }
}

impl Shell {
    /// All that was chosen and written, for `restore`.
    pub fn keep(&self) -> String {
        let mut page = Page(String::new());
        system(&self.system, &mut page);
        for (app, place) in self.stage.places().enumerate() {
            let name = match app.checked_sub(APPS.len()) {
                None => APPS[app].name.to_owned(),
                Some(slot) if self.system.android.is_kept(slot) => format!("guest-{slot}"),
                Some(_) => continue,
            };
            page.put("place", format!("{place} {name}"));
        }
        for (at, (place, name, apps)) in self.stage.folders().enumerate() {
            page.put("folder", format!("{at} {place} {name}"));
            for &app in apps {
                let name = match app.checked_sub(APPS.len()) {
                    None => APPS[app].name.to_owned(),
                    Some(slot) => format!("guest-{slot}"),
                };
                page.put("inside", format!("{at} {name}"));
            }
        }
        for (app, text) in self.stage.kept() {
            for line in text.lines() {
                page.put("app", format!("{} {line}", APPS[app].name));
            }
        }
        page.0
    }

    /// Takes over what an earlier shell kept. The time has to be told before.
    pub fn restore(&mut self, kept: &str) {
        let mut places = Vec::new();
        let mut folders: Vec<(usize, String, Vec<usize>)> = Vec::new();
        let mut apps = vec![String::new(); APPS.len()];
        for line in kept.lines() {
            let (name, value) = line.split_once(' ').unwrap_or((line, ""));
            let value = unfold(value);
            match name {
                "place" => {
                    let Some((place, name)) = value.split_once(' ') else {
                        continue;
                    };
                    if let (Some(app), Ok(place)) = (app_by_name(name), place.parse()) {
                        places.push((app, place));
                    }
                }
                "folder" => {
                    let mut words = value.splitn(3, ' ');
                    let mut number = || words.next()?.parse::<usize>().ok();
                    if let (Some(at), Some(place)) = (number(), number())
                        && at == folders.len()
                    {
                        let name = words.next().filter(|name| !name.is_empty());
                        let name: String = name.unwrap_or(folder::NAME).chars().take(40).collect();
                        folders.push((place, name, Vec::new()));
                    }
                }
                "inside" => {
                    let (at, name) = value.split_once(' ').unwrap_or((&value, ""));
                    let folder = at.parse().ok().and_then(|at: usize| folders.get_mut(at));
                    if let (Some(folder), Some(app)) = (folder, app_by_name(name)) {
                        folder.2.push(app);
                    }
                }
                "app" => {
                    let (name, line) = value.split_once(' ').unwrap_or((&value, ""));
                    if let Some(app) = APPS.iter().position(|app| app.name == name) {
                        apps[app].push_str(line);
                        apps[app].push('\n');
                    }
                }
                _ => take(&mut self.system, name, &value),
            }
        }
        self.stage.restore(&places, &apps);
        self.stage.restore_folders(folders);
        self.accent = self.system.accent();
        self.bright.jump(self.system.dimmed());
        self.dark.jump(f64::from(u8::from(self.system.dark)));
    }
}

impl crate::android::Guests {
    /// An app that an earlier shell had installed. It is there once its file was looked at.
    fn comes_back(&mut self, slot: usize, path: PathBuf) {
        self.commands.push(AndroidCommand::Look(path.clone()));
        self.returns.push((slot, path));
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::tests::Phone;

    #[test]
    fn lines() {
        for text in ["", "a b", "two\nlines", "\\n is not\r\n\\", "ü\\\\n"] {
            let line = fold(text);
            assert!(!line.contains('\n'));
            assert_eq!(unfold(&line), text);
        }
    }

    /// A shell with the time, as the phone's own begins.
    fn after(kept: &str) -> Phone {
        let mut phone = Phone::new("lock");
        phone.shell.restore(kept);
        phone.rest();
        phone
    }

    #[test]
    fn a_timer_goes_on_in_another_time_zone() {
        let mut phone = Phone::new("home");
        phone.shell.system.zone = 300;
        phone.shell.set_time(phone.now, Some(1_798_744_500));
        let now = phone.now;
        phone.shell.system.timer = Timer::Runs {
            until: now + 600.0,
            whole: 600.0,
        };
        let kept = phone.shell.keep();
        let mut next = Phone::new("home");
        next.shell.set_time(next.now, Some(1_798_744_500));
        next.shell.restore(&kept);
        let left = next.shell.system.timer_left(next.now).unwrap();
        assert!((left - 600.0).abs() < 2.0, "{left}");
    }

    #[test]
    fn it_goes_on_ringing() {
        let mut phone = Phone::new("alarm");
        let alarms = &mut phone.shell.system.alarms;
        alarms.rings = Some(Ring {
            minute: 570,
            keys: vec![alarms.list[1].key],
            since: 0.0,
        });
        let again = |phone: &Phone| {
            let mut next = Phone::new("lock");
            next.shell.restore(&phone.shell.keep());
            next
        };
        let mut next = again(&phone);
        assert!(next.shell.rings());
        next.shell.system.alarms.stop();
        assert!(!next.shell.rings());
        phone.shell.system.alarms.rings = None;
        phone.shell.system.timer = Timer::Rings { since: 0.0 };
        assert!(again(&phone).shell.rings());
    }

    #[test]
    fn everything_comes_back() {
        let mut phone = Phone::new("alarm");
        let s = &mut phone.shell.system;
        (s.dark, s.accent, s.zone, s.timeout) = (true, 3, 180, 300);
        s.passcode = Some("2580".to_owned());
        (s.taste.shape, s.taste.hue, s.taste.clock) = (2, Some(0.25), 3);
        s.taste.message = "Two\nlines \\ and more ".to_owned();
        s.events.list.push(Event {
            title: "Ferry  to\nthe island ".to_owned(),
            day: 20_819,
            minute: None,
            reminds: 4,
            repeat: REPEATS[3].1,
        });
        s.taste.switch_layout(4);
        s.taste.switch_layout(1);
        s.taste.switch_layout(0);
        s.taste.full_stop = false;
        s.shortcuts.taps = true;
        (s.text_size, s.bold, s.calm) = (3, true, true);
        (s.private[1], s.silent[9]) = (true, true);
        s.shortcuts.of = [Shortcut::App(2), Shortcut::Nothing, Shortcut::Torch];
        s.taste.tiles = [11, 12, 13, 0, 1, 2, 3, 4];
        s.saver.at = 2;
        s.saver.switch(true);
        s.taste.warm = crate::taste::When::AtNight;
        s.timer = Timer::Paused {
            left: 61.5,
            whole: 90.0,
        };
        s.stopwatch.toggle(0.0);
        s.stopwatch.laps = vec![1.5, 2.25];
        let kept = phone.shell.keep();
        let mut other = after(&kept);
        let t = &other.shell.system;
        assert!(t.dark && t.accent == 3 && t.zone == 180 && t.timeout == 300);
        assert_eq!(t.taste.hue, Some(0.25));
        assert_eq!(t.events.list, phone.shell.system.events.list);
        assert!(t.private[1] && t.silent[9] && !t.private[2] && !t.silent[1]);
        assert!(t.text_size == 3 && t.bold && t.calm);
        assert_eq!(t.shortcuts, phone.shell.system.shortcuts);
        let keys = |taste: &crate::taste::Taste| (taste.layouts, taste.layout, taste.full_stop);
        assert_eq!(keys(&t.taste), keys(&phone.shell.system.taste));
        assert_eq!(t.taste.layout, 1);
        assert_eq!(t.taste.tiles, [11, 12, 13, 0, 1, 2, 3, 4]);
        assert_eq!(t.saver, phone.shell.system.saver);
        assert_eq!(t.alarms.list, phone.shell.system.alarms.list);
        assert_eq!(t.timer, phone.shell.system.timer);
        assert!(t.stopwatch.since.is_some() && t.stopwatch.laps == [1.5, 2.25]);
        assert_eq!(t.taste.message, "Two\nlines \\ and more ");
        // The passcode still locks.
        other.swipe((200.0, 700.0), (200.0, 300.0), 0.12);
        other.rest();
        assert_eq!(other.showing(), "passcode");
        // And it is the same once more, except for the clock that went on.
        let lines = |text: &str| {
            let lines = text.lines().filter(|line| !line.starts_with("stopwatch"));
            lines.map(str::to_owned).collect::<Vec<_>>()
        };
        assert_eq!(lines(&kept), lines(&other.shell.keep()));
    }

    #[test]
    fn nonsense_changes_nothing() {
        let plain = Phone::new("lock").shell.keep();
        for kept in [
            "",
            "\n\n \n",
            "dark maybe\naccent 99\nzone 99999\nhertz 1\ntimeout 7\nshape -1",
            "alarm\nalarm 5000 1111111 true 0\nalarm 7 11 true\nalarm 7 1111111 perhaps",
            "timer\ntimer runs\ntimer runs NaN 3\ntimer paused inf 3\nstopwatch x y",
            "place\nplace x Clock\nplace 9999 Clock\nplace 3 Nothing\nplace 3 guest-999999",
            "guest\nguest 99 /x\nguest x /x\napp\napp Nothing text\nwarmth 7\nhue -3",
            "event\nevent 5\nevent 20818 99999 0 0 Late\nevent 20818 5 9 0 x\nevent -300000 5 0 0 x\nevent 20818 5 0 0 ",
            "keyboards 0 0 0 0 0 0 0 0 0 0\nkeyboards 1\nkeyboard 3\nkeyboard 99",
            "tiles 1 1 1 1 1 1 1 1\ntiles 8 9 1 2 3 4 5 6\ntiles 1 2",
            "folder\nfolder 1 9 Late\nfolder 0 x y\nfolder 0 9 Alone\ninside 0 Clock\ninside 0 Clock\ninside 5 Notes\ninside x",
            "passcode 12\npasscode abcd\nunknown 7\n\\",
        ] {
            let phone = after(kept);
            assert_eq!(phone.shell.keep(), plain, "{kept}");
        }
    }

    #[test]
    fn folders_come_back() {
        let mut phone = Phone::new("home");
        let folders = vec![
            (7, "Two words".to_owned(), vec![5, 0, 6]),
            (2, folder::NAME.to_owned(), vec![6, 7, 8]),
        ];
        phone.shell.stage.restore_folders(folders);
        phone.rest();
        let all = |phone: &Phone| {
            let all = phone.shell.stage.folders();
            let all = all.map(|(place, name, apps)| (place, name.to_owned(), apps.to_vec()));
            all.collect::<Vec<_>>()
        };
        let there = all(&phone);
        // An app is in one folder only.
        assert_eq!(there[0], (7, "Two words".to_owned(), vec![5, 0, 6]));
        assert_eq!(there[1].2, [7, 8]);
        let other = after(&phone.shell.keep());
        assert_eq!(all(&other), there);
        assert_eq!(other.shell.keep(), phone.shell.keep());
    }

    #[test]
    fn icons_and_notes_come_back() {
        let mut phone = Phone::new("home");
        phone.shell.stage.restore(&[(5, 30), (0, 9)], &[]);
        let mut texts = vec![String::new(); APPS.len()];
        texts[1] = format!("1798744500\t\t{}\n", fold("Milk\nBread"));
        phone.shell.stage.restore(&[], &texts);
        phone.rest();
        assert_eq!(phone.shell.stage.text(1), "Milk\nBread");
        let places: Vec<usize> = phone.shell.stage.places().collect();
        assert!(places[5] == 30 && places[0] == 9);
        // Each has a place of its own.
        let mut all = places.clone();
        all.sort_unstable();
        all.dedup();
        assert_eq!(all.len(), crate::apps::ALL);
        let other = after(&phone.shell.keep());
        assert_eq!(other.shell.stage.places().collect::<Vec<_>>(), places);
        assert_eq!(other.shell.stage.text(1), "Milk\nBread");
    }
}
