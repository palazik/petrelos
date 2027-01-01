// SPDX-License-Identifier: GPL-3.0-or-later
//! The weather at places that somebody chose. Nothing is asked for before there is one. While the app is
//! not open, only the first place is asked for, if the home screen shows it.

use std::sync::Arc;

use petrel_motion::Spring;
use petrel_render::{Align, Color, Icon, Look, Rect, mix, rgb};

use super::field::Field;
use super::rows::card;
use super::sky::{self, Kind, meaning};
use crate::apps::{App, WEATHER};
use crate::files::count;
use crate::flow::{Flow, key as key_of};
use crate::net::{Day, Hour, NetAnswer, NetCommand, Sky, Spot, Weather as Report};
use crate::system::System;
use crate::ui::{Feel, Id, Kind as Touch, Stack, Style, Ui, id, nth};
use crate::wifi::{fit, plain};
use crate::{
    BOLD, FOAM, HEAVY, HEIGHT, MARGIN, MEDIUM, Phase, REGULAR, WIDTH, faded, icons, lerp, time,
};

pub(super) const ICON: Icon = Icon {
    line: "M9.500 3v1.300M4.200 5.200l.900.900M2 10.500h1.300M14.800 5.200l-.900.900M6.300 12.300a3.800 3.800 0 1 1 6.600-3.600M9.500 20.500h7.700a3.800 3.800 0 0 0 .500-7.560a5 5 0 0 0-9.500-.900a4.250 4.250 0 0 0 1.300 8.460z",
    solid: "",
};

const PLACE: Icon = Icon {
    line: "M12 21c-4-4.400-6.500-7.800-6.500-11a6.500 6.500 0 0 1 13 0c0 3.200-2.500 6.600-6.500 11zM12 7.700a2.300 2.300 0 1 0 0 4.600a2.300 2.300 0 1 0 0-4.600z",
    solid: "",
};

/// A report is asked for again after this many seconds, if somebody looks at it.
const FRESH: f64 = 1200.0;
/// After a question that failed.
const AGAIN: f64 = 45.0;
/// How long nothing is typed before places are looked for.
const PAUSE: f64 = 0.45;
const MOST_PLACES: usize = 20;
const HOUR: i64 = 3600;
const DAY: i64 = 86_400;

const FIELD: Id = id("place");
const LIST: Id = id("places");
const CARD: f32 = 112.0;
const HERO: f32 = 236.0;
const LEFT: f32 = MARGIN - 4.0;
const WIDE: f32 = WIDTH - LEFT * 2.0;

#[derive(Clone, Copy, PartialEq, Eq)]
enum Page {
    List,
    /// A place, by its key.
    Place(usize),
    Search,
}

struct Place {
    key: usize,
    spot: Spot,
    /// What is known, and when it came.
    report: Option<(Arc<Report>, f64)>,
    asked: Option<u64>,
    /// When it was asked for the last time.
    tried: Option<f64>,
    trouble: Option<String>,
    gone: bool,
    /// From 0 to 1, how much of its room on the list it has, and how much of its report is seen.
    room: Spring,
    come: Spring,
}

/// What came of looking for a place.
enum Found {
    /// Nobody looked yet.
    Nothing,
    Waiting(u64),
    /// There is at least one, or there is none with this name.
    Places(bool),
    Trouble(String),
}

pub(crate) struct Weather {
    pages: Stack<Page>,
    step: Option<Option<Page>>,
    places: Vec<Place>,
    made: usize,
    fahrenheit: bool,
    /// The home screen shows the first place.
    at_home: bool,
    field: Field,
    /// When the last letter was typed, if nobody looked for it yet.
    typed: Option<f64>,
    found: Found,
    /// The places that were found last. They stay until there are others.
    spots: Vec<Spot>,
    rows: Flow<Spot>,
    /// The place a finger pulls aside, and how far.
    pulled: Option<(usize, f32)>,
    /// The hour that a finger points at.
    hour: Option<usize>,
}

impl Weather {
    pub fn new() -> Self {
        Self {
            pages: Stack::new(Page::List),
            step: None,
            places: Vec::new(),
            made: 0,
            fahrenheit: false,
            at_home: true,
            field: Field::default(),
            typed: None,
            found: Found::Nothing,
            spots: Vec::new(),
            rows: Flow::default(),
            pulled: None,
            hour: None,
        }
    }

    fn heat(&self, celsius: f32) -> String {
        let value = if self.fahrenheit {
            celsius * 1.8 + 32.0
        } else {
            celsius
        };
        // A hyphen is too short beside large digits, and there is no "-0".
        let value = value.round() as i32;
        let sign = if value < 0 { "−" } else { "" };
        format!("{sign}{}°", value.abs())
    }

    fn hear(&mut self, system: &mut System) {
        let now = system.now;
        while let Some((number, answer)) = system.net.answer(WEATHER) {
            match answer {
                NetAnswer::Places(result) => {
                    if matches!(self.found, Found::Waiting(asked) if asked == number) {
                        let (found, spots) = match result {
                            Ok(spots) => (Found::Places(!spots.is_empty()), spots),
                            Err(why) => (Found::Trouble(why), Vec::new()),
                        };
                        (self.found, self.spots) = (found, spots);
                    }
                }
                NetAnswer::Weather(result) => {
                    let mine = |place: &&mut Place| place.asked == Some(number);
                    let Some(place) = self.places.iter_mut().find(mine) else {
                        continue;
                    };
                    place.asked = None;
                    match result {
                        Ok(report) => {
                            if place.report.is_none() {
                                place.come.jump(0.0);
                            }
                            // It is as old as the question: nobody may have looked for hours.
                            let at = place.tried.unwrap_or(now);
                            (place.report, place.trouble) = (Some((report, at)), None);
                        }
                        Err(why) => place.trouble = Some(why),
                    }
                }
                _ => {} // nobody asked for that here
            }
        }
    }

