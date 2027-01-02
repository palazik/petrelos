// SPDX-License-Identifier: GPL-3.0-or-later
//! What `android.graphics.Canvas` draws on: the list of things for the screen, or a bitmap. Coordinates
//! are pixels. What the list cannot say is drawn on a picture, which then goes into the list.
use super::path::{Matrix, Part, Path, Pen, Point, stroke};
use super::raster::{Box4, Filter, Ink, Lay, Mask, OVER, cut, lay, outer};
use super::tape::Op;
use super::*;
use crate::{Draw, picture_id};
use std::hash::{DefaultHasher, Hash, Hasher};

/// How much one list of things may take.
const MOST: usize = 8 << 20;
/// Pictures of shapes that are kept from one frame to the next, in bytes.
const KEPT: usize = 24 << 20;
/// How many things one tape may hold.
const MANY: usize = 200_000;
/// How often a canvas may be saved.
const DEEP: usize = 4096;

pub(super) enum Target {
    List,
    Bitmap(i64),
    /// Nothing is drawn, only remembered.
    Tape,
}

/// What is drawn between `saveLayer` and its `restore`.
pub(super) struct Layer {
    pub ops: Vec<Op>,
    pub paint: Arc<Paint>,
    /// What it covers, in pixels.
    pub area: [f32; 4],
    /// How often was saved when it began.
    depth: usize,
    /// Leads from the canvas to where the layer began.
    back: Matrix,
}

#[derive(Clone)]
struct State {
    m: Matrix,
    clip: Box4,
    mask: Option<Arc<Mask>>,
    alpha: f32,
}

pub(super) struct Canvas {
    target: Target,
    density: f32,
    state: State,
    stack: Vec<State>,
    pub list: Vec<Draw>,
    /// What a tape has collected.
    pub ops: Arc<Vec<Op>>,
    layer: Option<Box<Layer>>,
    /// The box that the list is cut to right now.
    cut: Option<Box4>,
    bytes: usize,
    pub size: (i32, i32),
    /// How far out of focus the next things are.
    pub soft: f32,
}

/// A shape that was drawn before.
pub(super) struct Kept {
    picture: Picture,
    used: u64,
}

/// What `android.graphics.Paint` says. Java keeps it in an array, in this order.
#[derive(Clone)]
pub(super) struct Paint {
    pub color: u32,
    pub style: i32,
    pub pen: Pen,
    pub size: f32,
    pub flags: i32,
    pub align: i32,
    pub mode: i32,
    pub stretch: f32,
    pub spacing: f32,
    pub filter: Option<Filter>,
    pub ink: Option<Ink>,
}

const BOLD: i32 = 1;
const UNDERLINE: i32 = 2;
const STRIKE: i32 = 4;
const ITALIC: i32 = 8;
const SMOOTH: i32 = 32;

pub(super) fn rgba(color: u32) -> [f32; 4] {
    let [a, r, g, b] = color.to_be_bytes().map(|v| f32::from(v) / 255.);
    [r, g, b, a]
}

/// A colour with a part of its opacity.
fn faint(color: u32, part: f32) -> u32 {
    let a = (color >> 24) as f32 * part.clamp(0., 1.);
    ((a + 0.5) as u32) << 24 | color & 0xff_ffff
}

impl Canvas {
    pub fn new(target: Target, size: (i32, i32), density: f32) -> Self {
        Self {
            target,
            density,
            state: State {
                m: Matrix::ONE,
                clip: [0, 0, size.0, size.1],
                mask: None,
                alpha: 1.,
            },
            stack: vec![],
            list: vec![],
            ops: Arc::default(),
            layer: None,
            cut: None,
            bytes: 0,
            size,
            soft: 0.,
        }
    }

    pub fn size(&self) -> usize {
        self.list.capacity() * size_of::<Draw>()
            + self.stack.len() * size_of::<State>()
            + self.ops.capacity() * size_of::<Op>()
    }

    /// Whether things are kept and not drawn right now.
    pub fn remembers(&self) -> bool {
        self.layer.is_some() || matches!(self.target, Target::Tape)
    }

    pub fn record(&mut self, op: impl FnOnce() -> Op) {
        let ops = match &mut self.layer {
            Some(layer) => &mut layer.ops,
            None if matches!(self.target, Target::Tape) => Arc::make_mut(&mut self.ops),
            None => return,
        };
        if ops.len() < MANY {
            ops.push(op());
        }
    }

    /// Forgets what a tape has drawn so far, because something hides all of it.
    pub fn hide(&mut self, paint: &Paint) {
        let whole = self.state.clip == [0, 0, self.size.0, self.size.1];
        let hides = paint.mode == 1 || paint.mode == 3 && paint.color >> 24 == 255;
        if matches!(self.target, Target::Tape) && whole && hides && self.state.alpha >= 1. {
            let all = self.ops.iter().all(|op| !matches!(op, Op::Layer(..)));
            if all {
                Arc::make_mut(&mut self.ops)
                    .retain(|op| !matches!(op, Op::Draw(_) | Op::Play(_) | Op::Node(_)));
            }
        }
    }

