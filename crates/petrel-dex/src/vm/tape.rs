// SPDX-License-Identifier: GPL-3.0-or-later
//! What was drawn, to be drawn again: `android.graphics.Picture`, `RenderNode`, and the layers of a
//! canvas. It keeps no objects of the app, so that playing it runs none of the app's code.
use super::canvas::{Paint, Target, rgba};
use super::path::{Matrix, Path, Point};
use super::raster::{Filter, Ink};
use super::*;
use crate::picture_id;
use std::hash::{DefaultHasher, Hash, Hasher};
use std::sync::Mutex;

/// How many things one tape may hold, and how many one may bring to the screen with all that is in it.
const MOST: usize = 200_000;
/// How far to each side the edge of something blurred is soft, as a part of the blur's radius.
const EDGE: f32 = 1.3;
/// How deep tapes may play each other.
const DEEP: usize = 64;

pub(super) enum What {
    Path(Path),
    Line([f32; 4]),
    Box([f32; 4], (f32, f32)),
    /// The whole canvas in the paint's colour.
    Color,
    /// A part of a picture, and where it goes.
    Picture(Picture, [f32; 4], [f32; 4]),
    Text(String, Point),
    /// Another thing out of focus, by this much.
    Soft(Arc<Thing>, f32),
    Cast(Box<Cast>),
}

/// The shadow of something that is higher than what is below it.
pub(super) struct Cast {
    pub path: Option<Path>,
    pub area: [f32; 4],
    pub radius: f32,
    pub high: f32,
    /// What the light of everything around leaves dark, and what the lamp does.
    pub colors: [u32; 2],
}

pub(super) struct Thing {
    pub what: What,
    pub paint: Paint,
}

#[derive(Clone)]
pub(super) enum Op {
    Save,
    Restore,
    Fade(f32),
    Concat(Matrix),
    /// Counted from where the tape is played.
    Matrix(Matrix),
    Clip([f32; 4]),
    ClipPath(Arc<Path>, bool),
    Layer(Option<[f32; 4]>, Arc<Paint>),
    Draw(Arc<Thing>),
    Play(Arc<Vec<Self>>),
    Node(Shared),
}

/// A node may be changed after another tape has begun to play it.
pub(super) type Shared = Arc<Mutex<Node>>;

/// What `android.graphics.RenderNode` is made of.
#[derive(Clone)]
pub(super) struct Node {
    pub ops: Arc<Vec<Op>>,
    /// Changes with everything else here.
    pub stamp: u64,
    pub m: Matrix,
    pub alpha: f32,
    pub clip: Option<[f32; 4]>,
    pub shape: Option<Arc<Path>>,
    pub size: [f32; 2],
    /// How the node as a whole is laid on what is below it.
    pub layer: Option<Arc<Paint>>,
    pub effects: Arc<[Effect]>,
    /// What lies under it, and is not cut with it.
    pub shade: Arc<Vec<Op>>,
}

pub(super) enum Effect {
    Blur(f32, f32),
    Move(f32, f32),
    Colors(Filter),
}

impl Default for Node {
    fn default() -> Self {
        Self {
            ops: Arc::default(),
            stamp: picture_id(),
            m: Matrix::ONE,
            alpha: 1.,
            clip: None,
            shape: None,
            size: [0.; 2],
            layer: None,
            effects: Arc::new([]),
            shade: Arc::default(),
        }
    }
}

impl Node {
    pub fn weight(&self) -> usize {
        self.ops.len() * (size_of::<Op>() + 160)
    }
}

/// What may still be played.
pub(super) struct Room {
    level: usize,
    things: usize,
}

impl Room {
    pub fn new() -> Self {
        Self {
            level: 0,
            things: MOST,
        }
    }
}

/// How many tapes play each other at most.
pub(super) fn levels(ops: &[Op], most: usize) -> usize {
    let inner = ops.iter().filter_map(|op| match op {
        Op::Play(ops) if most > 0 => Some(levels(ops, most - 1)),
        _ => None,
    });
    1 + inner.max().unwrap_or(0)
}