    /// Asks for what is missing or old, for the first places.
    fn refresh(&mut self, system: &mut System, most: usize) {
        let (now, offline) = (system.now, system.is_offline());
        let fresh = FRESH * system.patience();
        for place in self
            .places
            .iter_mut()
            .filter(|place| !place.gone)
            .take(most)
        {
            if offline {
                // Once there is a connection, it is asked for at once.
                place.tried = None;
                continue;
            }
            let old = place.report.as_ref().is_none_or(|(_, at)| now - at > fresh);
            let again = place.tried.is_none_or(|at| now - at > AGAIN);
            if old && again && place.asked.is_none() {
                place.ask(system);
            }
        }
    }

    fn list(&mut self, ui: &mut Ui) {
        ui.page(LIST, "Weather", false, |ui| {
            let mut y = 148.0;
            for i in 0..self.places.len() {
                y = self.entry(ui, i, y);
            }
            let none = self.places.iter().all(|place| place.gone);
            let none = ui.to(id("none"), f32::from(u8::from(none)), 0.36, 1.0);
            let none = none.clamp(0.0, 1.0);
            ui.group((0.0, 0.0), 1.0, (0.0, 0.0), none, welcome);
            ui.y = y + 2.0;
            let deaf = ui.deaf;
            ui.deaf |= none > 0.5;
            ui.group((0.0, 0.0), 1.0, (0.0, 0.0), 1.0 - none, |ui| {
                ui.card_of(124.0);
                self.units(ui);
                let (on, detail) = (self.at_home, "");
                if ui.switch(id("at home"), "First place on the home screen", detail, on) {
                    self.at_home = !on;
                }
                ui.space(4.0);
                ui.note("Weather data by Open-Meteo.com (CC BY 4.0). Places are kept until PetrelOS restarts. Pull one to the left to remove it.");
            });
            ui.deaf = deaf;
            ui.y + 120.0 // clear of the button
        });
        self.places
            .retain(|place| !place.gone || place.room.value() > 0.004);
        let there = self.places.iter().filter(|place| !place.gone).count();
        let at = (WIDTH - 62.0, HEIGHT - 86.0);
        if there < MOST_PLACES {
            let under = Rect::new(at.0 - 32.0, at.1 - 28.0, 64.0, 64.0);
            ui.p.shadow(under, 32.0, 14.0, rgb(0x04121A, 0.25));
            if ui.round(id("new"), at, 64.0, icons::PLUS, Style::Accent) {
                self.field.set("");
                self.start_again();
                self.step = Some(Some(Page::Search));
                ui.focus(FIELD);
            }
        }
    }

    /// One place among the others. Returns where the next one goes.
    fn entry(&mut self, ui: &mut Ui, i: usize, y: f32) -> f32 {
        let (own, gone) = (self.places[i].key, self.places[i].gone);
        let key = nth(id("entry"), own);
        let place = &mut self.places[i];
        place.room.set_target(f64::from(u8::from(!gone)));
        place.room.advance(ui.dt());
        if !place.room.settled(0.002) {
            ui.keep_moving();
        }
        let shown = place.room.value() as f32;
        let come = place.comes(ui);
        let next = y + (CARD + 10.0) * shown.max(0.0);
        if gone && shown < 0.01 {
            return next;
        }
        let r = Rect::new(LEFT, y, WIDE, CARD);
        if !gone {
            ui.hot(nth(key, 2), r, Touch::Swipe);
            ui.hot(key, r, Touch::Tap);
        }
        for s in ui.samples(nth(key, 2)) {
            self.pulled = Some((own, (s.x - s.x0).min(0.0)));
            if matches!(s.phase, Phase::Up | Phase::Cancel) {
                self.pulled = None;
                if s.phase == Phase::Up && s.x - s.x0 + s.vx * 0.12 < -170.0 {
                    self.places[i].forget(ui);
                }
            }
        }
        if ui.tapped(key).is_some() {
            self.step = Some(Some(Page::Place(own)));
        }
        let pull = self.pulled.filter(|pulled| pulled.0 == own);
        let aside = match pull {
            Some((_, x)) => ui.to(nth(key, 3), x, 0.04, 1.0),
            None if self.places[i].gone => ui.to(nth(key, 3), -WIDTH, 0.36, 1.0),
            None => ui.to(nth(key, 3), 0.0, 0.36, 0.82),
        };
        let red = (-aside / 170.0).clamp(0.0, 1.0);
        if red > 0.02 {
            let (x, y) = (r.x + r.w - 34.0, r.center().1);
            let back = Rect::new(r.x + r.w + aside, r.y, -aside, r.h);
            let alert = ui.theme.alert;
            ui.clipped(back, |ui| {
                ui.p.icon(x, y, icons::TRASH, lerp(18.0, 27.0, red), alert);
            });
        }
        let down = ui.pressed(key);
        let scale = (1.0 - down * 0.03) * lerp(0.92, 1.0, shown);
        ui.group((aside, 0.0), scale, r.center(), shown.min(1.0), |ui| {
            let place = &self.places[i];
            if come < 0.998 {
                self.summary(ui, r, place, None);
            }
            let report = place.report.as_ref().map(|(report, _)| &**report);
            ui.group((0.0, 0.0), 1.0, (0.0, 0.0), come, |ui| {
                self.summary(ui, r, place, report);
            });
        });
        next
    }

