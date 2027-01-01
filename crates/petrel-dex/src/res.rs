// SPDX-License-Identifier: GPL-3.0-or-later
//! Binary XML and the table of an app's resources.
use crate::{BAD, Read, Result};
use std::collections::{BTreeMap, HashMap};
use std::sync::Arc;

pub(crate) type Name = Arc<str>;

/// The kinds of values that matter here, by Android's numbers.
pub(crate) mod kind {
    pub const REFERENCE: u8 = 1;
    pub const ATTRIBUTE: u8 = 2;
    pub const STRING: u8 = 3;
}

fn chunk(b: &[u8], p: usize) -> Result<&[u8]> {
    let h = b.word(p + 2)?;
    let n = b.int(p + 4)?;
    if h < 8 || h > n {
        return Err(BAD.into());
    }
    b.part(p, n)
}

fn string(pool: &[u8], i: usize) -> Result<String> {
    if i >= pool.int(8)? {
        return Err(BAD.into());
    }
    let mut p = pool.int(20)? + pool.int(pool.word(2)? + 4 * i)?;
    if pool.int(16)? & 256 != 0 {
        let mut len = 0;
        for _ in 0..2 {
            len = pool.byte(p)? as usize;
            p += 1;
            if len >= 128 {
                len = ((len & 127) << 8) + pool.byte(p)? as usize;
                p += 1
            }
        }
        Ok(String::from_utf8_lossy(pool.part(p, len)?).into_owned())
    } else {
        let mut n = pool.word(p)?;
        p += 2;
        if n >= 32768 {
            n = ((n & 32767) << 16) + pool.word(p)?;
            p += 2
        }
        if n > 1 << 20 {
            return Err(BAD.into());
        }
        let units = pool.part(p, n * 2)?.chunks_exact(2);
        let units: Vec<_> = units.map(|a| u16::from_le_bytes([a[0], a[1]])).collect();
        Ok(String::from_utf16_lossy(&units))
    }
}

/// A value as Android writes it: its kind, 32 bits, and the text if it is one.
#[derive(Clone, Debug, Default, PartialEq)]
pub(crate) struct Value {
    pub kind: u8,
    pub data: u32,
    pub text: Option<Name>,
}

impl Value {
    pub fn new(kind: u8, data: u32) -> Self {
        Self {
            kind,
            data,
            text: None,
        }
    }

    pub fn text(&self) -> &str {
        self.text.as_deref().unwrap_or_default()
    }
}

/// Texts that were looked up already. Each one counts against a limit.
struct Pool<'a> {
    bytes: &'a [u8],
    known: HashMap<usize, Name>,
    left: usize,
}

impl<'a> Pool<'a> {
    fn new(bytes: &'a [u8], left: usize) -> Self {
        Self {
            bytes,
            known: HashMap::new(),
            left,
        }
    }

    fn get(&mut self, i: usize) -> Result<Name> {
        if let Some(text) = self.known.get(&i) {
            return Ok(text.clone());
        }
        let text: Name = string(self.bytes, i)?.into();
        self.left = self
            .left
            .checked_sub(text.len() + 64)
            .ok_or("resource limit")?;
        self.known.insert(i, text.clone());
        Ok(text)
    }

    fn value(&mut self, b: &[u8], p: usize) -> Result<Value> {
        let kind = b.byte(p + 3)?;
        let data = b.int(p + 4)?;
        let text = (kind == kind::STRING).then(|| self.get(data)).transpose()?;
        Ok(Value {
            kind,
            data: data as u32,
            text,
        })
    }
}

pub(crate) struct Attribute {
    pub name: Name,
    /// The number of the attribute, or 0 if it has none.
    pub id: u32,
    /// Whether it belongs to a name space. Those without one are only called by their name.
    pub spaced: bool,
    /// As it is written in the source, if that was kept.
    pub raw: Option<Name>,
    pub value: Value,
}

pub(crate) enum Node {
    Open {
        name: Name,
        line: u32,
        attrs: Vec<Attribute>,
    },
    Text(Name),
    Close(Name),
}

