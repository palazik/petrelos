// SPDX-License-Identifier: GPL-3.0-or-later
//! Libraries for the processor, as Android apps bring them: 64-bit ELF files. They are laid out in
//! memory and connected with each other and with what this program offers. No code of theirs runs here,
//! and memory that holds code cannot be written any more afterwards. A file may say anything: every
//! number in it is checked.

use std::collections::HashMap;
use std::ffi::{CStr, c_char, c_void};

#[cfg(target_arch = "aarch64")]
mod machine {
    pub const NUMBER: u16 = 183;
    pub const FOLDER: &str = "arm64-v8a";
    pub const ABSOLUTE: u32 = 257;
    pub const GLOBAL: u32 = 1025;
    pub const JUMP: u32 = 1026;
    pub const RELATIVE: u32 = 1027;
    pub const TLS_MODULE: u32 = 1028;
    pub const TLS_OFFSET: u32 = 1029;
    pub const TLS_DESCRIPTOR: u32 = 1031;
    pub const CHOSEN: u32 = 1032;
}
#[cfg(target_arch = "x86_64")]
mod machine {
    pub const NUMBER: u16 = 62;
    pub const FOLDER: &str = "x86_64";
    pub const ABSOLUTE: u32 = 1;
    pub const GLOBAL: u32 = 6;
    pub const JUMP: u32 = 7;
    pub const RELATIVE: u32 = 8;
    pub const TLS_MODULE: u32 = 16;
    pub const TLS_OFFSET: u32 = 17;
    pub const TLS_DESCRIPTOR: u32 = 36;
    pub const CHOSEN: u32 = 37;
}
/// Where a package has the libraries for this processor.
pub use machine::FOLDER;

const PAGE: usize = 4096;
/// No library is larger than this in memory, and no file has more parts, symbols or connections.
const LARGEST: usize = 512 << 20;
const MOST: usize = 1 << 22;

const LOAD: u32 = 1;
const DYNAMIC: u32 = 2;
const TLS: u32 = 7;
const RELRO: u32 = 0x6474_e552;

/// What a library says when it cannot be used.
type Out<T> = Result<T, String>;

#[derive(Clone, Copy, Debug)]
struct Part {
    kind: u32,
    rights: u32,
    offset: usize,
    at: usize,
    filed: usize,
    size: usize,
    align: usize,
}

/// The same as `dl_phdr_info` wants it.
#[repr(C)]
#[derive(Clone, Copy, Debug)]
pub struct Header {
    kind: u32,
    rights: u32,
    offset: u64,
    at: u64,
    physical: u64,
    filed: u64,
    size: u64,
    align: u64,
}

#[repr(C)]
#[derive(Clone, Copy)]
struct Symbol {
    name: u32,
    info: u8,
    other: u8,
    section: u16,
    value: u64,
    size: u64,
}

/// A library that is in memory. It stays there.
pub struct Library {
    pub name: String,
    base: usize,
    size: usize,
    parts: Vec<Part>,
    pub headers: Vec<Header>,
    pub needs: Vec<String>,
    symbols: usize,
    count: usize,
    texts: usize,
    texts_size: usize,
    /// What it says about itself, by the numbers that ELF gives such things.
    table: HashMap<u64, usize>,
    /// Where its own functions are found by their names.
    own: HashMap<Box<[u8]>, usize>,
    /// Lists of functions that run before anything else.
    first: Vec<(usize, usize)>,
    begin: Option<usize>,
    /// Places whose value a function of the library chooses.
    chosen: Vec<(usize, usize)>,
    tls: Option<Tls>,
    /// What it wants and nobody has.
    pub missing: Vec<String>,
    /// Where its variables for threads are found by their names.
    threads: HashMap<Box<[u8]>, usize>,
}

/// The variables of a library of which each thread has its own.
#[derive(Clone, Copy, Debug)]
pub struct Tls {
    pub image: usize,
    pub filed: usize,
    pub size: usize,
    pub align: usize,
    pub number: usize,
}

