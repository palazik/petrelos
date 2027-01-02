// SPDX-License-Identifier: GPL-3.0-or-later
//! The apps. Each one keeps its own state and describes its page in `show`.

mod android;
mod battery;
mod bluetooth;
mod calculator;
mod calendar;
mod check;
mod clock;
mod draw;
mod field;
mod files;
mod glide;
pub(crate) mod line;
mod monitor;
pub(crate) mod notes;
mod opens;
mod package;
mod reader;
mod rows;
mod settings;
mod sheet;
pub(crate) mod sky;
mod style;
mod viewer;
pub(crate) mod weather;
pub(crate) mod web;
mod wheel;
mod wifi;

use std::sync::Arc;

use petrel_render::{Color, Glass, Icon, Look, Painter, Rect, Stamp, mix, rgb};

use crate::android::GUESTS;
use crate::system::System;
use crate::taste::{GLASS, Paint};
use crate::ui::Ui;
use crate::{FOAM, faded, icons};

pub(crate) use bluetooth::COLOR as BLUETOOTH_COLOR;
pub(crate) use clock::left as time_left;
pub(crate) use wifi::COLOR as WIFI_COLOR;

pub(crate) trait App {
    /// Draws the app and answers touches. The page is `WIDTH` by `HEIGHT` points; the top 48 belong to
    /// the status bar, and the last 30 to the edge that closes the app.
    fn show(&mut self, ui: &mut Ui);

    /// It comes to the front.
    fn opened(&mut self) {}

    /// The frame is done. Called also if the app was not in it. `lit` is whether the screen is on.
    fn after(&mut self, _system: &mut System, _lit: bool) {}

    /// Its card was thrown away. It begins at its first page the next time, but forgets nothing that
    /// somebody made in it.
    fn closed(&mut self) {}

    /// Goes to one of its pages, because something outside of it leads there.
    fn visit(&mut self, _page: &str) {}

    /// What in it has these words: a title, a detail, and how `visit` knows it.
    fn find(&self, _words: &str) -> Vec<(String, String, String)> {
        Vec::new()
    }

    /// What was written in it, in lines, for the same app after the interface began anew.
    fn keep(&self) -> String {
        String::new()
    }

    fn restore(&mut self, _kept: &str) {}

    /// Goes to a state for pictures.
    fn pose(&mut self, _name: &str) {}

    /// Everything that was written in it.
    #[cfg(test)]
    fn text(&self) -> String {
        String::new()
    }
}

pub(crate) struct Info {
    pub name: &'static str,
    pub icon: Icon,
    pub color: u32,
}

const fn info(name: &'static str, icon: Icon, color: u32) -> Info {
    Info { name, icon, color }
}

/// In the order in which they are on the home screen at first: four in the dock, then the rest.
pub(crate) const APPS: [Info; 12] = [
    info("Clock", icons::CLOCK, 0x1B5263),
    info("Notes", icons::NOTES, 0xB08429),
    info("Draw", icons::DRAW, 0xB9654B),
    info("Settings", icons::SETTINGS, 0x4B5F8A),
    info("Calendar", icons::CALENDAR, 0x9C4560),
    info("Calculator", icons::CALCULATOR, 0x47506B),
    info("Monitor", icons::MONITOR, 0x3B7350),
    info("Glide", icons::BIRD, 0x2C7F86),
    info("Test", icons::PULSE, 0x6A5A8C),
    info("Files", icons::FOLDER, 0x3F6E9A),
    info("Weather", weather::ICON, 0x3A86B8),
    info("Web", web::ICON, 0x5468C4),
];
/// All places for apps: these, and then the Android apps that somebody put on the home screen.
pub(crate) const ALL: usize = APPS.len() + GUESTS;

/// The place among the Android apps.
pub(crate) fn slot(app: usize) -> Option<usize> {
    app.checked_sub(APPS.len())
}

/// How an app looks from outside. `None` if there is nothing in that place.
pub(crate) struct Face {
    pub name: String,
    pub icon: Icon,
    pub color: u32,
    /// Its own coloured picture, instead of the icon.
    pub stamp: Option<Arc<Stamp>>,
    /// That picture covers the whole tile, and this is the colour around it.
    pub whole: Option<Color>,
}