    /// Begins a layer, which lasts until this is restored.
    pub fn save_layer(&mut self, area: Option<[f32; 4]>, paint: &Arc<Paint>) {
        if self.remembers() {
            self.keep_state();
            self.record(|| Op::Layer(area, paint.clone()));
            if let Some(area) = area {
                self.narrow(self.state.m.bounds(area));
            }
            return;
        }
        let back = self.state.m.inverse().unwrap_or(Matrix::ONE);
        let reach = self.reach();
        let area = area.map_or(reach, |area| {
            let on = self.state.m.bounds(area);
            [0, 1, 2, 3].map(|i| {
                if i < 2 {
                    on[i].max(reach[i])
                } else {
                    on[i].min(reach[i])
                }
            })
        });
        self.keep_state();
        self.layer = Some(Box::new(Layer {
            ops: vec![],
            paint: paint.clone(),
            area,
            depth: self.stack.len(),
            back,
        }));
    }

    /// The layer that ends when this is restored now.
    pub fn end_layer(&mut self) -> Option<Box<Layer>> {
        if self.layer.as_ref()?.depth != self.stack.len() {
            return None;
        }
        let layer = self.layer.take();
        self.state = self.stack.pop()?;
        layer
    }

    /// What can be drawn on, in pixels.
    pub fn reach(&self) -> [f32; 4] {
        self.state.clip.map(|v| v as f32)
    }

    fn narrow(&mut self, area: [f32; 4]) {
        let [l, t, r, b] = area.map(|v| v.clamp(-1e6, 1e6).round() as i32);
        self.state.clip = cut(self.state.clip, [l, t, r, b]);
    }

    fn keep_state(&mut self) {
        if self.stack.len() < DEEP {
            self.stack.push(self.state.clone());
        }
    }

    pub fn bitmap(&self) -> i64 {
        match self.target {
            Target::Bitmap(id) => id,
            Target::List | Target::Tape => 0,
        }
    }

    pub fn save(&mut self) -> i64 {
        self.record(|| Op::Save);
        self.keep_state();
        self.stack.len() as i64
    }

    pub fn restore(&mut self) -> bool {
        let old = self.stack.pop();
        let was = old.is_some();
        if let Some(old) = old {
            self.state = old;
            self.record(|| Op::Restore);
        }
        was
    }

    /// How often it was saved and not restored yet.
    pub fn depth(&self) -> usize {
        self.stack.len()
    }

    pub fn concat(&mut self, m: &Matrix) {
        self.record(|| Op::Concat(*m));
        self.state.m = self.state.m.with(m);
    }

    pub fn set_matrix(&mut self, m: Matrix) {
        let back = self.layer.as_ref().map_or(Matrix::ONE, |layer| layer.back);
        self.record(|| Op::Matrix(back.with(&m)));
        self.state.m = m;
    }

    pub fn matrix(&self) -> Matrix {
        self.state.m
    }

    pub fn fade(&mut self, alpha: f32) {
        self.record(|| Op::Fade(alpha));
        self.state.alpha *= alpha.clamp(0., 1.);
    }

    /// Cuts what follows to a box. False if nothing is left.
    pub fn clip(&mut self, area: [f32; 4]) -> bool {
        let m = self.state.m;
        if self.remembers() {
            self.record(|| Op::Clip(area));
            self.narrow(m.bounds(area));
            return self.has_room();
        }
        if m.0[1].abs() + m.0[3].abs() > 1e-4 {
            let mut path = Path::default();
            path.rect(area, false);
            return self.clip_path(&path, false);
        }
        self.narrow(m.bounds(area));
        self.has_room()
    }

    fn has_room(&self) -> bool {
        let [l, t, r, b] = self.state.clip;
        r > l && b > t
    }

    /// Cuts what follows to a shape, or to everything else.
    pub fn clip_path(&mut self, path: &Path, outside: bool) -> bool {
        if self.remembers() {
            self.record(|| Op::ClipPath(Arc::new(path.clone()), outside));
            if !outside {
                let [l, t, r, b] = self.state.m.bounds(path.bounds());
                self.narrow([l.floor(), t.floor(), r.ceil(), b.ceil()]);
            }
            return self.has_room();
        }
        let shapes = closed(path, &self.state.m);
        let mut mask = Mask::of(&shapes, path.even, self.state.clip);
        if outside {
            let [l, t, r, b] = self.state.clip;
            let (w, h) = ((r - l) as usize, (b - t) as usize);
            let cover = (0..w * h).map(|i| 255 - mask.at(l + (i % w) as i32, t + (i / w) as i32));
            mask = Mask {
                x: l,
                y: t,
                w,
                h,
                cover: cover.collect(),
            };
        }
        if let Some(old) = &self.state.mask {
            let w = mask.w.max(1);
            for i in 0..mask.cover.len() {
                let (x, y) = (mask.x + (i % w) as i32, mask.y + (i / w) as i32);
                mask.cover[i] = (u32::from(mask.cover[i]) * u32::from(old.at(x, y)) / 255) as u8;
            }
        }
        self.state.clip = cut(self.state.clip, mask.area());
        // A box needs no mask.
        self.state.mask = mask.cover.iter().any(|&c| c != 255).then(|| Arc::new(mask));
        self.has_room()
    }