/// Whether a list for the screen can show this without a picture in between.
fn is_simple(ops: &[Op], deep: usize) -> bool {
    let over = |p: &Paint| matches!(p.mode, 1..=3);
    ops.iter().all(|op| match op {
        Op::Draw(thing) => over(&thing.paint),
        Op::Play(ops) => deep == 0 || is_simple(ops, deep - 1),
        Op::Node(node) => {
            let (ops, layer) = {
                let node = look(node);
                (node.ops.clone(), node.layer.clone())
            };
            layer.is_none_or(|p| over(&p)) && (deep == 0 || is_simple(&ops, deep - 1))
        }
        _ => true,
    })
}

pub(super) fn look(node: &Shared) -> std::sync::MutexGuard<'_, Node> {
    node.lock()
        .unwrap_or_else(std::sync::PoisonError::into_inner)
}

fn bits(values: &[f32], hash: &mut impl Hasher) {
    values.iter().for_each(|v| v.to_bits().hash(hash));
}

/// Tells two tapes apart by what they draw.
fn mark(ops: &[Op], deep: usize, hash: &mut DefaultHasher) {
    for op in ops {
        std::mem::discriminant(op).hash(hash);
        match op {
            Op::Save | Op::Restore => (),
            Op::Fade(alpha) => alpha.to_bits().hash(hash),
            Op::Concat(m) | Op::Matrix(m) => bits(&m.0, hash),
            Op::Clip(area) => bits(area, hash),
            Op::ClipPath(path, outside) => {
                outside.hash(hash);
                format!("{:?}{}", path.parts, path.even).hash(hash);
            }
            Op::Layer(area, paint) => {
                bits(&area.unwrap_or_default(), hash);
                paint.mark(hash);
            }
            Op::Draw(thing) => {
                thing.paint.mark(hash);
                std::mem::discriminant(&thing.what).hash(hash);
                match &thing.what {
                    What::Path(path) => format!("{:?}{}", path.parts, path.even).hash(hash),
                    What::Line(p) => bits(p, hash),
                    What::Box(p, radii) => {
                        bits(p, hash);
                        bits(&[radii.0, radii.1], hash);
                    }
                    What::Color => (),
                    What::Picture(picture, from, to) => {
                        picture.identity.hash(hash);
                        bits(from, hash);
                        bits(to, hash);
                    }
                    What::Text(text, at) => {
                        text.hash(hash);
                        bits(&[at.0, at.1], hash);
                    }
                    What::Soft(thing, by) => {
                        by.to_bits().hash(hash);
                        mark(&[Op::Draw(thing.clone())], deep, hash);
                    }
                    What::Cast(cast) => {
                        let path = cast.path.as_ref().map(|p| &p.parts);
                        format!("{path:?}{:?}", cast.colors).hash(hash);
                        bits(&cast.area, hash);
                        bits(&[cast.radius, cast.high], hash);
                    }
                }
            }
            Op::Play(ops) if deep > 0 => mark(ops, deep - 1, hash),
            Op::Node(node) => {
                let (stamp, ops) = {
                    let node = look(node);
                    (node.stamp, node.ops.clone())
                };
                stamp.hash(hash);
                if deep > 0 {
                    mark(&ops, deep - 1, hash);
                }
            }
            Op::Play(_) => (),
        }
    }
}

impl Vm {
    /// Draws a thing, or keeps it if the canvas remembers.
    pub(super) fn put(&mut self, id: i64, thing: Thing) -> Out<()> {
        let canvas = self.canvas(id)?;
        if canvas.remembers() {
            if matches!(thing.what, What::Color) {
                canvas.hide(&thing.paint);
            }
            canvas.record(|| Op::Draw(Arc::new(thing)));
            return Ok(());
        }
        self.draw(id, &thing)
    }

    fn draw(&mut self, id: i64, Thing { what, paint }: &Thing) -> Out<()> {
        match what {
            What::Path(path) => self.draw_path(id, path, paint),
            What::Line(p) => self.draw_line(id, *p, paint),
            What::Box(area, radii) => self.draw_box(id, *area, *radii, paint),
            What::Color => self.draw_color(id, paint.color, paint.mode),
            What::Picture(picture, from, to) => self.draw_picture(id, picture, *from, *to, paint),
            What::Text(text, at) => self.draw_text(id, text, *at, paint),
            What::Soft(thing, by) => self.draw_soft(id, thing, *by),
            What::Cast(cast) => self.draw_cast(id, cast),
        }
    }

