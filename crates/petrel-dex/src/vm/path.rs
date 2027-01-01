// SPDX-License-Identifier: GPL-3.0-or-later
//! Outlines of lines and curves, and how a place moves through a matrix.

/// x' = a x + b y + c, y' = d x + e y + f.
#[derive(Clone, Copy, Debug, PartialEq)]
pub(super) struct Matrix(pub [f32; 6]);

pub(super) type Point = (f32, f32);

impl Matrix {
    pub const ONE: Self = Self([1., 0., 0., 0., 1., 0.]);

    pub fn map(&self, (x, y): Point) -> Point {
        let [a, b, c, d, e, f] = self.0;
        (a * x + b * y + c, d * x + e * y + f)
    }

    /// First `inner`, then this one.
    pub fn with(&self, inner: &Self) -> Self {
        let ([a, b, c, d, e, f], [g, h, i, j, k, l]) = (self.0, inner.0);
        Self([
            a * g + b * j,
            a * h + b * k,
            a * i + b * l + c,
            d * g + e * j,
            d * h + e * k,
            d * i + e * l + f,
        ])
    }

    pub fn inverse(&self) -> Option<Self> {
        let [a, b, c, d, e, f] = self.0;
        let det = a * e - b * d;
        if det.abs() < 1e-12 || !det.is_finite() {
            return None;
        }
        let (a, b, d, e) = (e / det, -b / det, -d / det, a / det);
        Some(Self([a, b, -(a * c + b * f), d, e, -(d * c + e * f)]))
    }

    /// Whether what is upright stays upright.
    pub fn is_straight(&self) -> bool {
        let [a, b, _, d, e, _] = self.0;
        b.abs() < 1e-5 && d.abs() < 1e-5 && a > 0. && e > 0.
    }

    /// How much larger things become.
    pub fn scale(&self) -> f32 {
        let [a, b, _, d, e, _] = self.0;
        (a * e - b * d).abs().sqrt()
    }

    /// The upright box around a box.
    pub fn bounds(&self, [l, t, r, b]: [f32; 4]) -> [f32; 4] {
        let points = [(l, t), (r, t), (l, b), (r, b)].map(|p| self.map(p));
        around(points.into_iter())
    }
}

fn around(points: impl Iterator<Item = Point>) -> [f32; 4] {
    let mut out = [
        f32::INFINITY,
        f32::INFINITY,
        f32::NEG_INFINITY,
        f32::NEG_INFINITY,
    ];
    for (x, y) in points {
        out = [out[0].min(x), out[1].min(y), out[2].max(x), out[3].max(y)];
    }
    if out[0] > out[2] { [0.; 4] } else { out }
}

#[derive(Clone, Copy, Debug, PartialEq)]
pub(super) enum Part {
    Move(Point),
    Line(Point),
    Quad(Point, Point),
    Cubic(Point, Point, Point),
    Close,
}

#[derive(Clone, Default)]
pub(super) struct Path {
    pub parts: Vec<Part>,
    /// Places that are inside twice are outside again.
    pub even: bool,
}

/// No path may have more parts than this.
const MOST: usize = 200_000;
/// How far a circle's control points are from its ends.
const ROUND: f32 = 0.552_284_8;

impl Path {
    pub fn size(&self) -> usize {
        self.parts.capacity() * size_of::<Part>()
    }

    pub fn add(&mut self, part: Part) {
        if self.parts.len() < MOST {
            self.parts.push(part);
        }
    }

    /// Where the next line starts.
    pub fn last(&self) -> Point {
        let begun = |parts: &[Part]| {
            parts.iter().rev().find_map(|p| match p {
                Part::Move(p) => Some(*p),
                _ => None,
            })
        };
        match self.parts.split_last() {
            Some((Part::Move(p) | Part::Line(p) | Part::Quad(_, p) | Part::Cubic(_, _, p), _)) => {
                *p
            }
            Some((Part::Close, before)) => begun(before).unwrap_or_default(),
            None => (0., 0.),
        }
    }