    /// The box that can be drawn on, in the coordinates of now.
    pub fn bounds(&self) -> [f32; 4] {
        let area = self.state.clip.map(|v| v as f32);
        match self.state.m.inverse() {
            Some(m) if area[2] > area[0] && area[3] > area[1] => m.bounds(area),
            _ => [0.; 4],
        }
    }

    fn push(&mut self, draw: Draw) {
        let clip = self.state.clip;
        if clip[2] <= clip[0] || clip[3] <= clip[1] {
            return;
        }
        let text = if let Draw::Text { text, .. } = &draw {
            text.len()
        } else {
            0
        };
        self.bytes += 128 + text;
        if self.bytes > MOST {
            return;
        }
        if self.cut != Some(clip) {
            self.end_cut();
            if clip != [0, 0, self.size.0, self.size.1] {
                let [x, y, r, b] = clip.map(|v| v as f32 / self.density);
                let (w, h) = (r - x, b - y);
                self.list.push(Draw::Clip { x, y, w, h });
                self.cut = Some(clip);
            }
        }
        self.list.push(draw);
    }

    /// Ends the last cut, so that the list is whole.
    pub fn end_cut(&mut self) {
        if self.cut.take().is_some() {
            self.list.push(Draw::Pop);
        }
    }

    /// Whether the list can say what happens here in its own words.
    fn is_plain(&self, paint: &Paint) -> bool {
        matches!(self.target, Target::List)
            && self.state.m.is_straight()
            && self.state.mask.is_none()
            && paint.ink.is_none()
            && !matches!(paint.mode, 0 | 2)
    }
}

/// The inside of a path, in pixels.
fn closed(path: &Path, m: &Matrix) -> Vec<Vec<Point>> {
    path.flat(m).into_iter().map(|line| line.0).collect()
}

impl Vm {
    pub(super) fn canvas(&mut self, id: i64) -> Out<&mut Canvas> {
        match self.own_mut(id)? {
            Own::Canvas(canvas) => Ok(canvas),
            _ => Err(BAD.into()),
        }
    }

    pub(super) fn path(&mut self, id: i64) -> Out<&mut Path> {
        match self.own_mut(id)? {
            Own::Path(path) => Ok(path),
            _ => Err(BAD.into()),
        }
    }

    pub(super) fn picture(&self, id: i64) -> Out<&Picture> {
        match self.own(id)? {
            Own::Picture(picture) => Ok(picture),
            _ => Err(BAD.into()),
        }
    }

    /// Reads a paint. `more` has what most paints do not: a shader, its picture, and a colour matrix.
    pub(super) fn paint(&self, spec: i64, more: i64) -> Out<Paint> {
        let p = self.numbers(spec)?;
        if p.len() < 15 {
            return Err(BAD.into());
        }
        let f = |i: usize| f32::from_bits(p[i] as u32);
        let mut paint = Paint {
            color: p[0] as u32,
            style: p[1],
            pen: Pen {
                width: f(2).clamp(0., 1e5),
                cap: p[3],
                join: p[4],
                miter: f(5),
            },
            size: f(6).clamp(0., 4000.),
            flags: p[7],
            align: p[8],
            mode: p[9],
            filter: (p[10] == 1).then(|| Filter::Tint(rgba(p[11] as u32), p[12])),
            stretch: f(13),
            spacing: f(14),
            ink: None,
        };
        if more == 0 {
            return Ok(paint);
        }
        let Body::Refs(more) = &self.obj(more)?.body else {
            return Err(BAD.into());
        };
        if let [shader, picture, matrix] = more[..] {
            if shader != 0 {
                paint.ink = self.shader(shader.into(), picture.into(), p[7] & SMOOTH != 0)?;
            }
            if matrix != 0 {
                let values = self.numbers(matrix.into())?;
                if values.len() < 20 {
                    return Err(BAD.into());
                }
                let values = values.iter().map(|&v| f32::from_bits(v as u32));
                paint.filter = Some(Filter::Matrix(values.collect()));
            }
        }
        Ok(paint)
    }

    /// Reads a shader: its kind, how it goes on in both directions, its matrix, its place, and its
    /// colours with where they are.
    fn shader(&self, id: i64, picture: i64, smooth: bool) -> Out<Option<Ink>> {
        let d = self.numbers(id)?;
        if d.len() < 14 {
            return Err(BAD.into());
        }
        let f = |i: usize| f32::from_bits(d[i] as u32);
        let own = Matrix([f(3), f(4), f(5), f(6), f(7), f(8)]);
        let tiles = [d[1] as u8, d[2] as u8];
        if d[0] == 4 {
            let picture = self.picture(picture)?.clone();
            return Ok(Some(Ink::Image(picture, own, tiles, smooth)));
        }
        let count = d[13].max(0) as usize;
        let (Some(colors), Some(places)) =
            (d.get(14..14 + count), d.get(14 + count..14 + 2 * count))
        else {
            return Err(BAD.into());
        };
        let stops = colors.iter().zip(places).map(|(&c, &p)| {
            let place = f32::from_bits(p as u32);
            (place, rgba(c as u32))
        });
        // From the shader's own coordinates to 0..1.
        let way = match d[0] {
            1 => {
                let (x, y, dx, dy) = (f(9), f(10), f(11) - f(9), f(12) - f(10));
                let long = (dx * dx + dy * dy).max(1e-9);
                let (a, b) = (dx / long, dy / long);
                Matrix([a, b, -(x * a + y * b), 0., 0., 0.])
            }
            2 => {
                let k = 1. / f(11).max(1e-6);
                Matrix([k, 0., -f(9) * k, 0., k, -f(10) * k])
            }
            _ => Matrix([1., 0., -f(9), 0., 1., -f(10)]),
        };
        let Some(back) = own.inverse() else {
            return Ok(None);
        };
        let kind = (d[0] - 1).clamp(0, 2) as u8;
        Ok(Some(Ink::Blend(
            kind,
            way.with(&back),
            stops.collect(),
            tiles[0],
        )))
    }

