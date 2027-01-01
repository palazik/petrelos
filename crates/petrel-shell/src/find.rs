// SPDX-License-Identifier: GPL-3.0-or-later
//! Search, which comes up from the home screen: all apps at first, and whatever fits as soon as
//! something is typed.

use petrel_render::{Align, Glass, Icon, Look, Rect, rgb};

use crate::apps::notes::Writing;
use crate::apps::{
    self, ALL, APPS, App, CALCULATOR, CALENDAR, NOTES, SETTINGS, WEATHER, WEB, line,
};
use crate::flow::{Flow, key};
use crate::notices::Goal;
use crate::system::System;
use crate::ui::{Feel, Id, Kind, Ui, id, nth};
use crate::wifi::fit;
use crate::{BOLD, FOAM, HEIGHT, MARGIN, MEDIUM, WIDTH, faded, icons, time};

const LEFT: f32 = MARGIN - 4.0;
const WIDE: f32 = WIDTH - LEFT * 2.0;
const TOP: f32 = 124.0;
const ROW: f32 = 64.0;
/// The most that is found.
const MOST: usize = 24;
const FIELD: Id = id("find field");

/// The pages of the settings: what they are called, what else somebody may call them, and how the
/// settings know them.
const PAGES: [(&str, &str, &str, Icon, u32); 16] = [
    (
        "Controls",
        "tiles quick settings torch silence",
        "tiles",
        icons::CONTROLS,
        0x3F6E9A,
    ),
    (
        "Wi-Fi",
        "wifi wlan network internet password",
        "wifi",
        icons::WIFI,
        apps::WIFI_COLOR,
    ),
    (
        "Bluetooth",
        "devices pair headphones keyboard mouse",
        "bluetooth",
        icons::BLUETOOTH,
        apps::BLUETOOTH_COLOR,
    ),
    (
        "Display",
        "brightness refresh rate 120 hz blur battery percent",
        "display",
        icons::SUN,
        0xB0782A,
    ),
    (
        "Colours",
        "warm light night grey vivid eyes",
        "display",
        icons::SUN,
        0xB0782A,
    ),
    (
        "Look",
        "dark mode theme colour accent night",
        "look",
        icons::MOON,
        0x5B5AA6,
    ),
    (
        "Wallpaper",
        "background picture photo",
        "wallpaper",
        icons::PICTURE,
        0x2C7F86,
    ),
    (
        "Home screen",
        "icons shape size names",
        "looks",
        icons::HOME,
        0x6A5A8C,
    ),
    (
        "Movement",
        "animations speed",
        "movement",
        icons::WAVES[0],
        0x3B7350,
    ),
    (
        "Lock screen",
        "clock notices do not disturb message",
        "locking",
        icons::LOCK,
        0x9C4560,
    ),
    (
        "Passcode",
        "password security code pin",
        "locking",
        icons::LOCK,
        0x9C4560,
    ),
    (
        "Date and time",
        "zone clock hours",
        "time",
        icons::GLOBE,
        0x3A6DA8,
    ),
    (
        "Keyboard",
        "language letters layout typing qwerty qwertz azerty accents",
        "keyboard",
        icons::KEYBOARD,
        0x5A7340,
    ),
    (
        "Developer tools",
        "frame rate touches slow measure",
        "developer",
        icons::CODE,
        0x4A4F6E,
    ),
    (
        "Restart and power off",
        "shut down reboot",
        "power",
        icons::POWER,
        0xB8492F,
    ),
    (
        "About this phone",
        "version model kernel battery",
        "about",
        icons::PHONE,
        0x1B5263,
    ),
];

#[derive(Clone)]
enum Sign {
    App(usize),
    Icon(Icon, u32),
}

#[derive(Clone)]
struct Hit {
    sign: Sign,
    title: String,
    detail: String,
    goal: Goal,
    /// Lower is better.
    rank: u32,
}

impl Hit {
    fn key(&self) -> u64 {
        match &self.goal {
            // A sum stays where it is while it grows.
            Some((CALCULATOR, Some(_))) => 1,
            goal => key((goal, &self.title)),
        }
    }
}

/// How well a name fits what was typed: at its beginning, at that of a word, or anywhere. Every word
/// has to fit.
fn rank(name: &str, typed: &str) -> Option<u32> {
    let name = name.to_lowercase();
    if name.starts_with(typed) {
        return Some(0);
    }
    let words = typed.split_whitespace().map(|word| {
        let begins = |own: &str| own.starts_with(word);
        if name.split([' ', '-']).any(begins) {
            Some(1)
        } else {
            (word.len() > 1 && name.contains(word)).then_some(2)
        }
    });
    words
        .max()
        .flatten()
        .filter(|_| typed.split_whitespace().all(|word| name.contains(word)))
}

/// Every app that is there, by its name.
fn apps_by_name(system: &System) -> Vec<(usize, apps::Face)> {
    let there = (0..ALL).filter_map(|i| Some((i, apps::face(system, i)?)));
    let mut all: Vec<_> = there.collect();
    all.sort_by_key(|(_, face)| face.name.to_lowercase());
    all
}