    pub fn bounds(&self) -> [f32; 4] {
        around(self.parts.iter().flat_map(|part| {
            let points = match *part {
                Part::Move(p) | Part::Line(p) => [Some(p), None, None],
                Part::Quad(a, p) => [Some(a), Some(p), None],
                Part::Cubic(a, b, p) => [Some(a), Some(b), Some(p)],
                Part::Close => [None; 3],
            };
            points.into_iter().flatten()
        }))
    }

    pub fn moved(&self, m: &Matrix) -> Self {
        let parts = self.parts.iter().map(|part| match *part {
            Part::Move(p) => Part::Move(m.map(p)),
            Part::Line(p) => Part::Line(m.map(p)),
            Part::Quad(a, p) => Part::Quad(m.map(a), m.map(p)),
            Part::Cubic(a, b, p) => Part::Cubic(m.map(a), m.map(b), m.map(p)),
            Part::Close => Part::Close,
        });
        Self {
            parts: parts.collect(),
            even: self.even,
        }
    }

    pub fn rect(&mut self, [l, t, r, b]: [f32; 4], backwards: bool) {
        let mut corners = [(l, t), (r, t), (r, b), (l, b)];
        if backwards {
            corners.swap(1, 3);
        }
        self.add(Part::Move(corners[0]));
        for corner in &corners[1..] {
            self.add(Part::Line(*corner));
        }
        self.add(Part::Close);
    }

    /// A box with round corners. The radii are across and down, from the top left corner on.
    pub fn round_rect(&mut self, [l, t, r, b]: [f32; 4], radii: [f32; 8], backwards: bool) {
        let (w, h) = ((r - l).max(0.), (b - t).max(0.));
        // Radii that do not fit get smaller together.
        let mut part = 1f32;
        for (sum, side) in [
            (radii[0] + radii[2], w),
            (radii[4] + radii[6], w),
            (radii[1] + radii[7], h),
            (radii[3] + radii[5], h),
        ] {
            if sum > side && sum > 0. {
                part = part.min(side / sum);
            }
        }
        let q = radii.map(|v| v.max(0.) * part);
        let k = 1. - ROUND;
        let mut own = Self::default();
        own.add(Part::Move((l + q[0], t)));
        own.add(Part::Line((r - q[2], t)));
        own.add(Part::Cubic(
            (r - q[2] * k, t),
            (r, t + q[3] * k),
            (r, t + q[3]),
        ));
        own.add(Part::Line((r, b - q[5])));
        own.add(Part::Cubic(
            (r, b - q[5] * k),
            (r - q[4] * k, b),
            (r - q[4], b),
        ));
        own.add(Part::Line((l + q[6], b)));
        own.add(Part::Cubic(
            (l + q[6] * k, b),
            (l, b - q[7] * k),
            (l, b - q[7]),
        ));
        own.add(Part::Line((l, t + q[1])));
        own.add(Part::Cubic(
            (l, t + q[1] * k),
            (l + q[0] * k, t),
            (l + q[0], t),
        ));
        own.add(Part::Close);
        if backwards {
            let middle = (l + r) / 2.;
            own = own.moved(&Matrix([-1., 0., 2. * middle, 0., 1., 0.]));
        }
        self.parts.extend(own.parts);
    }

    /// A part of an ellipse, by angles in degrees. `join` draws a line to its start.
    pub fn arc(&mut self, [l, t, r, b]: [f32; 4], start: f32, sweep: f32, join: bool) {
        let (cx, cy) = ((l + r) / 2., (t + b) / 2.);
        let (rx, ry) = ((r - l) / 2., (b - t) / 2.);
        let sweep = sweep.clamp(-360., 360.);
        let count = (sweep.abs() / 90.).ceil().max(1.) as usize;
        let step = (sweep / count as f32).to_radians();
        let k = 4. / 3. * (step / 4.).tan();
        let mut angle = start.to_radians();
        let at = |x: f32, y: f32| (cx + rx * x, cy + ry * y);
        let first = at(angle.cos(), angle.sin());
        if join && !self.parts.is_empty() {
            self.add(Part::Line(first));
        } else {
            self.add(Part::Move(first));
        }
        for _ in 0..count {
            let (s, c) = angle.sin_cos();
            angle += step;
            let (s2, c2) = angle.sin_cos();
            self.add(Part::Cubic(
                at(c - k * s, s + k * c),
                at(c2 + k * s2, s2 - k * c2),
                at(c2, s2),
            ));
        }
    }

