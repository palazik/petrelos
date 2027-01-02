// SPDX-License-Identifier: GPL-3.0-or-later
//! Writes what canvases remember as the pages of a PDF file: shapes stay shapes, and text stays text
//! that can be found and copied. What the format has no words for becomes a picture.
use super::canvas::{Canvas, Paint, Target, rgba};
use super::path::{Matrix, Part, Path, Point};
use super::raster::{Filter, Ink};
use super::tape::{Op, Room, Shared, Thing, What, look};
use super::*;
use crate::{Measure, picture_id};
use std::collections::{BTreeMap, BTreeSet, HashMap};
use std::fmt::Write;

/// How deep tapes may play each other.
const DEEP: usize = 64;
/// How many pixels a picture of something may have, and how many go on one unit of the page.
const PIXELS: f32 = 4e6;
const FINE: f32 = 3.;
/// Letters are asked for in this size, and written in thousandths of it.
const LARGE: f32 = 100.;

const BOLD: i32 = 1;
const UNDERLINE: i32 = 2;
const STRIKE: i32 = 4;
const ITALIC: i32 = 8;

/// The parts of the file, counted from 1.
#[derive(Default)]
struct Book {
    parts: Vec<Vec<u8>>,
    /// Pictures that are in it already, and whether one can see through them.
    pictures: HashMap<(u64, String), (usize, bool)>,
    looks: HashMap<String, usize>,
    fonts: Vec<Font>,
    signs: HashMap<(char, bool, bool), usize>,
    /// Plain and bold letters that every reader has, for a host that knows no shapes.
    common: [Option<usize>; 2],
}

/// A font of our own with at most 256 letters.
struct Font {
    part: usize,
    signs: Vec<Sign>,
}

struct Sign {
    part: usize,
    wide: f32,
    letter: char,
}

/// Operators, and what they name.
#[derive(Default)]
struct Sheet {
    out: String,
    uses: BTreeSet<(&'static str, usize)>,
    /// From the canvas to what the patterns of this sheet are counted from.
    base: Option<Matrix>,
}

#[derive(Clone)]
struct State {
    m: Matrix,
    alpha: f32,
    clip: [f32; 4],
}

/// A layer that has begun.
struct Begun {
    sheet: Sheet,
    flawed: bool,
    paint: Arc<Paint>,
    /// Where it began in its tape.
    at: usize,
}

struct Page<'a> {
    book: &'a mut Book,
    sheet: Sheet,
    state: State,
    stack: Vec<(State, Option<Begun>)>,
    size: [f32; 2],
    /// Something here needs to know what is below it, so only pixels can show it.
    flawed: bool,
}

/// Whether something can be painted in the words of the format.
enum Ready {
    Yes,
    /// It cannot be seen.
    Nothing,
    Picture,
}

fn put(out: &mut String, v: f32) {
    let v = if v.is_finite() {
        v.clamp(-1e7, 1e7)
    } else {
        0.
    };
    let text = format!("{v:.3}");
    let text = text.trim_end_matches('0').trim_end_matches('.');
    out.push_str(if text == "-0" { "0" } else { text });
    out.push(' ');
}

fn row(values: &[f32]) -> String {
    let mut out = String::new();
    values.iter().for_each(|&v| put(&mut out, v));
    out
}

/// A matrix in the order of the format.
fn order(m: &Matrix) -> String {
    let [a, b, c, d, e, f] = m.0;
    // Turned letters need more than three places.
    [a, d, b, e]
        .iter()
        .fold(String::new(), |all, v| all + &format!("{v:.6} "))
        + &row(&[c, f])
}

fn draw(out: &mut String, path: &Path, m: &Matrix) {
    let mut last = (0., 0.);
    for part in &path.moved(m).parts {
        let (points, sign): (&[Point], _) = match part {
            Part::Move(p) => (&[*p], "m\n"),
            Part::Line(p) => (&[*p], "l\n"),
            Part::Quad(a, p) => {
                let toward = |q: Point| (q.0 + (a.0 - q.0) * 2. / 3., q.1 + (a.1 - q.1) * 2. / 3.);
                (&[toward(last), toward(*p), *p], "c\n")
            }
            Part::Cubic(a, b, p) => (&[*a, *b, *p], "c\n"),
            Part::Close => (&[], "h\n"),
        };
        for p in points {
            put(out, p.0);
            put(out, p.1);
            last = *p;
        }
        out.push_str(sign);
    }
}

fn boxed(area: [f32; 4]) -> Path {
    let mut path = Path::default();
    path.rect(area, false);
    path
}

fn meet(a: [f32; 4], b: [f32; 4]) -> [f32; 4] {
    [
        a[0].max(b[0]),
        a[1].max(b[1]),
        a[2].min(b[2]),
        a[3].min(b[3]),
    ]
}

/// What the format calls a way in which colours meet. Some ways are only the same for colours that hide
/// what is below them.
fn meeting(mode: i32, hides: bool) -> Option<&'static str> {
    Some(match mode {
        3 => "Normal",
        1 if hides => "Normal",
        13 if hides => "Multiply",
        14 => "Screen",
        15 => "Overlay",
        16 => "Darken",
        17 => "Lighten",
        _ => return None,
    })
}

/// Whether each letter looks the same wherever it stands.
fn is_simple(c: char) -> bool {
    !matches!(c, '\u{300}'..='\u{36f}' | '\u{483}'..='\u{489}' | '\u{1ab0}'..='\u{1aff}' | '\u{1dc0}'..='\u{1dff}' | '\u{20d0}'..='\u{20ff}' | '\u{fe00}'..='\u{fe0f}')
        && matches!(c, ' '..='\u{58f}' | '\u{1e00}'..='\u{2fff}' | '\u{3000}'..='\u{a4cf}' | '\u{ac00}'..='\u{d7a3}' | '\u{f900}'..='\u{fb06}' | '\u{ff00}'..='\u{ffef}')
}