fn word(bytes: &[u8], at: usize, size: usize) -> Out<u64> {
    let part = at.checked_add(size).and_then(|end| bytes.get(at..end));
    let part = part.ok_or("it is cut off")?;
    Ok(part.iter().rev().fold(0, |all, &b| all << 8 | u64::from(b)))
}

fn up(size: usize) -> usize {
    size.next_multiple_of(PAGE)
}

/// A number with seven bits in each byte, and a sign.
fn sleb(bytes: &mut impl Iterator<Item = u8>) -> Out<i64> {
    let (mut value, mut shift) = (0_i64, 0);
    loop {
        let b = bytes.next().ok_or("its connections are cut off")?;
        if shift < 64 {
            value |= i64::from(b & 0x7f) << shift;
        }
        shift += 7;
        if b & 0x80 == 0 {
            if shift < 64 && b & 0x40 != 0 {
                value |= -1 << shift;
            }
            return Ok(value);
        }
    }
}

/// A place to connect: where, how, with which symbol, and what is added.
#[derive(Clone, Copy, Debug)]
struct Link {
    at: u64,
    info: u64,
    add: i64,
}

/// Android's packed form of them.
fn unpacked(bytes: &[u8]) -> Out<Vec<Link>> {
    let mut bytes = bytes
        .strip_prefix(b"APS2")
        .ok_or("its connections are written in an unknown way")?
        .iter()
        .copied();
    let count = sleb(&mut bytes)?;
    if !(0..=MOST as i64).contains(&count) {
        return Err("it has too many connections".into());
    }
    let mut at = sleb(&mut bytes)?;
    let (mut out, mut info, mut add) = (vec![], 0, 0_i64);
    while out.len() < count as usize {
        let (size, flags) = (sleb(&mut bytes)?, sleb(&mut bytes)?);
        if size <= 0 || size > count - out.len() as i64 {
            return Err("its connections are damaged".into());
        }
        let [same_info, same_step, same_add, adds] = [1, 2, 4, 8].map(|bit| flags & bit != 0);
        let step = if same_step { sleb(&mut bytes)? } else { 0 };
        if same_info {
            info = sleb(&mut bytes)?;
        }
        if adds && same_add {
            add = add.wrapping_add(sleb(&mut bytes)?);
        } else if !adds {
            add = 0;
        }
        for _ in 0..size {
            let step = if same_step { step } else { sleb(&mut bytes)? };
            at = at.wrapping_add(step);
            if !same_info {
                info = sleb(&mut bytes)?;
            }
            if adds && !same_add {
                add = add.wrapping_add(sleb(&mut bytes)?);
            }
            out.push(Link {
                at: at as u64,
                info: info as u64,
                add,
            });
        }
    }
    Ok(out)
}

/// The places of the newest form, which only says where this library itself has to be added.
fn relative(words: &[u64]) -> Vec<u64> {
    let (mut out, mut next) = (vec![], 0_u64);
    for &word in words {
        if word & 1 == 0 {
            out.push(word);
            next = word.wrapping_add(8);
        } else {
            let bits = (0..63).filter(|bit| word >> (bit + 1) & 1 != 0);
            out.extend(bits.map(|bit| next.wrapping_add(bit * 8)));
            next = next.wrapping_add(63 * 8);
        }
    }
    out
}

