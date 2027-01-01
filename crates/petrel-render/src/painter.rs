// SPDX-License-Identifier: GPL-3.0-or-later
//! Adds things to a scene, in points. Everything can be moved, scaled and faded as a group.

use crate::scene::{
    Behind, Color, FUSED, GLYPH, Glass, Hung, Item, KINDS, LINE, Light, Look, MEMBER, OF_PHOTO,
    OF_SHEET, OF_VEIL, PICTURE, PLATE, Photo, Rect, SHADOW, SHAPE, Scene, VEIL, Veil,
};
use crate::sheet::Stamp;
use crate::text::{Face, Icon, Slot, Text};

#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub enum Align {
    Left,
    Center,
    Right,
}

/// Where a group is drawn.
#[derive(Clone, Copy)]
pub struct Place {
    scale: f32,
    x: f32,
    y: f32,
    opacity: f32,
    clip: [f32; 4],
    /// Whether it is turned by a quarter, so that its top is at the right.
    turned: bool,
    /// The item with the round corners that everything is cut to, plus one. 0: none.
    mask: usize,
}

impl Place {
    /// Where a point of the group is, in pixels of the screen.
    fn at(&self, (x, y): (f32, f32)) -> (f32, f32) {
        let (x, y) = (x * self.scale, y * self.scale);
        let (x, y) = if self.turned { (-y, x) } else { (x, y) };
        (self.x + x, self.y + y)
    }
}

/// One of several shapes that flow together.
#[derive(Clone, Copy, Debug)]
pub struct Drop {
    pub rect: Rect,
    pub radius: f32,
}

pub struct Painter<'a> {
    text: &'a mut Text,
    scene: &'a mut Scene,
    /// Pixels per point.
    density: f32,
    size: (f32, f32),
    place: Place,
    /// Whether anything is blurred. Without it there is only tint.
    blur: bool,
}

impl<'a> Painter<'a> {
    /// Adds to a scene, in front of what is there.
    pub fn new(
        scene: &'a mut Scene,
        text: &'a mut Text,
        (w, h): (u32, u32),
        density: f32,
        blur: bool,
    ) -> Self {
        let size = (w as f32, h as f32);
        Self {
            text,
            scene,
            density,
            size,
            blur,
            place: Place {
                scale: density,
                x: 0.0,
                y: 0.0,
                opacity: 1.0,
                clip: [0.0, 0.0, size.0, size.1],
                turned: false,
                mask: 0,
            },
        }
    }

    /// Draws a group moved by (`dx`, `dy`), scaled around a point, and faded.
    pub fn group(
        &mut self,
        (dx, dy): (f32, f32),
        scale: f32,
        (cx, cy): (f32, f32),
        opacity: f32,
        draw: impl FnOnce(&mut Self),
    ) {
        if opacity <= 0.002 {
            return;
        }
        let before = self.enter((dx, dy), scale, (cx, cy), opacity);
        draw(self);
        self.leave(before);
    }

    /// Begins a group. Everything until `leave` belongs to it.
    pub fn enter(
        &mut self,
        (dx, dy): (f32, f32),
        scale: f32,
        (cx, cy): (f32, f32),
        opacity: f32,
    ) -> Place {
        let before = self.place;
        let to = (cx + dx - cx * scale, cy + dy - cy * scale);
        (self.place.x, self.place.y) = before.at(to);
        self.place.scale *= scale;
        self.place.opacity *= opacity;
        before
    }

    /// Begins a group that is turned by a quarter: its right is what is down around it. It has its
    /// top left corner at a point.
    pub fn enter_turned(&mut self, corner: (f32, f32)) -> Place {
        let before = self.place;
        debug_assert!(!before.turned, "only once");
        (self.place.x, self.place.y) = before.at(corner);
        self.place.turned = true;
        before
    }

