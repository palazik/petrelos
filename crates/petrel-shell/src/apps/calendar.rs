// SPDX-License-Identifier: GPL-3.0-or-later
//! A calendar. Months are beside each other, and a finger pushes them along. Below is what is on the
//! chosen day.

use petrel_motion::Spring;
use petrel_render::{Align, Look, Rect, mix};

use super::line;
use super::notes::Writing;
use super::wheel::Wheel;
use crate::apps::App;
use crate::events::{self, Event, REMINDS, REPEATS, Repeat};
use crate::flow::{Flow, key};
use crate::ui::{Feel, Id, Kind, Stack, Style, Ui, id, nth};
use crate::wifi::fit;
use crate::{BOLD, HEAVY, HEIGHT, MARGIN, MEDIUM, Phase, WIDTH, faded, icons, time};

const DAY: i64 = 86_400;
const NAMES: [&str; 7] = ["Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"];
const STEP: f32 = (WIDTH - MARGIN * 2.0) / 7.0;
const ROW: f32 = 56.0;
const TOP: f32 = 178.0;
const SWIPE: Id = id("months");

pub(crate) struct Calendar {
    /// The month in front, counted from the year 0. It is between two while it moves.
    at: Spring,
    from: f64,
    /// In days since 1970.
    chosen: Option<i64>,
    pages: Stack<Page>,
    step: Option<Option<Page>>,
    /// The event that is being written, and its number in the list if it is there already.
    draft: Option<Draft>,
    /// What is on the chosen day.
    rows: Flow<Event>,
    /// The day whose name is shown, and the side it came from.
    shown: Option<i64>,
    side: f32,
}

#[derive(Clone, Copy, PartialEq, Eq)]
enum Page {
    Months,
    Event,
}

struct Draft {
    number: Option<usize>,
    event: Event,
    title: Writing,
    hour: Wheel,
    minute: Wheel,
}

fn split(month: i64) -> (i64, usize) {
    (month.div_euclid(12), month.rem_euclid(12) as usize + 1)
}

/// The number of the week, as most of the world counts: the first one has the year's first Thursday.
fn week(days: i64) -> i64 {
    let thursday = days - time::day_of_week(days) as i64 + 3;
    let year = time::date(thursday * DAY).2;
    (thursday - time::start(year, 1)) / 7 + 1
}

fn away(days: i64) -> String {
    match days {
        0 => "Today".to_owned(),
        1 => "Tomorrow".to_owned(),
        -1 => "Yesterday".to_owned(),
        2.. => format!("In {days} days"),
        _ => format!("{} days ago", -days),
    }
}

impl Calendar {
    pub fn new() -> Self {
        Self {
            at: Spring::new(0.0, 0.38, 0.95),
            from: 0.0,
            chosen: None,
            pages: Stack::new(Page::Months),
            step: None,
            draft: None,
            rows: Flow::default(),
            shown: None,
            side: 1.0,
        }
    }