    fn summary(&self, ui: &mut Ui, r: Rect, place: &Place, report: Option<&Report>) {
        let (words, kind, day) = report.map_or(("", Kind::Clouds, true), |report| {
            let (words, kind) = meaning(report.now.sky);
            (words, kind, report.now.day)
        });
        sky::card(ui.p, r, 24.0, kind, day, (r.x + r.w - 60.0, r.y + 20.0));
        let (x, right) = (r.x + 20.0, r.x + r.w - 20.0);
        let quiet = faded(FOAM, 0.84);
        let heat = report.map_or(String::new(), |report| self.heat(report.now.heat));
        let room = r.w - 56.0 - ui.p.width(&heat, 46.0, HEAVY);
        let name = fit(ui.p, &place.name(), 21.0, BOLD, room);
        ui.p.text(x, r.y + 37.0, &name, 21.0, BOLD, FOAM, Align::Left);
        let region = fit(ui.p, &plain(&place.spot.region), 14.0, REGULAR, room);
        ui.p.text(x, r.y + 57.0, &region, 14.0, REGULAR, quiet, Align::Left);
        let y = r.y + 92.0;
        let Some(report) = report else {
            let text = place.state(ui);
            let text = fit(ui.p, &text, 14.5, MEDIUM, r.w - 40.0);
            ui.p.text(x, y, &text, 14.5, MEDIUM, quiet, Align::Left);
            return;
        };
        sky::sign(ui.p, (x + 15.0, y - 5.0), 36.0, kind, day, sky::white(kind));
        ui.p.text(x + 42.0, y, words, 14.5, MEDIUM, FOAM, Align::Left);
        ui.p.text(right, r.y + 56.0, &heat, 46.0, HEAVY, FOAM, Align::Right);
        if let Some(day) = today(ui, report) {
            let span = format!("{} / {}", self.heat(day.high), self.heat(day.low));
            ui.p.text(right, y, &span, 14.5, MEDIUM, FOAM, Align::Right);
        }
    }

    fn units(&mut self, ui: &mut Ui) {
        let chosen = usize::from(self.fahrenheit);
        if let Some(new) = ui.choice(id("units"), "", &["°C, km/h", "°F, mph"], chosen) {
            self.fahrenheit = new == 1;
        }
    }

    fn place(&mut self, ui: &mut Ui, key: usize) {
        let Some(at) = self.places.iter().position(|place| place.key == key) else {
            return;
        };
        let page = nth(id("report"), key);
        let name = fit(ui.p, &self.places[at].name(), 38.0, HEAVY, WIDTH - 72.0);
        let went = ui.page(page, &name, true, |ui| {
            ui.y = 146.0;
            let place = &mut self.places[at];
            let report = place.report.as_ref().map(|(report, _)| Arc::clone(report));
            let Some(report) = report else {
                place.standing(ui, nth(page, 1));
                return ui.y;
            };
            let region = plain(&place.spot.region);
            let come = place.comes(ui).max(0.004);
            ui.group((0.0, 0.0), 1.0, (0.0, 0.0), come, |ui| {
                self.hero(ui, &report, &region);
                ui.y += 4.0;
                self.places[at].standing(ui, nth(page, 1));
                self.hours(ui, &report);
                self.days(ui, &report);
                self.more(ui, &report);
            });
            ui.y + 16.0
        });
        if went {
            self.step = Some(None);
        }
    }

    /// The sky as it is now.
    fn hero(&self, ui: &mut Ui, report: &Report, region: &str) {
        let r = Rect::new(LEFT, ui.y, WIDE, HERO);
        ui.y += HERO;
        let now = &report.now;
        let (words, kind) = meaning(now.sky);
        let sun = (r.x + r.w - 88.0, r.y + 104.0);
        sky::card(ui.p, r, 30.0, kind, now.day, sun);
        sky::sign(ui.p, sun, 142.0, kind, now.day, sky::white(kind));
        let (x, right) = (r.x + 22.0, r.x + r.w - 22.0);
        ui.p.text(x, r.y + 40.0, words, 20.0, BOLD, FOAM, Align::Left);
        let region = fit(ui.p, region, 14.5, REGULAR, 188.0);
        let quiet = faded(FOAM, 0.84);
        ui.p.text(x, r.y + 61.0, &region, 14.5, REGULAR, quiet, Align::Left);
        let heat = self.heat(now.heat);
        // Three digits and a sign stay beside the cloud, too.
        let size = 108.0 * (186.0 / ui.p.width(&heat, 108.0, HEAVY)).min(1.0);
        let base = r.y + 126.0 + size * 0.352;
        ui.p.text(x - 4.0, base, &heat, size, HEAVY, FOAM, Align::Left);
        let y = r.y + 210.0;
        if let Some(feels) = now.feels {
            let feels = format!("Feels like {}", self.heat(feels));
            ui.p.text(x, y, &feels, 16.0, MEDIUM, FOAM, Align::Left);
        }
        if let Some(day) = today(ui, report) {
            let span = format!("High {}   Low {}", self.heat(day.high), self.heat(day.low));
            ui.p.text(right, y, &span, 16.0, MEDIUM, FOAM, Align::Right);
        }
    }

