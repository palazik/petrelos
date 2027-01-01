// SPDX-License-Identifier: GPL-3.0-or-later
//! From differences of 4 x 4 pixels to a few numbers and back, as chapter 8.5 of H.264 has it. The way
//! back is exact: every decoder gets the same pixels as we do.

use crate::coefficients::MOST;

/// The order in which the numbers of a block are written: what changes slowly goes first.
pub const ZIGZAG: [usize; 16] = [0, 1, 4, 8, 5, 2, 3, 6, 9, 12, 13, 10, 7, 11, 14, 15];

/// By the quantizer's remainder of six, for the three kinds of places in a block.
const DIVIDE: [[i32; 3]; 6] = [
    [13107, 5243, 8066],
    [11916, 4660, 7490],
    [10082, 4194, 6554],
    [9362, 3647, 5825],
    [8192, 3355, 5243],
    [7282, 2893, 4559],
];
const MULTIPLY: [[i32; 3]; 6] = [
    [10, 16, 13],
    [11, 18, 14],
    [13, 20, 16],
    [14, 23, 18],
    [16, 25, 20],
    [18, 29, 23],
];

const fn spread(three: [i32; 3]) -> [i32; 16] {
    let [a, b, c] = three;
    [a, c, a, c, c, b, c, b, a, c, a, c, c, b, c, b]
}

/// How coarse the numbers are: up to 51, and each 6 more make the steps twice as large.
#[derive(Clone, Copy)]
pub struct Scale {
    divide: [i32; 16],
    multiply: [i32; 16],
    shift: u32,
    sixth: u32,
    /// What is added before a division: less for pictures that are made from others.
    round: i32,
}

pub type Block = [i32; 16];

impl Scale {
    pub fn new(quantizer: u8, whole: bool) -> Self {
        let (rest, sixth) = (usize::from(quantizer % 6), u32::from(quantizer / 6));
        let shift = 15 + sixth;
        Self {
            divide: spread(DIVIDE[rest]),
            multiply: spread(MULTIPLY[rest]),
            shift,
            sixth,
            round: (1 << shift) / if whole { 3 } else { 6 },
        }
    }

    /// Whether nothing would be left of a block with this sum of differences. No number in it can be
    /// larger than what each difference adds to it at most, which is one, two or four times itself.
    #[inline]
    pub fn is_nothing(&self, sum: i32) -> bool {
        let most = self.divide[0]
            .max(self.divide[1] * 2)
            .max(self.divide[5] * 4);
        sum < 1 << 12 && sum * most + self.round < 1 << self.shift
    }

    /// Divides. True if something is left.
    #[inline]
    pub fn divide(&self, block: &mut Block) -> bool {
        let mut any = 0;
        for (number, by) in block.iter_mut().zip(self.divide) {
            let level = ((number.abs() * by + self.round) >> self.shift).min(MOST);
            *number = if *number < 0 { -level } else { level };
            any |= level;
        }
        any != 0
    }

    #[inline]
    pub fn multiply(&self, block: &mut Block) {
        for (number, by) in block.iter_mut().zip(self.multiply) {
            *number = (*number * by) << self.sixth;
        }
    }

    /// For the middles of blocks, which went through another step.
    #[inline]
    pub fn divide_middles(&self, middles: &mut [i32]) -> bool {
        let mut any = 0;
        for number in middles {
            let level = (number.abs() * self.divide[0] + 2 * self.round) >> (self.shift + 1);
            let level = level.min(MOST);
            *number = if *number < 0 { -level } else { level };
            any |= level;
        }
        any != 0
    }

    /// Back from the 16 middles of a macroblock.
    pub fn restore_middles(&self, middles: &mut Block) {
        hadamard(middles);
        for number in middles {
            let value = *number * self.multiply[0];
            *number = if self.sixth >= 2 {
                value << (self.sixth - 2)
            } else {
                (value + (1 << (1 - self.sixth))) >> (2 - self.sixth)
            };
        }
    }

    /// Back from the 4 middles of a colour.
    pub fn restore_four(&self, middles: &mut [i32; 4]) {
        four(middles);
        for number in middles {
            *number = ((*number * self.multiply[0]) << self.sixth) >> 1;
        }
    }
}

