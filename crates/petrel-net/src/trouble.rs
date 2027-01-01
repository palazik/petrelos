// SPDX-License-Identifier: GPL-3.0-or-later
//! What went wrong, in plain words.

use std::fmt;
use std::io::{self, ErrorKind};

use rustls::CertificateError;

pub type Result<T> = std::result::Result<T, Trouble>;

#[derive(Clone, Debug, PartialEq, Eq)]
pub enum Trouble {
    /// Somebody stopped it.
    Stopped,
    /// The name is not known, or there is nobody to ask.
    NoName(String),
    NoAnswer,
    /// It took longer than it may.
    TooSlow,
    Lost,
    /// The other side is not who it says, or cannot prove it.
    Insecure(&'static str),
    /// A status that is not about success.
    Status(u16),
    TooLarge,
    TooManyTurns,
    BadAddress,
    /// An address at home that a stranger's page asked for.
    Local,
    /// It leads from a safe connection to an open one.
    Downgrade,
    /// It answers, but not as it should.
    Nonsense(&'static str),
    Other(String),
    /// Somebody else has put it into words already.
    Said(String),
}

impl std::error::Error for Trouble {}

impl From<Trouble> for io::Error {
    fn from(trouble: Trouble) -> Self {
        Self::other(trouble)
    }
}

impl From<io::Error> for Trouble {
    fn from(error: io::Error) -> Self {
        let error = match error.downcast::<Trouble>() {
            Ok(trouble) => return trouble,
            Err(error) => error,
        };
        let kind = error.kind();
        match error.downcast::<rustls::Error>() {
            Ok(error) => error.into(),
            Err(error) => match kind {
                ErrorKind::WouldBlock | ErrorKind::TimedOut => Self::TooSlow,
                ErrorKind::ConnectionRefused
                | ErrorKind::HostUnreachable
                | ErrorKind::NetworkUnreachable
                | ErrorKind::NetworkDown => Self::NoAnswer,
                ErrorKind::ConnectionReset
                | ErrorKind::ConnectionAborted
                | ErrorKind::BrokenPipe
                | ErrorKind::UnexpectedEof => Self::Lost,
                _ => Self::Other(error.to_string()),
            },
        }
    }
}

impl From<rustls::Error> for Trouble {
    fn from(error: rustls::Error) -> Self {
        use CertificateError as C;
        Self::Insecure(match error {
            rustls::Error::InvalidCertificate(why) => match why {
                C::Expired | C::ExpiredContext { .. } => "its certificate has expired",
                C::NotValidYet | C::NotValidYetContext { .. } => {
                    "its certificate is not valid yet, or the time on this phone is wrong"
                }
                C::NotValidForName | C::NotValidForNameContext { .. } => {
                    "its certificate belongs to somebody else"
                }
                C::UnknownIssuer => "nobody known vouches for its certificate",
                C::Revoked => "its certificate was taken back",
                _ => "its certificate is not right",
            },
            _ => "no safe connection could be agreed on",
        })
    }
}

impl fmt::Display for Trouble {
    fn fmt(&self, f: &mut fmt::Formatter<'_>) -> fmt::Result {
        f.write_str(match self {
            Self::Stopped => "It was stopped",
            Self::NoName(name) => return write!(f, "{name} was not found"),
            Self::NoAnswer => "The server does not answer",
            Self::TooSlow => "The server took too long to answer",
            Self::Lost => "The connection was lost",
            Self::Insecure(why) => return write!(f, "The connection is not safe: {why}"),
            Self::Status(status) => {
                return match status {
                    401 | 403 => write!(f, "The server does not let PetrelOS see this ({status})"),
                    404 | 410 => write!(f, "There is nothing at this address ({status})"),
                    429 => write!(f, "The server wants fewer questions for now ({status})"),
                    500.. => write!(f, "The server has a problem ({status})"),
                    _ => write!(f, "The server refused ({status})"),
                };
            }
            Self::TooLarge => "It is too large",
            Self::TooManyTurns => "The address leads from one place to the next without an end",
            Self::BadAddress => "This is not an address PetrelOS can open",
            Self::Local => "It leads into the network at home, where this page has no business",
            Self::Downgrade => "It leads to a connection that is not encrypted",
            Self::Nonsense(why) => {
                return write!(f, "The answer of the server is not right: {why}");
            }
            Self::Other(why) => return write!(f, "It did not work: {why}"),
            Self::Said(why) => why,
        })
    }
}
