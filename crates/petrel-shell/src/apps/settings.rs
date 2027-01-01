// SPDX-License-Identifier: GPL-3.0-or-later
//! The settings app. Everything in it takes effect at once.

use petrel_render::{Align, Look, Rect, rgb};

use crate::apps::battery;
use crate::apps::bluetooth::{self, BluetoothPages, Way};
use crate::apps::notes::Writing;
use crate::apps::style;
use crate::apps::wifi::{COLOR, FIELD, WifiPages};
use crate::apps::{APPS, App, CALENDAR, CLOCK, FILES, SETTINGS};
use crate::bluetooth::BluetoothCommand;
use crate::keyboard::LAYOUTS;
use crate::shortcuts::{CORNERS, PLACES, Shortcut};
use crate::system::{LANDS, Link, PACES, RATES, Request, System, TEXT_SIZES, TIMES};
use crate::taste::SHAPES;
use crate::ui::{Feel, ROW, Stack, Style, Ui, id, nth};
use crate::{BOLD, MARGIN, MEDIUM, REGULAR, WIDTH, controls, faded, icons, lerp, time, wifi};

#[derive(Clone, Copy, PartialEq, Eq)]
enum Page {
    Main,
    Wifi,
    WifiPassword,
    Bluetooth,
    Gadget,
    Pairing,
    Display,
    Battery,
    Wallpaper,
    Look,
    Home,
    Tiles,
    Movement,
    Access,
    Gestures,
    Shortcut,
    Private,
    Telling,
    Lock,
    Passcode,
    Time,
    Keyboard,
    Vibration,
    Developer,
    Phone,
    System,
}

pub(crate) struct Settings {
    pages: Stack<Page>,
    /// How many digits the new passcode shall have.
    digits: usize,
    /// The place that a shortcut is chosen for.
    place: usize,
    /// The passcode that is being typed, and the first try once it has to be repeated.
    typed: String,
    first: Option<String>,
    differs: bool,
    /// What waits for a second tap, and since when.
    asking: Option<(Request, f64)>,
    /// Where the page that is drawn now wants to go.
    step: Option<Step>,
    tried: bool,
    wifi: WifiPages,
    bluetooth: BluetoothPages,
    /// The line for the lock screen.
    message: Writing,
    /// The place for a tile that is being changed.
    slot: usize,
    /// Where a finger is on the graph of the battery.
    finger: Option<f32>,
}

enum Step {
    To(Page),
    Back,
}

impl Settings {
    pub fn new() -> Self {
        Self {
            pages: Stack::new(Page::Main),
            digits: 4,
            place: 0,
            typed: String::new(),
            first: None,
            differs: false,
            asking: None,
            step: None,
            tried: false,
            wifi: WifiPages::default(),
            bluetooth: BluetoothPages::default(),
            message: Writing::default(),
            slot: 0,
            finger: None,
        }
    }

    fn page(&mut self, ui: &mut Ui, page: Page) {
        let (title, draw): (_, fn(&mut Self, &mut Ui)) = match page {
            Page::Main => ("Settings", Self::main),
            Page::Wifi => ("Wi-Fi", Self::wifi),
            Page::WifiPassword => ("Password", Self::wifi_password),
            Page::Bluetooth => ("Bluetooth", Self::bluetooth),
            Page::Gadget => ("Device", Self::gadget),
            Page::Pairing => ("Pairing", Self::pairing),
            Page::Display => ("Display", Self::display),
            Page::Battery => ("Battery", Self::battery),
            Page::Wallpaper => ("Wallpaper", Self::wallpaper),
            Page::Look => ("Look", Self::look),
            Page::Home => ("Home screen", Self::home),
            Page::Tiles => ("Controls", Self::tiles),
            Page::Movement => ("Movement", Self::movement),
            Page::Lock => ("Lock screen", Self::lock),
            Page::Gestures => ("Gestures", Self::gestures),
            Page::Shortcut => ("Shortcut", Self::shortcut),
            Page::Access => ("Accessibility", Self::access),
            Page::Private => ("Locked apps", Self::private),
            Page::Telling => ("Notices", Self::telling),
            Page::Passcode => ("Passcode", Self::passcode),
            Page::Time => ("Date and time", Self::time),
            Page::Keyboard => ("Keyboard", Self::keyboard),
            Page::Vibration => ("Vibration", Self::vibration),
            Page::Developer => ("Developer tools", Self::developer),
            Page::Phone => ("This phone", Self::phone),
            Page::System => ("Restart", Self::system),
        };
        let back = page != Page::Main;
        let went = ui.page(nth(id("page"), page as usize), title, back, |ui| {
            ui.y = 148.0;
            draw(self, ui);
            ui.y
        });
        if went {
            self.step = Some(Step::Back);
        }
    }

