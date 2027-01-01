// SPDX-License-Identifier: GPL-3.0-or-later
//! The home screen: a few pages side by side above a dock. Icons can be held and moved, and the others
//! make room.

use petrel_motion::{Spring, project, rubber_band};
use petrel_render::{Align, Glass, Look, Rect, rgb};

use crate::apps::{self, ALL, CALENDAR};
use crate::system::System;
use crate::ui::{Feel, Id, Kind, Ui, id, nth};
use crate::wifi::fit;
use crate::{FOAM, HEAVY, MARGIN, MEDIUM, Phase, WIDTH, ease, faded, icons, lerp, part, time};

const DOCK: Rect = Rect::new(MARGIN, 722.0, WIDTH - MARGIN * 2.0, 106.0);
const COLUMNS: usize = 4;
const ROWS: usize = 4;
const PAGES: usize = 3;
/// The places on a page. Those in the dock come before the ones of all pages.
const PAGE: usize = COLUMNS * ROWS;
const PLACES: usize = COLUMNS + PAGE * PAGES;
/// The middle of the lowest row, and how far apart they are.
const LOWEST: f32 = 644.0;
const ROW: f32 = 104.0;
/// How close to the side a finger with an icon turns the page, and how long it has to stay there.
const SIDE: f32 = 22.0;
const TURNS: f64 = 0.5;
const STEP: f32 = DOCK.w / COLUMNS as f32;
const ICON: Id = id("icon");

pub(crate) struct Home {
    /// The place of each app. Those of Android apps that are not there are free.
    places: Vec<usize>,
    /// Where each icon is now, by its middle. All pages are beside each other. Icons in the dock and
    /// in a finger's hand are where the screen is, whatever page that shows.
    at: Vec<(Spring, Spring)>,
    still_on_screen: Vec<bool>,
    /// The page that the screen shows.
    page: Spring,
    /// Since when a finger with an icon is at a side, and at which.
    side: Option<(f64, f64)>,
    /// The icon in a finger's hand, and how far its middle is from the finger.
    held: Option<(usize, f32, f32)>,
    /// Where the finger took it, as long as it was not moved from there.
    still: Option<(f32, f32)>,
    /// Where the finger with the icon is, and the middle of the icon.
    held_at: (f32, f32, f32),
}

/// The page of a place, or none for the dock.
fn page_of(place: usize) -> Option<usize> {
    Some(place.checked_sub(COLUMNS)? / PAGE)
}

/// The middle of the icon in a place, on its page. The lowest row comes first, close to the thumb.
fn middle(place: usize) -> (f32, f32) {
    let x = DOCK.x + STEP * ((place % COLUMNS) as f32 + 0.5);
    let y = match place.checked_sub(COLUMNS) {
        None => DOCK.center().1,
        Some(place) => LOWEST - (place % PAGE / COLUMNS) as f32 * ROW,
    };
    (x, y)
}

/// The same with the pages side by side.
fn middle_of_all(place: usize) -> (f32, f32) {
    let (x, y) = middle(place);
    (x + page_of(place).unwrap_or(0) as f32 * WIDTH, y)
}

/// Moves the zero of a spring's scale.
fn shift(spring: &mut Spring, by: f64) {
    let (value, velocity, target) = (spring.value(), spring.velocity(), spring.target());
    spring.jump(value + by);
    spring.release(velocity);
    spring.set_target(target + by);
}

impl Home {
    pub fn new() -> Self {
        let places: Vec<usize> = (0..ALL).collect();
        let at = places.iter().map(|&place| {
            let (x, y) = middle_of_all(place);
            let spring = |v: f32| Spring::new(f64::from(v), 0.34, 0.82);
            (spring(x), spring(y))
        });
        Self {
            at: at.collect(),
            still_on_screen: places.iter().map(|&p| page_of(p).is_none()).collect(),
            page: Spring::new(0.0, 0.34, 1.0),
            side: None,
            places,
            held: None,
            still: None,
            held_at: (0.0, 0.0, 0.0),
        }
    }

    pub fn places(&self) -> impl Iterator<Item = usize> {
        self.places.iter().copied()
    }

