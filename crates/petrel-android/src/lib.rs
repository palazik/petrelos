// SPDX-License-Identifier: GPL-3.0-or-later
//! Runs Android apps for the shell. Their code is interpreted by `petrel-dex`, and their own
//! libraries are run by `petrel-native`. As both come from anywhere, each app gets a process of its own that can do nothing but compute: it has no files, no
//! network, no devices and no rights, and the kernel refuses it every call that it does not need. All
//! it can do is to read messages from the shell's side and to write some back. Those are checked here
//! before anything is done with them. If an app may use the internet, somebody outside of its process
//! has the connections for it: see [`Lines`].

mod app;
mod host;
mod jail;
mod net;
mod wire;

pub use host::Android;
pub use net::{Connect, Lines, NET_WINDOW, NetAsk, NetFailure, NetNews, Tell};

/// Locks this process in for good, as for an app with libraries or without, tries to get out, and
/// returns what worked. That should be nothing.
pub fn try_to_escape(
    empty: &std::path::Path,
    libraries: bool,
) -> Result<Vec<&'static str>, String> {
    jail::lock(empty)?;
    jail::seal(libraries)?;
    Ok(jail::escapes())
}

/// Tells a program that it shall be the process of an app. The next argument is an empty folder.
const ASKED: &str = "--android-app";

/// A program that starts `Android` calls this first of all. If it was started as the process of an
/// app, it does not return.
pub fn run_if_asked() {
    let mut arguments = std::env::args_os().skip(1);
    if arguments.next().is_none_or(|first| first != ASKED) {
        return;
    }
    let locked = match arguments.next() {
        Some(empty) => jail::lock(empty.as_ref()),
        None => Err("no empty folder".to_owned()),
    };
    std::process::exit(app::run(locked));
}