impl Library {
    /// Lays a library out in memory. It is not connected yet.
    pub fn lay(name: &str, bytes: &[u8], number: usize) -> Out<Self> {
        if bytes.get(..6) != Some(b"\x7fELF\x02\x01") {
            return Err("it is not a 64-bit library".into());
        }
        if word(bytes, 16, 2)? != 3 || word(bytes, 18, 2)? != machine::NUMBER.into() {
            return Err("it is for another processor".into());
        }
        let table = word(bytes, 32, 8)? as usize;
        let (each, count) = (word(bytes, 54, 2)? as usize, word(bytes, 56, 2)? as usize);
        if each != 56 || count > 64 {
            return Err("its parts are written in an unknown way".into());
        }
        let (mut parts, mut headers) = (vec![], vec![]);
        for i in 0..count {
            let at = table.checked_add(i * each).ok_or("it is cut off")?;
            let part = |from, size| word(bytes, at.saturating_add(from), size);
            let long = |from| part(from, 8);
            let header = Header {
                kind: part(0, 4)? as u32,
                rights: part(4, 4)? as u32,
                offset: long(8)?,
                at: long(16)?,
                physical: long(24)?,
                filed: long(32)?,
                size: long(40)?,
                align: long(48)?,
            };
            headers.push(header);
            parts.push(Part {
                kind: header.kind,
                rights: header.rights,
                offset: header.offset as usize,
                at: header.at as usize,
                filed: header.filed as usize,
                size: header.size as usize,
                align: header.align as usize,
            });
        }
        let ends = parts.iter().map(|part| {
            let end = part.at.checked_add(part.size).filter(|&e| e <= LARGEST);
            end.filter(|_| part.filed <= part.size || part.kind != LOAD)
        });
        let ends: Option<Vec<usize>> = ends.collect();
        let size = ends.and_then(|ends| ends.into_iter().max());
        let size = up(size.filter(|&size| size > 0).ok_or("it is too large")?);
        // Some code expects that it begins where large pages do.
        let align = parts.iter().filter(|part| part.kind == LOAD);
        let align = align.map(|part| part.align).max().unwrap_or(PAGE);
        let align = align.clamp(PAGE, 1 << 21).next_power_of_two();
        // SAFETY: this asks for new memory, and nothing that is there is touched.
        let base = unsafe {
            let flags = libc::MAP_PRIVATE | libc::MAP_ANONYMOUS | libc::MAP_NORESERVE;
            libc::mmap(
                std::ptr::null_mut(),
                size + align,
                libc::PROT_READ | libc::PROT_WRITE,
                flags,
                -1,
                0,
            )
        };
        if base == libc::MAP_FAILED {
            return Err("there is no memory for it".into());
        }
        let base = base.expose_provenance().next_multiple_of(align);
        let mut library = Self {
            name: name.to_owned(),
            base,
            size,
            parts,
            headers,
            needs: vec![],
            symbols: 0,
            count: 0,
            texts: 0,
            texts_size: 0,
            table: HashMap::new(),
            own: HashMap::new(),
            first: vec![],
            begin: None,
            chosen: vec![],
            tls: None,
            missing: vec![],
            threads: HashMap::new(),
        };
        for i in 0..library.parts.len() {
            let part = library.parts[i];
            if part.kind == LOAD {
                let end = part.offset.checked_add(part.filed);
                let from = end.and_then(|end| bytes.get(part.offset..end));
                let from = from.ok_or("it is cut off")?;
                library.room(part.at, part.filed)?.copy_from_slice(from);
            } else if part.kind == TLS && part.size > 0 {
                library.room(part.at, part.filed)?;
                if part.size > 1 << 20 || part.filed > part.size || part.align > PAGE {
                    return Err("its threads need too much".into());
                }
                library.tls = Some(Tls {
                    image: base + part.at,
                    filed: part.filed,
                    size: part.size,
                    align: part.align.max(16).next_power_of_two(),
                    number,
                });
            }
        }
        library.dynamic()?;
        Ok(library)
    }

    /// Its own memory. Only for as long as no code of it has run.
    fn room(&mut self, at: usize, size: usize) -> Out<&mut [u8]> {
        if at.checked_add(size).is_none_or(|end| end > self.size) {
            return Err("it points outside of itself".into());
        }
        let start = std::ptr::with_exposed_provenance_mut(self.base + at);
        // SAFETY: the memory was asked for in `lay` with this size, it is filled with zeros at least,
        // and nobody else knows it while `self` is borrowed.
        Ok(unsafe { std::slice::from_raw_parts_mut(start, size) })
    }

