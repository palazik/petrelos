// SPDX-License-Identifier: GPL-3.0-or-later
//! What an app wants from the phone around it. It only says so, and whoever runs it decides.

#[derive(Clone, Debug, PartialEq, Eq)]
pub enum Wish {
    /// Shows a notification, instead of an older one with the same key. A quiet one only waits in the
    /// list. What happens when it is tapped is up to the app: see `App::open_notice`.
    Notice {
        key: String,
        title: String,
        text: String,
        quiet: bool,
    },
    /// Takes it back.
    Withdraw { key: String },
    /// Puts a text into the clipboard.
    Copy { text: String },
    /// Wants to read the clipboard, and waits for `App::set_clip`.
    Paste,
    /// Opens an address of the web.
    Browse { url: String },
}

/// So many can wait. An app that wants more than that gets nothing.
pub(crate) const MOST_WISHES: usize = 64;
/// How long a text may be, in letters.
pub(crate) const LONGEST_WISH: usize = 100_000;
