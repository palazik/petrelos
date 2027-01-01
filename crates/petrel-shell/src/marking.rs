// SPDX-License-Identifier: GPL-3.0-or-later
//! Selecting text and copying it, the same everywhere. Whoever draws a text says where its selection
//! is. What belongs to it is drawn here, in front of the app: two handles, a bar with what can be done,
//! and a lens that shows what is under the finger.

use petrel_render::{Align, Color, Look, Painter, Rect, mix, rgb};

use crate::ui::{Feel, Id, Key, Kind, Sample, Ui, id, nth};
use crate::writing::{End, Writing, word};
use crate::{FOAM, MEDIUM, Phase, REGULAR, WIDTH, faded, lerp};

/// The bar and the lens stay below the clock.
const HIGHEST: f32 = 54.0;
const BAR: f32 = 46.0;
const LENS: (f32, f32) = (150.0, 46.0);
/// How much larger the letters in the lens are.
const LARGER: f32 = 1.3;
const HANDLE: f32 = 9.0;

/// A text in which places can be found.
pub(crate) trait Text {
    type Place: Copy + Ord;
    /// It can only be read, so no keyboard comes up for it.
    const READS: bool = false;

    /// The place between two letters that is closest to a point.
    fn nearest(&mut self, p: &mut Painter, x: f32, y: f32) -> Self::Place;
    fn word(&self, at: Self::Place) -> (Self::Place, Self::Place);
    /// The cursor, and where the selection began.
    fn ends(&self) -> (Self::Place, Option<Self::Place>);
    fn set(&mut self, cursor: Self::Place, anchor: Option<Self::Place>);
}

/// Where a selection is, in points of the whole screen.
struct Mark {
    frame: u64,
    cursor: Spot,
    anchor: Option<Spot>,
    /// What can be seen of the text: top and bottom.
    seen: (f32, f32),
    /// A finger is on the text, and it selects.
    touched: bool,
    grows: bool,
    about: About,
    lens: Option<Lens>,
}

#[derive(Clone, Copy)]
struct Spot {
    x: f32,
    top: f32,
    tall: f32,
}

/// What matters for the bar.
#[derive(Clone, Copy, Default)]
pub(crate) struct About {
    /// It is never copied.
    pub secret: bool,
    pub reads: bool,
    /// Nothing is written.
    pub empty: bool,
    /// All of it is selected.
    pub all: bool,
}

/// The line that an end of the selection is in.
pub(crate) struct Lens {
    pub text: String,
    pub size: f32,
    /// How far from its beginning that end is, and what is selected in it.
    pub at: f32,
    pub light: (f32, f32),
}

/// An end in the hand of a finger.
#[derive(Clone, Copy)]
struct Held {
    end: End,
    /// How far the finger is from it, and where the finger is.
    by: (f32, f32),
    at: (f32, f32),
}

/// What `Memory` knows about selected text.
#[derive(Default)]
pub(crate) struct Marking {
    /// What was copied last. It is only in memory, and never written anywhere.
    pub clip: String,
    /// The bar is there although nothing is selected.
    offers: bool,
    mark: Option<Mark>,
    held: Option<Held>,
    /// Where that end shall go, for whoever has the text.
    pull: Option<(End, f32, f32)>,
    /// What was chosen for a text that can only be read.
    order: Option<Key>,
    bar: Rect,
    items: Vec<(Key, &'static str)>,
}

impl Marking {
    pub fn order(&mut self) -> Option<Key> {
        self.order.take()
    }

    /// What is pressed next belongs to another text.
    pub fn rest(&mut self) {
        (self.offers, self.pull) = (false, None);
    }

    /// Where the bar is.
    #[cfg(test)]
    pub fn place(&self) -> Rect {
        self.bar
    }

