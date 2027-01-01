// SPDX-License-Identifier: GPL-3.0-or-later
//! What can take long: copying, moving and deleting. It can be stopped at any point, and then nothing
//! is left half done.

use std::cell::Cell;
use std::ffi::{CString, OsStr};
use std::fs::File;
use std::io::{ErrorKind, Read, Write};
use std::os::fd::{AsFd, BorrowedFd, OwnedFd};
use std::os::unix::ffi::OsStrExt;
use std::path::{Path, PathBuf};
use std::sync::atomic::{AtomicBool, Ordering};
use std::time::{Duration, Instant};

use petrel_shell::{Verb, Work, Zone, label};
use rustix::fs::{
    AtFlags, FileType, Mode, OFlags, RenameFlags, Stat, Timespec, Timestamps, fstat, futimens,
    mkdirat, openat, readlinkat, renameat_with, statat, symlinkat, unlinkat,
};
use rustix::io::Errno;

use crate::disk::{Disk, file_type, name, names, read};
use crate::trouble::{Result, Trouble, about};

/// How much is copied before it looks whether it shall stop.
const PIECE: usize = 1 << 20;
/// Folders inside each other. Each one keeps a file open.
const DEEPEST: usize = 200;
/// How often it tells how far it is.
const PAUSE: Duration = Duration::from_millis(40);

pub struct Carrier<'a, F: Fn(Work)> {
    disk: &'a Disk,
    stop: &'a AtomicBool,
    tell: F,
    told: Cell<Option<Instant>>,
    /// Bytes and things, those that are done and all.
    bytes: Cell<(u64, u64)>,
    things: Cell<(usize, usize)>,
}

/// A thing in a folder that is open.
struct Source {
    folder: OwnedFd,
    name: CString,
    stat: Stat,
    path: PathBuf,
}

/// Which thing it is, whatever it is called: names can be given to others while this works.
#[derive(Debug, Clone, Copy, PartialEq, Eq)]
struct Identity(u64, u64);

impl Identity {
    fn of(stat: &Stat) -> Self {
        Self(stat.st_dev, stat.st_ino)
    }

    /// Fails if something else has this name now.
    fn check(self, folder: BorrowedFd, name: &CString) -> Result<()> {
        if Self::of(&statat(folder, name, AtFlags::SYMLINK_NOFOLLOW)?) == self {
            Ok(())
        } else {
            Err(Errno::NOENT.into())
        }
    }
}

fn folder_flags() -> OFlags {
    OFlags::RDONLY | OFlags::DIRECTORY | OFlags::NOFOLLOW | OFlags::CLOEXEC
}

/// `name`, or one like it that is still free: "a.txt", "a (2).txt", "a (3).txt".
pub fn free_name(folder: BorrowedFd, name: &OsStr) -> Result<CString> {
    let free = |name: &CString| match statat(folder, name, AtFlags::SYMLINK_NOFOLLOW) {
        Err(Errno::NOENT) => Ok(true),
        Ok(_) => Ok(false),
        Err(error) => Err(Trouble::from(error)),
    };
    let first = self::name(name)?;
    if free(&first)? {
        return Ok(first);
    }
    let stem = Path::new(name).file_stem().unwrap_or(name).as_bytes();
    let end = &name.as_bytes()[stem.len()..];
    let (stem, number) = numbered(stem);
    for n in number + 1..number + 10_000 {
        let sign = format!(" ({n})");
        let mut stem = stem;
        while stem.len() + sign.len() + end.len() > 255 {
            stem = shorter(stem).ok_or(Errno::NAMETOOLONG)?;
        }
        let next = [stem, sign.as_bytes(), end].concat();
        let next = self::name(OsStr::from_bytes(&next))?;
        if free(&next)? {
            return Ok(next);
        }
    }
    Err(Errno::EXIST.into())
}

