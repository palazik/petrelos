// SPDX-License-Identifier: GPL-3.0-or-later
//! Pictures that move: GIF, and WebP with more than one picture.
use crate::Result;
use crate::image::{MOST, is_webp, rgba};
use image_webp::WebPDecoder;
use std::io::Cursor;

const DAMAGED: &str = "the picture is damaged";

/// Gives one picture after another, and begins again after the last.
pub(crate) trait Film: Send {
    fn size(&self) -> (u32, u32);
    /// For how many milliseconds each one is shown.
    fn times(&self) -> &[i32];
    /// How often it runs again after the first time, or -1 for always.
    fn again(&self) -> i32;
    /// Red, green, blue and opacity of the next one.
    fn next(&mut self) -> Result<&[u8]>;
    /// How many bytes it holds.
    fn weight(&self) -> usize;
}

pub(crate) fn film(data: Vec<u8>) -> Result<Box<dyn Film>> {
    if data.starts_with(b"GIF") {
        return Ok(Box::new(Gif::open(data)?));
    }
    if is_webp(&data) {
        return Ok(Box::new(WebP::open(data)?));
    }
    Err("this picture does not move".into())
}

/// What happens with a picture before the next one.
#[derive(Clone, Copy, PartialEq)]
enum After {
    Keep,
    Clear,
    Back,
}

/// Where a picture is within the whole, and what its colours are.
struct Part {
    left: usize,
    top: usize,
    width: usize,
    height: usize,
    /// In which order the rows come.
    woven: bool,
    /// Where its own colours are, if it has any, and how many.
    colours: Option<(usize, usize)>,
    /// Where the packed pixels begin.
    data: usize,
}

pub(crate) struct Gif {
    data: Vec<u8>,
    size: (usize, usize),
    colours: Option<(usize, usize)>,
    /// Where the first block is, and the next.
    first: usize,
    at: usize,
    times: Vec<i32>,
    again: i32,
    canvas: Vec<u8>,
    /// What the last picture leaves behind.
    left: Option<(After, Part)>,
    before: Vec<u8>,
}

/// Something between the pictures of a file.
enum Block {
    Look {
        after: After,
        time: i32,
        clear: Option<u8>,
    },
    Again(i32),
    Picture(Part),
    Other,
    End,
}

impl Gif {
    pub fn open(data: Vec<u8>) -> Result<Self> {
        if data.len() < 13 || !data.starts_with(b"GIF") {
            return Err(DAMAGED.into());
        }
        let size = (word(&data, 6), word(&data, 8));
        if size.0 * size.1 == 0 || (size.0 * size.1) as u64 > MOST / 4 {
            return Err("the picture is too large".into());
        }
        let flags = data[10];
        let colours = (flags & 0x80 != 0).then(|| (13, 2usize << (flags & 7)));
        let first = 13 + colours.map_or(0, |c| c.1 * 3);
        let mut out = Self {
            data,
            size,
            colours,
            first,
            at: first,
            times: vec![],
            again: 0,
            canvas: vec![],
            left: None,
            before: vec![],
        };
        // Counts them. A file that ends early still shows what it has.
        let mut wait = 0;
        while let Some(block) = out.block() {
            match block {
                Block::Look { time, .. } => wait = time,
                Block::Again(times) => out.again = times,
                Block::Picture(_) => {
                    // As everywhere: no time at all means a usual one.
                    out.times.push(if wait <= 10 { 100 } else { wait });
                    wait = 0;
                }
                Block::Other => {}
                Block::End => break,
            }
        }
        out.at = first;
        if out.times.is_empty() {
            return Err(DAMAGED.into());
        }
        Ok(out)
    }

    /// Goes over parts of a file that each say how long they are.
    fn skip(&mut self) -> Option<()> {
        loop {
            let n = usize::from(*self.data.get(self.at)?);
            self.at += 1 + n;
            if n == 0 {
                return Some(());
            }
        }
    }

