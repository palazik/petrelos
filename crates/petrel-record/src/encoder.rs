// SPDX-License-Identifier: GPL-3.0-or-later
//! Pictures in a row become H.264: Constrained Baseline, which everything can play. A picture is cut
//! into slices, and some threads share these.

use std::sync::{Mutex, PoisonError};
use std::thread;

use crate::bits::{Bits, wrap};
use crate::picture::{Order, Planes};
use crate::slice::{Frame, Mark, Slice, encode};

/// How coarse pictures can be. Finer ones could have numbers that there is no code for.
pub const FINEST: u8 = 12;
pub const COARSEST: u8 = 48;

/// More of them share the work better, and make the file a little larger.
const SLICES: usize = 8;

/// What a decoder needs to be able to do: its name, macroblocks in a picture, and in a second.
const LEVELS: [(u8, usize, usize); 8] = [
    (30, 1620, 40_500),
    (31, 3600, 108_000),
    (32, 5120, 216_000),
    (40, 8192, 245_760),
    (42, 8704, 522_240),
    (50, 22_080, 589_824),
    (51, 36_864, 983_040),
    (52, 36_864, 2_073_600),
];
const A_SECOND: usize = 60;

pub struct Encoder {
    size: (usize, usize),
    /// Macroblocks in a row, and rows.
    wide: usize,
    high: usize,
    threads: usize,
    /// What the decoder makes of it, and made of the one before.
    made: Planes,
    before: Planes,
    /// The real pictures.
    source: Planes,
    seen: Planes,
    marks: Vec<Mark>,
    old: Vec<Mark>,
    outs: Vec<Vec<u8>>,
    number: u32,
    begin: u32,
    started: bool,
}

impl Encoder {
    /// Width and height have to be even.
    pub fn new(size: (u32, u32), threads: usize) -> Self {
        let size = (size.0 as usize, size.1 as usize);
        assert!(size.0 > 0 && size.1 > 0);
        assert!(size.0.is_multiple_of(2) && size.1.is_multiple_of(2));
        let (wide, high) = (size.0.div_ceil(16), size.1.div_ceil(16));
        let planes = Planes::new(wide * 16, high * 16);
        let marks = vec![Mark::default(); wide * high];
        Self {
            size,
            wide,
            high,
            threads: threads.max(1),
            made: planes.clone(),
            before: planes.clone(),
            source: planes.clone(),
            seen: planes,
            marks: marks.clone(),
            old: marks,
            outs: vec![Vec::new(); SLICES],
            number: 0,
            begin: 0,
            started: false,
        }
    }

    /// Appends the next picture to `out`, each part with its length in front. A `whole` one can be
    /// played without those before it. The first one always is. True if it is whole. Without
    /// `pixels`, the last picture goes out again, where it was coarser than now.
    pub fn encode(
        &mut self,
        pixels: Option<(&[u8], Order)>,
        quantizer: u8,
        whole: bool,
        out: &mut Vec<u8>,
    ) -> bool {
        if let Some((pixels, _)) = pixels {
            assert!(pixels.len() >= self.size.0 * self.size.1 * 4);
        }
        let whole = whole || !self.started;
        self.started = true;
        std::mem::swap(&mut self.made, &mut self.before);
        std::mem::swap(&mut self.source, &mut self.seen);
        std::mem::swap(&mut self.marks, &mut self.old);
        if whole {
            self.number = 0;
            self.begin += 1;
        } else {
            self.number += 1;
        }
        let frame = Frame {
            before: &self.before,
            seen: &self.seen,
            marks: &self.old,
            pixels,
            size: self.size,
            whole,
            quantizer: quantizer.clamp(FINEST, COARSEST),
            number: self.number,
            begin: self.begin,
        };
        let rows = self.high.div_ceil(SLICES);
        let parts = self.source.parts(rows).zip(self.made.parts(rows));
        let marks = self.marks.chunks_mut(rows * self.wide);
        let slices = parts.zip(marks).zip(&mut self.outs).enumerate();
        let slices = slices.map(|(i, (((source, made), marks), out))| Slice {
            top: i * rows,
            source,
            made,
            marks,
            out,
        });
        let slices = Mutex::new(slices);
        let work = || {
            loop {
                let next = slices.lock().unwrap_or_else(PoisonError::into_inner).next();
                match next {
                    Some(slice) => encode(&frame, slice),
                    None => break,
                }
            }
        };
        thread::scope(|scope| {
            for _ in 1..self.threads {
                // If there is no other thread, this one does all of it.
                let _ = thread::Builder::new().spawn_scoped(scope, work);
            }
            work();
        });
        let used = self.high.div_ceil(rows);
        for slice in &self.outs[..used] {
            wrap(if whole { 0x65 } else { 0x41 }, slice, out);
        }
        whole
    }

