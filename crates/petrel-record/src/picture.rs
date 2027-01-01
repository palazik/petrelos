// SPDX-License-Identifier: GPL-3.0-or-later
//! Pictures as light and two colours (BT.709, 16 to 235), the colours at half of the size.

/// How the four bytes of a pixel are ordered. The last one is not used.
#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub enum Order {
    Rgba,
    Bgra,
}

/// Light and colours. Each plane is as wide and as high as whole macroblocks need.
#[derive(Clone)]
pub struct Planes {
    /// Pixels in a row of light.
    pub wide: usize,
    pub light: Vec<u8>,
    pub colours: [Vec<u8>; 2],
}

/// Some rows of macroblocks of it.
pub struct Rows<'a> {
    pub wide: usize,
    pub light: &'a mut [u8],
    pub colours: [&'a mut [u8]; 2],
}

impl Planes {
    pub fn new(wide: usize, high: usize) -> Self {
        let colour = vec![128; wide * high / 4];
        Self {
            wide,
            light: vec![16; wide * high],
            colours: [colour.clone(), colour],
        }
    }

    /// Cuts it into parts with so many rows of macroblocks each. The last one may have fewer.
    pub fn parts(&mut self, rows: usize) -> impl Iterator<Item = Rows<'_>> {
        let wide = self.wide;
        let [blue, red] = &mut self.colours;
        let colours = (blue.chunks_mut(rows * wide * 4)).zip(red.chunks_mut(rows * wide * 4));
        let light = self.light.chunks_mut(rows * wide * 16);
        light.zip(colours).map(move |(light, (blue, red))| Rows {
            wide,
            light,
            colours: [blue, red],
        })
    }
}

/// A square of `SIDE` by `SIDE` pixels out of a plane.
#[inline]
pub fn load<const SIDE: usize, const ALL: usize>(
    plane: &[u8],
    wide: usize,
    (x, y): (usize, usize),
) -> [u8; ALL] {
    let mut square = [0; ALL];
    let (rows, _) = square.as_chunks_mut::<SIDE>();
    let plane = &plane[y * wide + x..][..(SIDE - 1) * wide + SIDE];
    for (i, to) in rows.iter_mut().enumerate() {
        to.copy_from_slice(&plane[i * wide..][..SIDE]);
    }
    square
}

#[inline]
pub fn store<const SIDE: usize>(
    plane: &mut [u8],
    wide: usize,
    (x, y): (usize, usize),
    square: &[u8],
) {
    let (rows, _) = square.as_chunks::<SIDE>();
    let plane = &mut plane[y * wide + x..][..(SIDE - 1) * wide + SIDE];
    for (i, from) in rows.iter().enumerate() {
        plane[i * wide..][..SIDE].copy_from_slice(from);
    }
}

/// Makes light and colours of some rows of pixels, from the row `top` on. What is missing at the right
/// and at the bottom repeats the last pixels.
pub fn convert(pixels: &[u8], size: (usize, usize), order: Order, top: usize, out: &mut Rows) {
    match order {
        Order::Rgba => rows::<0, 2>(pixels, size, top, out),
        Order::Bgra => rows::<2, 0>(pixels, size, top, out),
    }
}

fn rows<const R: usize, const B: usize>(
    pixels: &[u8],
    (width, height): (usize, usize),
    top: usize,
    out: &mut Rows,
) {
    let row = |y: usize| &pixels[y.min(height - 1) * width * 4..][..width * 4];
    let half = out.wide / 2;
    let [blue, red] = &mut out.colours;
    let colours = blue.chunks_exact_mut(half).zip(red.chunks_exact_mut(half));
    let light = out.light.chunks_exact_mut(out.wide * 2);
    for (i, (light, (blue, red))) in light.zip(colours).enumerate() {
        let (one, two) = (row(top + i * 2), row(top + i * 2 + 1));
        let (first, second) = light.split_at_mut(out.wide);
        lights::<R, B>(one, &mut first[..width]);
        lights::<R, B>(two, &mut second[..width]);
        tints::<R, B>(one, two, &mut blue[..width / 2], &mut red[..width / 2]);
        for (line, width) in [
            (first, width),
            (second, width),
            (blue, width / 2),
            (red, width / 2),
        ] {
            let last = line[width - 1];
            line[width..].fill(last);
        }
    }
}

#[inline]
fn lights<const R: usize, const B: usize>(pixels: &[u8], out: &mut [u8]) {
    let (pixels, _) = pixels.as_chunks::<4>();
    for (out, pixel) in out.iter_mut().zip(pixels) {
        let (r, g, b) = (
            u16::from(pixel[R]),
            u16::from(pixel[1]),
            u16::from(pixel[B]),
        );
        *out = ((47 * r + 157 * g + 16 * b + 128) >> 8) as u8 + 16;
    }
}

/// The colours of each four pixels together. They belong to the middle of these.
#[inline]
fn tints<const R: usize, const B: usize>(one: &[u8], two: &[u8], blue: &mut [u8], red: &mut [u8]) {
    let ((one, _), (two, _)) = (one.as_chunks::<8>(), two.as_chunks::<8>());
    for (((a, b), blue), red) in one.iter().zip(two).zip(blue).zip(red) {
        let sum = |i: usize| {
            i32::from(u16::from(a[i]) + u16::from(a[i + 4]) + u16::from(b[i]) + u16::from(b[i + 4]))
        };
        let (r, g, b) = (sum(R), sum(1), sum(B));
        let middle = (128 << 16) + (1 << 15);
        *blue = ((-1649 * r - 5547 * g + 7196 * b + middle) >> 16) as u8;
        *red = ((7196 * r - 6536 * g - 660 * b + middle) >> 16) as u8;
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    fn one(pixel: [u8; 4], order: Order) -> (u8, u8, u8) {
        let mut planes = Planes::new(16, 16);
        let pixels = pixel.repeat(10 * 6);
        for mut rows in planes.parts(1) {
            convert(&pixels, (10, 6), order, 0, &mut rows);
        }
        let [blue, red] = &planes.colours;
        for plane in [&planes.light, blue, red] {
            assert!(plane.iter().all(|&value| value == plane[0]));
        }
        (planes.light[0], blue[0], red[0])
    }

    #[test]
    fn colours_are_those_of_the_standard() {
        assert_eq!(one([0, 0, 0, 0], Order::Rgba), (16, 128, 128));
        assert_eq!(one([255, 255, 255, 0], Order::Rgba), (235, 128, 128));
        assert_eq!(one([255, 0, 0, 9], Order::Rgba), (63, 102, 240));
        assert_eq!(one([255, 0, 0, 9], Order::Bgra), (32, 240, 118));
        assert_eq!(one([0, 255, 0, 9], Order::Rgba), (172, 42, 26));
    }
}