fn is_backwards(c: char) -> bool {
    matches!(c, '\u{590}'..='\u{8ff}' | '\u{fb1d}'..='\u{fdff}' | '\u{fe70}'..='\u{fefc}')
}

/// The colours of a shader, as a function from 0..1. `parts` picks what to tell of each colour.
fn colors(stops: &[(f32, [f32; 4])], parts: fn([f32; 4]) -> Vec<f32>) -> Option<String> {
    let (first, last) = (stops.first()?, stops.last()?);
    let mut all = vec![(0., first.1)];
    all.extend_from_slice(stops);
    all.push((1., last.1));
    let (mut steps, mut ends) = (vec![], vec![]);
    let mut from = all[0];
    for &(at, color) in &all[1..] {
        let at = at.clamp(0., 1.);
        if at > from.0 + 1e-5 {
            let (a, b) = (row(&parts(from.1)), row(&parts(color)));
            steps.push(format!(
                "<</FunctionType 2/Domain[0 1]/N 1/C0[{a}]/C1[{b}]>>"
            ));
            ends.push(at);
        }
        from = (at.max(from.0), color);
    }
    ends.pop();
    if steps.len() == 1 {
        return steps.pop();
    }
    Some(format!(
        "<</FunctionType 3/Domain[0 1]/Bounds[{}]/Encode[{}]/Functions[{}]>>",
        ends.iter()
            .fold(String::new(), |all, v| all + &format!("{v:.5} ")),
        "0 1 ".repeat(steps.len()),
        steps.concat()
    ))
}

/// A line or a circle of colours: what it is, and the matrix from its own place to the shape's.
fn shading(
    kind: u8,
    way: &Matrix,
    stops: &[(f32, [f32; 4])],
    space: &str,
    parts: fn([f32; 4]) -> Vec<f32>,
) -> Option<(String, Matrix)> {
    let function = colors(stops, parts)?;
    let (number, place, m) = if kind == 0 {
        let [a, b, c, ..] = way.0;
        let long = a * a + b * b;
        if long <= 0. || !long.is_finite() {
            return None;
        }
        let (x, y) = (a / long, b / long);
        let m = Matrix([x, -y, -c * x, y, x, -c * y]);
        (2, "0 0 1 0", m)
    } else {
        (3, "0 0 0 0 0 1", way.inverse()?)
    };
    let text = format!(
        "<</ShadingType {number}/ColorSpace/{space}/Coords[{place}]/Extend[true true]/Function {function}>>"
    );
    Some((text, m))
}

impl Book {
    fn part(&mut self, bytes: impl Into<Vec<u8>>) -> usize {
        self.parts.push(bytes.into());
        self.parts.len()
    }

    fn stream(&mut self, about: &str, data: &[u8]) -> usize {
        let data = miniz_oxide::deflate::compress_to_vec_zlib(data, 6);
        let long = data.len();
        let mut all =
            format!("<<{about}/Filter/FlateDecode/Length {long}>>\nstream\n").into_bytes();
        all.extend(data);
        all.extend(b"\nendstream");
        self.part(all)
    }

    /// Colours or numbers of pixels, each line told by how it differs from the one before.
    fn pixels(&mut self, about: &str, data: &[u8], line: usize, deep: usize) -> usize {
        let mut out = Vec::with_capacity(data.len() + data.len() / line.max(1));
        let mut above = vec![0; line];
        for now in data.chunks_exact(line.max(1)) {
            let left = |i: usize| if i < deep { 0 } else { now[i - deep] };
            let cost = |v: u8| u32::from(v.min(v.wrapping_neg()));
            let beside: u32 = (0..line).map(|i| cost(now[i].wrapping_sub(left(i)))).sum();
            let below: u32 = (0..line).map(|i| cost(now[i].wrapping_sub(above[i]))).sum();
            if beside < below {
                out.push(1);
                out.extend((0..line).map(|i| now[i].wrapping_sub(left(i))));
            } else {
                out.push(2);
                out.extend((0..line).map(|i| now[i].wrapping_sub(above[i])));
            }
            above.copy_from_slice(now);
        }
        let wide = line / deep;
        let how = format!(
            "/DecodeParms<</Predictor 15/Colors {deep}/BitsPerComponent 8/Columns {wide}>>"
        );
        self.stream(&format!("{about}{how}"), &out)
    }

    /// Brings a picture into the file once. Also tells whether one can see through it.
    fn picture(&mut self, picture: &Picture, filter: Option<&Filter>) -> (usize, bool) {
        let key = (picture.identity, format!("{filter:?}"));
        if let Some(known) = self.pictures.get(&key) {
            return *known;
        }
        let pixels = picture.rgba.as_chunks::<4>().0;
        let (mut rgb, mut faint) = (Vec::with_capacity(pixels.len() * 3), vec![]);
        let mut last = None;
        for &p in pixels {
            let color = match (filter, last) {
                (None, _) => p,
                (_, Some((of, color))) if of == p => color,
                (Some(f), _) => f
                    .apply(p.map(|v| f32::from(v) / 255.))
                    .map(|v| (v * 255. + 0.5) as u8),
            };
            last = Some((p, color));
            rgb.extend(&color[..3]);
            faint.push(color[3]);
        }
        let (w, h) = (picture.width, picture.height);
        let about = format!(
            "/Type/XObject/Subtype/Image/Width {w}/Height {h}/BitsPerComponent 8/ColorSpace"
        );
        let glass = faint.iter().any(|&a| a != 255);
        let mask = if glass {
            let part = self.pixels(&format!("{about}/DeviceGray"), &faint, w as usize, 1);
            format!("/SMask {part} 0 R")
        } else {
            String::new()
        };
        let about = format!("{about}/DeviceRGB{mask}");
        let part = self.pixels(&about, &rgb, w as usize * 3, 3);
        self.pictures.insert(key, (part, glass));
        (part, glass)
    }

