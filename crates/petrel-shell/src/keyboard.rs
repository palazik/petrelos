// SPDX-License-Identifier: GPL-3.0-or-later
//! The keyboard on the screen.
//!
//! A key counts when the finger lifts or when the next one comes down, so fast typing with two thumbs
//! loses nothing. A finger may slide to the key it meant. Moving along the space bar moves the cursor.

use petrel_render::{Align, Look, Rect, mix, rgb};

use crate::ui::{Feel, Id, Key, Kind, Style, Ui, id, nth};
use crate::{BOLD, HEIGHT, MEDIUM, Phase, WIDTH, faded, icons, lerp};

/// How much of the screen it takes, with the bottom edge.
pub(crate) const TALL: f32 = 296.0;
const ROW: f32 = 58.0;
const TOP: f32 = 10.0;
const GAP: f32 = 5.0;

/// Where the letters are, for a language.
pub(crate) struct Layout {
    pub name: &'static str,
    pub rows: [&'static str; 3],
    /// What a held letter offers first.
    own: &'static str,
}

const fn layout(name: &'static str, rows: [&'static str; 3], own: &'static str) -> Layout {
    Layout { name, rows, own }
}

const QWERTY: [&str; 3] = ["qwertyuiop", "asdfghjkl", "zxcvbnm"];
pub(crate) const LAYOUTS: [Layout; 10] = [
    layout("English", QWERTY, ""),
    layout(
        "Čeština",
        ["qwertzuiop", "asdfghjkl", "yxcvbnm"],
        "áčďěéíňóřšťůúýž",
    ),
    layout("Deutsch", ["qwertzuiopü", "asdfghjklöä", "yxcvbnmß"], ""),
    layout("Español", ["qwertyuiop", "asdfghjklñ", "zxcvbnm"], "áéíóú"),
    layout(
        "Français",
        ["azertyuiop", "qsdfghjklm", "wxcvbn'"],
        "éàçùîôœ",
    ),
    layout("Polski", QWERTY, "ąćęłńóśżź"),
    layout(
        "Português",
        ["qwertyuiop", "asdfghjklç", "zxcvbnm"],
        "ãéíõú",
    ),
    layout("Română", QWERTY, "ăâîșț"),
    layout("Svenska", ["qwertyuiopå", "asdfghjklöä", "zxcvbnm"], ""),
    layout(
        "Türkçe",
        ["qwertyuıopğü", "asdfghjklşi", "zxcvbnmöç"],
        "âîû",
    ),
];

/// Letters, and what they offer when they are held.
const MORE: [(char, &str); 24] = [
    ('a', "áàâäãåąăæ"),
    ('c', "çćč"),
    ('d', "ďđ"),
    ('e', "éèêëęě"),
    ('g', "ğ"),
    ('i', "íìîïı"),
    ('ı', "i"),
    ('l', "łľ"),
    ('n', "ñńň"),
    ('o', "óòôöõøœ"),
    ('r', "řŕ"),
    ('s', "śšşșß"),
    ('t', "ťț"),
    ('u', "úùûüů"),
    ('y', "ýÿ"),
    ('z', "źżž"),
    ('-', "–—"),
    ('.', "…"),
    ('?', "¿"),
    ('!', "¡"),
    ('"', "„“”«»"),
    ('\'', "‘’"),
    ('€', "₺₽"),
    ('%', "‰"),
];

/// What a key offers when it is held, the likeliest first.
fn more(layout: &Layout, c: char, digit: Option<char>) -> Vec<char> {
    let all = MORE
        .iter()
        .find(|more| more.0 == c)
        .map_or("", |more| more.1);
    let own = all.chars().filter(|&c| layout.own.contains(c));
    let others = all.chars().filter(|&c| !layout.own.contains(c));
    let has_key = |c: char| layout.rows.iter().any(|row| row.contains(c));
    own.chain(others)
        .filter(|&c| !has_key(c))
        .chain(digit)
        .collect()
}

