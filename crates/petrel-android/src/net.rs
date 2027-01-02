// SPDX-License-Identifier: GPL-3.0-or-later
//! The internet for apps. An app's process has no network. It says what it wants, and somebody outside
//! makes the connections, if the user lets this app have any.

use std::sync::Arc;

pub use petrel_dex::{NET_WINDOW, NetAsk, NetFailure, NetNews};

use crate::wire::{Message, Parts, from, to};

/// Tells an app what became of something. It can be called from any thread.
pub type Tell = Arc<dyn Fn(NetNews) + Send + Sync>;
/// Makes connections for a new app.
pub type Connect = Arc<dyn Fn(Tell) -> Box<dyn Lines> + Send + Sync>;

/// The connections of one app. They all end with this.
pub trait Lines: Send {
    /// Nothing that is asked here waits for the network.
    fn ask(&mut self, ask: NetAsk);
}

/// What kind of question or answer a message has.
mod kind {
    pub const FIND: u8 = 0;
    pub const OPEN: u8 = 1;
    pub const SECURE: u8 = 2;
    pub const SEND: u8 = 3;
    pub const TOOK: u8 = 4;
    pub const DONE: u8 = 5;
    pub const CLOSE: u8 = 6;

    pub const FOUND: u8 = 0;
    pub const OPENED: u8 = 1;
    pub const SECURED: u8 = 2;
    pub const SENT: u8 = 3;
    pub const DATA: u8 = 4;
    pub const END: u8 = 5;
    pub const FAILED: u8 = 6;
}

/// More addresses or certificates than these are not passed on.
const MOST: usize = 32;

pub(crate) fn write_ask(ask: &NetAsk) -> Message {
    let begin = |kind, line: u32| Message::new(from::NET).byte(kind).number(line);
    match ask {
        NetAsk::Find { line, name } => begin(kind::FIND, *line).bytes(name.as_bytes()),
        NetAsk::Open {
            line,
            address,
            port,
            millis,
        } => begin(kind::OPEN, *line)
            .bytes(address.as_bytes())
            .number((*port).into())
            .number(*millis),
        NetAsk::Secure { line, name } => begin(kind::SECURE, *line).bytes(name.as_bytes()),
        NetAsk::Send { line, bytes } => begin(kind::SEND, *line).bytes(bytes),
        NetAsk::Took { line, count } => begin(kind::TOOK, *line).number(*count),
        NetAsk::Done { line } => begin(kind::DONE, *line),
        NetAsk::Close { line } => begin(kind::CLOSE, *line),
    }
}

pub(crate) fn read_ask(parts: &mut Parts) -> Option<NetAsk> {
    let (kind, line) = (parts.byte()?, parts.number()?);
    Some(match kind {
        kind::FIND => NetAsk::Find {
            line,
            name: parts.text()?,
        },
        kind::OPEN => NetAsk::Open {
            line,
            address: parts.text()?,
            port: parts.number()?.try_into().ok()?,
            millis: parts.number()?,
        },
        kind::SECURE => NetAsk::Secure {
            line,
            name: parts.text()?,
        },
        kind::SEND => NetAsk::Send {
            line,
            bytes: parts.bytes().filter(|b| b.len() <= NET_WINDOW)?.to_vec(),
        },
        kind::TOOK => NetAsk::Took {
            line,
            count: parts.number()?,
        },
        kind::DONE => NetAsk::Done { line },
        kind::CLOSE => NetAsk::Close { line },
        _ => return None,
    })
}

