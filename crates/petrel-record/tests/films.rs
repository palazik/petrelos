// SPDX-License-Identifier: GPL-3.0-or-later
//! Whole films. If ffmpeg is there, it has to see exactly what the encoder thinks that it does.

use std::io::{Cursor, Write};
use std::process::{Command, Stdio};
use std::time::Duration;

use petrel_record::{Movie, Order};

const WIDE: usize = 150;
const HIGH: usize = 214;
const COUNT: usize = 40;

/// Letters that run up and to the side, a card that comes in, noise, and a colour that changes.
fn picture(i: usize) -> Vec<u8> {
    let mut pixels = Vec::with_capacity(WIDE * HIGH * 4);
    let mut seed = 5 + i as u32;
    for y in 0..HIGH {
        for x in 0..WIDE {
            let (u, v) = match i {
                0..15 => (x, y + i * 7),
                15..25 => (x + (i - 15) * 5, y + 98),
                _ => (x + 45, y + 98),
            };
            let ink = (u / 3 * 7 + v / 5 * 13) % 11 < 4 && v % 20 < 13;
            let mut color = if ink { [20, 40, 60] } else { [240, 230, 220] };
            if y > 160 {
                color = [(i * 6) as u8, 90, 255 - (x as u8)];
            }
            if i > 20 && x > 90 && y < 60 {
                seed = seed.wrapping_mul(1_664_525).wrapping_add(1_013_904_223);
                color = [(seed >> 24) as u8, (seed >> 16) as u8, (seed >> 8) as u8];
            }
            pixels.extend(color);
            pixels.push(0);
        }
    }
    pixels
}

fn time(i: usize) -> Duration {
    Duration::from_millis(i as u64 * 130)
}

/// The film, and what a decoder should make of it.
fn film(threads: usize) -> (Vec<u8>, Vec<u8>) {
    let size = (WIDE as u32, HIGH as u32);
    let mut movie = Movie::new(Cursor::new(Vec::new()), size, Order::Rgba, threads).unwrap();
    let mut made = Vec::new();
    for i in 0..COUNT {
        movie.add(&picture(i), time(i)).unwrap();
        let encoder = movie.encoder();
        for (i, plane) in encoder.made().into_iter().enumerate() {
            let less = 1 + usize::from(i > 0);
            for row in plane
                .chunks(encoder.whole_size().0 / less)
                .take(HIGH / less)
            {
                made.extend_from_slice(&row[..WIDE / less]);
            }
        }
    }
    (movie.finish(time(COUNT)).unwrap().into_inner(), made)
}

#[test]
fn the_number_of_threads_changes_nothing() {
    assert!(film(1).0 == film(5).0);
}

#[test]
fn a_decoder_sees_what_the_encoder_thinks() {
    let (bytes, made) = film(3);
    let path = std::env::temp_dir().join(format!("petrel-film-{}.mp4", std::process::id()));
    std::fs::File::create(&path)
        .unwrap()
        .write_all(&bytes)
        .unwrap();
    let result = Command::new("ffmpeg")
        .args(["-v", "error", "-i"])
        .arg(&path)
        .args([
            "-fps_mode",
            "passthrough",
            "-pix_fmt",
            "yuv420p",
            "-f",
            "rawvideo",
            "-",
        ])
        .stdin(Stdio::null())
        .output();
    std::fs::remove_file(&path).unwrap();
    let Ok(output) = result else {
        eprintln!("skipped: there is no ffmpeg here");
        return;
    };
    let errors = String::from_utf8_lossy(&output.stderr);
    assert!(output.status.success() && errors.is_empty(), "{errors}");
    assert_eq!(output.stdout.len(), made.len());
    let size = WIDE * HIGH * 3 / 2;
    let wrong = output
        .stdout
        .chunks(size)
        .zip(made.chunks(size))
        .position(|(a, b)| a != b);
    assert_eq!(wrong, None, "the first picture that differs");
}

#[test]
fn a_film_that_nobody_ended_can_be_played() {
    let path = std::env::temp_dir().join(format!("petrel-cut-{}.mp4", std::process::id()));
    let file = std::fs::File::create(&path).unwrap();
    let size = (WIDE as u32, HIGH as u32);
    let mut movie = Movie::new(file, size, Order::Rgba, 1).unwrap();
    for i in 0..COUNT {
        movie.add(&picture(i), time(i)).unwrap();
    }
    drop(movie);
    let result = Command::new("ffprobe")
        .args(["-v", "error", "-count_frames", "-show_entries"])
        .args(["stream=nb_read_frames", "-of", "csv=p=0"])
        .arg(&path)
        .output();
    std::fs::remove_file(&path).unwrap();
    let Ok(output) = result else {
        eprintln!("skipped: there is no ffprobe here");
        return;
    };
    let errors = String::from_utf8_lossy(&output.stderr);
    assert!(output.status.success() && errors.is_empty(), "{errors}");
    // Only the last second of it is missing.
    let count: usize = String::from_utf8_lossy(&output.stdout)
        .trim()
        .parse()
        .unwrap();
    assert!((COUNT - 8..COUNT).contains(&count), "{count}");
}

#[test]
fn what_stays_costs_nothing_and_becomes_better() {
    let size = (WIDE as u32, HIGH as u32);
    let mut movie = Movie::new(Cursor::new(Vec::new()), size, Order::Rgba, 2).unwrap();
    // Too much at once: every picture is another one, 200 times a second.
    for i in 0..60 {
        let at = Duration::from_millis(i as u64 * 5);
        movie.add(&picture(i % 40), at).unwrap();
    }
    assert!(movie.is_coarse());
    let before = movie.encoder().made().map(<[u8]>::to_vec);
    movie.refine(Duration::from_millis(500)).unwrap();
    assert!(!movie.is_coarse());
    let source = movie.encoder().source();
    let wrong = |made: &[u8]| -> u32 {
        let pairs = source[0].iter().zip(made);
        pairs.map(|(a, b)| u32::from(a.abs_diff(*b))).sum()
    };
    let (after, before) = (wrong(movie.encoder().made()[0]), wrong(&before[0]));
    assert!(after * 3 < before * 2, "{after}, and {before} before");
    let bytes = movie.bytes();
    for i in 0..10 {
        let at = Duration::from_millis(600 + i * 10);
        movie.add(&picture(19), at).unwrap();
    }
    let each = (movie.bytes() - bytes) / 10;
    assert!(each < 100, "{each} bytes for nothing new");
}