/// A binary XML file as a list of its parts.
pub(crate) fn xml(b: &[u8]) -> Result<Vec<Node>> {
    const NONE: usize = u32::MAX as usize;
    let b = chunk(b, 0)?;
    let mut pool = Pool::new(&[], 8 << 20);
    let mut ids = &[][..];
    let mut nodes = vec![];
    let mut p = b.word(2)?;
    let mut depth = 0usize;
    while p < b.len() {
        let c = chunk(b, p)?;
        p += c.len();
        pool.left = pool.left.checked_sub(64).ok_or("XML limit")?;
        match c.word(0)? {
            1 => pool = Pool::new(c, pool.left),
            0x180 => ids = c,
            0x102 => {
                let name = pool.get(c.int(20)?)?;
                let size = c.word(26)?;
                if size < 20 {
                    return Err(BAD.into());
                }
                let count = c.word(28)?;
                pool.left = pool.left.checked_sub(96 * count).ok_or("XML limit")?;
                let mut attrs = Vec::new();
                for i in 0..count {
                    let q = 16 + c.word(24)? + size * i;
                    let key = c.int(q + 4)?;
                    let id = if key < ids.len() / 4 {
                        ids.int(8 + 4 * key).unwrap_or(0) as u32
                    } else {
                        0
                    };
                    let raw = c.int(q + 8)?;
                    attrs.push(Attribute {
                        name: pool.get(key)?,
                        id,
                        spaced: c.int(q)? != NONE,
                        raw: (raw != NONE).then(|| pool.get(raw)).transpose()?,
                        value: pool.value(c, q + 12)?,
                    });
                }
                let line = c.int(8)? as u32;
                nodes.push(Node::Open { name, line, attrs });
                depth += 1;
            }
            0x103 => {
                depth = depth.checked_sub(1).ok_or(BAD)?;
                nodes.push(Node::Close(pool.get(c.int(20)?)?));
            }
            0x104 => nodes.push(Node::Text(pool.get(c.int(16)?)?)),
            _ => (),
        }
    }
    if depth != 0 {
        return Err(BAD.into());
    }
    Ok(nodes)
}

/// What the device is like, as far as resources depend on it.
#[derive(Clone, Copy, Debug)]
pub(crate) struct Device {
    pub sdk: u32,
    /// In points.
    pub width: u32,
    pub height: u32,
    /// Dots per inch.
    pub density: u32,
    pub dark: bool,
}

/// The conditions under which a resource is meant to be used.
#[derive(Clone, Copy, Default)]
struct Config {
    locale: u32,
    orientation: u8,
    density: u32,
    sdk: u32,
    size: u8,
    ui: u8,
    smallest: u32,
    width: u32,
    height: u32,
    direction: u8,
    other: bool,
}

impl Config {
    fn read(c: &[u8]) -> Result<Self> {
        let size = c.int(20)?;
        let at = |i: usize| if i + 4 <= size { c.int(20 + i) } else { Ok(0) };
        let byte = |i: usize, shift: u32| at(i).map(|v| (v >> shift) as u8);
        let screen = at(28)?;
        let ui = at(28)? >> 8 & 255;
        Ok(Self {
            locale: at(8)? as u32,
            orientation: byte(12, 0)?,
            density: (at(12)? >> 16) as u32,
            sdk: (at(24)? & 0xffff) as u32,
            size: (screen & 15) as u8,
            direction: (screen >> 6 & 3) as u8,
            ui: ui as u8,
            smallest: (at(28)? >> 16) as u32,
            width: (at(32)? & 0xffff) as u32,
            height: (at(32)? >> 16) as u32,
            // A country code of a mobile network, a keyboard, a certain number of pixels.
            other: at(4)? != 0 || at(20)? != 0,
        })
    }

    fn fits(&self, d: &Device) -> bool {
        let small = d.width.min(d.height);
        let size = if small >= 720 {
            4
        } else if small >= 480 {
            3
        } else {
            2
        };
        let orientation = if d.width > d.height { 2 } else { 1 };
        let night = if d.dark { 2 } else { 1 };
        !self.other
            && (self.locale == 0 || self.locale & 0xffff == 0x6e65)
            && (self.orientation == 0 || self.orientation == orientation)
            && self.sdk <= d.sdk
            && self.size <= size
            && self.direction < 2
            && self.ui & 15 <= 1
            && (self.ui >> 4 == 0 || self.ui >> 4 & 3 == night)
            && self.smallest <= small
            && self.width <= d.width
            && self.height <= d.height
    }

