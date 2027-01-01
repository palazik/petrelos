// SPDX-License-Identifier: GPL-3.0-or-later
//! Pictures: PNG, JPEG and WebP are read for the screen, and the lines of a drawing become PNG.

use std::io::{Cursor, Read};

use image_webp::WebPDecoder;
use petrel_shell::{Drawing, Photo};
use png::{BitDepth, ColorType, Compression, Decoder, Encoder, Limits, Transformations};
use zune_jpeg::JpegDecoder;
use zune_jpeg::zune_core::bytestream::ZCursor;
use zune_jpeg::zune_core::colorspace::ColorSpace;
use zune_jpeg::zune_core::options::DecoderOptions;

const SIGNATURE: &[u8] = b"\x89PNG\r\n\x1A\n";
const JPEG: &[u8] = b"\xFF\xD8\xFF";

const LARGE: &str = "the picture is too large to show";
const DAMAGED: &str = "the picture is damaged";

/// The largest file, and the most pixels. A picture takes four bytes for each of them while it is
/// read.
const MOST_BYTES: u64 = 128 << 20;
const MOST_PIXELS: u64 = 64_000_000;
const MOST_SIDE: usize = 32_768;

/// How many pixels a drawing gets for each point.
const FINE: f32 = 3.0;

type Result<T> = std::result::Result<T, String>;

/// Whether a file begins like a picture that can be read.
pub fn is_one(start: &[u8]) -> bool {
    start.starts_with(SIGNATURE) || start.starts_with(JPEG) || is_webp(start)
}

fn is_webp(start: &[u8]) -> bool {
    start.starts_with(b"RIFF") && start.get(8..12) == Some(b"WEBP")
}

/// Reads a picture that begins with `start`, small enough for the screen. Also returns its real size.
pub fn read(mut start: Vec<u8>, rest: impl Read, size: u64) -> Result<(Photo, (u32, u32))> {
    if size > MOST_BYTES {
        return Err(LARGE.to_owned());
    }
    let more = size.saturating_sub(start.len() as u64);
    rest.take(more)
        .read_to_end(&mut start)
        .map_err(|error| error.to_string())?;
    let raw = unpack(start, MOST_PIXELS)?;
    let (small, pixels) = raw.shrink((Photo::MOST, Photo::MOST));
    let photo = Photo::new(small, pixels).ok_or("the picture has no pixels")?;
    Ok((photo, raw.size))
}

/// How large a picture is, how large it was made, and red, green, blue and opacity of each pixel.
pub type Small = ((u32, u32), (u32, u32), Vec<u8>);

/// Reads a picture that came from anywhere, to show it in a box of `most` pixels.
pub fn read_small(file: Vec<u8>, most: (u32, u32)) -> Result<Small> {
    let raw = unpack(file, MOST_PIXELS / 2)?;
    let (small, pixels) = raw.shrink(most);
    Ok((raw.size, small, pixels))
}

/// Pixels as they come out of a file.
struct Raw {
    size: (u32, u32),
    pixels: Vec<u8>,
    /// Bytes for each pixel: grey, grey and opacity, three colours, or those and opacity.
    channels: usize,
    row: usize,
}

fn unpack(file: Vec<u8>, most: u64) -> Result<Raw> {
    if file.starts_with(JPEG) {
        return unpack_jpeg(file, most);
    }
    if is_webp(&file) {
        return unpack_webp(file, most);
    }
    let broken = |error: png::DecodingError| match error {
        png::DecodingError::LimitsExceeded => LARGE.to_owned(),
        _ => DAMAGED.to_owned(),
    };
    let limits = Limits {
        bytes: most as usize * 4,
    };
    let mut decoder = Decoder::new_with_limits(Cursor::new(file), limits);
    // Words in the file are not shown, and may be long.
    decoder.set_ignore_text_chunk(true);
    decoder.set_transformations(Transformations::normalize_to_color8());
    let mut reader = decoder.read_info().map_err(broken)?;
    let size = reader.info().size();
    if u64::from(size.0) * u64::from(size.1) > most {
        return Err(LARGE.to_owned());
    }
    let mut pixels = vec![0; reader.output_buffer_size().ok_or(LARGE)?];
    let info = reader.next_frame(&mut pixels).map_err(broken)?;
    Ok(Raw {
        size,
        pixels,
        channels: info.color_type.samples(),
        row: info.line_size,
    })
}

fn unpack_jpeg(file: Vec<u8>, most: u64) -> Result<Raw> {
    let options = DecoderOptions::default()
        .jpeg_set_out_colorspace(ColorSpace::RGB)
        .set_max_width(MOST_SIDE)
        .set_max_height(MOST_SIDE);
    let mut decoder = JpegDecoder::new_with_options(ZCursor::new(file), options);
    decoder.decode_headers().map_err(|_| DAMAGED)?;
    let (width, height) = decoder.dimensions().ok_or(DAMAGED)?;
    if width as u64 * height as u64 > most {
        return Err(LARGE.to_owned());
    }
    let pixels = decoder.decode().map_err(|_| DAMAGED)?;
    if pixels.len() != width * height * 3 {
        return Err(DAMAGED.to_owned());
    }
    Ok(Raw {
        size: (width as u32, height as u32),
        pixels,
        channels: 3,
        row: width * 3,
    })
}