    fn get(&mut self, at: usize) -> Out<u64> {
        let bytes = self.room(at, 8)?;
        Ok(bytes
            .iter()
            .rev()
            .fold(0, |all, &b| all << 8 | u64::from(b)))
    }

    fn put(&mut self, at: u64, value: u64) -> Out<()> {
        let at = usize::try_from(at).map_err(|_| "it points outside of itself")?;
        self.room(at, 8)?.copy_from_slice(&value.to_le_bytes());
        Ok(())
    }

    fn text(&mut self, at: usize) -> Out<Box<[u8]>> {
        if at >= self.texts_size {
            return Err("a name is outside of its names".into());
        }
        let (texts, size) = (self.texts, self.texts_size);
        let bytes = self.room(texts + at, size - at)?;
        let end = bytes
            .iter()
            .position(|&b| b == 0)
            .ok_or("a name has no end")?;
        Ok(bytes[..end].into())
    }

    /// Reads what it says about itself.
    fn dynamic(&mut self) -> Out<()> {
        let part = self.parts.iter().find(|part| part.kind == DYNAMIC);
        let part = *part.ok_or("it has no table of its parts")?;
        let mut all: HashMap<u64, usize> = HashMap::new();
        let mut needs = vec![];
        for i in 0..part.size / 16 {
            let at = part.at + i * 16;
            let (tag, value) = (self.get(at)?, self.get(at + 8)? as usize);
            match tag {
                0 => break,
                1 => needs.push(value),
                _ => drop(all.insert(tag, value)),
            }
        }
        self.table = all.clone();
        let of = |tag| all.get(&tag).copied();
        self.texts = of(5).ok_or("it has no names")?;
        self.texts_size = of(10).ok_or("it has no names")?;
        self.symbols = of(6).ok_or("it has no symbols")?;
        let (texts, size) = (self.texts, self.texts_size);
        self.room(texts, size)?;
        for need in needs {
            let name = String::from_utf8_lossy(&self.text(need)?).into_owned();
            self.needs.push(name);
        }
        self.count = match (of(4), of(0x6fff_fef5)) {
            (Some(hash), _) => self.get(hash)? as usize >> 32,
            (None, Some(hash)) => self.count_by_hash(hash)?,
            _ => 0,
        };
        if self.count > MOST {
            return Err("it has too many symbols".into());
        }
        for i in 1..self.count {
            let symbol = self.symbol(i)?;
            // Not the weak ones of other files, and nothing that only this library may use.
            if symbol.section == 0 || symbol.other & 3 == 2 {
                continue;
            }
            if symbol.info & 15 == 6 {
                let name = self.text(symbol.name as usize)?;
                self.threads.insert(name, symbol.value as usize);
                continue;
            }
            if (symbol.value as usize) < self.size {
                let name = self.text(symbol.name as usize)?;
                let at = self.base + symbol.value as usize;
                self.own.entry(name).or_insert(at);
            }
        }
        if let Some(begin) = of(12).filter(|&at| at > 0 && at < self.size) {
            self.begin = Some(begin);
        }
        if let (Some(at), Some(size)) = (of(25), of(27)) {
            self.room(at, size)?;
            self.first.push((at, size / 8));
        }
        self.connect_to_itself(&all)
    }

    /// How many symbols there are is only said by the longest chain of a table.
    fn count_by_hash(&mut self, at: usize) -> Out<usize> {
        let half = |library: &mut Self, at: usize| -> Out<usize> {
            Ok(word(library.room(at, 4)?, 0, 4)? as usize)
        };
        let buckets = half(self, at)?;
        let first = half(self, at + 4)?;
        let filter = half(self, at + 8)?;
        if buckets > MOST || filter > MOST || first > MOST {
            return Err("it has too many symbols".into());
        }
        let start = at + 16 + filter * 8;
        let mut last = 0;
        for i in 0..buckets {
            last = last.max(half(self, start + i * 4)?);
        }
        if last < first {
            return Ok(first);
        }
        let chain = start + buckets * 4;
        while half(self, chain + (last - first) * 4)? & 1 == 0 {
            last += 1;
        }
        Ok(last + 1)
    }

