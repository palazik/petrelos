// SPDX-License-Identifier: GPL-3.0-or-later
//! Fetches pages, the pictures on them, and files to keep.

use std::io::Read;
use std::path::{Path, PathBuf};
use std::time::{Duration, Instant};

use encoding_rs::{Encoding, UTF_8, WINDOWS_1252};
use petrel_files::{Saving, read_small};
use petrel_render::Stamp;
use petrel_shell::{Found, Offer, WebPicture};
use url::Url;

use crate::html;
use crate::http::{Answer, Client, Rules, Stop, unescape};
use crate::trouble::{Result, Trouble};

/// More of a page is not read.
const MOST_PAGE: u64 = 4 << 20;
const MOST_PICTURE: u64 = 12 << 20;
/// Large enough for a picture as wide as the screen, and several of them fit the renderer's sheet.
const PICTURE_BOX: (u32, u32) = (640, 500);
/// A page that only leads to the next one may do so this often.
const MOST_TURNS: usize = 4;
/// How often the shell hears how far a download is.
const TELL: Duration = Duration::from_millis(150);

const PAGE: Rules = Rules {
    accept: "text/html,application/xhtml+xml,text/plain;q=0.9,*/*;q=0.5",
    packed: true,
    time: Some(Duration::from_secs(45)),
    local: true,
    secure: false,
};

const FILE: Rules = Rules {
    accept: "*/*",
    packed: false,
    time: None,
    local: true,
    secure: false,
};

const PICTURE: Rules = Rules {
    accept: "image/jpeg,image/png,image/webp;q=0.9",
    packed: false,
    time: Some(Duration::from_secs(40)),
    local: false,
    secure: false,
};

fn parse(address: &str) -> Result<Url> {
    Url::parse(address).map_err(|_| Trouble::BadAddress)
}

pub fn page(client: &Client, address: &str, stop: &Stop) -> Result<Found> {
    let mut url = parse(address)?;
    for turn in 0.. {
        let mut answer = client.get(&url, PAGE, stop)?;
        let mut start = Vec::new();
        answer.body.by_ref().take(1024).read_to_end(&mut start)?;
        let Some(kind) = readable(&answer, &start) else {
            return Ok(Found::File(offer(&answer)));
        };
        let (rest, more) = answer.body.read_all(MOST_PAGE)?;
        start.extend(rest);
        let text = decode(&start, answer.letters.as_deref(), kind);
        let mut page = match kind {
            Kind::Plain => html::read_plain(&text, &answer.url),
            Kind::Html => {
                let readable = html::read(&text, &answer.url);
                if let Some(next) = readable.turn.filter(|_| turn < MOST_TURNS) {
                    url = next;
                    continue;
                }
                readable.page
            }
        };
        page.cut |= more || answer.body.is_cut();
        page.local = answer.local;
        return Ok(Found::Page(Box::new(page)));
    }
    Err(Trouble::TooManyTurns)
}

#[derive(Clone, Copy, PartialEq, Eq)]
enum Kind {
    Html,
    Plain,
}

/// What can be shown as a page. `start` is how the answer begins.
fn readable(answer: &Answer, start: &[u8]) -> Option<Kind> {
    if answer.attached {
        return None;
    }
    let text = !start.contains(&0);
    match answer.kind.as_str() {
        "text/html" | "application/xhtml+xml" => Some(Kind::Html),
        "application/json" | "application/xml" | "application/javascript" => Some(Kind::Plain),
        // Nobody said what it is.
        "" | "unknown/unknown" if start.trim_ascii_start().starts_with(b"<") => Some(Kind::Html),
        "" | "unknown/unknown" if text => Some(Kind::Plain),
        kind if kind.starts_with("text/") && text => Some(Kind::Plain),
        _ => None,
    }
}

/// The text of a page. What its server says counts more than what it says itself.
fn decode(bytes: &[u8], told: Option<&str>, kind: Kind) -> String {
    let named = |name: &str| Encoding::for_label(name.trim().as_bytes());
    let encoding = told.and_then(named).or_else(|| {
        let start = String::from_utf8_lossy(&bytes[..bytes.len().min(2048)]);
        let start = start.to_ascii_lowercase();
        let at = start.find("charset=").filter(|_| kind == Kind::Html)? + "charset=".len();
        let name = start[at..].trim_start_matches(['"', '\'', ' ']);
        let end = name.find(|c: char| !(c.is_ascii_alphanumeric() || "-_:".contains(c)));
        // It could be read until here, so it does not take two bytes for each letter.
        let encoding = named(&name[..end.unwrap_or(name.len())])?;
        Some(if encoding.is_ascii_compatible() {
            encoding
        } else {
            UTF_8
        })
    });
    let encoding = encoding.unwrap_or_else(|| {
        // The last letter may have been cut, if it is a long one.
        let good = match std::str::from_utf8(bytes) {
            Ok(_) => true,
            Err(error) => bytes.len() > 4096 && error.error_len().is_none(),
        };
        if good { UTF_8 } else { WINDOWS_1252 }
    });
    encoding.decode(bytes).0.into_owned()
}

