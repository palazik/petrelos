// SPDX-License-Identifier: GPL-3.0-or-later
//! Reads DEX files. Most of a file is only looked at when a class or a method is used.
use crate::{BAD, Read, Result};
use std::collections::HashMap;
use std::sync::{Arc, OnceLock};

pub(crate) type Name = Arc<str>;
/// "None" where a DEX file has an index.
pub(crate) const NONE: usize = u32::MAX as usize;

#[derive(Debug)]
pub(crate) struct Catch {
    pub start: usize,
    pub end: usize,
    /// The type that is caught, `NONE` for all of them, and where it goes on.
    pub handlers: Vec<(usize, usize)>,
}

#[derive(Debug)]
pub(crate) struct Code {
    pub dex: usize,
    pub regs: usize,
    pub ins: usize,
    pub words: Box<[u16]>,
    pub catches: Box<[Catch]>,
}

#[derive(Default)]
struct Table {
    count: usize,
    at: usize,
}

#[derive(Default)]
pub(crate) struct Dex {
    data: Vec<u8>,
    strings: Table,
    protos: Table,
    fields: Table,
    methods: Table,
    classes: Table,
    pub types: Vec<Name>,
    texts: Vec<OnceLock<Name>>,
    shapes: Vec<OnceLock<Name>>,
}

/// Writes a text with its length, counted as Java counts.
fn lettered(out: &mut String, text: &str) {
    out.push_str(&text.encode_utf16().count().to_string());
    out.push(':');
    out.push_str(text);
}

/// A member of a class, as its definition lists it.
pub(crate) struct Member {
    pub index: usize,
    pub flags: u32,
    /// Where the code is, 0 if there is none.
    pub code: usize,
}

#[derive(Default)]
pub(crate) struct ClassDef {
    pub flags: u32,
    pub parent: Option<Name>,
    pub interfaces: Vec<Name>,
    /// Static fields, other fields, direct methods, virtual methods.
    pub members: [Vec<Member>; 4],
    /// Where the values of the static fields are, 0 if they are all zero.
    values: usize,
    annotations: usize,
}

pub(crate) enum Constant {
    Number(i64),
    Text(usize),
    Type(usize),
}

fn leb(b: &[u8], p: &mut usize, signed: bool) -> Result<usize> {
    let mut x = 0u32;
    for shift in (0..35).step_by(7) {
        let a = b.byte(*p)?;
        *p += 1;
        x |= ((a & 127) as u32) << shift;
        if a < 128 {
            if signed && a & 64 != 0 && shift < 28 {
                x |= u32::MAX << (shift + 7)
            }
            return Ok(x as usize);
        }
    }
    Err(BAD.into())
}

impl Dex {
    pub fn read(data: Vec<u8>) -> Result<Self> {
        let b = &data[..];
        if b.part(0, 4)? != b"dex\n"
            || !matches!(
                b.part(4, 4)?,
                b"035\0" | b"036\0" | b"037\0" | b"038\0" | b"039\0" | b"040\0"
            )
            || b.int(32)? != b.len()
            || b.int(36)? != 112
            || b.int(40)? != 0x12345678
        {
            return Err("bad DEX header".into());
        }
        let table = |p: usize, size: usize| -> Result<Table> {
            let (count, at) = (b.int(p)?, b.int(p + 4)?);
            b.part(at, count.checked_mul(size).ok_or(BAD)?)?;
            Ok(Table { count, at })
        };
        let strings = table(56, 4)?;
        let types = table(64, 4)?;
        let mut dex = Self {
            protos: table(72, 12)?,
            fields: table(80, 8)?,
            methods: table(88, 8)?,
            classes: table(96, 32)?,
            texts: vec![OnceLock::new(); strings.count],
            strings,
            ..Self::default()
        };
        dex.shapes = vec![OnceLock::new(); dex.protos.count];
        dex.data = data;
        for i in 0..types.count {
            let name = dex.text(dex.data.int(types.at + 4 * i)?)?;
            if name.is_empty() || name.len() > 1024 {
                return Err(BAD.into());
            }
            dex.types.push(name);
        }
        Ok(dex)
    }

    pub fn counts(&self) -> [usize; 3] {
        [self.strings.count, self.fields.count, self.methods.count]
    }