#[inline]
pub fn forward(block: &mut Block) {
    for i in 0..4 {
        let row = i * 4;
        let (a, b) = (block[row] + block[row + 3], block[row + 1] + block[row + 2]);
        let (c, d) = (block[row + 1] - block[row + 2], block[row] - block[row + 3]);
        block[row] = a + b;
        block[row + 1] = 2 * d + c;
        block[row + 2] = a - b;
        block[row + 3] = d - 2 * c;
    }
    for i in 0..4 {
        let (a, b) = (block[i] + block[i + 12], block[i + 4] + block[i + 8]);
        let (c, d) = (block[i + 4] - block[i + 8], block[i] - block[i + 12]);
        block[i] = a + b;
        block[i + 4] = 2 * d + c;
        block[i + 8] = a - b;
        block[i + 12] = d - 2 * c;
    }
}

#[inline]
pub fn back(block: &mut Block) {
    for i in 0..4 {
        let row = i * 4;
        let (a, b) = (block[row] + block[row + 2], block[row] - block[row + 2]);
        let c = (block[row + 1] >> 1) - block[row + 3];
        let d = block[row + 1] + (block[row + 3] >> 1);
        block[row] = a + d;
        block[row + 1] = b + c;
        block[row + 2] = b - c;
        block[row + 3] = a - d;
    }
    for i in 0..4 {
        let (a, b) = (block[i] + block[i + 8], block[i] - block[i + 8]);
        let c = (block[i + 4] >> 1) - block[i + 12];
        let d = block[i + 4] + (block[i + 12] >> 1);
        block[i] = (a + d + 32) >> 6;
        block[i + 4] = (b + c + 32) >> 6;
        block[i + 8] = (b - c + 32) >> 6;
        block[i + 12] = (a - d + 32) >> 6;
    }
}

fn hadamard(m: &mut Block) {
    for (step, next) in [(4, 1), (1, 4)] {
        for i in 0..4 {
            let at = |n: usize| i * step + n * next;
            let (a, b) = (m[at(0)] + m[at(1)], m[at(0)] - m[at(1)]);
            let (c, d) = (m[at(2)] + m[at(3)], m[at(2)] - m[at(3)]);
            (m[at(0)], m[at(1)], m[at(2)], m[at(3)]) = (a + c, a - c, b - d, b + d);
        }
    }
}

/// The 16 middles of a macroblock, put together.
pub fn join_middles(middles: &mut Block) {
    hadamard(middles);
    for number in middles {
        *number = (*number + 1) >> 1;
    }
}

/// The 4 middles of a colour, put together.
pub fn four(m: &mut [i32; 4]) {
    let (a, b, c, d) = (m[0] + m[1], m[0] - m[1], m[2] + m[3], m[2] - m[3]);
    *m = [a + c, b + d, a - c, b - d];
}

/// The quantizer for the colours, which are kept finer than the light at the coarse end.
pub fn for_colour(quantizer: u8) -> u8 {
    const COARSE: [u8; 22] = [
        29, 30, 31, 32, 32, 33, 34, 34, 35, 35, 36, 36, 37, 37, 37, 38, 38, 38, 39, 39, 39, 39,
    ];
    match quantizer.checked_sub(30) {
        Some(more) => COARSE[usize::from(more)],
        None => quantizer,
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn a_block_comes_back_nearly_as_it_was() {
        let mut seed = 7_u32;
        for quantizer in [12, 20, 27, 33] {
            let scale = Scale::new(quantizer, true);
            // Each step of the quantizer is this large, in pixels.
            let step = 0.625 * 2_f32.powf(f32::from(quantizer) / 6.0);
            for _ in 0..200 {
                let block: Block = std::array::from_fn(|_| {
                    seed = seed.wrapping_mul(1_664_525).wrapping_add(1_013_904_223);
                    (seed >> 23) as i32 - 256
                });
                let mut other = block;
                forward(&mut other);
                scale.divide(&mut other);
                scale.multiply(&mut other);
                back(&mut other);
                let wrong: i32 = block.iter().zip(other).map(|(a, b)| (a - b).pow(2)).sum();
                assert!((wrong as f32 / 16.0).sqrt() < step, "{quantizer}: {wrong}");
            }
        }
    }

    #[test]
    fn middles_come_back() {
        for quantizer in [12, 24, 30] {
            let scale = Scale::new(quantizer, true);
            // One colour everywhere: 4 x 4 pixels of it give 16 times as much.
            let mut middles = [100 * 16; 16];
            join_middles(&mut middles);
            scale.divide_middles(&mut middles);
            scale.restore_middles(&mut middles);
            assert!(
                middles.iter().all(|m| (m - 6400).abs() < 64 * 6),
                "{middles:?}"
            );
            let mut middles = [-100 * 16; 4];
            four(&mut middles);
            scale.divide_middles(&mut middles);
            scale.restore_four(&mut middles);
            assert!(
                middles.iter().all(|m| (m + 6400).abs() < 64 * 6),
                "{middles:?}"
            );
        }
    }
}
