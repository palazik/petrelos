// SPDX-License-Identifier: GPL-3.0-or-later
//! The power key, restarting, and collecting dead children.

use std::fs::{self, File};
use std::hint::black_box;
use std::io::Read;
use std::os::unix::fs::OpenOptionsExt;
use std::thread;
use std::time::{Duration, Instant};

use rustix::event::{PollFd, PollFlags, Timespec, poll};
use rustix::process::{WaitOptions, wait};
use rustix::system::{RebootCommand, reboot};
use rustix::thread::{CpuSet, sched_setaffinity};

use crate::log::log;

/// The PMIC's power key, as the kernel names it.
const DEVICE: &str = "pmic_pwrkey";
const EVENT_SIZE: usize = 24;

#[derive(Default)]
pub struct PowerKey {
    device: Option<File>,
    pressed: Option<Instant>,
}

impl PowerKey {
    pub fn missing(&self) -> bool {
        self.device.is_none()
    }

    pub fn find(&mut self) {
        let Ok(inputs) = fs::read_dir("/sys/class/input") else {
            return;
        };
        for input in inputs.flatten() {
            let event = input.file_name().to_string_lossy().into_owned();
            let name = fs::read_to_string(input.path().join("device/name")).unwrap_or_default();
            if !event.starts_with("event") || name.trim() != DEVICE {
                continue;
            }
            crate::devices::update_characters();
            let opened = File::options()
                .read(true)
                .custom_flags(libc::O_NONBLOCK)
                .open(format!("/dev/input/{event}"));
            match opened {
                Ok(file) => {
                    log!("power key: {event}");
                    self.device = Some(file);
                }
                Err(error) => log!("power key: {event}: {error}"),
            }
        }
    }

    /// As `held_for` last saw it.
    pub fn is_held(&self) -> bool {
        self.pressed.is_some()
    }

    /// Waits until the key does something, or until the time is up.
    pub fn wait(&self, time: Duration) {
        let Some(device) = self.device.as_ref().filter(|_| !self.is_held()) else {
            return thread::sleep(Duration::from_millis(20));
        };
        let time = Timespec {
            tv_sec: time.as_secs() as i64,
            tv_nsec: time.subsec_nanos().into(),
        };
        let _ = poll(&mut [PollFd::new(device, PollFlags::IN)], Some(&time));
        // A device that is gone is always readable.
        thread::sleep(Duration::from_millis(5));
    }

    pub fn held_for(&mut self, time: Duration) -> bool {
        let Some(device) = &mut self.device else {
            return false;
        };
        let mut events = [0; EVENT_SIZE * 16];
        // Non-blocking: an error means there is nothing new.
        while let Ok(size @ 1..) = device.read(&mut events) {
            for event in events[..size].chunks_exact(EVENT_SIZE) {
                match power_key_state(event) {
                    Some(true) => self.pressed = Some(Instant::now()),
                    Some(false) => self.pressed = None,
                    None => {}
                }
            }
        }
        self.pressed.is_some_and(|since| since.elapsed() >= time)
    }
}

/// Whether a `struct input_event` presses or releases the power key.
fn power_key_state(event: &[u8]) -> Option<bool> {
    const EV_KEY: u16 = 1;
    const KEY_POWER: u16 = 116;
    let short = |at: usize| u16::from_ne_bytes([event[at], event[at + 1]]);
    if short(16) != EV_KEY || short(18) != KEY_POWER {
        return None;
    }
    match event[20] {
        0 => Some(false),
        1 => Some(true),
        _ => None, // autorepeat
    }
}

/// Lets a child that ends interrupt `PowerKey::wait`, so that the wait can be long. The kernel gives
/// the signal to the main thread. If it came a moment before the wait, that only takes longer.
pub fn wake_for_children() {
    extern "C" fn nothing(_: libc::c_int) {}
    // SAFETY: the handler does nothing. Programs that are started begin without it.
    let before = unsafe { libc::signal(libc::SIGCHLD, nothing as *const () as libc::sighandler_t) };
    if before == libc::SIG_ERR {
        log!("children: {}", std::io::Error::last_os_error());
    }
}

pub fn reap_children() {
    while let Ok(Some((process, status))) = wait(WaitOptions::NOHANG) {
        log!("process {process} ended: {status:?}");
        let process = process.as_raw_nonzero().get().unsigned_abs();
        crate::start::ended(process, status.exit_status() == Some(0));
    }
}

pub fn restart() -> ! {
    finish(RebootCommand::Restart)
}

#[cfg(feature = "dev")]
pub fn power_off() -> ! {
    finish(RebootCommand::PowerOff)
}

/// Pushes the kernel log out of the CPU caches, by making them hold something else.
///
/// The phone's RAM keeps its contents over a restart, and the next kernel shows the log that pstore
/// left there. But the device tree has pstore map it cached, and a restart drops what the caches
/// have not written back. Each cluster has its own cache, so this runs once on a CPU of each.
fn flush_caches() {
    const SIZE: usize = 64 << 20; // the SM8750's caches: 12 MiB per cluster, 8 MiB shared
    const LINE: usize = 64;
    let sweep = |cpu: usize| {
        let mut cpus = CpuSet::new();
        cpus.set(cpu);
        if sched_setaffinity(None, &cpus).is_err() {
            return; // this machine has fewer CPUs
        }
        let mut memory = vec![0_u8; SIZE];
        for round in 1..=2 {
            for byte in memory.iter_mut().step_by(LINE) {
                *byte = round;
            }
            black_box(&mut memory);
        }
    };
    for cpu in [0, 6] {
        // On its own thread, so that a failure cannot stop the restart.
        let sweeper = thread::Builder::new().spawn(move || sweep(cpu));
        let deadline = Instant::now() + Duration::from_secs(2);
        while let Ok(sweeper) = &sweeper
            && !sweeper.is_finished()
            && Instant::now() < deadline
        {
            thread::sleep(Duration::from_millis(5));
        }
    }
}

/// The camera light would shine on into Android. The driver may hang, so nobody waits for it for long.
fn darken() {
    let light = thread::Builder::new().spawn(|| drop(petrel_torch::Torch::open()));
    let deadline = Instant::now() + Duration::from_millis(500);
    while let Ok(light) = &light
        && !light.is_finished()
        && Instant::now() < deadline
    {
        thread::sleep(Duration::from_millis(5));
    }
}

/// No sync: nothing is mounted from storage, and there must be nothing to write.
fn finish(command: RebootCommand) -> ! {
    // It could switch the light on again, so it has to stand still before the light goes off.
    crate::start::freeze_interface();
    flush_caches();
    darken();
    loop {
        if let Err(error) = reboot(command) {
            log!("reboot: {error}");
        }
        thread::sleep(Duration::from_secs(1));
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn reads_input_events() {
        let event = |kind: u16, code: u16, value: i32| {
            let mut bytes = vec![0; 16];
            bytes.extend(kind.to_ne_bytes());
            bytes.extend(code.to_ne_bytes());
            bytes.extend(value.to_ne_bytes());
            bytes
        };
        assert_eq!(power_key_state(&event(1, 116, 1)), Some(true));
        assert_eq!(power_key_state(&event(1, 116, 0)), Some(false));
        assert_eq!(power_key_state(&event(1, 116, 2)), None);
        assert_eq!(power_key_state(&event(1, 115, 1)), None);
        assert_eq!(power_key_state(&event(0, 0, 0)), None);
    }
}