    fn symbol(&mut self, i: usize) -> Out<Symbol> {
        let at = self.symbols + i * 24;
        let bytes = self.room(at, 24)?;
        Ok(Symbol {
            name: word(bytes, 0, 4)? as u32,
            info: bytes[4],
            other: bytes[5],
            section: word(bytes, 6, 2)? as u16,
            value: word(bytes, 8, 8)?,
            size: word(bytes, 16, 8)?,
        })
    }

    /// Everything that only needs to know where the library is. The rest is left in `LINKS`.
    fn connect_to_itself(&mut self, all: &HashMap<u64, usize>) -> Out<()> {
        let of = |tag| all.get(&tag).copied();
        for (at, size) in [(36, 35), (0x6fff_e000, 0x6fff_e001)] {
            if let (Some(at), Some(size)) = (of(at), of(size)) {
                let bytes = self.room(at, size)?.to_vec();
                let words: Vec<u64> = bytes
                    .chunks_exact(8)
                    .map(|b| u64::from_le_bytes(b.try_into().unwrap_or_default()))
                    .collect();
                for at in relative(&words) {
                    let value = self.get(usize::try_from(at).map_err(|_| "it is damaged")?)?;
                    self.put(at, value.wrapping_add(self.base as u64))?;
                }
            }
        }
        Ok(())
    }

    /// Its connections, in whatever form they are written.
    fn links(&mut self) -> Out<Vec<Link>> {
        let all = self.table.clone();
        let mut out = vec![];
        for (at, size) in [(7, 8), (23, 2)] {
            if let (Some(&at), Some(&size)) = (all.get(&at), all.get(&size)) {
                if size / 24 > MOST {
                    return Err("it has too many connections".into());
                }
                let bytes = self.room(at, size)?;
                for one in bytes.chunks_exact(24) {
                    out.push(Link {
                        at: word(one, 0, 8)?,
                        info: word(one, 8, 8)?,
                        add: word(one, 16, 8)? as i64,
                    });
                }
            }
        }
        if let (Some(&at), Some(&size)) = (all.get(&0x6000_0011), all.get(&0x6000_0012)) {
            out.extend(unpacked(self.room(at, size)?)?);
        }
        Ok(out)
    }

    /// Connects it with what others have, and takes away the right to change its code.
    pub fn connect(
        &mut self,
        find: &dyn Fn(&str) -> Option<usize>,
        tls_of: &dyn Fn(&str) -> Option<(usize, usize)>,
    ) -> Out<()> {
        let mut known: HashMap<usize, u64> = HashMap::new();
        let mut stubs: Vec<(u64, String)> = vec![];
        let base = self.base as u64;
        for link in self.links()? {
            let (kind, symbol) = (link.info as u32, (link.info >> 32) as usize);
            let add = link.add as u64;
            match kind {
                0 => {}
                machine::RELATIVE => self.put(link.at, base.wrapping_add(add))?,
                machine::ABSOLUTE | machine::GLOBAL | machine::JUMP => {
                    let value = match known.get(&symbol) {
                        Some(&value) => value,
                        None => match self.reach(symbol, find)? {
                            Reached::At(value) => {
                                known.insert(symbol, value);
                                value
                            }
                            Reached::Missing(name) => {
                                stubs.push((link.at, name));
                                continue;
                            }
                        },
                    };
                    self.put(link.at, value.wrapping_add(add))?;
                }
                machine::CHOSEN => {
                    let (at, by) = (link.at as usize, link.add as usize);
                    self.room(at, 8)?;
                    self.room(by, 4)?;
                    self.chosen.push((at, by));
                }
                machine::TLS_MODULE | machine::TLS_OFFSET | machine::TLS_DESCRIPTOR => {
                    let (number, offset) = self.thread_symbol(symbol, tls_of)?;
                    let offset = offset.wrapping_add(link.add as usize) as u64;
                    match kind {
                        machine::TLS_MODULE => self.put(link.at, number as u64)?,
                        machine::TLS_OFFSET => self.put(link.at, offset)?,
                        _ => {
                            let way = crate::tls::resolver();
                            let way = way.ok_or("its threads are connected in an unknown way")?;
                            let found = crate::tls::descriptor(number, offset as usize);
                            self.put(link.at, way)?;
                            self.put(link.at.wrapping_add(8), found)?;
                        }
                    }
                }
                _ => return Err(format!("it has a connection of an unknown kind ({kind})")),
            }
        }
        self.stub(stubs)?;
        self.protect()
    }

