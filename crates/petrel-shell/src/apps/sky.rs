// SPDX-License-Identifier: GPL-3.0-or-later
//! Draws the sky of a weather report: small in a list, and large on a card with its light.

use petrel_render::{Color, Icon, Look, Painter, Rect, mix, rgb};

use crate::{FOAM, faded};

#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub(super) enum Kind {
    Clear,
    /// Sun and clouds.
    Mixed,
    Clouds,
    Fog,
    Rain,
    Snow,
    Thunder,
}

/// What a code of the World Meteorological Organization means.
pub(super) fn meaning(code: u8) -> (&'static str, Kind) {
    match code {
        0 => ("Clear sky", Kind::Clear),
        1 => ("Mostly clear", Kind::Clear),
        2 => ("Partly cloudy", Kind::Mixed),
        3 => ("Overcast", Kind::Clouds),
        45 => ("Fog", Kind::Fog),
        48 => ("Freezing fog", Kind::Fog),
        51 => ("Light drizzle", Kind::Rain),
        53 => ("Drizzle", Kind::Rain),
        55 => ("Heavy drizzle", Kind::Rain),
        56 | 57 => ("Freezing drizzle", Kind::Rain),
        61 => ("Light rain", Kind::Rain),
        63 => ("Rain", Kind::Rain),
        65 => ("Heavy rain", Kind::Rain),
        66 | 67 => ("Freezing rain", Kind::Rain),
        71 => ("Light snow", Kind::Snow),
        73 => ("Snow", Kind::Snow),
        75 => ("Heavy snow", Kind::Snow),
        77 => ("Snow grains", Kind::Snow),
        80 => ("Light showers", Kind::Rain),
        81 => ("Showers", Kind::Rain),
        82 => ("Heavy showers", Kind::Rain),
        85 => ("Snow showers", Kind::Snow),
        86 => ("Heavy snow showers", Kind::Snow),
        95 => ("Thunderstorm", Kind::Thunder),
        96 | 99 => ("Thunderstorm with hail", Kind::Thunder),
        _ => ("No word for this sky", Kind::Clouds),
    }
}

const MOON: Icon = Icon {
    line: "",
    solid: "M20 14.700A8.300 8.300 0 0 1 9.300 4a8.300 8.300 0 1 0 10.700 10.700z",
};
const BOLT: Icon = Icon {
    line: "",
    solid: "M13.500 3L6.500 13h4.300L9.500 21l8-11h-4.600z",
};
const SUN: u32 = 0xFFC95C;

/// The air above, and the light in it.
fn colors(kind: Kind, day: bool) -> (Color, Color) {
    let (air, light) = match (kind, day) {
        (Kind::Clear, true) => (0x175C88, 0x4A9FC4),
        (Kind::Clear, false) => (0x0A1830, 0x2A4775),
        (Kind::Mixed, true) => (0x24617F, 0x5F9CB5),
        (Kind::Mixed, false) => (0x101F33, 0x35506F),
        (Kind::Clouds, true) => (0x3F5866, 0x6E8793),
        (Kind::Clouds, false) => (0x16232D, 0x3A4D5B),
        (Kind::Fog, true) => (0x4F6068, 0x7C8D92),
        (Kind::Fog, false) => (0x1E292F, 0x46545A),
        (Kind::Rain, true) => (0x284757, 0x5D8294),
        (Kind::Rain, false) => (0x132A37, 0x35536A),
        (Kind::Snow, true) => (0x46637A, 0x7C99AD),
        (Kind::Snow, false) => (0x1A2A3B, 0x49627A),
        (Kind::Thunder, true) => (0x2B2F4B, 0x5F6490),
        (Kind::Thunder, false) => (0x14162A, 0x3C3F66),
    };
    (rgb(air, 1.0), rgb(light, 1.0))
}

/// A card made of sky. The light comes from `at`.
pub(super) fn card(p: &mut Painter, r: Rect, radius: f32, kind: Kind, day: bool, at: (f32, f32)) {
    let (air, light) = colors(kind, day);
    p.shape(r, Look::paint(air, radius));
    // The blur of a round thing, seen only on the card.
    let half = r.w * 0.26;
    let glow = Rect::new(at.0 - half, at.1 - half, half * 2.0, half * 2.0);
    let before = p.enter_round(r, radius);
    p.shadow(glow, half, r.w * 0.24, light);
    p.leave(before);
}