    /// A line through the next hours, with the chance of rain below it. A finger on it reads one out.
    fn hours(&mut self, ui: &mut Ui, report: &Report) {
        let utc = ui.system.utc();
        let after = |hour: &&Hour| utc.is_none_or(|utc| hour.time + HOUR > utc);
        let hours: Vec<Hour> = report.hours.iter().filter(after).copied().collect();
        if hours.len() < 3 {
            return; // too old to say much
        }
        ui.heading(if hours.len() == 24 {
            "Next 24 hours"
        } else {
            "Next hours"
        });
        ui.card_of(208.0);
        let r = ui.next_row(208.0);
        let t = ui.theme;
        let area = Rect::new(r.x + 26.0, r.y + 76.0, r.w - 52.0, 52.0);
        let step = area.w / (hours.len() - 1) as f32;
        let touch = Rect::new(r.x, r.y, r.w, r.h);
        ui.hot(id("hours"), touch, Touch::Slide);
        let near = |x: f32| {
            ((x - area.x) / step)
                .round()
                .clamp(0.0, hours.len() as f32 - 1.0)
        };
        for s in ui.samples(id("hours")) {
            let over = matches!(s.phase, Phase::Up | Phase::Cancel);
            let new = (!over).then(|| near(s.x) as usize);
            if new.is_some() && new != self.hour {
                ui.feel(Feel::Tick);
            }
            self.hour = new;
        }
        if let Some((x, _)) = ui.tapped(id("hours")) {
            let new = Some(near(x) as usize);
            self.hour = if self.hour == new { None } else { new };
        }
        let chosen = self.hour.and_then(|i| Some((i, hours.get(i)?)));
        let (low, high) = span(hours.iter().map(|hour| hour.heat));
        let tall = (high - low).max(3.0);
        let place = |i: usize| {
            let up = (hours[i].heat - low) / tall;
            (area.x + i as f32 * step, area.y + area.h * (1.0 - up))
        };
        let blue = rgb(0x3F9BCF, 1.0);
        let floor = r.y + 168.0;
        for (i, hour) in hours.iter().enumerate() {
            let chance = hour.rain.unwrap_or(0.0);
            if chance >= 0.05 {
                let tall = 26.0 * chance;
                let bar = Rect::new(place(i).0 - step * 0.34, floor - tall, step * 0.68, tall);
                ui.p.shape(
                    bar,
                    Look::paint(faded(blue, 0.62), (step * 0.2).min(tall / 2.0)),
                );
            }
        }
        ui.p.shape(
            Rect::new(area.x - 6.0, floor, area.w + 12.0, 0.8),
            Look::paint(t.line, 0.0),
        );
        for i in 1..hours.len() {
            let color = warmth((hours[i - 1].heat + hours[i].heat) / 2.0);
            ui.p.line(place(i - 1), place(i), 3.2, color);
        }
        let apart = if hours.len() > 12 { 3 } else { 2 };
        for (i, hour) in hours.iter().enumerate().step_by(apart) {
            let (x, _) = place(i);
            let there = hour.time + report.offset;
            let name = hour_name(there, ui.system.long_hours);
            ui.p.text(x, r.y + 191.0, &name, 12.5, MEDIUM, t.soft, Align::Center);
            if chosen.is_none() {
                let (_, kind) = meaning(hour.sky);
                sky::sign(
                    ui.p,
                    (x, r.y + 26.0),
                    27.0,
                    kind,
                    hour.day,
                    sky::grey(t.dark),
                );
                let heat = self.heat(hour.heat);
                ui.p.text(x + 2.0, r.y + 60.0, &heat, 14.5, BOLD, t.ink, Align::Center);
            }
        }
        let Some((i, hour)) = chosen else {
            return;
        };
        let (x, y) = place(i);
        ui.p.shape(
            Rect::new(x - 0.6, area.y - 8.0, 1.2, floor - area.y + 8.0),
            Look::paint(faded(t.ink, 0.25), 0.0),
        );
        ui.p.shape(
            Rect::new(x - 6.0, y - 6.0, 12.0, 12.0),
            Look::paint(t.card, 6.0),
        );
        ui.p.shape(
            Rect::new(x - 4.0, y - 4.0, 8.0, 8.0),
            Look::paint(t.accent, 4.0),
        );
        let (words, kind) = meaning(hour.sky);
        sky::sign(
            ui.p,
            (r.x + 38.0, r.y + 36.0),
            40.0,
            kind,
            hour.day,
            sky::grey(t.dark),
        );
        let there = hour.time + report.offset;
        let half = if ui.system.long_hours {
            ""
        } else {
            time::half(there).trim_start_matches(',')
        };
        let clock = time::minute(there, ui.system.long_hours);
        let title = format!("{clock}{half}, {}", self.heat(hour.heat));
        ui.p.text(
            r.x + 68.0,
            r.y + 32.0,
            &title,
            17.0,
            BOLD,
            t.ink,
            Align::Left,
        );
        let rain = hour.rain.map_or(String::new(), |rain| {
            format!(", {} chance of rain or snow", percent(rain))
        });
        let detail = fit(ui.p, &format!("{words}{rain}"), 14.0, REGULAR, r.w - 86.0);
        ui.p.text(
            r.x + 68.0,
            r.y + 52.0,
            &detail,
            14.0,
            REGULAR,
            t.soft,
            Align::Left,
        );
    }

    fn days(&self, ui: &mut Ui, report: &Report) {
        const ROW: f32 = 50.0;
        let utc = ui.system.utc();
        let after = |day: &&Day| utc.is_none_or(|utc| day.time + DAY > utc);
        let days: Vec<Day> = report.days.iter().filter(after).copied().collect();
        if days.is_empty() {
            return;
        }
        ui.heading(&format!("Next {}", count(days.len(), "day", "days")));
        ui.card_of(days.len() as f32 * ROW);
        let t = ui.theme;
        let (low, _) = span(days.iter().map(|day| day.low));
        let (_, high) = span(days.iter().map(|day| day.high));
        let whole = (high - low).max(1.0);
        for day in days {
            let r = ui.next_row(ROW);
            let y = r.center().1;
            let base = y + 5.6;
            let here = utc.is_some_and(|utc| (day.time..day.time + DAY).contains(&utc));
            // At noon, so that a change of the clocks does not matter.
            let name = if here {
                "Today"
            } else {
                &time::weekday(day.time + report.offset + DAY / 2)[..3]
            };
            ui.p.text(r.x + 18.0, base, name, 16.5, MEDIUM, t.ink, Align::Left);
            let (_, kind) = meaning(day.sky);
            sky::sign(ui.p, (r.x + 88.0, y), 30.0, kind, true, sky::grey(t.dark));
            if let Some(rain) = day.rain.filter(|rain| *rain >= 0.05) {
                let blue = mix(rgb(0x1F7FB3, 1.0), rgb(0x6DBBE4, 1.0), t.dark);
                ui.p.text(
                    r.x + 145.0,
                    base - 0.4,
                    &percent(rain),
                    14.0,
                    MEDIUM,
                    blue,
                    Align::Right,
                );
            }
            let bar = Rect::new(r.x + 204.0, y - 3.0, 104.0, 6.0);
            ui.p.text(
                bar.x - 10.0,
                base,
                &self.heat(day.low),
                16.0,
                MEDIUM,
                t.soft,
                Align::Right,
            );
            ui.p.text(
                r.x + r.w - 14.0,
                base,
                &self.heat(day.high),
                16.0,
                BOLD,
                t.ink,
                Align::Right,
            );
            ui.p.shape(bar, Look::paint(faded(t.ink, 0.09), 3.0));
            let from = (day.low - low) / whole * bar.w;
            let wide = ((day.high - day.low) / whole * bar.w).max(6.0);
            let lit = Rect::new(bar.x + from.min(bar.w - wide), bar.y, wide, bar.h);
            ui.p.shape(lit, Look::paint(warmth((day.low + day.high) / 2.0), 3.0));
        }
    }