/// Splits "a (2)" into "a" and 2.
fn numbered(stem: &[u8]) -> (&[u8], u32) {
    let split = || {
        let text = std::str::from_utf8(stem).ok()?.strip_suffix(')')?;
        let (before, number) = text.rsplit_once(" (")?;
        let digits = number.len() < 6 && number.bytes().all(|c| c.is_ascii_digit());
        let number = number.parse().ok().filter(|_| digits)?;
        (!before.is_empty()).then_some((before.as_bytes(), number))
    };
    split().unwrap_or((stem, 1))
}

/// Without the last letter.
fn shorter(stem: &[u8]) -> Option<&[u8]> {
    let mut end = stem.len().checked_sub(1)?;
    while end > 0 && stem[end] & 0xC0 == 0x80 {
        end -= 1;
    }
    (end > 0).then_some(&stem[..end])
}

impl<'a, F: Fn(Work)> Carrier<'a, F> {
    pub fn new(disk: &'a Disk, stop: &'a AtomicBool, tell: F) -> Self {
        Self {
            disk,
            stop,
            tell,
            told: Cell::new(None),
            bytes: Cell::new((0, 0)),
            things: Cell::new((0, 0)),
        }
    }

    fn go_on(&self) -> Result<()> {
        if self.stop.load(Ordering::Relaxed) {
            return Err(Trouble::Stopped);
        }
        Ok(())
    }

    fn report(&self, verb: Verb) {
        let now = Instant::now();
        if self.told.get().is_some_and(|told| now - told < PAUSE) {
            return;
        }
        self.told.set(Some(now));
        let ((bytes, all_bytes), (done, all)) = (self.bytes.get(), self.things.get());
        // Many small files take their time, too: each one counts like some bytes.
        const EACH: u64 = 16 << 10;
        let weight = |bytes: u64, things: usize| (bytes + things as u64 * EACH) as f64;
        let part = weight(bytes, done) / weight(all_bytes, all).max(1.0);
        (self.tell)(Work {
            verb,
            part: part.min(1.0) as f32,
            done,
            all,
        });
    }

    fn done(&self, bytes: u64, things: usize, verb: Verb) {
        let ((b, all_b), (t, all_t)) = (self.bytes.get(), self.things.get());
        // A file may have grown since it was counted.
        self.bytes.set((b + bytes, all_b.max(b + bytes)));
        self.things.set((t + things, all_t.max(t + things)));
        self.report(verb);
    }

    fn source(&self, path: &Path) -> Result<Source> {
        let (Some(parent), Some(last)) = (path.parent(), path.file_name()) else {
            return Err(Trouble::IntoItself); // all there is
        };
        let parent = self.disk.find(parent)?;
        if parent.zone == Zone::Names {
            return Err(Trouble::Names);
        }
        let folder = self.disk.folder(&parent)?;
        let name = name(last)?;
        let stat = statat(&folder, &name, AtFlags::SYMLINK_NOFOLLOW)?;
        Ok(Source {
            folder,
            name,
            stat,
            path: parent.path.join(last),
        })
    }

    /// Counts what there is to do.
    fn count(&self, folder: BorrowedFd, name: &CString, depth: usize) -> Result<()> {
        self.go_on()?;
        let stat = statat(folder, name, AtFlags::SYMLINK_NOFOLLOW)?;
        let (bytes, things) = (self.bytes.get().1, self.things.get().1);
        self.things.set((0, things + 1));
        match file_type(&stat) {
            FileType::RegularFile => {
                self.bytes
                    .set((0, bytes.saturating_add(stat.st_size as u64)));
            }
            FileType::Directory => {
                if depth > DEEPEST {
                    return Err(Trouble::TooDeep);
                }
                let inside = openat(folder, name, folder_flags(), Mode::empty())?;
                for entry in names(inside.as_fd())? {
                    self.count(inside.as_fd(), &entry?.0, depth + 1)?;
                }
            }
            _ => {}
        }
        Ok(())
    }