    fn draw_soft(&mut self, id: i64, thing: &Arc<Thing>, by: f32) -> Out<()> {
        let paint = &thing.paint;
        let canvas = self.canvas(id)?;
        let m = canvas.matrix();
        let area = match &thing.what {
            What::Box(area, radii) => {
                let soft = by * m.scale() * EDGE;
                let radius = radii.0.min((area[2] - area[0]) / 2.) * m.scale();
                let even = (radii.0 - radii.1).abs() < 0.6 && paint.style == 0;
                if even && canvas.push_shadow(m.bounds(*area), radius, soft, paint) {
                    return Ok(());
                }
                *area
            }
            What::Path(path) => path.bounds(),
            What::Line(p) => [
                p[0].min(p[2]),
                p[1].min(p[3]),
                p[0].max(p[2]),
                p[1].max(p[3]),
            ],
            What::Picture(_, _, to) => *to,
            What::Text(text, (x, y)) => {
                let wide = self.wide(text, paint);
                [
                    x - wide,
                    y - paint.size * 1.2,
                    x + wide,
                    y + paint.size * 0.5,
                ]
            }
            What::Color | What::Soft(..) | What::Cast(_) => return self.draw(id, thing),
        };
        let pen = if paint.style == 0 && !matches!(thing.what, What::Line(_)) {
            1.
        } else {
            paint.pen.width + 1.
        };
        let area = [area[0] - pen, area[1] - pen, area[2] + pen, area[3] + pen];
        let (ops, how) = ([Op::Draw(thing.clone())], [Effect::Blur(by, by)]);
        self.lay_picture(
            id,
            &ops,
            m.bounds(area),
            &Paint::default(),
            &how,
            &mut Room::new(),
        )
    }

    /// As on Android there are two lights: a dim one all around, and a wide lamp above the top of the
    /// screen, which makes shadows fall down and grow with the height.
    fn draw_cast(&mut self, id: i64, cast: &Cast) -> Out<()> {
        let density = self.host.screen.density;
        let canvas = self.canvas(id)?;
        let m = canvas.matrix();
        let scale = m.scale();
        let [l, t, r, b] = m.bounds(cast.area);
        let lamp = 600. * density;
        let high = cast.high.clamp(0., lamp / 2.);
        let part = high / (lamp - high);
        let middle = ((l + r) / 2., (t + b) / 2.);
        let light = canvas.size.0 as f32 / 2.;
        let fall = (
            ((middle.0 - light) * part).round(),
            (middle.1 * part).round(),
        );
        let shapes = [
            (cast.colors[0], high * 0.25, high * 0.5, (0., 0.)),
            (cast.colors[1], 0., 800. * density * part, fall),
        ];
        for (i, (color, wider, soft, (x, y))) in shapes.into_iter().enumerate() {
            let grow = if i == 0 { 0. } else { part / 2. };
            let (gx, gy) = ((r - l) * grow + wider, (b - t) * grow + wider);
            let area = [l - gx + x, t - gy + y, r + gx + x, b + gy + y];
            let paint = Paint {
                color,
                ..Paint::default()
            };
            if color >> 24 == 0 {
                continue;
            }
            let radius = cast.radius * scale * (1. + 2. * grow);
            let canvas = self.canvas(id)?;
            if cast.path.is_none() && canvas.push_shadow(area, radius, soft, &paint) {
                continue;
            }
            let mut path = Path::default();
            let to = if let Some(own) = &cast.path {
                path = own.clone();
                m
            } else if radius > 0. {
                path.round_rect(area, [radius; 8], false);
                Matrix::ONE
            } else {
                path.rect(area, false);
                Matrix::ONE
            };
            let canvas = self.canvas(id)?;
            canvas.save();
            if cast.path.is_some() {
                // Around its own middle, and then to where the light lets it fall.
                let k = 1. + 2. * grow;
                let about = Matrix([
                    k,
                    0.,
                    middle.0 * (1. - k) + x,
                    0.,
                    k,
                    middle.1 * (1. - k) + y,
                ]);
                canvas.set_matrix(about.with(&to));
            } else {
                canvas.set_matrix(to);
            }
            let (what, by) = (
                What::Path(path),
                soft / EDGE / self.canvas(id)?.matrix().scale(),
            );
            let drawn = self.draw_soft(id, &Arc::new(Thing { what, paint }), by);
            self.canvas(id)?.restore();
            drawn?;
        }
        Ok(())
    }

