// SPDX-License-Identifier: GPL-3.0-or-later
//! Writes the numbers that a block of 4 x 4 pixels becomes (CAVLC, chapter 9.2 of H.264). The tables
//! are the standard's: the length of each code, and its bits.

use crate::bits::Bits;

/// By how many numbers the blocks beside have, then by how many there are and how many ones end them.
const TOKEN_LENGTH: [[u8; 68]; 3] = [
    [
        1, 0, 0, 0, 6, 2, 0, 0, 8, 6, 3, 0, 9, 8, 7, 5, 10, 9, 8, 6, 11, 10, 9, 7, 13, 11, 10, 8,
        13, 13, 11, 9, 13, 13, 13, 10, 14, 14, 13, 11, 14, 14, 14, 13, 15, 15, 14, 14, 15, 15, 15,
        14, 16, 15, 15, 15, 16, 16, 16, 15, 16, 16, 16, 16, 16, 16, 16, 16,
    ],
    [
        2, 0, 0, 0, 6, 2, 0, 0, 6, 5, 3, 0, 7, 6, 6, 4, 8, 6, 6, 4, 8, 7, 7, 5, 9, 8, 8, 6, 11, 9,
        9, 6, 11, 11, 11, 7, 12, 11, 11, 9, 12, 12, 12, 11, 12, 12, 12, 11, 13, 13, 13, 12, 13, 13,
        13, 13, 13, 14, 13, 13, 14, 14, 14, 13, 14, 14, 14, 14,
    ],
    [
        4, 0, 0, 0, 6, 4, 0, 0, 6, 5, 4, 0, 6, 5, 5, 4, 7, 5, 5, 4, 7, 5, 5, 4, 7, 6, 6, 4, 7, 6,
        6, 4, 8, 7, 7, 5, 8, 8, 7, 6, 9, 8, 8, 7, 9, 9, 8, 8, 9, 9, 9, 8, 10, 9, 9, 9, 10, 10, 10,
        10, 10, 10, 10, 10, 10, 10, 10, 10,
    ],
];
const TOKEN_BITS: [[u8; 68]; 3] = [
    [
        1, 0, 0, 0, 5, 1, 0, 0, 7, 4, 1, 0, 7, 6, 5, 3, 7, 6, 5, 3, 7, 6, 5, 4, 15, 6, 5, 4, 11,
        14, 5, 4, 8, 10, 13, 4, 15, 14, 9, 4, 11, 10, 13, 12, 15, 14, 9, 12, 11, 10, 13, 8, 15, 1,
        9, 12, 11, 14, 13, 8, 7, 10, 9, 12, 4, 6, 5, 8,
    ],
    [
        3, 0, 0, 0, 11, 2, 0, 0, 7, 7, 3, 0, 7, 10, 9, 5, 7, 6, 5, 4, 4, 6, 5, 6, 7, 6, 5, 8, 15,
        6, 5, 4, 11, 14, 13, 4, 15, 10, 9, 4, 11, 14, 13, 12, 8, 10, 9, 8, 15, 14, 13, 12, 11, 10,
        9, 12, 7, 11, 6, 8, 9, 8, 10, 1, 7, 6, 5, 4,
    ],
    [
        15, 0, 0, 0, 15, 14, 0, 0, 11, 15, 13, 0, 8, 12, 14, 12, 15, 10, 11, 11, 11, 8, 9, 10, 9,
        14, 13, 9, 8, 10, 9, 8, 15, 14, 13, 13, 11, 14, 10, 12, 15, 10, 13, 12, 11, 14, 9, 12, 8,
        10, 13, 8, 13, 7, 9, 12, 9, 12, 11, 10, 5, 8, 7, 6, 1, 4, 3, 2,
    ],
];
/// The same for the four middles of a colour.
const MIDDLE_LENGTH: [u8; 20] = [2, 0, 0, 0, 6, 1, 0, 0, 6, 6, 3, 0, 6, 7, 7, 6, 6, 8, 8, 7];
const MIDDLE_BITS: [u8; 20] = [1, 0, 0, 0, 7, 1, 0, 0, 4, 6, 1, 0, 3, 3, 2, 5, 2, 3, 2, 0];

