// SPDX-License-Identifier: GPL-3.0-or-later
//! The page of the settings about the battery, and its saver.

use petrel_render::{Align, Color, Light, Look, Rect, mix, rgb};

use crate::battery::{self, EASY, LEVELS, Log};
use crate::system::Charge;
use crate::ui::{Kind, Ui, id, nth};
use crate::wifi::fit;
use crate::{BOLD, HEAVY, MEDIUM, Phase, faded, time};

/// While it charges.
const GREEN: Color = rgb(0x2E9E68, 1.0);

/// `finger` is where one looks at the graph.
pub(super) fn show(ui: &mut Ui, finger: &mut Option<f32>) {
    ui.system.watches_battery = true;
    if let Some(charge) = ui.system.charge {
        level(ui, charge);
        graph(ui, finger);
        facts(ui);
    }
    saver(ui);
}

/// The battery is a bar of light, up to its level.
fn level(ui: &mut Ui, charge: Charge) {
    ui.card_of(132.0);
    let card = ui.next_row(132.0);
    let t = ui.theme;
    let r = Rect::new(card.x + 12.0, card.y + 12.0, card.w - 24.0, 74.0);
    let part = f32::from(charge.percent.min(100)) / 100.0;
    let part = ui.to(id("battery level"), part, 0.5, 1.0);
    let edge = r.x + r.w * part;
    let green = ui.to(
        id("battery charges"),
        f32::from(u8::from(charge.charging)),
        0.3,
        1.0,
    );
    let light = Light::UpTo {
        x: edge,
        color: mix(t.accent, GREEN, green.clamp(0.0, 1.0)),
    };
    ui.p.shape(r, Look::paint(faded(t.ink, 0.09), 22.0).lit(light));
    let percent = format!("{}%", charge.percent);
    let state = match charge {
        Charge { charging: true, .. } => "Charging",
        _ => "On battery",
    };
    let all = r.grow(4.0);
    let lit = Rect::new(all.x, all.y, edge - all.x, all.h);
    let unlit = Rect::new(edge, all.y, all.x + all.w - edge, all.h);
    for (area, color) in [(lit, t.on_accent), (unlit, t.ink)] {
        if area.w > 0.0 {
            ui.clipped(area, |ui| {
                let y = r.center().1;
                let x = r.x + 20.0;
                ui.p.text(x, y + 13.0, &percent, 38.0, HEAVY, color, Align::Left);
                let right = r.x + r.w - 20.0;
                ui.p.text(right, y + 6.0, state, 17.0, MEDIUM, color, Align::Right);
            });
        }
    }
    let left = ui.system.battery.left(ui.now()).map(battery::about);
    let text = match (left, charge.charging) {
        (Some(left), false) => format!("Lasts {left}, if you go on like this"),
        (Some(left), true) => format!("{EASY}% in {left}"),
        (None, true) if charge.percent >= 100 => "It is full".to_owned(),
        (None, true) if charge.percent >= EASY => "The last part takes longer".to_owned(),
        (None, _) => "How long it lasts shows after a few percent".to_owned(),
    };
    let (x, y) = (r.x + 6.0, card.y + 114.0);
    let text = fit(ui.p, &text, 15.5, MEDIUM, r.w - 12.0);
    ui.p.text(x, y, &text, 15.5, MEDIUM, t.soft, Align::Left);
}

const PLOT: f32 = 104.0;
/// How wide a part of the graph is that has one level.
const STEP: f32 = 3.0;

