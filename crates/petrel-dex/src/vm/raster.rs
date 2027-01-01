// SPDX-License-Identifier: GPL-3.0-or-later
//! Draws shapes with smooth edges on pixels, which are red, green, blue and opacity.
use super::path::{Matrix, Point};
use crate::Picture;
use std::sync::Arc;

/// How much of each pixel in a box is covered, from 0 to 255.
#[derive(Clone, Debug, Default)]
pub(super) struct Mask {
    pub x: i32,
    pub y: i32,
    pub w: usize,
    pub h: usize,
    pub cover: Vec<u8>,
}

/// A box of whole pixels: left, top, right and bottom.
pub(super) type Box4 = [i32; 4];

pub(super) fn cut(a: Box4, b: Box4) -> Box4 {
    let (l, t) = (a[0].max(b[0]), a[1].max(b[1]));
    [l, t, a[2].min(b[2]).max(l), a[3].min(b[3]).max(t)]
}

/// The whole pixels that a box touches.
pub(super) fn outer([l, t, r, b]: [f32; 4]) -> Box4 {
    let down = |v: f32| v.clamp(-1e6, 1e6).floor() as i32;
    let up = |v: f32| v.clamp(-1e6, 1e6).ceil() as i32;
    [down(l), down(t), up(r), up(b)]
}

impl Mask {
    /// The inside of some closed lines, as far as it is in a box. Each edge adds the area to its right,
    /// and a sum along each row makes that how much of a pixel is inside.
    pub fn of(shapes: &[impl AsRef<[Point]>], even: bool, clip: Box4) -> Self {
        let mut reach = [
            f32::INFINITY,
            f32::INFINITY,
            f32::NEG_INFINITY,
            f32::NEG_INFINITY,
        ];
        for p in shapes.iter().flat_map(|s| s.as_ref()) {
            reach = [
                reach[0].min(p.0),
                reach[1].min(p.1),
                reach[2].max(p.0),
                reach[3].max(p.1),
            ];
        }
        if reach[0] > reach[2] {
            return Self::default();
        }
        let area = cut(outer(reach), clip);
        let (w, h) = ((area[2] - area[0]) as usize, (area[3] - area[1]) as usize);
        if w == 0 || h == 0 {
            return Self::default();
        }
        let mut sums = vec![0f32; (w + 2) * h];
        for shape in shapes {
            let shape = shape.as_ref();
            for (i, &a) in shape.iter().enumerate() {
                let b = shape[(i + 1) % shape.len()];
                let move_ = |p: Point| (p.0 - area[0] as f32, p.1 - area[1] as f32);
                edge(&mut sums, w, h, move_(a), move_(b));
            }
        }
        let mut cover = Vec::with_capacity(w * h);
        for row in sums.chunks_exact(w + 2) {
            let mut sum = 0f32;
            cover.extend(row[..w].iter().map(|v| {
                sum += v;
                let inside = if even {
                    let part = sum.abs() % 2.;
                    if part > 1. { 2. - part } else { part }
                } else {
                    sum.abs().min(1.)
                };
                (inside * 255. + 0.5) as u8
            }));
        }
        Self {
            x: area[0],
            y: area[1],
            w,
            h,
            cover,
        }
    }

    /// How much of a pixel is covered by this and by another mask.
    pub fn at(&self, x: i32, y: i32) -> u8 {
        let (i, j) = (x - self.x, y - self.y);
        if i < 0 || j < 0 || i as usize >= self.w || j as usize >= self.h {
            return 0;
        }
        self.cover[j as usize * self.w + i as usize]
    }

    pub fn area(&self) -> Box4 {
        [
            self.x,
            self.y,
            self.x + self.w as i32,
            self.y + self.h as i32,
        ]
    }
}

