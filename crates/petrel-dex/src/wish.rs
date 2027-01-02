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
    Withdraw {
        key: String,
    },
    /// Puts a text into the clipboard.
    Copy {
        text: String,
    },
    /// Wants to read the clipboard, and waits for `App::set_clip`.
    Paste,
    /// Lets the user choose a file, and waits for `App::give`. `types` are those that it can use, with
    /// spaces between them. With a `name` it is a new file for which a place is chosen.
    Pick {
        types: String,
        name: Option<String>,
    },
    /// Reads or writes a whole file that it was given, and waits for `App::answer_document`.
    Read {
        ask: u64,
        id: u64,
    },
    Write {
        ask: u64,
        id: u64,
        bytes: Vec<u8>,
    },
    /// Opens an address of the web.
    Browse {
        url: String,
    },
}

/// A file that was chosen for an app. The number means it from then on.
#[derive(Clone, Debug, PartialEq, Eq)]
pub struct Document {
    pub id: u64,
    pub name: String,
}

/// A file that the user opens with an app, or sends to it.
#[derive(Clone, Debug, PartialEq, Eq)]
pub struct Opened {
    pub file: Document,
    /// Its type, as "text/plain".
    pub kind: String,
    pub sent: bool,
}

/// A thread that waits for something about a file.
pub(crate) struct Waiting {
    pub ask: u64,
    pub thread: usize,
    /// When it gives up, in milliseconds.
    pub until: i64,
    pub id: u64,
    /// The name and the contents, or why there are none.
    pub answer: Option<Result<(String, Vec<u8>), String>>,
}

/// So many can wait. An app that wants more than that gets nothing.
pub(crate) const MOST_WISHES: usize = 64;
/// How long a text may be, in letters.
pub(crate) const LONGEST_WISH: usize = 100_000;