    fn reach(&mut self, number: usize, find: &dyn Fn(&str) -> Option<usize>) -> Out<Reached> {
        if number == 0 {
            return Ok(Reached::At(0));
        }
        if number >= self.count.max(1) && self.count > 0 {
            return Err("it uses a symbol that is none".into());
        }
        let symbol = self.symbol(number)?;
        if symbol.section != 0 && symbol.info >> 4 == 0 {
            return Ok(Reached::At((self.base as u64).wrapping_add(symbol.value)));
        }
        let name = self.text(symbol.name as usize)?;
        if let Some(&at) = self.own.get(&name) {
            return Ok(Reached::At(at as u64));
        }
        let name = String::from_utf8_lossy(&name);
        match find(&name) {
            Some(at) => Ok(Reached::At(at as u64)),
            None if symbol.info >> 4 == 2 => Ok(Reached::At(0)),
            None => Ok(Reached::Missing(name.into_owned())),
        }
    }

    fn thread_symbol(
        &mut self,
        number: usize,
        tls_of: &dyn Fn(&str) -> Option<(usize, usize)>,
    ) -> Out<(usize, usize)> {
        let own = self.tls.map(|tls| tls.number);
        if number == 0 {
            return Ok((own.ok_or("it has no memory for threads")?, 0));
        }
        let symbol = self.symbol(number)?;
        if symbol.section != 0 {
            let own = own.ok_or("it has no memory for threads")?;
            return Ok((own, symbol.value as usize));
        }
        let name = String::from_utf8_lossy(&self.text(symbol.name as usize)?).into_owned();
        tls_of(&name).ok_or_else(|| format!("nobody has \"{name}\""))
    }

    /// Where a variable is that each thread has, if this library brings it.
    pub fn thread_place(&self, name: &str) -> Option<(usize, usize)> {
        let offset = self.threads.get(name.as_bytes())?;
        Some((self.tls?.number, *offset))
    }

    /// A function that nobody has gets one that says so when it is called.
    fn stub(&mut self, stubs: Vec<(u64, String)>) -> Out<()> {
        if stubs.is_empty() {
            return Ok(());
        }
        let mut places: HashMap<String, usize> = HashMap::new();
        for (_, name) in &stubs {
            let next = places.len();
            places.entry(name.clone()).or_insert(next);
        }
        let size = up(places.len() * STUB);
        // SAFETY: this asks for new memory, and nothing that is there is touched.
        let memory = unsafe {
            libc::mmap(
                std::ptr::null_mut(),
                size,
                libc::PROT_READ | libc::PROT_WRITE,
                libc::MAP_PRIVATE | libc::MAP_ANONYMOUS,
                -1,
                0,
            )
        };
        if memory == libc::MAP_FAILED {
            return Err("there is no memory for it".into());
        }
        for (name, &i) in &places {
            let name: &'static str = String::leak(format!("{name}\0"));
            let code = stub(
                name.as_ptr().expose_provenance() as u64,
                missing as *const () as u64,
            );
            // SAFETY: there is room for so many stubs in the memory from above.
            unsafe {
                let to = memory.cast::<u8>().add(i * STUB);
                std::ptr::copy_nonoverlapping(code.as_ptr(), to, STUB);
            }
        }
        protect(
            memory.expose_provenance(),
            size,
            libc::PROT_READ | libc::PROT_EXEC,
        )?;
        for (at, name) in &stubs {
            self.put(
                *at,
                (memory.expose_provenance() + places[name] * STUB) as u64,
            )?;
        }
        self.missing = places.into_keys().collect();
        self.missing.sort();
        Ok(())
    }

