// SPDX-License-Identifier: GPL-3.0-or-later
//! Writes single bits, and the numbers that H.264 makes of them.

#[derive(Default)]
pub struct Bits {
    bytes: Vec<u8>,
    /// Bits that do not fill four bytes yet, at the lower end.
    hold: u64,
    count: u32,
}

impl Bits {
    /// Goes on with a buffer that was used before, so that no new one is needed.
    pub fn reuse(mut bytes: Vec<u8>) -> Self {
        bytes.clear();
        Self {
            bytes,
            hold: 0,
            count: 0,
        }
    }

    /// The lowest `count` bits of a value, which has no others. Up to 32.
    #[inline]
    pub fn put(&mut self, value: u32, count: u32) {
        debug_assert!(count <= 32 && (count == 32 || value >> count == 0));
        self.hold = self.hold << count | u64::from(value);
        self.count += count;
        if self.count >= 32 {
            self.count -= 32;
            let whole = (self.hold >> self.count) as u32;
            self.bytes.extend_from_slice(&whole.to_be_bytes());
        }
    }

    pub fn flag(&mut self, on: bool) {
        self.put(u32::from(on), 1);
    }

    /// A number in Exp-Golomb code: small ones are short.
    #[inline]
    pub fn number(&mut self, value: u32) {
        let more = value + 1;
        let length = 32 - more.leading_zeros();
        self.put(0, length - 1);
        self.put(more, length);
    }

    /// The same for one that may be negative.
    #[inline]
    pub fn signed(&mut self, value: i32) {
        self.number(fold(value));
    }

    /// Ends a unit: a one, and zeros up to the next whole byte.
    pub fn finish(mut self) -> Vec<u8> {
        self.put(1, 1);
        self.put(0, (8 - self.count % 8) % 8);
        while self.count > 0 {
            self.count -= 8;
            self.bytes.push((self.hold >> self.count) as u8);
        }
        self.bytes
    }
}

/// 0, 1, -1, 2, -2 and so on become 0, 1, 2, 3, 4.
#[inline]
pub fn fold(value: i32) -> u32 {
    if value > 0 {
        value as u32 * 2 - 1
    } else {
        value.unsigned_abs() * 2
    }
}

/// Appends a unit with its length in front, as MP4 wants it. Three bytes that would look like the
/// beginning of a unit get another one in between.
pub fn wrap(head: u8, body: &[u8], out: &mut Vec<u8>) {
    let start = out.len();
    out.extend_from_slice(&[0, 0, 0, 0, head]);
    let (mut zeros, mut from) = (0, 0);
    for (at, &byte) in body.iter().enumerate() {
        if zeros >= 2 && byte <= 3 {
            out.extend_from_slice(&body[from..at]);
            out.push(3);
            (from, zeros) = (at, 0);
        }
        zeros = if byte == 0 { zeros + 1 } else { 0 };
    }
    out.extend_from_slice(&body[from..]);
    let length = (out.len() - start - 4) as u32;
    out[start..start + 4].copy_from_slice(&length.to_be_bytes());
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn numbers_are_those_of_the_standard() {
        let mut bits = Bits::default();
        for value in [0, 1, 2, 3, 7] {
            bits.number(value);
        }
        // 1 010 011 00100 0001000, and the end: 1 and zeros.
        assert_eq!(bits.finish(), [0b1010_0110, 0b0100_0001, 0b0001_0000]);
        assert_eq!([0, 1, -1, 2, -2].map(fold), [0, 1, 2, 3, 4]);
    }

    #[test]
    fn nothing_inside_looks_like_a_beginning() {
        let mut out = Vec::new();
        wrap(0x65, &[0, 0, 0, 0, 0, 1, 9, 0, 0, 3, 0, 0, 4], &mut out);
        let body = [0, 0, 3, 0, 0, 3, 0, 1, 9, 0, 0, 3, 3, 0, 0, 4];
        assert_eq!(out[..5], [0, 0, 0, 17, 0x65]);
        assert_eq!(out[5..], body);
    }
}