fn edge(sums: &mut [f32], w: usize, h: usize, a: Point, b: Point) {
    if a.1 == b.1 {
        return;
    }
    let (sign, a, b) = if a.1 < b.1 { (1., a, b) } else { (-1., b, a) };
    let slope = (b.0 - a.0) / (b.1 - a.1);
    let wide = w as f32;
    let first = a.1.max(0.) as usize;
    let last = (b.1.ceil().max(0.) as usize).min(h);
    for y in first..last {
        let (from, to) = ((y as f32).max(a.1), ((y + 1) as f32).min(b.1));
        let tall = to - from;
        if tall <= 0. {
            continue;
        }
        let at = |y: f32| (a.0 + (y - a.1) * slope).clamp(0., wide);
        let (x0, x1) = (at(from), at(to));
        let (x0, x1) = if x0 < x1 { (x0, x1) } else { (x1, x0) };
        let row = &mut sums[y * (w + 2)..(y + 1) * (w + 2)];
        let all = sign * tall;
        let (i, j) = (x0 as usize, x1 as usize);
        if i == j {
            // It stays in one pixel: the middle says how much is to its right.
            let right = 1. - ((x0 + x1) / 2. - i as f32);
            row[i] += all * right;
            row[i + 1] += all * (1. - right);
            continue;
        }
        let each = all / (x1 - x0);
        for k in i..=j {
            let (l, r) = ((k as f32).max(x0), ((k + 1) as f32).min(x1));
            // What of the edge lies in this pixel, and how much of the pixel is behind it.
            let part = each * (r - l);
            let right = 1. - ((l + r) / 2. - k as f32);
            row[k] += part * right;
            row[k + 1] += part * (1. - right);
        }
    }
}

/// What a shape is filled with.
#[derive(Clone, Debug)]
pub(super) enum Ink {
    Color([f32; 4]),
    /// Colours along a way, which the matrix brings to 0..1 in x. 0 is a line, 1 a circle and 2 a turn
    /// around the middle.
    Blend(u8, Matrix, Arc<[(f32, [f32; 4])]>, u8),
    /// A picture. The matrix leads from the target to its pixels. The numbers say how it goes on across
    /// and down: 0 by its last pixels, 1 from its start, 2 mirrored, 3 not at all.
    Image(Picture, Matrix, [u8; 2], bool),
}

fn folded(t: f32, tile: u8) -> Option<f32> {
    Some(match tile {
        0 => t.clamp(0., 1.),
        1 => t.rem_euclid(1.),
        2 => {
            let t = t.rem_euclid(2.);
            if t > 1. { 2. - t } else { t }
        }
        _ if (0. ..=1.).contains(&t) => t,
        _ => return None,
    })
}

impl Ink {
    /// The colours of pixels beside each other, not multiplied by their opacity.
    fn row(&self, x: i32, y: i32, to: &mut [[u8; 4]]) {
        if let Self::Image(picture, m, tiles, smooth) = self
            && image_row(picture, m, *tiles, *smooth, (x, y), to)
        {
            return;
        }
        for (i, to) in to.iter_mut().enumerate() {
            *to = self
                .at(x + i as i32, y)
                .map(|v| (v.clamp(0., 1.) * 255. + 0.5) as u8);
        }
    }

    /// The colour at the middle of a pixel, as parts of 1 and not multiplied by its opacity.
    pub fn at(&self, x: i32, y: i32) -> [f32; 4] {
        let place = (x as f32 + 0.5, y as f32 + 0.5);
        match self {
            Self::Color(color) => *color,
            Self::Blend(kind, m, stops, tile) => {
                let (x, y) = m.map(place);
                let t = match kind {
                    0 => x,
                    1 => x.hypot(y),
                    _ => (y.atan2(x) / std::f32::consts::TAU).rem_euclid(1.),
                };
                folded(t, *tile).map_or([0.; 4], |t| between(stops, t))
            }
            Self::Image(picture, m, tiles, smooth) => {
                let (x, y) = m.map(place);
                if *smooth {
                    sample(picture, x, y, *tiles)
                } else {
                    pixel(picture, x.floor() as i32, y.floor() as i32, *tiles)
                }
            }
        }
    }
}

