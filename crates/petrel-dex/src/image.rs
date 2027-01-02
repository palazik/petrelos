// SPDX-License-Identifier: GPL-3.0-or-later
//! Pictures, and the files that they come from.
use crate::Result;
use crate::film::{Film, Gif};
use image_webp::WebPDecoder;
use std::io::Cursor;
use std::sync::Arc;
use zune_jpeg::JpegDecoder;
use zune_jpeg::zune_core::bytestream::ZCursor;
use zune_jpeg::zune_core::colorspace::ColorSpace;
use zune_jpeg::zune_core::options::DecoderOptions;

/// Pixels as red, green, blue and opacity. Two pictures with the same identity are the same.
#[derive(Clone, Debug)]
pub struct Picture {
    pub identity: u64,
    pub width: u32,
    pub height: u32,
    pub rgba: Arc<[u8]>,
}

/// The most pixels that a picture from a file may have, and the longest side. Apps read photos from
/// cameras, mostly much smaller than they are.
pub(crate) const MOST: u64 = 64 << 20;
const SIDE: usize = 32_768;

pub(crate) fn picture_id() -> u64 {
    use std::sync::atomic::{AtomicU64, Ordering};
    static NEXT: AtomicU64 = AtomicU64::new(1);
    NEXT.fetch_add(1, Ordering::Relaxed)
}

/// What a file says of its picture before it is read.
pub(crate) struct About {
    pub width: u32,
    pub height: u32,
    pub kind: &'static str,
    /// Whether there are more pictures after the first.
    pub moving: bool,
}

const DAMAGED: &str = "the picture is damaged";
const LARGE: &str = "the picture is too large";

/// Pixels as they are in a file, with one to four bytes for each.
struct Raw {
    width: u32,
    height: u32,
    channels: usize,
    bytes: Vec<u8>,
}

pub(crate) fn is_webp(data: &[u8]) -> bool {
    data.starts_with(b"RIFF") && data.get(8..12) == Some(b"WEBP")
}

fn fits(width: u32, height: u32) -> Result<()> {
    if u64::from(width) * u64::from(height) > MOST {
        return Err(LARGE.into());
    }
    Ok(())
}

pub(crate) fn about(data: &[u8]) -> Result<About> {
    let (size, kind, moving) = match data {
        [0x89, b'P', b'N', b'G', ..] => {
            let reader = png(data)?;
            (reader.info().size(), "image/png", false)
        }
        [0xff, 0xd8, ..] => {
            let size = jpeg(data)?.dimensions().ok_or(DAMAGED)?;
            ((size.0 as u32, size.1 as u32), "image/jpeg", false)
        }
        [b'G', b'I', b'F', ..] => {
            let film = Gif::open(data.to_vec())?;
            (film.size(), "image/gif", film.times().len() > 1)
        }
        _ if is_webp(data) => {
            let decoder = webp(data)?;
            (decoder.dimensions(), "image/webp", decoder.num_frames() > 1)
        }
        _ => return Err("no such pictures are known".into()),
    };
    Ok(About {
        width: size.0,
        height: size.1,
        kind,
        moving,
    })
}

fn png(data: &[u8]) -> Result<png::Reader<Cursor<&[u8]>>> {
    let limits = png::Limits {
        bytes: MOST as usize * 4,
    };
    let mut decoder = png::Decoder::new_with_limits(Cursor::new(data), limits);
    decoder.set_ignore_text_chunk(true);
    decoder.set_transformations(png::Transformations::normalize_to_color8());
    decoder.read_info().map_err(|e| e.to_string())
}

fn jpeg(data: &[u8]) -> Result<JpegDecoder<ZCursor<&[u8]>>> {
    let options = DecoderOptions::default()
        .jpeg_set_out_colorspace(ColorSpace::RGB)
        .set_max_width(SIDE)
        .set_max_height(SIDE);
    let mut decoder = JpegDecoder::new_with_options(ZCursor::new(data), options);
    decoder.decode_headers().map_err(|e| e.to_string())?;
    Ok(decoder)
}

fn webp(data: &[u8]) -> Result<WebPDecoder<Cursor<&[u8]>>> {
    WebPDecoder::new(Cursor::new(data)).map_err(|e| e.to_string())
}

