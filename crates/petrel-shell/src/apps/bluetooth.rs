// SPDX-License-Identifier: GPL-3.0-or-later
//! The pages about Bluetooth in the settings: the devices around, one of them, and pairing.

use petrel_render::{Align, Look, Rect};

use crate::bluetooth::{
    BluetoothCommand, BluetoothPower, Gadget, GadgetKind, GadgetLink, PairingAsk, icon, name,
};
use crate::ui::{Feel, Id, Kind, Style, Ui, id, nth};
use crate::wifi::{fit, plain};
use crate::{BOLD, MARGIN, MEDIUM, REGULAR, WIDTH, controls, lerp};

/// The colour of the row that leads here.
pub(crate) const COLOR: u32 = 0x3A62A8;
const ROW: f32 = 68.0;
const LIST: Id = id("gadget");
const PAD: Id = id("pairing pad");
/// The Bluetooth standard allows no longer PIN, and its other numbers have six digits.
const PIN: usize = 16;
const CODE: usize = 6;

/// Where a page wants to go.
pub(super) enum Way {
    Gadget,
    Back,
}

#[derive(Default)]
pub(super) struct BluetoothPages {
    /// The device whose page is open.
    chosen: usize,
    /// The page about pairing keeps showing them while it goes.
    title: String,
    ask: Option<PairingAsk>,
    code: String,
}

fn status(gadget: &Gadget) -> (String, bool) {
    match (&gadget.link, &gadget.problem) {
        (GadgetLink::Connecting, _) => ("Connecting…".to_owned(), false),
        (GadgetLink::Connected, _) => ("Connected".to_owned(), false),
        (_, Some(problem)) => (plain(problem), true),
        _ if gadget.kind == GadgetKind::Audio => {
            ("PetrelOS cannot play sound yet".to_owned(), false)
        }
        _ if !gadget.paired => ("Tap to pair".to_owned(), false),
        _ => ("Not connected".to_owned(), false),
    }
}

impl BluetoothPages {
    pub fn forget(&mut self) {
        self.code.clear();
    }

    /// The first page.
    pub fn list(&mut self, ui: &mut Ui) -> Option<Way> {
        ui.system.blue.watched = true;
        let on = ui.system.blue.state.is_on();
        ui.card(1);
        if ui.switch(id("bluetooth"), "Bluetooth", "", on) {
            ui.system.ask_bluetooth(BluetoothCommand::On(!on));
        }
        ui.space(14.0);
        match ui.system.blue.state.power.clone() {
            BluetoothPower::Off => {
                ui.note(
                    "Switch it on to use a keyboard, a mouse or a game controller without a cable.",
                );
                return None;
            }
            BluetoothPower::Starting => {
                ui.note("Starting. This takes a few seconds.");
                return None;
            }
            BluetoothPower::Problem(why) => {
                let (x, alert) = (MARGIN + 16.0, ui.theme.alert);
                let (y, wide) = (ui.y + 12.0, WIDTH - MARGIN * 2.0 - 32.0);
                let why = format!("It could not start: {}", plain(&why));
                ui.y = y + ui.paragraph(x, y, wide, &why, 14.5, REGULAR, alert) + 8.0;
                return None;
            }
            BluetoothPower::On => {}
        }
        ui.system.blue.looks = true;
        // Strangers can send any name as often as they like, so there is an end to the list. What can
        // never work here is not listed, but for what people will look for.
        let gadgets = &ui.system.blue.state.gadgets;
        let mine: Vec<_> = gadgets.iter().filter(|g| g.paired).cloned().collect();
        let others = gadgets.iter().filter(|g| !g.paired);
        let others = others.filter(|g| g.usable || g.kind == GadgetKind::Audio && g.name.is_some());
        let mut others: Vec<_> = others.take(30).cloned().collect();
        others.sort_by_key(|gadget| !gadget.usable);
        let mut way = None;
        if !mine.is_empty() {
            ui.heading("Your devices");
            if let Some(id) = rows(ui, &mine, 0) {
                self.chosen = id;
                way = Some(Way::Gadget);
            }
            ui.space(8.0);
        }
        if others.is_empty() {
            let (t, x) = (ui.theme, MARGIN + 16.0);
            let y = ui.y + 26.0;
            ui.p.text(x, y, "Looking for devices…", 19.0, BOLD, t.ink, Align::Left);
            let text = "Make the keyboard, mouse or controller ready for pairing. Most have a button for it, and then a light blinks.";
            let wide = WIDTH - x * 2.0;
            ui.y = y + 26.0 + ui.paragraph(x, y + 26.0, wide, text, 15.0, REGULAR, t.soft);
        } else {
            ui.heading("New devices");
            if let Some(id) = rows(ui, &others, 1) {
                ui.system.ask_bluetooth(BluetoothCommand::Pair(id));
            }
        }
        way
    }