    /// The end that a finger holds.
    pub fn held(&self) -> Option<End> {
        self.held.map(|held| held.end)
    }
}

/// What was done with a text since the last frame.
#[derive(Clone, Copy, Default)]
pub(crate) struct Wrote {
    pub changed: bool,
    /// The cursor is to be brought into view.
    pub moved: bool,
    pub enter: bool,
}

/// What a text takes.
#[derive(Clone, Copy)]
pub(crate) struct Paper {
    /// In bytes.
    pub most: usize,
    /// It has more than one line.
    pub lines: bool,
    /// It is never copied.
    pub secret: bool,
}

impl Paper {
    pub const fn line(most: usize) -> Self {
        Self {
            most,
            lines: false,
            secret: false,
        }
    }
}

/// What was copied, as a text takes it.
pub(crate) fn tidy(clip: &str, lines: bool) -> String {
    let clip = clip.replace("\r\n", "\n");
    let clip = clip.trim_end_matches('\n');
    let kept = clip.chars().filter_map(|c| match c {
        '\n' | '\t' if lines => Some(c),
        '\n' | '\t' => Some(' '),
        c if c.is_control() => None,
        c => Some(c),
    });
    kept.collect()
}

impl Ui<'_, '_> {
    /// Writes what was typed since the last frame into a text. An app asks in every frame.
    pub fn write(&mut self, id: Id, writing: &mut Writing, paper: Paper) -> Wrote {
        let mut done = Wrote::default();
        for key in self.typed(id) {
            self.memory.marking.offers = key == Key::All;
            done.moved |= !matches!(key, Key::Copy | Key::All);
            let long = writing.text.len();
            let room = (paper.most + writing.selected().len()).saturating_sub(long);
            let fits = match key {
                Key::Enter if !paper.lines => {
                    done.enter = true;
                    true
                }
                Key::Char(c) if c.len_utf8() > room => false,
                Key::Enter if room == 0 => false,
                Key::Copy | Key::Cut if writing.selection().is_none() => true,
                Key::Copy | Key::Cut if paper.secret => false,
                Key::Copy => {
                    writing.selected().clone_into(&mut self.memory.marking.clip);
                    true
                }
                Key::Cut => {
                    writing.selected().clone_into(&mut self.memory.marking.clip);
                    writing.put("");
                    done.changed = true;
                    true
                }
                Key::Paste => {
                    let clip = tidy(&self.memory.marking.clip, paper.lines);
                    let fits = clip.len() <= room;
                    if fits && !clip.is_empty() {
                        writing.put(&clip);
                        done.changed = true;
                    }
                    fits
                }
                key => {
                    done.changed |= match key {
                        Key::Undo => writing.can_undo(),
                        Key::Redo => writing.can_redo(),
                        Key::Char(_) | Key::Enter => true,
                        _ => false,
                    };
                    writing.press(key);
                    true
                }
            };
            done.changed |= writing.text.len() != long;
            if !fits {
                self.feel(Feel::Heavy);
            }
        }
        done
    }

    /// Lets a finger place the cursor with a tap, and select a word by holding it. True if an end of the
    /// selection moved, so that it has to be brought into view.
    pub fn touch_text<T: Text>(
        &mut self,
        id: Id,
        area: Rect,
        text: &mut T,
        held: &mut Option<(T::Place, T::Place)>,
    ) -> bool {
        self.hot(id, area, Kind::Long);
        let reads = T::READS && self.memory.focus.is_none();
        let was = self.focused(id) || reads && text.ends().1.is_some();
        let mut moved = false;
        if let Some((x, y)) = self.tapped(id) {
            let at = text.nearest(self.p, x, y);
            let same = was && text.ends() == (at, None);
            let marking = &mut self.memory.marking;
            marking.offers = same && !marking.offers;
            text.set(at, None);
            if !T::READS {
                self.focus(id);
            }
        }
        for Sample { phase, x, y, .. } in self.samples(id) {
            let at = text.nearest(self.p, x, y);
            match phase {
                Phase::Down => {
                    let (from, to) = text.word(at);
                    *held = Some((from, to));
                    text.set(to, Some(from).filter(|&from| from != to));
                    if !T::READS {
                        self.focus(id);
                    }
                    self.memory.marking.offers = true;
                }
                Phase::Move => {
                    let Some((from, to)) = *held else {
                        continue;
                    };
                    // The word that was held stays selected.
                    let (cursor, anchor) = if at < from {
                        (at, to)
                    } else {
                        (at.max(to), from)
                    };
                    if text.ends() != (cursor, Some(anchor)) && cursor != anchor {
                        text.set(cursor, Some(anchor));
                        self.feel(Feel::Tick);
                        moved = true;
                    }
                }
                Phase::Up | Phase::Cancel => *held = None,
            }
        }
        if was && let Some((end, x, y)) = self.memory.marking.pull.take() {
            let (x, y) = self.p.local((x, y));
            let at = text.nearest(self.p, x, y);
            let (cursor, anchor) = text.ends();
            let next = match (end, anchor) {
                (End::Cursor, None) => (at, None),
                (End::Cursor, Some(anchor)) if at != anchor => (at, Some(anchor)),
                (End::Anchor, Some(_)) if at != cursor => (cursor, Some(at)),
                _ => (cursor, anchor),
            };
            if next != (cursor, anchor) {
                text.set(next.0, next.1);
                self.feel(Feel::Tick);
                moved = true;
            }
        }
        moved
    }

