// SPDX-License-Identifier: GPL-3.0-or-later
//! The pages about Wi-Fi in the settings: the networks around, and the password for one of them.

use petrel_render::{Align, Look, Painter, Rect};

use crate::apps::notes::Writing;
use crate::system::{Link, Network, Problem, Security, WifiCommand};
use crate::ui::{Feel, Id, Key, Kind, ROW, Style, Ui, id, nth};
use crate::wifi::{bars, fit, name, plain};
use crate::{BOLD, MARGIN, MEDIUM, REGULAR, WIDTH, icons, lerp, part};

/// Only these many letters can be a password.
const LONG_ENOUGH: usize = 8;
const LONGEST: usize = 63;
/// The card of the network that is joined.
const LINKED: f32 = 142.0;
const TALL_ROW: f32 = 72.0;
const SIZE: f32 = 20.0;

pub(super) const FIELD: Id = id("wifi password");
const LIST: Id = id("network");
const LINK: Id = id("link state");

#[derive(Default)]
pub(super) struct WifiPages {
    /// The networks as they are listed. They stay in their places while a finger is on the page.
    rows: Vec<Network>,
    /// What the card at the top shows, also while it goes.
    link: Link,
    /// The network whose password is asked for.
    target: String,
    password: Writing,
    visible: bool,
    wrong: bool,
    /// Joined with a password from here, and there is no answer yet.
    sent: Option<String>,
}

/// The networks to list: each name once, the strongest first. Equal ones keep their order.
fn arrange(before: &[Network], now: &[Network], link: &Link) -> Vec<Network> {
    let mut rows: Vec<Network> = Vec::new();
    for network in now {
        if link.name() == Some(network.name.as_str()) {
            continue;
        }
        match rows.iter_mut().find(|row| row.name == network.name) {
            Some(row) if row.bars < network.bars => *row = network.clone(),
            Some(_) => {}
            None => rows.push(network.clone()),
        }
    }
    let place = |row: &Network| before.iter().position(|old| old.name == row.name);
    rows.sort_by_key(|row| (4 - row.bars.min(4), place(row).unwrap_or(usize::MAX)));
    rows
}

/// Why a network cannot be joined at all.
fn hindrance(network: &Network) -> Option<&'static str> {
    if network.security == Security::Unsupported {
        Some("Its kind of protection does not work here yet")
    } else if network.name.is_empty() {
        Some("It does not tell its name")
    } else {
        None
    }
}

fn message(problem: &Problem) -> String {
    match problem {
        Problem::WrongPassword => "The password was not right".to_owned(),
        Problem::NoAnswer => "It does not answer. Move closer to it".to_owned(),
        Problem::NoAddress => "It gave this phone no address".to_owned(),
        Problem::Failed(why) => plain(why),
    }
}

impl WifiPages {
    /// Forgets what was typed.
    pub fn forget(&mut self) {
        self.password = Writing::default();
        self.visible = false;
        self.wrong = false;
    }

    /// Asks for the password of a network.
    fn ask(&mut self, network: &str) {
        self.forget();
        network.clone_into(&mut self.target);
    }

    /// True once if the password that was sent turned out to be wrong.
    pub fn came_back(&mut self, link: &Link) -> bool {
        let Some(sent) = &self.sent else {
            return false;
        };
        match link {
            Link::Problem { name, problem } if name == sent => {
                let wrong = *problem == Problem::WrongPassword;
                if wrong {
                    let name = name.clone();
                    self.ask(&name);
                    self.wrong = true;
                }
                self.sent = None;
                wrong
            }
            Link::Joined { .. } => {
                self.sent = None;
                false
            }
            _ => false,
        }
    }

    /// The first page. True if it leads to the one for the password.
    pub fn list(&mut self, ui: &mut Ui) -> bool {
        ui.system.watches_wifi = true;
        let on = ui.system.wifi.on;
        ui.card(1);
        if ui.switch(id("wifi"), "Wi-Fi", "", on) {
            ui.system.ask_wifi(WifiCommand::On(!on));
        }
        ui.space(14.0);
        let come = ui.to(id("wifi on"), f32::from(u8::from(on)), 0.32, 1.0);
        let come = come.clamp(0.0, 1.0);
        let top = ui.y;
        if come < 0.98 {
            ui.group(
                (0.0, 0.0),
                1.0,
                (0.0, 0.0),
                1.0 - part(come, 0.0, 0.5),
                |ui| {
                    ui.note("Switch it on to see the networks around you.");
                },
            );
            ui.y = top;
        }
        if come < 0.004 {
            self.link = Link::None;
            self.rows.clear();
            ui.y = top + 40.0;
            return false;
        }
        let mut asks = false;
        let deaf = ui.deaf;
        ui.deaf |= !on;
        ui.group((0.0, (1.0 - come) * -18.0), 1.0, (0.0, 0.0), come, |ui| {
            asks |= self.linked(ui, on);
            asks |= self.networks(ui, on);
        });
        ui.deaf = deaf;
        asks
    }

