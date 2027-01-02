// SPDX-License-Identifier: GPL-3.0-or-later
//! Some Android apps bring libraries: code for the processor itself. This crate loads them, gives them
//! the functions of Android's C library and of JNI that they call, and runs them for `petrel-dex`.
//! Their code does what it wants in the memory of its process, so that process has to be locked first:
//! see `petrel-android`.

mod c;
mod call;
mod dl;
mod elf;
mod files;
mod jni;
mod names;
mod talk;
mod tls;

use std::sync::atomic::Ordering;
use std::sync::{Arc, Mutex, OnceLock};

pub use elf::FOLDER;
use elf::Library;
pub use talk::Native;
use talk::lock;

/// The libraries of Android that are there, as far as somebody asks.
const SYSTEM: [&str; 5] = [
    "libc.so",
    "libm.so",
    "libdl.so",
    "liblog.so",
    "libstdc++.so",
];

/// There is one app in a process, and its libraries stay until the end.
static LIBRARIES: OnceLock<Arc<Libraries>> = OnceLock::new();

/// All libraries of an app, connected with each other.
pub struct Libraries {
    all: Vec<Mutex<Library>>,
    names: Vec<String>,
    /// Those that could not be loaded, and why.
    broken: Vec<(String, String)>,
    /// Those that have begun.
    begun: Mutex<Vec<String>>,
}

/// Something that Android has, for libraries.
fn system(name: &str) -> Option<usize> {
    if let Some(at) = c::find(name) {
        return Some(at);
    }
    let same = |name: &str| {
        let i = names::SAME
            .binary_search_by(|(one, _)| (*one).cmp(name))
            .ok()?;
        Some(names::SAME[i].1 as *const () as usize)
    };
    // Where files and times are large anyway, a name with this number is another one for the same.
    same(name).or_else(|| same(name.strip_suffix("64")?))
}

/// Loads the libraries of an app, which are given with their names. Nothing of them runs yet. After
/// this, no memory has to become code any more.
pub fn load(files: Vec<(String, Vec<u8>)>) -> Native {
    tls::keep_apart();
    let processors = std::thread::available_parallelism().map_or(1, usize::from);
    c::PROCESSORS.store(processors as i32, Ordering::Relaxed);
    let (mut all, mut broken) = (vec![], vec![]);
    for (name, bytes) in files {
        match Library::lay(&name, &bytes, all.len() + 1) {
            Ok(library) => all.push(Some(library)),
            Err(why) => broken.push((name, why)),
        }
    }
    for i in 0..all.len() {
        let Some(mut library) = all[i].take() else {
            continue;
        };
        let order = order(&all, &library);
        let find = |name: &str| {
            let others = order.iter().filter_map(|&i| all[i].as_ref());
            let found = others.filter_map(|library| library.find(name)).next();
            found.or_else(|| system(name))
        };
        let tls = |name: &str| {
            let mut others = order.iter().filter_map(|&i| all[i].as_ref());
            others.find_map(|library| library.thread_place(name))
        };
        match library.connect(&find, &tls) {
            Ok(()) => all[i] = Some(library),
            Err(why) => broken.push((library.name.clone(), why)),
        }
    }
    let all: Vec<Library> = all.into_iter().flatten().collect();
    all.iter().filter_map(Library::tls).for_each(tls::add);
    let libraries = Arc::new(Libraries {
        names: all.iter().map(|library| library.name.clone()).collect(),
        all: all.into_iter().map(Mutex::new).collect(),
        broken,
        begun: Mutex::new(vec![]),
    });
    let _ = LIBRARIES.set(libraries.clone());
    Native::new(libraries)
}

/// Where a library looks for things, one after the other: in those that it needs, and in what these
/// need.
fn order(all: &[Option<Library>], library: &Library) -> Vec<usize> {
    let mut out = vec![];
    let mut next = library.needs.clone();
    while !next.is_empty() {
        let mut later = vec![];
        for name in next {
            let has = |one: &Option<Library>| one.as_ref().is_some_and(|one| one.name == name);
            if let Some(i) = all.iter().position(has)
                && !out.contains(&i)
            {
                out.push(i);
                later.extend(all[i].iter().flat_map(|one| one.needs.clone()));
            }
        }
        next = later;
    }
    out
}

impl Libraries {
    fn number(&self, name: &str) -> Option<usize> {
        self.names.iter().position(|one| one == name)
    }

    fn with<T>(&self, name: &str, what: impl FnOnce(&mut Library) -> T) -> Option<T> {
        let library = self.all.get(self.number(name)?)?;
        Some(what(&mut lock(library)))
    }

    /// Looks at one after the other until there is an answer.
    fn each<T>(&self, mut what: impl FnMut(&Library) -> Option<T>) -> Option<T> {
        self.all.iter().find_map(|library| what(&lock(library)))
    }

    fn broken(&self, name: &str) -> Option<&str> {
        let found = self.broken.iter().find(|(one, _)| one == name);
        found.map(|(_, why)| why.as_str())
    }

    /// A library and all that it needs, the ones that others need first. Only those that have not
    /// begun.
    fn needed(&self, name: &str, begun: &[String], out: &mut Vec<String>, seen: &mut Vec<String>) {
        if seen.iter().chain(begun).any(|one| one == name) {
            return;
        }
        seen.push(name.to_owned());
        if let Some(needs) = self.with(name, |library| library.needs.clone()) {
            for need in needs {
                self.needed(&need, begun, out, seen);
            }
            out.push(name.to_owned());
        }
    }

    /// The functions that run before a library is used. They are only given once.
    fn first(&self, name: &str) -> Vec<u64> {
        let mut begun = lock(&self.begun);
        let mut all = vec![];
        self.needed(name, &begun, &mut all, &mut vec![]);
        let mut out = vec![];
        for name in all {
            out.extend(self.with(&name, Library::first).unwrap_or_default());
            begun.push(name);
        }
        out
    }

    fn find_from(&self, i: usize, symbol: &str) -> Option<usize> {
        let (found, mut next) = {
            let library = lock(self.all.get(i)?);
            (library.find(symbol), library.needs.clone())
        };
        if found.is_some() {
            return found;
        }
        let mut seen: Vec<String> = vec![];
        while let Some(name) = next.pop() {
            if seen.contains(&name) {
                continue;
            }
            let found = self.with(&name, |one| (one.find(symbol), one.needs.clone()));
            seen.push(name);
            match found {
                Some((Some(at), _)) => return Some(at),
                Some((None, needs)) => next.extend(needs),
                None => {}
            }
        }
        system(symbol)
    }

    fn find_anywhere(&self, symbol: &str) -> Option<usize> {
        self.find_begun(symbol).or_else(|| system(symbol))
    }

    fn find_begun(&self, symbol: &str) -> Option<usize> {
        let begun = lock(&self.begun).clone();
        begun
            .iter()
            .find_map(|name| self.with(name, |library| library.find(symbol))?)
    }

    /// What is missing in Android's own libraries, by the library that wants it.
    pub fn missing(&self) -> Vec<(String, Vec<String>)> {
        let of = |library: &Mutex<Library>| {
            let library = lock(library);
            (library.name.clone(), library.missing.clone())
        };
        let all = self.all.iter().map(of);
        all.filter(|(_, missing)| !missing.is_empty()).collect()
    }
}