    /// Says where the selection of a text is, or its cursor: the left edge of each and the top of its
    /// line. `tall` is how tall a line is, and `area` is where the text can be seen.
    pub fn mark_text(
        &mut self,
        id: Id,
        area: Rect,
        (cursor, anchor, tall): ((f32, f32), Option<(f32, f32)>, f32),
        about: About,
        lens: impl FnOnce(&mut Self, End) -> Lens,
    ) {
        let (zero, one) = (self.p.local((0.0, 0.0)), self.p.local((1.0, 0.0)));
        let scale = one.0 - zero.0;
        let spot = |(x, y): (f32, f32)| Spot {
            x: (x - zero.0) / scale,
            top: (y - zero.1) / scale,
            tall: tall / scale,
        };
        let (cursor, anchor) = (spot(cursor), anchor.map(spot));
        let grows = self.drags(id);
        let end = (self.memory.marking.held()).or_else(|| grows.then_some(End::Cursor));
        let [_, top, _, bottom] = self.p.seen(area);
        let lens = end.map(|end| lens(self, end));
        self.memory.marking.mark = Some(Mark {
            frame: self.frame(),
            cursor,
            anchor,
            seen: (top, bottom),
            touched: self.held(id),
            grows,
            about,
            lens,
        });
    }

    /// The colour behind what is selected.
    pub fn mark_color(&self) -> Color {
        faded(self.theme.accent, lerp(0.24, 0.42, self.theme.dark))
    }
}

/// Draws the handles, the bar and the lens. It comes after the app and before the keyboard.
pub(crate) fn show(ui: &mut Ui) {
    let frame = ui.frame();
    let mark = ui.memory.marking.mark.take();
    let mark = mark.filter(|mark| mark.frame == frame);
    if mark.is_none() {
        (ui.memory.marking.held, ui.memory.marking.pull) = (None, None);
    }
    let end = ui.bottom();
    if let Some(mark) = &mark {
        handles(ui, mark, end);
    }
    lens(ui, mark.as_ref());
    bar(ui, mark.as_ref(), end);
}

fn local(ui: &Ui, spot: Spot) -> Spot {
    let (x, top) = ui.p.local((spot.x, spot.top));
    let (_, bottom) = ui.p.local((spot.x, spot.top + spot.tall));
    Spot {
        x,
        top,
        tall: bottom - top,
    }
}

fn handles(ui: &mut Ui, mark: &Mark, bottom: f32) {
    const ENDS: [(End, Id); 2] = [
        (End::Cursor, id("handle of the cursor")),
        (End::Anchor, id("handle of the anchor")),
    ];
    let seen = (ui.p.local((0.0, mark.seen.0)).1, {
        ui.p.local((0.0, mark.seen.1)).1.min(bottom)
    });
    let accent = ui.theme.accent;
    let alone = mark.anchor.is_none();
    for (end, key) in ENDS {
        let (own, other) = match (end, mark.anchor) {
            (End::Cursor, other) => (mark.cursor, other),
            (End::Anchor, Some(anchor)) => (anchor, Some(mark.cursor)),
            _ => continue,
        };
        let holds = ui.memory.marking.held() == Some(end);
        // Without a selection there is one only while the bar is there, too.
        if alone && !(ui.memory.marking.offers || holds) || mark.about.empty {
            continue;
        }
        let first = other.is_some_and(|other| (own.top, own.x) < (other.top, other.x));
        let spot = local(ui, own);
        let low = spot.top + spot.tall;
        let inside = low > seen.0 + 6.0 && spot.top < seen.1 - 6.0;
        if !inside && !holds {
            continue;
        }
        let side = match (alone, first) {
            (true, _) => 0.0,
            (_, true) => -1.0,
            _ => 1.0,
        };
        // They grow apart to both sides, so that each can be held even around one letter.
        let (x, y) = (
            spot.x + side * HANDLE,
            low + HANDLE + if alone { 3.0 } else { 0.0 },
        );
        let place = Rect::new(x - 22.0 + side * 12.0, y - 20.0, 44.0, 46.0);
        for s in ui.drag(key, place) {
            let marking = &mut ui.memory.marking;
            match s.phase {
                Phase::Down => {
                    let by = (spot.x - s.x, spot.top + spot.tall / 2.0 - s.y);
                    marking.held = Some(Held {
                        end,
                        by,
                        at: (s.x, s.y),
                    });
                }
                Phase::Move => {
                    if let Some(held) = &mut marking.held {
                        held.at = (s.x, s.y);
                    }
                }
                Phase::Up | Phase::Cancel => marking.held = None,
            }
        }
        let size = ui.pressed(key);
        let come = ui.from(nth(key, 1), 0.0, 1.0, 0.2, 0.8).max(0.0);
        ui.group((0.0, 0.0), come, (spot.x, low), come.min(1.0), |ui| {
            let round = HANDLE * (1.0 + size * 0.2);
            let (x, y) = (
                spot.x + side * round,
                low + round + if alone { 3.0 } else { 0.0 },
            );
            let circle = Rect::new(x - round, y - round, round * 2.0, round * 2.0);
            ui.p.shape(circle, Look::paint(accent, round));
            if !alone {
                // Its corner points at the letter.
                let corner = Rect::new(x - round * f32::from(u8::from(!first)), low, round, round);
                ui.p.shape(corner, Look::paint(accent, 1.5));
                let line = Rect::new(spot.x - 1.0, spot.top, 2.0, spot.tall + 1.0);
                ui.p.shape(line, Look::paint(accent, 1.0));
            }
        });
    }
    // The text may scroll under a finger that rests, so the end follows in every frame.
    if let Some(Held { end, by, at }) = ui.memory.marking.held {
        let (x, y) = (at.0 + by.0, at.1 + by.1);
        let (zero, one) = (ui.p.local((0.0, 0.0)), ui.p.local((1.0, 0.0)));
        let scale = one.0 - zero.0;
        let place = ((x - zero.0) / scale, (y - zero.1) / scale);
        ui.memory.marking.pull = Some((end, place.0, place.1));
    }
}

/// The line under the finger, larger and above it.
fn lens(ui: &mut Ui, mark: Option<&Mark>) {
    let Some((mark, lens)) = mark.and_then(|mark| {
        Some((
            mark,
            mark.lens.as_ref().filter(|lens| !lens.text.is_empty())?,
        ))
    }) else {
        return;
    };
    let holds_anchor = ui.memory.marking.held() == Some(End::Anchor);
    let own = mark.anchor.filter(|_| holds_anchor).unwrap_or(mark.cursor);
    let spot = local(ui, own);
    let y = spot.top - 16.0 - LENS.1;
    if y < HIGHEST {
        return; // it would lie on what it shows
    }
    let t = ui.theme;
    let key = id("lens");
    let come = ui.from(key, 0.0, 1.0, 0.18, 0.86);
    let x = ui.to(nth(key, 1), spot.x, 0.05, 1.0);
    let y = ui.to(nth(key, 2), y, 0.12, 1.0);
    let x = x.clamp(LENS.0 / 2.0 + 8.0, WIDTH - LENS.0 / 2.0 - 8.0);
    let r = Rect::new(x - LENS.0 / 2.0, y, LENS.0, LENS.1);
    let size = lerp(0.6, 1.0, come);
    ui.group(
        (0.0, 0.0),
        size,
        (x, y + LENS.1),
        come.clamp(0.0, 1.0),
        |ui| {
            ui.p.shadow(r, LENS.1 / 2.0, 14.0, rgb(0x04121A, 0.28));
            ui.p.shape(
                r,
                Look::paint(mix(t.card, t.ink, 0.06 * t.dark), LENS.1 / 2.0),
            );
            // Its round ends stay free.
            let inner = Rect::new(r.x + 9.0, r.y, r.w - 18.0, r.h);
            ui.clipped(inner, |ui| {
                let (from, middle) = (x - lens.at * LARGER, y + LENS.1 / 2.0);
                let light = (lens.light.0 * LARGER, lens.light.1 * LARGER);
                if light.1 > light.0 {
                    let r = Rect::new(from + light.0, middle - 15.0, light.1 - light.0, 30.0);
                    ui.p.shape(r, Look::paint(ui.mark_color(), 0.0));
                }
                let base = middle + lens.size * LARGER * 0.34;
                let size = lens.size * LARGER;
                ui.p.text(from, base, &lens.text, size, REGULAR, t.ink, Align::Left);
                let line = Rect::new(x - 1.1, middle - 15.0, 2.2, 30.0);
                ui.p.shape(line, Look::paint(t.accent, 1.1));
            });
        },
    );
}

/// What can be done with it. Never under the finger, the keyboard or the clock.
fn bar(ui: &mut Ui, mark: Option<&Mark>, bottom: f32) {
    const SIZE: f32 = 15.5;
    let key = id("bar for text");
    let marking = &ui.memory.marking;
    let asks = |mark: &&Mark| {
        let has = mark.anchor.is_some() || marking.offers;
        has && marking.held.is_none() && !mark.touched && !mark.grows
    };
    let mark = mark.filter(asks);
    let mark = mark.filter(|_| !ui.memory.scrolls());
    if let Some(mark) = mark {
        let (marking, about) = (&mut ui.memory.marking, mark.about);
        let some = mark.anchor.is_some();
        let writes = !about.reads;
        let can = [
            (Key::Cut, "Cut", some && writes && !about.secret),
            (Key::Copy, "Copy", some && !about.secret),
            (Key::Paste, "Paste", writes && !marking.clip.is_empty()),
            (Key::All, "All", !about.all && !about.empty),
        ];
        let can = can.into_iter().filter(|item| item.2);
        marking.items = can.map(|(key, label, _)| (key, label)).collect();
    }
    let items = ui.memory.marking.items.clone();
    let wants = mark.filter(|_| !items.is_empty());
    let come = ui.to(key, f32::from(u8::from(wants.is_some())), 0.2, 0.9);
    if come < 0.01 {
        return;
    }
    let wides: Vec<f32> = (items.iter())
        .map(|(_, label)| ui.p.width(label, SIZE, MEDIUM) + 30.0)
        .collect();
    if let Some(mark) = wants {
        let seen = (ui.p.local((0.0, mark.seen.0)).1, {
            ui.p.local((0.0, mark.seen.1)).1.min(bottom)
        });
        let (a, b) = (mark.cursor, mark.anchor.unwrap_or(mark.cursor));
        let (a, b) = (local(ui, a), local(ui, b));
        let (first, last) = if (a.top, a.x) < (b.top, b.x) {
            (a, b)
        } else {
            (b, a)
        };
        let wide = wides.iter().sum::<f32>() + 8.0;
        let x = if first.top == last.top {
            (first.x + last.x) / 2.0
        } else {
            WIDTH / 2.0
        };
        let x = (x - wide / 2.0).clamp(8.0, WIDTH - 8.0 - wide);
        let lowest = bottom - BAR - 8.0;
        let above = first.top - BAR - 12.0;
        let below = last.top + last.tall + HANDLE * 2.0 + 12.0;
        let y = if above >= HIGHEST && first.top < seen.1 {
            above.max(HIGHEST)
        } else if below <= lowest && last.top + last.tall > seen.0 {
            below.max(HIGHEST)
        } else {
            ((seen.0 + seen.1 - BAR) / 2.0).clamp(HIGHEST, lowest.max(HIGHEST))
        };
        let r = Rect::new(x, y, wide, BAR);
        // It glides when the selection changes while it is there, and comes where it belongs otherwise.
        let glides = come > 0.5;
        let old = if glides { ui.memory.marking.bar } else { r };
        let part = if glides {
            1.0 - (-ui.dt() * 22.0).exp() as f32
        } else {
            1.0
        };
        let near = |a: f32, b: f32| {
            if (b - a).abs() < 0.3 {
                b
            } else {
                lerp(a, b, part)
            }
        };
        let next = Rect::new(near(old.x, r.x), near(old.y, r.y), near(old.w, r.w), BAR);
        if (next.x, next.y, next.w) != (r.x, r.y, r.w) {
            ui.keep_moving();
        }
        ui.memory.marking.bar = next;
    }
    let r = ui.memory.marking.bar;
    let back = mix(rgb(0x10262F, 1.0), rgb(0x2C4954, 1.0), ui.theme.dark);
    let deaf = ui.deaf;
    ui.deaf |= wants.is_none();
    let reads = wants.is_some_and(|mark| mark.about.reads);
    let mut chosen = None;
    ui.group(
        (0.0, (1.0 - come) * 6.0),
        lerp(0.9, 1.0, come),
        r.center(),
        come.min(1.0),
        |ui| {
            ui.p.shadow(r, BAR / 2.0, 16.0, rgb(0x04121A, 0.30));
            ui.p.shape(r, Look::paint(back, BAR / 2.0));
            ui.hot(nth(key, 1), r, Kind::Wall);
            let stretch = (r.w - 8.0) / wides.iter().sum::<f32>();
            let mut x = r.x + 4.0;
            for (i, ((what, label), wide)) in items.iter().zip(&wides).enumerate() {
                let own = nth(key, 10 + i);
                let item = Rect::new(x, r.y, wide * stretch, BAR);
                if ui.tap(own, item) {
                    chosen = Some(*what);
                }
                let down = ui.pressed(own);
                let light = Rect::new(item.x, r.y + 4.0, item.w, BAR - 8.0);
                ui.p.shape(
                    light,
                    Look::paint(faded(FOAM, 0.16 * down), BAR / 2.0 - 4.0),
                );
                let (cx, cy) = item.center();
                ui.p.text(cx, cy + 5.4, label, SIZE, MEDIUM, FOAM, Align::Center);
                x += item.w;
            }
        },
    );
    ui.deaf = deaf;
    if let Some(what) = chosen {
        ui.feel(Feel::Tick);
        if reads {
            ui.memory.marking.order = Some(what);
        } else {
            ui.memory.typed.push(what);
            if what == Key::Copy {
                // It is over, and the cursor stands behind what was copied.
                ui.memory.typed.push(Key::Right);
            }
        }
        ui.keep_moving();
    }
}

/// How the lines of a `Writing` lie on a page.
pub(crate) struct Lines<'a> {
    pub writing: &'a mut Writing,
    /// Where each begins and ends, in bytes.
    pub rows: &'a [(usize, usize)],
    pub left: f32,
    pub top: f32,
    pub step: f32,
    pub size: f32,
    /// Each letter is drawn as a dot.
    pub dots: bool,
}