    /// The UTF-16 units of a string.
    pub fn units(&self, i: usize) -> Result<Vec<u16>> {
        if i >= self.strings.count {
            return Err(BAD.into());
        }
        let b = &self.data[..];
        let mut p = b.int(self.strings.at + 4 * i)?;
        let n = leb(b, &mut p, false)?;
        if n > 1 << 21 {
            return Err(BAD.into());
        }
        let mut units = Vec::with_capacity(n.min(b.len()));
        for _ in 0..n {
            let a = b.byte(p)?;
            p += 1;
            let (first, more) = match a {
                1..=127 => (a, 0),
                192..=223 => (a & 31, 1),
                224..=239 => (a & 15, 2),
                _ => return Err(BAD.into()),
            };
            let mut unit = u16::from(first);
            for _ in 0..more {
                let t = b.byte(p)?;
                p += 1;
                if t & 192 != 128 {
                    return Err(BAD.into());
                }
                unit = (unit << 6) | u16::from(t & 63)
            }
            units.push(unit)
        }
        Ok(units)
    }

    pub fn text(&self, i: usize) -> Result<Name> {
        let slot = self.texts.get(i).ok_or(BAD)?;
        if let Some(name) = slot.get() {
            return Ok(name.clone());
        }
        let name: Name = String::from_utf16_lossy(&self.units(i)?).into();
        Ok(slot.get_or_init(|| name).clone())
    }

    pub fn ty(&self, i: usize) -> Result<Name> {
        Ok(self.types.get(i).ok_or(BAD)?.clone())
    }

    fn list(&self, p: usize) -> Result<Vec<Name>> {
        if p == 0 {
            return Ok(vec![]);
        }
        let n = self.data.int(p)?;
        if n > 1024 {
            return Err(BAD.into());
        }
        (0..n)
            .map(|i| self.ty(self.data.word(p + 4 + i * 2)?))
            .collect()
    }

    /// What a method takes and returns, as in `(ILjava/lang/String;)V`.
    fn shape(&self, i: usize) -> Result<Name> {
        let slot = self.shapes.get(i).ok_or(BAD)?;
        if let Some(name) = slot.get() {
            return Ok(name.clone());
        }
        let at = self.protos.at + 12 * i;
        let mut s = String::from("(");
        for ty in self.list(self.data.int(at + 8)?)? {
            s.push_str(&ty);
            if s.len() > 8192 {
                return Err(BAD.into());
            }
        }
        s.push(')');
        s.push_str(&self.ty(self.data.int(at + 4)?)?);
        Ok(slot.get_or_init(|| s.into()).clone())
    }

    /// The class, name and type of a field.
    pub fn field(&self, i: usize) -> Result<(Name, Name, Name)> {
        if i >= self.fields.count {
            return Err(BAD.into());
        }
        let (b, at) = (&self.data[..], self.fields.at + 8 * i);
        Ok((
            self.ty(b.word(at)?)?,
            self.text(b.int(at + 4)?)?,
            self.ty(b.word(at + 2)?)?,
        ))
    }

    /// The class, name and shape of a method.
    pub fn method(&self, i: usize) -> Result<(Name, Name, Name)> {
        if i >= self.methods.count {
            return Err(BAD.into());
        }
        let (b, at) = (&self.data[..], self.methods.at + 8 * i);
        Ok((
            self.ty(b.word(at)?)?,
            self.text(b.int(at + 4)?)?,
            self.shape(b.word(at + 2)?)?,
        ))
    }

    /// The names of all classes, and where each one is defined.
    pub fn defined(&self) -> impl Iterator<Item = Result<(Name, usize)>> {
        (0..self.classes.count).map(|i| {
            let at = self.classes.at + 32 * i;
            Ok((self.ty(self.data.int(at)?)?, at))
        })
    }

    pub fn class(&self, at: usize) -> Result<ClassDef> {
        let b = &self.data[..];
        let parent = match b.int(at + 8)? {
            NONE => None,
            i => Some(self.ty(i)?),
        };
        let mut def = ClassDef {
            flags: b.int(at + 4)? as u32,
            parent,
            interfaces: self.list(b.int(at + 12)?)?,
            annotations: b.int(at + 20)?,
            values: b.int(at + 28)?,
            ..ClassDef::default()
        };
        let mut p = b.int(at + 24)?;
        if p == 0 {
            return Ok(def);
        }
        let mut counts = [0; 4];
        for n in &mut counts {
            *n = leb(b, &mut p, false)?
        }
        for (kind, count) in counts.into_iter().enumerate() {
            let mut index = 0usize;
            for _ in 0..count {
                index = index.checked_add(leb(b, &mut p, false)?).ok_or(BAD)?;
                let flags = leb(b, &mut p, false)? as u32;
                let code = if kind < 2 { 0 } else { leb(b, &mut p, false)? };
                def.members[kind].push(Member { index, flags, code });
            }
        }
        Ok(def)
    }

