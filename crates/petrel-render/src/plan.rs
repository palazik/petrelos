// SPDX-License-Identifier: GPL-3.0-or-later
//! Decides what the GPU has to do for a scene, before anything is recorded. It needs no GPU, so tests
//! can look at it.
//!
//! What a veil blurs is drawn a second time, but small: at half of the screen's width, or at a quarter
//! where the blur is strong. That is shrunk further, and mixed into one soft picture of exactly the
//! wanted level. The veil then needs one read of it for each pixel. While the blur is weak, the veil
//! lets the sharp picture through, which is drawn straight to the screen. Once it does not, the sharp
//! picture is not drawn at all. So the screen's full size is never drawn anywhere else first.

use std::ops::Range;

use crate::paper::Paper;
use crate::scene::{
    Behind, GLYPH, Hung, Item, KINDS, MEMBER, OF_PHOTO, OF_SHEET, OF_VEIL, PICTURE, SHADOW, Scene,
    VEIL,
};

/// The first shrunk level: half of the screen.
pub(crate) const HALF: u32 = 1;
/// The size of the soft pictures.
pub(crate) const QUARTER: u32 = 2;
/// From here on a picture is blurred so far that it can begin at a quarter of the size.
const FAR: f32 = 3.0;

/// The blur level that a veil shows. It begins at 2, and is let in slowly until the strength is 1.
fn level(strength: f32) -> f32 {
    1.0 + strength.max(1.0)
}

/// Pictures that begin at a quarter miss the blur of one step, which is the same for all levels. This
/// much more makes up for it, so that nobody sees the change from one to the other.
fn corrected(level: f32) -> f32 {
    let missing = |low: f32| 6.0 / (2.75 * 4_f32.powf(low));
    let low = level.floor();
    (level + missing(low)).min(low + 1.0 + missing(low + 1.0))
}

/// How one veil gets its picture.
#[derive(Clone, Debug, PartialEq)]
pub struct Soft {
    /// The items to draw small and at which level, unless the picture from before is still right.
    pub(crate) draw: Option<(Range<usize>, u32)>,
    /// The levels to make out of that: after the first, up to the second.
    pub(crate) shrink: (u32, u32),
    /// The level to mix for the veil, unless the one from before is still right.
    pub(crate) mix: Option<f32>,
}

/// What to do in a frame.
#[derive(Clone, Debug, Default, PartialEq)]
pub struct Plan {
    pub(crate) softs: [Option<Soft>; 2],
    /// The first item that is drawn on the screen. The ones before are hidden by a veil.
    pub(crate) first: usize,
}

impl Plan {
    /// How many passes there are besides the one that draws on the screen.
    pub fn blur_passes(&self) -> usize {
        let count = |soft: &Soft| {
            let shrinks = (soft.shrink.1 - soft.shrink.0) as usize;
            usize::from(soft.draw.is_some()) + shrinks + usize::from(soft.mix.is_some())
        };
        self.softs.iter().flatten().map(count).sum()
    }
}

/// What a veil's pictures were made from.
#[derive(Default)]
struct Made {
    from: usize,
    items: Vec<Item>,
    paper: Option<Paper>,
    /// How often the wallpaper had been painted.
    ground: u64,
    /// Its item looks the same while its pixels are still on their way.
    photo: Option<u64>,
    /// The same for places on the sheet.
    sheet: u64,
    hole: Option<[f32; 4]>,
    /// The level in the soft picture.
    mixed: Option<f32>,
}

/// Remembers what the small pictures show, so that they are only made again when it changes.
#[derive(Default)]
pub struct Planner {
    made: [Made; 2],
    /// The shrunk picture is shared. Whose it is, and its first and last level.
    small: Option<(usize, u32, u32)>,
    /// How often the wallpaper was painted.
    pub(crate) ground: u64,
}

impl Planner {
    pub fn plan(&mut self, scene: &Scene) -> Plan {
        let photo = scene.photo.as_ref().map(|photo| photo.id);
        self.plan_up_to(scene, photo, u32::MAX)
    }

