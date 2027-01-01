// SPDX-License-Identifier: GPL-3.0-or-later
//! The pages of the settings about how everything looks.

use petrel_render::{Align, Look, Rect, mix, rgb};

use super::notes::Writing;
use super::{APPS, FILES, line};
use crate::controls::{self, KINDS, SLOTS};
use crate::files::PICTURES;
use crate::system::{ACCENTS, LANDS, LIGHTS};
use crate::taste::{CLOCKS, PAINTS, SHAPES, SIZES, TONES, WHENS, hued, is_night};
use crate::ui::{Feel, ROW, Style, Ui, id, nth};
use crate::{FOAM, HEAVY, HEIGHT, INK, MARGIN, MEDIUM, WIDTH, apps, faded, icons, lerp, time};

/// The most that fits on the lock screen in one line.
const MESSAGE: usize = 60;

/// Three or four rows of colours on a card: the six, and one of one's own.
pub(super) fn look(ui: &mut Ui) {
    ui.card_of(64.0 + 72.0);
    let dark = usize::from(ui.system.dark);
    if let Some(i) = ui.choice(id("dark"), "", &["Light", "Dark"], dark) {
        ui.system.dark = i == 1;
        ui.system.taste.follows_night = false;
    }
    let on = ui.system.taste.follows_night;
    let detail = "From eight in the evening until seven";
    if ui.switch(id("night"), "Dark at night", detail, on) {
        ui.system.taste.follows_night = !on;
        if !on {
            ui.system.dark = is_night(ui.system.wall);
        }
    }
    ui.heading("Colour");
    ui.card_of(188.0 + 82.0);
    let r = ui.next_row(188.0);
    let own = ui.system.taste.hue;
    for (i, (name, color)) in ACCENTS.into_iter().enumerate() {
        let step = r.w / 3.0;
        let x = r.x + ((i % 3) as f32 + 0.5) * step;
        let y = r.y + 36.0 + (i / 3) as f32 * 88.0;
        let key = nth(id("accent"), i);
        let area = Rect::new(x - step / 2.0, y - 34.0, step, 84.0);
        if ui.tap(key, area) {
            ui.system.accent = i;
            ui.system.taste.hue = None;
            ui.feel(Feel::Click);
        }
        let chosen = own.is_none() && ui.system.accent == i;
        let on = ui.to(nth(key, 1), f32::from(u8::from(chosen)), 0.32, 0.68);
        let down = ui.pressed(key);
        let half = 20.0 + on * 3.0 - down * 2.0;
        let dot = Rect::new(x - half, y - half, half * 2.0, half * 2.0);
        let color = rgb(color, 1.0);
        let ring = dot.grow(4.5 * on.max(0.0));
        ui.p.shape(ring, Look::paint(faded(color, 0.35), ring.w / 2.0));
        ui.p.shape(dot, Look::paint(color, half));
        if on > 0.05 {
            ui.p.icon(x, y, icons::CHECK, 24.0 * on, rgb(0xFFFFFF, 1.0));
        }
        let soft = ui.theme.soft;
        ui.p.text(x, y + 44.0, name, 13.5, MEDIUM, soft, Align::Center);
    }
    rainbow(ui);
}

/// All colours around the circle in a row. The finger takes one of them.
fn rainbow(ui: &mut Ui) {
    let r = ui.next_row(82.0);
    let bar = Rect::new(r.x + 18.0, r.y + 23.0, r.w - 36.0, 36.0);
    const PARTS: usize = 120;
    ui.rounded(bar, 18.0, |ui| {
        let wide = bar.w / PARTS as f32;
        for i in 0..PARTS {
            let part = Rect::new(bar.x + i as f32 * wide, bar.y, wide + 0.6, bar.h);
            let color = hued((i as f32 + 0.5) / PARTS as f32);
            ui.p.shape(part, Look::paint(color, 0.0));
        }
    });
    let key = id("hue");
    ui.hot(key, bar.grow(8.0), crate::ui::Kind::Slide);
    let mut at = ui.tapped(key).map(|at| at.0);
    at = ui.samples(key).last().map(|s| s.x).or(at);
    if let Some(x) = at {
        let hue = ((x - bar.x) / bar.w).clamp(0.0, 0.999);
        ui.system.taste.hue = Some(hue);
    }
    let on = f32::from(u8::from(ui.system.taste.hue.is_some()));
    let on = ui.to(nth(key, 1), on, 0.3, 0.8);
    if let Some(hue) = ui.system.taste.hue.filter(|_| on > 0.02) {
        let (x, y) = (bar.x + hue * bar.w, bar.center().1);
        let half = (21.0 + ui.pressed(key) * 4.0) * on;
        let knob = Rect::new(x - half, y - half, half * 2.0, half * 2.0);
        ui.p.shadow(knob, half, 8.0, rgb(0x04121A, 0.3));
        ui.p.shape(knob, Look::paint(FOAM, half));
        ui.p.shape(knob.grow(-4.0), Look::paint(hued(hue), half - 4.0));
    }
}