    fn month(&mut self, ui: &mut Ui, month: i64, today: i64) {
        let t = ui.theme;
        let (year, number) = split(month);
        let first = time::start(year, number);
        let skip = time::day_of_week(first) as i64;
        for day in 0..time::length(year, number) {
            let cell = skip + day;
            let x = MARGIN + (cell % 7) as f32 * STEP + STEP / 2.0;
            let y = TOP + (cell / 7) as f32 * ROW + ROW / 2.0;
            let days = first + day;
            let own = nth(id("day"), days as usize);
            if ui.tap(own, Rect::new(x - STEP / 2.0, y - ROW / 2.0, STEP, ROW)) {
                self.chosen = Some(days);
                ui.feel(Feel::Tick);
            }
            let is_today = days == today;
            let chosen = self.chosen.unwrap_or(today) == days;
            let on = ui.to(nth(own, 1), f32::from(u8::from(chosen)), 0.3, 0.7);
            let down = ui.pressed(own);
            if on > 0.01 || down > 0.01 {
                let half = 21.0 * on.max(down * 0.9);
                let r = Rect::new(x - half, y - half, half * 2.0, half * 2.0);
                let fill = if is_today {
                    t.accent
                } else {
                    faded(t.ink, 0.12)
                };
                ui.p.shape(r, Look::paint(fill, half * 0.8));
            }
            let color = if is_today {
                // It changes while the light behind it grows.
                mix(t.accent, t.on_accent, on.clamp(0.0, 1.0))
            } else if cell % 7 > 4 {
                t.soft
            } else {
                t.ink
            };
            let face = if is_today { HEAVY } else { MEDIUM };
            let text = (day + 1).to_string();
            ui.p.text(x, y + 6.5, &text, 18.5, face, color, Align::Center);
            let any = f32::from(u8::from(ui.system.events.any_on(days)));
            let any = ui.to(nth(own, 3), any, 0.34, 0.7).max(0.0);
            if any > 0.01 {
                let half = 2.5 * any;
                let dot = Rect::new(x - half, y + 15.0 - half, half * 2.0, half * 2.0);
                let on = if is_today { on.clamp(0.0, 1.0) } else { 0.0 };
                ui.p.shape(dot, Look::paint(mix(t.accent, t.on_accent, on), half));
            }
        }
    }
}

/// "18:05", or that it is all day.
fn when(event: &Event, long: bool) -> String {
    let Some(minute) = event.minute else {
        return "All day".to_owned();
    };
    let time = i64::from(minute) * 60;
    let half = if long { "" } else { time::half(time) };
    format!("{}{}", time::minute(time, long), half.replace(',', ""))
}

impl Calendar {
    /// What is on the chosen day, and a button for more.
    fn day(&mut self, ui: &mut Ui, chosen: i64, today: i64) {
        let t = ui.theme;
        let time = chosen * DAY;
        let area = Rect::new(0.0, 528.0, WIDTH, HEIGHT - 528.0 - 126.0);
        let there = ui.system.events.on(chosen);
        let long = ui.system.long_hours;
        ui.scroll(id("day list"), area, |ui, _| {
            ui.y = 8.0;
            let mut rows = std::mem::take(&mut self.rows);
            let list = &ui.system.events.list;
            let new: Vec<_> = there
                .iter()
                .map(|&i| {
                    (
                        key((chosen, &list[i].title, list[i].minute)),
                        list[i].clone(),
                    )
                })
                .collect();
            rows.set(ui, new);
            let all = rows.arrange(ui, 86.0, |_, _| ROW_LOW);
            ui.card_of(78.0 + all);
            let r = ui.next_row(78.0);
            let x = r.x + 20.0;
            let title = away(chosen - today);
            // Another day comes from its side.
            if self.shown != Some(chosen) {
                self.side = if self.shown.is_some_and(|shown| shown > chosen) {
                    -1.0
                } else {
                    1.0
                };
                self.shown = Some(chosen);
            }
            let new = ui.from(nth(id("day title"), chosen as usize), 0.0, 1.0, 0.3, 1.0);
            let by = ((1.0 - new) * 16.0 * self.side, 0.0);
            ui.group(by, 1.0, (0.0, 0.0), new, |ui| {
                ui.p.text(x, r.y + 33.0, &title, 21.0, BOLD, t.ink, Align::Left);
                let day = format!(
                    "{} {}, week {}",
                    time::weekday(time),
                    time::day(time),
                    week(chosen)
                );
                ui.p.text(x, r.y + 58.0, &day, 14.5, MEDIUM, t.soft, Align::Left);
            });
            let full = ui.system.events.list.len() >= events::MOST;
            let at = (r.x + r.w - 42.0, r.center().1);
            if !full && ui.round(id("new event"), at, 46.0, icons::PLUS, Style::Accent) {
                // The next full hour today, and the morning on any other day.
                let now = ui.system.wall.unwrap_or(0).rem_euclid(DAY) / 3600;
                let hour = if chosen == today {
                    (now as u32 + 1).min(23)
                } else {
                    9
                };
                let event = Event {
                    title: String::new(),
                    day: chosen,
                    minute: Some(hour * 60),
                    reminds: 2,
                    repeat: Repeat::Once,
                };
                self.write(None, event);
                ui.focus(TITLE);
            }
            let mut opens = None;
            rows.draw(ui, |ui, event, at, r| {
                ui.y = r.y;
                let r = ui.next_row(ROW_LOW);
                if let Some(at) = at {
                    let key = nth(id("event"), at);
                    ui.row_light(key, r);
                    if ui.tap(key, r) {
                        opens = Some((there[at], event.clone()));
                    }
                }
                let y = r.center().1 + 6.0;
                let bar = Rect::new(r.x + 20.0, r.y + 14.0, 4.0, r.h - 28.0);
                ui.p.shape(bar, Look::paint(t.accent, 2.0));
                let when = when(event, long);
                let right = r.x + r.w - 20.0;
                ui.p.text(right, y, &when, 15.0, MEDIUM, t.soft, Align::Right);
                let room = r.w - 76.0 - ui.p.width(&when, 15.0, MEDIUM);
                let title = fit(ui.p, &event.title, 17.0, MEDIUM, room);
                ui.p.text(r.x + 36.0, y, &title, 17.0, MEDIUM, t.ink, Align::Left);
            });
            self.rows = rows;
            if let Some((i, event)) = opens {
                self.write(Some(i), event);
            }
            86.0 + all + 8.0
        });
    }

