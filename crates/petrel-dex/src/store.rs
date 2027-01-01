// SPDX-License-Identifier: GPL-3.0-or-later
//! What an app has saved, as bytes that a host can keep between two runs.
use crate::Result;
use std::collections::BTreeMap;

const MARK: &[u8] = b"petrel store 1\n";
const BROKEN: &str = "the saved data is broken";
/// All that one app may save, in bytes.
pub(crate) const LIMIT: usize = 16 << 20;
/// What an entry costs by itself.
const EACH: usize = 160;
/// The group of settings in which the times of files are kept. No app can have one of that name.
const TIMES: &str = "\0times";

/// A setting. Numbers from before kinds were kept are only numbers.
#[derive(Clone, Debug, PartialEq)]
pub(crate) enum Stored {
    Num(i64),
    Text(String),
    /// A number of a kind that the framework knows.
    Typed(u8, i64),
    /// Several texts.
    Many(Vec<String>),
}

#[derive(Clone, Default)]
pub struct Store {
    prefs: BTreeMap<(String, String), Stored>,
    files: BTreeMap<String, Vec<u8>>,
    size: usize,
}

fn cost(value: &Stored) -> usize {
    EACH + match value {
        Stored::Num(_) | Stored::Typed(..) => 8,
        Stored::Text(text) => text.len(),
        Stored::Many(texts) => texts.iter().map(|t| t.len() + 24).sum(),
    }
}

impl Store {
    /// How much it is, all in all.
    pub(crate) fn size(&self) -> usize {
        self.size
    }

    fn grow(&mut self, more: usize) -> bool {
        let fits = self.size + more <= LIMIT;
        if fits {
            self.size += more;
        }
        fits
    }

    pub(crate) fn pref(&self, group: &str, key: &str) -> Option<&Stored> {
        self.prefs.get(&(group.to_owned(), key.to_owned()))
    }

    pub(crate) fn keys(&self, group: &str) -> Vec<String> {
        let from = (group.to_owned(), String::new());
        let own = self
            .prefs
            .range(from..)
            .take_while(|((g, _), _)| g == group);
        own.map(|((_, key), _)| key.clone()).collect()
    }

    /// Keeps a setting, or forgets it. False if there is no room.
    pub(crate) fn set_pref(&mut self, group: &str, key: &str, value: Option<Stored>) -> bool {
        let name = (group.to_owned(), key.to_owned());
        if let Some(old) = self.prefs.remove(&name) {
            self.size -= cost(&old) + group.len() + key.len();
        }
        match value {
            Some(value) if self.grow(cost(&value) + group.len() + key.len()) => {
                self.prefs.insert(name, value);
                true
            }
            Some(_) => false,
            None => true,
        }
    }

    pub(crate) fn file(&self, name: &str) -> Option<&[u8]> {
        self.files.get(name).map(Vec::as_slice)
    }

    /// The names of files that start with something.
    pub(crate) fn names<'a>(&'a self, start: &'a str) -> impl Iterator<Item = &'a str> {
        let from = self.files.range(start.to_owned()..);
        from.map(|(name, _)| name.as_str())
            .take_while(move |name| name.starts_with(start))
    }

    /// Writes into a file at a place, and makes it if need be. False if there is no room.
    pub(crate) fn write(&mut self, name: &str, at: usize, bytes: &[u8], time: i64) -> bool {
        if !self.files.contains_key(name) {
            if !self.grow(EACH + name.len()) {
                return false;
            }
            self.files.insert(name.to_owned(), vec![]);
        }
        let Some(len) = self.files.get(name).map(Vec::len) else {
            return false;
        };
        let Some(end) = at.checked_add(bytes.len()) else {
            return false;
        };
        if end > len && !self.grow(end - len) {
            return false;
        }
        if let Some(file) = self.files.get_mut(name) {
            file.resize(end.max(len), 0);
            file[at..end].copy_from_slice(bytes);
        }
        self.set_pref(TIMES, name, Some(Stored::Num(time)))
    }

    pub(crate) fn cut(&mut self, name: &str, len: usize) -> bool {
        let Some(file) = self.files.get_mut(name) else {
            return false;
        };
        let old = file.len();
        if len > old {
            return self.write(name, old, &vec![0; (len - old).min(LIMIT)], self.time(name));
        }
        file.truncate(len);
        file.shrink_to_fit();
        self.size -= old - len;
        true
    }

    pub(crate) fn remove(&mut self, name: &str) -> bool {
        let Some(file) = self.files.remove(name) else {
            return false;
        };
        self.size -= EACH + name.len() + file.len();
        self.set_pref(TIMES, name, None);
        true
    }

    pub(crate) fn rename(&mut self, from: &str, to: &str) -> bool {
        let Some(file) = self.files.get(from).cloned() else {
            return false;
        };
        let time = self.time(from);
        self.remove(from);
        self.remove(to);
        self.write(to, 0, &file, time)
    }

    /// When a file was written.
    pub(crate) fn time(&self, name: &str) -> i64 {
        match self.pref(TIMES, name) {
            Some(Stored::Num(time)) => *time,
            _ => 0,
        }
    }

    pub(crate) fn set_time(&mut self, name: &str, time: i64) {
        if self.files.contains_key(name) {
            self.set_pref(TIMES, name, Some(Stored::Num(time)));
        }
    }
}

fn put(out: &mut Vec<u8>, bytes: &[u8]) {
    out.extend((bytes.len() as u32).to_le_bytes());
    out.extend(bytes);
}