fn raw(data: &[u8]) -> Result<Raw> {
    if data.starts_with(&[0xff, 0xd8]) {
        let mut decoder = jpeg(data)?;
        let (width, height) = decoder.dimensions().ok_or(DAMAGED)?;
        fits(width as u32, height as u32)?;
        let bytes = decoder.decode().map_err(|e| e.to_string())?;
        return Ok(Raw {
            width: width as u32,
            height: height as u32,
            channels: 3,
            bytes,
        });
    }
    if data.starts_with(b"GIF") {
        let mut film = Gif::open(data.to_vec())?;
        let (width, height) = film.size();
        let bytes = film.next()?.to_vec();
        return Ok(Raw {
            width,
            height,
            channels: 4,
            bytes,
        });
    }
    if is_webp(data) {
        let mut decoder = webp(data)?;
        let (width, height) = decoder.dimensions();
        fits(width, height)?;
        decoder.set_memory_limit(MOST as usize * 4);
        let mut bytes = vec![0; decoder.output_buffer_size().ok_or(LARGE)?];
        if decoder.is_animated() {
            decoder.read_frame(&mut bytes).map(|_| ())
        } else {
            decoder.read_image(&mut bytes)
        }
        .map_err(|e| e.to_string())?;
        return Ok(Raw {
            width,
            height,
            channels: if decoder.has_alpha() { 4 } else { 3 },
            bytes,
        });
    }
    if !data.starts_with(b"\x89PNG") {
        return Err("no such pictures are known".into());
    }
    let mut reader = png(data)?;
    let (width, height) = reader.info().size();
    fits(width, height)?;
    let mut bytes = vec![0; reader.output_buffer_size().ok_or(LARGE)?];
    let info = reader.next_frame(&mut bytes).map_err(|e| e.to_string())?;
    bytes.truncate(info.buffer_size());
    Ok(Raw {
        width,
        height,
        channels: info.color_type.samples(),
        bytes,
    })
}

/// Pixels with any number of bytes as red, green, blue and opacity.
pub(crate) fn rgba(bytes: &[u8], channels: usize) -> Vec<u8> {
    let mut out = Vec::with_capacity(bytes.len() / channels.max(1) * 4);
    for p in bytes.chunks_exact(channels.max(1)) {
        out.extend_from_slice(&match *p {
            [r, g, b, a] => [r, g, b, a],
            [r, g, b] => [r, g, b, 255],
            [v, a] => [v, v, v, a],
            [v, ..] => [v, v, v, 255],
            [] => [0; 4],
        });
    }
    out
}

/// Reads a picture, with each side as many times smaller as `part` says.
pub(crate) fn picture(data: &[u8], part: u32) -> Result<Picture> {
    let raw = raw(data)?;
    let (wide, high, n) = (raw.width as usize, raw.height as usize, raw.channels);
    if raw.bytes.len() < wide * high * n || wide == 0 || high == 0 {
        return Err(DAMAGED.into());
    }
    let (across, down) = (
        (part.max(1) as usize).min(wide),
        (part.max(1) as usize).min(high),
    );
    let (width, height) = (wide / across, high / down);
    if (across, down) == (1, 1) {
        return Ok(Picture {
            identity: picture_id(),
            width: raw.width,
            height: raw.height,
            rgba: rgba(&raw.bytes, n).into(),
        });
    }
    let mut out = Vec::with_capacity(width * height * 4);
    let mut sums = vec![[0u32; 4]; width];
    let clear = n % 2 == 0;
    for y in 0..height {
        sums.fill([0; 4]);
        for row in raw.bytes[y * down * wide * n..].chunks(wide * n).take(down) {
            for (sum, box_) in sums.iter_mut().zip(row.chunks_exact(across * n)) {
                for p in box_.chunks_exact(n) {
                    // What is not seen has no say in the colour.
                    let a = if clear { u32::from(p[n - 1]) } else { 1 };
                    for c in 0..3 {
                        sum[c] += u32::from(p[if n < 3 { 0 } else { c }]) * a;
                    }
                    sum[3] += a;
                }
            }
        }
        for [r, g, b, a] in &sums {
            let of = (*a).max(1);
            let solid = if clear {
                a / (across * down) as u32
            } else {
                255
            };
            out.extend_from_slice(&[(r / of) as u8, (g / of) as u8, (b / of) as u8, solid as u8]);
        }
    }
    Ok(Picture {
        identity: picture_id(),
        width: width as u32,
        height: height as u32,
        rgba: out.into(),
    })
}

/// A picture as a PNG file.
pub(crate) fn encode(picture: &Picture) -> Result<Vec<u8>> {
    let mut out = vec![];
    let mut encoder = png::Encoder::new(&mut out, picture.width, picture.height);
    encoder.set_color(png::ColorType::Rgba);
    encoder
        .write_header()
        .and_then(|mut writer| writer.write_image_data(&picture.rgba))
        .map_err(|e| e.to_string())?;
    Ok(out)
}

#[test]
fn a_picture_survives_a_file() {
    let one = Picture {
        identity: 0,
        width: 2,
        height: 1,
        rgba: vec![1, 2, 3, 4, 5, 6, 7, 255].into(),
    };
    let file = encode(&one).unwrap();
    assert_eq!(picture(&file, 1).unwrap().rgba, one.rgba);
    for end in 0..file.len() {
        let _ = picture(&file[..end], 1);
    }
}

#[test]
fn photos_are_read_smaller() {
    let file = include_bytes!("../tests/pictures/photo.jpg");
    let found = about(file).unwrap();
    assert_eq!((found.width, found.height), (40, 24));
    assert_eq!((found.kind, found.moving), ("image/jpeg", false));
    let whole = picture(file, 1).unwrap();
    assert!(whole.rgba[3] == 255 && whole.rgba[0] < 12 && whole.rgba[4 * 40 * 23] > 243);
    let small = picture(file, 5).unwrap();
    assert_eq!((small.width, small.height), (8, 4));
    assert!(small.rgba[0] > whole.rgba[0] && small.rgba[0] < 40);
    for end in 0..file.len() {
        let _ = picture(&file[..end], 2);
    }
}