fn graph(ui: &mut Ui, finger: &mut Option<f32>) {
    ui.space(14.0);
    ui.card_of(226.0);
    let card = ui.next_row(226.0);
    let t = ui.theme;
    let now = ui.now();
    let Some(start) = ui
        .system
        .battery
        .start(now)
        .filter(|from| now - from > 60.0)
    else {
        let (x, y) = card.center();
        let text = "The graph begins in a minute";
        ui.p.text(x, y + 5.0, text, 15.0, MEDIUM, t.soft, Align::Center);
        return;
    };
    let plot = Rect::new(card.x + 18.0, card.y + 46.0, card.w - 66.0, PLOT);
    for (i, label) in ["100", "50", "0"].into_iter().enumerate() {
        let y = plot.y + plot.h * i as f32 / 2.0;
        let line = Rect::new(plot.x, y - 0.4, plot.w, 0.8);
        ui.p.shape(line, Look::paint(t.line, 0.0));
        let x = card.x + card.w - 18.0;
        ui.p.text(x, y + 4.5, label, 13.0, MEDIUM, t.soft, Align::Right);
    }
    let log = ui.system.battery.clone();
    let span = now - start;
    let at = |x: f32| start + f64::from((x - plot.x) / plot.w) * span;
    let place = |at: f64| plot.x + ((at - start) / span).clamp(0.0, 1.0) as f32 * plot.w;
    let tall = |level: f32| plot.y + plot.h * (1.0 - level / 100.0);
    draw_levels(ui, &log, plot, at, tall);
    marks(ui, &log, plot, (start, now), place);

    // Where a finger is, the graph says what was there.
    let key = id("battery graph");
    ui.hot(key, plot.grow(14.0), Kind::Slide);
    if let Some((x, _)) = ui.tapped(key) {
        *finger = Some(x);
    }
    for s in ui.samples(key) {
        *finger = (!matches!(s.phase, Phase::Up | Phase::Cancel)).then_some(s.x);
    }
    let wall = |at: f64| {
        let wall = ui.system.wall? - (now - at) as i64;
        Some(time::minute(wall, ui.system.long_hours))
    };
    let (first, last) = (wall(start), wall(now));
    let found = finger.map(|x| x.clamp(plot.x, plot.x + plot.w));
    let found = found.and_then(|x| Some((x, log.level(at(x))?, wall(at(x)))));
    let shown = ui.to(nth(key, 1), f32::from(u8::from(found.is_some())), 0.2, 1.0);
    if let Some((x, (level, _), when)) = found {
        let x = ui.to(nth(key, 2), x, 0.06, 1.0);
        let y = tall(level);
        let line = Rect::new(x - 0.7, plot.y - 4.0, 1.4, plot.h + 4.0);
        ui.p.shape(line, Look::paint(faded(t.ink, 0.35), 0.7));
        let dot = Rect::new(x - 5.0, y - 5.0, 10.0, 10.0);
        ui.p.shape(dot.grow(2.5), Look::paint(t.card, 7.5));
        ui.p.shape(dot, Look::paint(t.ink, 5.0));
        let when = when.map_or(String::new(), |when| format!(" at {when}"));
        let text = format!("{level:.0}%{when}");
        let half = ui.p.width(&text, 14.0, BOLD) / 2.0;
        let x = x.clamp(plot.x + half, plot.x + plot.w - half);
        ui.p.text(x, plot.y - 13.0, &text, 14.0, BOLD, t.ink, Align::Center);
    }
    let soft = faded(t.soft, 1.0 - shown.clamp(0.0, 1.0));
    let title = match log.points.first() {
        Some(first) if first.at < start => "The last 24 hours",
        _ => "Since PetrelOS started",
    };
    ui.p.text(
        plot.x,
        plot.y - 13.0,
        title,
        14.0,
        MEDIUM,
        soft,
        Align::Left,
    );
    let y = plot.y + plot.h + 38.0;
    if let (Some(first), Some(_)) = (first, last) {
        ui.p.text(plot.x, y, &first, 13.0, MEDIUM, t.soft, Align::Left);
        let right = plot.x + plot.w;
        ui.p.text(right, y, "Now", 13.0, MEDIUM, t.soft, Align::Right);
    }
}

fn draw_levels(
    ui: &mut Ui,
    log: &Log,
    plot: Rect,
    at: impl Fn(f32) -> f64,
    tall: impl Fn(f32) -> f32,
) {
    let t = ui.theme;
    let count = (plot.w / STEP) as usize;
    let wide = plot.w / count as f32;
    let mut before: Option<(f32, f32)> = None;
    let level = |i: usize| {
        let x = plot.x + i as f32 * wide;
        log.level(at(x))
            .map(|(level, charging)| (x, tall(level), charging))
    };
    for i in 0..count {
        let Some((x, y, charging)) = level(i) else {
            continue;
        };
        let color = if charging { GREEN } else { t.accent };
        // Not see-through, or the seams would show.
        let fill = mix(t.card, color, 0.2);
        let bar = Rect::new(x, y, wide + 0.5, plot.y + plot.h - y);
        ui.p.shape(bar, Look::paint(fill, 0.0));
    }
    for i in 0..=count {
        let Some((x, y, charging)) = level(i) else {
            before = None;
            continue;
        };
        let color = if charging { GREEN } else { t.accent };
        if let Some(from) = before {
            ui.p.line(from, (x, y), 2.4, color);
        }
        before = Some((x, y));
    }
}

