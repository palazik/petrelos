// SPDX-License-Identifier: GPL-3.0-or-later
//! Text and icons: shaping, and drawing each glyph once into a shared picture (the atlas).

use std::collections::HashMap;

use harfrust::{Buffer, Font, ShapeOptions, ShaperFont, shape};
use kurbo::{Affine, BezPath, Cap, Join, PathEl, Shape, Stroke, StrokeOpts};
use skrifa::instance::{Location, Size};
use skrifa::outline::{DrawSettings, OutlinePen};
use skrifa::{FontRef, GlyphId, MetadataProvider};

use crate::sheet::Sheet;

static ARCHIVO: &[u8] = include_bytes!("../fonts/Archivo.ttf");
/// The atlas: how wide it is, and how tall.
pub(crate) const ATLAS: u32 = 2048;
pub(crate) const TALL: u32 = 6144;

/// Weight 100 to 900, width 62 to 125.
#[derive(Clone, Copy, Debug, PartialEq, Eq, Hash)]
pub struct Face {
    pub weight: u16,
    pub width: u16,
}

impl Face {
    pub const fn new(weight: u16, width: u16) -> Self {
        Self { weight, width }
    }
}

/// An icon on a 24 by 24 grid, as SVG paths: lines, and areas that are filled.
#[derive(Clone, Copy, Debug, PartialEq, Eq, Hash)]
pub struct Icon {
    pub line: &'static str,
    pub solid: &'static str,
}

/// A shaped line of text, in units of the font size.
pub(crate) struct Run {
    pub glyphs: Vec<(u32, f32)>,
    pub width: f32,
}

/// Where a glyph is in the atlas, and where to draw it relative to its origin, in pixels.
#[derive(Clone, Copy)]
pub(crate) struct Slot {
    pub x: f32,
    pub y: f32,
    pub w: f32,
    pub h: f32,
    pub left: f32,
    pub top: f32,
}

#[derive(PartialEq, Eq, Hash)]
enum Key {
    Glyph(Face, u32, u32),
    Icon(Icon, u32),
}

struct Style {
    font: Font,
    location: Location,
}

pub struct Text {
    base: Font,
    outlines: FontRef<'static>,
    styles: HashMap<Face, Style>,
    /// In two steps, because a pair could only be looked up with a copy of the text, in every frame.
    runs: HashMap<Face, HashMap<String, Run>>,
    slots: HashMap<Key, Option<Slot>>,
    pub(crate) pixels: Vec<u8>,
    /// Rows that changed since the atlas was last sent to the GPU.
    pub(crate) dirty: Option<(u32, u32)>,
    /// Rows of the atlas: how far each is filled, where it begins, and how tall it is.
    rows: Vec<(u32, u32, u32)>,
    full: bool,
    /// All letters are this much heavier than they are asked for.
    heavier: u16,
    pub(crate) sheet: Sheet,
}

impl Default for Text {
    fn default() -> Self {
        Self::new()
    }
}

impl Text {
    pub fn new() -> Self {
        Self {
            base: Font::new(ARCHIVO, 0).expect("the built-in font is valid"),
            outlines: FontRef::new(ARCHIVO).expect("the built-in font is valid"),
            styles: HashMap::new(),
            runs: HashMap::new(),
            slots: HashMap::new(),
            pixels: vec![0; (ATLAS * TALL) as usize],
            dirty: Some((0, TALL)),
            rows: Vec::new(),
            full: false,
            heavier: 0,
            sheet: Sheet::default(),
        }
    }

    /// Draws all text bolder. What is as wide as its text has to be measured again.
    pub fn set_bold(&mut self, on: bool) {
        self.heavier = if on { 130 } else { 0 };
    }

    fn worn(&self, face: Face) -> Face {
        Face {
            weight: face.weight + self.heavier,
            ..face
        }
    }

    /// How many letters and signs there are, and how much of the atlas they take.
    pub fn drawn(&self) -> (usize, f32) {
        let used = self.rows.last().map_or(0, |row| row.1 + row.2);
        (self.slots.len(), used as f32 / TALL as f32)
    }

    /// Call before building a frame. Starts the atlas again if the last frame filled it.
    pub fn begin(&mut self) {
        self.sheet.begin();
        if self.full {
            self.slots.clear();
            self.pixels.fill(0);
            self.dirty = Some((0, TALL));
            self.rows.clear();
            self.full = false;
        }
        if self.runs.values().map(HashMap::len).sum::<usize>() > 2000 {
            self.runs.clear();
        }
    }