pub(crate) fn write_news(news: &NetNews) -> Message {
    let begin = |kind, line: u32| Message::new(to::NET).byte(kind).number(line);
    match news {
        NetNews::Found { line, addresses } => {
            let addresses = &addresses[..addresses.len().min(MOST)];
            let message = begin(kind::FOUND, *line).number(addresses.len() as u32);
            let add = |message: Message, address: &String| message.bytes(address.as_bytes());
            addresses.iter().fold(message, add)
        }
        NetNews::Opened { line, port } => begin(kind::OPENED, *line).number((*port).into()),
        NetNews::Secured {
            line,
            protocol,
            cipher,
            certificates,
        } => {
            let certificates = &certificates[..certificates.len().min(MOST)];
            let message = begin(kind::SECURED, *line)
                .bytes(protocol.as_bytes())
                .bytes(cipher.as_bytes())
                .number(certificates.len() as u32);
            certificates
                .iter()
                .fold(message, |message, one| message.bytes(one))
        }
        NetNews::Sent { line, count } => begin(kind::SENT, *line).number(*count),
        NetNews::Data { line, bytes } => begin(kind::DATA, *line).bytes(bytes),
        NetNews::End { line } => begin(kind::END, *line),
        NetNews::Failed { line, why, text } => begin(kind::FAILED, *line)
            .byte(*why as u8)
            .bytes(text.as_bytes()),
    }
}

pub(crate) fn read_news(parts: &mut Parts) -> Option<NetNews> {
    let (kind, line) = (parts.byte()?, parts.number()?);
    Some(match kind {
        kind::FOUND => {
            let count = parts.number()?;
            let addresses = (0..count).map(|_| parts.text()).collect::<Option<_>>()?;
            NetNews::Found { line, addresses }
        }
        kind::OPENED => NetNews::Opened {
            line,
            port: parts.number()? as u16,
        },
        kind::SECURED => {
            let (protocol, cipher, count) = (parts.text()?, parts.text()?, parts.number()?);
            let one = |_| parts.bytes().map(<[u8]>::to_vec);
            let certificates = (0..count).map(one).collect::<Option<_>>()?;
            NetNews::Secured {
                line,
                protocol,
                cipher,
                certificates,
            }
        }
        kind::SENT => NetNews::Sent {
            line,
            count: parts.number()?,
        },
        kind::DATA => NetNews::Data {
            line,
            bytes: parts.bytes()?.to_vec(),
        },
        kind::END => NetNews::End { line },
        kind::FAILED => {
            let why = match parts.byte()? {
                1 => NetFailure::NoName,
                2 => NetFailure::Refused,
                3 => NetFailure::TooSlow,
                4 => NetFailure::Insecure,
                _ => NetFailure::Lost,
            };
            let text = parts.text()?;
            NetNews::Failed { line, why, text }
        }
        _ => return None,
    })
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn what_is_said_comes_through_as_it_is() {
        let line = 7;
        let name = "example.org".to_owned();
        let asks = [
            NetAsk::Find {
                line,
                name: name.clone(),
            },
            NetAsk::Open {
                line,
                address: "::1".to_owned(),
                port: 443,
                millis: 9000,
            },
            NetAsk::Secure { line, name },
            NetAsk::Send {
                line,
                bytes: vec![0, 255, 3],
            },
            NetAsk::Took { line, count: 5 },
            NetAsk::Done { line },
            NetAsk::Close { line },
        ];
        for ask in asks {
            let bytes = write_ask(&ask).finish();
            assert_eq!(read_ask(&mut Parts(&bytes[5..])), Some(ask));
        }
        let news = [
            NetNews::Found {
                line,
                addresses: vec!["1.2.3.4".to_owned(), "::1".to_owned()],
            },
            NetNews::Opened { line, port: 4000 },
            NetNews::Secured {
                line,
                protocol: "TLSv1.3".to_owned(),
                cipher: "TLS_AES_128_GCM_SHA256".to_owned(),
                certificates: vec![vec![1], vec![2, 3]],
            },
            NetNews::Sent { line, count: 5 },
            NetNews::Data {
                line,
                bytes: vec![9; 1000],
            },
            NetNews::End { line },
            NetNews::Failed {
                line,
                why: NetFailure::TooSlow,
                text: "timeout".to_owned(),
            },
        ];
        for news in news {
            let bytes = write_news(&news).finish();
            assert_eq!(read_news(&mut Parts(&bytes[5..])), Some(news));
        }
        assert_eq!(read_ask(&mut Parts(&[9, 0, 0, 0, 0])), None);
    }
}