/// Below the graph: when the screen was on, and when it charged.
fn marks(ui: &mut Ui, log: &Log, plot: Rect, (start, now): (f64, f64), place: impl Fn(f64) -> f32) {
    let t = ui.theme;
    let (sun, plug) = (mix(t.accent, t.ink, 0.12), GREEN);
    let bar = |ui: &mut Ui, from: f64, to: f64, row: f32, color| {
        if to > start {
            let (x, end) = (place(from), place(to));
            let r = Rect::new(
                x,
                plot.y + plot.h + 7.0 + row * 7.0,
                (end - x).max(1.5),
                4.5,
            );
            ui.p.shape(r, Look::paint(color, 2.2_f32.min(r.w / 2.0)));
        }
    };
    for span in &log.lit {
        bar(ui, span.from, span.to.unwrap_or(now), 0.0, sun);
    }
    for (i, point) in log.points.iter().enumerate() {
        if point.charge.is_some_and(|charge| charge.charging) {
            let end = log.points.get(i + 1).map_or(now, |next| next.at);
            bar(ui, point.at, end, 1.0, plug);
        }
    }
    let y = plot.y + plot.h + 60.0;
    let mut x = plot.x;
    for (color, text) in [(sun, "Screen on"), (plug, "Charging")] {
        ui.p.shape(Rect::new(x, y - 7.5, 12.0, 4.5), Look::paint(color, 2.2));
        ui.p.text(x + 18.0, y, text, 13.0, MEDIUM, t.soft, Align::Left);
        x += 18.0 + ui.p.width(text, 13.0, MEDIUM) + 20.0;
    }
}

/// Only what the phone really said.
fn facts(ui: &mut Ui) {
    ui.space(14.0);
    let now = ui.now();
    let log = &ui.system.battery;
    let cell = ui.system.cell;
    let unplugged = log.unplugged();
    let since = unplugged.or(log.start(now)).unwrap_or(now);
    let lit = battery::long(log.lit_since(since, now));
    let all = [
        ("Screen on", Some(lit)),
        (
            "Since unplugged",
            unplugged.map(|since| battery::long(now - since)),
        ),
        (
            "Voltage",
            cell.millivolts
                .map(|volts| format!("{:.2} V", f64::from(volts) / 1000.0)),
        ),
        (
            "Temperature",
            cell.celsius.map(|heat| format!("{heat:.0} °C")),
        ),
    ];
    let known: Vec<_> = (all.iter())
        .filter_map(|(name, value)| Some((name, value.as_ref()?)))
        .collect();
    ui.card_of(known.len() as f32 * 52.0);
    for (name, value) in known {
        ui.info(name, value);
    }
    ui.space(14.0);
}

fn saver(ui: &mut Ui) {
    let knows = ui.system.charge.is_some();
    ui.card_of(if knows { 72.0 + 100.0 } else { 72.0 });
    let on = ui.system.saver.on;
    let detail = match (on, ui.system.saver.own) {
        (true, true) => "Until it is on the charger",
        _ => "The battery lasts longer",
    };
    if ui.switch(id("saver"), "Battery saver", detail, on) {
        ui.system.saver.switch(!on);
    }
    if knows {
        let names = LEVELS.map(|level| level.0);
        let at = ui.system.saver.at;
        if let Some(i) = ui.choice(id("saver at"), "Begins by itself at", &names, at) {
            ui.system.saver.at = i;
            ui.system.saver.watch(ui.system.charge);
        }
    }
    ui.space(6.0);
    ui.note("60 Hz, no blur, a darker screen that goes off after 30 seconds, and fewer questions to Wi-Fi, the weather and the sensors. Your own choices come back when it ends.");
}