    fn main(&mut self, ui: &mut Ui) {
        let s = &*ui.system;
        let hertz = format!("{} Hz", s.rate());
        let level = s.charge.map(|charge| format!("{}%", charge.percent));
        let level = level.unwrap_or_default();
        let look = if s.dark { "Dark" } else { "Light" };
        let land = match s.taste.picture {
            Some(_) => "Yours",
            None => LANDS[s.land].0,
        };
        let pace = PACES[s.pace].0;
        let shape = SHAPES[s.taste.shape].0;
        let keys = LAYOUTS[s.taste.layout].name;
        let code = if s.passcode.is_some() {
            "Passcode"
        } else {
            "Swipe"
        };
        let now = s
            .wall
            .map_or(String::new(), |wall| time::minute(wall, s.long_hours));
        let vibrates = if s.vibrate { "On" } else { "Off" };
        let can_vibrate = s.can_vibrate;
        let link = |ui: &mut Ui, page: Page, icon, color, title: &str, value: &str| {
            let icon = Some((icon, rgb(color, 1.0)));
            ui.link(nth(id("link"), page as usize), icon, title, value)
                .then_some(page)
        };
        let mut to = None;
        let radio = ui.system.wifi.present;
        let blue = ui.system.blue.state.present;
        ui.card(9 + usize::from(radio) + usize::from(blue));
        if radio {
            let state = wifi::state(&ui.system.wifi);
            let state = wifi::fit(ui.p, &state, 15.5, REGULAR, 196.0);
            to = to.or(link(ui, Page::Wifi, icons::WIFI, COLOR, "Wi-Fi", &state));
        }
        if blue {
            let state = crate::bluetooth::state(&ui.system.blue.state);
            let state = wifi::fit(ui.p, &state, 15.5, REGULAR, 170.0);
            let (page, icon) = (Page::Bluetooth, icons::BLUETOOTH);
            to = to.or(link(ui, page, icon, bluetooth::COLOR, "Bluetooth", &state));
        }
        to = to.or(link(
            ui,
            Page::Display,
            icons::SUN,
            0xC07A24,
            "Display",
            &hertz,
        ));
        to = to.or(link(
            ui,
            Page::Battery,
            icons::BATTERY,
            0x3B7350,
            "Battery",
            &level,
        ));
        to = to.or(link(ui, Page::Look, icons::MOON, 0x4F5C9A, "Look", look));
        to = to.or(link(
            ui,
            Page::Wallpaper,
            icons::PICTURE,
            0x2C7F86,
            "Wallpaper",
            land,
        ));
        to = to.or(link(
            ui,
            Page::Home,
            icons::HOME,
            0x6A5A8C,
            "Home screen",
            shape,
        ));
        to = to.or(link(
            ui,
            Page::Tiles,
            icons::CONTROLS,
            0x3F6E9A,
            "Controls",
            "",
        ));
        to = to.or(link(
            ui,
            Page::Movement,
            icons::WAVE,
            0x4F7D78,
            "Movement",
            pace,
        ));
        to = to.or(link(
            ui,
            Page::Gestures,
            icons::HAND,
            0xA2603A,
            "Gestures",
            "",
        ));
        to = to.or(link(
            ui,
            Page::Access,
            icons::EYE,
            0x2F6FA0,
            "Accessibility",
            "",
        ));
        ui.space(14.0);
        ui.card(if can_vibrate { 4 } else { 3 });
        to = to.or(link(
            ui,
            Page::Lock,
            icons::LOCK,
            0x9C4560,
            "Lock screen",
            code,
        ));
        to = to.or(link(
            ui,
            Page::Time,
            icons::GLOBE,
            0x2F6FA0,
            "Date and time",
            &now,
        ));
        to = to.or(link(
            ui,
            Page::Keyboard,
            icons::KEYBOARD,
            0x5A7340,
            "Keyboard",
            keys,
        ));
        if can_vibrate {
            to = to.or(link(
                ui,
                Page::Vibration,
                icons::VIBRATE,
                0xA2603A,
                "Vibration",
                vibrates,
            ));
        }
        ui.space(14.0);
        ui.card(3);
        to = to.or(link(
            ui,
            Page::Developer,
            icons::CODE,
            0x47506B,
            "Developer tools",
            "",
        ));
        to = to.or(link(
            ui,
            Page::System,
            icons::POWER,
            0xB9503A,
            "Restart and power off",
            "",
        ));
        to = to.or(link(
            ui,
            Page::Phone,
            icons::PHONE,
            0x1B5263,
            "About this phone",
            "",
        ));
        ui.space(6.0);
        ui.note("Settings last until PetrelOS restarts, because it does not write to the phone's storage yet.");
        if let Some(page) = to {
            self.go(page);
        }
    }

