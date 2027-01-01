// SPDX-License-Identifier: GPL-3.0-or-later
//! One slice: some rows of macroblocks that need nothing from the rest of their picture, so that every
//! thread can work on one.
//!
//! An interface mostly stays as it is, or moves as a whole. So what did not change costs a comparison,
//! and what moved is looked for along straight lines.

use crate::bits::{Bits, fold};
use crate::coefficients::{Beside, write};
use crate::picture::{Order, Planes, Rows, convert, load, store};
use crate::transform::{Block, Scale, ZIGZAG, back, for_colour, forward, four, join_middles};

/// How far a movement from one picture to the next is looked for, in pixels.
const FAR_Y: i32 = 128;
const FAR_X: i32 = 96;
/// Below this difference nobody looks for a better place: one step in every pixel.
const GOOD: u32 = 256;
/// How many macroblocks may look along the lines: so many at first, more with each row, and never
/// more than this. Where nothing can be found, all of them would try.
const TRIES: u32 = 3;
const MOST_TRIES: u32 = 24;

/// Which numbers a macroblock has, by the code for it. Four bits for the light, and then the colours.
const PATTERNS: [u8; 48] = [
    0, 16, 1, 2, 4, 8, 32, 3, 5, 10, 12, 15, 47, 7, 11, 13, 14, 6, 9, 31, 35, 37, 42, 44, 33, 34,
    36, 40, 39, 43, 45, 46, 17, 18, 20, 24, 19, 21, 26, 28, 23, 27, 29, 30, 22, 25, 38, 41,
];

const fn codes() -> [u8; 48] {
    let mut codes = [0; 48];
    let mut i = 0;
    while i < 48 {
        codes[PATTERNS[i] as usize] = i as u8;
        i += 1;
    }
    codes
}
const CODES: [u8; 48] = codes();

/// Where the 16 blocks of a macroblock are, in the order in which they are written.
const PLACES: [(usize, usize); 16] = [
    (0, 0),
    (1, 0),
    (0, 1),
    (1, 1),
    (2, 0),
    (3, 0),
    (2, 1),
    (3, 1),
    (0, 2),
    (1, 2),
    (0, 3),
    (1, 3),
    (2, 2),
    (3, 2),
    (2, 3),
    (3, 3),
];

type Way = (i32, i32);

/// What is known about a macroblock once it is written.
#[derive(Clone, Copy, Default)]
pub struct Mark {
    /// Where it came from in the picture before, in pixels.
    way: Way,
    /// It was made from this picture alone.
    whole: bool,
    /// How coarse it was when it was last changed.
    quantizer: u8,
    /// How many numbers its blocks have.
    light: [u8; 16],
    colours: [[u8; 4]; 2],
}

/// What all slices of a picture share.
pub struct Frame<'a> {
    /// What the decoder has now.
    pub before: &'a Planes,
    /// The real picture before this one.
    pub seen: &'a Planes,
    pub marks: &'a [Mark],
    /// The new pixels, unless it is the same picture once more.
    pub pixels: Option<(&'a [u8], Order)>,
    pub size: (usize, usize),
    /// It does without the one before.
    pub whole: bool,
    pub quantizer: u8,
    /// The number of the picture, and of the whole one.
    pub number: u32,
    pub begin: u32,
}

/// What a slice works on.
pub struct Slice<'a> {
    /// Its first row of macroblocks.
    pub top: usize,
    pub source: Rows<'a>,
    pub made: Rows<'a>,
    pub marks: &'a mut [Mark],
    /// It is written here, without the byte in front.
    pub out: &'a mut Vec<u8>,
}

/// The numbers of a macroblock.
#[derive(Default)]
struct Numbers {
    light: [Block; 16],
    middles: Block,
    colours: [[Block; 4]; 2],
    fours: [[i32; 4]; 2],
    /// Four bits for the light; then 16 for the middles of the colours, or 32 for all of them.
    pattern: u8,
}

struct Square {
    light: [u8; 256],
    colours: [[u8; 64]; 2],
}