    /// The path as lines only, each with whether it is closed.
    pub fn flat(&self, m: &Matrix) -> Vec<(Vec<Point>, bool)> {
        let mut out: Vec<(Vec<Point>, bool)> = vec![];
        let mut line: Vec<Point> = vec![];
        let mut first = (0., 0.);
        let mut left = 400_000usize;
        for part in &self.parts {
            let from = line.last().copied().unwrap_or(first);
            if line.is_empty() && !matches!(part, Part::Move(_) | Part::Close) {
                line.push(m.map(first));
            }
            let from = line.last().copied().unwrap_or(from);
            match *part {
                Part::Move(p) => {
                    if line.len() > 1 {
                        out.push((std::mem::take(&mut line), false));
                    }
                    line.clear();
                    line.push(m.map(p));
                    first = p;
                }
                Part::Line(p) => line.push(m.map(p)),
                Part::Quad(a, p) => {
                    let (a, p) = (m.map(a), m.map(p));
                    let bend = (from.0 - 2. * a.0 + p.0).hypot(from.1 - 2. * a.1 + p.1);
                    let count = pieces(bend * 2.);
                    for i in 1..=count {
                        let t = i as f32 / count as f32;
                        let u = 1. - t;
                        let mix = |f: f32, a: f32, p: f32| u * u * f + 2. * u * t * a + t * t * p;
                        line.push((mix(from.0, a.0, p.0), mix(from.1, a.1, p.1)));
                    }
                    left = left.saturating_sub(count);
                }
                Part::Cubic(a, b, p) => {
                    let (a, b, p) = (m.map(a), m.map(b), m.map(p));
                    let one = (from.0 - 2. * a.0 + b.0).hypot(from.1 - 2. * a.1 + b.1);
                    let two = (a.0 - 2. * b.0 + p.0).hypot(a.1 - 2. * b.1 + p.1);
                    let count = pieces(one.max(two) * 6.);
                    for i in 1..=count {
                        let t = i as f32 / count as f32;
                        let u = 1. - t;
                        let mix = |f: f32, a: f32, b: f32, p: f32| {
                            u * u * u * f + 3. * u * u * t * a + 3. * u * t * t * b + t * t * t * p
                        };
                        line.push((mix(from.0, a.0, b.0, p.0), mix(from.1, a.1, b.1, p.1)));
                    }
                    left = left.saturating_sub(count);
                }
                Part::Close => {
                    if !line.is_empty() {
                        out.push((std::mem::take(&mut line), true));
                    }
                }
            }
            if left == 0 {
                break;
            }
        }
        if line.len() > 1 {
            out.push((line, false));
        }
        for (line, _) in &mut out {
            line.retain(|p| p.0.is_finite() && p.1.is_finite());
            for p in line {
                // Far enough away for anything, and still a number to count with.
                *p = (p.0.clamp(-1e6, 1e6), p.1.clamp(-1e6, 1e6));
            }
        }
        out
    }
}

/// Into how many lines a curve is cut, so that nobody sees them.
fn pieces(bend: f32) -> usize {
    ((bend / 1.2).sqrt().ceil() as usize).clamp(1, 64)
}

/// How the line around a shape is drawn.
#[derive(Clone, Copy, Debug, PartialEq)]
pub(super) struct Pen {
    pub width: f32,
    /// 0 ends at the point, 1 in a half circle, 2 in a half square.
    pub cap: i32,
    /// 0 pointed, 1 round, 2 flat.
    pub join: i32,
    pub miter: f32,
}