    /// Reads one block, and goes to the one after it.
    fn block(&mut self) -> Option<Block> {
        let d = &self.data;
        let at = self.at;
        match *d.get(at)? {
            0x21 => {
                let kind = *d.get(at + 1)?;
                let body = d.get(at + 3..at + 3 + usize::from(*d.get(at + 2)?))?;
                let block = match (kind, body) {
                    (0xf9, &[flags, a, b, clear, ..]) => Block::Look {
                        after: match flags >> 2 & 7 {
                            2 => After::Clear,
                            3 => After::Back,
                            _ => After::Keep,
                        },
                        time: i32::from(u16::from_le_bytes([a, b])) * 10,
                        clear: (flags & 1 != 0).then_some(clear),
                    },
                    (0xff, b"NETSCAPE2.0") if d.get(at + 14..at + 16) == Some(&[3, 1]) => {
                        match word(d, at + 16) {
                            0 => Block::Again(-1),
                            n => Block::Again(n as i32),
                        }
                    }
                    _ => Block::Other,
                };
                self.at = at + 2;
                self.skip()?;
                Some(block)
            }
            0x2c => {
                let flags = *d.get(at + 9)?;
                let colours = (flags & 0x80 != 0).then(|| (at + 10, 2usize << (flags & 7)));
                let data = at + 10 + colours.map_or(0, |c| c.1 * 3);
                let part = Part {
                    left: word(d, at + 1),
                    top: word(d, at + 3),
                    width: word(d, at + 5),
                    height: word(d, at + 7),
                    woven: flags & 0x40 != 0,
                    colours,
                    data,
                };
                self.at = data + 1;
                // A picture that ends early counts, but nothing comes after it.
                if self.skip().is_none() {
                    self.at = self.data.len();
                }
                Some(Block::Picture(part))
            }
            0x3b => Some(Block::End),
            _ => None,
        }
    }

    /// Puts a picture over those before it.
    fn put(&mut self, part: &Part, clear: Option<u8>) {
        let none = (0, 0);
        let (from, count) = part.colours.or(self.colours).unwrap_or(none);
        let colours = self.data.get(from..from + count * 3).unwrap_or(&[]);
        let pixels = unpack(&self.data, part.data, part.width * part.height);
        let (wide, high) = self.size;
        // Every eighth row, those between them, and so on.
        let order: Vec<usize> = if part.woven {
            [(0, 8), (4, 8), (2, 4), (1, 2)]
                .into_iter()
                .flat_map(|(from, step)| (from..part.height).step_by(step))
                .collect()
        } else {
            (0..part.height).collect()
        };
        for (row, y) in pixels.chunks(part.width.max(1)).zip(order) {
            let y = part.top + y;
            if y >= high {
                continue;
            }
            for (x, &pixel) in (part.left..wide).zip(row) {
                if Some(pixel) == clear {
                    continue;
                }
                let Some(c) = colours.chunks_exact(3).nth(pixel.into()) else {
                    continue;
                };
                let to = (y * wide + x) * 4;
                self.canvas[to..to + 4].copy_from_slice(&[c[0], c[1], c[2], 255]);
            }
        }
    }
}

fn word(data: &[u8], at: usize) -> usize {
    match data.get(at..at + 2) {
        Some(&[a, b]) => usize::from(u16::from_le_bytes([a, b])),
        _ => 0,
    }
}