struct Writer<'a> {
    frame: &'a Frame<'a>,
    top: usize,
    source: Rows<'a>,
    made: Rows<'a>,
    marks: &'a mut [Mark],
    /// Macroblocks in a row, and rows in the whole picture.
    wide: usize,
    high: usize,
    bits: Bits,
    /// So many macroblocks in a row are just as the one before.
    skipped: u32,
    tries: u32,
    /// The last movement that was found.
    found: Way,
    /// What a bit is worth in differences.
    price: u32,
    /// For what is made from the picture before, and for what is not. Light and colours.
    scales: [[Scale; 2]; 2],
}

pub fn encode(frame: &Frame, mut slice: Slice) {
    if let Some((pixels, order)) = frame.pixels {
        convert(pixels, frame.size, order, slice.top * 16, &mut slice.source);
    } else {
        let from = slice.top * 16 * slice.source.wide;
        let light = &mut slice.source.light;
        light.copy_from_slice(&frame.seen.light[from..][..light.len()]);
        for (to, seen) in slice.source.colours.iter_mut().zip(&frame.seen.colours) {
            to.copy_from_slice(&seen[from / 4..][..to.len()]);
        }
    }
    let wide = slice.made.wide / 16;
    let mut bits = Bits::reuse(std::mem::take(slice.out));
    head(&mut bits, frame, slice.top * wide);
    let colour = for_colour(frame.quantizer);
    let scales = [false, true]
        .map(|whole| [frame.quantizer, colour].map(|quantizer| Scale::new(quantizer, whole)));
    let rows = slice.marks.len() / wide;
    let mut writer = Writer {
        frame,
        top: slice.top,
        source: slice.source,
        made: slice.made,
        marks: slice.marks,
        wide,
        high: frame.before.light.len() / 256 / wide,
        bits,
        skipped: 0,
        tries: 0,
        found: (0, 0),
        price: (0.85 * 2_f32.powf((f32::from(frame.quantizer) - 12.0) / 6.0)).max(1.0) as u32,
        scales,
    };
    for row in 0..rows {
        writer.tries = (writer.tries + TRIES).min(MOST_TRIES);
        for column in 0..wide {
            writer.macroblock(column, row);
        }
    }
    if writer.skipped > 0 {
        writer.bits.number(writer.skipped);
    }
    *slice.out = writer.bits.finish();
}

fn head(bits: &mut Bits, frame: &Frame, first: usize) {
    bits.number(first as u32);
    bits.number(if frame.whole { 7 } else { 5 });
    bits.number(0); // which settings
    bits.put(frame.number % 16, 4);
    if frame.whole {
        bits.number(frame.begin % 2);
        bits.put(0, 2); // nothing before it is needed or kept for long
    } else {
        bits.put(0, 3); // one picture to start from, the last one
    }
    bits.signed(i32::from(frame.quantizer) - 26);
    bits.number(1); // edges are not smoothed: it would blur letters
}

/// Adds the differences of 16 pixels to 16 sums. This is the form in which the compiler does all of
/// them at once.
#[inline(always)]
fn add_differences(sums: &mut [u16; 16], a: &[u8; 16], b: &[u8; 16]) {
    let mut row = [0_u8; 16];
    for i in 0..16 {
        row[i] = a[i].max(b[i]) - a[i].min(b[i]);
    }
    for i in 0..16 {
        sums[i] += u16::from(row[i]);
    }
}

#[inline(always)]
fn all(sums: &[u16; 16]) -> u32 {
    sums.iter().map(|&sum| u32::from(sum)).sum()
}

/// How different two squares are, pixel by pixel. They have up to 256 pixels.
fn differs(a: &[u8], b: &[u8]) -> u32 {
    let ((a, _), (b, _)) = (a.as_chunks(), b.as_chunks());
    let mut sums = [0; 16];
    for (a, b) in a.iter().zip(b) {
        add_differences(&mut sums, a, b);
    }
    all(&sums)
}

/// The same for a square and a place in a plane.
fn differs_there(square: &[u8; 256], plane: &[u8], wide: usize, at: usize) -> u32 {
    let (rows, _) = square.as_chunks::<16>();
    let plane = &plane[at..][..15 * wide + 16];
    let mut sums = [0; 16];
    for (i, row) in rows.iter().enumerate() {
        if let Some(other) = plane[i * wide..].first_chunk() {
            add_differences(&mut sums, row, other);
        }
    }
    all(&sums)
}