    /// The values that the static fields of a class start with.
    pub fn values(&self, def: &ClassDef) -> Result<Vec<Constant>> {
        let mut p = def.values;
        if p == 0 {
            return Ok(vec![]);
        }
        let count = leb(&self.data, &mut p, false)?;
        if count > def.members[0].len() {
            return Err(BAD.into());
        }
        (0..count).map(|_| self.constant(&mut p)).collect()
    }

    fn constant(&self, p: &mut usize) -> Result<Constant> {
        let b = &self.data[..];
        let head = b.byte(*p)?;
        *p += 1;
        let (kind, arg) = (head & 31, head >> 5);
        if kind >= 30 {
            // Nothing, or a truth value.
            return Ok(Constant::Number(i64::from(kind == 31 && arg != 0)));
        }
        let mut x = 0u64;
        let bytes = b.part(*p, usize::from(arg) + 1)?;
        for (i, &byte) in bytes.iter().enumerate() {
            x |= u64::from(byte) << (8 * i);
        }
        *p += bytes.len();
        let free = 64 - 8 * bytes.len() as u32;
        Ok(match kind {
            0 | 2 | 4 | 6 => Constant::Number((x << free) as i64 >> free),
            3 => Constant::Number(x as i64),
            // Fractions leave out the zeros at their end.
            16 if free >= 32 => Constant::Number((x << (free - 32)) as i32 as i64),
            17 => Constant::Number((x << free) as i64),
            23 => Constant::Text(x as usize),
            24 => Constant::Type(x as usize),
            _ => return Err(format!("unsupported encoded value {kind}")),
        })
    }

    /// Where the annotations of something are, 0 if it has none. `kind` is 0 for the class itself, 1 for a
    /// field, 2 for a method and 3 for the parameters of a method.
    fn annotated(&self, def: &ClassDef, kind: usize, index: usize) -> Result<usize> {
        let b = &self.data[..];
        let dir = def.annotations;
        if dir == 0 {
            return Ok(0);
        }
        if kind == 0 {
            return b.int(dir);
        }
        let mut from = dir + 16;
        for before in 1..kind {
            from += 8 * b.int(dir + 4 * before)?;
        }
        for i in 0..b.int(dir + 4 * kind)? {
            if b.int(from + 8 * i)? == index {
                return b.int(from + 8 * i + 4);
            }
        }
        Ok(0)
    }

    /// The source signature of a class, a field or a method, from its annotations.
    pub fn signature(&self, def: &ClassDef, kind: usize, index: usize) -> Result<String> {
        let b = &self.data[..];
        let set = self.annotated(def, kind, index)?;
        if set == 0 {
            return Ok(String::new());
        }
        for i in 0..b.int(set)? {
            let mut p = b.int(set + 4 + 4 * i)? + 1;
            if &*self.ty(leb(b, &mut p, false)?)? != "Ldalvik/annotation/Signature;" {
                continue;
            }
            // One element, a list of texts.
            leb(b, &mut p, false)?;
            leb(b, &mut p, false)?;
            if b.byte(p)? & 31 != 28 {
                return Err(BAD.into());
            }
            p += 1;
            let mut out = String::new();
            for _ in 0..leb(b, &mut p, false)?.min(4096) {
                if let Constant::Text(i) = self.constant(&mut p)? {
                    out.push_str(&self.text(i)?);
                }
            }
            return Ok(out);
        }
        Ok(String::new())
    }

    /// All annotations of something, as a text that `petrel.Marks` reads. `seen` is 1 for those of the app
    /// and 2 for those that the compiler made for the machine.
    pub fn annotations(
        &self,
        def: &ClassDef,
        kind: usize,
        index: usize,
        seen: u8,
    ) -> Result<String> {
        let b = &self.data[..];
        let at = self.annotated(def, kind, index)?;
        let mut out = String::new();
        if at == 0 {
            return Ok(out);
        }
        if kind != 3 {
            self.annotation_set(at, seen, &mut out)?;
            return Ok(out);
        }
        let count = b.int(at)?.min(256);
        for i in 0..count {
            out.push('[');
            match b.int(at + 4 + 4 * i)? {
                0 => {}
                set => self.annotation_set(set, seen, &mut out)?,
            }
            out.push(']');
        }
        Ok(out)
    }

