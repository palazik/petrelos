// SPDX-License-Identifier: GPL-3.0-or-later
//! What is quick: looking into folders and files, new folders and names, and saving.

use std::ffi::{CString, OsStr, OsString};
use std::fs::File;
use std::io::{Read, Write};
use std::os::fd::{AsFd, BorrowedFd};
use std::os::unix::ffi::OsStringExt;
use std::path::{Path, PathBuf};
use std::time::{Duration, Instant};

use petrel_shell::{
    Contents, Details, FileAnswer, FileCommand, FileEntry, FileKind, Listing, Opened, Sort, View,
    Zone,
};
use rustix::fs::{
    AtFlags, FileType, Mode, OFlags, RenameFlags, openat, readlinkat, renameat, renameat_with,
    statat, unlinkat,
};
use rustix::io::Errno;

use crate::carry::free_name;
use crate::disk::{Disk, Found, changed, check_name, file_type, kind, name, names, read};
use crate::picture;
use crate::trouble::{Result, Trouble};

/// More than this is not listed. No folder on the phone comes near it.
const MOST_ENTRIES: usize = 5000;
/// How much of a text is read. Only one that is not longer can be changed.
const MOST_TEXT: usize = 128 << 10;
/// How much is shown of what is neither a text nor a picture.
const MOST_BYTES: usize = 4096;
/// How long to count what is in a folder.
const PATIENCE: Duration = Duration::from_secs(2);

pub fn answer(disk: &Disk, command: FileCommand) -> FileAnswer {
    disk.furnish();
    let say = |trouble: Trouble| trouble.to_string();
    match command {
        FileCommand::List { folder, sort } => {
            FileAnswer::Listing(list(disk, &folder, sort).map_err(say))
        }
        FileCommand::Open(path) => FileAnswer::Opened(open(disk, &path).map(Box::new).map_err(say)),
        FileCommand::Details(path) => FileAnswer::Details(details(disk, &path).map_err(say)),
        FileCommand::Make { folder, name } => {
            FileAnswer::Done(make(disk, &folder, &name).map_err(say))
        }
        FileCommand::Rename { path, name } => {
            FileAnswer::Done(rename(disk, &path, &name).map_err(say))
        }
        FileCommand::Save {
            folder,
            name,
            contents,
        } => FileAnswer::Done(save(disk, &folder, &name, contents).map_err(say)),
        FileCommand::Write { path, contents } => {
            FileAnswer::Done(write(disk, &path, contents).map_err(say))
        }
        FileCommand::Copy { .. }
        | FileCommand::Move { .. }
        | FileCommand::Delete(_)
        | FileCommand::Cancel => FileAnswer::Over(Ok(None)),
    }
}

pub fn list(disk: &Disk, folder: &Path, sort: Sort) -> Result<Listing> {
    let found = disk.find(folder)?;
    let open = disk.folder(&found)?;
    let mut entries = Vec::new();
    let mut more = false;
    for entry in names(open.as_fd())? {
        let (name, kind) = entry?;
        if entries.len() == MOST_ENTRIES {
            more = true;
            break;
        }
        entries.extend(look_at(disk, &found, open.as_fd(), &name, kind));
    }
    entries.sort_by(|a, b| sort.order(a, b));
    let space = match found.zone {
        Zone::Home => Some(disk.space()?),
        _ => None,
    };
    Ok(Listing {
        folder: found.path,
        zone: found.zone,
        entries,
        more,
        space,
    })
}