    /// Larger is better. The order is Android's.
    fn rank(&self, d: &Device) -> [i64; 9] {
        // American English is what most apps are written in, and then English of any kind.
        let locale = match self.locale {
            0 => 0,
            0x5355_6e65 => 2,
            v if v >> 16 == 0 => 3,
            _ => 1,
        };
        // Making a picture smaller looks better than making it larger.
        let density = match self.density {
            0 => 0,
            0xfffe => 1 << 20,
            v if v >= d.density => i64::from(d.density) - i64::from(v),
            v => 2 * (i64::from(v) - i64::from(d.density)),
        };
        [
            locale,
            i64::from(self.smallest),
            i64::from(self.width),
            i64::from(self.height),
            i64::from(self.size),
            i64::from(self.orientation),
            i64::from(self.ui >> 4),
            density,
            i64::from(self.sdk),
        ]
    }
}

/// A style, a list, or the choices for an attribute.
#[derive(Clone, Default)]
pub(crate) struct Bag {
    pub parent: u32,
    pub items: BTreeMap<u32, Value>,
}

struct Kept<T> {
    rank: [i64; 9],
    density: u32,
    value: T,
}

#[derive(Default)]
pub(crate) struct Resources {
    named: HashMap<String, u32>,
    names: HashMap<u32, String>,
    bags: HashMap<u32, Kept<Bag>>,
    entries: HashMap<u32, Kept<Value>>,
}

fn keep<T>(map: &mut HashMap<u32, Kept<T>>, key: u32, new: Kept<T>) {
    if map.get(&key).is_none_or(|old| old.rank < new.rank) {
        map.insert(key, new);
    }
}

impl Resources {
    pub fn read(b: &[u8], device: &Device) -> Result<Self> {
        let b = chunk(b, 0)?;
        let mut p = b.word(2)?;
        let mut pool = Pool::new(chunk(b, p)?, 32 << 20);
        let mut res = Self::default();
        while p < b.len() {
            let pkg = chunk(b, p)?;
            p += pkg.len();
            if pkg.word(0)? == 0x200 {
                res.package(pkg, device, &mut pool)?;
            }
        }
        Ok(res)
    }

    fn package(&mut self, pkg: &[u8], device: &Device, pool: &mut Pool) -> Result<()> {
        let id = (pkg.int(8)? as u32) << 24;
        let types = chunk(pkg, pkg.int(268)?)?;
        let mut names = Pool::new(chunk(pkg, pkg.int(276)?)?, 32 << 20);
        let mut q = pkg.word(2)?;
        while q < pkg.len() {
            let c = chunk(pkg, q)?;
            q += c.len();
            if c.word(0)? != 0x201 {
                continue;
            }
            let number = c.byte(8)?;
            let kind = string(types, usize::from(number).checked_sub(1).ok_or(BAD)?)?;
            let config = Config::read(c)?;
            let base = id | u32::from(number) << 16;
            self.entries_of(c, base, &kind, &config, device, &mut names, pool)?;
        }
        Ok(())
    }

    #[allow(clippy::too_many_arguments)]
    fn entries_of(
        &mut self,
        c: &[u8],
        base: u32,
        kind: &str,
        config: &Config,
        device: &Device,
        names: &mut Pool,
        pool: &mut Pool,
    ) -> Result<()> {
        let flags = c.byte(9)?;
        let start = c.int(16)?;
        let h = c.word(2)?;
        let fits = config.fits(device);
        for i in 0..c.int(12)? {
            let (index, offset) = if flags & 1 != 0 {
                (c.word(h + 4 * i)?, 4 * c.word(h + 4 * i + 2)?)
            } else if flags & 2 != 0 {
                match c.word(h + 2 * i)? {
                    0xffff => continue,
                    v => (i, v * 4),
                }
            } else {
                match c.int(h + 4 * i)? {
                    0xffff_ffff => continue,
                    v => (i, v),
                }
            };
            let e = start + offset;
            let f = c.word(e + 2)?;
            let key = base | index as u32;
            if !self.names.contains_key(&key) {
                let at = if f & 8 != 0 {
                    c.word(e)?
                } else {
                    c.int(e + 4)?
                };
                let name = format!("{kind}/{}", names.get(at)?);
                self.named.insert(name.clone(), key);
                self.names.insert(key, name);
            }
            if !fits {
                continue;
            }
            let rank = config.rank(device);
            let density = config.density;
            if f & 1 != 0 {
                let mut bag = Bag {
                    parent: c.int(e + 8)? as u32,
                    ..Bag::default()
                };
                let size = c.word(e)?;
                for j in 0..c.int(e + 12)? {
                    let pos = e + size + j * 12;
                    pool.left = pool.left.checked_sub(64).ok_or("resource limit")?;
                    let value = pool.value(c, pos + 4)?;
                    bag.items.insert(c.int(pos)? as u32, value);
                }
                let value = bag;
                keep(
                    &mut self.bags,
                    key,
                    Kept {
                        rank,
                        density,
                        value,
                    },
                );
                continue;
            }
            let value = if f & 8 != 0 {
                let mut a = [0; 8];
                a[3] = (f >> 8) as u8;
                a[4..].copy_from_slice(c.part(e + 4, 4)?);
                pool.value(&a, 0)?
            } else {
                pool.value(c, e + c.word(e)?)?
            };
            keep(
                &mut self.entries,
                key,
                Kept {
                    rank,
                    density,
                    value,
                },
            );
        }
        Ok(())
    }