    /// Puts apps into places. All others keep theirs, or get free ones.
    pub fn restore(&mut self, wanted: &[(usize, usize)]) {
        let mut taken = [false; PLACES];
        let mut places = vec![None; self.places.len()];
        for &(app, place) in wanted {
            if place < PLACES && places[app].is_none() && !taken[place] {
                (places[app], taken[place]) = (Some(place), true);
            }
        }
        for (app, place) in places.iter_mut().enumerate() {
            let own = self.places[app];
            if place.is_none() {
                let free = || (COLUMNS..PLACES).chain(0..COLUMNS).find(|&p| !taken[p]);
                let new = Some(own).filter(|&own| !taken[own]).or_else(free);
                let new = new.expect("there are more places than apps");
                (*place, taken[new]) = (Some(new), true);
            }
        }
        self.places = places.into_iter().flatten().collect();
        for (app, &place) in self.places.iter().enumerate() {
            let (x, y) = middle_of_all(place);
            self.at[app].0.jump(f64::from(x));
            self.at[app].1.jump(f64::from(y));
            self.still_on_screen[app] = page_of(place).is_none();
        }
        (self.held, self.still, self.side) = (None, None, None);
        self.page.jump(0.0);
    }

    /// Where an app's icon is on the screen, which may be beside it.
    pub fn icon(&self, app: usize, size: f32) -> Rect {
        let (x, y) = self.middle_now(app);
        Rect::new(x - size / 2.0, y - size / 2.0, size, size)
    }

    fn middle_now(&self, app: usize) -> (f32, f32) {
        let (x, y) = (self.at[app].0.value(), self.at[app].1.value());
        let by = if self.still_on_screen[app] {
            0.0
        } else {
            self.page.value() * f64::from(WIDTH)
        };
        ((x - by) as f32, y as f32)
    }

    /// Whether an icon stays where it is while the pages move.
    fn keep_on_screen(&mut self, app: usize, still: bool) {
        if std::mem::replace(&mut self.still_on_screen[app], still) != still {
            let by = self.page.value() * f64::from(WIDTH);
            shift(&mut self.at[app].0, if still { -by } else { by });
        }
    }

    // Pages

    /// How many pages there are to see. While an icon is in the hand, there is an empty one for it.
    fn pages(&self, system: &System) -> usize {
        let there = (0..ALL).filter(|&app| apps::face(system, app).is_some());
        let last = there.filter_map(|app| page_of(self.places[app])).max();
        let more = usize::from(self.held.is_some());
        (last.unwrap_or(0) + 1 + more).min(PAGES)
    }

    pub fn page(&self) -> f64 {
        self.page.value()
    }

    /// Follows a finger that has moved by `by` points since the pages were at `from`.
    pub fn swipe(&mut self, system: &System, from: f64, by: f64) {
        let last = (self.pages(system) - 1) as f64;
        let to = from - by / f64::from(WIDTH);
        let within = to.clamp(0.0, last);
        self.page.hold(within + rubber_band(to - within, 0.5));
    }

    /// Goes to the page where a finger's speed leads, but never farther than to the next one.
    pub fn let_go(&mut self, system: &System, from: f64, velocity: f64) {
        let speed = -velocity / f64::from(WIDTH);
        let last = (self.pages(system) - 1) as f64;
        let goes = self.page.value() + project(speed, 0.99);
        let from = from.round();
        let to = goes.round().clamp(from - 1.0, from + 1.0).clamp(0.0, last);
        self.page.release(speed);
        self.page.set_target(to);
    }

    /// Nothing holds the pages any more.
    pub fn settle(&mut self) {
        self.page.release(0.0);
    }

    /// Shows the page with an app's icon, because the app goes there. At once if nobody can see it.
    pub fn turn_to(&mut self, app: usize, hidden: bool) {
        let Some(page) = page_of(self.places[app]) else {
            return;
        };
        if hidden {
            self.page.jump(page as f64);
        } else {
            self.page.set_target(page as f64);
        }
    }

    /// A finger that stays at a side with an icon turns the page.
    fn turn(&mut self, ui: &mut Ui, x: f32) {
        let way = match x {
            x if x < SIDE => -1.0,
            x if x > WIDTH - SIDE => 1.0,
            _ => 0.0,
        };
        let now = ui.now();
        match self.side {
            _ if way == 0.0 => self.side = None,
            Some((since, before)) if before == way => {
                ui.keep_moving(); // it has to notice when the time is up
                if now - since > TURNS {
                    self.side = Some((now, way));
                    let last = (self.pages(ui.system) - 1) as f64;
                    let to = (self.page.target() + way).clamp(0.0, last);
                    if to != self.page.target() {
                        self.page.set_target(to);
                        ui.feel(Feel::Tick);
                    }
                }
            }
            _ => {
                self.side = Some((now, way));
                ui.keep_moving();
            }
        }
    }