/// The same for a picture that is upright. False if it is not.
fn image_row(
    picture: &Picture,
    m: &Matrix,
    tiles: [u8; 2],
    smooth: bool,
    (x, y): (i32, i32),
    to: &mut [[u8; 4]],
) -> bool {
    let [step, lean, _, turn, _, _] = m.0;
    if lean != 0. || turn != 0. {
        return false;
    }
    let (wide, tall) = (picture.width as i32, picture.height as i32);
    let (texels, _) = picture.rgba.as_chunks::<4>();
    if wide <= 0 || tall <= 0 || texels.len() < wide as usize * tall as usize {
        return false;
    }
    let half = if smooth { 0.5 } else { 0. };
    let (from, v) = m.map((x as f32 + 0.5, y as f32 + 0.5));
    let (from, v) = (from - half, v - half);
    let j = v.floor() as i32;
    let down = if smooth {
        ((v - v.floor()) * 256.) as u32
    } else {
        0
    };
    // Below the last row there is nothing to mix with.
    let inside = j >= 0 && (j + 1 < tall || down == 0 && j < tall);
    if !inside {
        for (i, to) in to.iter_mut().enumerate() {
            let x = from + step * i as f32 + half;
            let color = if smooth {
                sample(picture, x, v + half, tiles)
            } else {
                pixel(picture, x.floor() as i32, j, tiles)
            };
            *to = color.map(|v| (v * 255. + 0.5) as u8);
        }
        return true;
    }
    let row = |j: i32| {
        let from = j as usize * wide as usize;
        &texels[from..from + wide as usize]
    };
    let (upper, lower) = (row(j), if down > 0 { row(j + 1) } else { row(j) });
    for (k, to) in to.iter_mut().enumerate() {
        let u = from + step * k as f32;
        let floor = u.floor();
        let i = floor as i32;
        let across = if smooth {
            ((u - floor) * 256.) as u32
        } else {
            0
        };
        if i < 0 || i >= wide || across > 0 && i + 1 >= wide {
            let color = if smooth {
                sample(picture, u + half, v + half, tiles)
            } else {
                pixel(picture, i, j, tiles)
            };
            *to = color.map(|v| (v * 255. + 0.5) as u8);
            continue;
        }
        let i = i as usize;
        if across == 0 && down == 0 {
            *to = upper[i];
            continue;
        }
        let next = if across > 0 { i + 1 } else { i };
        *to = four([upper[i], upper[next], lower[i], lower[next]], across, down);
    }
    true
}

/// The colour between four pixels. `across` and `down` go from 0 to 256.
#[inline(always)]
fn four(c: [[u8; 4]; 4], across: u32, down: u32) -> [u8; 4] {
    let parts = [
        (256 - across) * (256 - down),
        across * (256 - down),
        (256 - across) * down,
        across * down,
    ];
    let sum = |f: &dyn Fn(usize) -> u32| (0..4).map(|n| f(n) * parts[n]).sum::<u32>();
    if c.iter().all(|c| c[3] == 255) {
        let one = |k: usize| ((sum(&|n| u32::from(c[n][k])) + (1 << 15)) >> 16) as u8;
        return [one(0), one(1), one(2), 255];
    }
    // What cannot be seen must not colour its neighbours.
    let alpha = sum(&|n| u32::from(c[n][3]));
    if alpha == 0 {
        return [0; 4];
    }
    let one = |k: usize| {
        let all: u64 = (0..4)
            .map(|n| u64::from(u32::from(c[n][k]) * u32::from(c[n][3])) * u64::from(parts[n]))
            .sum();
        ((all + u64::from(alpha / 2)) / u64::from(alpha)) as u8
    };
    [one(0), one(1), one(2), ((alpha + (1 << 15)) >> 16) as u8]
}