    fn more(&mut self, ui: &mut Ui, report: &Report) {
        let now = &report.now;
        let long = ui.system.long_hours;
        let clock = |utc: i64| {
            let there = utc + report.offset;
            let half = if long {
                ""
            } else {
                time::half(there).trim_start_matches(',')
            };
            format!("{}{half}", time::minute(there, long))
        };
        let mut rows = Vec::new();
        if let Some((speed, from)) = now.wind {
            let speed = if self.fahrenheit {
                format!("{:.0} mph", speed / 1.609_344)
            } else {
                format!("{speed:.0} km/h")
            };
            rows.push(("Wind", format!("{speed} from the {}", direction(from))));
        }
        if let Some(humid) = now.humid {
            rows.push(("Humidity", percent(humid)));
        }
        if let Some(day) = today(ui, report) {
            if let Some(rise) = day.sunrise {
                rows.push(("Sunrise", clock(rise)));
            }
            if let Some(set) = day.sunset {
                rows.push(("Sunset", clock(set)));
            }
        }
        if let Some(utc) = ui.system.utc()
            && Some(utc + report.offset) != ui.system.wall
        {
            rows.push(("Local time", clock(utc)));
        }
        if !rows.is_empty() {
            ui.heading("Now and today");
            ui.card_of(rows.len() as f32 * 52.0);
            for (name, value) in &rows {
                ui.info(name, value);
            }
        }
        ui.space(14.0);
        ui.card_of(64.0);
        self.units(ui);
        ui.space(4.0);
        ui.note("Weather data by Open-Meteo.com (CC BY 4.0). They are told the place, and see your internet address like every server.");
    }

    fn search(&mut self, ui: &mut Ui) {
        let typed = self.field.typed(ui, FIELD, false, 60);
        if typed.changed {
            self.typed = Some(ui.now());
        }
        self.look(ui, typed.enter);
        let went = ui.page(id("search"), "Add a place", true, |ui| {
            let r = Rect::new(LEFT, 148.0, WIDE, 54.0);
            if self
                .field
                .show(ui, FIELD, r, PLACE, "Name of a city or town")
            {
                self.start_again();
            }
            ui.y = 216.0;
            let offline = ui.system.is_offline();
            let text = match &self.found {
                _ if offline => "There is no connection to the internet.",
                Found::Nothing => {
                    "What you type here is sent to Open-Meteo.com, to find the place."
                }
                Found::Waiting(_) if self.spots.is_empty() => "Looking…",
                Found::Places(false) => "No place with this name was found.",
                Found::Waiting(_) | Found::Places(true) => "",
                Found::Trouble(why) => why,
            };
            let text = text.to_owned();
            let (top, bottom) = (ui.y, self.results(ui, text.is_empty()));
            // It waits until the places below it made room.
            let free = (1.0 - (bottom - top) / 64.0).clamp(0.0, 1.0);
            let key = nth(id("told"), key_of(&text) as usize);
            let come = ui.from(key, 0.0, 1.0, 0.24, 1.0) * free;
            let (x, soft) = (MARGIN + 16.0, ui.theme.soft);
            ui.group((0.0, 0.0), 1.0, (0.0, 0.0), come, |ui| {
                ui.paragraph(x, top + 14.0, WIDE - 40.0, &text, 15.0, MEDIUM, soft);
            });
            bottom.max(top + 60.0) + 20.0
        });
        if went {
            self.step = Some(None);
            ui.unfocus();
        }
    }

    /// Those that were there before the app was seen do not come one by one.
    fn all_there(&mut self) {
        for place in &mut self.places {
            place.room.jump(1.0);
        }
    }

    /// Nothing is looked for, and nothing was found.
    fn start_again(&mut self) {
        (self.found, self.typed) = (Found::Nothing, None);
        self.spots.clear();
    }

    /// Looks for what was typed, once it stays as it is.
    fn look(&mut self, ui: &mut Ui, now: bool) {
        let Some(since) = self.typed else {
            return;
        };
        let name = self.field.text().trim();
        if name.chars().count() < 2 {
            self.start_again();
            return;
        }
        if ui.system.is_offline() {
            return;
        }
        if !now && ui.now() - since < PAUSE {
            ui.keep_moving(); // it has to notice when the time is up
            return;
        }
        if let Found::Waiting(before) = self.found {
            ui.system.net.cancel(before);
        }
        let number = ui
            .system
            .net
            .ask(WEATHER, NetCommand::Places(name.to_owned()));
        (self.found, self.typed) = (Found::Waiting(number), None);
    }