impl Face {
    /// Draws its picture, if it has one, on a tile with these corners.
    pub fn picture(&self, p: &mut Painter, r: Rect, radius: f32) {
        if let Some(stamp) = &self.stamp {
            if self.whole.is_some() {
                p.stamped(r, radius, stamp);
            } else {
                p.stamped(r.grow(-r.w * 0.13), r.w * 0.1, stamp);
            }
        }
    }
}

pub(crate) fn face(system: &System, app: usize) -> Option<Face> {
    if let Some(info) = APPS.get(app) {
        return Some(Face {
            name: info.name.to_owned(),
            icon: info.icon,
            color: info.color,
            stamp: None,
            whole: None,
        });
    }
    system.guest(slot(app)?).map(|guest| Face {
        name: guest.info.name.clone(),
        icon: icons::PACKAGE,
        color: 0x3B7350,
        stamp: guest.info.icon.clone(),
        whole: guest.info.whole,
    })
}

/// What an app's tile is made of, where it is not see-through.
pub(crate) fn color(system: &System, face: &Face) -> Color {
    if face.stamp.is_some() {
        // Android's icons bring their own shape. A light tile makes them all alike.
        return face.whole.unwrap_or(FOAM);
    }
    match system.taste.paint() {
        Paint::Own => rgb(face.color, 1.0),
        Paint::One => system.accent(),
        Paint::Glass => mix(rgb(0x0B2C38, 1.0), system.accent(), 0.25),
    }
}

/// The tile of an app. On the home screen it may be see-through.
pub(crate) fn skin(system: &System, face: &Face, wide: f32, home: bool) -> Look {
    let radius = system.taste.radius(wide);
    if home && system.taste.paint() == Paint::Glass && face.stamp.is_none() {
        return Look::glass(GLASS, radius, Glass::Own(4.0));
    }
    Look::paint(color(system, face), radius)
}

/// Draws an app's sign on its tile.
pub(crate) fn tile(p: &mut Painter, face: &Face, r: Rect, skin: Look, opacity: f32) {
    let (x, y) = r.center();
    let skin = Look {
        fill: faded(skin.fill, opacity),
        ..skin
    };
    if face.stamp.is_some() {
        p.shape(r, skin);
        let before = p.enter((0.0, 0.0), 1.0, (0.0, 0.0), opacity);
        face.picture(p, r, skin.radius);
        p.leave(before);
        return;
    }
    p.shape(r, skin);
    p.icon(x, y, face.icon, r.w / 2.0, faded(FOAM, opacity));
}

pub(crate) const CLOCK: usize = 0;
pub(crate) const NOTES: usize = 1;
pub(crate) const DRAW: usize = 2;
pub(crate) const SETTINGS: usize = 3;
pub(crate) const CALENDAR: usize = 4;
pub(crate) const CALCULATOR: usize = 5;
pub(crate) const FILES: usize = 9;
pub(crate) const WEATHER: usize = 10;
pub(crate) const WEB: usize = 11;

pub(crate) use calculator::calculate;

/// Whether somebody else may send people to this address.
pub(crate) fn is_web(url: &str) -> bool {
    let start = url.split_once("://").map(|(scheme, _)| scheme);
    start.is_some_and(|s| s.eq_ignore_ascii_case("http") || s.eq_ignore_ascii_case("https"))
}

pub(crate) fn all() -> Vec<Box<dyn App>> {
    let mut all: Vec<Box<dyn App>> = vec![
        Box::new(clock::Clock::new()),
        Box::new(notes::Notes::new()),
        Box::new(draw::Draw::new()),
        Box::new(settings::Settings::new()),
        Box::new(calendar::Calendar::new()),
        Box::new(calculator::Calculator::default()),
        Box::new(monitor::Monitor::new()),
        Box::new(glide::Glide::new()),
        Box::new(check::Check::new()),
        Box::new(files::Files::new()),
        Box::new(weather::Weather::new()),
        Box::new(web::Web::new()),
    ];
    all.extend((0..GUESTS).map(|slot| Box::new(android::Android::new(slot)) as Box<dyn App>));
    all
}