    /// Draws what a tape holds, where the canvas is now.
    pub(super) fn play(&mut self, id: i64, ops: &Arc<Vec<Op>>, room: &mut Room) -> Out<()> {
        let canvas = self.canvas(id)?;
        if canvas.remembers() {
            canvas.record(|| Op::Play(ops.clone()));
            return Ok(());
        }
        self.run_tape(id, ops, room)
    }

    fn run_tape(&mut self, id: i64, ops: &[Op], room: &mut Room) -> Out<()> {
        if room.level >= DEEP || ops.is_empty() {
            return Ok(());
        }
        room.level += 1;
        let canvas = self.canvas(id)?;
        let base = canvas.matrix();
        canvas.save();
        let depth = canvas.depth();
        for op in ops {
            if room.things == 0 {
                break;
            }
            room.things -= 1;
            self.spent += 1;
            match op {
                Op::Draw(thing) => {
                    let canvas = self.canvas(id)?;
                    if canvas.remembers() {
                        canvas.record(|| op.clone());
                    } else {
                        self.draw(id, thing)?;
                    }
                }
                Op::Restore if self.canvas(id)?.depth() > depth => {
                    self.restore(id, room)?;
                }
                Op::Restore => (),
                Op::Play(ops) => self.play(id, ops, room)?,
                Op::Node(node) => self.play_node(id, node, room)?,
                Op::Layer(area, paint) => self.canvas(id)?.save_layer(*area, paint),
                Op::Save => {
                    self.canvas(id)?.save();
                }
                Op::Fade(alpha) => self.canvas(id)?.fade(*alpha),
                Op::Concat(m) => self.canvas(id)?.concat(m),
                Op::Matrix(m) => self.canvas(id)?.set_matrix(base.with(m)),
                Op::Clip(area) => {
                    self.canvas(id)?.clip(*area);
                }
                Op::ClipPath(path, outside) => {
                    self.canvas(id)?.clip_path(path, *outside);
                }
            }
        }
        while self.canvas(id)?.depth() >= depth {
            self.restore(id, room)?;
        }
        room.level -= 1;
        Ok(())
    }

    /// Goes back to what was saved last. If that began a layer, the layer is laid on the canvas now.
    pub(super) fn restore(&mut self, id: i64, room: &mut Room) -> Out<bool> {
        let canvas = self.canvas(id)?;
        let Some(layer) = canvas.end_layer() else {
            return Ok(canvas.restore());
        };
        let paint = &layer.paint;
        let alpha = paint.alpha();
        if matches!(paint.mode, 1..=3) && paint.filter.is_none() && is_simple(&layer.ops, DEEP) {
            let canvas = self.canvas(id)?;
            canvas.save();
            canvas.fade(alpha);
            self.run_tape(id, &layer.ops, room)?;
            self.canvas(id)?.restore();
            return Ok(true);
        }
        self.lay_picture(id, &layer.ops, layer.area, paint, &[], room)?;
        Ok(true)
    }

    /// Draws a node, which is where its own matrix says.
    pub(super) fn play_node(&mut self, id: i64, node: &Shared, room: &mut Room) -> Out<()> {
        let canvas = self.canvas(id)?;
        if canvas.remembers() {
            canvas.record(|| Op::Node(node.clone()));
            return Ok(());
        }
        let node = look(node).clone();
        if node.alpha <= 0. || node.ops.is_empty() || room.level >= DEEP {
            return Ok(());
        }
        canvas.save();
        let depth = canvas.depth();
        canvas.concat(&node.m);
        if !node.shade.is_empty() {
            canvas.save();
            canvas.fade(node.alpha);
            self.run_tape(id, &node.shade, room)?;
            self.canvas(id)?.restore();
        }
        let canvas = self.canvas(id)?;
        if let Some(path) = &node.shape {
            canvas.clip_path(path, false);
        }
        if node.effects.is_empty() {
            if let Some(paint) = &node.layer {
                canvas.save_layer(node.clip, paint);
            }
            canvas.fade(node.alpha);
            if let Some(area) = node.clip {
                canvas.clip(area);
            }
            self.run_tape(id, &node.ops, room)?;
        } else {
            let area = node.clip.unwrap_or([0., 0., node.size[0], node.size[1]]);
            let mut paint = node
                .layer
                .as_deref()
                .map_or_else(Paint::default, Clone::clone);
            paint.color = ((paint.alpha() * node.alpha * 255. + 0.5) as u32) << 24;
            let area = canvas.matrix().bounds(area);
            self.lay_picture(id, &node.ops, area, &paint, &node.effects, room)?;
        }
        while self.canvas(id)?.depth() >= depth {
            self.restore(id, room)?;
        }
        Ok(())
    }