/// `None` if it went away meanwhile.
fn look_at(
    disk: &Disk,
    parent: &Found,
    folder: BorrowedFd,
    name: &CString,
    told: FileType,
) -> Option<FileEntry> {
    let text = OsString::from_vec(name.to_bytes().to_vec());
    let path = parent.path.join(&text);
    let mut entry = FileEntry {
        kind: kind(told, &text),
        name: text,
        size: None,
        changed: None,
        items: None,
    };
    let leads_to_folder = |path: &Path| {
        let target = disk.find(path);
        target.is_ok_and(|target| file_type(&target.stat) == FileType::Directory)
    };
    if parent.zone == Zone::Names {
        // Not even their sizes mean anything.
        if told == FileType::Symlink {
            let folder = leads_to_folder(&path);
            entry.kind = FileKind::Link { folder };
        }
        return Some(entry);
    }
    let stat = statat(folder, name, AtFlags::SYMLINK_NOFOLLOW).ok()?;
    entry.kind = kind(file_type(&stat), &entry.name);
    entry.changed = changed(&stat);
    match entry.kind {
        FileKind::Link { .. } => {
            let folder = leads_to_folder(&path);
            entry.kind = FileKind::Link { folder };
        }
        FileKind::Folder => {
            let inside = disk.find(&path).ok().filter(|it| it.zone != Zone::Names);
            entry.items = inside.and_then(|inside| {
                let inside = disk.folder(&inside).ok()?;
                Some(names(inside.as_fd()).ok()?.take(MOST_ENTRIES).count())
            });
        }
        FileKind::Special => {}
        _ => entry.size = Some(stat.st_size as u64),
    }
    Some(entry)
}

pub fn open(disk: &Disk, path: &Path) -> Result<Opened> {
    let found = disk.find(path)?;
    let view = match look_into(disk, &found) {
        Ok(view) => view,
        // The rest about it can still be told.
        Err(trouble) => View::Closed(trouble.to_string()),
    };
    Ok(Opened {
        path: found.path,
        zone: found.zone,
        view,
    })
}

fn look_into(disk: &Disk, found: &Found) -> Result<View> {
    if found.zone == Zone::Names {
        return Err(Trouble::Names);
    }
    if file_type(&found.stat) != FileType::RegularFile {
        return Err(Trouble::NotAFile);
    }
    let (Some(folder), Some(last)) = (found.path.parent(), found.path.file_name()) else {
        return Err(Trouble::NotAFile);
    };
    if FileKind::of(last) == FileKind::Package {
        return Ok(View::Package);
    }
    let folder = disk.folder(&disk.find(folder)?)?;
    let (file, stat) = read(folder.as_fd(), &name(last)?)?;
    let mut file = File::from(file);
    let mut start = Vec::new();
    (&mut file)
        .take(MOST_TEXT as u64 + 1)
        .read_to_end(&mut start)?;
    if picture::is_one(&start) {
        return match picture::read(start, file, stat.st_size as u64) {
            Ok((photo, size)) => Ok(View::Picture {
                photo: photo.into(),
                size,
            }),
            Err(why) => Err(Trouble::Other(why)),
        };
    }
    let whole = start.len() <= MOST_TEXT;
    if let Some(text) = text(&start[..start.len().min(MOST_TEXT)], whole) {
        return Ok(View::Text { text, whole });
    }
    start.truncate(MOST_BYTES);
    Ok(View::Bytes(start))
}

/// Text, if it is some. Where it was cut, the last letter may be incomplete.
fn text(bytes: &[u8], whole: bool) -> Option<String> {
    if bytes.contains(&0) {
        return None;
    }
    match std::str::from_utf8(bytes) {
        Ok(text) => Some(text.to_owned()),
        Err(error) if !whole && error.error_len().is_none() => {
            let good = &bytes[..error.valid_up_to()];
            Some(String::from_utf8_lossy(good).into_owned())
        }
        Err(_) => None,
    }
}

