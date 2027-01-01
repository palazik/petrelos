// SPDX-License-Identifier: GPL-3.0-or-later
//! PetrelOS PID 1.
//!
//! The main thread only watches the power key, reaps children and enforces the failsafe timer.
//! Everything that can hang, loading drivers above all, runs on other threads.

#[cfg(feature = "dev")]
mod dev;
mod devices;
mod gpu;
mod interface;
mod log;
mod modules;
mod mounts;
mod params;
mod power;
mod progress;
mod start;
mod usb;
mod wifi;

use std::sync::atomic::{AtomicBool, Ordering};
use std::thread;
use std::time::{Duration, Instant};

use crate::log::log;
use crate::params::Params;
use crate::progress::Stage;

/// Set once somebody uses the development channel or the interface: the failsafe then no longer
/// applies.
static ATTENDED: AtomicBool = AtomicBool::new(false);

fn main() {
    if std::process::id() != 1 {
        eprintln!("petrel-init only runs as PID 1");
        std::process::exit(1);
    }
    std::panic::set_hook(Box::new(|info| log!("panic: {info}")));

    let mounted = mounts::mount_early();
    log::open();
    log::keep_everything();
    log!("PetrelOS {} starting", env!("CARGO_PKG_VERSION"));
    if let Err(error) = mounted {
        log!("mounts: {error}");
    }
    let params = Params::read();
    interface::prepare();
    // Before any driver is loaded, and again after every step that can add devices.
    devices::update();
    let follower = thread::Builder::new().name("devices".into()).spawn(|| {
        if let Err(error) = devices::follow() {
            log!("devices: {error}");
        }
    });
    if let Err(error) = follower {
        log!("cannot start the devices thread: {error}");
    }

    let started = thread::Builder::new()
        .name("bring-up".into())
        .spawn(move || bring_up(params));
    if let Err(error) = started {
        log!("cannot start the bring-up thread: {error}");
    }
    watch(params);
}

fn bring_up(params: Params) {
    devices::stand_in_for_fuses();
    modules::load_all();
    params::set_clock(params.clock);
    devices::update();
    start::all();
    #[cfg(feature = "dev")]
    match usb::start() {
        Ok(gadget) => {
            thread::spawn(dev::serve);
            gadget.wait_for_pc();
        }
        Err(error) => return log!("usb: {error}"),
    }
    progress::reached(Stage::Ready);
}

/// Whether a PC is on the cable now.
fn has_pc() -> bool {
    #[cfg(feature = "dev")]
    return usb::is_connected();
    #[cfg(not(feature = "dev"))]
    false
}

/// PID 1's own loop. It must never block for longer than a moment.
fn watch(params: Params) -> ! {
    let start = Instant::now();
    let mut key = power::PowerKey::default();
    let mut last_scan = None;
    let mut given_up: Option<Instant> = None;
    power::wake_for_children();
    loop {
        power::reap_children();
        if start::given_up() {
            // The screen shows nothing useful. A PC can still connect and look for the reason.
            let since = *given_up.get_or_insert_with(Instant::now);
            if since.elapsed() > Duration::from_secs(20) && !has_pc() {
                log!("the interface does not work: restarting");
                power::restart();
            }
        }
        if key.missing()
            && last_scan.is_none_or(|at: Instant| at.elapsed() > Duration::from_secs(1))
        {
            key.find();
            last_scan = Some(Instant::now());
        }
        // The interface has a menu on the held key. PID 1 only steps in if that does not answer, or
        // if the key is held much longer.
        let patience = if key.is_held() && interface::is_alive() {
            Duration::from_secs(5)
        } else {
            Duration::from_millis(1200)
        };
        if key.held_for(patience) {
            log!("power key held: restarting");
            power::restart();
        }
        if let Some(limit) = params.failsafe
            && start.elapsed() > progress::failsafe_delay(limit)
            && !ATTENDED.load(Ordering::Relaxed)
            && !interface::is_used()
        {
            log!(
                "failsafe: nobody connected in {} s, restarting",
                start.elapsed().as_secs()
            );
            power::restart();
        }
        // The key and a child that ends are noticed at once. All else has time.
        key.wait(Duration::from_secs(1));
    }
}
