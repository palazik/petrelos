// SPDX-License-Identifier: GPL-3.0-or-later
//! Films made-up pictures, lets ffmpeg decode them, and compares: every pixel has to be exactly what
//! the encoder thinks that a decoder gets. Also tells how fast it is and how close to the real
//! pictures.
//!
//!   cargo run --release -p petrel-record --example check -- FOLDER \
//!     [threads=4] [width=720] [height=1584] [only=scroll] [count=120]

use std::error::Error;
use std::fs::File;
use std::io::Read;
use std::path::Path;
use std::process::{Command, Stdio};
use std::time::{Duration, Instant};

use petrel_record::{Encoder, Movie, Order};

/// Something like a page of text with coloured cards on a soft ground, much higher than the screen.
struct Page {
    wide: usize,
    high: usize,
    pixels: Vec<u8>,
}

fn random(seed: &mut u32) -> u32 {
    *seed ^= *seed << 13;
    *seed ^= *seed >> 17;
    *seed ^= *seed << 5;
    *seed
}

impl Page {
    fn new(wide: usize, high: usize) -> Self {
        let mut pixels = Vec::with_capacity(wide * high * 4);
        for y in 0..high {
            for x in 0..wide {
                let (u, v) = (x as f32 / wide as f32, y as f32 / 1600.0);
                let wave = (u * 5.0 + v * 3.0).sin() * 18.0;
                let color = [60.0 + 50.0 * u + wave, 110.0 + wave, 150.0 - 40.0 * u];
                pixels.extend(color.map(|c| c as u8));
                pixels.push(255);
            }
        }
        let mut page = Self { wide, high, pixels };
        let mut seed = 99;
        for card in 0..high / 180 {
            let top = card * 180 + 20;
            page.fill((24, top), (wide - 48, 150), [244, 247, 246]);
            let tint = random(&mut seed);
            let tint = [tint as u8, (tint >> 8) as u8, (tint >> 16) as u8];
            page.fill((44, top + 30), (90, 90), tint);
            for line in 0..5 {
                let (mut x, y) = (160, top + 18 + line * 24);
                while x < wide - 80 {
                    // Letters: a few thin strokes.
                    let shape = random(&mut seed);
                    for stroke in 0..3 {
                        let at = (shape >> (stroke * 4)) as usize;
                        page.fill((x + at % 8, y), (2, 13), [20, 40, 50]);
                        page.fill((x, y + at % 12), (9, 1), [70, 90, 100]);
                    }
                    x += if shape.is_multiple_of(6) { 20 } else { 12 };
                }
            }
        }
        page
    }

    fn fill(&mut self, (x, y): (usize, usize), (w, h): (usize, usize), color: [u8; 3]) {
        for row in y..(y + h).min(self.high) {
            for pixel in self.pixels[(row * self.wide + x) * 4..][..w * 4].chunks_exact_mut(4) {
                pixel[..3].copy_from_slice(&color);
            }
        }
    }

    fn cut(&self, from: usize, high: usize) -> &[u8] {
        &self.pixels[from * self.wide * 4..][..high * self.wide * 4]
    }
}

/// How often something moves: 60 times a second.
fn time(i: usize) -> Duration {
    Duration::from_micros(i as u64 * 1_000_000 / 60)
}

fn draw(kind: &str, i: usize, page: &Page, high: usize, out: &mut Vec<u8>) {
    let t = (i as f32 / 120.0).min(1.0);
    out.clear();
    match kind {
        "still" => {
            out.extend_from_slice(page.cut(0, high));
            // Only a clock changes.
            let on = if i.is_multiple_of(2) { 250 } else { 10 };
            for row in 20..40 {
                out[(row * page.wide + 40) * 4..][..160].fill(on);
            }
        }
        "scroll" => {
            // It slows down as after a flick. The top stays where it is.
            let far = (1.0 - (1.0 - t).powi(3)) * 2200.0;
            out.extend_from_slice(page.cut(far as usize, high));
            out[..100 * page.wide * 4].fill(240);
        }
        "fade" => {
            let pixels = page.cut(0, high);
            out.extend(pixels.iter().map(|&c| (f32::from(c) * (1.0 - t)) as u8));
        }
        "zoom" => {
            let size = 1.0 + t * 1.5;
            for y in 0..high {
                let row = (y as f32 / size) as usize * page.wide;
                for x in 0..page.wide {
                    let at = (row + (x as f32 / size) as usize) * 4;
                    out.extend_from_slice(&page.pixels[at..at + 4]);
                }
            }
        }
        _ => {
            let mut seed = 77 + i as u32;
            for _ in 0..high * page.wide {
                out.extend_from_slice(&random(&mut seed).to_ne_bytes());
            }
        }
    }
}