    fn go(&mut self, page: Page) {
        self.typed.clear();
        self.first = None;
        self.differs = false;
        self.asking = None;
        self.step = Some(Step::To(page));
    }

    fn wifi(&mut self, ui: &mut Ui) {
        if self.wifi.list(ui) {
            self.go(Page::WifiPassword);
            ui.focus(FIELD);
        }
    }

    fn wifi_password(&mut self, ui: &mut Ui) {
        if self.wifi.password(ui) {
            self.step = Some(Step::Back);
        }
    }

    fn bluetooth(&mut self, ui: &mut Ui) {
        if let Some(Way::Gadget) = self.bluetooth.list(ui) {
            self.go(Page::Gadget);
        }
    }

    fn gadget(&mut self, ui: &mut Ui) {
        if let Some(Way::Back) = self.bluetooth.gadget(ui) {
            self.step = Some(Step::Back);
        }
    }

    fn pairing(&mut self, ui: &mut Ui) {
        if self.bluetooth.pairing(ui) {
            self.step = Some(Step::Back);
        }
    }

    fn display(&mut self, ui: &mut Ui) {
        ui.card_of(82.0 + 1.0);
        let level = ui.system.brightness as f32;
        if let Some(new) = ui.slider(id("brightness"), icons::SUN, "Brightness", level) {
            ui.system.brightness = f64::from(new);
        }
        ui.space(14.0);
        ui.card_of(200.0);
        let names = RATES.map(|rate| rate.0);
        let now = RATES.iter().position(|rate| rate.1 == ui.system.rate());
        if let Some(i) = ui.choice(id("rate"), "Refresh rate", &names, now.unwrap_or(1)) {
            ui.system.set_rate(RATES[i].1);
        }
        let names = TIMES.map(|time| time.0);
        let now = TIMES
            .iter()
            .position(|time| time.1 == ui.system.rests_after());
        if let Some(i) = ui.choice(id("timeout"), "Screen off after", &names, now.unwrap_or(1)) {
            ui.system.set_timeout(TIMES[i].1);
        }
        ui.space(14.0);
        ui.card_of(72.0 * 2.0);
        let on = ui.system.blurs();
        let detail = "What is behind goes out of focus";
        if ui.switch(id("blur"), "Blur", detail, on) {
            ui.system.set_blur(!on);
        }
        let on = ui.system.stay_on;
        if ui.switch(
            id("stay"),
            "Stay on",
            "The screen never goes off by itself",
            on,
        ) {
            ui.system.stay_on = !on;
        }
        ui.space(14.0);
        ui.card(1);
        let on = ui.system.taste.percent;
        if ui.switch(id("percent"), "Battery in percent", "", on) {
            ui.system.taste.percent = !on;
        }
        ui.space(6.0);
        ui.note("120 Hz makes movement smoother. 60 Hz and no blur need less power.");
        if ui.system.film.can {
            style::filming(ui);
        }
        ui.space(14.0);
        style::colours(ui);
    }

    fn battery(&mut self, ui: &mut Ui) {
        battery::show(ui, &mut self.finger);
    }

    fn keyboard(&mut self, ui: &mut Ui) {
        ui.card_of(72.0 * LAYOUTS.len() as f32);
        for (i, layout) in LAYOUTS.iter().enumerate() {
            let on = ui.system.taste.layouts[i];
            let first: String = layout.rows[0].chars().take(6).collect();
            let detail = first.to_uppercase();
            if ui.switch(nth(id("layout"), i), layout.name, &detail, on) {
                ui.system.taste.switch_layout(i);
            }
        }
        ui.space(6.0);
        ui.note(
            "With several, a key with a globe changes between them. Hold a letter for its accents.",
        );
        ui.space(14.0);
        ui.card(1);
        let on = ui.system.taste.full_stop;
        if ui.switch(id("full stop"), "Two spaces end a sentence", "", on) {
            ui.system.taste.full_stop = !on;
        }
    }

