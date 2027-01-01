// SPDX-License-Identifier: GPL-3.0-or-later
//! A file for a film of the screen. It has its name from the beginning, because it can be played even
//! if nobody ends it.

use std::ffi::{CString, OsStr};
use std::fs::File;
use std::os::fd::{AsFd, OwnedFd};
use std::os::unix::ffi::OsStrExt;
use std::path::{Path, PathBuf};

use petrel_shell::VIDEOS;
use rustix::fs::{AtFlags, Mode, OFlags, openat, unlinkat};
use rustix::io::Errno;

use crate::carry::free_name;
use crate::disk::{Disk, check_name};
use crate::trouble::{Result, about};

pub struct FilmFile {
    disk: Disk,
    folder: OwnedFd,
    name: CString,
}

impl FilmFile {
    /// Begins a file among the videos, and returns what to write to. It gets another name if there is
    /// one like it.
    pub fn begin(root: PathBuf, name: &str) -> std::result::Result<(Self, File), String> {
        let begin = || -> Result<_> {
            check_name(name.as_ref())?;
            let disk = Disk::new(root);
            disk.need(Path::new(VIDEOS))?;
            let folder = disk.home(Path::new(VIDEOS))?;
            let flags =
                OFlags::WRONLY | OFlags::CREATE | OFlags::EXCL | OFlags::NOFOLLOW | OFlags::CLOEXEC;
            loop {
                let name = free_name(folder.as_fd(), name.as_ref())?;
                match openat(&folder, &name, flags, Mode::from_raw_mode(0o644)) {
                    Ok(file) => {
                        let film = Self { disk, folder, name };
                        return Ok((film, File::from(file)));
                    }
                    Err(Errno::EXIST) => {} // somebody was faster
                    Err(error) => return Err(error.into()),
                }
            }
        };
        begin().map_err(|trouble| about(name.as_ref(), &trouble))
    }

    /// Where it is, as the shell knows it.
    pub fn path(&self) -> PathBuf {
        Path::new(VIDEOS).join(OsStr::from_bytes(self.name.to_bytes()))
    }

    /// How many bytes files can still have, without what the phone needs for itself.
    pub fn room(&self) -> u64 {
        self.disk.space().map_or(0, |space| space.free)
    }

    /// There is nothing in it.
    pub fn remove(self) {
        let _ = unlinkat(&self.folder, &self.name, AtFlags::empty());
    }
}