/// The sign of a sky around a point. `cloud` is the colour of clouds, which has to be seen on what is
/// behind them.
pub(super) fn sign(
    p: &mut Painter,
    (x, y): (f32, f32),
    size: f32,
    kind: Kind,
    day: bool,
    cloud: Color,
) {
    let at = |dx: f32, dy: f32| (x + dx * size, y + dy * size);
    match kind {
        Kind::Clear => body(p, at(0.0, 0.0), size * 0.6, day),
        Kind::Mixed => {
            body(p, at(0.16, -0.14), size * 0.46, day);
            puff(p, at(-0.04, 0.14), size * 0.78, cloud);
        }
        Kind::Clouds => {
            let far = mix(cloud, rgb(0x62798A, 1.0), 0.45);
            puff(p, at(0.14, -0.10), size * 0.60, far);
            puff(p, at(-0.05, 0.10), size * 0.82, cloud);
        }
        Kind::Fog => {
            for (i, (left, wide)) in [(-0.30, 0.56), (-0.40, 0.72), (-0.24, 0.62), (-0.34, 0.44)]
                .into_iter()
                .enumerate()
            {
                let (x, y) = at(left, -0.27 + 0.17 * i as f32);
                let bar = Rect::new(x, y, wide * size, size * 0.085);
                let color = faded(cloud, 1.0 - 0.14 * i as f32);
                p.shape(bar, Look::paint(color, bar.h / 2.0));
            }
        }
        Kind::Rain => {
            puff(p, at(0.0, -0.11), size * 0.82, cloud);
            for i in 0..3 {
                let from = at(-0.16 + 0.19 * i as f32, 0.20 + 0.04 * (i % 2) as f32);
                let to = (from.0 - size * 0.05, from.1 + size * 0.15);
                p.line(from, to, size * 0.055, rgb(0x4FA8D8, 1.0));
            }
        }
        Kind::Snow => {
            puff(p, at(0.0, -0.11), size * 0.82, cloud);
            for (dx, dy) in [(-0.20, 0.24), (0.0, 0.33), (0.20, 0.24)] {
                let (x, y) = at(dx, dy);
                let r = size * 0.05;
                let flake = Rect::new(x - r, y - r, r * 2.0, r * 2.0);
                p.shape(flake, Look::paint(rgb(0x8CC4E4, 1.0), r));
            }
        }
        Kind::Thunder => {
            puff(p, at(0.0, -0.11), size * 0.82, cloud);
            let (x, y) = at(0.0, 0.24);
            p.icon(x, y, BOLT, size * 0.44, rgb(SUN, 1.0));
        }
    }
}

/// The sun or the moon.
fn body(p: &mut Painter, (x, y): (f32, f32), size: f32, day: bool) {
    if !day {
        // On a light card it has to be darker than the card.
        p.icon(x, y, MOON, size * 1.25, rgb(0xC9CFF0, 1.0));
        return;
    }
    let disc = Rect::new(x - size / 2.0, y - size / 2.0, size, size);
    if size > 30.0 {
        p.shadow_around(disc, size / 2.0, size * 0.5, rgb(0xFFDF9A, 0.55));
    }
    p.shape(disc, Look::paint(rgb(SUN, 1.0), size / 2.0));
}

/// A cloud, as wide as `size`. Nothing may be seen through it, or its parts would show.
fn puff(p: &mut Painter, (x, y): (f32, f32), size: f32, color: Color) {
    for (dx, dy, r) in [(-0.10, -0.08, 0.23), (0.17, -0.02, 0.17)] {
        let (r, x, y) = (r * size, x + dx * size, y + dy * size);
        let round = Rect::new(x - r, y - r, r * 2.0, r * 2.0);
        p.shape(round, Look::paint(color, r));
    }
    let base = Rect::new(x - size * 0.46, y - size * 0.06, size * 0.92, size * 0.26);
    p.shape(base, Look::paint(color, base.h / 2.0));
}

/// Clouds on a card of sky.
/// Draws it small on the wallpaper.
pub(crate) fn small(p: &mut Painter, at: (f32, f32), size: f32, code: u8, day: bool, seen: f32) {
    let kind = meaning(code).1;
    p.group((0.0, 0.0), 1.0, (0.0, 0.0), seen, |p| {
        sign(p, at, size, kind, day, white(kind));
    });
}

pub(super) fn white(kind: Kind) -> Color {
    match kind {
        Kind::Rain | Kind::Thunder => rgb(0xC9D6DD, 1.0),
        _ => FOAM,
    }
}

/// Clouds on a card of paper.
pub(super) fn grey(dark: f32) -> Color {
    mix(rgb(0x9CB0BA, 1.0), rgb(0xA9BBC4, 1.0), dark)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn every_code_has_words() {
        for code in 0..=255 {
            let (words, kind) = meaning(code);
            assert!(!words.is_empty());
            assert_ne!(colors(kind, true), colors(kind, false));
        }
        assert_eq!(meaning(95), ("Thunderstorm", Kind::Thunder));
    }
}