    fn style(&mut self, face: Face) -> &Style {
        self.styles.entry(face).or_insert_with(|| {
            let axes = [("wght", face.weight as f32), ("wdth", face.width as f32)];
            Style {
                font: self.base.instance_builder().variations(axes).build(),
                location: self.outlines.axes().location(axes),
            }
        })
    }

    pub(crate) fn run(&mut self, face: Face, text: &str) -> &Run {
        let face = self.worn(face);
        let known = self.runs.get(&face);
        if !known.is_some_and(|runs| runs.contains_key(text)) {
            let run = shape_line(&self.style(face).font, text);
            let runs = self.runs.entry(face).or_default();
            runs.insert(text.to_owned(), run);
        }
        &self.runs[&face][text]
    }

    /// The width of a line at a font size.
    pub fn width(&mut self, face: Face, size: f32, text: &str) -> f32 {
        self.run(face, text).width * size
    }

    /// Whether there is a shape for a letter.
    pub fn has(&self, letter: char) -> bool {
        self.outlines.charmap().map(letter).is_some()
    }

    /// How much looser letters are set, in units of the size. Large text is set a little tighter, small
    /// text a little looser.
    pub(crate) fn tracking(size: f32) -> f32 {
        (0.004 - 0.00062 * (size - 14.0)).clamp(-0.04, 0.008)
    }

    /// The width of a line as `Painter::text` draws it.
    pub fn drawn_width(&mut self, face: Face, size: f32, text: &str) -> f32 {
        let run = self.run(face, text);
        let count = run.glyphs.len().saturating_sub(1) as f32;
        (run.width + count * Self::tracking(size)) * size
    }

    /// The shapes of a line as `Painter::text` draws it, each a closed row of points. They begin at the
    /// start of its baseline, with y down.
    pub fn shapes(&mut self, face: Face, size: f32, text: &str) -> Vec<Vec<(f32, f32)>> {
        let glyphs = self.run(face, text).glyphs.clone();
        let face = self.worn(face);
        self.style(face);
        let outlines = self.outlines.outline_glyphs();
        let mut all = Vec::new();
        for (i, (id, x)) in glyphs.into_iter().enumerate() {
            let Some(outline) = outlines.get(GlyphId::new(id)) else {
                continue;
            };
            let mut pen = Pen(BezPath::new());
            let location = &self.styles[&face].location;
            let _ = outline.draw(DrawSettings::unhinted(Size::new(size), location), &mut pen);
            let x = (x + i as f32 * Self::tracking(size)) * size;
            let at = |p: kurbo::Point| (x + p.x as f32, p.y as f32);
            kurbo::flatten(&pen.0, 0.05, |element| match element {
                PathEl::MoveTo(p) => all.push(vec![at(p)]),
                PathEl::LineTo(p) => {
                    if let Some(line) = all.last_mut() {
                        line.push(at(p));
                    }
                }
                _ => {}
            });
        }
        all
    }

    /// A glyph drawn `size` pixels per em. `None` for a space, or if the atlas is full.
    pub(crate) fn glyph(&mut self, face: Face, id: u32, size: u32) -> Option<Slot> {
        let face = self.worn(face);
        let key = Key::Glyph(face, id, size);
        if let Some(slot) = self.slots.get(&key) {
            return *slot;
        }
        self.style(face);
        let mut pen = Pen(BezPath::new());
        if let Some(outline) = self.outlines.outline_glyphs().get(GlyphId::new(id)) {
            let settings =
                DrawSettings::unhinted(Size::new(size as f32), &self.styles[&face].location);
            let _ = outline.draw(settings, &mut pen);
        }
        self.add(key, &pen.0)
    }

    pub(crate) fn icon(&mut self, icon: Icon, size: u32) -> Option<Slot> {
        let key = Key::Icon(icon, size);
        if let Some(slot) = self.slots.get(&key) {
            return *slot;
        }
        let stroke = Stroke::new(1.9)
            .with_caps(Cap::Round)
            .with_join(Join::Round);
        let line = BezPath::from_svg(icon.line).expect("icon lines are valid");
        let mut path = kurbo::stroke(line, &stroke, &StrokeOpts::default(), 0.005);
        path.extend(BezPath::from_svg(icon.solid).expect("icon areas are valid"));
        path.apply_affine(Affine::scale(size as f64 / 24.0));
        self.add(key, &path)
    }