    fn look(&mut self, ui: &mut Ui) {
        style::look(ui);
    }

    fn wallpaper(&mut self, ui: &mut Ui) {
        style::wallpaper(ui);
    }

    fn home(&mut self, ui: &mut Ui) {
        style::home(ui);
    }

    fn tiles(&mut self, ui: &mut Ui) {
        style::tiles(ui, &mut self.slot);
    }

    fn movement(&mut self, ui: &mut Ui) {
        ui.card_of(100.0);
        let names = PACES.map(|pace| pace.0);
        if let Some(i) = ui.choice(id("pace"), "Speed", &names, ui.system.pace) {
            ui.system.pace = i;
        }
        ui.space(14.0);
        // Something to try it on.
        let stage = Rect::new(MARGIN - 4.0, ui.y, WIDTH - MARGIN * 2.0 + 8.0, 190.0);
        ui.p.shape(stage, Look::paint(ui.theme.card, 24.0));
        let key = id("stage");
        let count = 5;
        for i in 0..count {
            let response = 0.34 + i as f64 * 0.07;
            let target = f32::from(u8::from(self.tried));
            let at = ui.to(nth(key, 10 + i), target, response, 0.72);
            let size = 24.0;
            let x = lerp(stage.x + 22.0, stage.x + stage.w - 22.0 - size, at);
            let y = stage.y + 16.0 + i as f32 * 28.0;
            let color = faded(ui.theme.accent, 1.0 - i as f32 * 0.15);
            ui.p.shape(Rect::new(x, y, size, size), Look::paint(color, 9.0));
        }
        let soft = ui.theme.soft;
        let (x, y) = (stage.center().0, stage.y + stage.h - 14.0);
        ui.p.text(
            x,
            y,
            "Tap, and tap again on the way",
            13.5,
            MEDIUM,
            soft,
            Align::Center,
        );
        if ui.tap(key, stage) {
            self.tried = !self.tried;
            ui.feel(Feel::Tick);
        }
        ui.y += stage.h + 6.0;
    }

    fn lock(&mut self, ui: &mut Ui) {
        style::lock(ui, &mut self.message);
        let on = ui.system.passcode.is_some();
        ui.card(if on { 2 } else { 1 });
        let detail = "";
        if ui.switch(id("passcode"), "Ask for a passcode", detail, on) {
            if on {
                ui.system.passcode = None;
            } else {
                self.go(Page::Passcode);
            }
        }
        if on && ui.link(id("change"), None, "Change the passcode", "") {
            self.go(Page::Passcode);
        }
        ui.space(14.0);
        ui.card(if on { 2 } else { 1 });
        if on {
            let count = ui.system.private.iter().filter(|&&on| on).count();
            let count = if count == 0 {
                String::new()
            } else {
                count.to_string()
            };
            if ui.link(id("private"), None, "Locked apps", &count) {
                self.go(Page::Private);
            }
        }
        if ui.link(id("telling"), None, "Notices from apps", "") {
            self.go(Page::Telling);
        }
        ui.space(14.0);
        ui.card(1);
        if ui.link(id("lock now"), None, "Lock now", "") {
            ui.system.requests.push(Request::Lock);
        }
        ui.space(6.0);
        ui.note("The passcode is forgotten when PetrelOS restarts. It keeps curious hands away, and does not encrypt anything.");
    }