    /// The part that holds something which is the same for many.
    fn look(&mut self, text: String) -> usize {
        if let Some(&known) = self.looks.get(&text) {
            return known;
        }
        let part = self.part(text.as_bytes());
        self.looks.insert(text, part);
        part
    }

    /// Where a letter is: its font, and its number there.
    fn sign(
        &mut self,
        measure: &dyn Measure,
        letter: char,
        bold: bool,
        seen: bool,
    ) -> (usize, usize) {
        let key = (letter, bold, seen);
        if let Some(at) = self.signs.get(&key) {
            return (at / 256, at % 256);
        }
        let text = letter.to_string();
        let wide = measure.width(&text, LARGE, bold) * 1000. / LARGE;
        let mut path = Path::default();
        if seen {
            path = letters(measure, &text, LARGE, bold);
        }
        let up = Matrix([1000., 0., 0., 0., -1000., 0.]);
        let [l, t, r, b] = up.bounds(path.bounds());
        let mut out = row(&[wide, 0., l.floor(), t.floor(), r.ceil(), b.ceil()]);
        out.push_str("d1\n");
        draw(&mut out, &path, &up);
        if !path.parts.is_empty() {
            out.push_str("f\n");
        }
        let part = self.stream("", out.as_bytes());
        if self.fonts.last().is_none_or(|f| f.signs.len() == 256) {
            let part = self.part(vec![]);
            let signs = vec![];
            self.fonts.push(Font { part, signs });
        }
        let font = self.fonts.len() - 1;
        let signs = &mut self.fonts[font].signs;
        signs.push(Sign { part, wide, letter });
        let at = signs.len() - 1;
        self.signs.insert(key, font * 256 + at);
        (font, at)
    }

    fn common(&mut self, measure: &dyn Measure, bold: bool) -> usize {
        if let Some(part) = self.common[usize::from(bold)] {
            return part;
        }
        let name = if bold { "Helvetica-Bold" } else { "Helvetica" };
        let wide = (32..=255u8).map(|c| {
            let text = char::from(c).to_string();
            measure.width(&text, LARGE, bold) * 1000. / LARGE
        });
        let wide = row(&wide.collect::<Vec<_>>());
        let part = self.part(format!(
            "<</Type/Font/Subtype/Type1/BaseFont/{name}/Encoding/WinAnsiEncoding/FirstChar 32/LastChar 255/Widths[{wide}]>>"
        ));
        self.common[usize::from(bold)] = Some(part);
        part
    }

    /// Writes down the fonts, now that all their letters are known.
    fn end_fonts(&mut self) {
        for font in std::mem::take(&mut self.fonts) {
            let (mut wide, mut names, mut shapes) = (vec![], String::new(), String::new());
            let mut lines = vec![];
            for (i, sign) in font.signs.iter().enumerate() {
                wide.push(sign.wide);
                let _ = write!(names, "/g{i}");
                let _ = write!(shapes, "/g{i} {} 0 R", sign.part);
                let mut units = [0; 2];
                let units = sign.letter.encode_utf16(&mut units);
                let code = units
                    .iter()
                    .fold(String::new(), |all, u| all + &format!("{u:04X}"));
                lines.push(format!("<{i:02X}><{code}>\n"));
            }
            let mut map = String::from(
                "/CIDInit/ProcSet findresource begin\n12 dict begin\nbegincmap\n/CIDSystemInfo<</Registry(Adobe)/Ordering(UCS)/Supplement 0>>def\n/CMapName/Adobe-Identity-UCS def\n/CMapType 2 def\n1 begincodespacerange\n<00><FF>\nendcodespacerange\n",
            );
            for some in lines.chunks(100) {
                let _ = writeln!(
                    map,
                    "{} beginbfchar\n{}endbfchar",
                    some.len(),
                    some.concat()
                );
            }
            map.push_str("endcmap\nCMapName currentdict/CMap defineresource pop\nend\nend");
            let map = self.stream("", map.as_bytes());
            let (last, wide) = (wide.len() - 1, row(&wide));
            self.parts[font.part - 1] = format!(
                "<</Type/Font/Subtype/Type3/FontBBox[0 -250 1000 950]/FontMatrix[0.001 0 0 0.001 0 0]/FirstChar 0/LastChar {last}/Widths[{wide}]/Encoding<</Type/Encoding/Differences[0{names}]>>/CharProcs<<{shapes}>>/ToUnicode {map} 0 R/Resources<<>>>>"
            )
            .into_bytes();
        }
    }

    fn end(mut self, pages: &[usize]) -> Vec<u8> {
        self.end_fonts();
        let kids = pages
            .iter()
            .fold(String::new(), |all, p| all + &format!("{p} 0 R "));
        self.parts[0] = b"<</Type/Catalog/Pages 2 0 R>>".to_vec();
        self.parts[1] = format!("<</Type/Pages/Count {}/Kids[{kids}]>>", pages.len()).into_bytes();
        // The second line tells programs that this is not only text.
        let mut out = b"%PDF-1.4\n%\xe2\xe3\xcf\xd3\n".to_vec();
        let count = self.parts.len() + 1;
        let mut places = format!("xref\n0 {count}\n0000000000 65535 f \n");
        for (i, part) in self.parts.iter().enumerate() {
            let _ = writeln!(places, "{:010} 00000 n ", out.len());
            out.extend(format!("{} 0 obj\n", i + 1).bytes());
            out.extend(part);
            out.extend(b"\nendobj\n");
        }
        let at = out.len();
        out.extend(places.bytes());
        out.extend(
            format!("trailer\n<</Size {count}/Root 1 0 R>>\nstartxref\n{at}\n%%EOF\n").bytes(),
        );
        out
    }
}