pub fn details(disk: &Disk, path: &Path) -> Result<Details> {
    let (Some(parent), Some(last)) = (path.parent(), path.file_name()) else {
        return about(disk, disk.find(path)?, OsStr::new("/"));
    };
    let parent = disk.find(parent)?;
    let folder = disk.folder(&parent)?;
    let last_name = name(last)?;
    let stat = statat(&folder, &last_name, AtFlags::SYMLINK_NOFOLLOW)?;
    if file_type(&stat) != FileType::Symlink {
        return about(disk, disk.find(&parent.path.join(last))?, last);
    }
    // About the link itself, and not about where it leads.
    let to = readlinkat(&folder, &last_name, Vec::new())?;
    let path = parent.path.join(last);
    let target = disk.find(&path);
    let is_folder = target.is_ok_and(|it| file_type(&it.stat) == FileType::Directory);
    Ok(Details {
        path,
        zone: parent.zone,
        kind: FileKind::Link { folder: is_folder },
        size: None,
        files: 0,
        folders: 0,
        more: false,
        changed: changed(&stat),
        leads_to: Some(PathBuf::from(OsString::from_vec(to.into_bytes()))),
    })
}

fn about(disk: &Disk, found: Found, last: &OsStr) -> Result<Details> {
    let mut details = Details {
        zone: found.zone,
        kind: kind(file_type(&found.stat), last),
        size: None,
        files: 0,
        folders: 0,
        more: false,
        changed: changed(&found.stat),
        leads_to: None,
        path: found.path.clone(),
    };
    if found.zone == Zone::Names {
        details.changed = None;
        return Ok(details);
    }
    match details.kind {
        FileKind::Folder => {
            details.size = Some(0);
            let folder = disk.folder(&found)?;
            let until = Instant::now() + PATIENCE;
            let device = found.stat.st_dev;
            add_up(folder.as_fd(), device, &mut details, until, 0);
        }
        FileKind::Link { .. } | FileKind::Special => {}
        _ => details.size = Some(found.stat.st_size as u64),
    }
    Ok(details)
}

/// Counts what is in a folder and in all folders in it. It stays on one file system, so it keeps out
/// of the kernel's own.
fn add_up(folder: BorrowedFd, device: u64, sum: &mut Details, until: Instant, depth: usize) {
    let Ok(names) = names(folder) else {
        sum.more = true;
        return;
    };
    for entry in names {
        if Instant::now() > until {
            sum.more = true;
            return;
        }
        let Ok((name, _)) = entry else {
            sum.more = true;
            return;
        };
        let Ok(stat) = statat(folder, &name, AtFlags::SYMLINK_NOFOLLOW) else {
            continue;
        };
        if file_type(&stat) != FileType::Directory {
            sum.files += 1;
            if file_type(&stat) == FileType::RegularFile {
                sum.size = sum
                    .size
                    .map(|size| size.saturating_add(stat.st_size as u64));
            }
            continue;
        }
        sum.folders += 1;
        if stat.st_dev != device {
            continue;
        }
        let flags = OFlags::RDONLY | OFlags::DIRECTORY | OFlags::NOFOLLOW | OFlags::CLOEXEC;
        match openat(folder, &name, flags, Mode::empty()) {
            Ok(inside) if depth < 100 => add_up(inside.as_fd(), device, sum, until, depth + 1),
            _ => sum.more = true,
        }
    }
}

pub fn make(disk: &Disk, folder: &Path, name: &OsStr) -> Result<PathBuf> {
    let path = folder.join(checked(name)?);
    let (folder, name) = disk.own(&path)?;
    rustix::fs::mkdirat(&folder, &name, Mode::from_raw_mode(0o755))?;
    Ok(path)
}

/// A name that can be put behind a folder: it leads nowhere else.
fn checked(name: &OsStr) -> Result<&OsStr> {
    check_name(name)?;
    Ok(name)
}

pub fn rename(disk: &Disk, path: &Path, new: &OsStr) -> Result<PathBuf> {
    let to = path.with_file_name(checked(new)?);
    let (folder, old) = disk.own(path)?;
    if to.as_os_str() != path.as_os_str() {
        // What is there is never replaced.
        renameat_with(&folder, &old, &folder, name(new)?, RenameFlags::NOREPLACE)?;
    }
    Ok(to)
}