/// A large letter, as the language has it.
fn large(layout: &Layout, c: char) -> char {
    match c {
        'i' if layout.rows[0].contains('ı') => 'İ',
        'ß' => 'ẞ',
        c => {
            let mut all = c.to_uppercase();
            all.next().filter(|_| all.len() == 0).unwrap_or(c)
        }
    }
}

/// What a held key offers, in a row above it.
struct Offer {
    key: Id,
    letters: Vec<char>,
    row: Rect,
    /// The one under the finger.
    at: usize,
}

const CELL: f32 = 40.0;

impl Offer {
    /// The likeliest one is right above the key.
    fn new(key: Id, cap: Rect, mut letters: Vec<char>) -> Self {
        let wide = letters.len() as f32 * CELL;
        let x = cap.center().0;
        let left = (x - CELL / 2.0).min(WIDTH - 8.0 - wide).max(8.0);
        let at = (((x - left) / CELL) as usize).min(letters.len() - 1);
        letters[..=at].rotate_left(1);
        Self {
            key,
            letters,
            row: Rect::new(left, cap.y - 62.0, wide, 54.0),
            at,
        }
    }

    fn point(&mut self, x: f32) -> bool {
        let at = ((x - self.row.x) / CELL).clamp(0.0, self.letters.len() as f32 - 1.0) as usize;
        std::mem::replace(&mut self.at, at) != at
    }
}

const NUMBERS: [&str; 3] = ["1234567890", "-/:;()€&@\"", ".,?!'"];
const SIGNS: [&str; 3] = ["[]{}#%^*+=", "_\\|~<>$£¥•", ".,?!'"];

const KEYS: Id = id("key");
const SHIFT: Id = id("shift");
const DELETE: Id = id("delete");
const PAGE: Id = id("page");
const SPACE: Id = id("space");
const ENTER: Id = id("enter");
const HIDE: Id = id("hide");
const LANGUAGE: Id = id("language");

#[derive(Clone, Copy, PartialEq, Eq)]
enum Shift {
    Off,
    Once,
    Always,
}

pub(crate) struct Keyboard {
    shift: Shift,
    shifted: f64,
    page: usize,
    /// It writes what the keys say, for passwords.
    exact: bool,
    /// How far along the space bar the cursor moved already, in steps.
    steps: i32,
    offer: Option<Offer>,
    /// The last two letters, and when the last one came.
    last: (char, char, f64),
    /// What each key writes that was tapped in this frame.
    means: Vec<(Id, Key)>,
}

impl Keyboard {
    pub fn new() -> Self {
        Self {
            shift: Shift::Once,
            shifted: -1.0,
            page: 0,
            exact: false,
            steps: 0,
            offer: None,
            last: ('\0', '\0', 0.0),
            means: Vec::new(),
        }
    }

    /// A new sentence begins with a large letter.
    pub fn start_sentence(&mut self) {
        if self.shift == Shift::Off {
            self.shift = Shift::Once;
        }
    }

    fn send(&mut self, ui: &mut Ui, key: Key) {
        let key = match key {
            Key::Char(c) if self.shift != Shift::Off => {
                Key::Char(large(&LAYOUTS[ui.system.taste.layout], c))
            }
            key => key,
        };
        let (before, last, since) = self.last;
        let now = ui.now();
        let ends = key == Key::Char(' ')
            && last == ' '
            && before.is_alphanumeric()
            && now - since < 0.5
            && ui.system.taste.full_stop
            && !self.exact;
        self.last = match key {
            Key::Char(c) => (last, c, now),
            _ => ('\0', '\0', now),
        };
        if ends {
            // The first space becomes a full stop.
            ui.memory.typed.extend([Key::Delete, Key::Char('.')]);
            self.shift = Shift::Once;
        }
        ui.memory.typed.push(key);
        ui.feel(Feel::Tick);
        if let Key::Char(c) = key {
            if self.shift == Shift::Once && c != ' ' {
                self.shift = Shift::Off;
            }
            if matches!(c, '.' | '!' | '?') && !self.exact {
                self.shift = Shift::Once;
            }
            if c == ' ' && self.page != 0 {
                self.page = 0;
            }
        }
    }