    fn dots(&self, ui: &mut Ui, arrived: f32) {
        let count = self.pages(ui.system);
        let come = ui.to(id("dots"), f32::from(u8::from(count > 1)), 0.3, 1.0);
        let come = come.clamp(0.0, 1.0) * part(arrived, 0.5, 1.0);
        if come < 0.01 {
            return;
        }
        let y = DOCK.y - 13.0;
        let all = PAGES.min(count.max(2));
        let left = WIDTH / 2.0 - (all - 1) as f32 * 7.0;
        for i in 0..all {
            let near = 1.0 - (self.page.value() as f32 - i as f32).abs().min(1.0);
            let wide = lerp(5.0, 14.0, near);
            let x = left + i as f32 * 14.0;
            let r = Rect::new(x - wide / 2.0, y - 2.5, wide, 5.0);
            let color = faded(FOAM, lerp(0.38, 0.95, near) * come);
            ui.p.shape(r, Look::paint(color, 2.5));
        }
    }

    fn arrange(&mut self) {
        for i in 0..self.places.len() {
            if self.held.is_none_or(|held| held.0 != i) {
                let place = self.places[i];
                self.keep_on_screen(i, page_of(place).is_none());
                let (x, y) = middle_of_all(place);
                self.at[i].0.set_target(f64::from(x));
                self.at[i].1.set_target(f64::from(y));
            }
        }
    }

    /// Draws everything. `arrived` is how far the home screen has come in from the lock screen, `front`
    /// the app that opens or closes and how open it is, and `written` how much is seen of the large
    /// writing. Returns an app that was tapped.
    pub fn show(
        &mut self,
        ui: &mut Ui,
        arrived: f32,
        written: f32,
        front: Option<(usize, f32)>,
        away: impl Fn(usize) -> bool,
    ) -> Option<usize> {
        for (x, y) in &mut self.at {
            ui.spring(x, 0.05);
            ui.spring(y, 0.05);
        }
        ui.spring(&mut self.page, 0.0005);
        if let Some(wall) = ui.system.wall {
            let come = (1.0 - ease(part(arrived, 0.0, 0.8))) * 40.0;
            let weekday = time::weekday(wall);
            let color = faded(FOAM, written);
            ui.p.text(28.0, 132.0 + come, weekday, 44.0, HEAVY, color, Align::Left);
            let day = time::day(wall);
            ui.p.text(
                29.0,
                166.0 + come * 1.4,
                &day,
                20.0,
                MEDIUM,
                color,
                Align::Left,
            );
            let long = ui.system.long_hours;
            if let Some((text, day)) = ui.system.events.next_text(wall, long) {
                let y = 194.0 + come * 1.8;
                let key = id("next event");
                let soft = faded(FOAM, written * (0.85 - 0.3 * ui.pressed(key)));
                ui.p.icon(38.0, y - 5.5, icons::CALENDAR, 17.0, soft);
                let text = fit(ui.p, &text, 16.0, MEDIUM, WIDTH - 90.0);
                ui.p.text(54.0, y, &text, 16.0, MEDIUM, soft, Align::Left);
                let wide = 44.0 + ui.p.width(&text, 16.0, MEDIUM);
                if arrived > 0.9 && ui.tap(key, Rect::new(20.0, 174.0, wide, 32.0)) {
                    ui.system.visit = Some((CALENDAR, Some(day.to_string())));
                }
            }
        }
        let rise = (1.0 - ease(part(arrived, 0.2, 1.0))) * 90.0;
        let dock = Rect::new(DOCK.x, DOCK.y + rise, DOCK.w, DOCK.h);
        ui.p.shape(
            dock,
            Look::glass(rgb(0x062029, 0.36), 38.0, Glass::Own(5.0)),
        );
        self.dots(ui, arrived);
        let mut opened = None;
        let last = self.held.map(|held| held.0);
        let order = (0..ALL).filter(|&i| Some(i) != last).chain(last);
        for i in order.collect::<Vec<_>>() {
            if let Some(app) = self.tile(ui, i, arrived, front, away(i)) {
                opened = Some(app);
            }
        }
        opened
    }