    /// Begins a group that is seen only within a rectangle.
    pub fn enter_clip(&mut self, rect: Rect) -> Place {
        let before = self.place;
        let r = self.pixels(rect);
        let c = before.clip;
        self.place.clip = [
            c[0].max(r[0]),
            c[1].max(r[1]),
            c[2].min(r[0] + r[2]),
            c[3].min(r[1] + r[3]),
        ];
        before
    }

    /// Begins a group that is seen only within a rectangle with round corners. A new one replaces the
    /// one around it, so an outer one only counts for its straight sides.
    pub fn enter_round(&mut self, rect: Rect, radius: f32) -> Place {
        let before = self.enter_clip(rect);
        if radius > 0.3 {
            let r = self.pixels(rect);
            let look = [radius * self.place.scale, MEMBER, -1.0];
            self.push(r, [0.0; 4], look, [0.0; 4]);
            self.place.mask = self.scene.items.len();
        }
        before
    }

    /// Ends a group, with what its beginning returned.
    pub fn leave(&mut self, before: Place) {
        self.place = before;
    }

    pub fn opacity(&self) -> f32 {
        self.place.opacity
    }

    /// The part of a rectangle that can be seen, in points of the whole screen: left, top, right and
    /// bottom.
    pub fn seen(&self, rect: Rect) -> [f32; 4] {
        let (r, c, d) = (self.pixels(rect), self.place.clip, self.density);
        [
            r[0].max(c[0]) / d,
            r[1].max(c[1]) / d,
            (r[0] + r[2]).min(c[2]) / d,
            (r[1] + r[3]).min(c[3]) / d,
        ]
    }

    /// A place on the whole screen, as this group sees it.
    pub fn local(&self, (x, y): (f32, f32)) -> (f32, f32) {
        let p = &self.place;
        let (x, y) = (
            (x * self.density - p.x) / p.scale,
            (y * self.density - p.y) / p.scale,
        );
        if p.turned { (y, -x) } else { (x, y) }
    }

    /// Draws only within a rectangle.
    pub fn clipped(&mut self, rect: Rect, draw: impl FnOnce(&mut Self)) {
        let before = self.enter_clip(rect);
        draw(self);
        self.leave(before);
    }

    fn pixels(&self, r: Rect) -> [f32; 4] {
        let p = &self.place;
        if p.turned {
            // Its lower left corner is now the upper left one.
            let (x, y) = p.at((r.x, r.y + r.h));
            return [x, y, r.h * p.scale, r.w * p.scale];
        }
        let (x, y) = p.at((r.x, r.y));
        [x, y, r.w * p.scale, r.h * p.scale]
    }

    /// Whether nothing of a shape would be seen.
    fn hidden(&self, r: [f32; 4], room: f32) -> bool {
        let c = self.place.clip;
        r[0] - room >= c[2]
            || r[1] - room >= c[3]
            || r[0] + r[2] + room <= c[0]
            || r[1] + r[3] + room <= c[1]
    }

    fn push(&mut self, rect: [f32; 4], fill: Color, look: [f32; 3], more: [f32; 4]) -> &mut Item {
        self.scene.items.push(Item {
            rect,
            clip: self.place.clip,
            fill,
            lit: [0.0; 4],
            look: [
                look[0],
                look[1] + KINDS * self.place.mask as f32,
                look[2],
                self.place.opacity,
            ],
            more,
        });
        self.scene.items.last_mut().expect("just added")
    }

    /// The wallpaper, over the whole screen.
    pub fn wallpaper(&mut self, zoom: f32, tint: Color) {
        self.scene.ground = Some(self.scene.items.len());
        let all = [0.0, 0.0, self.size.0, self.size.1];
        self.push(all, tint, [0.0, PICTURE, -1.0], [zoom, 0.0, 0.0, 0.0]);
    }