/// The differences in 4 x 4 pixels, and the sum of them without their signs.
#[inline]
fn block<const SIDE: usize>(a: &[u8], b: &[u8], (x, y): (usize, usize)) -> (Block, i32) {
    let mut block = [0; 16];
    let mut sum = 0;
    for i in 0..4 {
        let at = (y * 4 + i) * SIDE + x * 4;
        let (a, b) = (&a[at..at + 4], &b[at..at + 4]);
        for n in 0..4 {
            let more = i32::from(a[n]) - i32::from(b[n]);
            block[i * 4 + n] = more;
            sum += more.abs();
        }
    }
    (block, sum)
}

/// Adds differences to a square.
#[inline]
fn add<const SIDE: usize>(square: &mut [u8], block: &Block, (x, y): (usize, usize)) {
    for (i, row) in block.chunks_exact(4).enumerate() {
        let at = (y * 4 + i) * SIDE + x * 4;
        for (pixel, more) in square[at..at + 4].iter_mut().zip(row) {
            *pixel = (i32::from(*pixel) + more).clamp(0, 255) as u8;
        }
    }
}

/// In the order in which they are written.
#[inline]
fn ordered(block: &Block) -> Block {
    let mut out = [0; 16];
    for (out, at) in out.iter_mut().zip(ZIGZAG) {
        *out = block[at];
    }
    out
}

fn middle([a, b, c]: [i32; 3]) -> i32 {
    a.max(b).min(a.min(b).max(c))
}