    fn add(&mut self, key: Key, path: &BezPath) -> Option<Slot> {
        let bounds = path.bounding_box();
        if path.elements().is_empty() || bounds.width() <= 0.0 {
            self.slots.insert(key, None);
            return None;
        }
        // One empty pixel all around, so that smooth sampling never reaches a neighbour.
        let (left, top) = (bounds.x0.floor() - 1.0, bounds.y0.floor() - 1.0);
        let w = (bounds.x1.ceil() + 1.0 - left) as u32;
        let h = (bounds.y1.ceil() + 1.0 - top) as u32;
        let (x, y) = self.place(w, h)?;
        let mask = fill(path, -left, -top, w as usize, h as usize);
        for (row, line) in mask.chunks_exact(w as usize).enumerate() {
            let start = ((y + row as u32) * ATLAS + x) as usize;
            self.pixels[start..start + line.len()].copy_from_slice(line);
        }
        let (a, b) = self.dirty.unwrap_or((y, y));
        self.dirty = Some((a.min(y), b.max(y + h)));
        let slot = Slot {
            x: x as f32,
            y: y as f32,
            w: w as f32,
            h: h as f32,
            left: left as f32,
            top: top as f32,
        };
        self.slots.insert(key, Some(slot));
        Some(slot)
    }

    /// Finds room in a row of about the same height, or starts a new one.
    fn place(&mut self, w: u32, h: u32) -> Option<(u32, u32)> {
        let fits =
            |row: &&mut (u32, u32, u32)| row.0 + w <= ATLAS && h <= row.2 && row.2 <= h + h / 3 + 4;
        if let Some(row) = self.rows.iter_mut().filter(fits).min_by_key(|row| row.2) {
            row.0 += w;
            return Some((row.0 - w, row.1));
        }
        let y = self.rows.last().map_or(0, |row| row.1 + row.2);
        // A little taller, for the letters that come next.
        let tall = (h + h / 8).min(TALL.saturating_sub(y)).max(h);
        if w > ATLAS || y + tall > TALL {
            self.full = true;
            return None;
        }
        self.rows.push((w, y, tall));
        Some((0, y))
    }
}

fn shape_line(font: &Font, text: &str) -> Run {
    let em = font.units_per_em() as f32;
    let mut buffer = Buffer::new();
    buffer.push_str(text);
    buffer.guess_segment_properties();
    let mut run = Run {
        glyphs: Vec::new(),
        width: 0.0,
    };
    if shape(&ShaperFont::new(font), &mut buffer, ShapeOptions::new()).is_ok() {
        for (info, position) in buffer.glyph_infos().iter().zip(buffer.glyph_positions()) {
            run.glyphs
                .push((info.glyph_id, run.width + position.x_offset as f32 / em));
            run.width += position.x_advance as f32 / em;
        }
    }
    run
}

/// Collects an outline with y pointing down.
struct Pen(BezPath);

impl OutlinePen for Pen {
    fn move_to(&mut self, x: f32, y: f32) {
        self.0.move_to((x as f64, -y as f64));
    }
    fn line_to(&mut self, x: f32, y: f32) {
        self.0.line_to((x as f64, -y as f64));
    }
    fn quad_to(&mut self, cx: f32, cy: f32, x: f32, y: f32) {
        self.0
            .quad_to((cx as f64, -cy as f64), (x as f64, -y as f64));
    }
    fn curve_to(&mut self, ax: f32, ay: f32, bx: f32, by: f32, x: f32, y: f32) {
        self.0.curve_to(
            (ax as f64, -ay as f64),
            (bx as f64, -by as f64),
            (x as f64, -y as f64),
        );
    }
    fn close(&mut self) {
        self.0.close_path();
    }
}

/// Fills a path with exact edge coverage. Each edge adds the area to its right, then a running sum
/// along every row turns that into how much of each pixel is inside.
fn fill(path: &BezPath, dx: f64, dy: f64, w: usize, h: usize) -> Vec<u8> {
    let mut area = vec![0.0_f32; w * h + 2];
    let (mut start, mut last) = ((0.0, 0.0), (0.0, 0.0));
    let at = |p: kurbo::Point| ((p.x + dx) as f32, (p.y + dy) as f32);
    kurbo::flatten(path, 0.02, |element| match element {
        PathEl::MoveTo(p) => {
            edge(&mut area, w, h, last, start);
            (start, last) = (at(p), at(p));
        }
        PathEl::LineTo(p) => {
            edge(&mut area, w, h, last, at(p));
            last = at(p);
        }
        PathEl::ClosePath => {
            edge(&mut area, w, h, last, start);
            last = start;
        }
        _ => {}
    });
    edge(&mut area, w, h, last, start);
    let mut out = Vec::with_capacity(w * h);
    for row in area[..w * h].chunks_exact(w) {
        let mut sum = 0.0;
        out.extend(row.iter().map(|a| {
            sum += a;
            (sum.abs().min(1.0) * 255.0 + 0.5) as u8
        }));
    }
    out
}