    /// The network that is joined, or shall be.
    fn linked(&mut self, ui: &mut Ui, on: bool) -> bool {
        let now = ui.system.wifi.link.clone();
        let shows = on && now != Link::None;
        if shows {
            self.link = now;
        }
        let target = if shows { LINKED + 14.0 } else { 0.0 };
        let tall = ui.to(LINK, target, 0.36, 1.0).max(0.0);
        if tall < 1.0 {
            return false;
        }
        let top = ui.y;
        let card = Rect::new(MARGIN - 4.0, top, WIDTH - MARGIN * 2.0 + 8.0, LINKED);
        let seen = Rect::new(0.0, top, WIDTH, tall);
        let (link, t) = (self.link.clone(), ui.theme);
        let (detail, label, color) = match &link {
            Link::Joined { address, .. } if address.is_empty() => {
                ("Connected".to_owned(), "Disconnect", t.soft)
            }
            Link::Joined { address, .. } => {
                let text = format!("Connected as {}", plain(address));
                (text, "Disconnect", t.soft)
            }
            Link::Problem { problem, .. } => (message(problem), "Try again", t.alert),
            _ => ("Connecting…".to_owned(), "Cancel", t.soft),
        };
        let (mut tapped, deaf) = (false, ui.deaf);
        ui.deaf |= !shows;
        ui.clipped(seen, |ui| {
            let come = part(tall, 0.0, LINKED);
            ui.group(
                (0.0, 0.0),
                lerp(0.94, 1.0, come),
                card.center(),
                come,
                |ui| {
                    ui.p.shape(card, Look::paint(t.card, 24.0));
                    let (left, mut wide) = (card.x + 18.0, card.w - 36.0);
                    if let Link::Joined { bars: count, .. } = link {
                        let count = ui.to(nth(LINK, 1), f32::from(count), 0.3, 1.0);
                        let at = (card.x + card.w - 18.0, card.y + 40.0);
                        bars(ui.p, at, 18.0, count, t.accent);
                        wide -= 36.0;
                    }
                    let title = name(link.name().unwrap_or_default());
                    let title = fit(ui.p, &title, 19.0, BOLD, wide);
                    ui.p.text(left, card.y + 36.0, &title, 19.0, BOLD, t.ink, Align::Left);
                    let detail = fit(ui.p, &detail, 14.5, REGULAR, card.w - 36.0);
                    let y = card.y + 59.0;
                    ui.p.text(left, y, &detail, 14.5, REGULAR, color, Align::Left);
                    let r = Rect::new(card.x + 14.0, card.y + 78.0, card.w - 28.0, 50.0);
                    tapped = ui.button(nth(LINK, 2), r, label, Style::Quiet);
                },
            );
        });
        ui.deaf = deaf;
        ui.y = top + tall;
        if !tapped {
            return false;
        }
        let Link::Problem { name, problem } = link else {
            self.sent = None;
            ui.system.ask_wifi(WifiCommand::Leave);
            return false;
        };
        // Another one may call itself the same. It must not be joined instead without a password.
        let networks = ui.system.wifi.networks.iter();
        let mut same = networks
            .filter(|network| network.name == name)
            .map(|network| network.security == Security::Open)
            .peekable();
        if same.peek().is_some() && same.all(|open| open) {
            ui.system.join_wifi(name, None);
            return false;
        }
        self.ask(&name);
        self.wrong = problem == Problem::WrongPassword;
        true
    }

    fn networks(&mut self, ui: &mut Ui, on: bool) -> bool {
        // Nothing moves away from under a finger.
        if on && !ui.memory.busy() {
            self.rows = arrange(&self.rows, &ui.system.wifi.networks, &ui.system.wifi.link);
        }
        if self.rows.is_empty() {
            self.nothing(ui);
            return false;
        }
        ui.heading("Networks");
        let tall_of = |row: &Network| {
            if hindrance(row).is_some() {
                TALL_ROW
            } else {
                ROW
            }
        };
        let all = self.rows.iter().map(tall_of).sum();
        let all = ui.to(nth(LIST, 1), all, 0.36, 1.0);
        let card = Rect::new(MARGIN - 4.0, ui.y, WIDTH - MARGIN * 2.0 + 8.0, all);
        ui.p.shape(card, Look::paint(ui.theme.card, 24.0));
        let mut chosen = None;
        ui.rounded(card, 24.0, |ui| {
            let mut y = 0.0;
            for (i, row) in self.rows.iter().enumerate() {
                let key = LIST ^ id(&row.name);
                // Each one glides to its place by itself.
                let at = ui.to(nth(key, 1), y, 0.40, 0.95);
                let come = ui.from(nth(key, 2), 0.0, 1.0, 0.30, 1.0);
                let r = Rect::new(card.x, card.y + at, card.w, tall_of(row));
                ui.group((0.0, 0.0), 1.0, (0.0, 0.0), come, |ui| {
                    if network(ui, key, r, row, i > 0) {
                        chosen = Some(i);
                    }
                });
                y += r.h;
            }
        });
        ui.y = card.y + card.h + 6.0;
        let Some(chosen) = chosen else {
            return false;
        };
        ui.feel(Feel::Click);
        let row = self.rows[chosen].clone();
        if row.security == Security::Open {
            self.sent = None;
            ui.system.join_wifi(row.name, None);
            return false;
        }
        // What the last one answers does not matter any more.
        self.sent = None;
        self.ask(&row.name);
        true
    }