    fn access(&mut self, ui: &mut Ui) {
        ui.card_of(100.0);
        let names = TEXT_SIZES.map(|size| size.0);
        let now = ui.system.text_size;
        if let Some(i) = ui.choice(id("text size"), "Text in Notes and Web", &names, now) {
            ui.system.text_size = i;
        }
        // How it looks, in a box that has room for the largest.
        ui.space(14.0);
        ui.card_of(112.0);
        let r = ui.next_row(112.0);
        let size = 18.0 * ui.to(id("sample"), ui.system.text_scale(), 0.3, 1.0);
        let ink = ui.theme.ink;
        for (i, line) in ["Petrels glide on the", "air above the waves"]
            .iter()
            .enumerate()
        {
            let y = r.center().1 + size * (0.35 + 1.5 * (i as f32 - 0.5));
            ui.p.text(r.x + 18.0, y, line, size, REGULAR, ink, Align::Left);
        }
        ui.space(14.0);
        ui.card_of(144.0);
        let on = ui.system.bold;
        if ui.switch(id("bold"), "Bold text", "Everywhere", on) {
            ui.system.bold = !on;
        }
        let on = ui.system.calm;
        let detail = "Apps and pages fade in their place";
        if ui.switch(id("calm"), "Less movement", detail, on) {
            ui.system.calm = !on;
        }
    }

    fn private(&mut self, ui: &mut Ui) {
        ui.card(APPS.len());
        for (i, app) in APPS.iter().enumerate() {
            let on = ui.system.is_private(i);
            let clicked = ui.switch(nth(id("private app"), i), app.name, "", on);
            if clicked && (i != SETTINGS || !on) {
                ui.system.private[i] = !on;
            } else if clicked {
                // It stays locked as long as another app is.
                ui.system.private[i] = false;
            }
        }
        ui.space(6.0);
        ui.note("These ask for the passcode when they are opened. Their cards, their notices and what search finds in them stay hidden. If one is locked, so are the settings.");
    }

    /// Only those are here that tell something at all.
    fn telling(&mut self, ui: &mut Ui) {
        const TELL: [usize; 4] = [CLOCK, CALENDAR, FILES, SETTINGS];
        ui.card(TELL.len());
        for app in TELL {
            let on = !ui.system.silent[app];
            if ui.switch(nth(id("telling app"), app), APPS[app].name, "", on) {
                ui.system.silent[app] = on;
            }
        }
        ui.space(6.0);
        ui.note("Alarms and timers still ring. Notices of the settings are about the battery, Wi-Fi and Bluetooth.");
    }

    fn gestures(&mut self, ui: &mut Ui) {
        ui.card_of(72.0);
        let on = ui.system.shortcuts.taps;
        let detail = "On an empty part of the home or lock screen";
        if ui.switch(
            id("double tap"),
            "Two taps switch the screen off",
            detail,
            on,
        ) {
            ui.system.shortcuts.taps = !on;
        }
        let mut place = None;
        ui.space(14.0);
        ui.card(1);
        for (i, (name, _)) in PLACES.iter().enumerate() {
            if i == CORNERS {
                ui.space(14.0);
                ui.heading("On the lock screen");
                ui.card(PLACES.len() - CORNERS);
            }
            let value = ui.system.shortcuts.of[i].name();
            if ui.link(nth(id("place"), i), None, name, value) {
                place = Some(i);
            }
        }
        ui.space(6.0);
        ui.note("With a passcode, an app that is opened from the lock screen asks for it first. The torch does not.");
        if let Some(place) = place {
            self.place = place;
            self.go(Page::Shortcut);
        }
    }

    /// What a shortcut does: one of all apps, the torch, or nothing.
    fn shortcut(&mut self, ui: &mut Ui) {
        ui.heading(PLACES[self.place].0);
        let all: Vec<_> = Shortcut::all(ui.system.can_light).collect();
        ui.card(all.len());
        for (i, shortcut) in all.into_iter().enumerate() {
            let key = nth(id("shortcut"), i);
            let r = ui.next_row(ROW);
            ui.row_light(key, r);
            if ui.tap(key, r) {
                ui.system.shortcuts.of[self.place] = shortcut;
                ui.feel(Feel::Tick);
            }
            let on = ui.system.shortcuts.of[self.place] == shortcut;
            let t = ui.theme;
            let (x, y) = (r.x + 18.0, r.center().1);
            ui.p.text(
                x,
                y + 6.0,
                shortcut.name(),
                17.0,
                MEDIUM,
                t.ink,
                Align::Left,
            );
            let on = ui.to(nth(key, 1), f32::from(u8::from(on)), 0.24, 0.8);
            if on > 0.01 {
                let size = 22.0 * on;
                let color = faded(t.accent, on.min(1.0));
                ui.p.icon(r.x + r.w - 30.0, y, icons::CHECK, size, color);
            }
        }
    }