fn search(system: &System, all: &[Box<dyn App>], typed: &str) -> Vec<Hit> {
    let text = typed.trim().to_lowercase();
    if text.is_empty() {
        return Vec::new();
    }
    let mut hits = Vec::new();
    if let Some(value) = apps::calculate(&text) {
        hits.push(Hit {
            sign: Sign::App(CALCULATOR),
            title: value,
            detail: typed.trim().to_owned(),
            goal: Some((CALCULATOR, Some(text.clone()))),
            rank: 0,
        });
    }
    for (i, face) in apps_by_name(system) {
        if let Some(rank) = rank(&face.name, &text) {
            hits.push(Hit {
                sign: Sign::App(i),
                title: face.name,
                detail: if i < APPS.len() { "App" } else { "Android app" }.to_owned(),
                goal: Some((i, None)),
                rank,
            });
        }
    }
    for (title, more, page, icon, color) in PAGES {
        let there = match page {
            "wifi" => system.wifi.present,
            "bluetooth" => system.blue.state.present,
            _ => true,
        };
        let fits = rank(title, &text).or_else(|| Some(rank(more, &text)? + 2));
        if let Some(rank) = fits.filter(|_| there) {
            hits.push(Hit {
                sign: Sign::Icon(icon, color),
                title: title.to_owned(),
                detail: "Settings".to_owned(),
                goal: Some((SETTINGS, Some(page.to_owned()))),
                rank,
            });
        }
    }
    for app in [NOTES, WEATHER, WEB] {
        for (title, detail, page) in all[app].find(&text) {
            hits.push(Hit {
                sign: Sign::App(app),
                title,
                detail,
                goal: Some((app, Some(page))),
                rank: 3,
            });
        }
    }
    for event in &system.events.list {
        if let Some(rank) = rank(&event.title, &text) {
            hits.push(Hit {
                sign: Sign::App(CALENDAR),
                title: event.title.clone(),
                detail: time::day(event.day * 86_400),
                goal: Some((CALENDAR, Some(event.day.to_string()))),
                rank: rank + 1,
            });
        }
    }
    // What is in an app that is locked stays there. Pages of the settings are no secret.
    hits.retain(|hit| match hit.goal {
        Some((app, Some(_))) => app == SETTINGS || !system.is_private(app),
        _ => true,
    });
    hits.sort_by_key(|hit| hit.rank);
    hits.truncate(MOST);
    hits
}

#[derive(Default)]
pub(crate) struct Find {
    pub typed: Writing,
    rows: Flow<Hit>,
}

impl Find {
    /// Begins with an empty line.
    pub fn open(&mut self, ui: &mut Ui) {
        self.typed = Writing::default();
        ui.scroll_to_start(id("find list"));
        ui.focus(FIELD);
    }

    /// Draws the page. Returns where a tap leads.
    pub fn show(&mut self, ui: &mut Ui, all: &[Box<dyn App>]) -> Goal {
        let field = Rect::new(LEFT, 58.0, WIDE, 52.0);
        ui.p.shape(field, Look::glass(GLASS, 26.0, Glass::OfVeil));
        let (x, y) = (field.x + 28.0, field.center().1);
        ui.p.icon(x, y, icons::SEARCH, 23.0, faded(FOAM, 0.8));
        let before = self.typed.text.clone();
        let inner = Rect::new(field.x + 50.0, field.y, field.w - 100.0, field.h);
        // Nobody searches with large letters.
        ui.memory.exact |= ui.focused(FIELD);
        let entered = line::field(ui, FIELD, inner, (&mut self.typed, "Search", 80));
        if !self.typed.text.is_empty() {
            let clear = id("find clear");
            let at = Rect::new(field.x + field.w - 50.0, field.y, 50.0, field.h);
            let down = ui.pressed(clear);
            let (x, y) = at.center();
            ui.p.icon(x, y, icons::CLOSE, 20.0 - down * 3.0, faded(FOAM, 0.8));
            if ui.tap(clear, at) {
                self.typed = Writing::default();
                ui.focus(FIELD);
            }
        }
        if before != self.typed.text {
            ui.scroll_to_start(id("find list"));
        }
        let hits = search(ui.system, all, &self.typed.text);
        if entered && let Some(first) = hits.first() {
            return first.goal.clone();
        }
        let mut goal = None;
        let area = Rect::new(0.0, TOP, WIDTH, ui.bottom() - TOP);
        let empty = self.typed.text.trim().is_empty();
        ui.scroll(id("find list"), area, |ui, _| {
            let mut tall = 0.0;
            if empty {
                let come = ui.to(id("find all"), 1.0, 0.3, 1.0);
                ui.group((0.0, 0.0), 1.0, (0.0, 0.0), come, |ui| {
                    tall = grid(ui, &mut goal)
                });
                return tall;
            }
            let none = ui.to(
                id("find none"),
                f32::from(u8::from(hits.is_empty())),
                0.3,
                1.0,
            );
            ui.group((0.0, (1.0 - none) * 10.0), 1.0, (0.0, 0.0), none, |ui| {
                let soft = faded(FOAM, 0.75);
                let text = "Nothing like this on the phone";
                ui.p.text(WIDTH / 2.0, 70.0, text, 17.0, MEDIUM, soft, Align::Center);
            });
            self.rows
                .set(ui, hits.iter().map(|hit| (hit.key(), hit.clone())));
            rows(ui, &mut self.rows, &mut goal).max(100.0)
        });
        goal
    }
}