    fn annotation_set(&self, set: usize, seen: u8, out: &mut String) -> Result<()> {
        let b = &self.data[..];
        for i in 0..b.int(set)? {
            let mut p = b.int(set + 4 + 4 * i)?;
            if b.byte(p)? == seen {
                p += 1;
                self.annotation(&mut p, out, 0)?;
            }
        }
        Ok(())
    }

    fn annotation(&self, p: &mut usize, out: &mut String, depth: usize) -> Result<()> {
        let b = &self.data[..];
        out.push('@');
        lettered(out, &self.ty(leb(b, p, false)?)?);
        for _ in 0..leb(b, p, false)? {
            out.push('=');
            lettered(out, &self.text(leb(b, p, false)?)?);
            self.written(p, out, depth + 1)?;
        }
        out.push(';');
        Ok(())
    }

    /// Writes one value. Each begins with the letter of its kind.
    fn written(&self, p: &mut usize, out: &mut String, depth: usize) -> Result<()> {
        if depth > 32 || out.len() > 1 << 20 {
            return Err(BAD.into());
        }
        let b = &self.data[..];
        let head = b.byte(*p)?;
        let kind = head & 31;
        match kind {
            28 => {
                *p += 1;
                out.push('[');
                for _ in 0..leb(b, p, false)? {
                    self.written(p, out, depth + 1)?;
                }
                out.push(']');
            }
            29 => {
                *p += 1;
                self.annotation(p, out, depth)?;
            }
            // Fields, methods and the values of an enum.
            21 | 22 | 25..=27 => {
                let bytes = b.part(*p + 1, usize::from(head >> 5) + 1)?;
                *p += 1 + bytes.len();
                let bytes = bytes.iter().rev();
                let index = bytes.fold(0usize, |all, &byte| all << 8 | usize::from(byte));
                let (owner, name, ty) = match kind {
                    25 | 27 => self.field(index)?,
                    26 => self.method(index)?,
                    _ => return Err(BAD.into()),
                };
                out.push(if kind == 26 { 'm' } else { 'e' });
                for part in [&owner, &name, &ty] {
                    lettered(out, part);
                }
            }
            _ => match self.constant(p)? {
                Constant::Number(_) if kind == 30 => out.push('N'),
                Constant::Number(n) => {
                    let letter = match kind {
                        0 => 'B',
                        2 => 'S',
                        3 => 'C',
                        4 => 'I',
                        6 => 'J',
                        16 => 'F',
                        17 => 'D',
                        _ => 'Z',
                    };
                    out.push(letter);
                    lettered(out, &n.to_string());
                }
                Constant::Text(i) => {
                    out.push('s');
                    lettered(out, &self.text(i)?);
                }
                Constant::Type(i) => {
                    out.push('c');
                    lettered(out, &self.ty(i)?);
                }
            },
        }
        Ok(())
    }

    /// The code of a method, checked from its first to its last instruction.
    pub fn code(&self, dex: usize, p: usize) -> Result<Code> {
        let b = &self.data[..];
        let regs = b.word(p)?;
        let ins = b.word(p + 2)?;
        let tries = b.word(p + 6)?;
        let n = b.int(p + 12)?;
        if ins > regs || regs > 8192 || n == 0 || n > 1 << 20 {
            return Err(BAD.into());
        }
        let words: Box<[u16]> = b
            .part(p + 16, n * 2)?
            .chunks_exact(2)
            .map(|a| u16::from_le_bytes([a[0], a[1]]))
            .collect();
        let start = p + 16 + 2 * (n + n % 2);
        let mut catches = vec![];
        for i in 0..tries {
            let q = start + 8 * i;
            let lo = b.int(q)?;
            let end = lo + b.word(q + 4)?;
            if end > n {
                return Err(BAD.into());
            }
            let mut h = start + 8 * tries + b.word(q + 6)?;
            let count = leb(b, &mut h, true)? as i32;
            let num = count.unsigned_abs() as usize;
            if num > 4096 {
                return Err(BAD.into());
            }
            let mut handlers = vec![];
            for k in 0..num + usize::from(count <= 0) {
                let ty = if k == num {
                    NONE
                } else {
                    let i = leb(b, &mut h, false)?;
                    self.types.get(i).ok_or(BAD)?;
                    i
                };
                let to = leb(b, &mut h, false)?;
                handlers.push((ty, to))
            }
            catches.push(Catch {
                start: lo,
                end,
                handlers,
            })
        }
        self.verify(&words, &catches, regs)?;
        Ok(Code {
            dex,
            regs,
            ins,
            words,
            catches: catches.into(),
        })
    }