struct Reader<'a>(&'a [u8]);

impl<'a> Reader<'a> {
    fn take(&mut self, count: usize) -> Result<&'a [u8]> {
        let (part, rest) = self.0.split_at_checked(count).ok_or(BROKEN)?;
        self.0 = rest;
        Ok(part)
    }

    fn count(&mut self) -> Result<usize> {
        let bytes = self.take(4)?.try_into().map_err(|_| BROKEN)?;
        Ok(u32::from_le_bytes(bytes) as usize)
    }

    fn long(&mut self) -> Result<i64> {
        let bytes = self.take(8)?.try_into().map_err(|_| BROKEN)?;
        Ok(i64::from_le_bytes(bytes))
    }

    fn bytes(&mut self) -> Result<&'a [u8]> {
        let count = self.count()?;
        self.take(count)
    }

    fn text(&mut self) -> Result<String> {
        let bytes = self.bytes()?.to_vec();
        String::from_utf8(bytes).map_err(|_| BROKEN.into())
    }

    fn setting(&mut self) -> Result<Stored> {
        Ok(match self.take(1)? {
            [0] => Stored::Num(self.long()?),
            [1] => Stored::Text(self.text()?),
            [2] => {
                let mut texts = vec![];
                for _ in 0..self.count()? {
                    texts.push(self.text()?);
                }
                Stored::Many(texts)
            }
            [kind @ 3..=6] => Stored::Typed(*kind, self.long()?),
            _ => return Err(BROKEN.into()),
        })
    }
}

impl Store {
    pub fn to_bytes(&self) -> Vec<u8> {
        let mut out = MARK.to_vec();
        out.extend((self.prefs.len() as u32).to_le_bytes());
        for ((group, key), value) in &self.prefs {
            put(&mut out, group.as_bytes());
            put(&mut out, key.as_bytes());
            match value {
                Stored::Num(number) => {
                    out.push(0);
                    out.extend(number.to_le_bytes());
                }
                Stored::Text(text) => {
                    out.push(1);
                    put(&mut out, text.as_bytes());
                }
                Stored::Many(texts) => {
                    out.push(2);
                    out.extend((texts.len() as u32).to_le_bytes());
                    for text in texts {
                        put(&mut out, text.as_bytes());
                    }
                }
                Stored::Typed(kind, number) => {
                    out.push(*kind);
                    out.extend(number.to_le_bytes());
                }
            }
        }
        out.extend((self.files.len() as u32).to_le_bytes());
        for (name, bytes) in &self.files {
            put(&mut out, name.as_bytes());
            put(&mut out, bytes);
        }
        out
    }

    /// Reads what `to_bytes` wrote. Anything else is an error.
    pub fn from_bytes(bytes: &[u8]) -> Result<Self> {
        let mut reader = Reader(bytes.strip_prefix(MARK).ok_or(BROKEN)?);
        let mut store = Self::default();
        for _ in 0..reader.count()? {
            let (group, key) = (reader.text()?, reader.text()?);
            let value = reader.setting()?;
            store.size += cost(&value) + group.len() + key.len();
            store.prefs.insert((group, key), value);
        }
        for _ in 0..reader.count()? {
            let name = reader.text()?;
            let bytes = reader.bytes()?.to_vec();
            store.size += EACH + name.len() + bytes.len();
            store.files.insert(name, bytes);
        }
        if reader.0.is_empty() {
            Ok(store)
        } else {
            Err(BROKEN.into())
        }
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    fn some() -> Store {
        let mut store = Store::default();
        for (key, value) in [
            ("number", Stored::Num(-7)),
            ("text", Stored::Text("ä".into())),
            ("typed", Stored::Typed(3, 1)),
            ("many", Stored::Many(vec!["a".into(), String::new()])),
        ] {
            assert!(store.set_pref("group", key, Some(value)));
        }
        assert!(store.write("file", 0, &[0, 255], 5));
        store
    }

    #[test]
    fn a_store_survives_and_broken_bytes_are_refused() {
        let store = some();
        let bytes = store.to_bytes();
        let again = Store::from_bytes(&bytes).unwrap();
        assert_eq!(again.to_bytes(), bytes);
        assert_eq!(again.file("file"), Some(&[0, 255][..]));
        assert_eq!(again.size(), store.size());
        assert_eq!(again.keys("group"), ["many", "number", "text", "typed"]);
        for end in 0..bytes.len() {
            assert!(Store::from_bytes(&bytes[..end]).is_err(), "{end}");
        }
        for at in 0..bytes.len() {
            let mut broken = bytes.clone();
            broken[at] ^= 0x80;
            let _ = Store::from_bytes(&broken); // no panic, and no large allocation
        }
    }

    #[test]
    fn a_store_has_an_end_and_counts_what_goes() {
        let mut store = some();
        let size = store.size();
        assert!(store.write("big", 0, &vec![1; 1 << 20], 1));
        assert!(!store.write("big", LIMIT, &[1], 1));
        assert!(!store.write("big", usize::MAX, &[1], 1));
        assert!(store.write("big", 1, &[2], 1));
        assert!(store.cut("big", 2));
        assert_eq!(store.file("big"), Some(&[1, 2][..]));
        assert!(store.rename("big", "new") && store.remove("new"));
        assert_eq!(store.size(), size);
        assert!(store.names("fi").eq(["file"]));
    }
}