    fn write(&mut self, number: Option<usize>, event: Event) {
        let minute = event.minute.unwrap_or(9 * 60) as usize;
        let mut title = Writing::default();
        title.cursor = event.title.len();
        title.text.clone_from(&event.title);
        self.draft = Some(Draft {
            number,
            event,
            title,
            hour: Wheel::new(minute / 60),
            minute: Wheel::new(minute % 60),
        });
        self.step = Some(Some(Page::Event));
    }

    fn event(&mut self, ui: &mut Ui) {
        let Some(draft) = &mut self.draft else {
            return;
        };
        let t = ui.theme;
        let title = if draft.number.is_some() {
            "Event"
        } else {
            "New event"
        };
        let (mut done, mut deleted) = (false, false);
        let went = ui.page(id("event page"), title, true, |ui| {
            ui.y = 148.0;
            ui.card(1);
            let r = ui.next_row(ROW_TALL);
            let field = Rect::new(r.x + 18.0, r.y + 4.0, r.w - 36.0, r.h - 8.0);
            if line::field(
                ui,
                TITLE,
                field,
                (&mut draft.title, "What is it?", events::LONGEST),
            ) {
                ui.unfocus();
            }
            ui.space(14.0);

            let event = &mut draft.event;
            let whole = event.minute.is_none();
            let room = ui.to(id("wheels"), if whole { 0.0 } else { 160.0 }, 0.36, 1.0);
            ui.card_of(72.0 + room);
            let time = event.day * DAY;
            let day = format!("{} {}", time::weekday(time), time::day(time));
            if ui.switch(id("whole day"), "All day", &day, whole) {
                event.minute = whole.then_some(0);
            }
            let top = ui.y;
            if room > 1.0 {
                let r = Rect::new(MARGIN - 4.0, top, WIDTH - MARGIN * 2.0 + 8.0, room);
                let deaf = ui.deaf;
                ui.deaf |= whole;
                ui.clipped(r, |ui| {
                    let middle = WIDTH / 2.0;
                    let strip = Rect::new(r.x + 14.0, top + 51.0, r.w - 28.0, 46.0);
                    ui.p.shape(strip, Look::paint(faded(t.ink, 0.06), 16.0));
                    ui.p.text(middle, top + 85.0, ":", 32.0, BOLD, t.ink, Align::Center);
                    let wide = r.w / 2.0 - 30.0;
                    let left = Rect::new(middle - 14.0 - wide, top, wide, 148.0);
                    let right = Rect::new(middle + 14.0, top, wide, 148.0);
                    let hour = draft.hour.show(ui, id("event hour"), left, 24);
                    let minute = draft.minute.show(ui, id("event minute"), right, 60);
                    if !whole && event.minute.is_some() {
                        event.minute = Some((hour * 60 + minute) as u32);
                    }
                });
                ui.deaf = deaf;
            }
            ui.y = top + room + 14.0;

            ui.card_of(200.0);
            let names = REMINDS.map(|own| own.0);
            if let Some(i) = ui.choice(id("reminds"), "Remind me", &names, event.reminds) {
                event.reminds = i;
            }
            let at = REPEATS.iter().position(|own| own.1 == event.repeat);
            let names = REPEATS.map(|own| own.0);
            if let Some(i) = ui.choice(id("repeat"), "Repeat", &names, at.unwrap_or(0)) {
                event.repeat = REPEATS[i].1;
            }
            ui.space(14.0);

            let ready = !draft.title.text.trim().is_empty();
            let wide = Rect::new(MARGIN - 4.0, ui.y, WIDTH - MARGIN * 2.0 + 8.0, 56.0);
            let lit = ui.to(id("ready"), f32::from(u8::from(ready)), 0.24, 1.0);
            let deaf = ui.deaf;
            ui.deaf |= !ready;
            ui.group((0.0, 0.0), 1.0, (0.0, 0.0), 0.42 + 0.58 * lit, |ui| {
                done = ui.button(id("save event"), wide, "Save", Style::Accent);
            });
            ui.deaf = deaf;
            ui.y += 66.0;
            if draft.number.is_some() {
                let wide = Rect::new(wide.x, ui.y, wide.w, 56.0);
                deleted = ui.button(id("delete event"), wide, "Delete", Style::Quiet);
                ui.y += 66.0;
            }
            ui.y
        });
        if done || deleted {
            draft.title.text.trim().clone_into(&mut draft.event.title);
            let list = &mut ui.system.events.list;
            match draft.number.filter(|&i| i < list.len()) {
                Some(i) if deleted => drop(list.remove(i)),
                Some(i) => list[i] = draft.event.clone(),
                None => list.push(draft.event.clone()),
            }
            ui.feel(Feel::Click);
        }
        if went || done || deleted {
            ui.unfocus();
            self.step = Some(None);
        }
    }
}