/// A part of the wallpaper, as wide as it is on the screen.
fn paper(ui: &mut Ui, stage: Rect) {
    let tall = stage.w * HEIGHT / WIDTH;
    let whole = Rect::new(stage.x, stage.y - tall * 0.34, stage.w, tall);
    ui.p.picture(whole, 0.0, rgb(0x04121A, 0.26));
}

/// The icons on the home screen, with some of them to see what changes.
pub(super) fn home(ui: &mut Ui) {
    let stage = Rect::new(MARGIN - 4.0, ui.y, WIDTH - MARGIN * 2.0 + 8.0, 142.0);
    ui.rounded(stage, 24.0, |ui| {
        paper(ui, stage);
        let step = stage.w / 4.0;
        for (i, app) in [0, 4, 7, 9].into_iter().enumerate() {
            let Some(face) = apps::face(ui.system, app) else {
                continue;
            };
            let wide = ui.system.taste.tile();
            let wide = ui.to(id("icon size"), wide, 0.3, 0.8);
            let x = stage.x + step * (i as f32 + 0.5);
            let y = stage.y + 60.0;
            let r = Rect::new(x - wide / 2.0, y - wide / 2.0, wide, wide);
            let round = ui.system.taste.radius(wide);
            let round = ui.to(id("icon round"), round, 0.3, 0.9);
            let mut skin = apps::skin(ui.system, &face, wide, false);
            skin.radius = round;
            apps::tile(ui.p, &face, r, skin, 1.0);
            if ui.system.taste.names {
                let y = y + wide / 2.0 + 19.0;
                let name = APPS[app].name;
                ui.p.text(x, y, name, 13.0, MEDIUM, FOAM, Align::Center);
            }
        }
    });
    ui.y += stage.h + 14.0;
    ui.card_of(300.0);
    let taste = &ui.system.taste;
    let (shape, size, paint) = (taste.shape, taste.size, taste.paint);
    if let Some(i) = ui.choice(id("shape"), "Shape", &SHAPES.map(|s| s.0), shape) {
        ui.system.taste.shape = i;
    }
    if let Some(i) = ui.choice(id("size"), "Size", &SIZES.map(|s| s.0), size) {
        ui.system.taste.size = i;
    }
    if let Some(i) = ui.choice(id("paint"), "Colour", &PAINTS.map(|s| s.0), paint) {
        ui.system.taste.paint = i;
    }
    ui.space(14.0);
    ui.card(1);
    let on = ui.system.taste.names;
    if ui.switch(id("names"), "Names", "", on) {
        ui.system.taste.names = !on;
    }
    ui.space(6.0);
    ui.note("Hold an icon to move it. At the side of the screen it goes to the next page. Swipe up on the home screen to see all apps and to search.");
}

