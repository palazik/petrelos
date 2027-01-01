// SPDX-License-Identifier: GPL-3.0-or-later
//! Pictures, and the files that they come from.
use crate::Result;
use std::sync::Arc;

/// Pixels as red, green, blue and opacity. Two pictures with the same identity are the same.
#[derive(Clone, Debug)]
pub struct Picture {
    pub identity: u64,
    pub width: u32,
    pub height: u32,
    pub rgba: Arc<[u8]>,
}

/// The most pixels that a picture from a file may have.
const MOST: u64 = 4 << 20;

pub(crate) fn picture_id() -> u64 {
    use std::sync::atomic::{AtomicU64, Ordering};
    static NEXT: AtomicU64 = AtomicU64::new(1);
    NEXT.fetch_add(1, Ordering::Relaxed)
}

/// Reads a picture.
pub(crate) fn picture(data: &[u8]) -> Result<Picture> {
    if !data.starts_with(b"\x89PNG") {
        let kind = match data {
            [0xff, 0xd8, ..] => "JPEG",
            [b'R', b'I', b'F', b'F', ..] => "WebP",
            [b'G', b'I', b'F', ..] => "GIF",
            _ => "such",
        };
        return Err(format!("{kind} pictures are not supported"));
    }
    let mut decoder = png::Decoder::new(std::io::Cursor::new(data));
    decoder.set_transformations(png::Transformations::normalize_to_color8());
    let mut reader = decoder.read_info().map_err(|e| e.to_string())?;
    let (width, height) = reader.info().size();
    if u64::from(width) * u64::from(height) > MOST {
        return Err("the picture is too large".into());
    }
    let size = reader
        .output_buffer_size()
        .ok_or("the picture is too large")?;
    let mut pixels = vec![0; size];
    let info = reader.next_frame(&mut pixels).map_err(|e| e.to_string())?;
    let mut rgba = Vec::with_capacity(width as usize * height as usize * 4);
    for p in pixels[..info.buffer_size()].chunks_exact(info.color_type.samples()) {
        rgba.extend_from_slice(&match *p {
            [r, g, b, a] => [r, g, b, a],
            [r, g, b] => [r, g, b, 255],
            [v, a] => [v, v, v, a],
            [v, ..] => [v, v, v, 255],
            [] => [0; 4],
        });
    }
    Ok(Picture {
        identity: picture_id(),
        width,
        height,
        rgba: rgba.into(),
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
    assert_eq!(picture(&file).unwrap().rgba, one.rgba);
    for end in 0..file.len() {
        let _ = picture(&file[..end]);
    }
    assert!(picture(b"\xff\xd8\xff").unwrap_err().contains("JPEG"));
}
