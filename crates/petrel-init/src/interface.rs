// SPDX-License-Identifier: GPL-3.0-or-later
//! What the interface tells PID 1, by two files.

use std::fs;
use std::path::Path;
use std::time::{Duration, Instant, SystemTime};

/// The program that writes them.
pub const PROGRAM: &str = "petrel-ui";

/// Written once a second while the interface works.
const ALIVE: &str = "/run/petrel/alive";
/// Exists since a finger touched the screen: somebody sees what is on it.
const USED: &str = "/run/petrel/used";

pub fn prepare() {
    if let Err(error) = fs::create_dir_all("/run/petrel") {
        crate::log::log!("interface: {error}");
    }
}

pub fn is_alive() -> bool {
    let written = fs::metadata(ALIVE).and_then(|file| file.modified());
    // The clock may have been set back since: that counts as just now.
    written.is_ok_and(|at| at.elapsed().unwrap_or_default() < Duration::from_secs(4))
}

/// The GPU and the screen are given 5 seconds to answer, and that can happen a few times in a row.
const PATIENCE: Duration = Duration::from_secs(20);

/// Until the first sign: the GPU's firmware and the screen's drivers can take many seconds to start.
const FIRST_PATIENCE: Duration = Duration::from_secs(40);

/// Notices when the interface goes silent. Goes by when a sign was seen, not by the clock, which can
/// be set in between.
pub struct Watch {
    /// The process that is watched.
    process: Option<u32>,
    sign: Option<SystemTime>,
    seen: Instant,
    /// It has given a sign since it started.
    spoke: bool,
}

impl Watch {
    pub fn new() -> Self {
        Self {
            process: None,
            sign: None,
            seen: Instant::now(),
            spoke: false,
        }
    }

    /// True once when the signs of this process stop, or never come. `None`: it does not run.
    pub fn is_silent(&mut self, process: Option<u32>) -> bool {
        let sign = fs::metadata(ALIVE).and_then(|file| file.modified()).ok();
        self.look(process, sign, Instant::now())
    }

    fn look(&mut self, process: Option<u32>, sign: Option<SystemTime>, now: Instant) -> bool {
        if process != self.process {
            // The sign that is there is from the process before.
            (self.process, self.sign) = (process, sign);
            (self.seen, self.spoke) = (now, false);
            return false;
        }
        if sign != self.sign {
            (self.sign, self.seen, self.spoke) = (sign, now, true);
            return false;
        }
        let patience = if self.spoke { PATIENCE } else { FIRST_PATIENCE };
        let silent = process.is_some() && now.duration_since(self.seen) >= patience;
        if silent {
            // It may take a moment to end.
            self.seen = now;
        }
        silent
    }
}

pub fn is_used() -> bool {
    Path::new(USED).exists()
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn notices_silence() {
        let (start, sign) = (Instant::now(), SystemTime::now());
        let after = |seconds| start + Duration::from_secs(seconds);
        let mut watch = Watch::new();
        let ui = Some(7);
        assert!(!watch.look(None, None, after(90)), "it does not run");
        assert!(!watch.look(ui, None, after(100)));
        assert!(!watch.look(ui, Some(sign), after(101)));
        assert!(!watch.look(ui, Some(sign), after(120)));
        // The clock was set back.
        let earlier = sign - Duration::from_secs(1000);
        assert!(!watch.look(ui, Some(earlier), after(121)));
        assert!(!watch.look(ui, Some(earlier), after(140)));
        assert!(watch.look(ui, Some(earlier), after(141)));
        assert!(!watch.look(ui, Some(earlier), after(142)), "only once");
    }

    #[test]
    fn a_start_may_take_longer_but_not_forever() {
        let (start, old) = (Instant::now(), Some(SystemTime::now()));
        let after = |seconds| start + Duration::from_secs(seconds);
        let mut watch = Watch::new();
        // The very first one, and then one that finds the last sign of the one before.
        for (process, sign, begin) in [(1, None, 0), (2, old, 100)] {
            assert!(!watch.look(Some(process), sign, after(begin)));
            assert!(!watch.look(Some(process), sign, after(begin + 39)));
            assert!(watch.look(Some(process), sign, after(begin + 40)));
        }
        // While none runs there is nobody to miss.
        assert!(!watch.look(None, old, after(200)));
        assert!(!watch.look(None, old, after(900)));
    }
}