/// Unpacks at most `most` pixels. What is damaged ends early.
fn unpack(data: &[u8], mut at: usize, most: usize) -> Vec<u8> {
    let mut out = vec![];
    let least = match data.get(at) {
        Some(&n @ 1..=8) => u32::from(n),
        _ => return out,
    };
    at += 1;
    let (clear, end) = (1usize << least, (1usize << least) + 1);
    // Each code is an earlier one and one more pixel: where the earlier one is in `out`, and its length.
    let mut codes: Vec<(u32, u32)> = vec![];
    let (mut bits, mut have, mut wide) = (0u32, 0, least + 1);
    let mut last: Option<(u32, u32)> = None;
    let mut left = 0;
    while out.len() < most {
        while have < wide {
            if left == 0 {
                left = data.get(at).copied().unwrap_or(0);
                at += 1;
                if left == 0 {
                    return out;
                }
            }
            let Some(&byte) = data.get(at) else {
                return out;
            };
            bits |= u32::from(byte) << have;
            have += 8;
            at += 1;
            left -= 1;
        }
        let code = (bits & ((1 << wide) - 1)) as usize;
        bits >>= wide;
        have -= wide;
        if code == clear {
            codes.clear();
            wide = least + 1;
            last = None;
            continue;
        }
        if code == end {
            break;
        }
        let from = out.len() as u32;
        // The new code is what came last and the first pixel of this one.
        if let Some((start, long)) = last
            && end + 1 + codes.len() < 4096
        {
            codes.push((start, long + 1));
        }
        let long = if code < clear {
            out.push(code as u8);
            1
        } else {
            let Some(&(start, long)) = codes.get(code - end - 1) else {
                return out;
            };
            // It may reach into itself, so it goes one by one.
            for i in start..start + long {
                out.push(out[i as usize]);
            }
            long
        };
        last = Some((from, long));
        // The next code can be one more than are known.
        let next = end + 1 + codes.len() + 1;
        wide = (usize::BITS - (next - 1).leading_zeros()).clamp(least + 1, 12);
    }
    out.truncate(most);
    out
}

impl Film for Gif {
    fn size(&self) -> (u32, u32) {
        (self.size.0 as u32, self.size.1 as u32)
    }

    fn times(&self) -> &[i32] {
        &self.times
    }

    fn again(&self) -> i32 {
        self.again
    }

    fn weight(&self) -> usize {
        self.data.len() + self.canvas.len() + self.before.len()
    }

    fn next(&mut self) -> Result<&[u8]> {
        let wide = self.size.0;
        if self.at == self.first {
            self.canvas.clear();
            self.canvas.resize(wide * self.size.1 * 4, 0);
            self.left = None;
        }
        match self.left.take() {
            Some((After::Clear, part)) => {
                for y in part.top..(part.top + part.height).min(self.size.1) {
                    let (from, to) = (part.left.min(wide), (part.left + part.width).min(wide));
                    self.canvas[(y * wide + from) * 4..(y * wide + to) * 4].fill(0);
                }
            }
            Some((After::Back, _)) => self.canvas.clone_from(&self.before),
            _ => {}
        }
        let (mut after, mut clear) = (After::Keep, None);
        loop {
            match self.block() {
                Some(Block::Look {
                    after: a, clear: c, ..
                }) => (after, clear) = (a, c),
                Some(Block::Picture(part)) => {
                    if after == After::Back {
                        self.before.clone_from(&self.canvas);
                    }
                    self.put(&part, clear);
                    self.left = Some((after, part));
                    return Ok(&self.canvas);
                }
                Some(Block::Again(_) | Block::Other) => {}
                // There is at least one, or it would not have opened.
                Some(Block::End) | None => {
                    self.at = self.first;
                    return self.next();
                }
            }
        }
    }
}

struct WebP {
    decoder: WebPDecoder<Cursor<Vec<u8>>>,
    weight: usize,
    times: Vec<i32>,
    shown: usize,
    /// Pixels as the decoder gives them, and with four bytes each.
    raw: Vec<u8>,
    canvas: Vec<u8>,
}