/// By how many numbers there are, less one, and how many zeros are before the last of them.
const ZEROS_LENGTH: [&[u8]; 15] = [
    &[1, 3, 3, 4, 4, 5, 5, 6, 6, 7, 7, 8, 8, 9, 9, 9],
    &[3, 3, 3, 3, 3, 4, 4, 4, 4, 5, 5, 6, 6, 6, 6],
    &[4, 3, 3, 3, 4, 4, 3, 3, 4, 5, 5, 6, 5, 6],
    &[5, 3, 4, 4, 3, 3, 3, 4, 3, 4, 5, 5, 5],
    &[4, 4, 4, 3, 3, 3, 3, 3, 4, 5, 4, 5],
    &[6, 5, 3, 3, 3, 3, 3, 3, 4, 3, 6],
    &[6, 5, 3, 3, 3, 2, 3, 4, 3, 6],
    &[6, 4, 5, 3, 2, 2, 3, 3, 6],
    &[6, 6, 4, 2, 2, 3, 2, 5],
    &[5, 5, 3, 2, 2, 2, 4],
    &[4, 4, 3, 3, 1, 3],
    &[4, 4, 2, 1, 3],
    &[3, 3, 1, 2],
    &[2, 2, 1],
    &[1, 1],
];
const ZEROS_BITS: [&[u8]; 15] = [
    &[1, 3, 2, 3, 2, 3, 2, 3, 2, 3, 2, 3, 2, 3, 2, 1],
    &[7, 6, 5, 4, 3, 5, 4, 3, 2, 3, 2, 3, 2, 1, 0],
    &[5, 7, 6, 5, 4, 3, 4, 3, 2, 3, 2, 1, 1, 0],
    &[3, 7, 5, 4, 6, 5, 4, 3, 3, 2, 2, 1, 0],
    &[5, 4, 3, 7, 6, 5, 4, 3, 2, 1, 1, 0],
    &[1, 1, 7, 6, 5, 4, 3, 2, 1, 1, 0],
    &[1, 1, 5, 4, 3, 3, 2, 1, 1, 0],
    &[1, 1, 1, 3, 3, 2, 2, 1, 0],
    &[1, 0, 1, 3, 2, 1, 1, 1],
    &[1, 0, 1, 3, 2, 1, 1],
    &[0, 1, 1, 2, 1, 3],
    &[0, 1, 1, 1, 1],
    &[0, 1, 1, 1],
    &[0, 1, 1],
    &[0, 1],
];
const MIDDLE_ZEROS_LENGTH: [&[u8]; 3] = [&[1, 2, 3, 3], &[1, 2, 2], &[1, 1]];
const MIDDLE_ZEROS_BITS: [&[u8]; 3] = [&[1, 1, 1, 0], &[1, 1, 0], &[1, 0]];

/// By how many zeros are left, less one, and how many of them come right before this number.
const RUN_LENGTH: [&[u8]; 7] = [
    &[1, 1],
    &[1, 2, 2],
    &[2, 2, 2, 2],
    &[2, 2, 2, 3, 3],
    &[2, 2, 3, 3, 3, 3],
    &[2, 3, 3, 3, 3, 3, 3],
    &[3, 3, 3, 3, 3, 3, 3, 4, 5, 6, 7, 8, 9, 10, 11],
];
const RUN_BITS: [&[u8]; 7] = [
    &[1, 0],
    &[1, 1, 0],
    &[3, 2, 1, 0],
    &[3, 2, 1, 1, 0],
    &[3, 2, 3, 2, 1, 0],
    &[3, 0, 1, 3, 2, 5, 4],
    &[7, 6, 5, 4, 3, 2, 1, 1, 1, 1, 1, 1, 1, 1, 1],
];

/// The largest number there is a code for in this profile, whatever came before it.
pub const MOST: i32 = 2063;

/// What the blocks to the left and above say about how many numbers to expect.
#[derive(Clone, Copy)]
pub enum Beside {
    Count(u32),
    /// The block has the four middles of a colour.
    Middles,
}

