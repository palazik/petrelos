// SPDX-License-Identifier: GPL-3.0-or-later
//! Reads Android packages and runs them: no unsafe code, no files, no network. What an app sees of the
//! world is what the host gives it through [`App`].
#![forbid(unsafe_code)]
mod archive;
mod bridge;
mod dex;
mod film;
mod image;
mod manifest;
mod net;
mod res;
mod store;
mod system;
mod vm;
mod wish;

pub use bridge::{Answer, Ask, Bridge, Handle, Reply, Start, kinds};
pub use image::Picture;
pub use manifest::{Apk, Info};
pub use net::{NET_WINDOW, NetAsk, NetFailure, NetNews};
pub use store::Store;
pub use vm::app::{App, Clock, Draw, Measure, Outline, Screen, Touch, draw_icon};
pub use wish::{Document, Opened, Wish};

use image::{about, encode, picture, picture_id};

pub type Error = String;
type Result<T> = std::result::Result<T, Error>;
const BAD: &str = "invalid or truncated input";

/// Reads numbers from bytes that may be anything.
trait Read {
    fn part(&self, i: usize, n: usize) -> Result<&[u8]>;

    fn byte(&self, i: usize) -> Result<u8> {
        Ok(self.part(i, 1)?[0])
    }

    fn word(&self, i: usize) -> Result<usize> {
        Ok(u16::from_le_bytes(self.part(i, 2)?.try_into().map_err(|_| BAD)?) as usize)
    }

    fn int(&self, i: usize) -> Result<usize> {
        Ok(u32::from_le_bytes(self.part(i, 4)?.try_into().map_err(|_| BAD)?) as usize)
    }
}

impl Read for [u8] {
    fn part(&self, i: usize, n: usize) -> Result<&[u8]> {
        self.get(i..i.checked_add(n).ok_or(BAD)?)
            .ok_or_else(|| BAD.into())
    }
}