/// How the time looks on the lock screen, and what is written below it.
pub(super) fn lock(ui: &mut Ui, message: &mut Writing) {
    // The page may be new, or the line have come from an earlier shell.
    if !ui.focused(id("message")) && message.text != ui.system.taste.message {
        message.text.clone_from(&ui.system.taste.message);
        message.cursor = message.text.len();
    }
    let stage = Rect::new(MARGIN - 4.0, ui.y, WIDTH - MARGIN * 2.0 + 8.0, 148.0);
    let chosen = ui.system.taste.clock;
    ui.rounded(stage, 24.0, |ui| {
        paper(ui, stage);
        let (_, face, much) = CLOCKS[chosen];
        let text = (ui.system.wall).map_or("12:34".to_owned(), |wall| {
            time::minute(wall, ui.system.long_hours)
        });
        let come = ui.from(nth(id("clock face"), chosen), 0.0, 1.0, 0.3, 1.0);
        let (x, y) = (stage.x + 24.0, stage.y + 94.0);
        let color = faded(FOAM, come);
        ui.p.text(x, y, &text, 84.0 * much, face, color, Align::Left);
        let soft = faded(FOAM, 0.85);
        let text = crate::wifi::fit(ui.p, &message.text, 15.0, MEDIUM, stage.w - 52.0);
        ui.p.text(x + 2.0, y + 34.0, &text, 15.0, MEDIUM, soft, Align::Left);
    });
    ui.y += stage.h + 14.0;
    ui.card_of(100.0 + ROW);
    if let Some(i) = ui.choice(id("clock face"), "Clock", &CLOCKS.map(|c| c.0), chosen) {
        ui.system.taste.clock = i;
    }
    let r = ui.next_row(ROW);
    let field = Rect::new(r.x + 18.0, r.y + 4.0, r.w - 36.0, r.h - 8.0);
    let hint = "A line below the time";
    if line::field(ui, id("message"), field, (message, hint, MESSAGE)) {
        ui.unfocus();
    }
    if ui.system.taste.message != message.text {
        ui.system.taste.message.clone_from(&message.text);
    }
    ui.space(14.0);
    ui.card_of(144.0);
    let taste = &ui.system.taste;
    let (tells, quiet) = (taste.tells_locked, taste.quiet);
    let detail = "What happened while it was locked";
    if ui.switch(id("tells"), "Show notices", detail, tells) {
        ui.system.taste.tells_locked = !tells;
    }
    let detail = "New notices only wait in the controls";
    if ui.switch(id("quiet"), "Do not disturb", detail, quiet) {
        ui.system.taste.quiet = !quiet;
    }
    ui.space(14.0);
}

/// What the screen does to colours.
pub(super) fn colours(ui: &mut Ui) {
    let warm = ui.system.taste.warm;
    let at = WHENS.iter().position(|when| when.1 == warm).unwrap_or(0);
    let more = if at == 0 { 0.0 } else { 82.0 };
    let more = ui.to(id("warmth room"), more, 0.34, 1.0);
    ui.card_of(200.0 + more);
    let tone = ui.system.taste.tone;
    if let Some(i) = ui.choice(id("tone"), "Colours", &TONES.map(|t| t.0), tone) {
        ui.system.taste.tone = i;
    }
    if let Some(i) = ui.choice(id("warm"), "Warm light", &WHENS.map(|w| w.0), at) {
        ui.system.taste.warm = WHENS[i].1;
    }
    if more > 1.0 {
        let before = ui.y;
        ui.clipped(Rect::new(0.0, before, WIDTH, more), |ui| {
            let now = ui.system.taste.warmth;
            if let Some(new) = ui.slider(id("warmth"), icons::SUN, "Warmth", now) {
                ui.system.taste.warmth = new;
            }
        });
        ui.y = before + more;
    }
    ui.space(6.0);
    ui.note("Warm light has less blue in it, which is easier on the eyes in the evening.");
}

pub(super) fn wallpaper(ui: &mut Ui) {
    // What is on the home screen now, as it looks there.
    let whole = Rect::new(WIDTH / 2.0 - 78.0, ui.y, 156.0, 156.0 * 2.2);
    ui.p.shadow(whole, 26.0, 16.0, rgb(0x04121A, 0.30));
    ui.p.picture(whole, 26.0, rgb(0x04121A, 0.0));
    if let Some(wall) = ui.system.wall {
        let text = time::minute(wall, ui.system.long_hours);
        let at = (whole.x + 14.0, whole.y + 84.0);
        ui.p.text(at.0, at.1, &text, 46.0, HEAVY, FOAM, Align::Left);
    }
    ui.y += whole.h + 22.0;
    if ui.system.has_files {
        ui.card(1);
        let sign = Some((icons::PICTURE, rgb(0x2C7F86, 1.0)));
        if ui.link(id("own picture"), sign, "Choose a picture", "") {
            ui.system.visit = Some((FILES, Some(PICTURES.to_owned())));
        }
        ui.space(14.0);
    }
    if ui.system.taste.picture.is_some() {
        let r = Rect::new(MARGIN - 4.0, ui.y, WIDTH - MARGIN * 2.0 + 8.0, 56.0);
        if ui.button(
            id("no picture"),
            r,
            "Back to the painted ones",
            Style::Quiet,
        ) {
            ui.system.taste.picture = None;
        }
        ui.y += 62.0;
        return;
    }
    ui.card_of(64.0);
    let names = LANDS.map(|land| land.0);
    if let Some(i) = ui.choice(id("land"), "", &names, ui.system.land) {
        ui.system.land = i;
    }
    ui.space(14.0);
    let follows = ui.system.light.is_none();
    let tall = ui.to(id("lights"), if follows { 0.0 } else { 64.0 }, 0.34, 1.0);
    ui.card_of(72.0 + tall);
    let detail = "Dawn, noon and night, as it is outside";
    if ui.switch(id("follow"), "Follow the day", detail, follows) {
        ui.system.light = follows.then_some(3);
    }
    if tall > 1.0 {
        let r = Rect::new(0.0, ui.y, WIDTH, tall);
        let before = ui.y;
        ui.clipped(r, |ui| {
            let names = LIGHTS.map(|light| light.0);
            let now = ui.system.light.unwrap_or(3);
            if let Some(i) = ui.choice(id("light"), "", &names, now) {
                ui.system.light = Some(i);
            }
        });
        ui.y = before + tall;
    }
}