const TITLE: Id = id("event title");
const ROW_TALL: f32 = 58.0;
const ROW_LOW: f32 = 54.0;

impl App for Calendar {
    fn closed(&mut self) {
        *self = Self::new();
    }

    /// The number of a day.
    fn visit(&mut self, page: &str) {
        if let Ok(day) = page.parse::<i64>() {
            // What somebody is writing stays in front.
            if self.pages.front() == Page::Months {
                *self = Self::new();
            }
            self.chosen = Some(day);
            let (_, month, year) = time::date(day * DAY);
            self.at.jump((year * 12 + month as i64 - 1) as f64);
        }
    }

    fn show(&mut self, ui: &mut Ui) {
        let mut pages = std::mem::replace(&mut self.pages, Stack::new(Page::Months));
        pages.show(ui, |ui, page| match page {
            Page::Months => self.months(ui),
            Page::Event => self.event(ui),
        });
        match self.step.take() {
            Some(Some(page)) => pages.push(page),
            Some(None) => pages.pop(),
            None => {}
        }
        self.pages = pages;
    }

    fn pose(&mut self, name: &str) {
        if name == "event" {
            self.write(
                None,
                Event {
                    title: "Ferry to the island".to_owned(),
                    day: 20_820,
                    minute: Some(9 * 60 + 40),
                    reminds: 3,
                    repeat: Repeat::Once,
                },
            );
            self.step = None;
            self.pages.jump(&[Page::Months, Page::Event]);
        }
    }
}