    /// Draws a tape on a picture of its own, and that on the canvas. `area` is in pixels of the canvas.
    fn lay_picture(
        &mut self,
        id: i64,
        ops: &[Op],
        area: [f32; 4],
        paint: &Paint,
        effects: &[Effect],
        room: &mut Room,
    ) -> Out<()> {
        let canvas = self.canvas(id)?;
        let (m, scale) = (canvas.matrix(), canvas.matrix().scale());
        let reach = canvas.reach();
        let mut wide = [0f32; 2];
        for effect in effects {
            match effect {
                Effect::Blur(x, y) => wide = [wide[0] + x * scale * 1.5, wide[1] + y * scale * 1.5],
                Effect::Move(x, y) => wide = [wide[0] + x.abs(), wide[1] + y.abs()],
                Effect::Colors(_) => (),
            }
        }
        // Nothing outside of the canvas is seen, but it may be blurred into what is.
        let [l, t, r, b] = [
            area[0].max(reach[0] - wide[0]).floor(),
            area[1].max(reach[1] - wide[1]).floor(),
            area[2].min(reach[2] + wide[0]).ceil(),
            area[3].min(reach[3] + wide[1]).ceil(),
        ];
        let (x, y) = (l - wide[0].ceil(), t - wide[1].ceil());
        let (w, h) = (r + wide[0].ceil() - x, b + wide[1].ceil() - y);
        if r <= l || b <= t || w * h > (8 << 20) as f32 {
            return Ok(());
        }
        let mut hash = DefaultHasher::new();
        mark(ops, DEEP, &mut hash);
        let moved = Matrix([1., 0., -x, 0., 1., -y]).with(&m);
        bits(&moved.0, &mut hash);
        bits(&[w, h], &mut hash);
        for effect in effects {
            match effect {
                Effect::Blur(x, y) => bits(&[1., *x, *y], &mut hash),
                Effect::Move(x, y) => bits(&[2., *x, *y], &mut hash),
                Effect::Colors(filter) => format!("{filter:?}").hash(&mut hash),
            }
        }
        let key = hash.finish();
        let picture = if let Some(known) = self.host.kept(key) {
            known
        } else {
            let size = (w as i32, h as i32);
            let bytes = size.0 as usize * size.1 as usize * 4;
            let blank = Picture {
                identity: picture_id(),
                width: size.0 as u32,
                height: size.1 as u32,
                rgba: vec![0; bytes].into(),
            };
            let own = self.peer(Own::Picture(blank))?;
            let density = self.host.screen.density;
            let mut canvas = canvas::Canvas::new(Target::Bitmap(own), size, density);
            canvas.set_matrix(moved);
            let to = self.peer(Own::Canvas(Box::new(canvas)))?;
            self.run_tape(to, ops, room)?;
            let mut picture = self.picture(own)?.clone();
            // The object is of no use any more, and its pixels need not wait for the next clean-up.
            if let Own::Picture(old) = self.own_mut(own)? {
                old.rgba = Arc::new([]);
                (old.width, old.height) = (0, 0);
            }
            self.heap.used = self.heap.used.saturating_sub(bytes);
            self.spent += bytes as u64 / 32;
            for effect in effects {
                let pixels = Arc::make_mut(&mut picture.rgba);
                let side = size.0 as usize;
                match effect {
                    Effect::Blur(x, y) => {
                        self.spent += bytes as u64 / 4;
                        blur(pixels, side, [x * scale, y * scale]);
                    }
                    Effect::Move(x, y) => shift(pixels, side, (x * scale, y * scale)),
                    Effect::Colors(filter) => {
                        for p in pixels.as_chunks_mut::<4>().0 {
                            let c = filter.apply(p.map(|v| f32::from(v) / 255.));
                            *p = c.map(|v| (v * 255. + 0.5) as u8);
                        }
                    }
                }
            }
            picture.identity = picture_id();
            self.host.keep(key, &picture);
            picture
        };
        let canvas = self.canvas(id)?;
        canvas.save();
        canvas.set_matrix(Matrix::ONE);
        let drawn = self.draw_picture(
            id,
            &picture,
            [0., 0., w, h],
            [x, y, x + w, y + h],
            &Paint {
                ink: None,
                ..paint.clone()
            },
        );
        self.canvas(id)?.restore();
        drawn
    }
}