/// Which tiles the controls have. One is chosen above, and what it shall be below.
pub(super) fn tiles(ui: &mut Ui, chosen: &mut usize) {
    let lights = ui.system.can_light;
    let stage = Rect::new(MARGIN - 4.0, ui.y, WIDTH - MARGIN * 2.0 + 8.0, 196.0);
    ui.rounded(stage, 24.0, |ui| {
        paper(ui, stage);
        let step = (stage.w - 16.0) / 4.0;
        for slot in 0..SLOTS {
            let (column, row) = ((slot % 4) as f32, (slot / 4) as f32);
            let x = stage.x + 8.0 + (column + 0.5) * step;
            let y = stage.y + 8.0 + (row + 0.5) * 90.0;
            let r = Rect::new(x - step / 2.0 + 4.0, y - 41.0, step - 8.0, 82.0);
            let key = nth(id("slot"), slot);
            if ui.tap(key, r) {
                *chosen = slot;
                ui.feel(Feel::Tick);
            }
            let lit = ui.to(nth(key, 1), f32::from(u8::from(*chosen == slot)), 0.28, 0.9);
            let lit = lit.clamp(0.0, 1.0);
            let dark = rgb(0x123A47, 0.9);
            let ink = mix(FOAM, INK, lit);
            ui.p.shape(r, Look::paint(mix(dark, FOAM, lit), 22.0));
            let kind = ui.system.taste.tiles[slot];
            let (name, icon) = controls::face(kind, lights);
            // Another one grows into its place.
            let new = ui.from(nth(nth(key, 2), kind), 0.0, 1.0, 0.34, 0.78);
            ui.group(
                (0.0, 0.0),
                lerp(0.6, 1.0, new),
                (x, y),
                new.clamp(0.0, 1.0),
                |ui| {
                    ui.p.icon(x, y - 9.0, icon, 27.0, ink);
                    ui.p.text(x, y + 26.0, name, 12.5, MEDIUM, ink, Align::Center);
                },
            );
        }
    });
    ui.y += stage.h + 14.0;
    let there: Vec<usize> = KINDS
        .into_iter()
        .filter(|&kind| controls::is_useful(kind, lights, ui.system.film.can))
        .collect();
    ui.card(there.len());
    for kind in there {
        let (name, icon) = controls::face(kind, lights);
        let tiles = &ui.system.taste.tiles;
        let place = tiles.iter().position(|&own| own == kind);
        let value = match place {
            Some(slot) if slot == *chosen => "Here",
            Some(_) => "Shown",
            None => "",
        };
        let sign = Some((icon, rgb(0x2C7F86, 1.0)));
        if ui.link(nth(id("kind"), kind), sign, name, value) {
            let tiles = &mut ui.system.taste.tiles;
            // One that is shown elsewhere changes places with it.
            if let Some(slot) = place {
                tiles[slot] = tiles[*chosen];
            }
            tiles[*chosen] = kind;
            ui.feel(Feel::Click);
        }
    }
    ui.space(6.0);
    ui.note("Choose a place at the top, and then what shall be there.");
}

/// How films of the screen are made.
pub fn filming(ui: &mut Ui) {
    ui.space(14.0);
    ui.card_of(72.0 * 2.0);
    let on = ui.system.film.full;
    let detail = "Sharper, but not as smooth";
    if ui.switch(id("film full"), "Record in full size", detail, on) {
        ui.system.film.full = !on;
    }
    let on = ui.system.film.fingers;
    let detail = "Every finger on the glass can be seen";
    if ui.switch(id("film fingers"), "Show touches in recordings", detail, on) {
        ui.system.film.fingers = !on;
    }
    ui.space(6.0);
    ui.note("The screen is recorded from the menu of the power key, or with a tile in the controls. There is no sound in it. Recordings are in Videos, in memory: a restart deletes them.");
}