    pub fn show(&mut self, ui: &mut Ui) {
        let up = ui.memory.board.value() as f32;
        if up < 0.002 {
            self.offer = None;
            return;
        }
        if ui.memory.focus.is_some() && self.exact != ui.memory.exact {
            self.exact = ui.memory.exact;
            self.shift = if self.exact { Shift::Off } else { Shift::Once };
        }
        ui.group((0.0, (1.0 - up) * TALL), 1.0, (0.0, 0.0), 1.0, |ui| {
            self.draw(ui)
        });
    }

    /// Notes what a key writes, if it was tapped.
    fn mean(&mut self, ui: &mut Ui, id: Id, key: Key) {
        if ui.tapped(id).is_some() {
            while ui.tapped(id).is_some() {}
            self.means.push((ui.own(id), key));
        }
    }

    fn draw(&mut self, ui: &mut Ui) {
        let t = ui.theme;
        let panel = Rect::new(0.0, HEIGHT - TALL, WIDTH, TALL);
        ui.hot(id("panel"), panel, Kind::Wall);
        let back = mix(t.paper, t.ink, 0.07);
        ui.p.shape(panel, Look::paint([back[0], back[1], back[2], 1.0], 0.0));
        let layout = &LAYOUTS[ui.system.taste.layout];
        let rows = [layout.rows, NUMBERS, SIGNS][self.page];
        let shifted = self.shift != Shift::Off && self.page == 0;
        let step = WIDTH / 10.0;
        let mut popped = None;
        // Two keys can be tapped within one frame, and the first one comes first.
        let order: Vec<Id> = ui.memory.tapped().collect();
        for (line, keys) in rows.iter().enumerate() {
            let count = keys.chars().count() as f32;
            let wide = match (line, self.page) {
                (2, 0) => step
                    .min(WIDTH / rows[0].chars().count() as f32)
                    .min(step * 7.0 / count),
                (2, _) => step * 7.0 / count,
                _ => step.min(WIDTH / count),
            };
            let left = (WIDTH - count * wide) / 2.0;
            for (i, c) in keys.chars().enumerate() {
                let area = Rect::new(
                    left + i as f32 * wide,
                    panel.y + TOP + line as f32 * ROW,
                    wide,
                    ROW,
                );
                let key = nth(KEYS, c as usize);
                // The outer keys reach to the edge of the screen.
                let mut reach = area;
                if i == 0 && line == 1 {
                    reach.x = 0.0;
                    reach.w = area.x + area.w;
                }
                if i + 1 == count as usize && line == 1 {
                    reach.w = WIDTH - area.x;
                }
                let digit = (self.page == 0 && line == 0)
                    .then(|| NUMBERS[0].chars().nth(i))
                    .flatten();
                let more = more(layout, c, digit);
                let kind = if more.is_empty() {
                    Kind::Key
                } else {
                    Kind::More
                };
                ui.hot(key, reach, kind);
                self.mean(ui, key, Key::Char(c));
                // With another layout the keys move to where they are there.
                let x = ui.to(nth(key, 11), area.x, 0.3, 0.9);
                let w = ui.to(nth(key, 12), area.w, 0.3, 0.9);
                let cap = Rect::new(x + GAP / 2.0, area.y + 3.0, w - GAP, ROW - 9.0);
                if ui.long(key) {
                    self.offer = Some(Offer::new(key, cap, more));
                }
                self.choose(ui, key);
                let c = if shifted { large(layout, c) } else { c };
                let hides = ui.system.film.hides;
                let down = if hides { 0.0 } else { ui.pressed(key) };
                let label = c.to_string();
                let come = ui.from(nth(key, 13), 0.0, 1.0, 0.2, 1.0);
                ui.p.shape(cap, Look::paint(mix(t.card, t.ink, 0.04), 10.0));
                let (x, y) = cap.center();
                let ink = faded(t.ink, come);
                ui.p.text(x, y + 7.5, &label, 23.0, MEDIUM, ink, Align::Center);
                let offers = self.offer.as_ref().is_some_and(|offer| offer.key == key);
                if down > 0.02 && !offers {
                    popped = Some((cap, label, down))
                        .filter(|new| {
                            popped
                                .as_ref()
                                .is_none_or(|old: &(Rect, String, f32)| old.2 < new.2)
                        })
                        .or(popped);
                }
            }
        }
        self.sides(ui, panel, step, back);
        self.bottom(ui, panel);
        let means = std::mem::take(&mut self.means);
        for id in order {
            let Some(&(_, key)) = means.iter().find(|mean| mean.0 == id) else {
                continue;
            };
            self.send(ui, key);
            if key == Key::Enter && !self.exact {
                self.start_sentence();
            }
        }
        // The pressed key rises above the finger.
        if let Some((cap, label, down)) = popped {
            let grown = lerp(0.8, 1.0, down);
            let r = Rect::new(cap.x - 9.0, cap.y - 60.0, cap.w + 18.0, 62.0);
            ui.group(
                (0.0, (1.0 - down) * 22.0),
                grown,
                (cap.center().0, cap.y),
                down,
                |ui| {
                    ui.p.shadow(r, 16.0, 14.0, rgb(0x04121A, 0.28));
                    ui.p.shape(r, Look::paint(t.card, 16.0));
                    let (x, y) = r.center();
                    ui.p.text(x, y + 11.0, &label, 33.0, MEDIUM, t.ink, Align::Center);
                },
            );
        }
        self.show_offer(ui, shifted.then_some(layout));
    }