fn between(stops: &[(f32, [f32; 4])], t: f32) -> [f32; 4] {
    let Some(i) = stops.iter().position(|s| s.0 >= t) else {
        return stops.last().map_or([0.; 4], |s| s.1);
    };
    if i == 0 {
        return stops[0].1;
    }
    let (a, b) = (stops[i - 1], stops[i]);
    let part = (t - a.0) / (b.0 - a.0).max(1e-6);
    std::array::from_fn(|k| a.1[k] + (b.1[k] - a.1[k]) * part)
}

fn pixel(p: &Picture, x: i32, y: i32, tiles: [u8; 2]) -> [f32; 4] {
    let wrap = |v: i32, size: u32, tile: u8| {
        let size = size as i32;
        match tile {
            0 => Some(v.clamp(0, size - 1)),
            1 => Some(v.rem_euclid(size)),
            2 => {
                let v = v.rem_euclid(2 * size);
                Some(if v < size { v } else { 2 * size - 1 - v })
            }
            _ => (0..size).contains(&v).then_some(v),
        }
    };
    let place = wrap(x, p.width, tiles[0]).zip(wrap(y, p.height, tiles[1]));
    let Some((x, y)) = place else { return [0.; 4] };
    let at = (y as usize * p.width as usize + x as usize) * 4;
    match p.rgba.get(at..at + 4) {
        Some(c) => std::array::from_fn(|k| f32::from(c[k]) / 255.),
        None => [0.; 4],
    }
}

/// The colour between four pixels.
fn sample(p: &Picture, x: f32, y: f32, tiles: [u8; 2]) -> [f32; 4] {
    let (x, y) = (x - 0.5, y - 0.5);
    let (i, j) = (x.floor(), y.floor());
    let (u, v) = (x - i, y - j);
    let (i, j) = (i as i32, j as i32);
    let mut sum = [0f32; 4];
    for (a, b, part) in [
        (i, j, (1. - u) * (1. - v)),
        (i + 1, j, u * (1. - v)),
        (i, j + 1, (1. - u) * v),
        (i + 1, j + 1, u * v),
    ] {
        if part < 1e-4 {
            continue;
        }
        let c = pixel(p, a, b, tiles);
        for k in 0..3 {
            sum[k] += c[k] * c[3] * part;
        }
        sum[3] += c[3] * part;
    }
    if sum[3] > 0. {
        for k in 0..3 {
            sum[k] /= sum[3];
        }
    }
    sum
}

/// Android's numbers for the ways in which a colour meets what is there already.
pub(super) const OVER: i32 = 3;

/// Changes the colours of what is drawn.
#[derive(Clone, Debug)]
pub(super) enum Filter {
    Tint([f32; 4], i32),
    Matrix(Arc<[f32]>),
}

impl Filter {
    pub fn apply(&self, c: [f32; 4]) -> [f32; 4] {
        match self {
            // The tint is laid on the picture.
            Self::Tint(color, mode) => mix(*color, c, *mode),
            Self::Matrix(m) => std::array::from_fn(|i| {
                let row = &m[5 * i..5 * i + 5];
                let sum: f32 = (0..4).map(|k| row[k] * c[k]).sum();
                (sum + row[4] / 255.).clamp(0., 1.)
            }),
        }
    }
}