    /// What was made of the last picture, as the decoder has it: light and both colours, with all of
    /// the last macroblocks.
    pub fn made(&self) -> [&[u8]; 3] {
        let [blue, red] = &self.made.colours;
        [&self.made.light, blue, red]
    }

    /// The last picture as it should be.
    pub fn source(&self) -> [&[u8]; 3] {
        let [blue, red] = &self.source.colours;
        [&self.source.light, blue, red]
    }

    /// How large the pictures in `made` and `source` are.
    pub fn whole_size(&self) -> (usize, usize) {
        (self.wide * 16, self.high * 16)
    }

    fn level(&self) -> u8 {
        let all = self.wide * self.high;
        let fits = |&&(_, most, speed): &&(u8, usize, usize)| {
            let side = self.wide.max(self.high);
            all <= most && side * side <= most * 8 && all * A_SECOND <= speed
        };
        LEVELS.iter().find(fits).unwrap_or(&LEVELS[7]).0
    }

    /// The two units that describe all pictures, without lengths in front.
    pub fn settings(&self) -> [Vec<u8>; 2] {
        let mut bits = Bits::default();
        bits.put(66, 8); // Baseline
        bits.put(0b1100_0000, 8); // without what hardly anybody can play
        bits.put(self.level().into(), 8);
        bits.number(0);
        bits.number(0); // pictures are counted up to 16
        bits.number(2); // and shown in the order in which they come
        bits.number(1); // one is needed for the next
        bits.flag(false);
        bits.number(self.wide as u32 - 1);
        bits.number(self.high as u32 - 1);
        bits.flag(true); // no half pictures
        bits.flag(true);
        let extra = (self.wide * 16 - self.size.0, self.high * 16 - self.size.1);
        let cut = extra != (0, 0);
        bits.flag(cut);
        if cut {
            for more in [0, extra.0 / 2, 0, extra.1 / 2] {
                bits.number(more as u32);
            }
        }
        bits.flag(true); // more about what the numbers mean
        bits.flag(true);
        bits.put(1, 8); // pixels are square
        bits.flag(false);
        bits.flag(true);
        bits.put(5, 3);
        bits.flag(false); // from 16 to 235
        bits.flag(true);
        for _ in 0..3 {
            bits.put(1, 8); // BT.709
        }
        bits.flag(true);
        bits.number(1); // colours are in the middle of their four pixels
        bits.number(1);
        bits.flag(false); // the file has the times
        bits.flag(false);
        bits.flag(false);
        bits.flag(false);
        bits.flag(true);
        bits.flag(false); // nothing comes from outside of a picture
        for number in [0, 0, 10, 10, 0, 1] {
            bits.number(number); // none has to wait for a later one
        }
        let about = bits.finish();

        let mut bits = Bits::default();
        bits.number(0);
        bits.number(0);
        bits.put(0, 2);
        for _ in 0..3 {
            bits.number(0);
        }
        bits.put(0, 3);
        for _ in 0..3 {
            bits.signed(0);
        }
        bits.put(0b100, 3); // a slice says whether its edges are smoothed
        [(0x67, about), (0x68, bits.finish())].map(|(head, body)| {
            let mut unit = Vec::new();
            wrap(head, &body, &mut unit);
            unit.split_off(4)
        })
    }
}