    pub fn id(&self, name: &str) -> u32 {
        self.named.get(name).copied().unwrap_or(0)
    }

    /// The kind and the name of a resource, as `string/title`.
    pub fn name(&self, id: u32) -> Option<&str> {
        self.names.get(&id).map(String::as_str)
    }

    pub fn bag(&self, id: u32) -> Option<&Bag> {
        self.bags.get(&id).map(|kept| &kept.value)
    }

    /// A value as it is written, and the density that a picture is made for.
    pub fn entry(&self, id: u32) -> Option<(&Value, u32)> {
        self.entries
            .get(&id)
            .map(|kept| (&kept.value, kept.density))
    }

    /// What a reference leads to, and the last resource on the way.
    pub fn resolve(&self, value: &Value) -> Option<(Value, u32, u32)> {
        let mut value = value.clone();
        let (mut last, mut density) = (0, 0);
        for _ in 0..32 {
            if value.kind != kind::REFERENCE || value.data == 0 {
                return Some((value, last, density));
            }
            last = value.data;
            let Some((next, own)) = self.entry(last).or_else(|| crate::system::entry(last)) else {
                // A style or a list is no single value, and stays a reference.
                return Some((value, last, density));
            };
            density = own;
            value = next.clone();
        }
        None
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    const PHONE: Device = Device {
        sdk: 23,
        width: 360,
        height: 640,
        density: 320,
        dark: false,
    };

    #[test]
    fn malformed_chunks() {
        let data = include_bytes!("../../petrel-apk/tests/apps/Sample.apk").to_vec();
        let files = crate::archive::Archive::read(data).unwrap();
        let mut data = files.file("AndroidManifest.xml").unwrap();
        for i in (0..data.len()).step_by(2) {
            let saved = data[i];
            data[i] = 0xff;
            let _ = xml(&data);
            let _ = Resources::read(&data, &PHONE);
            data[i] = saved;
        }
        for n in 0..256 {
            assert!(xml(&vec![255; n]).is_err())
        }
    }

    #[test]
    fn resource_cycle() {
        let mut r = Resources::default();
        for (from, to) in [(1, 2), (2, 1)] {
            let value = Value::new(kind::REFERENCE, to);
            let (rank, density) = ([0; 9], 0);
            keep(
                &mut r.entries,
                from,
                Kept {
                    rank,
                    density,
                    value,
                },
            );
        }
        assert!(r.resolve(&Value::new(kind::REFERENCE, 1)).is_none());
    }

    #[test]
    fn the_best_resource_wins() {
        let any = Config::default();
        let english = Config {
            locale: 0x6e65,
            ..any
        };
        let german = Config {
            locale: 0x6564,
            ..any
        };
        let night = Config { ui: 0x20, ..any };
        assert!(!german.fits(&PHONE) && !night.fits(&PHONE) && english.fits(&PHONE));
        assert!(english.rank(&PHONE) > any.rank(&PHONE));
        let pictures = |density| Config { density, ..any }.rank(&PHONE);
        assert!(pictures(320) > pictures(480) && pictures(480) > pictures(160));
        assert!(pictures(0xfffe) > pictures(320));
    }
}
