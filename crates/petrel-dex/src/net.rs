// SPDX-License-Identifier: GPL-3.0-or-later
//! What an app and its host say to each other about the internet. The app has no connection itself: it
//! asks, and the host decides what it does. Each line has a number that the app's side gives it.

/// What an app asks for.
#[derive(Clone, Debug, PartialEq, Eq)]
pub enum NetAsk {
    /// The addresses of a name.
    Find {
        line: u32,
        name: String,
    },
    /// A connection to an address, for which it waits at most so many milliseconds.
    Open {
        line: u32,
        address: String,
        port: u16,
        millis: u32,
    },
    /// Encryption from now on, and proof that the other side is who it says.
    Secure {
        line: u32,
        name: String,
    },
    Send {
        line: u32,
        bytes: Vec<u8>,
    },
    /// It has read so many bytes, and more may come.
    Took {
        line: u32,
        count: u32,
    },
    /// It will send nothing more, and still listens.
    Done {
        line: u32,
    },
    Close {
        line: u32,
    },
}

/// What becomes of it.
#[derive(Clone, Debug, PartialEq, Eq)]
pub enum NetNews {
    Found {
        line: u32,
        addresses: Vec<String>,
    },
    /// There is a connection, from this port of the phone.
    Opened {
        line: u32,
        port: u16,
    },
    Secured {
        line: u32,
        protocol: String,
        cipher: String,
        /// The other side's own certificate first, and then who signed it.
        certificates: Vec<Vec<u8>>,
    },
    /// So many bytes are on their way, and there is room for more.
    Sent {
        line: u32,
        count: u32,
    },
    Data {
        line: u32,
        bytes: Vec<u8>,
    },
    /// The other side sends nothing more.
    End {
        line: u32,
    },
    Failed {
        line: u32,
        why: NetFailure,
        text: String,
    },
}

#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub enum NetFailure {
    Lost = 0,
    NoName = 1,
    Refused = 2,
    TooSlow = 3,
    Insecure = 4,
}

/// The most bytes that are on their way in each direction of a line.
pub const NET_WINDOW: usize = 256 << 10;
