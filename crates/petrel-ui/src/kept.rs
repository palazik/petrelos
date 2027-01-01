// SPDX-License-Identifier: GPL-3.0-or-later
//! Keeps what was chosen and written for the next start of this program. It is in memory only: nothing
//! of it is on the phone's storage, and it is gone when the phone restarts.

use std::fs;
use std::io::{self, Write};
use std::os::unix::fs::OpenOptionsExt;
use std::path::PathBuf;
use std::time::{Duration, Instant};

use petrel_shell::Shell;

const OFTEN: Duration = Duration::from_secs(2);

pub struct Kept {
    path: PathBuf,
    written: String,
    at: Instant,
}

impl Kept {
    /// Gives a new shell what the last one had.
    pub fn restore(path: PathBuf, shell: &mut Shell) -> Self {
        let written = fs::read_to_string(&path).unwrap_or_default();
        if !written.is_empty() {
            println!("taking over the settings of the last start");
            shell.restore(&written);
        }
        Self {
            path,
            written,
            at: Instant::now(),
        }
    }

    /// Looks every now and then whether there is something new.
    pub fn look(&mut self, shell: &Shell) {
        if self.at.elapsed() >= OFTEN {
            self.save(shell);
        }
    }

    pub fn save(&mut self, shell: &Shell) {
        self.at = Instant::now();
        let kept = shell.keep();
        if kept != self.written {
            match self.write(&kept) {
                Ok(()) => self.written = kept,
                Err(error) => println!("the settings are not kept: {error}"),
            }
        }
    }

    /// Either all of it or nothing. The passcode is in it, so it is for nobody else.
    fn write(&self, kept: &str) -> io::Result<()> {
        let new = self.path.with_extension("new");
        let _ = fs::remove_file(&new);
        let mut options = fs::OpenOptions::new();
        let mut file = options
            .write(true)
            .create_new(true)
            .mode(0o600)
            .open(&new)?;
        file.write_all(kept.as_bytes())?;
        fs::rename(new, &self.path)
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use std::os::unix::fs::PermissionsExt;

    #[test]
    fn the_next_shell_has_the_same() {
        let folder = std::env::temp_dir().join(format!("petrel-kept-{}", std::process::id()));
        fs::create_dir_all(&folder).unwrap();
        let path = folder.join("kept");
        let mut shell = Shell::new();
        let mut kept = Kept::restore(path.clone(), &mut shell);
        shell.set_zone(180);
        kept.save(&shell);
        let mode = fs::metadata(&path).unwrap().permissions().mode();
        assert_eq!(mode & 0o777, 0o600);
        let mut next = Shell::new();
        Kept::restore(path, &mut next);
        assert_eq!(next.zone(), 180);
        fs::remove_dir_all(folder).unwrap();
    }
}