impl WebP {
    fn open(data: Vec<u8>) -> Result<Self> {
        let mut times = vec![];
        let mut at = 12;
        while let Some(head) = data.get(at..at + 8) {
            let long = u32::from_le_bytes([head[4], head[5], head[6], head[7]]) as usize;
            if head.starts_with(b"ANMF")
                && let Some(t) = data.get(at + 20..at + 23)
            {
                let time = i32::from(t[0]) | i32::from(t[1]) << 8 | i32::from(t[2]) << 16;
                times.push(if time <= 10 { 100 } else { time });
            }
            at = at.saturating_add(8 + long + long % 2);
        }
        let weight = data.len();
        let mut decoder = WebPDecoder::new(Cursor::new(data)).map_err(|e| e.to_string())?;
        let (width, height) = decoder.dimensions();
        if u64::from(width) * u64::from(height) > MOST / 4 {
            return Err("the picture is too large".into());
        }
        if !decoder.is_animated() || times.len() != decoder.num_frames() as usize {
            return Err(DAMAGED.into());
        }
        decoder.set_memory_limit(MOST as usize);
        // Between the pictures is nothing, whatever colour the file names.
        let _ = decoder.set_background_color([0; 4]);
        let raw = vec![0; decoder.output_buffer_size().ok_or(DAMAGED)?];
        Ok(Self {
            decoder,
            weight,
            times,
            shown: 0,
            raw,
            canvas: vec![],
        })
    }
}

impl Film for WebP {
    fn size(&self) -> (u32, u32) {
        self.decoder.dimensions()
    }

    fn times(&self) -> &[i32] {
        &self.times
    }

    fn again(&self) -> i32 {
        match self.decoder.loop_count() {
            image_webp::LoopCount::Forever => -1,
            image_webp::LoopCount::Times(n) => i32::from(n.get()) - 1,
        }
    }

    fn weight(&self) -> usize {
        self.weight + self.raw.len() + self.canvas.len()
    }

    fn next(&mut self) -> Result<&[u8]> {
        if self.shown == self.times.len() {
            self.decoder.reset_animation();
            self.shown = 0;
        }
        self.decoder
            .read_frame(&mut self.raw)
            .map_err(|e| e.to_string())?;
        self.shown += 1;
        self.canvas = rgba(&self.raw, if self.decoder.has_alpha() { 4 } else { 3 });
        Ok(&self.canvas)
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    const GIF: &[u8] = include_bytes!("../tests/pictures/moving.gif");
    const WEBP: &[u8] = include_bytes!("../tests/pictures/moving.webp");

    /// Puts the pictures of a film after each other, without the colours of what is not seen.
    fn all(data: &[u8]) -> Vec<u8> {
        let mut film = film(data.to_vec()).unwrap();
        let mut out = vec![];
        for _ in 0..film.times().len() {
            out.extend_from_slice(film.next().unwrap());
        }
        seen(out)
    }

    fn seen(mut pixels: Vec<u8>) -> Vec<u8> {
        for p in pixels.chunks_exact_mut(4).filter(|p| p[3] == 0) {
            p.fill(0);
        }
        pixels
    }

    /// The same pixels as another program reads from the files.
    #[test]
    fn films_show_every_picture() {
        let gif = include_bytes!("../tests/pictures/moving.gif.raw");
        let webp = include_bytes!("../tests/pictures/moving.webp.raw");
        for (file, raw, again) in [(GIF, &gif[..], -1), (WEBP, &webp[..], 1)] {
            assert!(all(file) == seen(raw.to_vec()));
            let film = film(file.to_vec()).unwrap();
            assert_eq!(film.times(), [40, 120, 80]);
            assert_eq!(film.size(), (24, 16));
            assert_eq!(film.again(), again);
        }
    }

    #[test]
    fn a_film_begins_again() {
        for file in [GIF, WEBP] {
            let mut film = film(file.to_vec()).unwrap();
            let first = film.next().unwrap().to_vec();
            for _ in 1..3 {
                film.next().unwrap();
            }
            assert!(film.next().unwrap() == first);
        }
    }

    #[test]
    fn damaged_films_do_no_harm() {
        for file in [GIF, WEBP] {
            for end in 0..file.len() {
                let mut bent = file.to_vec();
                bent[end] ^= 0x55;
                for data in [&file[..end], &bent] {
                    if let Ok(mut film) = film(data.to_vec()) {
                        for _ in 0..4 {
                            let _ = film.next();
                        }
                    }
                }
            }
        }
    }
}