    fn passcode(&mut self, ui: &mut Ui) {
        let text = match (self.differs, &self.first) {
            (true, _) => "Those two were different. Choose again",
            (_, Some(_)) => "Once more, to be sure",
            _ => [
                "Choose 4 digits",
                "Choose 5 digits",
                "Choose 6 digits",
                "Choose 7 digits",
                "Choose 8 digits",
            ][self.digits - 4],
        };
        let soft = ui.theme.soft;
        ui.p.text(WIDTH / 2.0, 208.0, text, 17.0, MEDIUM, soft, Align::Center);
        let ink = ui.theme.ink;
        controls::dots(
            ui,
            id("dots"),
            (WIDTH / 2.0, 256.0),
            (self.typed.len(), self.digits),
            ink,
        );
        let fill = faded(ink, 0.08);
        for key in controls::pad(ui, id("pad"), 310.0, fill, ink) {
            self.differs = false;
            match key {
                '<' => {
                    self.typed.pop();
                }
                digit if self.typed.len() < self.digits => self.typed.push(digit),
                _ => {}
            }
            if self.typed.len() == self.digits {
                let typed = std::mem::take(&mut self.typed);
                match self.first.take() {
                    None => self.first = Some(typed),
                    Some(first) if first == typed => {
                        ui.system.passcode = Some(typed);
                        ui.feel(Feel::Click);
                        self.step = Some(Step::Back);
                    }
                    Some(_) => {
                        self.differs = true;
                        ui.feel(Feel::Heavy);
                        ui.kick(nth(id("dots"), 99), 900.0);
                    }
                }
            }
        }
        // How long it shall be, as long as nothing is typed.
        let free = self.first.is_none() && self.typed.is_empty();
        let come = ui.to(id("digits"), f32::from(u8::from(free)), 0.24, 1.0);
        let deaf = ui.deaf;
        ui.deaf |= !free;
        ui.group((0.0, 0.0), 1.0, (0.0, 0.0), come, |ui| {
            let bar = Rect::new(MARGIN + 20.0, 722.0, WIDTH - MARGIN * 2.0 - 40.0, 44.0);
            let names = ["4", "5", "6", "7", "8"];
            if let Some(i) = ui.segments(id("how long"), bar, &names, self.digits - 4) {
                self.digits = 4 + i;
            }
        });
        ui.deaf = deaf;
        ui.y = 790.0;
    }

    fn time(&mut self, ui: &mut Ui) {
        ui.each_second();
        let long = ui.system.long_hours;
        ui.card_of(132.0);
        let r = ui.next_row(132.0);
        let (ink, soft) = (ui.theme.ink, ui.theme.soft);
        if let Some(wall) = ui.system.wall {
            let text = format!("{}:{:02}", time::minute(wall, long), wall.rem_euclid(60));
            ui.digits(r.center().0, r.y + 70.0, &text, 52.0, ink, Align::Center);
            let half = if long { "" } else { time::half(wall) };
            let day = format!("{} {}{half}", time::weekday(wall), time::day(wall));
            ui.p.text(
                r.center().0,
                r.y + 102.0,
                &day,
                16.0,
                MEDIUM,
                soft,
                Align::Center,
            );
        }
        ui.space(14.0);
        ui.card(2);
        if ui.switch(id("hours"), "24-hour clock", "", long) {
            ui.system.long_hours = !long;
        }
        let r = ui.next_row(ROW);
        let y = r.center().1;
        ui.p.text(
            r.x + 18.0,
            y + 6.0,
            "Time zone",
            17.0,
            MEDIUM,
            ink,
            Align::Left,
        );
        let zone = zone(ui.system.zone);
        ui.p.text(
            r.x + r.w - 122.0,
            y + 6.0,
            &zone,
            16.0,
            BOLD,
            soft,
            Align::Right,
        );
        // Some countries are a quarter of an hour apart.
        for (i, (icon, by)) in [(icons::MINUS, -15), (icons::PLUS, 15)]
            .into_iter()
            .enumerate()
        {
            let x = r.x + r.w - 88.0 + i as f32 * 54.0;
            if ui.round(nth(id("zone"), i), (x, y), 40.0, icon, Style::Quiet) {
                ui.system.zone = (ui.system.zone + by).clamp(-12 * 60, 14 * 60);
            }
        }
        ui.space(6.0);
        let source = source(ui.system);
        ui.note(source);
    }