/// The shape of a line with a width: pieces that all turn the same way, so that they add up.
pub(super) fn stroke(lines: &[(Vec<Point>, bool)], pen: &Pen) -> Vec<Vec<Point>> {
    let half = pen.width / 2.;
    let mut out = vec![];
    for (line, closed) in lines {
        let mut line = line.clone();
        line.dedup_by(|a, b| (a.0 - b.0).hypot(a.1 - b.1) < 1e-3);
        if *closed && line.len() > 2 && near(line[0], line[line.len() - 1]) {
            line.pop();
        }
        let closed = *closed && line.len() > 1;
        if line.len() == 1 {
            if pen.cap != 0 {
                out.push(dot(line[0], half, pen.cap == 1));
            }
            continue;
        }
        let count = if closed { line.len() } else { line.len() - 1 };
        for i in 0..count {
            let (a, b) = (line[i], line[(i + 1) % line.len()]);
            let (dx, dy) = towards(a, b);
            let (nx, ny) = (-dy * half, dx * half);
            let (mut from, mut to) = (a, b);
            if !closed && pen.cap == 2 {
                if i == 0 {
                    from = (a.0 - dx * half, a.1 - dy * half);
                }
                if i + 1 == count {
                    to = (b.0 + dx * half, b.1 + dy * half);
                }
            }
            push(
                &mut out,
                vec![
                    (from.0 + nx, from.1 + ny),
                    (to.0 + nx, to.1 + ny),
                    (to.0 - nx, to.1 - ny),
                    (from.0 - nx, from.1 - ny),
                ],
            );
            if closed || i + 1 < count {
                let c = line[(i + 2) % line.len()];
                join(&mut out, a, b, c, half, pen);
            }
        }
        if !closed && pen.cap == 1 {
            out.push(dot(line[0], half, true));
            out.push(dot(line[line.len() - 1], half, true));
        }
    }
    out
}

fn near(a: Point, b: Point) -> bool {
    (a.0 - b.0).hypot(a.1 - b.1) < 1e-3
}

fn towards(a: Point, b: Point) -> Point {
    let (dx, dy) = (b.0 - a.0, b.1 - a.1);
    let long = dx.hypot(dy).max(1e-6);
    (dx / long, dy / long)
}

/// Adds a shape, turned the way that all the others turn.
fn push(out: &mut Vec<Vec<Point>>, mut shape: Vec<Point>) {
    let mut area = 0.;
    for (i, a) in shape.iter().enumerate() {
        let b = shape[(i + 1) % shape.len()];
        area += a.0 * b.1 - b.0 * a.1;
    }
    if area < 0. {
        shape.reverse();
    }
    out.push(shape);
}

fn join(out: &mut Vec<Vec<Point>>, a: Point, b: Point, c: Point, half: f32, pen: &Pen) {
    if half < 0.6 {
        return;
    }
    let (d, e) = (towards(a, b), towards(b, c));
    let turn = d.0 * e.1 - d.1 * e.0;
    let along = d.0 * e.0 + d.1 * e.1;
    if turn.abs() < 1e-3 && along > 0. {
        return;
    }
    if pen.join == 1 {
        out.push(dot(b, half, true));
        return;
    }
    let side = if turn > 0. { -half } else { half };
    let one = (b.0 - d.1 * side, b.1 + d.0 * side);
    let two = (b.0 - e.1 * side, b.1 + e.0 * side);
    let mut shape = vec![b, one];
    // How long the point gets, in half widths.
    let long = (2. / (1. + along).max(1e-6)).sqrt();
    if pen.join == 0 && long <= pen.miter {
        let (mx, my) = ((one.0 + two.0) / 2. - b.0, (one.1 + two.1) / 2. - b.1);
        let size = mx.hypot(my).max(1e-6);
        shape.push((b.0 + mx / size * long * half, b.1 + my / size * long * half));
    }
    shape.push(two);
    push(out, shape);
}