impl Writer<'_> {
    fn macroblock(&mut self, column: usize, row: usize) {
        let at = row * self.wide + column;
        let wide = self.source.wide;
        let (light, half) = ((column * 16, row * 16), (column * 8, row * 8));
        let source = Square {
            light: load::<16, 256>(self.source.light, wide, light),
            colours: [0, 1].map(|i| load::<8, 64>(self.source.colours[i], wide / 2, half)),
        };
        if self.frame.whole {
            return self.alone(&source, column, row);
        }
        let old = self.frame.marks[at];
        let guess = self.guess(column, row);
        let quiet = self.quiet(column, row, guess);
        let near = (column * 16, (self.top + row) * 16);
        if old.quantizer <= self.frame.quantizer && self.is_same(&source, near) {
            // Nothing is coarser than it would be now.
            self.marks[at] = Mark {
                quantizer: old.quantizer,
                ..Mark::default()
            };
            let made = self.moved(near, (0, 0));
            self.keep(&made, column, row);
            self.write_moved((0, 0), guess, quiet, &Numbers::default(), (column, row));
            return;
        }
        let (way, cost) = self.search(&source.light, near, guess, quiet, old.way);
        if cost > GOOD * 4 {
            let (_, alone, _) = self.best_alone(&source.light, column, row);
            if alone + 24 * self.price < cost {
                if self.skipped == 0 {
                    self.bits.number(0);
                }
                return self.alone(&source, column, row);
            }
        }
        let mut made = self.moved(near, way);
        let numbers = self.differences(&source, &mut made);
        self.marks[at] = Mark {
            way,
            quantizer: self.frame.quantizer,
            ..Mark::default()
        };
        self.keep(&made, column, row);
        self.write_moved(way, guess, quiet, &numbers, (column, row));
    }

    fn is_same(&self, source: &Square, at: (usize, usize)) -> bool {
        let seen = self.frame.seen;
        let half = (at.0 / 2, at.1 / 2);
        source.light == load::<16, 256>(&seen.light, seen.wide, at)
            && (source.colours.iter().zip(&seen.colours))
                .all(|(new, old)| *new == load::<8, 64>(old, seen.wide / 2, half))
    }

    fn keep(&mut self, made: &Square, column: usize, row: usize) {
        let wide = self.made.wide;
        let at = (column * 16, row * 16);
        store::<16>(self.made.light, wide, at, &made.light);
        for (plane, square) in self.made.colours.iter_mut().zip(&made.colours) {
            store::<8>(plane, wide / 2, (column * 8, row * 8), square);
        }
    }

    /// Where this one probably came from, by those beside it. This is what the decoder thinks too.
    fn guess(&self, column: usize, row: usize) -> Way {
        let at = row * self.wide + column;
        let left = (column > 0).then(|| self.marks[at - 1]);
        let above = (row > 0).then(|| self.marks[at - self.wide]);
        let corner = if row > 0 && column + 1 < self.wide {
            Some(self.marks[at + 1 - self.wide])
        } else {
            (row > 0 && column > 0).then(|| self.marks[at - self.wide - 1])
        };
        if let (Some(left), None, None) = (left, above, corner) {
            return if left.whole { (0, 0) } else { left.way };
        }
        let ways = [left, above, corner].map(|mark| mark.filter(|m| !m.whole).map(|m| m.way));
        let mut known = ways.iter().flatten();
        if let (Some(&only), None) = (known.next(), known.next()) {
            return only;
        }
        let ways = ways.map(Option::unwrap_or_default);
        (middle(ways.map(|way| way.0)), middle(ways.map(|way| way.1)))
    }

    /// Where it comes from if nothing is said about it.
    fn quiet(&self, column: usize, row: usize, guess: Way) -> Way {
        let at = row * self.wide + column;
        if column == 0 || row == 0 {
            return (0, 0);
        }
        let rests = |mark: &Mark| !mark.whole && mark.way == (0, 0);
        if rests(&self.marks[at - 1]) || rests(&self.marks[at - self.wide]) {
            return (0, 0);
        }
        guess
    }

    /// Finds where these pixels were before, and what it costs to take them from there.
    fn search(
        &mut self,
        light: &[u8; 256],
        (x, y): (usize, usize),
        guess: Way,
        quiet: Way,
        old: Way,
    ) -> (Way, u32) {
        let before = self.frame.before;
        let (right, bottom) = (self.wide as i32 * 16 - 16, self.high as i32 * 16 - 16);
        let (x, y) = (x as i32, y as i32);
        let price = self.price;
        let cost = |way: Way| {
            let (x, y) = (x + way.0, y + way.1);
            if x < 0 || y < 0 || x > right || y > bottom {
                return u32::MAX;
            }
            let at = y as usize * before.wide + x as usize;
            let bits = if way == quiet {
                0
            } else {
                let size = |d: i32| 2 * (fold(d * 4) + 1).ilog2();
                3 + size(way.0 - guess.0) + size(way.1 - guess.1)
            };
            differs_there(light, &before.light, before.wide, at) + bits * price
        };
        let mut best = (quiet, cost(quiet));
        let take = |way: Way, best: &mut (Way, u32)| {
            if way != best.0 {
                let cost = cost(way);
                if cost < best.1 {
                    *best = (way, cost);
                }
            }
        };
        if best.1 > GOOD / 2 {
            for way in [(0, 0), guess, old, self.found] {
                take(way, &mut best);
            }
        }
        if best.1 <= GOOD {
            return best;
        }
        if self.tries > 0 {
            self.tries -= 1;
            let start = best.1;
            let down = (1..=FAR_Y).flat_map(|far| [(0, far), (0, -far)]);
            let aside = (1..=FAR_X).flat_map(|far| [(far, 0), (-far, 0)]);
            for way in down.chain(aside) {
                take(way, &mut best);
                if best.1 <= GOOD {
                    break;
                }
            }
            if best.1 < start / 2 {
                self.found = best.0;
                self.tries += 1;
            }
        }
        for _ in 0..8 {
            let (x, y) = best.0;
            let here = best.1;
            for way in [(x, y - 1), (x, y + 1), (x - 1, y), (x + 1, y)] {
                take(way, &mut best);
            }
            if best.1 == here {
                break;
            }
        }
        best
    }

    /// The pixels from there. Colours may lie between two of theirs.
    fn moved(&self, (x, y): (usize, usize), way: Way) -> Square {
        let before = self.frame.before;
        let x = (x as i32 + way.0) as usize;
        let y = (y as i32 + way.1) as usize;
        let wide = before.wide / 2;
        let colours = [0, 1].map(|i| {
            let plane = &before.colours[i];
            let at = (x / 2, y / 2);
            let (right, below) = (x % 2, y % 2);
            let mut square = load::<8, 64>(plane, wide, at);
            if right + below > 0 {
                let other = load::<8, 64>(plane, wide, (at.0 + right, at.1 + below));
                if right + below == 1 {
                    for (a, b) in square.iter_mut().zip(other) {
                        *a = ((u16::from(*a) + u16::from(b) + 1) >> 1) as u8;
                    }
                } else {
                    let beside = load::<8, 64>(plane, wide, (at.0 + 1, at.1));
                    let under = load::<8, 64>(plane, wide, (at.0, at.1 + 1));
                    for i in 0..64 {
                        let one = u16::from(square[i]) + u16::from(other[i]);
                        let two = u16::from(beside[i]) + u16::from(under[i]);
                        square[i] = ((one + two + 2) >> 2) as u8;
                    }
                }
            }
            square
        });
        Square {
            light: load::<16, 256>(&before.light, before.wide, (x, y)),
            colours,
        }
    }

    /// What is missing in `made`, which then gets what the decoder will make of it.
    fn differences(&self, source: &Square, made: &mut Square) -> Numbers {
        let mut numbers = Numbers::default();
        let scale = &self.scales[0][0];
        for (i, &(x, y)) in PLACES.iter().enumerate() {
            let (mut block, sum) = block::<16>(&source.light, &made.light, (x, y));
            if scale.is_nothing(sum) {
                continue;
            }
            forward(&mut block);
            if scale.divide(&mut block) {
                numbers.pattern |= 1 << (i / 4);
                numbers.light[y * 4 + x] = block;
                scale.multiply(&mut block);
                back(&mut block);
                add::<16>(&mut made.light, &block, (x, y));
            }
        }
        self.tints(source, made, &mut numbers, false);
        numbers
    }

    /// The same for the colours.
    fn tints(&self, source: &Square, made: &mut Square, numbers: &mut Numbers, whole: bool) {
        let scale = &self.scales[usize::from(whole)][1];
        for c in 0..2 {
            let (source, made) = (&source.colours[c], &mut made.colours[c]);
            if scale.is_nothing(differs(source, made) as i32) {
                continue;
            }
            let (blocks, middles) = (&mut numbers.colours[c], &mut numbers.fours[c]);
            let mut fine = false;
            for i in 0..4 {
                blocks[i] = block::<8>(source, made, (i % 2, i / 2)).0;
                forward(&mut blocks[i]);
                middles[i] = std::mem::take(&mut blocks[i][0]);
                fine |= scale.divide(&mut blocks[i]);
            }
            four(middles);
            let any = scale.divide_middles(middles);
            if fine {
                numbers.pattern = numbers.pattern & 15 | 32;
            } else if any && numbers.pattern < 16 {
                numbers.pattern |= 16;
            }
            if fine || any {
                let mut middles = *middles;
                scale.restore_four(&mut middles);
                for i in 0..4 {
                    let mut block = blocks[i];
                    scale.multiply(&mut block);
                    block[0] = middles[i];
                    back(&mut block);
                    add::<8>(made, &block, (i % 2, i / 2));
                }
            }
        }
    }

    /// Writes a macroblock that comes from the picture before.
    fn write_moved(
        &mut self,
        way: Way,
        guess: Way,
        quiet: Way,
        numbers: &Numbers,
        (column, row): (usize, usize),
    ) {
        if numbers.pattern == 0 && way == quiet {
            self.skipped += 1;
            return;
        }
        self.bits.number(self.skipped);
        self.skipped = 0;
        self.bits.number(0);
        self.bits.signed((way.0 - guess.0) * 4);
        self.bits.signed((way.1 - guess.1) * 4);
        self.bits.number(CODES[usize::from(numbers.pattern)].into());
        if numbers.pattern == 0 {
            return;
        }
        self.bits.signed(0); // as coarse as the others
        for (i, &(x, y)) in PLACES.iter().enumerate() {
            if numbers.pattern >> (i / 4) & 1 == 1 {
                let beside = self.beside(column, row, (x, y));
                let order = ordered(&numbers.light[y * 4 + x]);
                let count = write(&mut self.bits, &order, beside);
                self.marks[row * self.wide + column].light[y * 4 + x] = count;
            }
        }
        self.write_tints(numbers, column, row);
    }

    fn write_tints(&mut self, numbers: &Numbers, column: usize, row: usize) {
        if numbers.pattern < 16 {
            return;
        }
        for middles in &numbers.fours {
            write(&mut self.bits, middles, Beside::Middles);
        }
        if numbers.pattern < 32 {
            return;
        }
        let at = row * self.wide + column;
        for c in 0..2 {
            for i in 0..4 {
                let (x, y) = (i % 2, i / 2);
                let left = match x {
                    0 if column == 0 => None,
                    0 => Some(self.marks[at - 1].colours[c][i + 1]),
                    _ => Some(self.marks[at].colours[c][i - 1]),
                };
                let above = match y {
                    0 if row == 0 => None,
                    0 => Some(self.marks[at - self.wide].colours[c][i + 2]),
                    _ => Some(self.marks[at].colours[c][i - 2]),
                };
                let order = ordered(&numbers.colours[c][i]);
                let count = write(&mut self.bits, &order[1..], both(left, above));
                self.marks[at].colours[c][i] = count;
            }
        }
    }

    /// How many numbers the blocks to the left and above have.
    fn beside(&self, column: usize, row: usize, (x, y): (usize, usize)) -> Beside {
        let at = row * self.wide + column;
        let here = y * 4 + x;
        let left = match x {
            0 if column == 0 => None,
            0 => Some(self.marks[at - 1].light[here + 3]),
            _ => Some(self.marks[at].light[here - 1]),
        };
        let above = match y {
            0 if row == 0 => None,
            0 => Some(self.marks[at - self.wide].light[here + 12]),
            _ => Some(self.marks[at].light[here - 4]),
        };
        both(left, above)
    }

    /// The pixels above a square of this picture, and those to the left of it.
    fn edges<const SIDE: usize>(
        plane: &[u8],
        wide: usize,
        column: usize,
        row: usize,
    ) -> (Option<[u8; SIDE]>, Option<[u8; SIDE]>) {
        let at = row * SIDE * wide + column * SIDE;
        let above = (row > 0).then(|| std::array::from_fn(|i| plane[at - wide + i]));
        let left = (column > 0).then(|| std::array::from_fn(|i| plane[at + i * wide - 1]));
        (above, left)
    }

    /// The best way to go on from the edges: 0 down, 1 to the right, 2 with one colour.
    fn best_alone(&self, light: &[u8; 256], column: usize, row: usize) -> (u32, u32, [u8; 256]) {
        let edges = Self::edges::<16>(self.made.light, self.made.wide, column, row);
        let mut best = (2, u32::MAX, [0; 256]);
        let one = match edges {
            (Some(a), Some(b)) => mean(&a, &b),
            (Some(a), None) | (None, Some(a)) => mean(&a, &a),
            (None, None) => 128,
        };
        let ways = [
            (2, Some([one; 256])),
            (
                0,
                edges.0.map(|above| std::array::from_fn(|i| above[i % 16])),
            ),
            (1, edges.1.map(|left| std::array::from_fn(|i| left[i / 16]))),
        ];
        for (mode, square) in ways {
            if let Some(square) = square {
                let cost = differs(light, &square);
                if cost < best.1 {
                    best = (mode, cost, square);
                }
            }
        }
        best
    }

    /// The same for the colours, where 0 is one colour for each block, 1 to the right, 2 down.
    fn best_tints(&self, source: &Square, column: usize, row: usize) -> (u32, [[u8; 64]; 2]) {
        let wide = self.made.wide / 2;
        let edges = [0, 1].map(|c| Self::edges::<8>(self.made.colours[c], wide, column, row));
        let flat = edges.map(|(above, left)| {
            let part = |edge: &[u8; 8], i: usize| [0, 1, 2, 3].map(|n| edge[i * 4 + n]);
            let ones: [u8; 4] = std::array::from_fn(|i| {
                let (x, y) = (i % 2, i / 2);
                let (above, left) = (above.map(|a| part(&a, x)), left.map(|l| part(&l, y)));
                match (above, left) {
                    (Some(a), Some(b)) if x == y => mean(&a, &b),
                    (Some(a), _) if x > y => mean(&a, &a),
                    (_, Some(b)) if x < y => mean(&b, &b),
                    (Some(a), _) | (None, Some(a)) => mean(&a, &a),
                    (None, None) => 128,
                }
            });
            std::array::from_fn(|i| ones[i / 32 * 2 + i % 8 / 4])
        });
        let mut best = (0, flat);
        let cost = |made: &[[u8; 64]; 2]| -> u32 {
            (source.colours.iter().zip(made))
                .map(|(a, b)| differs(a, b))
                .sum()
        };
        let mut least = cost(&flat);
        let right = edges.map(|e| e.1.map(|left| std::array::from_fn(|i| left[i / 8])));
        let down = edges.map(|e| e.0.map(|above| std::array::from_fn(|i| above[i % 8])));
        for (mode, made) in [(1, right), (2, down)] {
            if let [Some(a), Some(b)] = made {
                let now = cost(&[a, b]);
                if now < least {
                    (least, best) = (now, (mode, [a, b]));
                }
            }
        }
        best
    }

    /// Writes a macroblock that is made from its own picture.
    fn alone(&mut self, source: &Square, column: usize, row: usize) {
        let at = row * self.wide + column;
        let (mode, _, light) = self.best_alone(&source.light, column, row);
        let (tint, colours) = self.best_tints(source, column, row);
        let mut made = Square { light, colours };
        let mut numbers = Numbers::default();
        let scale = &self.scales[1][0];
        let mut fine = false;
        for y in 0..4 {
            for x in 0..4 {
                let (mut block, sum) = block::<16>(&source.light, &made.light, (x, y));
                if sum == 0 {
                    continue;
                }
                forward(&mut block);
                numbers.middles[y * 4 + x] = std::mem::take(&mut block[0]);
                fine |= scale.divide(&mut block);
                numbers.light[y * 4 + x] = block;
            }
        }
        join_middles(&mut numbers.middles);
        if scale.divide_middles(&mut numbers.middles) || fine {
            let mut middles = numbers.middles;
            scale.restore_middles(&mut middles);
            for y in 0..4 {
                for x in 0..4 {
                    let mut block = numbers.light[y * 4 + x];
                    scale.multiply(&mut block);
                    block[0] = middles[y * 4 + x];
                    back(&mut block);
                    add::<16>(&mut made.light, &block, (x, y));
                }
            }
        }
        if fine {
            numbers.pattern = 15;
        }
        self.tints(source, &mut made, &mut numbers, true);
        self.marks[at] = Mark {
            whole: true,
            quantizer: self.frame.quantizer,
            ..Mark::default()
        };
        self.keep(&made, column, row);

        if self.skipped > 0 {
            self.bits.number(self.skipped);
            self.skipped = 0;
        }
        let kind = 1 + mode + u32::from(numbers.pattern / 16) * 4 + if fine { 12 } else { 0 };
        let among = if self.frame.whole { 0 } else { 5 };
        self.bits.number(kind + among);
        self.bits.number(tint);
        self.bits.signed(0); // as coarse as the others
        let order = ordered(&numbers.middles);
        let beside = self.beside(column, row, (0, 0));
        write(&mut self.bits, &order, beside);
        if fine {
            for (x, y) in PLACES {
                let beside = self.beside(column, row, (x, y));
                let order = ordered(&numbers.light[y * 4 + x]);
                let count = write(&mut self.bits, &order[1..], beside);
                self.marks[at].light[y * 4 + x] = count;
            }
        }
        self.write_tints(&numbers, column, row);
    }
}

/// The middle value of two edges. For a single one, both are the same.
fn mean(a: &[u8], b: &[u8]) -> u8 {
    let sum: usize = a.iter().chain(b).map(|&pixel| usize::from(pixel)).sum();
    ((sum + a.len()) / (a.len() * 2)) as u8
}

fn both(left: Option<u8>, above: Option<u8>) -> Beside {
    Beside::Count(match (left, above) {
        (Some(a), Some(b)) => u32::from(a + b).div_ceil(2),
        (Some(a), None) | (None, Some(a)) => a.into(),
        (None, None) => 0,
    })
}
