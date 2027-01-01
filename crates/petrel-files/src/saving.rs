// SPDX-License-Identifier: GPL-3.0-or-later
//! Saves something that arrives piece by piece. It gets its name only once it is whole, and nothing
//! stays of it if it never is.

use std::ffi::{CString, OsString};
use std::fs::File;
use std::io::Write;
use std::os::fd::{AsFd, OwnedFd};
use std::path::{Path, PathBuf};

use petrel_shell::DOWNLOADS;
use rustix::fs::{AtFlags, unlinkat};

use crate::disk::{Disk, check_name};
use crate::look::{empty_draft, enough, settle};
use crate::trouble::{Result, about};

/// Files share the memory with everything else, so it is looked at again after this many bytes.
const STEP: u64 = 4 << 20;

pub struct Saving {
    disk: Disk,
    folder: OwnedFd,
    file: File,
    draft: CString,
    name: OsString,
    /// Written since somebody looked at the free space.
    written: u64,
    named: bool,
}

impl Saving {
    /// Begins a file among the downloads. `needs` is its size, if somebody knows it.
    pub fn begin(root: PathBuf, name: &str, needs: u64) -> std::result::Result<Self, String> {
        let begin = || -> Result<Self> {
            check_name(name.as_ref())?;
            let disk = Disk::new(root);
            disk.need(Path::new(DOWNLOADS))?;
            enough(&disk, needs.max(STEP))?;
            let folder = disk.home(Path::new(DOWNLOADS))?;
            let (file, draft) = empty_draft(folder.as_fd())?;
            Ok(Self {
                disk,
                folder,
                file,
                draft,
                name: name.into(),
                written: 0,
                named: false,
            })
        };
        begin().map_err(|trouble| about(name.as_ref(), &trouble))
    }

    pub fn write(&mut self, bytes: &[u8]) -> std::result::Result<(), String> {
        self.put(bytes)
            .map_err(|trouble| about(&self.name, &trouble))
    }

    fn put(&mut self, bytes: &[u8]) -> Result<()> {
        self.written += bytes.len() as u64;
        if self.written >= STEP {
            self.written = 0;
            enough(&self.disk, STEP)?;
        }
        Ok(self.file.write_all(bytes)?)
    }

    /// Gives it its name, and returns where it is, as the shell knows it.
    pub fn finish(mut self) -> std::result::Result<PathBuf, String> {
        let name = settle(self.folder.as_fd(), &self.draft, &self.name)
            .map_err(|trouble| about(&self.name, &trouble))?;
        self.named = true;
        Ok(Path::new(DOWNLOADS).join(name))
    }
}

impl Drop for Saving {
    fn drop(&mut self) {
        if !self.named {
            let _ = unlinkat(&self.folder, &self.draft, AtFlags::empty());
        }
    }
}
