// SPDX-License-Identifier: GPL-3.0-or-later
//! Finds things, and says what may be done with them.

use std::ffi::{CString, OsStr, OsString};
use std::os::fd::{AsFd, BorrowedFd, OwnedFd};
use std::os::unix::ffi::{OsStrExt, OsStringExt};
use std::path::{Component, Path, PathBuf};
use std::sync::Once;

use petrel_shell::{DOCUMENTS, DOWNLOADS, FileKind, HOME, PICTURES, Space, VIDEOS, Zone};
use rustix::fs::{
    AtFlags, CWD, Dir, FileType, Mode, OFlags, ResolveFlags, Stat, StatFs, fstat, fstatfs, mkdirat,
    openat, openat2, readlinkat, statat,
};
use rustix::io::Errno;

use crate::trouble::{Result, Trouble};

/// Where files are switches and devices.
const NAMES: [&str; 3] = ["/dev", "/proc", "/sys"];

/// File systems that show the inside of the kernel, wherever somebody may have put them.
const KERNEL: [u64; 20] = [
    0x0000_9FA0, // proc
    0x6265_6572, // sysfs
    0x6462_6720, // debugfs
    0x7472_6163, // tracefs
    0x6265_6570, // configfs
    0x6165_676C, // pstore
    0x0000_1CD1, // devpts
    0x0027_E0EB, // cgroup
    0x6367_7270, // cgroup2
    0x7363_6673, // securityfs
    0xF97C_FF8C, // selinuxfs
    0xCAFE_4A11, // bpf
    0x6C6F_6F70, // binderfs
    0xDE5E_81E4, // efivarfs
    0x0A64_7361, // functionfs
    0x6573_5543, // fusectl
    0x1980_0202, // mqueue
    0x0000_0187, // autofs
    0x4249_4E4D, // binfmt_misc
    0x6E73_6673, // nsfs
];
const TMPFS: u64 = 0x0102_1994;
const RAMFS: u64 = 0x8584_58F6;

/// Memory that files never take, because the phone needs it to go on.
const RESERVE: u64 = 512 << 20;

const NEW_FOLDER: Mode = Mode::from_raw_mode(0o755);

/// Something that exists, after all links.
pub struct Found {
    /// It can be asked about, but not read.
    pub fd: OwnedFd,
    pub path: PathBuf,
    pub zone: Zone,
    pub stat: Stat,
}

pub struct Disk {
    /// The folder that is shown as "/".
    root: PathBuf,
    /// The folders at home are made once. Whoever deletes one does not want it.
    furnished: Once,
}

fn kind_of_fs(about: &StatFs) -> u64 {
    // It has another type on each architecture, and only the lower half counts.
    about.f_type as u64 & 0xFFFF_FFFF
}

pub fn file_type(stat: &Stat) -> FileType {
    FileType::from_raw_mode(stat.st_mode)
}

/// What a thing is, by its type and its name.
pub fn kind(kind: FileType, name: &OsStr) -> FileKind {
    match kind {
        FileType::Directory => FileKind::Folder,
        FileType::RegularFile => FileKind::of(name),
        FileType::Symlink => FileKind::Link { folder: false },
        _ => FileKind::Special,
    }
}

/// Seconds since 1970, if the clock was set when it was changed.
pub fn changed(stat: &Stat) -> Option<i64> {
    // Without the real time, the phone's clock begins near 1970.
    (stat.st_mtime > 1_000_000_000).then_some(stat.st_mtime)
}

/// Whether something can be called this.
pub fn check_name(name: &OsStr) -> Result<()> {
    let bytes = name.as_bytes();
    let bad = |why| Err(Trouble::BadName(why));
    match bytes {
        b"" => bad("It needs a name"),
        b"." | b".." => bad("This name has another meaning"),
        _ if bytes.contains(&b'/') => bad("A name can't have a / in it"),
        _ if bytes.contains(&0) => bad("A name can't have this sign in it"),
        _ if bytes.len() > 255 => bad("The name is too long"),
        _ => Ok(()),
    }
}

impl Disk {
    pub fn new(root: PathBuf) -> Self {
        // What the kernel tells about paths has no links in it.
        let root = root.canonicalize().unwrap_or(root);
        Self {
            root,
            furnished: Once::new(),
        }
    }