fn dot((x, y): Point, half: f32, round: bool) -> Vec<Point> {
    if !round {
        return vec![
            (x - half, y - half),
            (x + half, y - half),
            (x + half, y + half),
            (x - half, y + half),
        ];
    }
    let count = (half.sqrt() * 6.).ceil().clamp(8., 64.) as usize;
    (0..count)
        .map(|i| {
            let angle = i as f32 / count as f32 * std::f32::consts::TAU;
            (x + half * angle.cos(), y + half * angle.sin())
        })
        .collect()
}

/// Reads the way that vector pictures describe a path.
pub(super) fn parse(text: &str) -> Result<Path, String> {
    let mut reader = Numbers(text.as_bytes());
    let mut path = Path::default();
    let mut op = b' ';
    let mut pos = (0f32, 0f32);
    let mut start = pos;
    // The control point of the last curve, and whether it was a cubic one.
    let mut control: Option<(Point, bool)> = None;
    while path.parts.len() < 20_000 {
        reader.skip();
        let Some(&c) = reader.0.first() else {
            return Ok(path);
        };
        if c.is_ascii_alphabetic() {
            reader.0 = &reader.0[1..];
            op = c;
        } else if matches!(op, b'z' | b'Z' | b' ') {
            return Err(format!("a path has a strange sign {:?}", c as char));
        }
        let base = if op.is_ascii_lowercase() {
            pos
        } else {
            (0., 0.)
        };
        let before = control.take();
        let mirrored = |cubic: bool| match before {
            Some((p, kind)) if kind == cubic => (2. * pos.0 - p.0, 2. * pos.1 - p.1),
            _ => pos,
        };
        match op.to_ascii_uppercase() {
            b'M' => {
                pos = reader.point(base)?;
                start = pos;
                path.add(Part::Move(pos));
                op = if op == b'm' { b'l' } else { b'L' };
                continue;
            }
            b'L' => pos = reader.point(base)?,
            b'H' => pos.0 = base.0 + reader.number()?,
            b'V' => pos.1 = base.1 + reader.number()?,
            b'Z' => {
                path.add(Part::Close);
                pos = start;
                continue;
            }
            b'C' | b'S' => {
                let a = if op.eq_ignore_ascii_case(&b'C') {
                    reader.point(base)?
                } else {
                    mirrored(true)
                };
                let b = reader.point(base)?;
                pos = reader.point(base)?;
                control = Some((b, true));
                path.add(Part::Cubic(a, b, pos));
                continue;
            }
            b'Q' | b'T' => {
                let a = if op.eq_ignore_ascii_case(&b'Q') {
                    reader.point(base)?
                } else {
                    mirrored(false)
                };
                pos = reader.point(base)?;
                control = Some((a, false));
                path.add(Part::Quad(a, pos));
                continue;
            }
            b'A' => {
                let radii = (reader.number()?, reader.number()?);
                let tilt = reader.number()?;
                let flags = (reader.flag()?, reader.flag()?);
                let to = reader.point(base)?;
                bow(&mut path, pos, to, radii, tilt, flags);
                pos = to;
                continue;
            }
            _ => return Err(format!("a path has a strange sign {:?}", op as char)),
        }
        path.add(Part::Line(pos));
    }
    Ok(path)
}