fn offer(answer: &Answer) -> Offer {
    Offer {
        url: answer.url.as_str().to_owned(),
        name: file_name(answer),
        size: answer.length,
    }
}

/// What a file shall be called: as its server says, or like the end of its address.
fn file_name(answer: &Answer) -> String {
    let last = || {
        let last = answer.url.path_segments()?.rfind(|part| !part.is_empty())?;
        Some(unescape(last))
    };
    let name = answer.file.clone().or_else(last).unwrap_or_default();
    let mut name = clean(&name);
    if name.is_empty() {
        name = clean(answer.url.host_str().unwrap_or("Download"));
    }
    let known = Path::new(&name)
        .extension()
        .is_some_and(|end| end.len() <= 5);
    match ending(&answer.kind) {
        Some(end) if !known => format!("{name}.{end}"),
        _ => name,
    }
}

/// A name that is only a name, and not hidden.
fn clean(name: &str) -> String {
    let odd = |c: char| c.is_control() || "/\\:*?\"<>|".contains(c);
    let invisible = |c: &char| !matches!(c, '\u{200B}'..='\u{200F}' | '\u{202A}'..='\u{202E}' | '\u{2060}'..='\u{2069}' | '\u{FEFF}');
    let name = name.replace(odd, "-");
    let name = name.chars().filter(invisible).collect::<String>();
    let name = name.trim_matches(|c: char| c == '.' || c.is_whitespace());
    // Room is left for a number, in case there is one like it already.
    if name.len() <= 200 {
        return name.to_owned();
    }
    let end = Path::new(name).extension().and_then(|end| end.to_str());
    let end = end.filter(|end| end.len() <= 10).unwrap_or_default();
    let mut long = 200 - end.len();
    while !name.is_char_boundary(long) {
        long -= 1;
    }
    if end.is_empty() {
        name[..long].to_owned()
    } else {
        format!("{}.{end}", &name[..long])
    }
}

fn ending(kind: &str) -> Option<&'static str> {
    Some(match kind {
        "image/png" => "png",
        "image/jpeg" => "jpg",
        "image/gif" => "gif",
        "image/webp" => "webp",
        "image/svg+xml" => "svg",
        "application/pdf" => "pdf",
        "application/zip" => "zip",
        "application/vnd.android.package-archive" => "apk",
        "text/html" => "html",
        "text/plain" => "txt",
        "audio/mpeg" => "mp3",
        "video/mp4" => "mp4",
        _ => return None,
    })
}

/// `local` is whether the page comes from a network at home itself. Others have no business there.
pub fn picture(client: &Client, address: &str, local: bool, stop: &Stop) -> Result<WebPicture> {
    let url = parse(address)?;
    let rules = Rules {
        local,
        secure: url.scheme() == "https",
        ..PICTURE
    };
    let mut answer = client.get(&url, rules, stop)?;
    let (bytes, more) = answer.body.read_all(MOST_PICTURE)?;
    if more {
        return Err(Trouble::TooLarge);
    }
    stop.check()?;
    let (size, small, pixels) = read_small(bytes, PICTURE_BOX).map_err(Trouble::Other)?;
    let stamp = Stamp::new(small, pixels);
    let stamp = stamp.ok_or_else(|| Trouble::Other("the picture has no pixels".to_owned()))?;
    Ok(WebPicture {
        size,
        stamp: stamp.into(),
    })
}

/// Saves a file, and tells how many bytes there are of how many.
pub fn save(
    client: &Client,
    root: &Path,
    address: &str,
    stop: &Stop,
    tell: impl Fn(u64, Option<u64>),
) -> Result<PathBuf> {
    let url = parse(address)?;
    let rules = Rules {
        secure: url.scheme() == "https",
        ..FILE
    };
    let mut answer = client.get(&url, rules, stop)?;
    let all = answer.length;
    let name = file_name(&answer);
    let failed = Trouble::Said;
    let mut saving = Saving::begin(root.to_owned(), &name, all.unwrap_or(0)).map_err(failed)?;
    let mut piece = vec![0; 64 << 10];
    let (mut done, mut told) = (0, Instant::now());
    tell(0, all);
    loop {
        let long = answer.body.read(&mut piece)?;
        if long == 0 {
            break;
        }
        saving.write(&piece[..long]).map_err(failed)?;
        done += long as u64;
        if told.elapsed() >= TELL {
            told = Instant::now();
            tell(done, all);
        }
    }
    if answer.body.is_cut() || all.is_some_and(|all| all != done) {
        return Err(Trouble::Lost);
    }
    stop.check()?;
    saving.finish().map_err(failed)
}

#[cfg(test)]
#[path = "web/tests.rs"]
mod tests;