    /// The title of the page about one device.
    pub fn chosen(&self, ui: &Ui) -> Option<Gadget> {
        let gadget = ui.system.blue.state.gadget(self.chosen)?;
        gadget.paired.then(|| gadget.clone())
    }

    /// The page about one device.
    pub fn gadget(&mut self, ui: &mut Ui) -> Option<Way> {
        ui.system.blue.watched = true;
        let gadget = self.chosen(ui)?;
        let t = ui.theme;
        ui.card_of(92.0);
        let r = ui.next_row(92.0);
        let y = r.center().1;
        ui.p.icon(r.x + 38.0, y, icon(gadget.kind), 32.0, t.accent);
        let (x, wide) = (r.x + 72.0, r.w - 90.0);
        let title = fit(ui.p, &name(&gadget), 19.0, BOLD, wide);
        ui.p.text(x, y - 3.0, &title, 19.0, BOLD, t.ink, Align::Left);
        let (text, bad) = status(&gadget);
        let text = fit(ui.p, &text, 14.5, REGULAR, wide);
        let color = if bad { t.alert } else { t.soft };
        ui.p.text(x, y + 20.0, &text, 14.5, REGULAR, color, Align::Left);
        ui.space(14.0);
        let r = Rect::new(MARGIN, ui.y, WIDTH - MARGIN * 2.0, 54.0);
        let (label, style, command) = match gadget.link {
            GadgetLink::None => (
                "Connect",
                Style::Accent,
                BluetoothCommand::Connect(gadget.id),
            ),
            GadgetLink::Connecting => (
                "Cancel",
                Style::Quiet,
                BluetoothCommand::Disconnect(gadget.id),
            ),
            GadgetLink::Connected => (
                "Disconnect",
                Style::Quiet,
                BluetoothCommand::Disconnect(gadget.id),
            ),
        };
        if ui.button(id("connect gadget"), r, label, style) {
            ui.system.ask_bluetooth(command);
        }
        let r = Rect::new(r.x, r.y + 66.0, r.w, r.h);
        let forgets = ui.button(id("forget gadget"), r, "Forget this device", Style::Quiet);
        ui.y = r.y + r.h + 14.0;
        ui.note(match gadget.kind {
            GadgetKind::Keyboard => "Tap where you want to write and type. The letters are those of an English keyboard.",
            GadgetKind::Mouse => "Move it, and an arrow appears. The wheel scrolls.",
            GadgetKind::Controller => "No app here uses a game controller yet.",
            _ => "Devices have to be paired again after PetrelOS restarts.",
        });
        if forgets {
            ui.system.ask_bluetooth(BluetoothCommand::Forget(gadget.id));
            return Some(Way::Back);
        }
        None
    }