    /// The same for a small window, which has no more levels than `most`, and with the photo that is
    /// on the GPU by now.
    pub(crate) fn plan_up_to(&mut self, scene: &Scene, photo: Option<u64>, most: u32) -> Plan {
        let covers = |veil: &Hung| veil.strength >= 1.0;
        let [apps, front] = &scene.veils;
        let apps_hides = apps.as_ref().filter(|veil| covers(veil));
        let front_hides = front.as_ref().filter(|veil| covers(veil));
        let mut plan = Plan {
            softs: [None, None],
            first: front_hides.or(apps_hides).map_or(0, |veil| veil.at),
        };
        for (which, veil) in scene.veils.iter().enumerate() {
            let Some(veil) = veil else {
                continue;
            };
            let shows = veil.strength > 0.0 || veil.shared;
            if !shows && veil.own.is_none() {
                continue;
            }
            // What the first veil hides need not be drawn behind the second one either.
            let from = match apps_hides {
                Some(apps) if which == Behind::Front as usize => apps.at,
                _ => 0,
            };
            let wanted = level(veil.strength);
            let low = veil.own.map_or(f32::MAX, |own| own.0);
            let low = if shows { low.min(wanted) } else { low };
            let first = if low >= FAR { QUARTER } else { HALF }.min(most);
            let mixed = if first == QUARTER {
                corrected(wanted)
            } else {
                wanted
            }
            .min(most as f32);
            let deep = if shows { mixed.ceil() } else { 0.0 };
            let deep = deep.max(veil.own.map_or(0.0, |own| own.1.ceil())) as u32;
            let deep = deep.min(most).max(first);

            // Apps cover a part of the wallpaper, but the blur beside them must not know that.
            let hole = scene.hole.filter(|_| which == Behind::Front as usize);
            let behind = &scene.items[from..veil.at];
            let made = &mut self.made[which];
            let same = made.from == from
                && made.paper == scene.paper
                && made.ground == self.ground
                && made.photo == photo
                && made.sheet == scene.sheet
                && made.hole == hole
                && bytemuck::cast_slice::<Item, u8>(&made.items)
                    == bytemuck::cast_slice::<Item, u8>(behind)
                // The second one shows the first one's picture.
                && (which == 0 || plan.softs[0].is_none());
            let mix = (shows && !(same && made.mixed == Some(mixed))).then_some(mixed);
            let there = self
                .small
                .filter(|small| same && small.0 == which && small.1 == first);
            let (draw, shrink) = match there {
                _ if mix.is_none() && veil.own.is_none() => (None, (deep, deep)),
                Some((_, _, last)) => (None, (last, last.max(deep))),
                None => (Some((from..veil.at, first)), (first, deep)),
            };
            if draw.is_none() && shrink.0 == shrink.1 && mix.is_none() {
                continue;
            }
            if !same {
                made.from = from;
                made.items.clear();
                made.items.extend_from_slice(behind);
                made.paper = scene.paper;
                made.ground = self.ground;
                made.photo = photo;
                made.sheet = scene.sheet;
                made.hole = hole;
                made.mixed = None;
            }
            made.mixed = mix.or(made.mixed);
            self.small = Some((which, first, shrink.1));
            plan.softs[which] = Some(Soft { draw, shrink, mix });
        }
        plan
    }
}

/// Where the pictures among some items are read from.
#[derive(Clone, Copy, Debug, PartialEq)]
pub(crate) enum Source {
    /// Everything else finds there what is behind it.
    Behind,
    Photo,
    Sheet,
}

impl Source {
    fn of(item: &Item) -> Self {
        match item.more[3] {
            _ if item.look[1] % KINDS != PICTURE => Self::Behind,
            OF_PHOTO => Self::Photo,
            OF_SHEET => Self::Sheet,
            _ => Self::Behind,
        }
    }
}

/// Items that are drawn in one go.
#[derive(Clone, Debug, PartialEq)]
pub(crate) struct Run {
    pub items: Range<usize>,
    /// It covers the whole screen except for a hole, and needs ten vertices.
    pub ring: bool,
    pub source: Source,
    /// It is the front veil or before it, and so reads what is behind that one.
    pub front: bool,
}

impl Scene {
    /// Splits a range of items where the way they are drawn changes.
    pub(crate) fn runs(&self, range: Range<usize>) -> impl Iterator<Item = Run> {
        let front = self.veils[1].map_or(usize::MAX, |veil| veil.at);
        let seen = |veil: Option<Hung>| veil.filter(|veil| veil.seen).map(|veil| veil.at);
        let rings = [self.ground, seen(self.veils[0]), seen(self.veils[1])];
        let source = |at: usize| Source::of(&self.items[at]);
        let mut at = range.start;
        std::iter::from_fn(move || {
            let start = at;
            if start >= range.end {
                return None;
            }
            let ring = rings.contains(&Some(start));
            let next = rings.into_iter().flatten().chain([front, range.end]);
            let end = next.filter(|&next| next > start).min().unwrap_or(range.end);
            let from = source(start);
            at = if ring {
                start + 1
            } else {
                let end = end.min(range.end);
                let other = (start + 1..end).find(|&at| source(at) != from);
                other.unwrap_or(end)
            };
            Some(Run {
                items: start..at,
                ring,
                source: from,
                front: start >= front,
            })
        })
    }
}