    /// The places that were found. Returns where they end.
    fn results(&mut self, ui: &mut Ui, shown: bool) -> f32 {
        let spots = self.spots.iter().filter(|_| shown);
        let own = |spot: &Spot| key_of((spot.latitude.to_bits(), spot.longitude.to_bits()));
        self.rows
            .set(ui, spots.map(|spot| (own(spot), spot.clone())));
        let mut chosen = None;
        card(ui, &mut self.rows, 64.0, |ui, spot, _, r| {
            let t = ui.theme;
            let key = nth(id("result"), own(spot) as usize);
            if ui.tap(key, r) {
                chosen = Some(spot.clone());
            }
            ui.row_light(key, r);
            let (x, y, wide) = (r.x + 18.0, r.center().1, r.w - 36.0);
            let region = plain(&spot.region);
            let first = if region.is_empty() { y + 6.0 } else { y - 3.0 };
            let name = fit(ui.p, &plain(&spot.name), 17.0, MEDIUM, wide);
            ui.p.text(x, first, &name, 17.0, MEDIUM, t.ink, Align::Left);
            let region = fit(ui.p, &region, 14.0, REGULAR, wide);
            ui.p.text(x, y + 17.0, &region, 14.0, REGULAR, t.soft, Align::Left);
        });
        let bottom = ui.y;
        let Some(spot) = chosen else {
            return bottom;
        };
        ui.feel(Feel::Click);
        ui.unfocus();
        self.add(spot);
        self.step = Some(None); // it is on the list now
        bottom
    }

    /// A place that is there already stays one.
    fn add(&mut self, spot: Spot) {
        let same = |place: &&mut Place| place.spot == spot;
        if let Some(place) = self.places.iter_mut().find(same) {
            place.gone = false;
            return;
        }
        self.made += 1;
        self.places.push(Place {
            key: self.made,
            spot,
            report: None,
            asked: None,
            tried: None,
            trouble: None,
            gone: false,
            room: Spring::new(0.0, 0.34, 0.92),
            come: Spring::new(1.0, 0.36, 1.0),
        });
    }
}

impl Place {
    /// How much is seen of a report that just came.
    fn comes(&mut self, ui: &mut Ui) -> f32 {
        self.come.set_target(1.0);
        self.come.advance(ui.dt());
        if !self.come.settled(0.002) {
            ui.keep_moving();
        }
        self.come.value().clamp(0.0, 1.0) as f32
    }

    fn name(&self) -> String {
        plain(&self.spot.name)
    }

    fn ask(&mut self, system: &mut System) {
        let command = NetCommand::Weather(self.spot.latitude, self.spot.longitude);
        self.asked = Some(system.net.ask(WEATHER, command));
        self.tried = Some(system.now);
    }

    fn forget(&mut self, ui: &mut Ui) {
        self.gone = true;
        ui.feel(Feel::Click);
        if let Some(asked) = self.asked.take() {
            ui.system.net.cancel(asked);
        }
    }

    /// How old the report is, with a way to get a new one.
    fn standing(&mut self, ui: &mut Ui, key: Id) {
        let text = self.state(ui);
        let troubled = self.is_troubled(ui);
        let t = ui.theme;
        let color = if troubled { t.alert } else { t.soft };
        let (x, y) = (MARGIN + 16.0, ui.y + 24.0);
        let tall = ui.paragraph(x, y, WIDE - 90.0, &text, 14.5, MEDIUM, color);
        let at = (WIDTH - MARGIN - 22.0, y - 5.0 + (tall - 20.0) / 2.0);
        ui.y = y + tall.max(30.0) - 12.0;
        if self.asked.is_none()
            && !ui.system.is_offline()
            && ui.round(key, at, 38.0, icons::RESTART, Style::Quiet)
        {
            self.ask(ui.system);
        }
    }

    fn is_troubled(&self, ui: &Ui) -> bool {
        self.trouble.is_some() || ui.system.is_offline()
    }

    /// How old the report is, and what stands in the way of a new one.
    fn state(&self, ui: &Ui) -> String {
        let why = match &self.trouble {
            _ if ui.system.is_offline() => Some("There is no connection to the internet."),
            Some(why) if self.asked.is_none() => Some(why.as_str()),
            _ => None,
        };
        let Some((_, at)) = self.report else {
            return why.unwrap_or("Asking for the weather…").to_owned();
        };
        let age = age(ui.now() - at);
        match why {
            Some(why) => format!("{why} Last updated {age}."),
            None if self.asked.is_some() => format!("Updated {age}. Asking again…"),
            None => format!("Updated {age}"),
        }
    }
}

fn age(seconds: f64) -> String {
    let minutes = (seconds / 60.0) as usize;
    match minutes {
        0 => "just now".to_owned(),
        1..60 => format!("{} ago", count(minutes, "minute", "minutes")),
        60..2880 => format!("{} ago", count(minutes / 60, "hour", "hours")),
        _ => format!("{} ago", count(minutes / 1440, "day", "days")),
    }
}

/// The day it is there now, as far as the time is known.
fn today<'a>(ui: &Ui, report: &'a Report) -> Option<&'a Day> {
    let Some(utc) = ui.system.utc() else {
        return report.days.first();
    };
    let now = |day: &&Day| (day.time..day.time + DAY).contains(&utc);
    report.days.iter().find(now)
}

/// The lowest and the highest.
fn span(values: impl Iterator<Item = f32>) -> (f32, f32) {
    values.fold((f32::MAX, f32::MIN), |(low, high), v| {
        (low.min(v), high.max(v))
    })
}

fn percent(part: f32) -> String {
    format!("{:.0}%", part * 100.0)
}

