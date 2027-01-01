// SPDX-License-Identifier: GPL-3.0-or-later
//! What the shell and whoever has the files say to each other. The shell itself never reads or writes
//! one: it asks, goes on drawing, and hears about it later.
//!
//! Paths begin with "/", which is the root of the files that can be seen. Everything that can be
//! changed is in `HOME`.

use std::cmp::Ordering;
use std::ffi::{OsStr, OsString};
use std::path::{Path, PathBuf};
use std::sync::Arc;

use petrel_render::{Color, Photo};

use crate::wifi::readable;

pub const HOME: &str = "/home";
pub const DOCUMENTS: &str = "/home/Documents";
pub const PICTURES: &str = "/home/Pictures";
pub const DOWNLOADS: &str = "/home/Downloads";
/// Is there once something was filmed.
pub const VIDEOS: &str = "/home/Videos";

/// What may be done in a folder.
#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub enum Zone {
    /// It belongs to whoever uses the phone.
    Home,
    /// It can only be looked at.
    System,
    /// Files there are switches and devices, and reading some has effects. Only names are shown.
    Names,
}

#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub enum FileKind {
    Folder,
    Text,
    Picture,
    Film,
    /// An app for Android.
    Package,
    Other,
    /// Leads to a folder, or to something else.
    Link {
        folder: bool,
    },
    /// A device, a pipe or a socket.
    Special,
}

impl FileKind {
    /// What a file seems to be, by the end of its name.
    pub fn of(name: &OsStr) -> Self {
        let end = Path::new(name).extension().unwrap_or_default();
        let end = end.to_string_lossy().to_ascii_lowercase();
        match end.as_str() {
            "txt" | "md" | "log" | "conf" | "toml" | "json" | "csv" | "xml" | "ini" | "sh" => {
                Self::Text
            }
            "png" | "jpg" | "jpeg" | "webp" => Self::Picture,
            "mp4" => Self::Film,
            "apk" => Self::Package,
            _ => Self::Other,
        }
    }

    pub fn is_folder(self) -> bool {
        matches!(self, Self::Folder | Self::Link { folder: true })
    }
}

#[derive(Clone, Debug, PartialEq, Eq)]
pub struct FileEntry {
    pub name: OsString,
    pub kind: FileKind,
    /// Bytes. Only files have a size.
    pub size: Option<u64>,
    /// The last change, in seconds since 1970 in UTC.
    pub changed: Option<i64>,
    /// How many things are in a folder.
    pub items: Option<usize>,
}

#[derive(Clone, Copy, Debug, Default, PartialEq, Eq)]
pub enum Sort {
    #[default]
    Name,
    /// The newest first.
    Date,
    /// The largest first.
    Size,
}

impl Sort {
    /// The order of two things in a folder. Folders come first.
    pub fn order(self, a: &FileEntry, b: &FileEntry) -> Ordering {
        let folders = b.kind.is_folder().cmp(&a.kind.is_folder());
        let by = match self {
            Self::Name => Ordering::Equal,
            Self::Date => b.changed.cmp(&a.changed),
            Self::Size => b.size.cmp(&a.size),
        };
        folders.then(by).then_with(|| by_name(&a.name, &b.name))
    }
}

/// Without a difference between large and small letters, and 2 comes before 10.
fn by_name(a: &OsStr, b: &OsStr) -> Ordering {
    let (x, y) = (a.to_string_lossy(), b.to_string_lossy());
    let (mut x, mut y) = (x.chars().peekable(), y.chars().peekable());
    loop {
        let (Some(&c), Some(&d)) = (x.peek(), y.peek()) else {
            let ended = x.peek().is_some().cmp(&y.peek().is_some());
            return ended.then_with(|| a.cmp(b));
        };
        let order = if c.is_ascii_digit() && d.is_ascii_digit() {
            let number = |chars: &mut std::iter::Peekable<std::str::Chars>| {
                let mut digits = String::new();
                while let Some(digit) = chars.next_if(char::is_ascii_digit) {
                    if digit != '0' || !digits.is_empty() {
                        digits.push(digit);
                    }
                }
                digits
            };
            let (m, n) = (number(&mut x), number(&mut y));
            m.len().cmp(&n.len()).then(m.cmp(&n))
        } else {
            x.next();
            y.next();
            c.to_lowercase().cmp(d.to_lowercase())
        };
        if order != Ordering::Equal {
            return order;
        }
    }
}