    /// The finger goes along what its key offers, and takes one of them when it lifts.
    fn choose(&mut self, ui: &mut Ui, key: Id) {
        for s in ui.samples(key) {
            let Some(offer) = self.offer.as_mut().filter(|offer| offer.key == key) else {
                continue;
            };
            match s.phase {
                Phase::Down | Phase::Move => {
                    if offer.point(s.x) {
                        ui.feel(Feel::Tick);
                    }
                }
                Phase::Up => {
                    let letter = offer.letters[offer.at];
                    self.offer = None;
                    self.send(ui, Key::Char(letter));
                }
                Phase::Cancel => self.offer = None,
            }
        }
    }

    /// `large` is the layout whose large letters are shown.
    fn show_offer(&mut self, ui: &mut Ui, shifted: Option<&Layout>) {
        let Some(offer) = &self.offer else {
            return;
        };
        let t = ui.theme;
        let r = offer.row;
        let come = ui.from(nth(offer.key, 14), 0.0, 1.0, 0.22, 0.8);
        let from = (r.x + (offer.at as f32 + 0.5) * CELL, r.y + r.h);
        ui.group(
            (0.0, 0.0),
            lerp(0.7, 1.0, come),
            from,
            come.min(1.0),
            |ui| {
                ui.p.shadow(r, 18.0, 16.0, rgb(0x04121A, 0.3));
                ui.p.shape(r, Look::paint(t.card, 18.0));
                let at = ui.to(nth(offer.key, 15), offer.at as f32, 0.16, 0.9);
                let chosen = Rect::new(r.x + at * CELL + 2.0, r.y + 4.0, CELL - 4.0, r.h - 8.0);
                ui.p.shape(chosen, Look::paint(t.accent, 14.0));
                for (i, &c) in offer.letters.iter().enumerate() {
                    let c = shifted.map_or(c, |layout| large(layout, c));
                    let near = (1.0 - (at - i as f32).abs()).clamp(0.0, 1.0);
                    let color = mix(t.ink, t.on_accent, near);
                    let (x, y) = (r.x + (i as f32 + 0.5) * CELL, r.center().1 + 8.5);
                    ui.p.text(x, y, &c.to_string(), 25.0, MEDIUM, color, Align::Center);
                }
            },
        );
    }