/// A part of an ellipse between two points, as SVG defines it.
fn bow(path: &mut Path, from: Point, to: Point, radii: Point, tilt: f32, flags: (bool, bool)) {
    let (mut rx, mut ry) = (radii.0.abs(), radii.1.abs());
    if rx < 1e-6 || ry < 1e-6 || near(from, to) {
        path.add(Part::Line(to));
        return;
    }
    let (s, c) = tilt.to_radians().sin_cos();
    let (dx, dy) = ((from.0 - to.0) / 2., (from.1 - to.1) / 2.);
    let (x, y) = (c * dx + s * dy, -s * dx + c * dy);
    let large = (x / rx).powi(2) + (y / ry).powi(2);
    if large > 1. {
        rx *= large.sqrt();
        ry *= large.sqrt();
    }
    let (a, b) = (rx * rx * y * y, ry * ry * x * x);
    let mut k = ((rx * rx * ry * ry - a - b) / (a + b)).max(0.).sqrt();
    if flags.0 == flags.1 {
        k = -k;
    }
    let (cx, cy) = (k * rx * y / ry, -k * ry * x / rx);
    let middle = (
        c * cx - s * cy + (from.0 + to.0) / 2.,
        s * cx + c * cy + (from.1 + to.1) / 2.,
    );
    let start = ((y - cy) / ry).atan2((x - cx) / rx);
    let end = ((-y - cy) / ry).atan2((-x - cx) / rx);
    let mut sweep = end - start;
    if flags.1 && sweep < 0. {
        sweep += std::f32::consts::TAU;
    } else if !flags.1 && sweep > 0. {
        sweep -= std::f32::consts::TAU;
    }
    let mut own = Path::default();
    let (start, sweep) = (start.to_degrees(), sweep.to_degrees());
    own.arc([-rx, -ry, rx, ry], start, sweep, false);
    let own = own.moved(&Matrix([c, -s, middle.0, s, c, middle.1]));
    path.parts.extend(&own.parts[1..]);
}

struct Numbers<'a>(&'a [u8]);

impl Numbers<'_> {
    fn skip(&mut self) {
        while let Some(b' ' | b',' | b'\n' | b'\t' | b'\r') = self.0.first() {
            self.0 = &self.0[1..];
        }
    }

    fn flag(&mut self) -> Result<bool, String> {
        self.skip();
        let flag = match self.0.first() {
            Some(b'0') => false,
            Some(b'1') => true,
            _ => return Err("a path has an arc without its flags".into()),
        };
        self.0 = &self.0[1..];
        Ok(flag)
    }

    fn number(&mut self) -> Result<f32, String> {
        self.skip();
        let (mut dot, mut exponent, mut n) = (false, false, 0);
        for (i, c) in self.0.iter().enumerate() {
            let before = if i == 0 { b'e' } else { self.0[i - 1] };
            match c {
                b'+' | b'-' if matches!(before, b'e' | b'E') => (),
                b'0'..=b'9' => (),
                b'.' if !dot && !exponent => dot = true,
                b'e' | b'E' if !exponent && i > 0 => exponent = true,
                _ => break,
            }
            n += 1
        }
        let text = std::str::from_utf8(&self.0[..n]).unwrap_or_default();
        let x: f32 = text.parse().map_err(|_| "a path has a wrong number")?;
        self.0 = &self.0[n..];
        if x.is_finite() && x.abs() < 1e7 {
            Ok(x)
        } else {
            Err("a path has a number that is too large".into())
        }
    }

    fn point(&mut self, base: Point) -> Result<Point, String> {
        Ok((base.0 + self.number()?, base.1 + self.number()?))
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn paths_are_read() {
        let path = parse("M10,10h5v-5.5.5zm1-1 2 2").unwrap();
        assert_eq!(path.parts.len(), 7);
        assert_eq!(path.last(), (13., 11.));
        let circle = parse("M0 5a5 5 0 1 1 10 0a5 5 0 1 1-10 0z").unwrap();
        let [l, t, r, b] = around(circle.flat(&Matrix::ONE)[0].0.iter().copied());
        for (got, wanted) in [(l, 0.), (t, 0.), (r, 10.), (b, 10.)] {
            assert!((got - wanted).abs() < 0.05, "{got} {wanted}");
        }
        for bad in ["5 5", "M", "M1 x", "Mé", "L1e99 1", "a1 1 0 2 1 1 1"] {
            assert!(parse(bad).is_err(), "{bad}");
        }
    }

    #[test]
    fn a_matrix_and_its_inverse_are_nothing() {
        let m = Matrix([2., 1., 3., -1., 1., 7.]);
        let (x, y) = m.inverse().unwrap().map(m.map((5., 6.)));
        assert!((x - 5.).abs() < 1e-4 && (y - 6.).abs() < 1e-4);
        assert!(Matrix([1., 1., 0., 1., 1., 0.]).inverse().is_none());
    }
}
