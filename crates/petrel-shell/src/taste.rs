// SPDX-License-Identifier: GPL-3.0-or-later
//! How somebody likes their phone to look. Everything here is a matter of taste: the phone works the
//! same with any of it.

use std::path::PathBuf;
use std::sync::Arc;

use petrel_render::{Color, Face, Photo, Tone, rgb};

use crate::HEAVY;
use crate::controls::{self, SLOTS};
use crate::keyboard::LAYOUTS;

/// How round an icon's tile is, as a part of its width.
pub(crate) const SHAPES: [(&str, f32); 4] = [
    ("Soft", 0.328),
    ("Round", 0.5),
    ("Square", 0.15),
    ("Pebble", 0.42),
];
/// How wide it is, in points.
pub(crate) const SIZES: [(&str, f32); 3] = [("Small", 56.0), ("Normal", 64.0), ("Large", 72.0)];
pub(crate) const PAINTS: [(&str, Paint); 3] = [
    ("Own", Paint::Own),
    ("One", Paint::One),
    ("Glass", Paint::Glass),
];
/// The time on the lock screen: its letters, and how large it is.
pub(crate) const CLOCKS: [(&str, Face, f32); 4] = [
    ("Wide", HEAVY, 1.0),
    ("Light", Face::new(250, 100), 1.0),
    ("Tall", Face::new(560, 64), 1.34),
    ("Heavy", Face::new(860, 112), 0.9),
];
/// What the screen makes of colours.
pub(crate) const TONES: [(&str, f32); 4] = [
    ("Natural", 1.0),
    ("Vivid", 1.28),
    ("Calm", 0.72),
    ("Grey", 0.0),
];

/// Where the colour of the tiles comes from.
#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub(crate) enum Paint {
    /// Each app has its own.
    Own,
    /// All have the one that stands out.
    One,
    /// The wallpaper shines through.
    Glass,
}

/// When something that is for the evening happens.
#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub(crate) enum When {
    Never,
    AtNight,
    Always,
}

pub(crate) const WHENS: [(&str, When); 3] = [
    ("Off", When::Never),
    ("At night", When::AtNight),
    ("Always", When::Always),
];

impl When {
    pub fn now(self, wall: Option<i64>) -> bool {
        match self {
            Self::Never => false,
            Self::AtNight => is_night(wall),
            Self::Always => true,
        }
    }
}

/// From eight in the evening to seven in the morning.
pub(crate) fn is_night(wall: Option<i64>) -> bool {
    wall.is_some_and(|wall| !(7..20).contains(&(wall.rem_euclid(86_400) / 3600)))
}

pub(crate) struct Taste {
    pub shape: usize,
    pub size: usize,
    pub paint: usize,
    /// Whether the names of apps are below their icons.
    pub names: bool,
    /// A colour of one's own instead of one of the six, from 0 to 1 around the circle.
    pub hue: Option<f32>,
    pub clock: usize,
    /// What is written on the lock screen.
    pub message: String,
    /// Whether the number is beside the battery.
    pub percent: bool,
    pub tone: usize,
    /// How much warmer the light is, from 0 to 1, and when.
    pub warmth: f32,
    pub warm: When,
    /// Dark at night, and light in the day.
    pub follows_night: bool,
    /// The wallpaper from a file.
    pub picture: Option<Arc<Photo>>,
    /// Where it is, as far as that is known.
    pub picture_path: Option<PathBuf>,
    /// What the tiles of the controls are.
    pub tiles: [usize; SLOTS],
    /// Which keyboards there are, and the one that is used.
    pub layouts: [bool; LAYOUTS.len()],
    pub layout: usize,
    /// Two spaces write a full stop.
    pub full_stop: bool,
    /// No notice comes in at the top.
    pub quiet: bool,
    /// Whether the lock screen shows them.
    pub tells_locked: bool,
}

impl Taste {
    pub fn new() -> Self {
        Self {
            shape: 0,
            size: 1,
            paint: 0,
            names: true,
            hue: None,
            clock: 0,
            message: String::new(),
            percent: true,
            tone: 0,
            warmth: 0.5,
            warm: When::Never,
            follows_night: false,
            picture: None,
            picture_path: None,
            tiles: controls::DEFAULT,
            layouts: std::array::from_fn(|i| i == 0),
            layout: 0,
            full_stop: true,
            quiet: false,
            tells_locked: true,
        }
    }