    /// Checks the borders of all instructions, also in branches that are never taken, and in tables.
    fn verify(&self, words: &[u16], catches: &[Catch], regs: usize) -> Result<()> {
        let mut starts = vec![false; words.len()];
        let mut p = 0;
        let mut targets = vec![];
        let mut left = words.len().saturating_mul(4);
        let at = |i: usize| words.get(i).map(|&v| usize::from(v)).ok_or(BAD);
        let pair = |i| -> Result<usize> { Ok(at(i)? | (at(i + 1)? << 16)) };
        while p < words.len() {
            let head = at(p)?;
            let op = head & 255;
            let second = || at(p + 1);
            let width = match op {
                0 if head != 0 => match head {
                    256 => 4 + 2 * second()?,
                    512 => 2 + 4 * second()?,
                    768 if matches!(second()?, 1 | 2 | 4 | 8) => {
                        4 + (second()? * pair(p + 2)?).div_ceil(2)
                    }
                    _ => return Err("invalid DEX payload".into()),
                },
                _ => width(op).ok_or_else(|| format!("invalid DEX opcode {op:#x}"))?,
            };
            if width > words.len() - p {
                return Err(BAD.into());
            }
            starts[p] = op != 0 || head == 0;
            if starts[p] && highest(&words[p..p + width]) > regs {
                return Err("a DEX register that is not there".into());
            }
            let branch = |delta: i32| p.checked_add_signed(delta as isize).ok_or(BAD);
            let below = |i: usize, count: usize| if i < count { Ok(()) } else { Err(BAD) };
            match op {
                26 => below(second()?, self.strings.count)?,
                27 => below(pair(p + 1)?, self.strings.count)?,
                28 | 31 | 32 | 34..=37 => below(second()?, self.types.len())?,
                82..=109 => below(second()?, self.fields.count)?,
                110..=114 | 116..=120 | 250 | 251 => below(second()?, self.methods.count)?,
                40 => targets.push(branch((head >> 8) as i8 as i32)?),
                41 | 50..=61 => targets.push(branch(second()? as i16 as i32)?),
                42 => targets.push(branch(pair(p + 1)? as i32)?),
                38 | 43 | 44 => {
                    let q = branch(pair(p + 1)? as i32)?;
                    let expected = match op {
                        38 => 768,
                        43 => 256,
                        _ => 512,
                    };
                    if at(q)? != expected || q % 2 != 0 {
                        return Err("wrong DEX payload".into());
                    }
                    if op != 38 {
                        let count = at(q + 1)?;
                        left = left.checked_sub(count).ok_or("DEX switch limit")?;
                        let base = if op == 43 { q + 4 } else { q + 2 + count * 2 };
                        for i in 0..count {
                            targets.push(branch(pair(base + 2 * i)? as i32)?)
                        }
                    }
                }
                _ => (),
            }
            p += width;
        }
        for t in catches {
            targets.push(t.start);
            if t.end != words.len() {
                targets.push(t.end)
            }
            targets.extend(t.handlers.iter().map(|h| h.1));
        }
        if targets.iter().any(|&i| starts.get(i) != Some(&true)) {
            return Err("invalid DEX branch".into());
        }
        Ok(())
    }
}

/// How many registers there must be for an instruction, whose width is checked already.
fn highest(words: &[u16]) -> usize {
    let word = |i: usize| usize::from(words[i]);
    let (op, a) = (word(0) & 255, word(0) >> 8);
    let (x, y) = (a & 15, a >> 4);
    let most = match op {
        0 | 14 | 40..=42 | 250..=255 => return 0,
        1 | 4 | 7 | 32 | 33 | 35 | 50..=55 | 82..=95 | 123..=143 | 176..=215 => x.max(y),
        2 | 5 | 8 => a.max(word(1)),
        3 | 6 | 9 => word(1).max(word(2)),
        18 => x,
        45..=49 | 68..=81 | 144..=175 => a.max(word(1) & 255).max(word(1) >> 8),
        216..=226 => a.max(word(1) & 255),
        37 | 116..=120 => return if a == 0 { 0 } else { word(2) + a },
        36 | 110..=114 => {
            let one = |i| if i == 4 { x } else { word(2) >> (4 * i) & 15 };
            if y > 5 {
                return usize::MAX;
            }
            return (0..y).map(|i| one(i) + 1).max().unwrap_or(0);
        }
        _ => a,
    };
    most + 1
}