const GLASS: petrel_render::Color = rgb(0x0C2933, 0.55);

fn grid(ui: &mut Ui, goal: &mut Goal) -> f32 {
    let step = WIDE / 4.0;
    let wide = ui.system.taste.tile().min(64.0);
    let all = apps_by_name(ui.system);
    for (at, (i, face)) in all.iter().enumerate() {
        let x = LEFT + (at as f32 % 4.0 + 0.5) * step;
        let y = 42.0 + (at / 4) as f32 * 104.0;
        let key = nth(id("find app"), *i);
        let area = Rect::new(x - step / 2.0, y - 40.0, step, 100.0);
        if ui.tap(key, area) {
            *goal = Some((*i, None));
        }
        let down = ui.pressed(key);
        ui.group((0.0, 0.0), 1.0 - down * 0.08, (x, y), 1.0, |ui| {
            let r = Rect::new(x - wide / 2.0, y - wide / 2.0, wide, wide);
            let skin = apps::skin(ui.system, face, wide, false);
            apps::tile(ui.p, face, r, skin, 1.0);
            let name = fit(ui.p, &face.name, 13.5, MEDIUM, step - 8.0);
            let y = y + wide / 2.0 + 20.0;
            ui.p.text(x, y, &name, 13.5, MEDIUM, FOAM, Align::Center);
        });
    }
    all.len().div_ceil(4) as f32 * 104.0 + 20.0
}

fn rows(ui: &mut Ui, flow: &mut Flow<Hit>, goal: &mut Goal) -> f32 {
    let all = flow.arrange(ui, 0.0, |_, _| ROW);
    if all > 1.0 {
        let card = Rect::new(LEFT, 0.0, WIDE, all);
        ui.p.shape(
            card,
            Look::glass(GLASS, 26.0_f32.min(all / 2.0), Glass::OfVeil),
        );
    }
    flow.draw(ui, |ui, hit, at, r| {
        let r = Rect::new(LEFT, r.y, WIDE, r.h);
        if at.is_some() {
            let key = nth(id("find row"), hit.key() as usize);
            ui.hot(key, r, Kind::Tap);
            if ui.tapped(key).is_some() {
                goal.clone_from(&hit.goal);
                ui.feel(Feel::Tick);
            }
            ui.row_light(key, r);
        }
        let y = r.center().1;
        let sign = Rect::new(r.x + 14.0, y - 19.0, 38.0, 38.0);
        match hit.sign {
            Sign::App(i) => {
                if let Some(face) = apps::face(ui.system, i) {
                    let skin = apps::skin(ui.system, &face, sign.w, false);
                    apps::tile(ui.p, &face, sign, skin, 1.0);
                }
            }
            Sign::Icon(icon, color) => {
                ui.p.shape(sign, Look::paint(rgb(color, 1.0), 12.0));
                ui.p.icon(sign.center().0, y, icon, 22.0, FOAM);
            }
        }
        let (x, wide) = (r.x + 66.0, r.w - 82.0);
        let title = fit(ui.p, &hit.title, 17.0, BOLD, wide);
        ui.p.text(x, y - 2.0, &title, 17.0, BOLD, FOAM, Align::Left);
        let detail = fit(ui.p, &hit.detail, 14.0, MEDIUM, wide);
        let soft = faded(FOAM, 0.7);
        ui.p.text(x, y + 17.0, &detail, 14.0, MEDIUM, soft, Align::Left);
    });
    all + 20.0
}

/// How far a finger pulls until the page is all there.
pub(crate) const TRAVEL: f64 = HEIGHT as f64 * 0.42;

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn what_fits() {
        assert_eq!(rank("Calculator", "cal"), Some(0));
        assert_eq!(rank("Home screen", "scr"), Some(1));
        assert_eq!(rank("Wi-Fi", "fi"), Some(1));
        assert_eq!(rank("Calendar", "end"), Some(2));
        assert_eq!(rank("Home screen", "screen home"), Some(1));
        assert_eq!(rank("Home screen", "home x"), None);
        assert_eq!(rank("Glide", "x"), None);
    }

    #[test]
    fn the_best_comes_first() {
        let system = System::new();
        let all = apps::all();
        let titles = |typed: &str| -> Vec<String> {
            let hits = search(&system, &all, typed);
            hits.into_iter().map(|hit| hit.title).collect()
        };
        assert_eq!(titles("cal")[..2], ["Calculator", "Calendar"]);
        assert_eq!(titles("Passc"), ["Passcode"]);
        assert_eq!(titles("3*4+1")[0], "13");
        assert_eq!(titles("dark"), ["Look"]);
        // There is no radio, so there are no pages about it.
        assert!(titles("wifi").is_empty() && titles("bluetooth").is_empty());
        assert!(titles("  ").is_empty());
    }
}