    fn vibration(&mut self, ui: &mut Ui) {
        ui.card(1);
        let on = ui.system.vibrate;
        if ui.switch(id("vibrate"), "Vibrate on touch", "", on) {
            ui.system.vibrate = !on;
        }
        ui.space(14.0);
        ui.card(3);
        for (i, (name, feel)) in [
            ("Tick", Feel::Tick),
            ("Click", Feel::Click),
            ("Heavy", Feel::Heavy),
        ]
        .into_iter()
        .enumerate()
        {
            if ui.link(nth(id("feel"), i), None, name, "Try it") {
                ui.feel(feel);
            }
        }
    }

    fn developer(&mut self, ui: &mut Ui) {
        ui.card_of(72.0 * 3.0);
        let s = &mut *ui.system;
        let rows = [
            (
                "Show the frame rate",
                "At the top, with missed frames",
                s.frames,
            ),
            ("Show touches", "Every finger, and where it was", s.touches),
            (
                "Slow animations",
                "Five times slower, to look closely",
                s.slow,
            ),
        ];
        for (i, (title, detail, on)) in rows.into_iter().enumerate() {
            if ui.switch(nth(id("tool"), i), title, detail, on) {
                let s = &mut *ui.system;
                *[&mut s.frames, &mut s.touches, &mut s.slow][i] = !on;
            }
        }
        if ui.system.can_measure {
            ui.space(12.0);
            ui.card(1);
            let result = ui.system.measurement.clone();
            if ui.link(id("measure"), None, "Measure smoothness", &result) {
                ui.system.requests.push(Request::Measure);
            }
            ui.note("A finger moves by itself for half a minute. Touch the screen to stop it.");
        }
    }

    fn system(&mut self, ui: &mut Ui) {
        if self.asking.is_some_and(|(_, since)| ui.now() - since > 3.0) {
            self.asking = None;
        }
        if self.asking.is_some() {
            ui.keep_moving();
        }
        let rows = [
            (Request::Restart, "Restart into Android"),
            (Request::PowerOff, "Power off"),
        ];
        for (i, (request, label)) in rows.into_iter().enumerate() {
            let asks = self.asking.is_some_and(|asking| asking.0 == request);
            let r = Rect::new(MARGIN, ui.y, WIDTH - MARGIN * 2.0, 64.0);
            let (label, style) = if asks {
                ("Tap again", Style::Alert)
            } else {
                (label, Style::Quiet)
            };
            if ui.button(nth(id("system"), i), r, label, style) {
                if asks {
                    ui.system.requests.push(request);
                }
                self.asking = (!asks).then_some((request, ui.now()));
            }
            ui.y += 78.0;
        }
        ui.note("PetrelOS runs from memory only. After a restart the phone is back in Android, as it was.");
    }

    fn phone(&mut self, ui: &mut Ui) {
        ui.system.wants_readings = true;
        let readings = ui.system.readings.clone();
        ui.card_of(readings.len() as f32 * 52.0);
        for (name, value) in &readings {
            ui.info(name, value);
        }
        ui.space(6.0);
        ui.note("PetrelOS is free software under the GPL, version 3 or later. The phone's firmware is not.");
    }
}

impl App for Settings {
    fn closed(&mut self) {
        self.pages.jump(&[Page::Main]);
        self.wifi.forget();
        self.bluetooth.forget();
    }

    fn visit(&mut self, page: &str) {
        self.closed();
        self.pose(page);
    }

    fn show(&mut self, ui: &mut Ui) {
        let mut pages = std::mem::replace(&mut self.pages, Stack::new(Page::Main));
        let before = pages.front();
        let radio = &ui.system.wifi;
        if matches!(before, Page::Wifi | Page::WifiPassword) && !radio.present {
            pages.jump(&[Page::Main]);
        } else if before == Page::WifiPassword && !radio.on {
            pages.pop();
        }
        if self.wifi.came_back(&ui.system.wifi.link) && pages.front() == Page::Wifi {
            pages.push(Page::WifiPassword);
            ui.feel(Feel::Heavy);
            if ui.front {
                ui.focus(FIELD);
            }
        }
        let blue = &ui.system.blue.state;
        match before {
            Page::Bluetooth | Page::Gadget | Page::Pairing if !blue.present => {
                pages.jump(&[Page::Main]);
            }
            Page::Bluetooth if blue.pairing.is_some() => pages.push(Page::Pairing),
            Page::Pairing if blue.pairing.is_none() => pages.pop(),
            Page::Gadget if self.bluetooth.chosen(ui).is_none() => pages.pop(),
            _ => {}
        }
        pages.show(ui, |ui, page| self.page(ui, page));
        match self.step.take() {
            Some(Step::To(page)) => pages.push(page),
            Some(Step::Back) => pages.pop(),
            None => {}
        }
        let asks = ui.system.blue.state.pairing.is_some();
        if before == Page::Pairing && pages.front() != before && asks {
            // Whoever goes back does not want it.
            ui.system.ask_bluetooth(BluetoothCommand::Agree(false));
        }
        if before == Page::WifiPassword && pages.front() != before {
            self.wifi.forget();
            ui.unfocus();
        }
        self.pages = pages;
    }