/// As it is drawn.
pub(crate) fn shown(text: &str, dots: bool) -> String {
    if dots {
        "•".repeat(text.chars().count())
    } else {
        text.to_owned()
    }
}

/// The place in a line that is closest to `x`, in bytes.
pub(crate) fn closest(text: &str, x: f32, mut wide: impl FnMut(&str) -> f32) -> usize {
    let ends: Vec<usize> = (text.char_indices().map(|(at, _)| at))
        .chain([text.len()])
        .collect();
    // The first one that is not left of it, and then whichever is nearer.
    let right = ends.partition_point(|&at| wide(&text[..at]) < x);
    let Some(&after) = ends.get(right) else {
        return text.len();
    };
    let before = ends[right.saturating_sub(1)];
    if x - wide(&text[..before]) < wide(&text[..after]) - x {
        before
    } else {
        after
    }
}

impl Lines<'_> {
    /// The line of a place.
    pub fn row(&self, at: usize) -> usize {
        let row = self.rows.iter().rposition(|row| row.0 <= at);
        row.unwrap_or_default()
    }

    fn wide(&self, p: &mut Painter, text: &str) -> f32 {
        p.spread(&shown(text, self.dots), self.size, REGULAR)
    }

    /// How far a place is from the beginning of a line.
    fn along(&self, p: &mut Painter, row: usize, at: usize) -> f32 {
        let (from, to) = self.rows[row];
        self.wide(p, &self.writing.text[from..at.clamp(from, to)])
    }

    /// The left edge of a place, and the top of its line.
    pub fn place(&self, p: &mut Painter, at: usize) -> (f32, f32) {
        let row = self.row(at);
        let x = self.left + self.along(p, row, at);
        (x, self.top + row as f32 * self.step)
    }

    /// Draws the light behind what is selected.
    pub fn light(&self, ui: &mut Ui) {
        let Some((from, to)) = self.writing.selection() else {
            return;
        };
        let color = ui.mark_color();
        for row in self.row(from)..=self.row(to) {
            let (a, b) = (self.along(ui.p, row, from), self.along(ui.p, row, to));
            // A line that ends within it shows that.
            let goes_on = self.rows[row].1 < to;
            let b = if goes_on { b.max(a) + 5.0 } else { b };
            if b > a {
                let y = self.top + row as f32 * self.step;
                let r = Rect::new(self.left + a, y, b - a, self.step);
                ui.p.shape(r, Look::paint(color, 4.0_f32.min((b - a) / 2.0)));
            }
        }
    }

    /// Says where the selection is.
    pub fn mark(&self, ui: &mut Ui, id: Id, area: Rect, secret: bool) {
        let (writing, size) = (&*self.writing, self.size);
        let cursor = self.place(ui.p, writing.cursor);
        let anchor = writing.selection().and(writing.anchor);
        let spot = anchor.map(|anchor| self.place(ui.p, anchor));
        let about = About {
            secret,
            reads: false,
            empty: writing.text.is_empty(),
            all: writing.selected().len() == writing.text.len(),
        };
        ui.mark_text(id, area, (cursor, spot, self.step), about, |ui, end| {
            let at = match (end, anchor) {
                (End::Anchor, Some(anchor)) => anchor,
                _ => writing.cursor,
            };
            let row = self.row(at);
            let (from, to) = self.rows[row];
            let selected = writing.selection().unwrap_or((at, at));
            Lens {
                text: shown(&writing.text[from..to], self.dots),
                size,
                at: self.along(ui.p, row, at),
                light: (
                    self.along(ui.p, row, selected.0),
                    self.along(ui.p, row, selected.1),
                ),
            }
        });
    }
}

