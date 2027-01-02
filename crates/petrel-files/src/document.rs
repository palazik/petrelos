// SPDX-License-Identifier: GPL-3.0-or-later
//! Single files for somebody who may have only these: an app for which one was chosen. All of this can
//! take a while, so it belongs on a thread of its own.

use std::fs::File;
use std::io::Read;
use std::os::fd::AsFd;
use std::path::{Path, PathBuf};

use petrel_shell::Zone;

use crate::disk::{Disk, name, read};
use crate::look::{save_bytes, write_bytes};
use crate::trouble::{Result, Trouble, about};

/// The whole file, if it has no more than `most` bytes.
pub fn read_document(root: &Path, path: &Path, most: u64) -> std::result::Result<Vec<u8>, String> {
    let read = || -> Result<Vec<u8>> {
        let disk = Disk::new(root.to_owned());
        let found = disk.find(path)?;
        if found.zone == Zone::Names {
            return Err(Trouble::Names);
        }
        let (Some(folder), Some(own)) = (found.path.parent(), found.path.file_name()) else {
            return Err(Trouble::NotAFile);
        };
        let folder = disk.folder(&disk.find(folder)?)?;
        let (file, _) = read(folder.as_fd(), &name(own)?)?;
        let mut bytes = Vec::new();
        File::from(file).take(most + 1).read_to_end(&mut bytes)?;
        if bytes.len() as u64 > most {
            return Err(Trouble::Other("it is too large for an app".to_owned()));
        }
        Ok(bytes)
    };
    read().map_err(|trouble| told(path, &trouble))
}

/// Writes all of a file anew. It has to be in the home folder.
pub fn write_document(root: &Path, path: &Path, bytes: &[u8]) -> std::result::Result<(), String> {
    let written = write_bytes(&Disk::new(root.to_owned()), path, bytes);
    written.map(drop).map_err(|trouble| told(path, &trouble))
}

/// Makes an empty file in a folder at home. It gets another name if there is one like that.
pub fn make_document(
    root: &Path,
    folder: &Path,
    name: &str,
) -> std::result::Result<PathBuf, String> {
    let make = || {
        crate::disk::check_name(name.as_ref())?;
        save_bytes(
            &Disk::new(root.to_owned()),
            folder,
            name.as_ref(),
            Vec::new(),
        )
    };
    make().map_err(|trouble| about(name.as_ref(), &trouble))
}

fn told(path: &Path, trouble: &Trouble) -> String {
    about(path.file_name().unwrap_or_default(), trouble)
}