impl Sheet {
    /// A name for a part of the file.
    fn name(&mut self, kind: &'static str, part: usize) -> String {
        self.uses.insert((kind, part));
        format!("/{}{part}", &kind[..1])
    }

    fn resources(&self) -> String {
        let mut kinds = BTreeMap::<_, String>::new();
        for (kind, part) in &self.uses {
            let _ = write!(
                kinds.entry(kind).or_default(),
                "/{}{part} {part} 0 R",
                &kind[..1]
            );
        }
        let all = kinds.iter().map(|(kind, all)| format!("/{kind}<<{all}>>"));
        format!("/Resources<<{}>>", all.collect::<String>())
    }
}

/// The shapes of letters, where 1 is their size.
fn letters(measure: &dyn Measure, text: &str, size: f32, bold: bool) -> Path {
    let mut path = Path::default();
    for line in measure.outline(text, size, bold) {
        for (i, (x, y)) in line.into_iter().enumerate() {
            let p = (x / size, y / size);
            path.add(if i == 0 { Part::Move(p) } else { Part::Line(p) });
        }
        path.add(Part::Close);
    }
    path
}

impl Page<'_> {
    fn save(&mut self) {
        self.sheet.out.push_str("q\n");
        self.stack.push((self.state.clone(), None));
    }

    fn clip(&mut self, path: &Path, outside: bool) {
        if outside && path.parts.is_empty() {
            return;
        }
        let m = self.state.m;
        let out = &mut self.sheet.out;
        if outside {
            // Everything, without what is in the path.
            let [w, h] = self.size;
            draw(out, &boxed([-w, -h, 2. * w, 2. * h]), &Matrix::ONE);
        } else {
            self.state.clip = meet(self.state.clip, m.bounds(path.bounds()));
        }
        draw(out, path, &m);
        out.push_str(match path {
            path if path.parts.is_empty() => "0 0 0 0 re W n\n",
            path if outside || path.even => "W* n\n",
            _ => "W n\n",
        });
    }

    /// Begins a layer. What follows is written on a sheet of its own.
    fn begin(&mut self, area: Option<[f32; 4]>, paint: &Arc<Paint>, at: usize) {
        let sheet = std::mem::take(&mut self.sheet);
        let flawed = std::mem::take(&mut self.flawed);
        let begun = Begun {
            sheet,
            flawed,
            paint: paint.clone(),
            at,
        };
        self.stack.push((self.state.clone(), Some(begun)));
        self.state.alpha = 1.;
        if let Some(area) = area {
            self.clip(&boxed(area), false);
        }
    }

    /// Chooses how faint something is, and how it meets what is below.
    fn meet(&mut self, alpha: f32, way: &str, mask: Option<usize>) {
        let mut a = String::new();
        put(&mut a, alpha.clamp(0., 1.));
        let mask = mask.map_or(String::new(), |part| {
            format!("/SMask<</Type/Mask/S/Luminosity/G {part} 0 R>>")
        });
        let part = self.book.look(format!("<</ca {a}/CA {a}/BM/{way}{mask}>>"));
        let name = self.sheet.name("ExtGState", part);
        let _ = writeln!(self.sheet.out, "{name} gs");
    }

    /// Saves, and gets ready to paint something within an area. If that works, `Q` has to follow.
    fn ink(&mut self, paint: &Paint, area: [f32; 4]) -> Ready {
        let seen = meet(area, self.state.clip);
        if paint.mode == 2 || seen[2] <= seen[0] || seen[3] <= seen[1] {
            return Ready::Nothing;
        }
        let change = |c| paint.filter.as_ref().map_or(c, |f| f.apply(c));
        let Some(ink) = &paint.ink else {
            let [r, g, b, a] = change(rgba(paint.color));
            let alpha = a * self.state.alpha;
            let Some(way) = meeting(paint.mode, alpha >= 1.) else {
                self.flawed = true;
                return Ready::Nothing;
            };
            if alpha < 0.002 {
                return Ready::Nothing;
            }
            self.sheet.out.push_str("q\n");
            self.meet(alpha, way, None);
            let color = row(&[r, g, b]);
            let _ = writeln!(self.sheet.out, "{color}rg {color}RG");
            return Ready::Yes;
        };
        let Ink::Blend(kind @ 0..=1, way, stops, 0) = ink else {
            return Ready::Picture;
        };
        let stops: Vec<_> = stops.iter().map(|&(at, c)| (at, change(c))).collect();
        let Some(first) = stops.first() else {
            return Ready::Nothing;
        };
        let even = stops.iter().all(|s| s.1[3] == first.1[3]);
        let alpha = paint.alpha() * self.state.alpha * if even { first.1[3] } else { 1. };
        let Some(name) = meeting(paint.mode, even && alpha >= 1.) else {
            self.flawed = true;
            return Ready::Nothing;
        };
        let Some((text, own)) = shading(*kind, way, &stops, "DeviceRGB", |c| c[..3].to_vec())
        else {
            return Ready::Picture;
        };
        if alpha < 0.002 {
            return Ready::Nothing;
        }
        let m = self.state.m.with(&own);
        let mask = (!even)
            .then(|| shading(*kind, way, &stops, "DeviceGray", |c| vec![c[3]]))
            .flatten();
        let mask = mask.map(|(text, _)| {
            let part = self.book.part(text);
            let mut sheet = Sheet::default();
            let name = sheet.name("Shading", part);
            let out = format!("{}cm {name} sh", order(&m));
            let (around, uses) = (row(&seen), sheet.resources());
            let about = format!("/Type/XObject/Subtype/Form/BBox[{around}]{uses}/Group<</S/Transparency/CS/DeviceGray>>");
            self.book.stream(&about, out.as_bytes())
        });
        let on = self.sheet.base.map_or(m, |base| base.with(&m));
        let part = self.book.part(format!(
            "<</PatternType 2/Matrix[{}]/Shading {text}>>",
            order(&on)
        ));
        self.sheet.out.push_str("q\n");
        self.meet(alpha, name, mask);
        let name = self.sheet.name("Pattern", part);
        let _ = writeln!(
            self.sheet.out,
            "/Pattern cs /Pattern CS {name} scn {name} SCN"
        );
        Ready::Yes
    }

    /// Puts a picture down. The matrix leads from its pixels to the page.
    fn picture(&mut self, picture: &Picture, m: &Matrix, paint: &Paint, alpha: f32) {
        if picture.width == 0 || picture.height == 0 || alpha < 0.002 || paint.mode == 2 {
            return;
        }
        let (part, glass) = self.book.picture(picture, paint.filter.as_ref());
        let Some(way) = meeting(paint.mode, alpha >= 1. && !glass) else {
            self.flawed = true;
            return;
        };
        let (w, h) = (picture.width as f32, picture.height as f32);
        self.sheet.out.push_str("q\n");
        self.meet(alpha, way, None);
        let name = self.sheet.name("XObject", part);
        let on = order(&m.with(&Matrix([w, 0., 0., 0., -h, h])));
        let _ = writeln!(self.sheet.out, "{on}cm {name} Do Q");
    }

    /// The text, from where its first letter starts. `wants` says how far it is to the next letter.
    fn letters(&mut self, m: &Matrix, signs: &[(String, usize, f32)], wants: &[f32]) {
        let out = &mut self.sheet.out;
        let _ = write!(out, "BT {}Tm ", order(m));
        let mut font = usize::MAX;
        let mut off = 0.;
        for ((code, part, wide), want) in signs.iter().zip(wants) {
            if *part != font {
                if font != usize::MAX {
                    out.push_str("]TJ ");
                }
                font = *part;
                self.sheet.uses.insert(("Font", font));
                let _ = write!(out, "/F{font} 1 Tf [");
            }
            if f32::abs(off) > 0.5 {
                put(out, off);
                off = 0.;
            }
            let _ = write!(out, "<{code}>");
            off += wide - want * 1000.;
        }
        out.push_str("]TJ ET\n");
    }
}