    /// Copies or moves things into a folder at home. Nothing there is ever replaced. What there is to
    /// say about it afterwards, if anything.
    pub fn carry(
        &self,
        paths: &[PathBuf],
        to: &Path,
        verb: Verb,
    ) -> std::result::Result<Option<String>, String> {
        self.disk.furnish();
        let target = self.disk.home(to).map_err(|trouble| trouble.to_string())?;
        let result = self.prepare(paths, to, verb);
        let sources = result.map_err(|(path, trouble)| tell(&path, &trouble))?;
        let all = sources.len();
        let mut renamed = Vec::new();
        for (i, source) in sources.iter().enumerate() {
            let result = match verb {
                Verb::Move => self.move_one(source, target.as_fd()),
                _ => self.copy_one(source, target.as_fd()),
            };
            match result {
                Ok(name) if name != source.name => renamed.push(name),
                Ok(_) => {}
                Err(trouble) => return ended(verb, i, all, &source.path, &trouble),
            }
        }
        Ok(match renamed.as_slice() {
            [] => None,
            [only] => {
                let name = label(OsStr::from_bytes(only.to_bytes()));
                Some(format!("The name was taken. This one is called “{name}”"))
            }
            many => Some(format!(
                "{} names were taken, so these have a number now",
                many.len()
            )),
        })
    }

    /// Finds out whether it can work, before anything is changed.
    fn prepare(
        &self,
        paths: &[PathBuf],
        to: &Path,
        verb: Verb,
    ) -> std::result::Result<Vec<Source>, (PathBuf, Trouble)> {
        let mut sources = Vec::new();
        for path in paths {
            let check = || {
                let source = self.source(path)?;
                let folder = file_type(&source.stat) == FileType::Directory;
                if folder && to.starts_with(&source.path) {
                    return Err(Trouble::IntoItself);
                }
                if verb == Verb::Move {
                    self.disk.own(&source.path)?;
                    if source.path.parent() == Some(to) {
                        return Err(Trouble::AlreadyThere);
                    }
                } else {
                    self.count(source.folder.as_fd(), &source.name, 0)?;
                }
                Ok(source)
            };
            sources.push(check().map_err(|trouble| (path.clone(), trouble))?);
        }
        if verb == Verb::Move {
            self.things.set((0, sources.len()));
        } else {
            let needs = self.bytes.get().1;
            let free = self.disk.space().map_err(|t| (to.to_owned(), t))?.free;
            if needs > free {
                return Err((to.to_owned(), Trouble::NoSpace { needs, free }));
            }
        }
        Ok(sources)
    }

    fn move_one(&self, source: &Source, target: BorrowedFd) -> Result<CString> {
        self.go_on()?;
        // The folder that something leaves has to be at home, too.
        let (folder, name) = self.disk.own(&source.path)?;
        Identity::of(&source.stat).check(folder.as_fd(), &name)?;
        loop {
            let new = free_name(target, OsStr::from_bytes(name.to_bytes()))?;
            match renameat_with(&folder, &name, target, &new, RenameFlags::NOREPLACE) {
                Ok(()) => {
                    self.done(0, 1, Verb::Move);
                    return Ok(new);
                }
                Err(Errno::EXIST) => {} // somebody was faster
                Err(Errno::INVAL) => return Err(Trouble::IntoItself),
                Err(error) => return Err(error.into()),
            }
        }
    }

    fn copy_one(&self, source: &Source, target: BorrowedFd) -> Result<CString> {
        let new = free_name(target, OsStr::from_bytes(source.name.to_bytes()))?;
        let mut made = None;
        let from = (source.folder.as_fd(), &source.name);
        let result = self.copy(from, (target, &new), 0, &mut made);
        if let Err(trouble) = result {
            // The copy only, also if it was renamed meanwhile. Stopping must not stop this.
            if let Some(made) = made
                && let Some(name) = name_of(target, &new, made)
            {
                let _ = remove(target, &name, Some(made), 0, &|| Ok(()));
            }
            return Err(trouble);
        }
        Ok(new)
    }