/// From blue for frost to red for heat.
fn warmth(heat: f32) -> Color {
    const STEPS: [(f32, u32); 6] = [
        (-15.0, 0x6A7FD0),
        (0.0, 0x4A9AD4),
        (10.0, 0x3FA79A),
        (18.0, 0x8DAE4B),
        (26.0, 0xE0A030),
        (35.0, 0xD9502F),
    ];
    let mut color = rgb(STEPS[0].1, 1.0);
    for pair in STEPS.windows(2) {
        let (from, to) = (pair[0], pair[1]);
        if heat > from.0 {
            let t = ((heat - from.0) / (to.0 - from.0)).min(1.0);
            color = mix(rgb(from.1, 1.0), rgb(to.1, 1.0), t);
        }
    }
    color
}

fn direction(degrees: f32) -> &'static str {
    const NAMES: [&str; 8] = [
        "north",
        "northeast",
        "east",
        "southeast",
        "south",
        "southwest",
        "west",
        "northwest",
    ];
    NAMES[(degrees.rem_euclid(360.0) / 45.0).round() as usize % 8]
}

/// "18", or "6 PM" with short hours.
fn hour_name(local: i64, long: bool) -> String {
    let hour = local.rem_euclid(DAY) / HOUR;
    if long {
        return format!("{hour:02}");
    }
    let half = if hour < 12 { "AM" } else { "PM" };
    format!("{} {half}", (hour + 11) % 12 + 1)
}

fn welcome(ui: &mut Ui) {
    let t = ui.theme;
    let (x, y) = (WIDTH / 2.0, 330.0);
    sky::sign(
        ui.p,
        (x, y - 6.0),
        104.0,
        Kind::Mixed,
        true,
        sky::grey(t.dark),
    );
    let title = "Whose sky shall it be?";
    ui.p.text(x, y + 84.0, title, 19.0, MEDIUM, t.ink, Align::Center);
    let hint = "Tap the plus to choose a place. Until then, nothing is asked.";
    ui.p.text(x, y + 110.0, hint, 13.5, REGULAR, t.soft, Align::Center);
}

impl App for Weather {
    fn show(&mut self, ui: &mut Ui) {
        self.hear(ui.system);
        self.refresh(ui.system, MOST_PLACES);
        let mut pages = std::mem::replace(&mut self.pages, Stack::new(Page::List));
        pages.show(ui, |ui, page| match page {
            Page::List => self.list(ui),
            Page::Place(key) => self.place(ui, key),
            Page::Search => self.search(ui),
        });
        self.pages = pages;
        match self.step.take() {
            Some(Some(page)) => self.pages.push(page),
            Some(None) => self.pages.pop(),
            None => {}
        }
        if self.pages.front() != Page::Search && ui.focused(FIELD) {
            ui.unfocus();
        }
    }

    fn after(&mut self, system: &mut System, lit: bool) {
        if lit && self.at_home {
            self.hear(system);
            self.refresh(system, 1);
        }
        let first = self.places.iter().find(|place| !place.gone);
        system.sky = first.filter(|_| self.at_home).and_then(|place| {
            let (report, at) = place.report.as_ref()?;
            // What is older says nothing about now.
            (system.now - at < 2.0 * HOUR as f64).then(|| Sky {
                heat: self.heat(report.now.heat),
                sky: report.now.sky,
                day: report.now.day,
                page: place.key.to_string(),
            })
        });
    }

    fn closed(&mut self) {
        self.hour = None;
        // Whoever has only one place wants to see it at once.
        match self.places.as_slice() {
            [only] if !only.gone => self.pages.jump(&[Page::List, Page::Place(only.key)]),
            _ => self.pages.jump(&[Page::List]),
        }
    }

    fn visit(&mut self, page: &str) {
        let key = page.parse().ok();
        let mut there = self.places.iter().filter(|place| !place.gone);
        if let Some(place) = there.find(|place| Some(place.key) == key) {
            self.pages.jump(&[Page::List, Page::Place(place.key)]);
        }
    }

    fn find(&self, words: &str) -> Vec<(String, String, String)> {
        let fits = |place: &&Place| {
            let name = place.spot.name.to_lowercase();
            !place.gone && words.split_whitespace().all(|word| name.contains(word))
        };
        let found = self.places.iter().filter(fits);
        found
            .map(|place| (place.name(), "Weather".to_owned(), place.key.to_string()))
            .collect()
    }

    fn keep(&self) -> String {
        let mut kept = format!("fahrenheit\t{}\nhome\t{}\n", self.fahrenheit, self.at_home);
        for place in self.places.iter().filter(|place| !place.gone) {
            let spot = &place.spot;
            let (name, region) = (plain(&spot.name), plain(&spot.region));
            let line = format!(
                "place\t{}\t{}\t{name}\t{region}\n",
                spot.latitude, spot.longitude
            );
            kept += &line;
        }
        kept
    }

    fn restore(&mut self, kept: &str) {
        for line in kept.lines() {
            let parts: Vec<&str> = line.split('\t').collect();
            match parts[..] {
                ["fahrenheit", is] => self.fahrenheit = is == "true",
                ["home", is] => self.at_home = is == "true",
                ["place", latitude, longitude, name, region] if self.places.len() < MOST_PLACES => {
                    let number =
                        |text: &str, most: f64| text.parse().ok().filter(|v: &f64| v.abs() <= most);
                    let place = number(latitude, 90.0).zip(number(longitude, 180.0));
                    if let Some((latitude, longitude)) = place {
                        self.add(Spot {
                            name: name.to_owned(),
                            region: region.to_owned(),
                            latitude,
                            longitude,
                        });
                    }
                }
                _ => {}
            }
        }
        self.all_there();
    }