    fn nothing(&mut self, ui: &mut Ui) {
        let wifi = &ui.system.wifi;
        let looks = wifi.scanning && wifi.networks.is_empty();
        let (title, text) = if wifi.link != Link::None {
            (
                "No other networks",
                "This page keeps looking while it is open.",
            )
        } else if looks {
            ("Looking for networks…", "This takes a few seconds.")
        } else {
            (
                "No networks found",
                "Move closer to a router, or check that it is on. This page keeps looking while it is open.",
            )
        };
        let (t, x) = (ui.theme, MARGIN + 16.0);
        let y = ui.y + 26.0;
        ui.p.text(x, y, title, 19.0, BOLD, t.ink, Align::Left);
        let wide = WIDTH - x * 2.0;
        ui.y = y + 26.0 + ui.paragraph(x, y + 26.0, wide, text, 15.0, REGULAR, t.soft);
    }

    /// The page for the password. True once it was sent.
    pub fn password(&mut self, ui: &mut Ui) -> bool {
        let t = ui.theme;
        let mut enter = false;
        for key in ui.typed(FIELD) {
            let full = matches!(key, Key::Char(_)) && self.password.text.len() >= LONGEST;
            match key {
                Key::Enter => enter = true,
                _ if full => ui.feel(Feel::Heavy),
                key => {
                    self.password.press(key);
                    self.wrong &= self.password.text.is_empty();
                }
            }
        }
        if ui.focused(FIELD) {
            // Passwords do not begin with a large letter.
            ui.memory.exact = true;
        } else {
            // It is not to be read on a card, or after the phone was locked.
            self.visible = false;
        }
        let left = MARGIN + 16.0;
        let title = fit(ui.p, &name(&self.target), 19.0, BOLD, WIDTH - left * 2.0);
        ui.p.text(left, ui.y + 18.0, &title, 19.0, BOLD, t.ink, Align::Left);
        ui.space(38.0);

        ui.card(1);
        let r = ui.next_row(ROW);
        let field = Rect::new(r.x, r.y, r.w - 62.0, r.h);
        if ui.tap(FIELD, field) {
            ui.focus(FIELD);
        }
        self.field(ui, field);
        let icon = if self.visible {
            icons::HIDE
        } else {
            icons::EYE
        };
        let at = (r.x + r.w - 32.0, r.center().1);
        if ui.round(nth(FIELD, 3), at, 40.0, icon, Style::Quiet) {
            self.visible = !self.visible;
            ui.focus(FIELD);
        }
        let (text, color) = if self.wrong {
            ("That password was not right. Try again", t.alert)
        } else {
            ("At least 8 characters", t.soft)
        };
        ui.p.text(left, ui.y + 24.0, text, 14.5, MEDIUM, color, Align::Left);
        ui.space(44.0);

        let ready = (LONG_ENOUGH..=LONGEST).contains(&self.password.text.len());
        let lit = ui.to(nth(FIELD, 4), f32::from(u8::from(ready)), 0.24, 1.0);
        let r = Rect::new(MARGIN, ui.y, WIDTH - MARGIN * 2.0, 56.0);
        let deaf = ui.deaf;
        ui.deaf |= !ready;
        let mut join = false;
        ui.group((0.0, 0.0), 1.0, r.center(), lerp(0.42, 1.0, lit), |ui| {
            join = ui.button(nth(FIELD, 5), r, "Join", Style::Accent);
        });
        ui.deaf = deaf;
        ui.y += 62.0;
        if !(ready && (join || enter)) {
            return false;
        }
        let password = std::mem::take(&mut self.password).text;
        self.forget();
        self.sent = Some(self.target.clone());
        ui.system.join_wifi(self.target.clone(), Some(password));
        true
    }