    /// `made` tells what there is now that is new, whole or not.
    fn copy(
        &self,
        (from, name): (BorrowedFd, &CString),
        (to, new): (BorrowedFd, &CString),
        depth: usize,
        made: &mut Option<Identity>,
    ) -> Result<()> {
        self.go_on()?;
        let named = |trouble: Trouble| match trouble {
            Trouble::Stopped | Trouble::Inside(_) => trouble,
            // Which one of many it was.
            _ if depth > 0 => {
                let name = OsStr::from_bytes(name.to_bytes());
                Trouble::Inside(about(name, &trouble))
            }
            _ => trouble,
        };
        let stat = statat(from, name, AtFlags::SYMLINK_NOFOLLOW)?;
        match file_type(&stat) {
            FileType::RegularFile => self.copy_file((from, name), (to, new), made),
            FileType::Symlink => {
                let target = readlinkat(from, name, Vec::new())?;
                symlinkat(&target, to, new)?;
                *made = Some(Identity::of(&statat(to, new, AtFlags::SYMLINK_NOFOLLOW)?));
                self.done(0, 1, Verb::Copy);
                Ok(())
            }
            FileType::Directory if depth > DEEPEST => Err(Trouble::TooDeep),
            FileType::Directory => {
                let inside = openat(from, name, folder_flags(), Mode::empty())?;
                mkdirat(to, new, Mode::from_raw_mode(0o755))?;
                let copy = openat(to, new, folder_flags(), Mode::empty())?;
                *made = Some(Identity::of(&fstat(&copy)?));
                for entry in names(inside.as_fd())? {
                    let (name, _) = entry?;
                    let from = (inside.as_fd(), &name);
                    self.copy(from, (copy.as_fd(), &name), depth + 1, &mut None)?;
                }
                let _ = futimens(&copy, &times(&stat));
                self.done(0, 1, Verb::Copy);
                Ok(())
            }
            _ => Err(Trouble::NotAFile),
        }
        .map_err(named)
    }

    fn copy_file(
        &self,
        (from, name): (BorrowedFd, &CString),
        (to, new): (BorrowedFd, &CString),
        made: &mut Option<Identity>,
    ) -> Result<()> {
        let (source, stat) = read(from, name)?;
        let flags =
            OFlags::WRONLY | OFlags::CREATE | OFlags::EXCL | OFlags::NOFOLLOW | OFlags::CLOEXEC;
        let copy = openat(to, new, flags, Mode::from_raw_mode(0o644))?;
        *made = Some(Identity::of(&fstat(&copy)?));
        let (mut source, mut copy) = (File::from(source), File::from(copy));
        let mut piece = vec![0; PIECE.min(stat.st_size as usize + 1)];
        loop {
            self.go_on()?;
            let count = match source.read(&mut piece) {
                Ok(0) => break,
                Ok(count) => count,
                Err(error) if error.kind() == ErrorKind::Interrupted => continue,
                Err(error) => return Err(error.into()),
            };
            copy.write_all(&piece[..count])?;
            self.done(count as u64, 0, Verb::Copy);
        }
        let _ = futimens(&copy, &times(&stat));
        self.done(0, 1, Verb::Copy);
        Ok(())
    }

    /// Deletes things at home for good.
    pub fn delete(&self, paths: &[PathBuf]) -> std::result::Result<Option<String>, String> {
        // First what they are, because counting can take long.
        let mut things = Vec::new();
        for path in paths {
            let thing = || {
                let (folder, name) = self.disk.own(path)?;
                let stat = statat(&folder, &name, AtFlags::SYMLINK_NOFOLLOW)?;
                Ok(Identity::of(&stat))
            };
            things.push(thing().map_err(|trouble| tell(path, &trouble))?);
        }
        for path in paths {
            let count = || {
                let (folder, name) = self.disk.own(path)?;
                self.count(folder.as_fd(), &name, 0)
            };
            count().map_err(|trouble| tell(path, &trouble))?;
        }
        for (i, (path, thing)) in paths.iter().zip(things).enumerate() {
            let delete = || {
                let (folder, name) = self.disk.own(path)?;
                remove(folder.as_fd(), &name, Some(thing), 0, &|| {
                    self.go_on()?;
                    self.done(0, 1, Verb::Delete);
                    Ok(())
                })
            };
            if let Err(trouble) = delete() {
                return ended(Verb::Delete, i, paths.len(), path, &trouble);
            }
        }
        Ok(None)
    }
}