    /// Tells that something without holes covers this place, in front of the wallpaper and the first
    /// veil. They are not drawn there then, which saves up to a whole screen.
    pub fn cover(&mut self, rect: Rect) {
        let r = self.pixels(rect);
        // Every pixel of the smaller pictures is within it or outside.
        let step = 4.0;
        let low = |v: f32, most: f32| (v.clamp(0.0, most) / step).ceil() * step;
        let high = |v: f32, most: f32| {
            let v = v.clamp(0.0, most);
            if v == most {
                most
            } else {
                (v / step).floor() * step
            }
        };
        let hole = [
            low(r[0], self.size.0),
            low(r[1], self.size.1),
            high(r[0] + r[2], self.size.0),
            high(r[1] + r[3], self.size.1),
        ];
        self.scene.hole = (hole[2] > hole[0] && hole[3] > hole[1]).then_some(hole);
    }

    /// Hangs a veil in front of everything so far. What is drawn from here on is in front of it.
    pub fn veil(&mut self, behind: Behind, veil: Veil) {
        let strength = if self.blur { veil.strength } else { 0.0 };
        let strength = if strength > 0.002 { strength } else { 0.0 };
        let seen = strength > 0.0 || veil.tint[3] > 0.0;
        self.scene.veils[behind as usize] = Some(Hung {
            at: self.scene.items.len(),
            seen,
            strength,
            shared: false,
            own: None,
        });
        if seen {
            let all = [0.0, 0.0, self.size.0, self.size.1];
            let more = [strength.min(1.0), strength, 0.0, 0.0];
            self.push(all, veil.tint, [0.0, VEIL, -1.0], more);
        }
    }

    /// The blur level for the shader, after noting what has to be there for it.
    fn glass(&mut self, glass: Glass) -> f32 {
        let [apps, front] = &mut self.scene.veils;
        match (glass, front.as_mut().or(apps.as_mut())) {
            (Glass::None, _) => -1.0,
            (Glass::Own(level), _) => {
                // Behind the front veil, glass shows the wallpaper, which has all levels anyway.
                if let Some(veil) = front {
                    let (low, high) = veil.own.unwrap_or((level, level));
                    veil.own = Some((low.min(level), high.max(level)));
                }
                level
            }
            (Glass::OfVeil, Some(veil)) => {
                veil.shared = true;
                OF_VEIL
            }
            (Glass::OfVeil, None) => -1.0,
        }
    }

    /// Without blur, glass is paint that lets only a little through.
    fn tinted(&self, tint: Color, glass: Glass) -> (Color, Glass) {
        if self.blur || glass == Glass::None {
            return (tint, glass);
        }
        let [r, g, b, a] = tint;
        ([r, g, b, 1.0 - (1.0 - a) * 0.25], Glass::None)
    }

    /// Shows the wallpaper in a small frame, as if the screen had its size.
    pub fn picture(&mut self, rect: Rect, radius: f32, tint: Color) {
        let r = self.pixels(rect);
        let look = [radius * self.place.scale, PICTURE, -1.0];
        self.push(r, tint, look, [1.0, 0.0, 0.0, 1.0]);
    }

    /// Shows a photo in a rectangle. It is the one that `Scene::set_photo` gets for this frame.
    pub fn photo(&mut self, rect: Rect, photo: &Photo) {
        // The renderer's copy is larger than the photo. All of it is laid out, and cut to the photo.
        let whole = Rect::new(
            rect.x,
            rect.y,
            rect.w * PLATE as f32 / photo.size.0 as f32,
            rect.h * PLATE as f32 / photo.size.1 as f32,
        );
        let before = self.enter_clip(rect);
        let r = self.pixels(whole);
        self.push(r, [0.0; 4], [0.0, PICTURE, -1.0], [1.0, 0.0, 0.0, OF_PHOTO]);
        self.leave(before);
    }

    /// Shows a small picture in a rectangle with round corners.
    pub fn stamped(&mut self, rect: Rect, radius: f32, stamp: &Stamp) {
        let r = self.pixels(rect);
        if self.hidden(r, 2.0) {
            return;
        }
        self.scene.sheet = self.text.sheet.begun;
        if let Some(place) = self.text.sheet.place(stamp) {
            let look = [radius * self.place.scale, PICTURE, -1.0];
            let turned = f32::from(u8::from(self.place.turned));
            self.push(r, [0.0; 4], look, [1.0, turned, 0.0, OF_SHEET])
                .lit = place;
        }
    }