    fn protect(&mut self) -> Out<()> {
        for part in self.parts.iter().filter(|part| part.kind == LOAD) {
            let (start, end) = (part.at & !(PAGE - 1), up(part.at + part.size));
            let mut rights = 0;
            for (bit, right) in [
                (1, libc::PROT_EXEC),
                (2, libc::PROT_WRITE),
                (4, libc::PROT_READ),
            ] {
                if part.rights & bit != 0 {
                    rights |= right;
                }
            }
            if rights & libc::PROT_EXEC != 0 {
                if rights & libc::PROT_WRITE != 0 {
                    return Err("it wants to change its own code".into());
                }
                sync(self.base + start, end - start);
            }
            protect(self.base + start, end - start, rights)?;
        }
        if self.chosen.is_empty() {
            for part in self.parts.iter().filter(|part| part.kind == RELRO) {
                let (start, end) = (part.at & !(PAGE - 1), (part.at + part.size) & !(PAGE - 1));
                if end > start {
                    protect(self.base + start, end - start, libc::PROT_READ)?;
                }
            }
        }
        Ok(())
    }

    pub fn find(&self, name: &str) -> Option<usize> {
        self.own.get(name.as_bytes()).copied()
    }

    pub fn tls(&self) -> Option<Tls> {
        self.tls
    }

    pub fn base(&self) -> usize {
        self.base
    }

    pub fn holds(&self, address: usize) -> bool {
        (self.base..self.base + self.size).contains(&address)
    }

    /// The function that an address belongs to.
    pub fn nearest(&self, address: usize) -> Option<(&[u8], usize)> {
        let below = self.own.iter().filter(|&(_, &at)| at <= address);
        let (name, at) = below.max_by_key(|&(_, at)| at)?;
        Some((name, *at))
    }

    /// What runs before anything else, in this order. Code of the library decides some places here, so
    /// this may only be called by who may run it.
    pub fn first(&mut self) -> Vec<u64> {
        for (at, by) in std::mem::take(&mut self.chosen) {
            let by = std::ptr::with_exposed_provenance::<c_void>(self.base + by);
            // SAFETY: this is how such functions are called: with what the processor can do.
            let value = unsafe {
                let choose: extern "C" fn(u64, u64) -> u64 = std::mem::transmute(by);
                choose(
                    libc::getauxval(libc::AT_HWCAP),
                    libc::getauxval(libc::AT_HWCAP2),
                )
            };
            let _ = self.put(at as u64, value);
        }
        let mut out: Vec<u64> = vec![];
        out.extend(self.begin.map(|at| (self.base + at) as u64));
        for (at, count) in self.first.clone() {
            for i in 0..count {
                let function = self.get(at + i * 8).unwrap_or_default();
                if function != 0 && function != u64::MAX {
                    out.push(function);
                }
            }
        }
        out
    }
}

enum Reached {
    At(u64),
    Missing(String),
}

fn protect(at: usize, size: usize, rights: i32) -> Out<()> {
    // SAFETY: both callers only give memory that they have asked for themselves.
    let done = unsafe { libc::mprotect(std::ptr::with_exposed_provenance_mut(at), size, rights) };
    if done == 0 {
        Ok(())
    } else {
        Err("its memory cannot be protected".into())
    }
}