    /// Lays ink on shapes, which are in pixels. The ink's matrix still is in the shapes' own coordinates.
    fn lay_shapes(
        &mut self,
        id: i64,
        shapes: &[Vec<Point>],
        even: bool,
        paint: &Paint,
        sharp: bool,
    ) -> Out<()> {
        let canvas = self.canvas(id)?;
        let (state, size, density) = (canvas.state.clone(), canvas.size, canvas.density);
        let bitmap = canvas.bitmap();
        let back = state.m.inverse();
        let ink = match (&paint.ink, back) {
            (None, _) => Ink::Color(rgba(paint.color)),
            (Some(_), None) => return Ok(()),
            (Some(Ink::Blend(kind, m, stops, tile)), Some(back)) => {
                Ink::Blend(*kind, m.with(&back), stops.clone(), *tile)
            }
            (Some(Ink::Image(picture, m, tiles, smooth)), Some(back)) => {
                let Some(m) = m.inverse() else { return Ok(()) };
                Ink::Image(picture.clone(), m.with(&back), *tiles, *smooth)
            }
            (Some(ink), _) => ink.clone(),
        };
        let alpha = if paint.ink.is_some() {
            (paint.color >> 24) as f32 / 255. * state.alpha
        } else {
            state.alpha
        };
        if bitmap != 0 {
            let mut mask = Mask::of(shapes, even, state.clip);
            if sharp {
                mask.cover
                    .iter_mut()
                    .for_each(|c| *c = if *c > 127 { 255 } else { 0 });
            }
            self.spent += (mask.w * mask.h / 8) as u64;
            let with = Lay {
                ink: &ink,
                alpha,
                filter: paint.filter.as_ref(),
                mode: paint.mode,
                clip: state.mask.as_deref(),
            };
            return self.on_bitmap(bitmap, &mask, &with);
        }
        // How faint it is does not change the picture that is kept, so that fading costs nothing.
        let (ink, alpha) = match ink {
            Ink::Color(color) => {
                let color = paint.filter.as_ref().map_or(color, |f| f.apply(color));
                let [r, g, b, a] = color;
                (Ink::Color([r, g, b, 1.]), alpha * a)
            }
            ink => (ink, alpha),
        };
        if alpha < 0.002 {
            return Ok(());
        }
        let filter = match ink {
            Ink::Color(_) => None,
            _ => paint.filter.as_ref(),
        };
        // A little more than the screen, so that a shape at its edge need not be drawn for each step.
        let room = 256;
        let whole = [-room, -room, size.0 + room, size.1 + room];
        let mut reach = [
            f32::INFINITY,
            f32::INFINITY,
            f32::NEG_INFINITY,
            f32::NEG_INFINITY,
        ];
        for p in shapes.iter().flatten() {
            reach = [
                reach[0].min(p.0),
                reach[1].min(p.1),
                reach[2].max(p.0),
                reach[3].max(p.1),
            ];
        }
        let area = cut(outer(reach), whole);
        if area[2] <= area[0] || area[3] <= area[1] {
            return Ok(());
        }
        let key = {
            let mut hash = DefaultHasher::new();
            (area[2] - area[0], area[3] - area[1], even).hash(&mut hash);
            for shape in shapes {
                shape.len().hash(&mut hash);
                for p in shape {
                    let x = ((p.0 - area[0] as f32) * 32.) as i32;
                    let y = ((p.1 - area[1] as f32) * 32.) as i32;
                    (x, y).hash(&mut hash);
                }
            }
            format!("{filter:?}").hash(&mut hash);
            match &ink {
                Ink::Color(color) => color.map(f32::to_bits).hash(&mut hash),
                // What counts is where it is on the shape, and not where that is on the screen.
                ink => describe(ink, area).hash(&mut hash),
            }
            if let Some(mask) = &state.mask {
                (area, mask.area()).hash(&mut hash);
                mask.cover.hash(&mut hash);
            }
            hash.finish()
        };
        let picture = match self.host.kept(key) {
            Some(picture) => picture,
            None => {
                let mask = Mask::of(shapes, even, area);
                let (w, h) = ((area[2] - area[0]) as usize, (area[3] - area[1]) as usize);
                self.spent += (w * h / 8) as u64;
                let mut pixels = vec![0; w * h * 4];
                let moved = Shifted(&ink, area[0], area[1]);
                moved.lay(&mut pixels, w, &mask, filter, state.mask.as_deref());
                let picture = Picture {
                    identity: picture_id(),
                    width: w as u32,
                    height: h as u32,
                    rgba: pixels.into(),
                };
                self.host.keep(key, &picture);
                picture
            }
        };
        let [x, y, r, b] = area.map(|v| v as f32 / density);
        let (w, h) = (r - x, b - y);
        self.canvas(id)?.push(Draw::Picture {
            x,
            y,
            w,
            h,
            alpha,
            picture,
        });
        Ok(())
    }