    pub fn shape(&mut self, rect: Rect, look: Look) {
        let s = self.place.scale;
        let place = self.place;
        let (more, lit) = match look.light {
            Light::None => ([0.0; 4], [0.0; 4]),
            Light::Around {
                x: cx,
                y: cy,
                reach,
                color,
            } => {
                let (x, y) = place.at((cx, cy));
                ([x, y, reach * s, 1.0], color)
            }
            Light::UpTo { x: edge, color } => ([place.at((edge, 0.0)).0, 0.0, 0.0, 2.0], color),
        };
        let r = self.pixels(rect);
        if self.hidden(r, 2.0) {
            return;
        }
        let (fill, glass) = self.tinted(look.fill, look.glass);
        let blur = self.glass(glass);
        self.push(r, fill, [look.radius * s, SHAPE, blur], more).lit = lit;
    }

    /// Draws a line with round ends.
    pub fn line(&mut self, from: (f32, f32), to: (f32, f32), width: f32, color: Color) {
        let p = self.place;
        let (a, b) = (p.at(from), p.at(to));
        let half = (width * p.scale / 2.0).max(0.4);
        let (left, top) = (a.0.min(b.0) - half, a.1.min(b.1) - half);
        let rect = [
            left,
            top,
            a.0.max(b.0) + half - left,
            a.1.max(b.1) + half - top,
        ];
        if self.hidden(rect, 1.0) {
            return;
        }
        self.push(rect, color, [half, LINE, -1.0], [a.0, a.1, b.0, b.1]);
    }

    /// The shadow of something that hides all of it but the edge. Only the edge is drawn.
    pub fn shadow_around(&mut self, rect: Rect, radius: f32, soft: f32, color: Color) {
        let far = soft * 2.0;
        // This much inside, even the corners are hidden.
        let deep = (radius * 0.4 + 2.0).min(rect.w / 2.0).min(rect.h / 2.0);
        let (out, inner) = (rect.grow(far), rect.grow(-deep));
        let (right, below) = (inner.x + inner.w, inner.y + inner.h);
        for part in [
            Rect::new(out.x, out.y, out.w, inner.y - out.y),
            Rect::new(out.x, below, out.w, out.y + out.h - below),
            Rect::new(out.x, inner.y, inner.x - out.x, inner.h),
            Rect::new(right, inner.y, out.x + out.w - right, inner.h),
        ] {
            self.clipped(part, |p| p.shadow(rect, radius, soft, color));
        }
    }

    pub fn shadow(&mut self, rect: Rect, radius: f32, soft: f32, color: Color) {
        let s = self.place.scale;
        let r = self.pixels(rect);
        if self.hidden(r, soft * s * 2.0) {
            return;
        }
        self.push(
            r,
            color,
            [radius * s, SHADOW, -1.0],
            [soft * s, 0.0, 0.0, 0.0],
        );
    }

    /// Draws shapes as one, flowing together where they are within about `reach` of each other.
    pub fn fused(&mut self, drops: &[Drop], reach: f32, tint: Color, glass: Glass) {
        let s = self.place.scale;
        let first = self.scene.items.len();
        let mut bounds = [f32::MAX, f32::MAX, f32::MIN, f32::MIN];
        for drop in drops {
            let r = self.pixels(drop.rect);
            if r[2] <= 1.0 || r[3] <= 1.0 {
                continue;
            }
            bounds = [
                bounds[0].min(r[0]),
                bounds[1].min(r[1]),
                bounds[2].max(r[0] + r[2]),
                bounds[3].max(r[1] + r[3]),
            ];
            self.push(r, [0.0; 4], [drop.radius * s, MEMBER, -1.0], [0.0; 4]);
        }
        let count = self.scene.items.len() - first;
        if count == 0 {
            return;
        }
        let swell = reach * s / 6.0;
        let rect = [
            bounds[0] - swell,
            bounds[1] - swell,
            bounds[2] - bounds[0] + swell * 2.0,
            bounds[3] - bounds[1] + swell * 2.0,
        ];
        let (tint, glass) = self.tinted(tint, glass);
        let blur = self.glass(glass);
        self.push(
            rect,
            tint,
            [0.0, FUSED, blur],
            [first as f32, count as f32, reach * s, 0.0],
        );
    }