/// How much work a frame is, counted from its items. What is cut off at round corners and the empty
/// parts of letters count too, because the GPU looks at them.
#[derive(Clone, Copy, Debug, Default, PartialEq)]
pub struct Cost {
    pub passes: usize,
    /// Pixels that a shader ran for, in screens.
    pub shaded: f64,
    /// Reads from pictures, for each pixel of the screen.
    pub reads: f64,
}

impl Plan {
    pub fn cost(&self, scene: &Scene, (w, h): (u32, u32)) -> Cost {
        let screen = f64::from(w) * f64::from(h);
        let mut cost = Cost::default();
        let mut pass = |shaded: f64, reads: f64| {
            cost.passes += 1;
            cost.shaded += shaded / screen;
            cost.reads += reads / screen;
        };
        let glass = |level: f32| match level {
            level if level < 0.0 => 0.0,
            level if level >= OF_VEIL => 1.0,
            level if level.fract() < 0.004 => 4.0,
            _ => 8.0,
        };
        let items = |range: Range<usize>, small: u32, hole: Option<[f32; 4]>| {
            let (mut shaded, mut reads) = (0.0, 0.0);
            let pixel = f64::from(1_u32 << small);
            for run in scene.runs(range) {
                for item in &scene.items[run.items.clone()] {
                    let kind = item.look[1] % KINDS;
                    let hole = hole.filter(|_| !run.front);
                    let area = if run.ring {
                        let hole = hole.map_or(0.0, |r| (r[2] - r[0]) * (r[3] - r[1]));
                        screen - f64::from(hole)
                    } else if kind == MEMBER || item.look[3] <= 0.0 {
                        0.0
                    } else {
                        let room = if kind == SHADOW {
                            item.more[0] * 2.0
                        } else {
                            0.0
                        };
                        area(item, room, (w as f32, h as f32))
                    };
                    let each = match kind {
                        GLYPH if small > 0 => 4.0,
                        GLYPH | PICTURE => 1.0,
                        VEIL => f64::from(u8::from(item.more[0] > 0.0)),
                        _ => glass(item.look[2]),
                    };
                    shaded += area / (pixel * pixel);
                    reads += area * each / (pixel * pixel);
                }
            }
            (shaded, reads)
        };
        let size = |level: u32| f64::from(w >> level) * f64::from(h >> level);
        for (which, soft) in self.softs.iter().enumerate() {
            let Some(soft) = soft else {
                continue;
            };
            if let Some((range, small)) = &soft.draw {
                let (shaded, reads) =
                    items(range.clone(), *small, scene.hole.filter(|_| which == 1));
                pass(shaded, reads);
            }
            for level in soft.shrink.0 + 1..=soft.shrink.1 {
                pass(size(level), size(level) * 13.0);
            }
            if let Some(level) = soft.mix {
                pass(size(QUARTER), size(QUARTER) * glass(level));
            }
        }
        let (shaded, reads) = items(self.first..scene.items.len(), 0, scene.hole);
        pass(shaded, reads);
        cost
    }
}