    /// Makes the home folder and what belongs in it, the first time.
    pub fn furnish(&self) {
        self.furnished.call_once(|| {
            for folder in [HOME, DOCUMENTS, PICTURES, DOWNLOADS] {
                // It may be there already, and if it cannot be made, the first look at it tells.
                let _ = self.make_folder(folder);
            }
        });
    }

    fn make_folder(&self, folder: &str) -> Result<()> {
        if folder == HOME {
            let root = self.root()?;
            let name = OsStr::new(HOME.trim_start_matches('/'));
            return Ok(mkdirat(&root, name, NEW_FOLDER)?);
        }
        let (folder, name) = self.own(Path::new(folder))?;
        Ok(mkdirat(&folder, &name, NEW_FOLDER)?)
    }

    /// Makes sure that one of the folders at home is there, for somebody who wants to save something.
    pub fn need(&self, folder: &Path) -> Result<()> {
        for known in [HOME, DOCUMENTS, PICTURES, DOWNLOADS, VIDEOS] {
            // Nobody may have looked at any files yet, and then not even the home folder is there.
            if folder == Path::new(known) || known == HOME {
                match self.make_folder(known) {
                    Ok(()) | Err(Trouble::Kernel(Errno::EXIST)) => {}
                    Err(trouble) => return Err(trouble),
                }
            }
        }
        Ok(())
    }

    fn root(&self) -> Result<OwnedFd> {
        let flags = OFlags::PATH | OFlags::DIRECTORY | OFlags::CLOEXEC;
        Ok(openat(CWD, &self.root, flags, Mode::empty())?)
    }

    /// Finds something to look at, and follows links. They cannot lead out of the root. Nothing is
    /// opened with this, so nothing happens to a device.
    pub fn find(&self, path: &Path) -> Result<Found> {
        let root = self.root()?;
        let resolve = ResolveFlags::IN_ROOT | ResolveFlags::NO_MAGICLINKS;
        let flags = OFlags::PATH | OFlags::CLOEXEC;
        let fd = match openat2(&root, path, flags, Mode::empty(), resolve) {
            Err(Errno::LOOP) => return Err(Trouble::Other("this link leads nowhere".to_owned())),
            other => other?,
        };
        let path = self.path_of(fd.as_fd())?;
        let stat = fstat(&fd)?;
        let zone = zone(&path, fd.as_fd())?;
        Ok(Found {
            fd,
            path,
            zone,
            stat,
        })
    }

    /// Where something really is, as the kernel sees it.
    fn path_of(&self, fd: BorrowedFd) -> Result<PathBuf> {
        use std::os::fd::AsRawFd;
        let link = format!("/proc/self/fd/{}", fd.as_raw_fd());
        let real = readlinkat(CWD, link, Vec::new())?;
        let real = PathBuf::from(OsString::from_vec(real.into_bytes()));
        let inside = real.strip_prefix(&self.root);
        let inside = inside.map_err(|_| Trouble::Outside)?;
        Ok(Path::new("/").join(inside))
    }

    /// Opens a folder to look into, wherever it is.
    pub fn folder(&self, found: &Found) -> Result<OwnedFd> {
        let flags = OFlags::RDONLY | OFlags::DIRECTORY | OFlags::CLOEXEC;
        Ok(openat(&found.fd, c".", flags, Mode::empty())?)
    }

    /// Opens a folder in which something shall be changed. It has to be the home folder or in it, and
    /// this is the only way to get one: the kernel refuses links, ".." and other file systems.
    pub fn home(&self, folder: &Path) -> Result<OwnedFd> {
        let inside = folder.strip_prefix(HOME).map_err(|_| Trouble::Outside)?;
        if !inside
            .components()
            .all(|part| matches!(part, Component::Normal(_)))
        {
            return Err(Trouble::Outside);
        }
        let flags = OFlags::RDONLY | OFlags::DIRECTORY | OFlags::CLOEXEC;
        let resolve = ResolveFlags::BENEATH
            | ResolveFlags::NO_SYMLINKS
            | ResolveFlags::NO_MAGICLINKS
            | ResolveFlags::NO_XDEV;
        let open = |from: &OwnedFd, path: &Path| openat2(from, path, flags, Mode::empty(), resolve);
        let home = open(&self.root()?, Path::new(HOME.trim_start_matches('/')))?;
        if inside.as_os_str().is_empty() {
            return Ok(home);
        }
        Ok(open(&home, inside)?)
    }