    /// The page while a device is paired. True if the user wants it to end.
    pub fn pairing(&mut self, ui: &mut Ui) -> bool {
        ui.system.blue.watched = true;
        let state = &ui.system.blue.state;
        if let Some((id, ask)) = &state.pairing {
            if let Some(gadget) = state.gadget(*id) {
                self.title = name(gadget);
            }
            if self.ask != *ask {
                self.code.clear();
                self.ask.clone_from(ask);
            }
        }
        let t = ui.theme;
        let left = MARGIN + 16.0;
        let wide = WIDTH - left * 2.0;
        let title = fit(ui.p, &self.title, 19.0, BOLD, wide);
        ui.p.text(left, ui.y + 18.0, &title, 19.0, BOLD, t.ink, Align::Left);
        let text = match &self.ask {
            None => "Pairing. This can take a few seconds.",
            Some(PairingAsk::Compare(_)) => "Does it show the same number?",
            Some(PairingAsk::Type(_)) => "Type this number on it, and then press its Enter key.",
            Some(PairingAsk::Code) => "Enter the number that it shows.",
            Some(PairingAsk::Pin) => {
                "Enter its PIN. It is in its manual, and often it is 0000 or 1234."
            }
        };
        let y = ui.y + 46.0;
        ui.y = y + ui.paragraph(left, y, wide, text, 15.5, REGULAR, t.soft) + 8.0;
        let button = |y: f32| Rect::new(MARGIN, y, WIDTH - MARGIN * 2.0, 54.0);
        match self.ask.clone() {
            None => {
                let r = button(ui.y + 10.0);
                ui.y = r.y + r.h;
                ui.button(id("stop pairing"), r, "Cancel", Style::Quiet)
            }
            Some(PairingAsk::Compare(number)) => {
                let r = number_card(ui, &number);
                let half = (WIDTH - MARGIN * 2.0 - 12.0) / 2.0;
                let no = Rect::new(MARGIN, r.y + r.h + 16.0, half, 54.0);
                let yes = Rect::new(no.x + half + 12.0, no.y, half, no.h);
                ui.y = no.y + no.h;
                if ui.button(id("the number is right"), yes, "Yes", Style::Accent) {
                    ui.system.ask_bluetooth(BluetoothCommand::Agree(true));
                }
                ui.button(id("stop pairing"), no, "No", Style::Quiet)
            }
            Some(PairingAsk::Type(number)) => {
                let r = number_card(ui, &number);
                let r = button(r.y + r.h + 16.0);
                ui.y = r.y + r.h;
                ui.button(id("stop pairing"), r, "Cancel", Style::Quiet)
            }
            Some(ask) => {
                let most = if ask == PairingAsk::Pin { PIN } else { CODE };
                self.enter(ui, most);
                false
            }
        }
    }

    /// Keys for a code, and the button that sends it.
    fn enter(&mut self, ui: &mut Ui, most: usize) {
        let t = ui.theme;
        let size = if self.code.len() > 10 { 24.0 } else { 34.0 };
        let y = ui.y + 34.0;
        let middle = WIDTH / 2.0;
        ui.p.text(middle, y, &self.code, size, BOLD, t.ink, Align::Center);
        let line = Rect::new(middle - 90.0, y + 16.0, 180.0, 2.0);
        ui.p.shape(line, Look::paint(t.line, 1.0));
        for key in controls::pad(ui, PAD, y + 36.0, t.card, t.ink) {
            match key {
                '<' => {
                    self.code.pop();
                }
                _ if self.code.len() >= most => ui.feel(Feel::Heavy),
                digit => self.code.push(digit),
            }
        }
        let ready = !self.code.is_empty();
        let lit = ui.to(nth(PAD, 20), f32::from(u8::from(ready)), 0.24, 1.0);
        let r = Rect::new(MARGIN, y + 440.0, WIDTH - MARGIN * 2.0, 54.0);
        let deaf = ui.deaf;
        ui.deaf |= !ready;
        let mut sent = false;
        ui.group((0.0, 0.0), 1.0, r.center(), lerp(0.42, 1.0, lit), |ui| {
            sent = ui.button(nth(PAD, 21), r, "Pair", Style::Accent);
        });
        ui.deaf = deaf;
        ui.y = r.y + r.h;
        if sent {
            let code = std::mem::take(&mut self.code);
            ui.system.ask_bluetooth(BluetoothCommand::Code(code));
        }
    }
}