/// How many units an instruction takes.
fn width(op: usize) -> Option<usize> {
    Some(match op {
        0 | 1 | 4 | 7 | 10..=18 | 29 | 30 | 33 | 39 | 40 | 123..=143 | 176..=207 => 1,
        2 | 5 | 8 | 19 | 21 | 22 | 25 | 26 | 28 | 31 | 32 | 34 | 35 | 41 => 2,
        45..=61 | 68..=109 | 144..=175 | 208..=226 | 254 | 255 => 2,
        3 | 6 | 9 | 20 | 23 | 27 | 36..=38 | 42..=44 | 110..=114 | 116..=120 => 3,
        252 | 253 => 3,
        250 | 251 => 4,
        24 => 5,
        _ => return None,
    })
}

/// All classes that there are: PetrelOS's own ones and those of the app.
#[derive(Default)]
pub(crate) struct Program {
    pub files: Vec<Dex>,
    pub defs: HashMap<Name, (usize, usize)>,
}

impl Program {
    /// Classes that are there already stay as they are: an app may bring old copies of ours.
    pub fn add(&mut self, data: Vec<u8>) -> Result<()> {
        let dex = Dex::read(data)?;
        let number = self.files.len();
        for class in dex.defined() {
            let (name, at) = class?;
            self.defs.entry(name).or_insert((number, at));
        }
        self.files.push(dex);
        Ok(())
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    fn fixture(data: &[u8]) -> Vec<u8> {
        let files = crate::archive::Archive::read(data.to_vec()).unwrap();
        files.file("classes.dex").unwrap()
    }

    /// Reads everything in a file, as far as it goes.
    fn walk(data: Vec<u8>) {
        let Ok(dex) = Dex::read(data) else { return };
        for (_, at) in dex.defined().flatten() {
            let Ok(def) = dex.class(at) else { continue };
            let _ = dex.values(&def);
            let _ = dex.signature(&def, 0, 0);
            for member in def.members.iter().flatten().take(500) {
                let _ = dex.method(member.index);
                let _ = dex.field(member.index);
                if member.code != 0 {
                    let _ = dex.code(0, member.code);
                }
            }
        }
    }

    #[test]
    fn instruction_bounds() {
        let d = Dex::default();
        for code in [
            &[0x18, 1, 2][..],
            &[0x0228, 0x13, 0x000e],
            &[0x2b, 3, 0, 0x0100],
            &[0x71, 0, 0],
            &[0x00ff],
            &[0x0300, 8, 65535, 65535],
        ] {
            assert!(d.verify(code, &[], 16).is_err());
        }
        // Each of these uses the register 15, or one behind it.
        for code in [
            &[0xff01][..],
            &[0x0002, 15],
            &[0x0f0f],
            &[0x0090, 0x0f00],
            &[0x0190, 0x000f],
            &[0x0024 | 0x5f00, 0, 0],
            &[0x0025 | 0x0300, 0, 13],
        ] {
            assert_eq!(highest(code), 16, "{code:x?}");
        }
        assert!(highest(&[0x6024, 0, 0]) > 1 << 20);
    }

    #[test]
    fn damaged_tables() {
        let mut bytes = fixture(include_bytes!("../tests/apps/Calculator.apk"));
        for i in (32..112).step_by(4) {
            let saved = bytes[i..i + 4].to_vec();
            bytes[i..i + 4].fill(0xff);
            walk(bytes.clone());
            bytes[i..i + 4].copy_from_slice(&saved)
        }
    }

    #[test]
    fn mutations() {
        let mut state = 1234567u32;
        let dex = fixture(include_bytes!("../tests/apps/Target.apk"));
        for _ in 0..3000 {
            state = state.wrapping_mul(1664525).wrapping_add(1013904223);
            let mut data = dex.clone();
            let pos = state as usize % data.len();
            data[pos] ^= 1 << (state >> 29);
            walk(data);
        }
    }
}