impl Vm {
    /// Pages as a file: what their canvases remember, and how large they are.
    pub(super) fn pdf(&mut self, pages: &[(Arc<Vec<Op>>, [f32; 2])]) -> Out<Vec<u8>> {
        let mut book = Book {
            parts: vec![vec![]; 2],
            ..Book::default()
        };
        let mut made = vec![];
        for (ops, size) in pages {
            let [w, h] = *size;
            let flip = Matrix([1., 0., 0., 0., -1., h]);
            let sheet = || Sheet {
                out: format!("{}cm\n", order(&flip)),
                base: Some(flip),
                ..Sheet::default()
            };
            let state = State {
                m: Matrix::ONE,
                alpha: 1.,
                clip: [0., 0., w, h],
            };
            let mut page = Page {
                book: &mut book,
                sheet: sheet(),
                state,
                stack: vec![],
                size: *size,
                flawed: false,
            };
            self.write(&mut page, ops, 0)?;
            if page.flawed {
                page.sheet = sheet();
                self.stamp(
                    &mut page,
                    ops,
                    Matrix::ONE,
                    [0., 0., w, h],
                    &Paint::default(),
                )?;
            }
            let sheet = page.sheet;
            let part = book.stream("", sheet.out.as_bytes());
            let uses = sheet.resources();
            made.push(book.part(format!(
                "<</Type/Page/Parent 2 0 R/MediaBox[0 0 {}]/Contents {part} 0 R{uses}/Group<</S/Transparency/CS/DeviceRGB>>>>",
                row(size)
            )));
        }
        Ok(book.end(&made))
    }

    fn write(&mut self, page: &mut Page, ops: &[Op], level: usize) -> Out<()> {
        if level >= DEEP || ops.is_empty() {
            return Ok(());
        }
        let base = page.state.m;
        page.save();
        let depth = page.stack.len();
        for (i, op) in ops.iter().enumerate() {
            self.spent += 1;
            match op {
                Op::Save => page.save(),
                Op::Restore if page.stack.len() > depth => {
                    self.write_back(page, &ops[..=i], &base)?;
                }
                Op::Restore => (),
                Op::Layer(area, paint) => page.begin(*area, paint, i),
                Op::Fade(alpha) => page.state.alpha *= alpha.clamp(0., 1.),
                Op::Concat(m) => page.state.m = page.state.m.with(m),
                Op::Matrix(m) => page.state.m = base.with(m),
                Op::Clip(area) => page.clip(&boxed(*area), false),
                Op::ClipPath(path, outside) => page.clip(path, *outside),
                Op::Draw(thing) => self.write_thing(page, thing)?,
                Op::Play(ops) => self.write(page, ops, level + 1)?,
                Op::Node(node) => self.write_node(page, node, level)?,
            }
        }
        while page.stack.len() >= depth {
            self.write_back(page, ops, &base)?;
        }
        Ok(())
    }