    /// The keyboard after this one, if there are several.
    pub fn next_layout(&self) -> Option<usize> {
        let count = LAYOUTS.len();
        let others = (1..count).map(|by| (self.layout + by) % count);
        others.into_iter().find(|&i| self.layouts[i])
    }

    /// Adds a keyboard or takes it away. One always stays.
    pub fn switch_layout(&mut self, i: usize) {
        self.layouts[i] = !self.layouts[i];
        if self.layouts == [false; LAYOUTS.len()] {
            self.layouts[i] = true;
        }
        if self.layouts[i] {
            self.layout = i;
        } else if self.layout == i {
            self.layout = self.next_layout().unwrap_or(0);
        }
    }

    pub fn tile(&self) -> f32 {
        SIZES[self.size].1
    }

    /// The radius of a tile of this width.
    pub fn radius(&self, wide: f32) -> f32 {
        wide * SHAPES[self.shape].1
    }

    pub fn paint(&self) -> Paint {
        PAINTS[self.paint].1
    }

    /// What the screen shall do to colours. `warm` is how far the warm light has come.
    pub fn tone(&self, warm: f32) -> Option<Tone> {
        let much = TONES[self.tone].1;
        (much != 1.0 || warm > 0.0).then(|| {
            // About 6500 K down to 2400 K.
            let light = [1.0, 1.0 - 0.36 * warm, 1.0 - 0.76 * warm];
            Tone::colourful(much).times(light)
        })
    }
}

/// A colour from the circle, dark enough for white writing and as strong as the six others.
pub(crate) fn hued(hue: f32) -> Color {
    let (s, v) = (0.62, 0.66);
    let channel = |n: f32| {
        let k = (n + hue.rem_euclid(1.0) * 6.0) % 6.0;
        v - v * s * k.min(4.0 - k).clamp(0.0, 1.0)
    };
    let [r, g, b] = [channel(5.0), channel(3.0), channel(1.0)];
    // Yellow and green look brighter than they are.
    let seen = 0.299 * r + 0.587 * g + 0.114 * b;
    let by = (0.46 / seen).min(1.0);
    [r * by, g * by, b * by, 1.0]
}

/// A made-up photo with squares, for pictures: nothing may be squeezed or cut off at one side only.
pub(crate) fn example() -> Option<Arc<Photo>> {
    let (w, h) = (1200_u32, 900_u32);
    let pixel = |i: u32| {
        let (x, y) = (i % w, i / w);
        let light = if (x / 100 + y / 100) % 2 == 0 {
            200
        } else {
            120
        };
        let middle = x.abs_diff(w / 2) < 20;
        [
            if middle { 255 } else { light },
            light,
            (x * 255 / w) as u8,
            0,
        ]
    };
    Photo::new((w, h), (0..w * h).flat_map(pixel).collect()).map(Arc::new)
}

/// The glass that tiles are made of.
pub(crate) const GLASS: Color = rgb(0x0B2C38, 0.46);

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn night_is_from_eight_to_seven() {
        let at = |hour: i64| is_night(Some(1_798_675_200 + hour * 3600));
        assert!(at(0) && at(6) && at(20) && at(23));
        assert!(!at(7) && !at(13) && !at(19));
        assert!(!is_night(None));
    }

    #[test]
    fn white_can_be_read_on_every_hue() {
        for i in 0..100 {
            let [r, g, b, _] = hued(i as f32 / 100.0);
            let linear = |v: f32| v.powf(2.2);
            let light = 0.2126 * linear(r) + 0.7152 * linear(g) + 0.0722 * linear(b);
            let contrast = 1.05 / (light + 0.05);
            assert!(contrast > 3.0, "{i}: {contrast}");
        }
    }

    #[test]
    fn plain_colours_cost_nothing() {
        let mut taste = Taste::new();
        assert_eq!(taste.tone(0.0), None);
        taste.tone = 3;
        let Tone(grey) = taste.tone(0.0).unwrap();
        assert!(grey[0] == grey[1] && grey[1] == grey[2]);
        // White stays white.
        for row in Taste::new().tone(0.0).unwrap_or(Tone::colourful(1.3)).0 {
            assert!((row.iter().sum::<f32>() - 1.0).abs() < 1e-5);
        }
    }
}