/// In decibels. 99 if nothing differs.
fn close(a: &[u8], b: &[u8]) -> f64 {
    let pairs = a.iter().zip(b);
    let sum: u64 = pairs.map(|(a, b)| u64::from(a.abs_diff(*b)).pow(2)).sum();
    if sum == 0 {
        return 99.0;
    }
    10.0 * (255.0 * 255.0 * a.len() as f64 / sum as f64).log10()
}

fn main() -> Result<(), Box<dyn Error>> {
    let mut arguments = std::env::args().skip(1);
    let folder = arguments.next().ok_or("a folder is missing")?;
    let (mut threads, mut wide, mut high) = (4, 720_usize, 1584_usize);
    let (mut only, mut count) = (None, 120_usize);
    for word in arguments {
        match word.split_once('=') {
            Some(("threads", value)) => threads = value.parse()?,
            Some(("width", value)) => wide = value.parse()?,
            Some(("height", value)) => high = value.parse()?,
            Some(("count", value)) => count = value.parse()?,
            Some(("only", value)) => only = Some(value.to_owned()),
            _ => return Err(format!("unknown: {word}").into()),
        }
    }
    std::fs::create_dir_all(&folder)?;
    let page = Page::new(wide, high + 2400);
    let size = (wide as u32, high as u32);
    println!("{wide}x{high}, {threads} threads, {count} pictures each");
    for kind in ["still", "scroll", "fade", "zoom", "noise"] {
        if only.as_ref().is_some_and(|only| only != kind) {
            continue;
        }
        let path = Path::new(&folder).join(format!("{kind}.mp4"));
        let mut movie = Movie::new(File::create(&path)?, size, Order::Rgba, threads)?;
        let (mut pixels, mut times, mut made) = (Vec::new(), Vec::new(), Vec::new());
        let (mut light, mut least) = (0.0, f64::MAX);
        for i in 0..count {
            draw(kind, i, &page, high, &mut pixels);
            let start = Instant::now();
            movie.add(&pixels, time(i))?;
            times.push(start.elapsed());
            let encoder = movie.encoder();
            let now = close(encoder.source()[0], encoder.made()[0]);
            light += now / count as f64;
            least = least.min(now);
            made.push(cropped(encoder, (wide, high)));
        }
        let bytes = movie.bytes();
        movie.finish(time(count))?;

        let mut decoder = Command::new("ffmpeg")
            .args(["-v", "error", "-xerror", "-i"])
            .arg(&path)
            .args(["-fps_mode", "passthrough", "-pix_fmt", "yuv420p"])
            .args(["-f", "rawvideo", "-"])
            .stdout(Stdio::piped())
            .spawn()?;
        let mut stream = decoder.stdout.take().ok_or("no output")?;
        let mut picture = vec![0; wide * high * 3 / 2];
        for (i, made) in made.iter().enumerate() {
            stream.read_exact(&mut picture)?;
            if picture != *made {
                return Err(format!("{kind}: picture {i} is not what it should be").into());
            }
        }
        if stream.read(&mut picture)? != 0 || !decoder.wait()?.success() {
            return Err(format!("{kind}: more came out, or there was an error").into());
        }
        let first = times.remove(0);
        times.sort();
        let all: Duration = times.iter().sum();
        println!(
            "{kind:>6}: exact. {:5.2} ms each ({:5.2} at most, the first {:5.2}), {:5.1} Mbit/s, \
             PSNR {light:.1} dB, at least {least:.1}",
            all.as_secs_f64() * 1000.0 / times.len() as f64,
            times[times.len() - 1].as_secs_f64() * 1000.0,
            first.as_secs_f64() * 1000.0,
            bytes as f64 * 8.0 / 1e6 / time(count).as_secs_f64(),
        );
    }
    Ok(())
}

/// What the encoder made, without what is there only to fill the last macroblocks.
fn cropped(encoder: &Encoder, (wide, high): (usize, usize)) -> Vec<u8> {
    let whole = encoder.whole_size().0;
    let mut all = Vec::with_capacity(wide * high * 3 / 2);
    for (i, plane) in encoder.made().into_iter().enumerate() {
        let less = if i == 0 { 1 } else { 2 };
        for row in plane.chunks(whole / less).take(high / less) {
            all.extend_from_slice(&row[..wide / less]);
        }
    }
    all
}