const STUB: usize = 32;

/// Code that calls a function with the name of what is missing.
#[cfg(target_arch = "aarch64")]
fn stub(name: u64, function: u64) -> [u8; STUB] {
    let mut out = [0; STUB];
    out[0..4].copy_from_slice(&0x5800_0080_u32.to_le_bytes()); // ldr x0, the first number
    out[4..8].copy_from_slice(&0x5800_00b0_u32.to_le_bytes()); // ldr x16, the second one
    out[8..12].copy_from_slice(&0xd61f_0200_u32.to_le_bytes()); // br x16
    out[16..24].copy_from_slice(&name.to_le_bytes());
    out[24..32].copy_from_slice(&function.to_le_bytes());
    out
}

#[cfg(target_arch = "x86_64")]
fn stub(name: u64, function: u64) -> [u8; STUB] {
    let mut out = [0xcc; STUB];
    out[0..2].copy_from_slice(&[0x48, 0xbf]); // movabs rdi, the first number
    out[2..10].copy_from_slice(&name.to_le_bytes());
    out[10..12].copy_from_slice(&[0x48, 0xb8]); // movabs rax, the second one
    out[12..20].copy_from_slice(&function.to_le_bytes());
    out[20..22].copy_from_slice(&[0xff, 0xe0]); // jmp rax
    out
}

/// The processor may still have something older in its memory for code.
#[cfg(target_arch = "aarch64")]
fn sync(at: usize, size: usize) {
    for line in (at..at + size).step_by(16) {
        // SAFETY: this changes nothing but caches, for memory that is there.
        unsafe { std::arch::asm!("dc cvau, {0}", in(reg) line, options(nostack)) };
    }
    // SAFETY: as above.
    unsafe { std::arch::asm!("dsb ish", options(nostack)) };
    for line in (at..at + size).step_by(16) {
        // SAFETY: as above.
        unsafe { std::arch::asm!("ic ivau, {0}", in(reg) line, options(nostack)) };
    }
    // SAFETY: as above.
    unsafe { std::arch::asm!("dsb ish", "isb", options(nostack)) };
}

#[cfg(target_arch = "x86_64")]
fn sync(_: usize, _: usize) {}

/// Where a library ends up that calls what nobody has.
extern "C" fn missing(name: *const c_char) -> ! {
    // SAFETY: only the stubs from above call this, with texts that were made for them.
    let name = unsafe { CStr::from_ptr(name) }.to_string_lossy();
    crate::talk::give_up(&format!("native function {name} is not supported"))
}

#[test]
fn packed_connections_are_read() {
    // Two groups: three places 8 apart with the same kind, and two with everything of their own.
    let mut bytes = b"APS2".to_vec();
    bytes.extend([5, 0x80, 0x20]); // 5 in all, from 0x1000 on
    bytes.extend([3, 1 | 2, 8, 23]);
    bytes.extend([2, 8, 16, 5, 1, 8, 6, 0x7f]);
    let links = unpacked(&bytes).expect("they are right");
    let all: Vec<_> = links.iter().map(|l| (l.at, l.info, l.add)).collect();
    assert_eq!(
        all,
        [
            (0x1008, 23, 0),
            (0x1010, 23, 0),
            (0x1018, 23, 0),
            (0x1028, 5, 1),
            (0x1030, 6, 0)
        ]
    );
    assert!(unpacked(&bytes[..9]).is_err());
}

#[test]
fn places_are_counted_from_bits() {
    assert_eq!(relative(&[0x100, 0b1011, 3]), [0x100, 0x108, 0x118, 0x300]);
}

#[test]
fn files_that_are_no_libraries_are_refused() {
    assert!(Library::lay("a", b"", 1).is_err());
    assert!(Library::lay("a", &[0x7f; 400], 1).is_err());
}