    fn tile(
        &mut self,
        ui: &mut Ui,
        i: usize,
        arrived: f32,
        front: Option<(usize, f32)>,
        away: bool,
    ) -> Option<usize> {
        let app = apps::face(ui.system, i)?;
        let key = nth(ICON, i);
        if ui.long(key) {
            self.held = Some((i, 0.0, 0.0));
            self.keep_on_screen(i, true);
        }
        for s in ui.samples(key) {
            if !matches!(self.held, Some((held, ..)) if held == i) {
                continue;
            }
            match s.phase {
                Phase::Down | Phase::Move => {
                    if s.phase == Phase::Down {
                        let (x, y) = middle(self.places[i]);
                        self.held = Some((i, x - s.x, y - s.y));
                        self.still = Some((s.x, s.y));
                    }
                    let near = |&(x, y): &(f32, f32)| (s.x - x).hypot(s.y - y) < 12.0;
                    self.still = self.still.filter(near);
                    let (_, dx, dy) = self.held.unwrap_or((i, 0.0, 0.0));
                    let (x, y) = (s.x + dx, s.y + dy);
                    self.at[i].0.hold(f64::from(x));
                    self.at[i].1.hold(f64::from(y));
                    self.held_at = (s.x, x, y);
                    self.move_to(ui, i, x, y);
                }
                Phase::Up | Phase::Cancel => {
                    self.at[i].0.release(f64::from(s.vx));
                    self.at[i].1.release(f64::from(s.vy));
                    self.held = None;
                    self.side = None;
                    self.arrange();
                    ui.feel(Feel::Tick);
                    // An Android app that was held and not moved shows what it is, and can go.
                    let still = self.still.take().is_some() && s.phase == Phase::Up;
                    ui.system.android.about = apps::slot(i).filter(|_| still);
                }
            }
        }
        let held = self.held.is_some_and(|held| held.0 == i);
        if held {
            let (finger, x, y) = self.held_at;
            self.turn(ui, finger);
            if self.side.is_some() {
                self.move_to(ui, i, x, y); // the page below it may be another one now
            }
        }
        let size_of_all = ui.system.taste.tile();
        let radius = ui.system.taste.radius(size_of_all);
        let r = self.icon(i, size_of_all);
        if r.x > WIDTH + 24.0 || r.x + r.w < -24.0 {
            return None; // on another page
        }
        ui.hot_unseen(
            key,
            r.grow(75.0 / 2.0 - size_of_all / 2.0 + 5.5),
            Kind::Long,
        );
        let tapped = ui.tapped(key).is_some();
        if away {
            return tapped.then_some(i); // the icon is the app now
        }
        let down = ui.pressed(key);
        let lifted = ui.to(nth(key, 1), f32::from(u8::from(held)), 0.28, 0.7);
        // Each icon comes in a little after the one to its left and below.
        let place = self.places[i];
        let late = (place % COLUMNS) as f32 * 0.07 + (place / COLUMNS) as f32 * 0.09;
        let come = ease(part(arrived, late, 0.62 + late));
        // The others make room for an app that opens.
        let (cx, cy) = r.center();
        let (mut dx, mut dy, mut size) = (0.0, (1.0 - come) * 90.0, lerp(0.8, 1.0, come));
        if let Some((app, open)) = front
            && app != i
        {
            let from = self.icon(app, size_of_all).center();
            let (ax, ay) = (cx - from.0, cy - from.1);
            let long = ax.hypot(ay).max(1.0);
            let push = open.clamp(-0.2, 1.0) * 5200.0 / (long + 60.0);
            dx += ax / long * push;
            dy += ay / long * push;
            size *= 1.0 - open.clamp(0.0, 1.0) * 0.12;
        }
        let grown = size * (1.0 - down * 0.08 * (1.0 - lifted) + lifted * 0.14);
        ui.group((dx, dy), grown, (cx, cy), come, |ui| {
            if lifted > 0.01 {
                let shade = rgb(0x02090D, 0.42 * lifted.min(1.0));
                ui.p.shadow(r, radius, 18.0, shade);
            }
            let skin = apps::skin(ui.system, &app, r.w, true);
            apps::tile(ui.p, &app, r, skin, 1.0);
            // The dock needs no names. A name fades while its icon is on the way there.
            let named = part(DOCK.y - 8.0 - cy, 0.0, 30.0) * (1.0 - lifted.clamp(0.0, 1.0));
            if named > 0.0 && ui.system.taste.names {
                let color = faded(FOAM, named);
                let y = cy + size_of_all / 2.0 + lerp(21.0, 17.0, part(size_of_all, 56.0, 72.0));
                let name = fit(ui.p, &app.name, 13.0, MEDIUM, STEP - 6.0);
                ui.p.text(cx, y, &name, 13.0, MEDIUM, color, Align::Center);
            }
        });
        tapped.then_some(i)
    }

    /// Takes the place under the finger. Whoever is there goes to where the icon was.
    fn move_to(&mut self, ui: &mut Ui, i: usize, x: f32, y: f32) {
        let near = |place: &usize| {
            let (px, py) = middle(*place);
            (px - x).hypot(py - y)
        };
        let page = COLUMNS + self.page.target() as usize * PAGE;
        let here = (0..COLUMNS).chain(page..(page + PAGE).min(PLACES));
        let Some(place) = here.min_by(|a, b| near(a).total_cmp(&near(b))) else {
            return;
        };
        if place == self.places[i] || near(&place) > 44.0 {
            return;
        }
        let before = self.places[i];
        if let Some(other) = self.places.iter().position(|&taken| taken == place) {
            self.places[other] = before;
        }
        self.places[i] = place;
        self.arrange();
        ui.feel(Feel::Tick);
    }
}