/// What becomes of a colour in front of another one. Neither is multiplied by its opacity.
pub(super) fn mix(front: [f32; 4], back: [f32; 4], mode: i32) -> [f32; 4] {
    let (sa, da) = (front[3], back[3]);
    let s = |k: usize| front[k] * sa;
    let d = |k: usize| back[k] * da;
    let parts = |fs: f32, fd: f32| {
        let a = sa * fs + da * fd;
        (a, [0, 1, 2].map(|k| s(k) * fs + d(k) * fd))
    };
    let both = |f: &dyn Fn(f32, f32) -> f32| {
        let a = sa + da - sa * da;
        (a, [0, 1, 2].map(|k| f(s(k), d(k))))
    };
    let (a, c) = match mode {
        0 => (0., [0.; 3]),
        1 => parts(1., 0.),
        2 => parts(0., 1.),
        4 => parts(1. - da, 1.),
        5 => parts(da, 0.),
        6 => parts(0., sa),
        7 => parts(1. - da, 0.),
        8 => parts(0., 1. - sa),
        9 => parts(da, 1. - sa),
        10 => parts(1. - da, sa),
        11 => parts(1. - da, 1. - sa),
        12 => parts(1., 1.),
        13 => (sa * da, [0, 1, 2].map(|k| s(k) * d(k))),
        14 => both(&|s, d| s + d - s * d),
        15 => both(&|s, d| {
            let edge = s * (1. - da) + d * (1. - sa);
            if 2. * d <= da {
                2. * s * d + edge
            } else {
                sa * da - 2. * (da - d) * (sa - s) + edge
            }
        }),
        16 => both(&|s, d| s * (1. - da) + d * (1. - sa) + (s * da).min(d * sa)),
        17 => both(&|s, d| s * (1. - da) + d * (1. - sa) + (s * da).max(d * sa)),
        _ => parts(1., 1. - sa),
    };
    if a <= 0. {
        return [0.; 4];
    }
    let [r, g, b] = c.map(|v| (v / a).clamp(0., 1.));
    [r, g, b, a.min(1.)]
}

/// How something is laid on a picture.
pub(super) struct Lay<'a> {
    pub ink: &'a Ink,
    pub alpha: f32,
    pub filter: Option<&'a Filter>,
    pub mode: i32,
    /// Where it may be drawn at all, if that is not a box.
    pub clip: Option<&'a Mask>,
}

/// Lays a colour or a picture on pixels where a mask covers them. True if anything changed.
pub(super) fn lay(pixels: &mut [u8], wide: usize, mask: &Mask, with: &Lay) -> bool {
    if wide == 0 {
        return false;
    }
    let tall = pixels.len() / 4 / wide;
    let mut area = cut(mask.area(), [0, 0, wide as i32, tall as i32]);
    if let Some(clip) = with.clip {
        area = cut(area, clip.area());
    }
    let [left, top, right, bottom] = area;
    if left >= right || top >= bottom {
        return false;
    }
    let count = (right - left) as usize;
    let alpha = (with.alpha.clamp(0., 1.) * 255. + 0.5) as u32;
    let bytes = |c: [f32; 4]| c.map(|v| (v.clamp(0., 1.) * 255. + 0.5) as u8);
    let plain = match with.ink {
        Ink::Color(color) => {
            let mut color = with.filter.map_or(*color, |f| f.apply(*color));
            color[3] *= with.alpha;
            Some(bytes(color))
        }
        _ => None,
    };
    let mut colors = vec![plain.unwrap_or_default(); count];
    let mut both = vec![0; if with.clip.is_some() { count } else { 0 }];
    let mut changed = false;
    for y in top..bottom {
        let row = |mask: &Mask| {
            let from = (y - mask.y) as usize * mask.w + (left - mask.x) as usize;
            from..from + count
        };
        let mut cover = &mask.cover[row(mask)];
        if let Some(clip) = with.clip {
            let clip = &clip.cover[row(clip)];
            for ((to, a), b) in both.iter_mut().zip(cover).zip(clip) {
                *to = part(u32::from(*a), u32::from(*b)) as u8;
            }
            cover = &both;
        }
        // Nothing of this row is seen.
        if cover.iter().all(|c| *c == 0) {
            continue;
        }
        if plain.is_none() {
            with.ink.row(left, y, &mut colors);
            if let Some(filter) = with.filter {
                for c in &mut colors {
                    *c = bytes(filter.apply(c.map(|v| f32::from(v) / 255.)));
                }
            }
            if alpha < 255 {
                for c in &mut colors {
                    c[3] = part(u32::from(c[3]), alpha) as u8;
                }
            }
        }
        let from = (y as usize * wide + left as usize) * 4;
        let (row, _) = pixels[from..from + count * 4].as_chunks_mut::<4>();
        for ((pixel, front), cover) in row.iter_mut().zip(&colors).zip(cover) {
            if *cover == 0 {
                continue;
            }
            let new = if with.mode == OVER {
                over(*front, *pixel, u32::from(*cover))
            } else {
                let float = |c: [u8; 4]| c.map(|v| f32::from(v) / 255.);
                shaded(
                    float(*front),
                    float(*pixel),
                    with.mode,
                    f32::from(*cover) / 255.,
                )
            };
            changed |= *pixel != new;
            *pixel = new;
        }
    }
    changed
}