    /// The folder and the name of something that shall be changed. It is in the home folder, and not
    /// that folder itself.
    pub fn own(&self, path: &Path) -> Result<(OwnedFd, CString)> {
        let (Some(folder), Some(name)) = (path.parent(), path.file_name()) else {
            return Err(Trouble::Outside);
        };
        // "a/.." has no name, but "a/../b" has.
        let folder = self.home(folder)?;
        Ok((folder, self::name(name)?))
    }

    /// How much room files at home have.
    pub fn space(&self) -> Result<Space> {
        let about = fstatfs(self.home(Path::new(HOME))?)?;
        let in_memory = matches!(kind_of_fs(&about), TMPFS | RAMFS);
        let mut free = (about.f_blocks > 0)
            .then(|| (about.f_bavail as u64).saturating_mul(about.f_bsize as u64));
        if in_memory {
            // The rest of the phone lives in the same memory.
            let left = available_memory().map(|left| left.saturating_sub(RESERVE));
            free = [free, left].into_iter().flatten().min();
        }
        Ok(Space {
            free: free.unwrap_or(0),
            in_memory,
        })
    }
}

/// What may be done with something, by where it is and by the file system it is on.
fn zone(path: &Path, fd: BorrowedFd) -> Result<Zone> {
    let named = NAMES.iter().any(|name| path.starts_with(name));
    if named || KERNEL.contains(&kind_of_fs(&fstatfs(fd)?)) {
        Ok(Zone::Names)
    } else if path.starts_with(HOME) {
        Ok(Zone::Home)
    } else {
        Ok(Zone::System)
    }
}

fn available_memory() -> Option<u64> {
    let text = std::fs::read_to_string("/proc/meminfo").ok()?;
    let line = text
        .lines()
        .find_map(|line| line.strip_prefix("MemAvailable:"))?;
    let kilobytes: u64 = line.split_whitespace().next()?.parse().ok()?;
    Some(kilobytes * 1024)
}

pub fn name(name: &OsStr) -> Result<CString> {
    check_name(name)?;
    CString::new(name.as_bytes()).map_err(|_| Trouble::BadName("A name can't have this sign in it"))
}

/// Opens a file to read it. It is none of the kernel's own, and has contents.
pub fn read(folder: BorrowedFd, name: &CString) -> Result<(OwnedFd, Stat)> {
    // Asked first: opening a device can already do something.
    let before = statat(folder, name, AtFlags::SYMLINK_NOFOLLOW)?;
    if file_type(&before) != FileType::RegularFile {
        return Err(Trouble::NotAFile);
    }
    let flags = OFlags::RDONLY | OFlags::NOFOLLOW | OFlags::NONBLOCK | OFlags::CLOEXEC;
    let path = OFlags::PATH | OFlags::NOFOLLOW | OFlags::CLOEXEC;
    let about = openat(folder, name, path, Mode::empty())?;
    if KERNEL.contains(&kind_of_fs(&fstatfs(&about)?)) {
        return Err(Trouble::Names);
    }
    let file = openat(folder, name, flags, Mode::empty())?;
    let stat = fstat(&file)?;
    if file_type(&stat) != FileType::RegularFile {
        return Err(Trouble::NotAFile);
    }
    Ok((file, stat))
}

/// The names in a folder.
pub fn names(folder: BorrowedFd) -> Result<impl Iterator<Item = Result<(CString, FileType)>>> {
    let entries = Dir::read_from(folder)?.filter_map(|entry| match entry {
        Ok(entry) => {
            let name = entry.file_name();
            let dots = matches!(name.to_bytes(), b"." | b"..");
            (!dots).then(|| Ok((name.to_owned(), entry.file_type())))
        }
        Err(error) => Some(Err(error.into())),
    });
    Ok(entries)
}