    /// Whether there is a shape for a letter.
    pub fn has(&self, letter: char) -> bool {
        self.text.has(letter)
    }

    /// How wide `text` draws a line.
    pub fn spread(&mut self, text: &str, size: f32, face: Face) -> f32 {
        self.text.drawn_width(face, size, text)
    }

    pub fn width(&mut self, text: &str, size: f32, face: Face) -> f32 {
        self.text.width(face, size, text)
    }

    /// Draws a line with its baseline at `y`.
    #[allow(clippy::too_many_arguments)]
    pub fn text(
        &mut self,
        x: f32,
        y: f32,
        text: &str,
        size: f32,
        face: Face,
        color: Color,
        align: Align,
    ) {
        let x = match align {
            Align::Left => x,
            Align::Center => x - self.text.drawn_width(face, size, text) / 2.0,
            Align::Right => x - self.text.drawn_width(face, size, text),
        };
        self.spaced_text(x, y, text, size, face, color, 0.0);
    }

    /// Draws a line from `x` on, with its letters further apart than usual.
    #[allow(clippy::too_many_arguments)]
    pub fn spaced_text(
        &mut self,
        x: f32,
        y: f32,
        text: &str,
        size: f32,
        face: Face,
        color: Color,
        spacing: f32,
    ) {
        let tracking = Text::tracking(size) + spacing / size.max(1.0);
        let glyphs = self.text.run(face, text).glyphs.clone();
        let drawn = self.drawn_size(size);
        for (i, (id, offset)) in glyphs.into_iter().enumerate() {
            if let Some(slot) = self.text.glyph(face, id, drawn) {
                let x = x + (offset + i as f32 * tracking) * size;
                self.stamp(slot, x, y, size / drawn as f32, color);
            }
        }
    }

    /// Draws an icon centred on a point.
    pub fn icon(&mut self, x: f32, y: f32, icon: Icon, size: f32, color: Color) {
        let drawn = self.drawn_size(size);
        if let Some(slot) = self.text.icon(icon, drawn) {
            let half = size / 2.0;
            self.stamp(slot, x - half, y - half, size / drawn as f32, color);
        }
    }

    /// Glyphs are drawn at the size they have at rest. While something zooms, that size is used as
    /// long as it fits, and then others in steps of the square root of two. So a long zoom needs few
    /// more, and cards of open apps still look sharp.
    fn drawn_size(&self, size: f32) -> u32 {
        // Six percent larger than drawn is not seen, and springs go a little too far.
        const MORE: f32 = 0.17;
        let zoom = (self.place.scale / self.density).max(0.01);
        let steps = (zoom.log2() * 2.0 - MORE).ceil();
        let drawn = size * self.density * (steps / 2.0).exp2();
        (drawn.round() as u32).max(1)
    }

    fn stamp(&mut self, slot: Slot, x: f32, y: f32, scale: f32, color: Color) {
        let s = scale;
        let rect = self.pixels(Rect::new(
            x + slot.left * s,
            y + slot.top * s,
            slot.w * s,
            slot.h * s,
        ));
        if self.hidden(rect, 0.0) {
            return;
        }
        let place = [slot.x, slot.y, slot.x + slot.w, slot.y + slot.h];
        let turned = f32::from(u8::from(self.place.turned));
        self.push(rect, color, [turned, GLYPH, -1.0], place);
    }
}