    fn on_bitmap(&mut self, id: i64, mask: &Mask, with: &Lay) -> Out<()> {
        let picture = self.picture(id)?;
        // The screen may still hold the old pixels, and then there are two of them.
        if Arc::strong_count(&picture.rgba) > 1 {
            let size = picture.rgba.len();
            self.charge(size)?;
            self.heap.used -= size;
        }
        let Own::Picture(picture) = self.own_mut(id)? else {
            return Err(BAD.into());
        };
        let wide = picture.width as usize;
        if lay(Arc::make_mut(&mut picture.rgba), wide, mask, with) {
            picture.identity = picture_id();
        }
        Ok(())
    }

    pub(super) fn draw_path(&mut self, id: i64, path: &Path, paint: &Paint) -> Out<()> {
        self.spent += path.parts.len() as u64 * 4;
        let m = self.canvas(id)?.matrix();
        if paint.style != 1 {
            self.lay_shapes(id, &closed(path, &m), path.even, paint, false)?;
        }
        if paint.style == 0 {
            return Ok(());
        }
        let lines = path.flat(&m);
        let count: usize = lines.iter().map(|l| l.0.len()).sum();
        let width = (paint.pen.width * m.scale()).max(1.);
        let canvas = self.canvas(id)?;
        let straight = path
            .parts
            .iter()
            .all(|p| matches!(p, Part::Move(_) | Part::Line(_) | Part::Close));
        if straight && canvas.is_plain(paint) && width < 2. * canvas.density && count <= 200 {
            for (line, closed) in &lines {
                let ends = line
                    .iter()
                    .zip(line[1..].iter().chain(closed.then_some(&line[0])));
                for (a, b) in ends {
                    self.list_line(id, *a, *b, width, paint)?;
                }
            }
            return Ok(());
        }
        let pen = Pen { width, ..paint.pen };
        self.spent += count as u64 * 8;
        self.lay_shapes(id, &stroke(&lines, &pen), false, paint, false)
    }

    /// A line between two places on the screen.
    fn list_line(&mut self, id: i64, a: Point, b: Point, width: f32, paint: &Paint) -> Out<()> {
        let canvas = self.canvas(id)?;
        let k = 1. / canvas.density;
        let color = filtered(faint(paint.color, canvas.state.alpha), paint);
        canvas.push(Draw::Line {
            x: a.0 * k,
            y: a.1 * k,
            x2: b.0 * k,
            y2: b.1 * k,
            width: width * k,
            color,
        });
        Ok(())
    }

    pub(super) fn draw_line(&mut self, id: i64, p: [f32; 4], paint: &Paint) -> Out<()> {
        let canvas = self.canvas(id)?;
        let m = canvas.matrix();
        let (a, b) = (m.map((p[0], p[1])), m.map((p[2], p[3])));
        let width = (paint.pen.width * m.scale()).max(1.);
        let upright = a.0 == b.0 || a.1 == b.1;
        if canvas.is_plain(paint) && upright && paint.pen.cap != 1 {
            // A box has sharper ends than a line.
            let more = if paint.pen.cap == 2 { width / 2. } else { 0. };
            let (x, y) = (a.0.min(b.0), a.1.min(b.1));
            let (x2, y2) = (a.0.max(b.0), a.1.max(b.1));
            let half = width / 2.;
            let area = if a.1 == b.1 {
                [x - more, y - half, x2 + more, y2 + half]
            } else {
                [x - half, y - more, x2 + half, y2 + more]
            };
            let color = filtered(faint(paint.color, canvas.state.alpha), paint);
            canvas.push_rect(area, 0., color);
            return Ok(());
        }
        if canvas.is_plain(paint) {
            return self.list_line(id, a, b, width, paint);
        }
        let pen = Pen { width, ..paint.pen };
        let shapes = stroke(&[(vec![a, b], false)], &pen);
        self.lay_shapes(id, &shapes, false, paint, false)
    }

    /// A box with round corners, or an ellipse if the radii are as large as that.
    pub(super) fn draw_box(
        &mut self,
        id: i64,
        area: [f32; 4],
        radii: (f32, f32),
        paint: &Paint,
    ) -> Out<()> {
        let canvas = self.canvas(id)?;
        let m = canvas.matrix();
        let [l, t, r, b] = area;
        let (rx, ry) = (radii.0.min((r - l) / 2.), radii.1.min((b - t) / 2.));
        let even = (rx * m.0[0] - ry * m.0[4]).abs() < 0.6;
        if canvas.is_plain(paint) && even {
            let color = filtered(faint(paint.color, canvas.state.alpha), paint);
            let on = m.bounds(area);
            let radius = rx * m.0[0];
            if paint.style != 1 {
                canvas.push_rect(on, radius, color);
            }
            if paint.style != 0 {
                let width = (paint.pen.width * m.scale()).max(1.);
                canvas.push_outline(on, radius, width, color);
            }
            return Ok(());
        }
        let mut path = Path::default();
        if rx <= 0. || ry <= 0. {
            path.rect(area, false);
        } else {
            path.round_rect(area, [rx, ry, rx, ry, rx, ry, rx, ry], false);
        }
        if paint.style == 0 && paint.flags & 64 == 0 && rx <= 0. && m.is_straight() {
            let shapes = closed(&path, &m);
            return self.lay_shapes(id, &shapes, false, paint, true);
        }
        self.draw_path(id, &path, paint)
    }