/// How much room there is.
#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub struct Space {
    pub free: u64,
    /// Whether the files are kept in memory, and gone after a restart.
    pub in_memory: bool,
}

#[derive(Clone, Debug, PartialEq, Eq)]
pub struct Listing {
    /// Where it really is, after all links.
    pub folder: PathBuf,
    pub zone: Zone,
    pub entries: Vec<FileEntry>,
    /// There are more than these.
    pub more: bool,
    pub space: Option<Space>,
}

/// What is in a file.
#[derive(Clone, Debug)]
pub enum View {
    /// `whole` is false if there is more than this.
    Text {
        text: String,
        whole: bool,
    },
    /// The picture, and its real size.
    Picture {
        photo: Arc<Photo>,
        size: (u32, u32),
    },
    Package,
    /// The first bytes of something else.
    Bytes(Vec<u8>),
    /// Nothing of it can be shown, for this reason.
    Closed(String),
}

#[derive(Clone, Debug)]
pub struct Opened {
    /// Where it really is, after all links.
    pub path: PathBuf,
    pub zone: Zone,
    pub view: View,
}

#[derive(Clone, Debug, PartialEq, Eq)]
pub struct Details {
    pub path: PathBuf,
    pub zone: Zone,
    pub kind: FileKind,
    /// Of everything in it, if it is a folder.
    pub size: Option<u64>,
    pub files: usize,
    pub folders: usize,
    /// It was too much to count all of it.
    pub more: bool,
    pub changed: Option<i64>,
    /// Where a link leads.
    pub leads_to: Option<PathBuf>,
}

/// A drawing as it is on the screen: a sheet of paper, and lines with round ends.
#[derive(Clone, Debug, PartialEq)]
pub struct Drawing {
    pub width: f32,
    pub height: f32,
    pub paper: Color,
    pub lines: Vec<DrawnLine>,
}

#[derive(Clone, Copy, Debug, PartialEq)]
pub struct DrawnLine {
    pub from: (f32, f32),
    pub to: (f32, f32),
    pub width: f32,
    pub color: Color,
}

#[derive(Clone, Debug, PartialEq)]
pub enum Contents {
    Text(String),
    /// Becomes a PNG picture.
    Drawing(Drawing),
}

/// Whose question it was, so that the answer finds its way back.
#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub struct Asker {
    pub app: usize,
    pub number: u64,
}

/// What the shell asks for.
#[derive(Clone, Debug, PartialEq)]
pub enum FileCommand {
    List {
        folder: PathBuf,
        sort: Sort,
    },
    Open(PathBuf),
    Details(PathBuf),
    /// Makes a folder.
    Make {
        folder: PathBuf,
        name: OsString,
    },
    Rename {
        path: PathBuf,
        name: OsString,
    },
    /// Puts something new into a folder. If the name is taken, it gets a similar one.
    Save {
        folder: PathBuf,
        name: OsString,
        contents: Contents,
    },
    /// Writes a file anew, whether it is still there or not.
    Write {
        path: PathBuf,
        contents: Contents,
    },
    Copy {
        paths: Vec<PathBuf>,
        to: PathBuf,
    },
    Move {
        paths: Vec<PathBuf>,
        to: PathBuf,
    },
    Delete(Vec<PathBuf>),
    /// Stops what copies, moves or deletes.
    Cancel,
}

/// What came of it. Problems are said in plain words.
#[derive(Clone, Debug)]
pub enum FileAnswer {
    Listing(Result<Listing, String>),
    Opened(Result<Box<Opened>, String>),
    Details(Result<Details, String>),
    /// A folder was made, something was renamed, or a text was saved. This is where it is now.
    Done(Result<PathBuf, String>),
    /// Copying, moving or deleting is over. What there is to say about it, if anything.
    Over(Result<Option<String>, String>),
}

/// How far copying, moving or deleting is.
#[derive(Clone, Copy, Debug, PartialEq)]
pub struct Work {
    pub verb: Verb,
    /// From 0 to 1.
    pub part: f32,
    /// How many things are done, and how many there are.
    pub done: usize,
    pub all: usize,
}

#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub enum Verb {
    Copy,
    Move,
    Delete,
}

/// A name as it is shown. A file can be called anything, and this has only what can be read, on one
/// line.
pub fn label(name: &OsStr) -> String {
    let shown = readable(&name.to_string_lossy(), 255);
    if shown.is_empty() {
        "No readable name".to_owned()
    } else {
        shown
    }
}