fn area(item: &Item, room: f32, (w, h): (f32, f32)) -> f64 {
    let ([x, y, wide, tall], c) = (item.rect, item.clip);
    let across = (x + wide + room).min(c[2]).min(w) - (x - room).max(c[0]).max(0.0);
    let down = (y + tall + room).min(c[3]).min(h) - (y - room).max(c[1]).max(0.0);
    f64::from(across.max(0.0)) * f64::from(down.max(0.0))
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::scene::{Glass, Look, Rect, Veil, rgb};
    use crate::{Painter, Text};

    const SIZE: (u32, u32) = (1440, 3168);

    /// The wallpaper, something on it, a veil of some strength, and something in front.
    fn scene(text: &mut Text, strength: f32, x: f32, glass: Glass) -> Scene {
        let mut scene = Scene::default();
        let mut p = Painter::new(&mut scene, text, SIZE, 4.0, true);
        p.wallpaper(1.0, rgb(0, 0.0));
        p.shape(
            Rect::new(x, 200.0, 60.0, 60.0),
            Look::paint(rgb(0, 1.0), 9.0),
        );
        let tint = rgb(0, 0.0);
        p.veil(Behind::Front, Veil { strength, tint });
        p.shape(
            Rect::new(0.0, 0.0, 90.0, 90.0),
            Look::glass(tint, 9.0, glass),
        );
        scene
    }

    #[test]
    fn nothing_blurred_needs_no_pass() {
        let mut text = Text::new();
        let plan = Planner::default().plan(&scene(&mut text, 0.0, 0.0, Glass::None));
        assert_eq!((plan.blur_passes(), plan.first), (0, 0));
    }

    #[test]
    fn a_strong_veil_hides_the_sharp_picture() {
        let mut text = Text::new();
        for (strength, first, small) in [(0.5, 0, HALF), (1.0, 2, HALF), (2.5, 2, QUARTER)] {
            let scene = scene(&mut text, strength, 0.0, Glass::OfVeil);
            let plan = Planner::default().plan(&scene);
            assert_eq!(plan.first, first, "{strength}");
            let soft = plan.softs[1].clone().unwrap();
            assert_eq!(soft.draw, Some((0..2, small)), "{strength}");
            // No level is made that nobody reads.
            assert_eq!(soft.shrink.1, soft.mix.unwrap().ceil() as u32);
        }
    }

    #[test]
    fn what_stays_the_same_is_kept() {
        let mut text = Text::new();
        let mut planner = Planner::default();
        let mut passes = |strength, x, glass| {
            let scene = scene(&mut text, strength, x, glass);
            planner.plan(&scene).blur_passes()
        };
        assert!(passes(2.9, 0.0, Glass::OfVeil) > 3);
        assert_eq!(passes(2.9, 0.0, Glass::OfVeil), 0);
        // Another strength mixes other levels, and makes one more where it needs to.
        assert_eq!(passes(2.8, 0.0, Glass::OfVeil), 1);
        assert_eq!(passes(3.5, 0.0, Glass::OfVeil), 2);
        assert!(passes(3.5, 1.0, Glass::OfVeil) > 3, "something moved");
        // Glass of its own reads the levels, and not what was mixed.
        assert_eq!(passes(0.0, 1.0, Glass::Own(5.0)), 0);
        assert!(passes(0.0, 2.0, Glass::Own(5.0)) > 3);
        assert_eq!(passes(0.0, 2.0, Glass::Own(5.0)), 0);
    }

    #[test]
    fn levels_go_on_evenly() {
        let mut last = corrected(3.0);
        assert!(last > 3.0 && last < 3.05);
        for i in 1..=3000 {
            let now = corrected(3.0 + i as f32 * 0.001);
            assert!(
                now >= last - 1e-5 && now - last < 0.002,
                "{last}, then {now}"
            );
            last = now;
        }
    }

    #[test]
    fn every_item_is_drawn_once_and_in_order() {
        let mut text = Text::new();
        let mut scene = Scene::default();
        let mut p = Painter::new(&mut scene, &mut text, SIZE, 4.0, true);
        let some = |p: &mut Painter| {
            for x in 0..3 {
                let r = Rect::new(x as f32 * 50.0, 90.0, 40.0, 40.0);
                p.shape(r, Look::paint(rgb(0, 1.0), 4.0));
            }
        };
        let veil = Veil {
            strength: 2.0,
            tint: rgb(0, 0.2),
        };
        p.wallpaper(1.0, rgb(0, 0.0));
        some(&mut p);
        p.veil(Behind::Apps, veil);
        some(&mut p);
        p.veil(Behind::Front, veil);
        some(&mut p);
        let runs: Vec<Run> = scene.runs(0..scene.len()).collect();
        let run = |items, ring, front| Run {
            items,
            ring,
            source: Source::Behind,
            front,
        };
        assert_eq!(
            runs,
            [
                run(0..1, true, false),
                run(1..4, false, false),
                run(4..5, true, false),
                run(5..8, false, false),
                run(8..9, true, true),
                run(9..12, false, true),
            ]
        );
    }

    #[test]
    fn a_photo_counts_once_it_is_there() {
        use crate::scene::Photo;
        let mut text = Text::new();
        let photo = Photo::new((1, 1), vec![255; 4]).unwrap();
        let id = photo.id;
        let mut scene = Scene::default();
        let mut p = Painter::new(&mut scene, &mut text, SIZE, 4.0, true);
        p.wallpaper(1.0, rgb(0, 0.0));
        p.shape(Rect::new(9.0, 9.0, 9.0, 9.0), Look::paint(rgb(0, 1.0), 1.0));
        p.photo(Rect::new(0.0, 0.0, 90.0, 90.0), &photo);
        let tint = rgb(0, 0.0);
        p.shape(Rect::new(9.0, 9.0, 9.0, 9.0), Look::paint(rgb(0, 1.0), 1.0));
        let strength = 2.0;
        p.veil(Behind::Front, Veil { strength, tint });

        let photos: Vec<_> = scene.runs(0..scene.items.len()).map(|r| r.source).collect();
        let there = Source::Behind;
        assert_eq!(photos, [there, there, Source::Photo, there, there]);
        let mut planner = Planner::default();
        let mut passes = |photo| planner.plan_up_to(&scene, photo, 9).blur_passes();
        assert!(passes(None) > 0);
        assert_eq!(passes(None), 0, "nothing changed");
        assert!(passes(Some(id)) > 0, "its pixels have arrived");
        assert_eq!(passes(Some(id)), 0);
    }
}
