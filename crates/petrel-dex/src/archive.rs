// SPDX-License-Identifier: GPL-3.0-or-later
//! The files in a package. Each one is unpacked when it is asked for.
use crate::{BAD, Read, Result};
use std::collections::BTreeMap;

/// No file may be larger than this when unpacked.
const MOST: usize = 64 << 20;
/// Nor all of them together.
const ALL: usize = 256 << 20;

struct Entry {
    at: usize,
    packed: usize,
    size: usize,
    method: usize,
    crc: u32,
}

#[derive(Default)]
pub(crate) struct Archive {
    bytes: Vec<u8>,
    entries: BTreeMap<String, Entry>,
}

pub(crate) fn crc32(bytes: &[u8]) -> u32 {
    const TABLE: [u32; 256] = {
        let mut table = [0; 256];
        let mut i = 0;
        while i < 256 {
            let mut crc = i as u32;
            let mut j = 0;
            while j < 8 {
                crc = if crc & 1 == 0 {
                    crc >> 1
                } else {
                    (crc >> 1) ^ 0xedb88320
                };
                j += 1
            }
            table[i] = crc;
            i += 1;
        }
        table
    };
    !bytes.iter().fold(u32::MAX, |crc, b| {
        (crc >> 8) ^ TABLE[(crc as u8 ^ b) as usize]
    })
}

impl Archive {
    pub fn read(bytes: Vec<u8>) -> Result<Self> {
        let b = &bytes[..];
        let end = (b.len().saturating_sub(65557)..b.len().saturating_sub(21))
            .rev()
            .find(|&p| b.int(p) == Ok(0x06054b50) && b.word(p + 20) == Ok(b.len() - p - 22))
            .ok_or("missing ZIP directory")?;
        let mut p = b.int(end + 16)?;
        if b.int(end + 4)? != 0
            || b.word(end + 8)? != b.word(end + 10)?
            || p + b.int(end + 12)? != end
        {
            return Err("invalid or split ZIP directory".into());
        }
        let mut entries = BTreeMap::new();
        let mut left = ALL;
        for _ in 0..b.word(end + 10)? {
            if b.int(p)? != 0x02014b50 || b.word(p + 8)? & 1 != 0 {
                return Err("invalid or encrypted ZIP".into());
            }
            let n = b.word(p + 28)?;
            let name = std::str::from_utf8(b.part(p + 46, n)?).map_err(|_| BAD)?;
            let q = b.int(p + 42)?;
            if b.int(q)? != 0x04034b50
                || b.word(q + 8)? != b.word(p + 10)?
                || b.part(q + 30, b.word(q + 26)?)? != name.as_bytes()
            {
                return Err(BAD.into());
            }
            let entry = Entry {
                at: q + 30 + b.word(q + 26)? + b.word(q + 28)?,
                packed: b.int(p + 20)?,
                size: b.int(p + 24)?,
                method: b.word(p + 10)?,
                crc: b.int(p + 16)? as u32,
            };
            left = left
                .checked_sub(entry.size.saturating_add(n))
                .ok_or("APK too large")?;
            b.part(entry.at, entry.packed)?;
            if entries.insert(name.into(), entry).is_some() {
                return Err(BAD.into());
            }
            p += 46 + n + b.word(p + 30)? + b.word(p + 32)?;
        }
        if p != end {
            return Err(BAD.into());
        }
        Ok(Self { bytes, entries })
    }

    pub fn has(&self, name: &str) -> bool {
        self.entries.contains_key(name)
    }

    pub fn names(&self) -> impl Iterator<Item = &str> {
        self.entries.keys().map(String::as_str)
    }

    /// A file's bytes, if it is there and whole.
    pub fn file(&self, name: &str) -> Result<Vec<u8>> {
        let entry = self
            .entries
            .get(name)
            .ok_or_else(|| format!("the file {name} is missing"))?;
        if entry.size > MOST {
            return Err(format!("the file {name} is too large"));
        }
        let data = self.bytes.part(entry.at, entry.packed)?;
        let out = match entry.method {
            0 => data.to_vec(),
            8 => miniz_oxide::inflate::decompress_to_vec_with_limit(data, entry.size)
                .map_err(|_| "invalid deflate")?,
            m => return Err(format!("ZIP method {m} unsupported")),
        };
        if out.len() != entry.size {
            return Err(BAD.into());
        }
        if crc32(&out) != entry.crc {
            return Err(format!("bad ZIP checksum for {name}"));
        }
        Ok(out)
    }
}

#[test]
fn damaged_zip() {
    let data = include_bytes!("../../petrel-apk/tests/apps/Sample.apk");
    for i in 0..data.len() {
        assert!(Archive::read(data[..i].to_vec()).is_err());
    }
    let mut bad = data.to_vec();
    let q = 30 + bad.word(26).unwrap() + bad.word(28).unwrap();
    bad[q + 3] ^= 0x40;
    let whole = Archive::read(bad).unwrap();
    assert!(whole.file("AndroidManifest.xml").is_err());
}