    fn sides(&mut self, ui: &mut Ui, panel: Rect, step: f32, back: petrel_render::Color) {
        let t = ui.theme;
        let y = panel.y + TOP + 2.0 * ROW;
        let wide = step * 1.5;
        let dim = mix(back, t.ink, 0.10);
        let left = Rect::new(0.0, y, wide, ROW);
        let right = Rect::new(WIDTH - wide, y, wide, ROW);
        let cap = |r: Rect| Rect::new(r.x + 4.0, r.y + 3.0, r.w - 8.0, ROW - 9.0);
        if ui.tap(SHIFT, left) {
            ui.feel(Feel::Tick);
            if self.page != 0 {
                self.page = 3 - self.page;
            } else {
                let twice = ui.now() - self.shifted < 0.35;
                self.shift = match self.shift {
                    _ if twice => Shift::Always,
                    Shift::Off => Shift::Once,
                    _ => Shift::Off,
                };
                self.shifted = ui.now();
            }
        }
        let on = f32::from(u8::from(self.page == 0 && self.shift != Shift::Off));
        let on = ui.to(nth(SHIFT, 1), on, 0.16, 1.0);
        ui.p.shape(cap(left), Look::paint(mix(dim, t.ink, on * 0.85), 10.0));
        let color = mix(t.ink, t.paper, on);
        let (x, y) = cap(left).center();
        if self.page == 0 {
            let icon = if self.shift == Shift::Always {
                icons::CAPITALS
            } else {
                icons::SHIFT
            };
            ui.p.icon(x, y, icon, 24.0, color);
        } else {
            let label = if self.page == 1 { "#+=" } else { "123" };
            ui.p.text(x, y + 5.5, label, 15.5, BOLD, t.ink, Align::Center);
        }
        ui.hot(DELETE, right, Kind::Repeat);
        self.mean(ui, DELETE, Key::Delete);
        let down = ui.pressed(DELETE);
        ui.p.shape(cap(right), Look::paint(mix(dim, t.ink, down * 0.25), 10.0));
        let (x, y) = cap(right).center();
        ui.p.icon(x, y, icons::DELETE, 25.0, t.ink);
    }

    fn bottom(&mut self, ui: &mut Ui, panel: Rect) {
        let t = ui.theme;
        let y = panel.y + TOP + 3.0 * ROW + 2.0;
        let part = |x: f32, w: f32| Rect::new(x, y, w, ROW - 9.0);
        let label = if self.page == 0 { "123" } else { "abc" };
        if ui.button(PAGE, part(4.0, 62.0), label, Style::Quiet) {
            self.page = usize::from(self.page == 0);
        }
        let next = ui.system.taste.next_layout();
        // The space bar makes room for the key that changes the language.
        let more = ui.to(
            id("languages"),
            f32::from(u8::from(next.is_some())),
            0.3,
            1.0,
        ) * 48.0;
        if let Some(next) = next
            && ui.round(LANGUAGE, (94.0, y + 24.5), 44.0, icons::GLOBE, Style::Quiet)
        {
            ui.system.taste.layout = next;
            self.page = 0;
        }
        ui.round(
            HIDE,
            (94.0 + more, y + 24.5),
            44.0,
            icons::DOWN,
            Style::Quiet,
        );
        let space = part(122.0 + more, 184.0 - more);
        ui.hot(SPACE, space, Kind::Slide);
        self.mean(ui, SPACE, Key::Char(' '));
        for s in ui.samples(SPACE) {
            match s.phase {
                Phase::Down => self.steps = 0,
                Phase::Move => {
                    let steps = ((s.x - s.x0) / 9.0) as i32;
                    while self.steps != steps {
                        let right = steps > self.steps;
                        self.steps += if right { 1 } else { -1 };
                        self.send(ui, if right { Key::Right } else { Key::Left });
                    }
                }
                _ => {}
            }
        }
        let down = ui.pressed(SPACE);
        ui.p.shape(
            space,
            Look::paint(mix(t.card, t.ink, 0.04 + down * 0.12), 14.0),
        );
        let (x, y) = space.center();
        let side = space.w / 2.0 - 34.0 + more / 3.0;
        ui.p.icon(x - side, y, icons::BACK, 14.0, faded(t.ink, 0.35));
        ui.p.icon(x + side, y, icons::FORWARD, 14.0, faded(t.ink, 0.35));
        if next.is_some() {
            let now = ui.system.taste.layout;
            let come = ui.from(nth(nth(SPACE, 3), now), 0.0, 0.6, 0.3, 1.0);
            let color = faded(t.ink, come);
            ui.p.text(
                x,
                y + 5.0,
                LAYOUTS[now].name,
                14.0,
                MEDIUM,
                color,
                Align::Center,
            );
        }
        if ui.button(ENTER, part(312.0, 80.0), "Enter", Style::Accent) {
            self.means.push((ui.own(ENTER), Key::Enter));
        }
    }

