// SPDX-License-Identifier: GPL-3.0-or-later
//! Films what the screen shows: an encoder for H.264 and a writer for MP4, both our own, without
//! unsafe code and without any other library.
//!
//! It knows what an interface does. Most of it stays as it is, and the rest moves as a whole. A picture
//! comes only when something changed, with the time at which it did.

#![forbid(unsafe_code)]

mod bits;
mod coefficients;
mod encoder;
mod file;
mod picture;
mod slice;
mod transform;

use std::io::{self, Seek, Write};
use std::time::Duration;

pub use encoder::{COARSEST, Encoder, FINEST};
use file::{File, SECOND};
pub use picture::Order;

/// How coarse pictures are, unless there is too much in them.
const USUAL: u8 = 22;
/// A picture that needs none before it comes this often, so that a player can jump there.
const WHOLE: Duration = Duration::from_secs(4);
/// Bytes in a second for each million pixels. What needs more for longer becomes coarser.
const RATE: f64 = 4.5e6;

/// A film that is being made.
pub struct Movie<W> {
    encoder: Encoder,
    file: File<W>,
    order: Order,
    rate: f64,
    /// Bytes that were too many lately.
    debt: f64,
    quantizer: u8,
    /// When the first picture came, the last one, and the last whole one.
    times: Option<[Duration; 3]>,
    picture: Vec<u8>,
}

fn steps(time: Duration) -> u64 {
    (time.as_nanos() * u128::from(SECOND) / 1_000_000_000) as u64
}

impl<W: Write + Seek> Movie<W> {
    /// Width and height have to be even.
    pub fn new(out: W, size: (u32, u32), order: Order, threads: usize) -> io::Result<Self> {
        let encoder = Encoder::new(size, threads);
        let file = File::new(out, size, encoder.settings())?;
        let pixels = f64::from(size.0) * f64::from(size.1);
        Ok(Self {
            encoder,
            file,
            order,
            rate: RATE * pixels / 1e6,
            debt: 0.0,
            quantizer: USUAL,
            times: None,
            picture: Vec::new(),
        })
    }

    /// Adds a picture that is shown from `at` on. It has four bytes for each pixel, row by row.
    pub fn add(&mut self, pixels: &[u8], at: Duration) -> io::Result<()> {
        self.encode(Some(pixels), at)
    }

    /// Whether the last picture is coarser than it has to be, because there was so much before it.
    pub fn is_coarse(&self) -> bool {
        self.times.is_some() && self.quantizer > USUAL
    }

    /// Nothing comes for now: makes the last picture as good as it can be.
    pub fn refine(&mut self, at: Duration) -> io::Result<()> {
        self.debt = 0.0;
        self.encode(None, at)
    }

    fn encode(&mut self, pixels: Option<&[u8]>, at: Duration) -> io::Result<()> {
        let [first, last, whole_at] = self.times.unwrap_or([at; 3]);
        let passed = at.saturating_sub(last).as_secs_f64();
        self.debt = (self.debt - passed * self.rate).max(0.0);
        // Two steps for each tenth of a second that it is behind.
        let more = (self.debt / self.rate * 20.0) as u8;
        self.quantizer = (USUAL + more.min(COARSEST - USUAL)).min(COARSEST);
        let whole = self.times.is_none() || (pixels.is_some() && at - whole_at.min(at) >= WHOLE);
        self.picture.clear();
        let pixels = pixels.map(|pixels| (pixels, self.order));
        let whole = self
            .encoder
            .encode(pixels, self.quantizer, whole, &mut self.picture);
        self.debt += self.picture.len() as f64;
        self.times = Some([first, at.max(last), if whole { at } else { whole_at }]);
        let at = steps(at.saturating_sub(first));
        self.file.add(&self.picture, whole, at)
    }

    /// What makes the pictures, to check it.
    pub fn encoder(&self) -> &Encoder {
        &self.encoder
    }

    /// How large the file is so far.
    pub fn bytes(&self) -> u64 {
        self.file.bytes()
    }

    /// Ends the film. The last picture is there until `at`.
    pub fn finish(self, at: Duration) -> io::Result<W> {
        let first = self.times.map_or(at, |times| times[0]);
        self.file.finish(steps(at.saturating_sub(first)))
    }
}