    fn pose(&mut self, name: &str) {
        *self = Self::new();
        let spot = |name: &str, region: &str| Spot {
            name: name.to_owned(),
            region: region.to_owned(),
            latitude: 0.0,
            longitude: 0.0,
        };
        let spots = [
            ("Example Harbour", "Example County, Example Land", 61, 5.9),
            ("Example Hills", "Example Land", 75, -7.0),
            ("Example Island with a long name", "Example Sea", 0, 29.4),
            ("Example City", "Far away", 95, 21.0),
        ];
        if name == "weather-empty" {
            return;
        }
        for (i, (name, region, sky, heat)) in spots.into_iter().enumerate() {
            self.add(Spot {
                latitude: i as f64,
                ..spot(name, region)
            });
            self.places[i].report = Some((Arc::new(example(sky, heat, i as i64 * -4)), 0.0));
        }
        self.places[3].report = None;
        self.places[3].trouble = Some("The server does not answer.".to_owned());
        self.places[3].tried = Some(0.0);
        self.all_there();
        let page = match name {
            "weather-places" => return,
            "weather-search" => {
                self.field.set("Example");
                let names = ["Example", "Example Bay", "Example upon the River"];
                let found = names.map(|name| spot(name, "Example County, Example Land"));
                (self.found, self.spots) = (Found::Places(true), found.to_vec());
                Page::Search
            }
            "weather-snow" => Page::Place(2),
            "weather-sun" => Page::Place(3),
            "weather-trouble" => Page::Place(4),
            _ => Page::Place(1),
        };
        if name == "weather-hour" {
            self.hour = Some(9);
        }
        self.pages.jump(&[Page::List, page]);
    }

    #[cfg(test)]
    fn text(&self) -> String {
        let places = self.places.iter().filter(|place| !place.gone);
        let words = places.map(|place| match (&place.report, &place.trouble) {
            (Some((report, _)), _) => format!("{} {}", place.spot.name, report.now.heat),
            (None, Some(why)) => format!("{}: {why}", place.spot.name),
            (None, None) => format!("{}…", place.spot.name),
        });
        words.collect::<Vec<_>>().join(", ")
    }
}

/// Made up, for pictures and tests.
pub(crate) fn example(sky: u8, heat: f32, hours_from_utc: i64) -> Report {
    const NOW: i64 = 1_798_743_600;
    let offset = hours_from_utc * HOUR;
    let wave = |i: i64, by: f32| ((i as f32) * by).sin();
    let hour = |i: i64| Hour {
        time: NOW + i * HOUR,
        heat: heat + wave(i, 0.27) * 3.5,
        sky: if i < 8 {
            sky
        } else {
            [2, 3, 1][i as usize / 8 % 3]
        },
        day: (7..18).contains(&((NOW + offset) / HOUR + i).rem_euclid(24)),
        rain: Some((wave(i, 0.35) * 0.9).max(0.0)),
    };
    let start = (NOW + offset).div_euclid(DAY) * DAY - offset;
    let day = |i: i64| Day {
        time: start + i * DAY,
        low: heat - 4.0 + wave(i, 1.3) * 3.0,
        high: heat + 2.0 + wave(i, 0.9) * 3.0,
        sky: [sky, 3, 61, 2, 0, 73, 45][i as usize],
        rain: Some([0.8, 0.1, 0.9, 0.0, 0.0, 0.55, 0.2][i as usize]),
        sunrise: Some(start + i * DAY + 8 * HOUR + 1260),
        sunset: Some(start + i * DAY + 16 * HOUR + 840),
    };
    Report {
        offset,
        now: crate::net::Now {
            heat,
            sky,
            day: hour(0).day,
            feels: Some(heat - 3.0),
            humid: Some(0.87),
            wind: Some((21.0, 230.0)),
        },
        hours: (0..24).map(hour).collect(),
        days: (0..7).map(day).collect(),
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn words_for_numbers() {
        let mut weather = Weather::new();
        let shown = [-0.4, -7.5, 21.4].map(|heat| weather.heat(heat));
        assert_eq!(shown, ["0°", "−8°", "21°"]);
        weather.fahrenheit = true;
        assert_eq!(weather.heat(-40.0), "−40°");
        assert_eq!(
            [0.0, 22.0, 200.0, 359.0].map(direction),
            ["north", "north", "south", "north"]
        );
        assert_eq!(
            [0.0, 61.0, 7300.0].map(age),
            ["just now", "1 minute ago", "2 hours ago"]
        );
        assert_eq!(
            [0, 12, 23].map(|hour| hour_name(hour * HOUR, false)),
            ["12 AM", "12 PM", "11 PM"]
        );
        assert_eq!(warmth(f32::MAX), rgb(0xD9502F, 1.0));
    }

    #[test]
    fn places_and_units_are_taken_over() {
        let mut weather = Weather::new();
        weather.pose("weather-places");
        weather.fahrenheit = true;
        weather.places[1].gone = true;
        let mut next = Weather::new();
        next.restore(&weather.keep());
        let names = |weather: &Weather| {
            weather
                .places
                .iter()
                .map(|p| p.spot.clone())
                .collect::<Vec<_>>()
        };
        weather.places.remove(1);
        assert_eq!(names(&next), names(&weather));
        assert!(next.fahrenheit);
        next.restore("place\tNaN\t1\ta\tb\nplace\t91\t0\ta\tb\nplace\t1\nrubbish\n\t\n");
        assert_eq!(next.places.len(), 3);
        // Search finds them, and leads there.
        let found = next.find("island name");
        next.visit(&found[0].2);
        assert!(next.pages.front() == Page::Place(next.places[1].key));
    }

    #[test]
    fn a_place_is_there_once() {
        let mut weather = Weather::new();
        weather.pose("weather-places");
        let spot = weather.places[0].spot.clone();
        weather.places[0].gone = true;
        weather.add(spot);
        assert_eq!(weather.places.len(), 4);
        assert!(!weather.places[0].gone);
    }
}