    pub(super) fn draw_color(&mut self, id: i64, color: u32, mode: i32) -> Out<()> {
        let canvas = self.canvas(id)?;
        let [l, t, r, b] = canvas.state.clip;
        let on = [l, t, r, b].map(|v| v as f32);
        if matches!(canvas.target, Target::List) {
            if mode != 0 && mode != 2 {
                let color = faint(color, canvas.state.alpha);
                canvas.push_rect(on, 0., color);
            }
            return Ok(());
        }
        let bitmap = canvas.bitmap();
        let state = canvas.state.clone();
        let mask = Mask {
            x: l,
            y: t,
            w: (r - l) as usize,
            h: (b - t) as usize,
            cover: vec![255; ((r - l) * (b - t)).max(0) as usize],
        };
        self.spent += (mask.cover.len() / 16) as u64;
        let ink = Ink::Color(rgba(color));
        let with = Lay {
            ink: &ink,
            alpha: state.alpha,
            filter: None,
            mode,
            clip: state.mask.as_deref(),
        };
        self.on_bitmap(bitmap, &mask, &with)
    }

    /// Draws a part of a picture into a box.
    pub(super) fn draw_picture(
        &mut self,
        id: i64,
        picture: &Picture,
        from: [f32; 4],
        to: [f32; 4],
        paint: &Paint,
    ) -> Out<()> {
        let (pw, ph) = (picture.width as f32, picture.height as f32);
        let (fw, fh) = (from[2] - from[0], from[3] - from[1]);
        let (tw, th) = (to[2] - to[0], to[3] - to[1]);
        if fw <= 0. || fh <= 0. || tw <= 0. || th <= 0. {
            return Ok(());
        }
        let mut paint = Paint {
            ink: None,
            ..paint.clone()
        };
        let alpha = (paint.color >> 24) as f32 / 255.;
        let canvas = self.canvas(id)?;
        if canvas.is_plain(&paint) {
            let (m, density) = (canvas.matrix(), canvas.density);
            let alpha = alpha * canvas.state.alpha;
            if alpha < 0.002 {
                return Ok(());
            }
            let picture = self.host.tinted(picture, paint.filter.as_ref());
            // The whole picture is drawn, and cut to the part that is wanted.
            let (kx, ky) = (tw / fw, th / fh);
            let whole = [
                to[0] - from[0] * kx,
                to[1] - from[1] * ky,
                to[0] + (pw - from[0]) * kx,
                to[1] + (ph - from[1]) * ky,
            ];
            let part = from[0] > 0.01 || from[1] > 0.01 || fw < pw - 0.01 || fh < ph - 0.01;
            let canvas = self.canvas(id)?;
            let before = canvas.state.clip;
            if part {
                canvas.clip(to);
            }
            let [x, y, r, b] = m.bounds(whole).map(|v| v / density);
            let (w, h) = (r - x, b - y);
            let [left, top, right, low] = canvas.reach().map(|v| v / density);
            if x >= right || y >= low || r <= left || b <= top {
                canvas.state.clip = before;
                return Ok(());
            }
            canvas.push(Draw::Picture {
                x,
                y,
                w,
                h,
                alpha: alpha.min(1.),
                picture,
            });
            canvas.state.clip = before;
            return Ok(());
        }
        let (kx, ky) = (tw / fw, th / fh);
        let place = Matrix([kx, 0., to[0] - from[0] * kx, 0., ky, to[1] - from[1] * ky]);
        let m = canvas.matrix();
        // Pixels that stay as large as they are need no mixing.
        let same = (m.0[0] * kx - 1.).abs() < 1e-3 && (m.0[4] * ky - 1.).abs() < 1e-3;
        let smooth = paint.flags & SMOOTH != 0 && !(same && m.is_straight());
        paint.ink = Some(Ink::Image(picture.clone(), place, [0, 0], smooth));
        let mut path = Path::default();
        path.rect(to, false);
        let shapes = closed(&path, &m);
        self.lay_shapes(id, &shapes, false, &paint, paint.flags & 64 == 0)
    }

    pub(super) fn text_width(&self, text: &str, spec: i64) -> Out<f32> {
        let paint = self.paint(spec, 0)?;
        Ok(self.wide(text, &paint))
    }

    pub(super) fn wide(&self, text: &str, paint: &Paint) -> f32 {
        let density = self.host.screen.density;
        let plain = self
            .host
            .measure
            .width(text, paint.size / density, paint.flags & BOLD != 0);
        let spaces = paint.spacing * paint.size * text.chars().count() as f32;
        plain * density * paint.stretch + spaces
    }