    /// Goes back to what was saved last, and puts the layer down if that began one. `ops` is what was
    /// written of the tape so far.
    fn write_back(&mut self, page: &mut Page, ops: &[Op], base: &Matrix) -> Out<()> {
        let Some((state, begun)) = page.stack.pop() else {
            return Ok(());
        };
        page.state = state;
        let Some(begun) = begun else {
            page.sheet.out.push_str("Q\n");
            return Ok(());
        };
        let sheet = std::mem::replace(&mut page.sheet, begun.sheet);
        let flawed = std::mem::replace(&mut page.flawed, begun.flawed);
        let paint = &begun.paint;
        let Some(way) = meeting(paint.mode, false) else {
            page.flawed |= paint.mode != 2;
            return Ok(());
        };
        if flawed || paint.filter.is_some() {
            let Some(back) = base.inverse() else {
                return Ok(());
            };
            let mut again = vec![Op::Matrix(back.with(&page.state.m))];
            again.extend_from_slice(&ops[begun.at..]);
            let how = Paint {
                mode: paint.mode,
                ..Paint::default()
            };
            return self.stamp(page, &again, *base, page.state.clip, &how);
        }
        let alpha = paint.alpha() * page.state.alpha;
        if sheet.out.is_empty() || alpha < 0.002 {
            return Ok(());
        }
        let (around, uses) = (
            row(&[0., 0., page.size[0], page.size[1]]),
            sheet.resources(),
        );
        let about =
            format!("/Type/XObject/Subtype/Form/BBox[{around}]{uses}/Group<</S/Transparency>>");
        let part = page.book.stream(&about, sheet.out.as_bytes());
        page.sheet.out.push_str("q\n");
        page.meet(alpha, way, None);
        let name = page.sheet.name("XObject", part);
        let _ = writeln!(page.sheet.out, "{name} Do Q");
        Ok(())
    }

    fn write_node(&mut self, page: &mut Page, shared: &Shared, level: usize) -> Out<()> {
        let node = look(shared).clone();
        if node.alpha <= 0. || node.ops.is_empty() {
            return Ok(());
        }
        if node.layer.is_some() || !node.effects.is_empty() {
            let (m, clip) = (page.state.m, page.state.clip);
            return self.stamp(
                page,
                &[Op::Node(shared.clone())],
                m,
                clip,
                &Paint::default(),
            );
        }
        page.save();
        page.state.m = page.state.m.with(&node.m);
        if let Some(path) = &node.shape {
            page.clip(path, false);
        }
        page.state.alpha *= node.alpha;
        if let Some(area) = node.clip {
            page.clip(&boxed(area), false);
        }
        self.write(page, &node.ops, level + 1)?;
        self.write_back(page, &[], &Matrix::ONE)
    }

    /// Draws something on a picture, and puts that on the page.
    fn stamp(
        &mut self,
        page: &mut Page,
        ops: &[Op],
        base: Matrix,
        area: [f32; 4],
        how: &Paint,
    ) -> Out<()> {
        let [l, t, r, b] = meet(area, page.state.clip);
        let (x, y, w, h) = (
            l.floor(),
            t.floor(),
            r.ceil() - l.floor(),
            b.ceil() - t.floor(),
        );
        if r <= l || b <= t {
            return Ok(());
        }
        let k = (PIXELS / (w * h)).sqrt().min(FINE);
        let size = ((w * k).ceil().max(1.) as u32, (h * k).ceil().max(1.) as u32);
        let bytes = size.0 as usize * size.1 as usize * 4;
        let own = self.peer(Own::Picture(Picture {
            identity: picture_id(),
            width: size.0,
            height: size.1,
            rgba: vec![0; bytes].into(),
        }))?;
        let whole = (size.0 as i32, size.1 as i32);
        let mut canvas = Canvas::new(Target::Bitmap(own), whole, self.host.screen.density);
        canvas.set_matrix(Matrix([k, 0., -x * k, 0., k, -y * k]).with(&base));
        let to = self.peer(Own::Canvas(Box::new(canvas)))?;
        self.play(to, &Arc::new(ops.to_vec()), &mut Room::new())?;
        let picture = self.picture(own)?.clone();
        // The object is of no use any more, and its pixels need not wait for the next clean-up.
        if let Own::Picture(old) = self.own_mut(own)? {
            old.rgba = Arc::new([]);
            (old.width, old.height) = (0, 0);
        }
        self.heap.used = self.heap.used.saturating_sub(bytes);
        self.spent += bytes as u64 / 32;
        let m = Matrix([1. / k, 0., x, 0., 1. / k, y]);
        page.picture(&picture, &m, how, page.state.alpha);
        Ok(())
    }