/// Moves pixels, and leaves nothing where none came from.
fn shift(pixels: &mut [u8], w: usize, (dx, dy): (f32, f32)) {
    let (dx, dy, w) = (dx.round() as isize, dy.round() as isize, w as isize);
    let old = pixels.as_chunks::<4>().0.to_vec();
    let h = old.len() as isize / w.max(1);
    for (i, p) in pixels.as_chunks_mut::<4>().0.iter_mut().enumerate() {
        let (x, y) = (i as isize % w - dx, i as isize / w - dy);
        let inside = (0..w).contains(&x) && (0..h).contains(&y);
        *p = if inside {
            old[(y * w + x) as usize]
        } else {
            [0; 4]
        };
    }
}

/// Blurs a picture like a lens does. Three means over boxes look the same as that, and take as long for
/// any radius.
pub(super) fn blur(pixels: &mut [u8], w: usize, radii: [f32; 2]) {
    if w == 0 || pixels.len() < 4 {
        return;
    }
    let h = pixels.len() / 4 / w;
    // Colours count as much as they can be seen.
    let mut from: Vec<[f32; 4]> = pixels
        .as_chunks::<4>()
        .0
        .iter()
        .map(|p| {
            let a = f32::from(p[3]) / 255.;
            [
                f32::from(p[0]) * a,
                f32::from(p[1]) * a,
                f32::from(p[2]) * a,
                f32::from(p[3]),
            ]
        })
        .collect();
    let mut to = vec![[0f32; 4]; from.len()];
    for (radius, count, lines, step, line) in [(radii[0], w, h, 1, w), (radii[1], h, w, w, 1)] {
        if radius < 0.5 {
            continue;
        }
        // What Android takes for how wide the bell is.
        let sigma = radius * 0.577_35 + 0.5;
        let half = (((4. * sigma * sigma + 1.).sqrt() - 1.) / 2.)
            .round()
            .max(1.) as usize;
        let part = 1. / (2 * half + 1) as f32;
        for _ in 0..3 {
            for l in 0..lines {
                let start = l * line;
                let mut sum = [0f32; 4];
                for i in 0..half.min(count) {
                    let p = from[start + i * step];
                    (0..4).for_each(|k| sum[k] += p[k]);
                }
                for i in 0..count {
                    if i + half < count {
                        let p = from[start + (i + half) * step];
                        (0..4).for_each(|k| sum[k] += p[k]);
                    }
                    if i > half {
                        let p = from[start + (i - half - 1) * step];
                        (0..4).for_each(|k| sum[k] -= p[k]);
                    }
                    to[start + i * step] = sum.map(|v| v * part);
                }
            }
            std::mem::swap(&mut from, &mut to);
        }
    }
    for (p, c) in pixels.as_chunks_mut::<4>().0.iter_mut().zip(&from) {
        let k = if c[3] > 0.01 { 255. / c[3] } else { 0. };
        *p = [c[0] * k, c[1] * k, c[2] * k, c[3]].map(|v| (v + 0.5) as u8);
    }
}

impl Paint {
    pub fn alpha(&self) -> f32 {
        rgba(self.color)[3]
    }

    fn mark(&self, hash: &mut DefaultHasher) {
        (
            self.color,
            self.style,
            self.flags,
            self.align,
            self.mode,
            self.pen.cap,
            self.pen.join,
        )
            .hash(hash);
        bits(
            &[
                self.pen.width,
                self.pen.miter,
                self.size,
                self.stretch,
                self.spacing,
            ],
            hash,
        );
        format!("{:?}", self.filter).hash(hash);
        match &self.ink {
            Some(Ink::Image(picture, m, tiles, smooth)) => {
                (picture.identity, tiles, smooth).hash(hash);
                bits(&m.0, hash);
            }
            ink => format!("{ink:?}").hash(hash),
        }
    }
}