    pub(super) fn draw_text(&mut self, id: i64, text: &str, at: Point, paint: &Paint) -> Out<()> {
        if text.is_empty() || paint.size < 0.5 {
            return Ok(());
        }
        self.spent += text.len() as u64 * 8;
        let wide = self.wide(text, paint);
        let x = at.0 - wide * [0., 0.5, 1.][(paint.align.clamp(0, 2)) as usize];
        let y = at.1;
        for (flag, below) in [(UNDERLINE, 0.11), (STRIKE, -0.28)] {
            if paint.flags & flag != 0 {
                let (top, high) = (y + below * paint.size, (paint.size / 18.).max(1.));
                self.draw_box(id, [x, top, x + wide, top + high], (0., 0.), paint)?;
            }
        }
        let canvas = self.canvas(id)?;
        let m = canvas.matrix();
        let even = (m.0[0] - m.0[4]).abs() < 0.01 * m.0[0].abs();
        let plain = paint.flags & ITALIC == 0 && paint.style != 1 && paint.stretch == 1.;
        if canvas.is_plain(paint) && even && plain {
            let (k, (x, y)) = (1. / canvas.density, m.map((x, y)));
            let color = filtered(faint(paint.color, canvas.state.alpha), paint);
            let size = paint.size * m.0[0] * k;
            let reach = (y - paint.size * m.0[4] * 1.3, y + paint.size * m.0[4] * 0.5);
            let clip = canvas.state.clip;
            // Text that is out of sight costs nothing.
            if reach.1 >= clip[1] as f32 && reach.0 <= clip[3] as f32 && color >> 24 != 0 {
                canvas.push(Draw::Text {
                    x: x * k,
                    baseline: y * k,
                    size,
                    bold: paint.flags & BOLD != 0,
                    spacing: paint.spacing * size,
                    color,
                    text: text.into(),
                });
            }
            return Ok(());
        }
        let path = self.text_path(text, (x, y), paint);
        self.draw_path(id, &path, paint)
    }

    /// The outlines of letters.
    fn text_path(&self, text: &str, (x, y): Point, paint: &Paint) -> Path {
        let density = self.host.screen.density;
        let bold = paint.flags & BOLD != 0;
        let lean = if paint.flags & ITALIC != 0 { -0.21 } else { 0. };
        let mut path = Path::default();
        let mut left = x;
        let pieces: Vec<&str> = if paint.spacing.abs() < 1e-3 {
            vec![text]
        } else {
            text.split_inclusive(|_| true).collect()
        };
        for piece in pieces {
            let m = Matrix([
                density * paint.stretch,
                density * lean,
                left,
                0.,
                density,
                y,
            ]);
            for line in self.host.measure.outline(piece, paint.size / density, bold) {
                for (i, &(x, y)) in line.iter().enumerate() {
                    let p = m.map((x, y));
                    path.add(if i == 0 { Part::Move(p) } else { Part::Line(p) });
                }
                path.add(Part::Close);
            }
            left += self.wide(piece, paint);
        }
        path
    }

    pub(super) fn outline_of(&self, text: &str, at: Point, spec: i64) -> Out<Path> {
        let paint = self.paint(spec, 0)?;
        Ok(self.text_path(text, at, &paint))
    }
}

/// An ink whose place is counted from another corner.
struct Shifted<'a>(&'a Ink, i32, i32);

impl Shifted<'_> {
    fn lay(
        &self,
        pixels: &mut [u8],
        w: usize,
        mask: &Mask,
        filter: Option<&Filter>,
        clip: Option<&Mask>,
    ) {
        let to = Matrix([1., 0., self.1 as f32, 0., 1., self.2 as f32]);
        let ink = match self.0 {
            Ink::Color(color) => Ink::Color(*color),
            Ink::Blend(kind, m, stops, tile) => {
                Ink::Blend(*kind, m.with(&to), stops.clone(), *tile)
            }
            Ink::Image(picture, m, tiles, smooth) => {
                Ink::Image(picture.clone(), m.with(&to), *tiles, *smooth)
            }
        };
        let back = |mask: &Mask| Mask {
            x: mask.x - self.1,
            y: mask.y - self.2,
            ..mask.clone()
        };
        let clip = clip.map(back);
        let with = Lay {
            ink: &ink,
            alpha: 1.,
            filter,
            mode: OVER,
            clip: clip.as_ref(),
        };
        lay(pixels, w, &back(mask), &with);
    }
}

/// Everything that makes an ink look as it does on an area, as text to compare.
fn describe(ink: &Ink, area: Box4) -> String {
    let place = |m: &Matrix, fine: f32| {
        let (x, y) = (area[0] as f32, area[1] as f32);
        let [a, b, c, d, e, f] = m.0;
        // Far from the corner of the screen numbers are less exact.
        let moved = [a * x + b * y + c, d * x + e * y + f].map(|v| (v * fine).round() as i64);
        format!("{:?} {moved:?}", [a, b, d, e])
    };
    match ink {
        Ink::Image(picture, m, tiles, smooth) => {
            let at = place(m, 64.);
            format!("{} {at} {tiles:?} {smooth}", picture.identity)
        }
        Ink::Blend(kind, m, stops, tile) => {
            format!("{kind} {} {stops:?} {tile}", place(m, 2048.))
        }
        ink => format!("{ink:?}"),
    }
}