    fn write_thing(&mut self, page: &mut Page, thing: &Arc<Thing>) -> Out<()> {
        let paint = &thing.paint;
        match &thing.what {
            What::Path(path) => self.write_path(page, path, paint, thing),
            What::Color => {
                // It fills the page, wherever the canvas has been moved to.
                let m = std::mem::replace(&mut page.state.m, Matrix::ONE);
                let all = boxed([0., 0., page.size[0], page.size[1]]);
                let done = self.write_path(page, &all, paint, thing);
                page.state.m = m;
                done
            }
            What::Line([x, y, x2, y2]) => {
                let parts = vec![Part::Move((*x, *y)), Part::Line((*x2, *y2))];
                let line = Paint {
                    style: 1,
                    ..paint.clone()
                };
                self.write_path(page, &Path { parts, even: false }, &line, thing)
            }
            What::Box(area, radii) => {
                let [l, t, r, b] = *area;
                let (x, y) = (radii.0.min((r - l) / 2.), radii.1.min((b - t) / 2.));
                let mut path = Path::default();
                if x <= 0. || y <= 0. {
                    path.rect(*area, false);
                } else {
                    path.round_rect(*area, [x, y, x, y, x, y, x, y], false);
                }
                self.write_path(page, &path, paint, thing)
            }
            What::Picture(picture, from, to) => {
                let (w, h) = (from[2] - from[0], from[3] - from[1]);
                let (kx, ky) = ((to[2] - to[0]) / w, (to[3] - to[1]) / h);
                if w <= 0. || h <= 0. || kx <= 0. || ky <= 0. {
                    return Ok(());
                }
                let (wide, high) = (picture.width as f32, picture.height as f32);
                let part = from[0] > 0.01
                    || from[1] > 0.01
                    || from[2] < wide - 0.01
                    || from[3] < high - 0.01;
                page.save();
                if part {
                    page.clip(&boxed(*to), false);
                }
                let place = Matrix([kx, 0., to[0] - from[0] * kx, 0., ky, to[1] - from[1] * ky]);
                let m = page.state.m.with(&place);
                page.picture(picture, &m, paint, paint.alpha() * page.state.alpha);
                self.write_back(page, &[], &Matrix::ONE)
            }
            What::Text(text, at) => self.write_text(page, text, *at, paint, thing),
            // PDF knows no blur, so this becomes a picture. It is as large as what it can reach.
            What::Soft(inner, by) => {
                let area = match &inner.what {
                    What::Box(area, _) => Some(*area),
                    What::Path(path) => Some(path.bounds()),
                    _ => None,
                };
                let more = by * 2. + inner.paint.pen.width;
                self.stamp_near(page, thing, area, more)
            }
            What::Cast(cast) => self.stamp_near(page, thing, Some(cast.area), cast.high * 3.),
        }
    }

    /// A picture of something that ends this far from an area, or anywhere.
    fn stamp_near(
        &mut self,
        page: &mut Page,
        thing: &Arc<Thing>,
        area: Option<[f32; 4]>,
        more: f32,
    ) -> Out<()> {
        let m = page.state.m;
        let area = area.map_or(page.state.clip, |[l, t, r, b]| {
            m.bounds([l - more, t - more, r + more, b + more])
        });
        let ops = [Op::Draw(thing.clone())];
        self.stamp(page, &ops, m, area, &Paint::default())
    }

    fn write_path(
        &mut self,
        page: &mut Page,
        path: &Path,
        paint: &Paint,
        thing: &Arc<Thing>,
    ) -> Out<()> {
        if path.parts.is_empty() {
            return Ok(());
        }
        let m = page.state.m;
        let wide = paint.pen.width * m.scale();
        let mut area = m.bounds(path.bounds());
        if paint.style != 0 {
            let corner = if paint.pen.join == 0 {
                paint.pen.miter.max(1.5)
            } else {
                1.5
            };
            let more = wide.max(1.) * corner;
            area = [
                area[0] - more,
                area[1] - more,
                area[2] + more,
                area[3] + more,
            ];
        }
        if let Some(Ink::Image(picture, own, _, _)) = &paint.ink
            && paint.style == 0
            && let Some(back) = own.inverse()
        {
            let [l, t, r, b] = back.bounds(path.bounds());
            let (w, h) = (picture.width as f32, picture.height as f32);
            if l > -0.6 && t > -0.6 && r < w + 0.6 && b < h + 0.6 {
                page.save();
                page.clip(path, false);
                let m = page.state.m.with(own);
                page.picture(picture, &m, paint, paint.alpha() * page.state.alpha);
                return self.write_back(page, &[], &Matrix::ONE);
            }
        }
        match page.ink(paint, area) {
            Ready::Nothing => Ok(()),
            Ready::Picture => self.write_picture(page, thing, area),
            Ready::Yes => {
                let out = &mut page.sheet.out;
                if paint.style != 0 {
                    put(out, wide);
                    let (cap, join) = (paint.pen.cap.clamp(0, 2), paint.pen.join.clamp(0, 2));
                    let _ = write!(out, "w {cap} J {join} j ");
                    put(out, paint.pen.miter.max(1.));
                    out.push_str("M\n");
                }
                draw(out, path, &m);
                out.push_str(match (paint.style, path.even) {
                    (0, false) => "f Q\n",
                    (0, true) => "f* Q\n",
                    (1, _) => "S Q\n",
                    (_, false) => "B Q\n",
                    (_, true) => "B* Q\n",
                });
                Ok(())
            }
        }
    }

    /// Something in a colour that the format does not know.
    fn write_picture(&mut self, page: &mut Page, thing: &Arc<Thing>, area: [f32; 4]) -> Out<()> {
        let hides = thing.paint.alpha() * page.state.alpha >= 1.;
        if meeting(thing.paint.mode, hides).is_none() {
            page.flawed = true;
            return Ok(());
        }
        let how = Paint {
            mode: thing.paint.mode,
            ..Paint::default()
        };
        let m = page.state.m;
        self.stamp(page, &[Op::Draw(thing.clone())], m, area, &how)
    }

    /// How wide a text is, where 1 is the size of its letters. Large letters may stand closer to each
    /// other, so this asks for the size in which the app has measured them.
    fn part_width(&self, text: &str, size: f32, bold: bool) -> f32 {
        let size = size / self.host.screen.density;
        self.host.measure.width(text, size, bold) / size
    }