/// A number to compare or to type, in two halves.
fn number_card(ui: &mut Ui, number: &str) -> Rect {
    let r = Rect::new(MARGIN - 4.0, ui.y + 4.0, WIDTH - MARGIN * 2.0 + 8.0, 112.0);
    ui.p.shape(r, Look::paint(ui.theme.card, 24.0));
    let number = plain(number);
    let count = number.chars().count();
    let shown: String = number
        .chars()
        .enumerate()
        .flat_map(|(i, c)| (count == 6 && i == 3).then_some(' ').into_iter().chain([c]))
        .collect();
    let (x, y) = r.center();
    let shown = fit(ui.p, &shown, 34.0, BOLD, r.w - 30.0);
    ui.p.text(x, y + 12.0, &shown, 34.0, BOLD, ui.theme.ink, Align::Center);
    r
}

/// Devices below each other. Returns the one that was tapped.
fn rows(ui: &mut Ui, gadgets: &[Gadget], list: usize) -> Option<usize> {
    let all = ui.to(
        nth(LIST, 1000 + list),
        gadgets.len() as f32 * ROW,
        0.36,
        1.0,
    );
    let card = Rect::new(MARGIN - 4.0, ui.y, WIDTH - MARGIN * 2.0 + 8.0, all);
    ui.p.shape(card, Look::paint(ui.theme.card, 24.0));
    let mut chosen = None;
    ui.rounded(card, 24.0, |ui| {
        for (i, gadget) in gadgets.iter().enumerate() {
            let key = nth(LIST, gadget.id * 8 + 2000 + list);
            // Each one glides to its place by itself.
            let at = ui.to(nth(key, 1), i as f32 * ROW, 0.40, 0.95);
            let come = ui.from(nth(key, 2), 0.0, 1.0, 0.30, 1.0);
            let r = Rect::new(card.x, card.y + at, card.w, ROW);
            ui.group((0.0, 0.0), 1.0, (0.0, 0.0), come, |ui| {
                if row(ui, key, r, gadget, i > 0) {
                    chosen = Some(gadget.id);
                }
            });
        }
    });
    ui.y = card.y + card.h + 6.0;
    if chosen.is_some() {
        ui.feel(Feel::Click);
    }
    chosen
}

fn row(ui: &mut Ui, key: Id, r: Rect, gadget: &Gadget, line: bool) -> bool {
    let t = ui.theme;
    if line {
        let line = Rect::new(r.x + 62.0, r.y, r.w - 78.0, 0.8);
        ui.p.shape(line, Look::paint(t.line, 0.0));
    }
    let mut tapped = false;
    if gadget.usable {
        ui.hot(key, r, Kind::Tap);
        tapped = ui.tapped(key).is_some();
        ui.row_light(key, r);
    }
    let y = r.center().1;
    let ink = if gadget.usable { t.ink } else { t.soft };
    let color = if gadget.link == GadgetLink::Connected {
        t.accent
    } else {
        t.soft
    };
    ui.p.icon(r.x + 34.0, y, icon(gadget.kind), 25.0, color);
    let (x, wide) = (r.x + 62.0, r.w - 80.0);
    let title = fit(ui.p, &name(gadget), 17.0, MEDIUM, wide);
    ui.p.text(x, y - 3.0, &title, 17.0, MEDIUM, ink, Align::Left);
    let (text, bad) = status(gadget);
    let text = fit(ui.p, &text, 13.5, REGULAR, wide);
    let color = if bad { t.alert } else { t.soft };
    ui.p.text(x, y + 17.0, &text, 13.5, REGULAR, color, Align::Left);
    tapped
}