/// The name of the last thing in a path.
pub(crate) fn last(path: &Path) -> String {
    match path.file_name() {
        Some(_) if path == Path::new(HOME) => "Files".to_owned(),
        Some(name) => label(name),
        None => "System".to_owned(),
    }
}

/// "1.2 MB", counted as people do.
pub fn bytes(size: u64) -> String {
    if size < 1000 {
        return match size {
            1 => "1 byte".to_owned(),
            _ => format!("{size} bytes"),
        };
    }
    let mut size = size as f64;
    let mut unit = "";
    for next in ["KB", "MB", "GB", "TB", "PB", "EB"] {
        size /= 1000.0;
        unit = next;
        // What would be written as 1000 belongs to the next unit.
        if size < 999.5 {
            break;
        }
    }
    if size < 9.95 {
        format!("{size:.1} {unit}")
    } else {
        format!("{size:.0} {unit}")
    }
}

/// "1 item", "5 items"
pub(crate) fn count(n: usize, one: &str, many: &str) -> String {
    match n {
        1 => format!("1 {one}"),
        n => format!("{n} {many}"),
    }
}

/// Made up, for pictures and for the rehearsal.
pub(crate) fn example() -> Listing {
    let entry = |name: &str, kind, size, items| FileEntry {
        name: name.into(),
        kind,
        size,
        changed: Some(1_798_740_000),
        items,
    };
    Listing {
        folder: HOME.into(),
        zone: Zone::Home,
        entries: vec![
            entry("Documents", FileKind::Folder, None, Some(3)),
            entry("Downloads", FileKind::Folder, None, Some(0)),
            entry("Pictures", FileKind::Folder, None, Some(12)),
            entry("Example.txt", FileKind::Text, Some(1_480), None),
            entry("Example.png", FileKind::Picture, Some(2_600_000), None),
        ],
        more: false,
        space: Some(Space {
            free: 7_400_000_000,
            in_memory: true,
        }),
    }
}

#[cfg(test)]
mod tests {
    use std::os::unix::ffi::OsStrExt;

    use super::*;

    #[test]
    fn sizes() {
        let texts = [
            0,
            1,
            999,
            1000,
            9_949,
            9_960,
            999_499,
            999_500,
            7_400_000_000,
        ];
        let texts = texts.map(bytes);
        let wanted = [
            "0 bytes",
            "1 byte",
            "999 bytes",
            "1.0 KB",
            "9.9 KB",
            "10 KB",
            "999 KB",
            "1.0 MB",
            "7.4 GB",
        ];
        assert_eq!(texts, wanted);
        assert_eq!(bytes(u64::MAX), "18 EB");
    }

    #[test]
    fn names_are_shown_on_one_line_and_never_empty() {
        assert_eq!(label(OsStr::new("a\n\tb.txt")), "a b.txt");
        assert_eq!(
            label(OsStr::new("photo\u{202E}gnp.apk")),
            "photognp.apk",
            "nothing turns it around"
        );
        assert_eq!(label(OsStr::from_bytes(b"\xFF\xFEa")), "\u{FFFD}\u{FFFD}a");
        assert_eq!(label(OsStr::new("\u{200B}\n")), "No readable name");
        assert_eq!(label(OsStr::new(&"x".repeat(255))).len(), 255);
    }

    #[test]
    fn orders() {
        let entry = |name: &str, kind, size, changed| FileEntry {
            name: name.into(),
            kind,
            size: Some(size),
            changed: Some(changed),
            items: None,
        };
        let mut all = [
            entry("b 10", FileKind::Other, 1, 5),
            entry("B 9", FileKind::Other, 3, 4),
            entry("a", FileKind::Other, 2, 6),
            entry("z", FileKind::Folder, 0, 1),
            entry("b 010", FileKind::Other, 1, 5),
        ];
        let mut names = |sort: Sort| {
            all.sort_by(|a, b| sort.order(a, b));
            let names = all.iter().map(|entry| entry.name.to_str().unwrap());
            names.collect::<Vec<_>>().join(",")
        };
        assert_eq!(names(Sort::Name), "z,a,B 9,b 010,b 10");
        assert_eq!(names(Sort::Date), "z,a,b 010,b 10,B 9");
        assert_eq!(names(Sort::Size), "z,B 9,a,b 010,b 10");
    }
}