impl Calendar {
    fn months(&mut self, ui: &mut Ui) {
        let t = ui.theme;
        let all = Rect::new(0.0, 0.0, WIDTH, HEIGHT);
        ui.p.shape(all, Look::paint(t.paper, 0.0));
        let Some(wall) = ui.system.wall else {
            ui.p.text(
                28.0,
                122.0,
                "The time is not set",
                24.0,
                HEAVY,
                t.ink,
                Align::Left,
            );
            return;
        };
        let today = wall.div_euclid(DAY);
        let (_, month, year) = time::date(wall);
        let this = year * 12 + month as i64 - 1;
        if self.at.target() == 0.0 {
            self.at.jump(this as f64);
        }
        ui.hot(SWIPE, Rect::new(0.0, 60.0, WIDTH, 520.0), Kind::Swipe);
        for s in ui.samples(SWIPE) {
            match s.phase {
                Phase::Down => {
                    self.from = self.at.value();
                    self.at.hold(self.from);
                }
                Phase::Move => self.at.hold(self.from + f64::from((s.x0 - s.x) / WIDTH)),
                Phase::Up | Phase::Cancel => {
                    let speed = -f64::from(s.vx / WIDTH);
                    let near = self.from.round();
                    let goes = self.at.value() + speed * 0.16;
                    self.at.release(speed);
                    self.at
                        .set_target(goes.round().clamp(near - 1.0, near + 1.0));
                }
            }
        }
        // All of the way at the same pace would take too long from far away.
        let at = {
            self.at.advance(ui.dt());
            if !self.at.settled(0.0006) {
                ui.keep_moving();
            }
            self.at.value()
        };
        let low = at.floor();
        for i in 0..2 {
            let month = low as i64 + i;
            let x = (month as f64 - at) as f32;
            if x.abs() >= 1.0 {
                continue;
            }
            let (year, number) = split(month);
            let opacity = 1.0 - x.abs();
            // The name moves less than the days.
            ui.group((x * 120.0, 0.0), 1.0, (0.0, 0.0), opacity, |ui| {
                let name = time::month(number);
                ui.p.text(26.0, 122.0, name, 38.0, HEAVY, t.ink, Align::Left);
                let after = 26.0 + ui.p.width(name, 38.0, HEAVY) * 0.985 + 12.0;
                ui.p.text(
                    after,
                    122.0,
                    &year.to_string(),
                    22.0,
                    MEDIUM,
                    t.soft,
                    Align::Left,
                );
            });
            let deaf = ui.deaf;
            ui.deaf |= x.abs() > 0.3;
            ui.group((x * WIDTH, 0.0), 1.0, (0.0, 0.0), 1.0, |ui| {
                self.month(ui, month, today)
            });
            ui.deaf = deaf;
        }
        for (i, name) in NAMES.into_iter().enumerate() {
            let x = MARGIN + (i as f32 + 0.5) * STEP;
            ui.p.text(x, 166.0, name, 13.0, MEDIUM, t.soft, Align::Center);
        }

        let chosen = self.chosen.unwrap_or(today);
        self.day(ui, chosen, today);

        let y = 796.0;
        let goes = self.at.target();
        if ui.round(
            id("back"),
            (MARGIN + 32.0, y),
            60.0,
            icons::BACK,
            Style::Quiet,
        ) {
            self.at.set_target(goes - 1.0);
        }
        if ui.round(
            id("on"),
            (WIDTH - MARGIN - 32.0, y),
            60.0,
            icons::FORWARD,
            Style::Quiet,
        ) {
            self.at.set_target(goes + 1.0);
        }
        let middle = Rect::new(MARGIN + 76.0, y - 30.0, WIDTH - MARGIN * 2.0 - 152.0, 60.0);
        if ui.button(id("today"), middle, "Today", Style::Accent) {
            self.chosen = None;
            // From far away it starts close by.
            let this = this as f64;
            if (self.at.value() - this).abs() > 3.0 {
                self.at.jump(this + 3.0 * (self.at.value() - this).signum());
            }
            self.at.set_target(this);
        }
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn weeks() {
        let of = |year, month, day| week(time::start(year, month) + day - 1);
        assert_eq!(of(2026, 12, 31), 53);
        assert_eq!(of(2027, 1, 3), 53);
        assert_eq!(of(2027, 1, 4), 1);
        assert_eq!(of(2024, 12, 30), 1);
        assert_eq!(split(2026 * 12 + 11), (2026, 12));
    }
}