impl Text for Lines<'_> {
    type Place = usize;

    fn nearest(&mut self, p: &mut Painter, x: f32, y: f32) -> usize {
        let row = ((y - self.top) / self.step).max(0.0) as usize;
        let (from, to) = self.rows[row.min(self.rows.len() - 1)];
        let text = &self.writing.text[from..to];
        from + closest(text, x - self.left, |text| self.wide(p, text))
    }

    fn word(&self, at: usize) -> (usize, usize) {
        if self.dots {
            return (0, self.writing.text.len()); // nobody sees where its words are
        }
        word(&self.writing.text, at)
    }

    fn ends(&self) -> (usize, Option<usize>) {
        let writing = &self.writing;
        (writing.cursor, writing.selection().and(writing.anchor))
    }

    fn set(&mut self, cursor: usize, anchor: Option<usize>) {
        (self.writing.cursor, self.writing.anchor) = (cursor, anchor);
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn the_closest_place() {
        let wide = |text: &str| text.chars().count() as f32 * 10.0;
        for (x, at) in [
            (-5.0, 0),
            (4.0, 0),
            (6.0, 1),
            (14.0, 1),
            (16.0, 3),
            (99.0, 4),
        ] {
            assert_eq!(closest("aéb", x, wide), at, "{x}");
        }
        assert_eq!(closest("", 5.0, wide), 0);
    }

    #[test]
    fn what_was_copied_fits_where_it_goes() {
        assert_eq!(tidy("a\r\nb\tc\u{7}\n", true), "a\nb\tc");
        assert_eq!(tidy("a\r\nb\tc\u{7}\n", false), "a b c");
    }
}