fn edge(area: &mut [f32], w: usize, h: usize, a: (f32, f32), b: (f32, f32)) {
    if a.1 == b.1 {
        return;
    }
    let (sign, a, b) = if a.1 < b.1 { (1.0, a, b) } else { (-1.0, b, a) };
    let slope = (b.0 - a.0) / (b.1 - a.1);
    let mut x = a.0;
    for y in a.1.max(0.0) as usize..(b.1.ceil() as usize).min(h) {
        let tall = ((y + 1) as f32).min(b.1) - (y as f32).max(a.1);
        let next = x + slope * tall;
        let d = sign * tall;
        let (x0, x1) = if x < next { (x, next) } else { (next, x) };
        let (first, end) = (x0.floor(), x1.ceil());
        let i = y * w + (first.max(0.0) as usize).min(w - 1);
        if end <= first + 1.0 {
            // Within one pixel.
            let middle = (x0 + x1) * 0.5 - first;
            area[i] += d * (1.0 - middle);
            area[i + 1] += d * middle;
        } else {
            let s = 1.0 / (x1 - x0);
            let left = 1.0 - (x0 - first);
            let a0 = 0.5 * s * left * left;
            let right = x1 - end + 1.0;
            let am = 0.5 * s * right * right;
            let n = (end - first) as usize;
            area[i] += d * a0;
            if n == 2 {
                area[i + 1] += d * (1.0 - a0 - am);
            } else {
                let a1 = s * (1.5 - (x0 - first));
                area[i + 1] += d * (a1 - a0);
                for k in 2..n - 1 {
                    area[i + k] += d * s;
                }
                let a2 = a1 + (n as f32 - 3.0) * s;
                area[i + n - 1] += d * (1.0 - a2 - am);
            }
            area[i + n] += d * am;
        }
        x = next;
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn fills_exactly() {
        let mut path = BezPath::new();
        for (i, p) in [(1.0, 1.0), (4.5, 1.0), (4.5, 3.0), (1.0, 3.0)]
            .iter()
            .enumerate()
        {
            if i == 0 {
                path.move_to(*p)
            } else {
                path.line_to(*p)
            }
        }
        path.close_path();
        let mask = fill(&path, 0.0, 0.0, 6, 4);
        assert_eq!(mask[0..6], [0; 6]);
        assert_eq!(mask[6..12], [0, 255, 255, 255, 128, 0]);
        assert_eq!(mask[18..24], [0; 6]);
    }

    #[test]
    fn a_circle_has_the_right_area() {
        let path = kurbo::Circle::new((20.0, 20.0), 15.0).to_path(0.01);
        let sum: f64 = fill(&path, 0.0, 0.0, 40, 40)
            .iter()
            .map(|&v| v as f64 / 255.0)
            .sum();
        assert!((sum - std::f64::consts::PI * 225.0).abs() < 1.5, "{sum}");
    }

    #[test]
    fn heavier_text_is_wider_and_glyphs_are_kept() {
        let mut text = Text::new();
        let light = text.width(Face::new(400, 100), 20.0, "Messages");
        let bold = text.width(Face::new(800, 100), 20.0, "Messages");
        assert!(light > 60.0 && bold > light, "{light} {bold}");
        let id = text.run(Face::new(400, 100), "M").glyphs[0].0;
        let first = text.glyph(Face::new(400, 100), id, 40).unwrap();
        let again = text.glyph(Face::new(400, 100), id, 40).unwrap();
        assert_eq!((first.x, first.y), (again.x, again.y));
        assert!(first.top < -20.0 && first.h > 25.0);
    }

    #[test]
    fn a_full_atlas_starts_again() {
        let mut text = Text::new();
        let face = Face::new(700, 100);
        let id = text.run(face, "W").glyphs[0].0;
        let mut size = 400;
        while text.glyph(face, id, size).is_some() {
            size += 1;
        }
        text.begin();
        assert!(text.glyph(face, id, size).is_some());
    }
}