/// Of a moving picture, only the first one.
fn unpack_webp(file: Vec<u8>, most: u64) -> Result<Raw> {
    let mut decoder = WebPDecoder::new(Cursor::new(file)).map_err(|_| DAMAGED)?;
    let size = decoder.dimensions();
    if u64::from(size.0) * u64::from(size.1) > most {
        return Err(LARGE.to_owned());
    }
    decoder.set_memory_limit(most as usize * 4);
    let channels = if decoder.has_alpha() { 4 } else { 3 };
    let mut pixels = vec![0; decoder.output_buffer_size().ok_or(LARGE)?];
    let read = if decoder.is_animated() {
        decoder.read_frame(&mut pixels).map(|_| ())
    } else {
        decoder.read_image(&mut pixels)
    };
    read.map_err(|_| DAMAGED)?;
    Ok(Raw {
        size,
        row: size.0 as usize * channels,
        pixels,
        channels,
    })
}

impl Raw {
    fn at(&self, x: usize, y: usize) -> [u32; 3] {
        let p = &self.pixels[y * self.row + x * self.channels..][..self.channels];
        let (color, alpha) = match *p {
            [grey] => ([grey; 3], 255),
            [grey, alpha] => ([grey; 3], alpha),
            [r, g, b] => ([r, g, b], 255),
            [r, g, b, alpha, ..] => ([r, g, b], alpha),
            [] => ([0; 3], 0),
        };
        // What can be seen through lies on white paper.
        let alpha = u32::from(alpha);
        color.map(|c| (u32::from(c) * alpha + 255 * (255 - alpha)) / 255)
    }

    /// Makes a picture small enough for a box. Each new pixel is the average of those it covers.
    fn shrink(&self, most: (u32, u32)) -> ((u32, u32), Vec<u8>) {
        let (width, height) = self.size;
        let (w, h) = fit(self.size, most);
        let span = |i: u32, new: u32, old: u32| {
            let edge = |i: u32| (u64::from(i) * u64::from(old) / u64::from(new)) as usize;
            edge(i)..edge(i + 1).max(edge(i) + 1)
        };
        let mut out = Vec::with_capacity(w as usize * h as usize * 4);
        for y in 0..h {
            let rows = span(y, h, height);
            for x in 0..w {
                let columns = span(x, w, width);
                let mut sum = [0_u32; 3];
                for y in rows.clone() {
                    for x in columns.clone() {
                        let color = self.at(x, y);
                        for (sum, color) in sum.iter_mut().zip(color) {
                            *sum += color;
                        }
                    }
                }
                let count = (rows.len() * columns.len()) as u32;
                out.extend(sum.map(|sum| ((sum + count / 2) / count) as u8));
                out.push(255);
            }
        }
        ((w, h), out)
    }
}

/// The largest size of the same shape that is in a box, and not larger than it was.
fn fit((width, height): (u32, u32), most: (u32, u32)) -> (u32, u32) {
    let (w, h) = (u64::from(width.max(1)), u64::from(height.max(1)));
    let (most_w, most_h) = (u64::from(most.0), u64::from(most.1));
    if w <= most_w && h <= most_h {
        return (width, height);
    }
    // Whichever side is further over the edge decides.
    let (up, down) = if w * most_h > h * most_w {
        (most_w, w)
    } else {
        (most_h, h)
    };
    let side = |side: u64| (side * up / down).max(1) as u32;
    (side(w), side(h))
}

/// Draws lines as the shell does, and packs them as PNG.
pub fn draw(drawing: &Drawing) -> Result<Vec<u8>> {
    let side = |points: f32| (points * FINE).round().clamp(1.0, 8192.0) as usize;
    let (width, height) = (side(drawing.width), side(drawing.height));
    let byte = |c: f32| (c.clamp(0.0, 1.0) * 255.0).round() as u8;
    let paper = [0, 1, 2].map(|i| byte(drawing.paper[i]));
    let mut pixels = paper.repeat(width * height);
    for line in &drawing.lines {
        let half = (line.width * FINE / 2.0).max(0.4);
        let (ax, ay) = (line.from.0 * FINE, line.from.1 * FINE);
        let (bx, by) = (line.to.0 * FINE, line.to.1 * FINE);
        if ![half, ax, ay, bx, by].iter().all(|v| v.is_finite()) {
            continue;
        }
        let span = |a: f32, b: f32, most: usize| {
            let low = (a.min(b) - half - 1.0).floor().clamp(0.0, most as f32);
            let high = (a.max(b) + half + 1.0).ceil().clamp(0.0, most as f32);
            low as usize..high as usize
        };
        let (dx, dy) = (bx - ax, by - ay);
        let long = (dx * dx + dy * dy).max(1e-4);
        for y in span(ay, by, height) {
            for x in span(ax, bx, width) {
                let (px, py) = (x as f32 + 0.5 - ax, y as f32 + 0.5 - ay);
                let t = ((px * dx + py * dy) / long).clamp(0.0, 1.0);
                let away = (px - dx * t).hypot(py - dy * t);
                let cover = (0.5 + half - away).clamp(0.0, 1.0) * line.color[3];
                if cover > 0.0 {
                    let at = (y * width + x) * 3;
                    for (c, pixel) in pixels[at..at + 3].iter_mut().enumerate() {
                        let old = f32::from(*pixel) / 255.0;
                        *pixel = byte(old + (line.color[c] - old) * cover);
                    }
                }
            }
        }
    }
    pack((width as u32, height as u32), &pixels)
}

/// A PNG file of pixels in red, green and blue.
pub fn pack((width, height): (u32, u32), pixels: &[u8]) -> Result<Vec<u8>> {
    let mut file = Vec::new();
    let mut encoder = Encoder::new(&mut file, width, height);
    encoder.set_color(ColorType::Rgb);
    encoder.set_depth(BitDepth::Eight);
    encoder.set_compression(Compression::Fast);
    let mut writer = encoder.write_header().map_err(|error| error.to_string())?;
    writer
        .write_image_data(pixels)
        .and_then(|()| writer.finish())
        .map_err(|error| error.to_string())?;
    Ok(file)
}