/// One number from 0 to 255 as a part of another one.
#[inline(always)]
fn part(a: u32, b: u32) -> u32 {
    (a * b * 257 + 32896) >> 16
}

/// A colour in front of another one, as far as it is covered.
#[inline(always)]
fn over(front: [u8; 4], back: [u8; 4], cover: u32) -> [u8; 4] {
    let a = part(u32::from(front[3]), cover);
    if a == 255 || back[3] == 0 {
        return [front[0], front[1], front[2], a as u8];
    }
    if a == 0 {
        return back;
    }
    if back[3] == 255 {
        let one = |k: usize| {
            let sum = u32::from(front[k]) * a + u32::from(back[k]) * (255 - a);
            ((sum * 257 + 32896) >> 16) as u8
        };
        return [one(0), one(1), one(2), 255];
    }
    let behind = part(u32::from(back[3]), 255 - a);
    let all = a + behind;
    let one = |k: usize| {
        ((u32::from(front[k]) * a + u32::from(back[k]) * behind + all / 2) / all).min(255) as u8
    };
    [one(0), one(1), one(2), all.min(255) as u8]
}

fn shaded(mut front: [f32; 4], back: [f32; 4], mode: i32, cover: f32) -> [u8; 4] {
    let out = if mode == OVER {
        front[3] *= cover;
        mix(front, back, mode)
    } else {
        // Only as much as is covered becomes what the mode says.
        let full = mix(front, back, mode);
        let a = full[3] * cover + back[3] * (1. - cover);
        let one = |k: usize| {
            let sum = full[k] * full[3] * cover + back[k] * back[3] * (1. - cover);
            if a > 0. { sum / a } else { 0. }
        };
        [one(0), one(1), one(2), a]
    };
    out.map(|v| (v * 255. + 0.5) as u8)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn edges_cover_parts_of_pixels() {
        let shape = vec![(1.5, 1.), (4., 1.), (4., 2.5), (1.5, 2.5)];
        let mask = Mask::of(&[shape], false, [0, 0, 10, 10]);
        assert_eq!(mask.area(), [1, 1, 4, 3]);
        assert_eq!(mask.cover, [128, 255, 255, 64, 128, 128]);
        // What is left of the box still counts.
        let wide = vec![(-5., 0.), (2., 0.), (2., 1.), (-5., 1.)];
        let mask = Mask::of(&[wide], false, [0, 0, 4, 4]);
        assert_eq!(mask.cover, [255, 255]);
    }

    #[test]
    fn a_hole_stays_a_hole() {
        let square = |l: f32, r: f32| vec![(l, l), (r, l), (r, r), (l, r)];
        let shapes = [square(0., 6.), square(2., 4.)];
        let clip = [0, 0, 6, 6];
        assert_eq!(Mask::of(&shapes, false, clip).at(3, 3), 255);
        assert_eq!(Mask::of(&shapes, true, clip).at(3, 3), 0);
    }

    #[test]
    fn colours_mix() {
        let (red, blue) = ([1., 0., 0., 0.5], [0., 0., 1., 1.]);
        assert_eq!(mix(red, blue, OVER), [0.5, 0., 0.5, 1.]);
        assert_eq!(mix(red, blue, 0), [0.; 4]);
        assert_eq!(mix(blue, [0.; 4], OVER), blue);
        // A picture takes the colour of its tint, and keeps its own shape.
        let tint = Filter::Tint([0., 1., 0., 1.], 5);
        assert_eq!(tint.apply([1., 1., 1., 0.25]), [0., 1., 0., 0.25]);
    }
}