    /// What was typed, as dots unless somebody wants to see it. It follows the cursor.
    fn field(&self, ui: &mut Ui, r: Rect) {
        let t = ui.theme;
        let shown = |text: &str| {
            if self.visible {
                text.to_owned()
            } else {
                "•".repeat(text.chars().count())
            }
        };
        let area = Rect::new(r.x + 18.0, r.y, r.w - 24.0, r.h);
        let y = r.center().1 + 7.0;
        let text = shown(&self.password.text);
        let before = shown(&self.password.text[..self.password.cursor]);
        let caret = spread(ui.p, &before);
        let by = (caret + 4.0 - area.w).max(0.0);
        ui.clipped(area, |ui| {
            if text.is_empty() && !ui.focused(FIELD) {
                ui.p.text(area.x, y, "Password", SIZE, REGULAR, t.soft, Align::Left);
            }
            let x = area.x - by;
            ui.p.text(x, y, &text, SIZE, REGULAR, t.ink, Align::Left);
            if ui.focused(FIELD) {
                let at = ui.to(nth(FIELD, 6), caret - by, 0.09, 1.0);
                let r = Rect::new(area.x + at, r.center().1 - 13.0, 2.2, 26.0);
                ui.p.shape(r, Look::paint(t.accent, 1.1));
            }
        });
    }

    pub fn pose(&mut self, name: &str) {
        self.forget();
        if name == "wifi-password" {
            self.target = "Example Harbour".to_owned();
            for c in "example-only".chars() {
                self.password.press(Key::Char(c));
            }
        }
    }

    #[cfg(test)]
    pub fn text(&self) -> String {
        let sign = if self.visible { "shown: " } else { "" };
        format!("{sign}{}", self.password.text)
    }
}

fn spread(p: &mut Painter, text: &str) -> f32 {
    p.width(text, SIZE, REGULAR) + text.chars().count() as f32 * 0.0003 * SIZE
}

/// One network. True if it was tapped and can be joined.
fn network(ui: &mut Ui, key: Id, r: Rect, network: &Network, line: bool) -> bool {
    let why = hindrance(network);
    let t = ui.theme;
    if line {
        let line = Rect::new(r.x + 16.0, r.y, r.w - 32.0, 0.8);
        ui.p.shape(line, Look::paint(t.line, 0.0));
    }
    let mut tapped = false;
    if why.is_none() {
        ui.hot(key, r, Kind::Tap);
        tapped = ui.tapped(key).is_some();
        ui.row_light(key, r);
    }
    let y = r.center().1;
    let (ink, quiet) = if why.is_some() {
        (t.soft, crate::faded(t.ink, 0.45))
    } else {
        (t.ink, t.soft)
    };
    let right = r.x + r.w - 18.0;
    let count = f32::from(network.bars.min(4));
    let count = ui.to(nth(key, 3), count, 0.3, 1.0);
    bars(ui.p, (right, y + 8.0), 16.0, count, quiet);
    if network.security != Security::Open {
        ui.p.icon(right - 36.0, y, icons::LOCK, 18.0, quiet);
    }
    let first = if why.is_some() { y - 4.0 } else { y + 6.0 };
    let title = fit(ui.p, &name(&network.name), 17.0, MEDIUM, r.w - 88.0);
    let x = r.x + 18.0;
    ui.p.text(x, first, &title, 17.0, MEDIUM, ink, Align::Left);
    if let Some(why) = why {
        let why = fit(ui.p, why, 13.5, REGULAR, r.w - 88.0);
        ui.p.text(x, y + 17.0, &why, 13.5, REGULAR, t.soft, Align::Left);
    }
    tapped
}

/// The colour of the row that leads here.
pub(crate) const COLOR: u32 = 0x1F7A8C;

#[cfg(test)]
mod tests {
    use super::*;

    fn network(name: &str, bars: u8) -> Network {
        Network {
            name: name.to_owned(),
            bars,
            security: Security::Open,
        }
    }

    #[test]
    fn the_strongest_comes_first_and_equal_ones_stay() {
        let names =
            |rows: &[Network]| -> Vec<String> { rows.iter().map(|row| row.name.clone()).collect() };
        let first = arrange(
            &[],
            &[network("a", 2), network("b", 4), network("c", 2)],
            &Link::None,
        );
        assert_eq!(names(&first), ["b", "a", "c"]);
        let now = [
            network("d", 2),
            network("c", 2),
            network("a", 2),
            network("a", 1),
            network("b", 3),
        ];
        let next = arrange(&first, &now, &Link::None);
        assert_eq!(names(&next), ["b", "a", "c", "d"]);
        let next = arrange(&next, &now, &Link::Joining("a".to_owned()));
        assert_eq!(names(&next), ["b", "c", "d"]);
    }
}