fn times(stat: &Stat) -> Timestamps {
    let time = Timespec {
        tv_sec: stat.st_mtime,
        tv_nsec: stat.st_mtime_nsec as _,
    };
    Timestamps {
        last_access: time,
        last_modification: time,
    }
}

fn tell(path: &Path, trouble: &Trouble) -> String {
    match (trouble, path.file_name()) {
        (Trouble::NoSpace { .. } | Trouble::Stopped | Trouble::Inside(_), _) | (_, None) => {
            trouble.to_string()
        }
        (_, Some(name)) => about(name, trouble),
    }
}

/// It ended before all was done. Being stopped is no problem, but worth a word.
fn ended(
    verb: Verb,
    done: usize,
    all: usize,
    path: &Path,
    trouble: &Trouble,
) -> std::result::Result<Option<String>, String> {
    let did = match verb {
        Verb::Copy => "copied",
        Verb::Move => "moved",
        Verb::Delete => "deleted",
    };
    match (trouble, all) {
        (Trouble::Stopped, 1) if verb == Verb::Delete => {
            Ok(Some("Stopped. A part of it may be deleted".to_owned()))
        }
        (Trouble::Stopped, 1) => Ok(Some(format!("Stopped. Nothing was {did}"))),
        (Trouble::Stopped, _) => Ok(Some(format!("Stopped. {done} of {all} were {did}"))),
        (_, 1) => Err(tell(path, trouble)),
        _ => Err(format!(
            "{}. {done} of {all} were {did}",
            tell(path, trouble)
        )),
    }
}

/// What this thing in a folder is called now. Most likely it is still `name`.
fn name_of(folder: BorrowedFd, name: &CString, thing: Identity) -> Option<CString> {
    if thing.check(folder, name).is_ok() {
        return Some(name.clone());
    }
    let mut names = names(folder).ok()?.flatten().map(|entry| entry.0);
    names.find(|name| thing.check(folder, name).is_ok())
}

/// Removes something and everything in it, but only if it is `thing`. Links are removed, and not
/// followed. `each` is asked before every single thing.
fn remove(
    folder: BorrowedFd,
    name: &CString,
    thing: Option<Identity>,
    depth: usize,
    each: &dyn Fn() -> Result<()>,
) -> Result<()> {
    let other = |stat: &Stat| thing.is_some_and(|thing| thing != Identity::of(stat));
    let stat = statat(folder, name, AtFlags::SYMLINK_NOFOLLOW)?;
    if other(&stat) {
        return Err(Errno::NOENT.into());
    }
    if file_type(&stat) != FileType::Directory {
        each()?;
        return Ok(unlinkat(folder, name, AtFlags::empty())?);
    }
    if depth > DEEPEST {
        return Err(Trouble::TooDeep);
    }
    let inside = openat(folder, name, folder_flags(), Mode::empty())?;
    let stat = fstat(&inside)?;
    // Another file system in here is none of ours.
    if stat.st_dev != fstat(folder)?.st_dev {
        return Err(Trouble::Outside);
    }
    if other(&stat) {
        return Err(Errno::NOENT.into());
    }
    // All names first: a folder that changes while it is read may skip some.
    let entries = names(inside.as_fd())?.collect::<Result<Vec<_>>>()?;
    for (name, _) in entries {
        remove(inside.as_fd(), &name, None, depth + 1, each)?;
    }
    each()?;
    Ok(unlinkat(folder, name, AtFlags::REMOVEDIR)?)
}