    #[cfg(test)]
    fn text(&self) -> String {
        self.wifi.text()
    }

    fn pose(&mut self, name: &str) {
        self.wifi.pose(name);
        let page = match name {
            "wifi" => Page::Wifi,
            "wifi-password" => {
                let pages = [Page::Main, Page::Wifi, Page::WifiPassword];
                return self.pages.jump(&pages);
            }
            "bluetooth" => Page::Bluetooth,
            "gadget" => {
                let pages = [Page::Main, Page::Bluetooth, Page::Gadget];
                return self.pages.jump(&pages);
            }
            "pairing" | "pairing-code" | "pairing-type" => {
                let pages = [Page::Main, Page::Bluetooth, Page::Pairing];
                return self.pages.jump(&pages);
            }
            "display" => Page::Display,
            "battery" => Page::Battery,
            "look" => Page::Look,
            "looks" => Page::Home,
            "tiles" => Page::Tiles,
            "wallpaper" => Page::Wallpaper,
            "movement" => Page::Movement,
            "access" => Page::Access,
            "private" => Page::Private,
            "telling" => Page::Telling,
            "gestures" => Page::Gestures,
            "shortcut" => Page::Shortcut,
            "locking" => Page::Lock,
            "passcode" => Page::Passcode,
            "time" => Page::Time,
            "keyboard" => Page::Keyboard,
            "developer" => Page::Developer,
            "about" => Page::Phone,
            "power" => Page::System,
            _ => return self.pages.jump(&[Page::Main]),
        };
        self.pages.jump(&[Page::Main, page]);
    }
}

/// Where the time comes from, as it is now.
fn source(system: &System) -> &'static str {
    let wifi = &system.wifi;
    let joined = matches!(wifi.link, Link::Joined { .. });
    match system.wall {
        _ if wifi.timed => {
            "The time comes from the internet. PetrelOS asks for it when Wi-Fi connects, and then once a day."
        }
        None if joined => "The time is not known yet. PetrelOS is asking the internet for it.",
        None => "The time is not known yet. It comes from the internet, once there is Wi-Fi.",
        Some(_) if joined => {
            "The time comes from the computer that started PetrelOS. The internet was asked for it, but has not answered yet."
        }
        Some(_) if wifi.present => {
            "The time comes from the computer that started PetrelOS. Once there is Wi-Fi, it comes from the internet."
        }
        Some(_) => "The time comes from the computer that started PetrelOS.",
    }
}

fn zone(minutes: i64) -> String {
    let sign = if minutes < 0 { '−' } else { '+' };
    let (hours, rest) = (minutes.abs() / 60, minutes.abs() % 60);
    match (hours, rest) {
        (0, 0) => "UTC".to_owned(),
        (_, 0) => format!("UTC{sign}{hours}"),
        _ => format!("UTC{sign}{hours}:{rest:02}"),
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn says_where_the_time_comes_from() {
        let mut system = System::new();
        let has = |system: &System, words: &str| {
            assert!(source(system).contains(words), "{}", source(system));
        };
        has(&system, "not known yet");
        system.wall = Some(1_798_744_500);
        has(&system, "from the computer that started PetrelOS.");
        system.pose_wifi();
        has(&system, "from the internet. PetrelOS asks");
        system.wifi.timed = false;
        has(&system, "has not answered yet");
        system.wifi.link = Link::None;
        has(&system, "Once there is Wi-Fi");
    }

    #[test]
    fn zones() {
        assert_eq!(zone(0), "UTC");
        assert_eq!(zone(90), "UTC+1:30");
        assert_eq!(zone(-210), "UTC−3:30");
    }
}