    /// Whether the key that puts the keyboard away was tapped. Asked before it is drawn.
    pub fn hides(ui: &mut Ui) -> bool {
        ui.tapped(HIDE).is_some()
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn held_keys_offer_what_the_language_needs() {
        let of = |name: &str, c: char| {
            let layout = LAYOUTS.iter().find(|own| own.name == name).unwrap();
            more(layout, c, None).into_iter().collect::<String>()
        };
        assert!(of("Polski", 'a').starts_with('ą'));
        assert!(of("Polski", 'z').starts_with("żź") || of("Polski", 'z').starts_with("źż"));
        assert!(of("Français", 'e').starts_with('é'));
        // These have keys of their own.
        assert!(!of("Deutsch", 'u').contains('ü') && !of("Türkçe", 's').contains('ş'));
        assert_eq!(more(&LAYOUTS[0], 'q', Some('1')), ['1']);
        assert!(more(&LAYOUTS[0], 'k', None).is_empty());
    }

    #[test]
    fn large_letters() {
        let named = |name: &str| LAYOUTS.iter().find(|own| own.name == name).unwrap();
        let turkish = named("Türkçe");
        assert_eq!((large(turkish, 'i'), large(turkish, 'ı')), ('İ', 'I'));
        assert_eq!(large(named("English"), 'i'), 'I');
        assert_eq!(large(named("Deutsch"), 'ß'), 'ẞ');
        assert_eq!((large(turkish, 'ş'), large(turkish, '.')), ('Ş', '.'));
    }

    #[test]
    fn every_layout_has_all_letters_once() {
        for layout in &LAYOUTS {
            let mut all: Vec<char> = layout.rows.iter().flat_map(|row| row.chars()).collect();
            all.sort_unstable();
            let count = all.len();
            all.dedup();
            assert_eq!(all.len(), count, "{}", layout.name);
            assert!(('a'..='z').all(|c| all.contains(&c)), "{}", layout.name);
        }
    }

    #[test]
    fn offers_stay_on_the_screen() {
        for x in [0.0, 40.0, 200.0, 360.0] {
            for count in 1..=10 {
                let letters: Vec<char> = ('a'..='z').take(count).collect();
                let cap = Rect::new(x, 600.0, 40.0, 49.0);
                let mut offer = Offer::new(7, cap, letters.clone());
                assert!(offer.row.x >= 8.0);
                // The likeliest one is under the finger, and all are there.
                assert_eq!(offer.letters[offer.at], 'a', "{x} {count}");
                let mut all = offer.letters.clone();
                all.sort_unstable();
                assert_eq!(all, letters);
                offer.point(-50.0);
                assert_eq!(offer.at, 0);
                offer.point(900.0);
                assert_eq!(offer.at, count - 1);
            }
        }
    }
}