/// Writes the numbers of a block in their zigzag order, and returns how many are not zero. The block
/// has 16 of them, 15 if its middle is somewhere else, or 4.
pub fn write(bits: &mut Bits, numbers: &[i32], beside: Beside) -> u8 {
    // From the last to the first, with the zeros before each.
    let mut found = [(0_i32, 0_u32); 16];
    let mut total = 0;
    let (mut zeros, mut run) = (0, 0);
    for &number in numbers.iter().rev() {
        if number != 0 {
            found[total] = (number, 0);
            total += 1;
            run = 0;
        } else if total > 0 {
            run += 1;
            zeros += 1;
            found[total - 1].1 = run;
        }
    }
    let found = &found[..total];
    let ones = found.iter().take(3);
    let ones = ones.take_while(|found| found.0.abs() == 1).count();
    let at = total * 4 + ones;
    let (length, code) = match beside {
        Beside::Middles => (MIDDLE_LENGTH[at], MIDDLE_BITS[at]),
        Beside::Count(0..2) => (TOKEN_LENGTH[0][at], TOKEN_BITS[0][at]),
        Beside::Count(2..4) => (TOKEN_LENGTH[1][at], TOKEN_BITS[1][at]),
        Beside::Count(4..8) => (TOKEN_LENGTH[2][at], TOKEN_BITS[2][at]),
        Beside::Count(_) if total == 0 => (6, 3),
        Beside::Count(_) => (6, ((total - 1) * 4 + ones) as u8),
    };
    bits.put(code.into(), length.into());
    if total == 0 {
        return 0;
    }
    for &(number, _) in &found[..ones] {
        bits.flag(number < 0);
    }
    let mut suffix = u32::from(total > 10 && ones < 3);
    for (i, &(number, _)) in found.iter().enumerate().skip(ones) {
        let mut code = number.unsigned_abs() * 2 - 2 + u32::from(number < 0);
        if i == ones && ones < 3 {
            code -= 2; // it is not a one, or that would have been said already
        }
        level(bits, code, suffix);
        suffix = suffix.max(1);
        if number.unsigned_abs() > 3 << (suffix - 1) && suffix < 6 {
            suffix += 1;
        }
    }
    if total < numbers.len() {
        let (lengths, codes) = match beside {
            Beside::Middles => (MIDDLE_ZEROS_LENGTH[total - 1], MIDDLE_ZEROS_BITS[total - 1]),
            Beside::Count(_) => (ZEROS_LENGTH[total - 1], ZEROS_BITS[total - 1]),
        };
        bits.put(codes[zeros].into(), lengths[zeros].into());
    }
    let mut left = zeros;
    for &(_, run) in &found[..total - 1] {
        if left == 0 {
            break;
        }
        let (table, run) = (left.min(7) - 1, run as usize);
        bits.put(RUN_BITS[table][run].into(), RUN_LENGTH[table][run].into());
        left -= run;
    }
    total as u8
}

/// A number: zeros and a one for its large part, and `suffix` bits for its small part.
#[inline]
fn level(bits: &mut Bits, code: u32, suffix: u32) {
    let small = if suffix == 0 { 14 } else { 15 << suffix };
    if code < small {
        bits.put(1, (code >> suffix) + 1);
        bits.put(code & ((1 << suffix) - 1), suffix);
    } else if suffix == 0 && code < 30 {
        bits.put(1, 15);
        bits.put(code - 14, 4);
    } else {
        bits.put(1, 16);
        bits.put(code - if suffix == 0 { 30 } else { small }, 12);
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    /// No code begins with another one. Returns how many of 65536 ways to go on no code uses.
    fn check(lengths: &[u8], codes: &[u8]) -> u32 {
        assert_eq!(lengths.len(), codes.len());
        let pairs = lengths.iter().zip(codes).filter(|pair| *pair.0 > 0);
        let codes: Vec<(u8, u32)> = pairs.map(|(&l, &c)| (l, c.into())).collect();
        let mut left = 1 << 16;
        for (i, &(length, code)) in codes.iter().enumerate() {
            assert!(code < 1 << length);
            left -= 1 << (16 - length);
            for &(other, longer) in &codes[i + 1..] {
                let short = length.min(other);
                let (a, b) = (code >> (length - short), longer >> (other - short));
                assert_ne!(a, b, "{code} and {longer}");
            }
        }
        left
    }

    #[test]
    fn every_code_can_be_told_from_the_others() {
        for (lengths, codes) in TOKEN_LENGTH.iter().zip(&TOKEN_BITS) {
            assert_eq!(lengths.iter().filter(|&&length| length > 0).count(), 62);
            check(lengths, codes);
        }
        check(&MIDDLE_LENGTH, &MIDDLE_BITS);
        for (lengths, codes) in ZEROS_LENGTH.into_iter().zip(ZEROS_BITS) {
            check(lengths, codes);
        }
        for (lengths, codes) in MIDDLE_ZEROS_LENGTH.into_iter().zip(MIDDLE_ZEROS_BITS) {
            assert_eq!(check(lengths, codes), 0);
        }
        for (lengths, codes) in RUN_LENGTH.into_iter().zip(RUN_BITS) {
            check(lengths, codes);
        }
    }

    #[test]
    fn a_known_block() {
        // 0, 3, 0, 1, -1, -1, 0, 1 with nothing beside it. An example that many books have:
        // 0000100 0 1 1 1 0010 111 10 1 101
        let mut numbers = [0; 16];
        numbers[..8].copy_from_slice(&[0, 3, 0, 1, -1, -1, 0, 1]);
        let mut bits = Bits::default();
        assert_eq!(write(&mut bits, &numbers, Beside::Count(0)), 5);
        let bytes = bits.finish();
        assert_eq!(bytes, [0b0000_1000, 0b1110_0101, 0b1110_1101, 0b1000_0000]);
    }
}