fn filtered_pixel(filter: &Filter, p: [u8; 4]) -> [u8; 4] {
    let color = filter.apply(p.map(|v| f32::from(v) / 255.));
    color.map(|v| (v * 255. + 0.5) as u8)
}

fn filtered(color: u32, paint: &Paint) -> u32 {
    let Some(filter) = &paint.filter else {
        return color;
    };
    let [r, g, b, a] = filter.apply(rgba(color)).map(|v| (v * 255. + 0.5) as u8);
    u32::from_be_bytes([a, r, g, b])
}

impl Canvas {
    fn push_rect(&mut self, [l, t, r, b]: [f32; 4], radius: f32, color: u32) {
        let clip = self.state.clip;
        let seen =
            l < clip[2] as f32 && t < clip[3] as f32 && r > clip[0] as f32 && b > clip[1] as f32;
        if color >> 24 == 0 || r <= l || b <= t || !seen {
            return;
        }
        let k = 1. / self.density;
        self.push(Draw::Rect {
            x: l * k,
            y: t * k,
            w: (r - l) * k,
            h: (b - t) * k,
            radius: radius * k,
            color,
        });
    }

    /// A box with a soft edge, in pixels. False if the list cannot say this.
    pub fn push_shadow(&mut self, area: [f32; 4], radius: f32, soft: f32, paint: &Paint) -> bool {
        if !self.is_plain(paint) {
            return false;
        }
        let color = filtered(faint(paint.color, self.state.alpha), paint);
        let [l, t, r, b] = area;
        let clip = self.state.clip.map(|v| v as f32);
        let seen =
            l - soft < clip[2] && t - soft < clip[3] && r + soft > clip[0] && b + soft > clip[1];
        if color >> 24 > 0 && seen && r > l && b > t {
            let k = 1. / self.density;
            self.push(Draw::Shadow {
                x: l * k,
                y: t * k,
                w: (r - l) * k,
                h: (b - t) * k,
                radius: radius * k,
                soft: soft.max(0.5) * k,
                color,
            });
        }
        true
    }

    fn push_outline(&mut self, [l, t, r, b]: [f32; 4], radius: f32, width: f32, color: u32) {
        if color >> 24 == 0 {
            return;
        }
        let k = 1. / self.density;
        // Half of the line is outside of the shape.
        let half = width / 2.;
        self.push(Draw::Outline {
            x: (l - half) * k,
            y: (t - half) * k,
            w: (r - l + width).max(0.) * k,
            h: (b - t + width).max(0.) * k,
            radius: if radius > 0. { (radius + half) * k } else { 0. },
            width: width * k,
            color,
        });
    }
}

impl Default for Paint {
    fn default() -> Self {
        Self {
            color: 0xff00_0000,
            style: 0,
            pen: Pen {
                width: 0.,
                cap: 0,
                join: 0,
                miter: 4.,
            },
            size: 12.,
            flags: SMOOTH,
            align: 0,
            mode: OVER,
            stretch: 1.,
            spacing: 0.,
            filter: None,
            ink: None,
        }
    }
}

impl Host {
    /// A shape that was drawn in this or in the last frame.
    pub(super) fn kept(&mut self, key: u64) -> Option<Picture> {
        let frame = self.frames;
        let kept = self.shapes.get_mut(&key)?;
        kept.used = frame;
        Some(kept.picture.clone())
    }

    pub(super) fn keep(&mut self, key: u64, picture: &Picture) {
        self.shape_bytes += picture.rgba.len();
        if self.shape_bytes > KEPT {
            let now = self.frames;
            self.shapes.retain(|_, kept| kept.used + 1 >= now);
            self.shape_bytes = self.shapes.values().map(|k| k.picture.rgba.len()).sum();
            if self.shape_bytes > KEPT {
                self.shapes.clear();
                self.shape_bytes = 0;
            }
        }
        let kept = Kept {
            picture: picture.clone(),
            used: self.frames,
        };
        self.shapes.insert(key, kept);
    }

    /// A picture in other colours.
    fn tinted(&mut self, picture: &Picture, filter: Option<&Filter>) -> Picture {
        let Some(filter) = filter else {
            return picture.clone();
        };
        let mut hash = DefaultHasher::new();
        (picture.identity, format!("{filter:?}")).hash(&mut hash);
        let key = hash.finish();
        if let Some(known) = self.kept(key) {
            return known;
        }
        let mut pixels = picture.rgba.to_vec();
        // Pictures that get a tint mostly are signs of one colour, so the last answer often holds again.
        let mut last = ([0; 4], filtered_pixel(filter, [0; 4]));
        for p in pixels.as_chunks_mut::<4>().0 {
            if *p != last.0 {
                last = (*p, filtered_pixel(filter, *p));
            }
            *p = last.1;
        }
        let new = Picture {
            identity: picture_id(),
            rgba: pixels.into(),
            ..*picture
        };
        self.keep(key, &new);
        new
    }
}