    fn write_text(
        &mut self,
        page: &mut Page,
        text: &str,
        at: Point,
        paint: &Paint,
        thing: &Arc<Thing>,
    ) -> Out<()> {
        if text.is_empty() || paint.size < 0.01 || paint.stretch <= 0. {
            return Ok(());
        }
        self.spent += text.len() as u64 * 8;
        let bold = paint.flags & BOLD != 0;
        // Everything from here on is in parts of the size of the letters.
        let (count, whole) = (
            text.chars().count(),
            self.part_width(text, paint.size, bold),
        );
        let space = paint.spacing / paint.stretch;
        let long = (whole + space * count as f32) * paint.size * paint.stretch;
        let x = at.0 - long * [0., 0.5, 1.][(paint.align.clamp(0, 2)) as usize];
        for (flag, below) in [(UNDERLINE, 0.11), (STRIKE, -0.28)] {
            if paint.flags & flag != 0 {
                let top = at.1 + below * paint.size;
                let line = boxed([x, top, x + long, top + paint.size / 18.]);
                self.write_path(page, &line, paint, thing)?;
            }
        }
        let lean = if paint.flags & ITALIC != 0 { 0.21 } else { 0. };
        let own = Matrix([
            paint.size * paint.stretch,
            -lean * paint.size,
            x,
            0.,
            paint.size,
            at.1,
        ]);
        let (measure, density) = (&*self.host.measure, self.host.screen.density);
        let wide = |text: &str| self.part_width(text, paint.size, bold);
        let mut all: Vec<char> = text.chars().collect();
        let is_plain = all.iter().all(|&c| is_simple(c));
        let simple = is_plain && paint.style == 0;
        let widths: Vec<f32> = all.iter().map(|c| wide(&c.to_string())).collect();
        let sum: f32 = widths.iter().sum();
        let mut wants = widths;
        if (sum - whole).abs() > 0.002 {
            if is_plain {
                // Some letters stand closer to each other than others.
                let ends = text.char_indices().skip(1).map(|(i, _)| i);
                let mut before = 0.;
                for (want, end) in wants.iter_mut().zip(ends.chain([text.len()])) {
                    let now = wide(&text[..end]);
                    *want = now - before;
                    before = now;
                }
            } else if sum > 0. {
                wants.iter_mut().for_each(|v| *v *= whole / sum);
            }
        }
        wants.iter_mut().for_each(|v| *v += space);
        if all.iter().any(|&c| is_backwards(c)) && !all.iter().any(char::is_ascii_alphabetic) {
            // Files hold what is read from right to left in the order in which it is seen.
            all.reverse();
            wants.reverse();
        }
        let up = page
            .state
            .m
            .with(&own)
            .with(&Matrix([1., 0., 0., 0., -1., 0.]));
        let shown = all.iter().any(|c| !c.is_whitespace());
        let shapes = shown && !measure.outline(text, LARGE, bold).is_empty();
        if shown && !shapes {
            let area = own.bounds([-0.5, -1.2, whole + 0.5, 0.5]);
            return self.write_common(page, &up, &all, &wants, paint, page.state.m.bounds(area));
        }
        let m = page.state.m;
        let area = m.bounds(own.bounds([-0.5, -1.5, whole + space * count as f32 + 0.5, 0.7]));
        // Programs disagree on letters that are filled with more than one colour.
        let seen = simple && paint.ink.is_none();
        if !seen && shown {
            let mut path = Path::default();
            let mut from = 0.;
            let mut add = |shapes: Path, wide: f32| {
                let to = own.with(&Matrix([1., 0., from, 0., 1., 0.]));
                path.parts.extend(shapes.moved(&to).parts);
                from += wide;
            };
            if is_plain {
                for (c, want) in all.iter().zip(&wants) {
                    add(letters(measure, &c.to_string(), LARGE, bold), *want);
                }
            } else if space == 0. {
                add(letters(measure, text, paint.size / density, bold), 0.);
            } else {
                for piece in text.split_inclusive(|_| true) {
                    add(letters(measure, piece, LARGE, bold), wide(piece) + space);
                }
            }
            self.write_path(page, &path, paint, thing)?;
        }
        let measure = &*self.host.measure;
        let signs: Vec<_> = all
            .iter()
            .map(|&c| {
                let (font, at) = page.book.sign(measure, c, bold, seen);
                let font = &page.book.fonts[font];
                (format!("{at:02X}"), font.part, font.signs[at].wide)
            })
            .collect();
        // Letters that were drawn as shapes get a text that nobody sees, to find and to copy.
        if seen {
            if !matches!(page.ink(paint, area), Ready::Yes) {
                return Ok(());
            }
        } else {
            page.sheet.out.push_str("q\n");
        }
        page.letters(&up, &signs, &wants);
        page.sheet.out.push_str("Q\n");
        Ok(())
    }

    /// Text in letters that the reader has.
    fn write_common(
        &self,
        page: &mut Page,
        up: &Matrix,
        all: &[char],
        wants: &[f32],
        paint: &Paint,
        area: [f32; 4],
    ) -> Out<()> {
        let measure = &*self.host.measure;
        let bold = paint.flags & BOLD != 0;
        let part = page.book.common(measure, bold);
        let signs: Vec<_> = all
            .iter()
            .map(|&c| {
                let code = u8::try_from(c)
                    .ok()
                    .filter(|c| matches!(c, 32..=126 | 160..=255))
                    .unwrap_or(b'?');
                let wide = measure.width(&char::from(code).to_string(), LARGE, bold);
                (format!("{code:02X}"), part, wide * 1000. / LARGE)
            })
            .collect();
        let plain = Paint {
            ink: None,
            ..paint.clone()
        };
        if matches!(page.ink(&plain, area), Ready::Yes) {
            page.letters(up, &signs, wants);
            page.sheet.out.push_str("Q\n");
        }
        Ok(())
    }
}