/// Bytes for a file, however long they take to make.
fn bytes(contents: Contents) -> Result<Vec<u8>> {
    match contents {
        Contents::Text(text) => Ok(text.into_bytes()),
        Contents::Drawing(drawing) => picture::draw(&drawing).map_err(Trouble::Other),
    }
}

pub fn save(disk: &Disk, folder: &Path, new: &OsStr, contents: Contents) -> Result<PathBuf> {
    check_name(new)?;
    disk.need(folder)?;
    save_bytes(disk, folder, new, bytes(contents)?)
}

pub fn save_bytes(disk: &Disk, folder: &Path, new: &OsStr, bytes: Vec<u8>) -> Result<PathBuf> {
    let open = disk.home(folder)?;
    enough(disk, bytes.len() as u64)?;
    let draft = draft(open.as_fd(), &bytes)?;
    let named = settle(open.as_fd(), &draft, new);
    if named.is_err() {
        let _ = unlinkat(&open, &draft, AtFlags::empty());
    }
    Ok(folder.join(named?))
}

/// Gives a draft its name, or one like it that is free. Returns that name.
pub fn settle(folder: BorrowedFd, draft: &CString, new: &OsStr) -> Result<OsString> {
    // Another name if somebody was faster.
    for _ in 0..8 {
        let name = free_name(folder, new)?;
        match renameat_with(folder, draft, folder, &name, RenameFlags::NOREPLACE) {
            Ok(()) => return Ok(OsString::from_vec(name.into_bytes())),
            Err(Errno::EXIST) => {}
            Err(error) => return Err(error.into()),
        }
    }
    Err(Errno::EXIST.into())
}

pub fn write(disk: &Disk, path: &Path, contents: Contents) -> Result<PathBuf> {
    write_bytes(disk, path, &bytes(contents)?)
}

pub fn write_bytes(disk: &Disk, path: &Path, bytes: &[u8]) -> Result<PathBuf> {
    let (folder, name) = disk.own(path)?;
    if let Ok(stat) = statat(&folder, &name, AtFlags::SYMLINK_NOFOLLOW)
        && file_type(&stat) != FileType::RegularFile
    {
        return Err(Trouble::NotAFile);
    }
    enough(disk, bytes.len() as u64)?;
    let draft = draft(folder.as_fd(), bytes)?;
    // All of it is there, or the old file still is.
    if let Err(error) = renameat(&folder, &draft, &folder, &name) {
        let _ = unlinkat(&folder, &draft, AtFlags::empty());
        return Err(error.into());
    }
    Ok(path.to_owned())
}

pub fn enough(disk: &Disk, needs: u64) -> Result<()> {
    let free = disk.space()?.free;
    if needs > free {
        return Err(Trouble::NoSpace { needs, free });
    }
    Ok(())
}

/// Writes a new file under a name that nobody uses, to give it its real name once it is whole.
fn draft(folder: BorrowedFd, bytes: &[u8]) -> Result<CString> {
    let (mut file, name) = empty_draft(folder)?;
    if let Err(error) = file.write_all(bytes) {
        let _ = unlinkat(folder, &name, AtFlags::empty());
        return Err(error.into());
    }
    Ok(name)
}

pub fn empty_draft(folder: BorrowedFd) -> Result<(File, CString)> {
    let flags = OFlags::WRONLY | OFlags::CREATE | OFlags::EXCL | OFlags::NOFOLLOW | OFlags::CLOEXEC;
    let mut n = 0;
    loop {
        let name = CString::new(format!(".unfinished-{n}")).expect("it has no zeros");
        match openat(folder, &name, flags, Mode::from_raw_mode(0o644)) {
            Ok(file) => return Ok((File::from(file), name)),
            Err(Errno::EXIST) if n < 1000 => n += 1,
            Err(error) => return Err(error.into()),
        }
    }
}
