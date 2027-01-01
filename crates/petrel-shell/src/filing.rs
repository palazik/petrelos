// SPDX-License-Identifier: GPL-3.0-or-later
//! Files under fingers. The files themselves are only made up here: `petrel-files` has the real ones,
//! and tests of its own.

use std::collections::BTreeMap;
use std::ffi::OsStr;
use std::os::unix::ffi::OsStrExt;
use std::path::{Path, PathBuf};
use std::sync::Arc;

use petrel_render::Photo;

use crate::apps::{DRAW, FILES, NOTES};
use crate::files::{
    Asker, Contents, DOCUMENTS, Details, FileAnswer, FileCommand, FileEntry, FileKind, HOME,
    Listing, Opened, PICTURES, Space, Verb, View, Work, Zone,
};
use crate::tests::Phone;
use crate::{HEIGHT, Phase, Shell, WIDTH, keyboard};

/// Everything that is on it. Folders have no text.
pub(crate) struct Disk {
    files: BTreeMap<PathBuf, Option<String>>,
    log: Vec<FileCommand>,
    /// Copies so slowly that it never ends by itself.
    slow: bool,
    work: Option<Work>,
    waits: Option<Asker>,
    /// Answers with this to everything that changes something.
    refuses: Option<String>,
}

impl Disk {
    pub fn new() -> Self {
        let mut files = BTreeMap::new();
        for folder in ["/", HOME, DOCUMENTS, PICTURES, "/home/Downloads", "/dev"] {
            files.insert(folder.into(), None);
        }
        for (path, text) in [
            ("/home/Documents/a.txt", "one\ntwo"),
            ("/home/Documents/b.txt", "three"),
            ("/home/Documents/c.bin", "\u{1}"),
            ("/home/Downloads/example.apk", "PK"),
            ("/home/Pictures/p.png", ""),
            ("/dev/null", ""),
            ("/init", "x"),
        ] {
            files.insert(path.into(), Some(text.to_owned()));
        }
        Self {
            files,
            log: Vec::new(),
            slow: false,
            work: None,
            waits: None,
            refuses: None,
        }
    }

    /// As if `petrel-android` had installed an app.
    pub fn install(&mut self, path: &str) {
        self.files.insert("/apps".into(), None);
        self.files.insert(path.into(), Some("PK".to_owned()));
    }

    fn zone(path: &Path) -> Zone {
        if path.starts_with(HOME) {
            Zone::Home
        } else if path.starts_with("/dev") {
            Zone::Names
        } else {
            Zone::System
        }
    }

    fn kind(&self, path: &Path) -> FileKind {
        match self.files.get(path) {
            Some(None) => FileKind::Folder,
            _ => FileKind::of(path.file_name().unwrap_or_default()),
        }
    }

    fn below(&self, path: &Path) -> Vec<(PathBuf, Option<String>)> {
        let all = self
            .files
            .iter()
            .filter(|(there, _)| there.starts_with(path));
        all.map(|(path, text)| (path.clone(), text.clone()))
            .collect()
    }

    fn put(&mut self, paths: &[PathBuf], to: &Path, moves: bool) {
        for path in paths {
            let new = to.join(path.file_name().unwrap());
            for (old, text) in self.below(path) {
                let rest = old.strip_prefix(path).unwrap();
                let new = if rest == Path::new("") {
                    new.clone()
                } else {
                    new.join(rest)
                };
                if moves {
                    self.files.remove(&old);
                }
                self.files.insert(new, text);
            }
        }
    }

    fn answer(&mut self, command: FileCommand) -> Option<FileAnswer> {
        let gone = || "It is not there any more.".to_owned();
        let changes = !matches!(
            command,
            FileCommand::List { .. }
                | FileCommand::Open(_)
                | FileCommand::Details(_)
                | FileCommand::Cancel
        );
        if let Some(why) = self.refuses.clone().filter(|_| changes) {
            return Some(match command {
                FileCommand::Copy { .. } | FileCommand::Move { .. } | FileCommand::Delete(_) => {
                    FileAnswer::Over(Err(why))
                }
                _ => FileAnswer::Done(Err(why)),
            });
        }
        Some(match command {
            FileCommand::List { folder, sort } => {
                let inside = self.files.iter();
                let inside = inside.filter(|(path, _)| path.parent() == Some(&folder));
                let mut entries: Vec<_> = inside
                    .map(|(path, text)| FileEntry {
                        name: path.file_name().unwrap().to_owned(),
                        kind: self.kind(path),
                        size: text.as_ref().map(|text| text.len() as u64),
                        changed: Some(1_798_740_000),
                        items: None,
                    })
                    .collect();
                entries.sort_by(|a, b| sort.order(a, b));
                FileAnswer::Listing(match self.files.get(&folder) {
                    Some(None) => Ok(Listing {
                        zone: Self::zone(&folder),
                        folder,
                        entries,
                        more: false,
                        space: Some(Space {
                            free: 5_000_000_000,
                            in_memory: true,
                        }),
                    }),
                    _ => Err(gone()),
                })
            }
            FileCommand::Open(path) => {
                assert_ne!(Self::zone(&path), Zone::Names, "these stay closed");
                let Some(Some(text)) = self.files.get(&path) else {
                    return Some(FileAnswer::Opened(Err(gone())));
                };
                let view = match self.kind(&path) {
                    FileKind::Text => View::Text {
                        text: text.clone(),
                        whole: true,
                    },
                    FileKind::Picture => View::Picture {
                        photo: Arc::new(Photo::new((40, 30), vec![255; 4800]).unwrap()),
                        size: (40, 30),
                    },
                    FileKind::Package => View::Package,
                    _ => View::Bytes(text.clone().into_bytes()),
                };
                let zone = Self::zone(&path);
                FileAnswer::Opened(Ok(Box::new(Opened { path, zone, view })))
            }
            FileCommand::Details(path) => FileAnswer::Details(Ok(Details {
                zone: Self::zone(&path),
                kind: self.kind(&path),
                size: Some(10),
                files: 1,
                folders: 0,
                more: false,
                changed: None,
                leads_to: None,
                path,
            })),
            FileCommand::Make { folder, name } => {
                let path = folder.join(name);
                self.files.insert(path.clone(), None);
                FileAnswer::Done(Ok(path))
            }
            FileCommand::Rename { path, name } => {
                let new = path.with_file_name(name);
                for (old, text) in self.below(&path) {
                    self.files.remove(&old);
                    let rest = old.strip_prefix(&path).unwrap();
                    let new = if rest == Path::new("") {
                        new.clone()
                    } else {
                        new.join(rest)
                    };
                    self.files.insert(new, text);
                }
                FileAnswer::Done(Ok(new))
            }
            FileCommand::Save {
                folder,
                name,
                contents,
            } => self.save(folder.join(name), contents),
            FileCommand::Write { path, contents } => self.save(path, contents),
            FileCommand::Copy { paths, to } => {
                self.put(&paths, &to, false);
                FileAnswer::Over(Ok(None))
            }
            FileCommand::Move { paths, to } => {
                self.put(&paths, &to, true);
                FileAnswer::Over(Ok(None))
            }
            FileCommand::Delete(paths) => {
                for path in paths {
                    self.files.retain(|there, _| !there.starts_with(&path));
                }
                FileAnswer::Over(Ok(None))
            }
            FileCommand::Cancel => return None,
        })
    }

    fn save(&mut self, path: PathBuf, contents: Contents) -> FileAnswer {
        let text = match contents {
            Contents::Text(text) => text,
            Contents::Drawing(drawing) => format!("{} lines", drawing.lines.len()),
        };
        self.files.insert(path.clone(), Some(text));
        FileAnswer::Done(Ok(path))
    }

    pub fn exchange(&mut self, shell: &mut Shell) -> bool {
        let mut answers = Vec::new();
        for (asker, command) in shell.file_commands() {
            for path in changed(&command) {
                assert!(path.starts_with(HOME), "{command:?}");
                assert_ne!(path, Path::new(HOME), "{command:?}");
            }
            self.log.push(command.clone());
            if self.slow && matches!(command, FileCommand::Copy { .. }) {
                self.waits = Some(asker);
                self.work = Some(Work {
                    verb: Verb::Copy,
                    part: 0.4,
                    done: 1,
                    all: 3,
                });
                continue;
            }
            if command == FileCommand::Cancel
                && let Some(asker) = self.waits.take()
            {
                self.work = None;
                answers.push((asker, FileAnswer::Over(Ok(None))));
            }
            answers.extend(self.answer(command).map(|answer| (asker, answer)));
        }
        shell.set_files(answers, self.work)
    }

    fn text(&self, path: &str) -> Option<&str> {
        self.files.get(Path::new(path))?.as_deref()
    }

    fn has(&self, path: &str) -> bool {
        self.files.contains_key(Path::new(path))
    }
}

/// What a command would change.
fn changed(command: &FileCommand) -> Vec<PathBuf> {
    match command {
        FileCommand::Make { folder, name } | FileCommand::Save { folder, name, .. } => {
            vec![folder.join(name)]
        }
        FileCommand::Rename { path, .. } | FileCommand::Write { path, .. } => vec![path.clone()],
        FileCommand::Move { paths, .. } | FileCommand::Delete(paths) => paths.clone(),
        FileCommand::Copy { paths, to } => {
            let new = paths.iter().map(|path| to.join(path.file_name().unwrap()));
            new.collect()
        }
        _ => Vec::new(),
    }
}

const PLUS: (f32, f32) = (WIDTH - 62.0, HEIGHT - 86.0);
const BACK: (f32, f32) = (34.0, 108.0);
/// Buttons of a dialog, without and with the keyboard under it.
const LOW: f32 = 456.0;
const HIGH: f32 = 345.0;
const NO: f32 = 110.0;
const YES: f32 = 290.0;
const BAR: f32 = HEIGHT - 82.0;

/// A line of the first page, and of a folder with more than one thing in it.
fn home(i: usize) -> (f32, f32) {
    (200.0, 284.0 + 64.0 * i as f32)
}
fn line(i: usize) -> (f32, f32) {
    (200.0, 262.0 + 64.0 * i as f32)
}
/// The only line in a folder.
const ONLY: (f32, f32) = (200.0, 208.0);
/// The line under the three folders.
const SYSTEM: (f32, f32) = (200.0, 490.0);
/// Buttons in the bar for what is chosen.
const COPY: (f32, f32) = (52.0, BAR);
const MOVE: (f32, f32) = (126.0, BAR);
const RENAME: (f32, f32) = (198.0, BAR);
const DELETE: (f32, f32) = (270.0, BAR);
const DETAILS: (f32, f32) = (346.0, BAR);
const CANCEL: (f32, f32) = (100.0, HEIGHT - 78.0);
const HERE: (f32, f32) = (300.0, HEIGHT - 78.0);

fn files() -> Phone {
    let mut phone = Phone::new("home");
    phone.disk = Some(Disk::new());
    phone.open(FILES);
    phone.rest();
    phone
}

impl Phone {
    fn disk(&mut self) -> &mut Disk {
        self.disk.as_mut().unwrap()
    }

    fn go(&mut self, at: (f32, f32)) {
        self.tap(at);
        self.rest();
    }

    fn hold(&mut self, (x, y): (f32, f32)) {
        self.shell.touch(0, Phase::Down, x, y, self.now);
        self.frames(70);
        self.shell.touch(0, Phase::Up, x, y, self.now);
        self.rest();
    }

    /// Letters of the top row.
    fn write(&mut self, text: &str) {
        for letter in text.chars() {
            let i = "qwertyuiop".find(letter).unwrap() as f32;
            let y = HEIGHT - keyboard::TALL + 39.0;
            self.go((WIDTH / 10.0 * (i + 0.5), y));
        }
    }

    fn edge(&mut self) {
        self.swipe((6.0, 500.0), (300.0, 500.0), 0.12);
        self.rest();
    }

    fn page(&self) -> String {
        self.shell.stage.text(FILES)
    }
}

#[test]
fn folders_lead_to_folders_and_back() {
    let mut phone = files();
    assert_eq!(phone.page(), "/home: Documents, Downloads, Pictures");
    phone.go(home(0));
    assert_eq!(phone.page(), "/home/Documents: a.txt, b.txt, c.bin");
    phone.go(BACK);
    assert_eq!(phone.page(), "/home: Documents, Downloads, Pictures");
    phone.go(home(2));
    phone.edge();
    assert_eq!(phone.page(), "/home: Documents, Downloads, Pictures");
    // The way that is written under the title leads back, too.
    phone.go(home(0));
    phone.go((40.0, 148.0));
    assert_eq!(phone.page(), "/home: Documents, Downloads, Pictures");
    // The bottom edge closes the app from anywhere.
    phone.go(home(0));
    phone.close();
    phone.rest();
    assert_eq!(phone.showing(), "home");
}

#[test]
fn what_changed_meanwhile_is_there_when_it_comes_back() {
    let mut phone = files();
    phone.close();
    phone.rest();
    phone
        .disk()
        .files
        .insert("/home/new.txt".into(), Some(String::new()));
    phone.open(FILES);
    phone.rest();
    assert_eq!(
        phone.page(),
        "/home: Documents, Downloads, Pictures, new.txt"
    );
}

#[test]
fn nothing_is_deleted_without_a_question() {
    let mut phone = files();
    phone.go(home(0));
    phone.hold(line(0));
    phone.go(line(1));
    phone.go(DELETE);
    phone.go((NO, LOW));
    assert!(phone.disk().has("/home/Documents/a.txt"));
    // Beside the question is no, too.
    phone.go(DELETE);
    phone.go((200.0, 820.0));
    assert!(phone.disk().has("/home/Documents/a.txt"));
    phone.go(DELETE);
    phone.go((YES, LOW));
    assert_eq!(phone.page(), "/home/Documents: c.bin");
    assert!(!phone.disk().has("/home/Documents/b.txt"));
}

#[test]
fn the_way_back_ends_a_choice_first() {
    let mut phone = files();
    phone.go(home(0));
    phone.hold(line(0));
    phone.go(BACK);
    assert!(phone.page().starts_with("/home/Documents"));
    // Nothing is chosen any more, so a tap opens again.
    phone.go(line(1));
    assert_eq!(phone.page(), "/home/Documents/b.txt: three");
}

#[test]
fn things_are_copied_and_moved_to_where_one_goes() {
    let mut phone = files();
    phone.go(home(0));
    phone.hold(line(0));
    phone.go(COPY);
    phone.go(BACK);
    phone.go(home(2));
    phone.go(HERE);
    assert_eq!(phone.page(), "/home/Pictures: a.txt, p.png");
    assert!(phone.disk().has("/home/Documents/a.txt"));

    phone.hold(line(1));
    phone.go(MOVE);
    phone.go(BACK);
    phone.go(HERE);
    assert!(phone.disk().has("/home/p.png"));
    assert!(!phone.disk().has("/home/Pictures/p.png"));

    // Or not at all.
    phone.go(home(0));
    phone.hold(line(0));
    phone.go(MOVE);
    phone.go(CANCEL);
    assert!(phone.disk().has("/home/Documents/a.txt"));
    assert_eq!(
        phone
            .disk()
            .log
            .iter()
            .filter(|c| matches!(c, FileCommand::Move { .. }))
            .count(),
        1
    );
}

#[test]
fn a_folder_is_made_and_renamed() {
    let mut phone = files();
    phone.go(home(2));
    phone.go(PLUS);
    phone.write("trip");
    phone.go((YES, HIGH));
    assert_eq!(phone.shell.memory.board.value(), 0.0);
    assert_eq!(phone.page(), "/home/Pictures: Trip, p.png");
    phone.hold(line(0));
    phone.go(RENAME);
    phone.write("two");
    phone.go((YES, HIGH));
    let page = phone.page();
    assert!(page.to_lowercase().contains("triptwo"), "{page}");
}

#[test]
fn a_name_that_does_not_work_can_be_corrected() {
    let mut phone = files();
    phone.go(PLUS);
    phone.write("we");
    phone.disk().refuses = Some("There is already something with this name.".to_owned());
    phone.go((YES, HIGH));
    phone.disk().refuses = None;
    phone.write("t");
    phone.go((YES, HIGH));
    assert!(phone.disk().has("/home/Wet"), "{}", phone.page());
}

#[test]
fn the_system_can_only_be_looked_at() {
    let mut phone = files();
    phone.go(SYSTEM);
    assert_eq!(phone.page(), "/: dev, home, init");
    phone.go(PLUS);
    phone.write("q"); // there is no keyboard, and no folder is made
    phone.hold(line(2));
    for button in [MOVE, RENAME, DELETE] {
        phone.go(button);
        phone.go((YES, LOW));
    }
    assert!(
        !phone
            .disk()
            .log
            .iter()
            .any(|command| !changed(command).is_empty())
    );
    assert_eq!(phone.disk().files.len(), Disk::new().files.len());
}

#[test]
fn nothing_is_put_into_the_system() {
    let mut phone = files();
    phone.go(home(0));
    phone.hold(line(0));
    phone.go(COPY);
    phone.go(BACK);
    // While something waits for a place, only folders can be opened.
    phone.go(SYSTEM);
    phone.go(HERE);
    assert!(!phone.disk().has("/a.txt"));
}

#[test]
fn a_file_of_the_system_can_be_copied_out_of_it() {
    let mut phone = files();
    phone.go(SYSTEM);
    phone.hold(line(2));
    phone.go(COPY);
    phone.go(HERE); // not here
    assert!(!phone.disk().has("/home/init"));
    phone.go(BACK);
    phone.go(HERE);
    assert!(phone.disk().has("/home/init"));
    assert!(phone.disk().has("/init"));
}

#[test]
fn devices_are_named_and_stay_closed() {
    let mut phone = files();
    phone.go(SYSTEM);
    phone.go(line(0));
    assert_eq!(phone.page(), "/dev: null");
    phone.go((200.0, 254.0));
    assert_eq!(phone.page(), "about /dev/null");
    let opened = |command: &FileCommand| matches!(command, FileCommand::Open(_));
    assert!(!phone.disk().log.iter().any(opened));
}

#[test]
fn an_app_for_android_shows_its_details() {
    let mut phone = files();
    phone.go(home(1));
    phone.go(ONLY);
    assert_eq!(phone.page(), "about /home/Downloads/example.apk");
    phone.go(BACK);
    assert_eq!(phone.page(), "/home/Downloads: example.apk");
}

#[test]
fn a_text_is_changed_and_saved() {
    let mut phone = files();
    phone.go(home(0));
    phone.go(line(0));
    assert_eq!(phone.page(), "/home/Documents/a.txt: one\ntwo");
    phone.go(PLUS); // the pencil
    phone.write("q");
    phone.go((WIDTH - 62.0, HEIGHT - keyboard::TALL - 56.0));
    let text = phone
        .disk()
        .text("/home/Documents/a.txt")
        .unwrap()
        .to_lowercase();
    assert_eq!(text, "qone\ntwo");
    phone.go(BACK);
    assert!(phone.page().starts_with("/home/Documents:"));
}

#[test]
fn leaving_a_changed_text_asks_what_to_do() {
    for (leave, answer, wanted) in [
        ("tap", YES, "qone\ntwo"),
        ("tap", NO, "one\ntwo"),
        ("swipe", YES, "qone\ntwo"),
        ("swipe", NO, "one\ntwo"),
    ] {
        let mut phone = files();
        phone.go(home(0));
        phone.go(line(0));
        phone.go(PLUS);
        phone.write("q");
        if leave == "tap" {
            phone.go(BACK);
        } else {
            phone.swipe((6.0, 400.0), (300.0, 400.0), 0.12);
            phone.rest();
        }
        assert!(phone.page().contains(".txt: "), "{leave} {}", phone.page());
        phone.go((answer, LOW));
        assert!(
            phone.page().starts_with("/home/Documents:"),
            "{leave} {}",
            phone.page()
        );
        let text = phone.disk().text("/home/Documents/a.txt").unwrap();
        assert_eq!(text.to_lowercase(), wanted, "{leave}");
    }
}

#[test]
fn a_text_that_was_not_saved_outlives_the_app() {
    let mut phone = files();
    phone.go(home(0));
    phone.go(line(0));
    phone.go(PLUS);
    phone.write("q");
    phone.close();
    phone.rest();
    phone.open(FILES);
    phone.rest();
    assert_eq!(
        phone.page().to_lowercase(),
        "/home/documents/a.txt: qone\ntwo"
    );
}

#[test]
fn a_text_that_could_not_be_saved_comes_back() {
    let mut phone = files();
    phone.go(home(0));
    phone.go(line(0));
    phone.go(PLUS);
    phone.write("q");
    phone.disk().refuses = Some("There is no room".to_owned());
    phone.go(BACK);
    phone.go((YES, LOW));
    phone.rest();
    assert_eq!(
        phone.page().to_lowercase(),
        "/home/documents/a.txt: qone\ntwo"
    );
}

#[test]
fn another_order_is_asked_for_at_once() {
    let mut phone = files();
    phone.go(home(0));
    let lists = |phone: &mut Phone| {
        let log = phone.disk().log.iter();
        log.filter(|command| matches!(command, FileCommand::List { .. }))
            .count()
    };
    let before = lists(&mut phone);
    phone.go((WIDTH / 2.0, 176.0));
    assert!(lists(&mut phone) > before);
}

#[test]
fn a_picture_comes_near_and_goes_away_again() {
    let mut phone = files();
    phone.go(home(2));
    phone.go(ONLY);
    assert_eq!(
        phone.page(),
        "/home/Pictures/p.png: picture (40, 30) at 1.0"
    );
    let twice = |phone: &mut Phone| {
        phone.tap((200.0, 460.0));
        phone.frames(5);
        phone.go((200.0, 460.0));
    };
    twice(&mut phone);
    assert!(phone.page().ends_with("at 3.0"), "{}", phone.page());
    twice(&mut phone);
    assert!(phone.page().ends_with("at 1.0"), "{}", phone.page());
    // Two fingers that part.
    phone.shell.touch(0, Phase::Down, 180.0, 460.0, phone.now);
    phone.shell.touch(1, Phase::Down, 220.0, 460.0, phone.now);
    for i in 1..=20 {
        phone.frame();
        let by = i as f32 * 2.0;
        phone
            .shell
            .touch(0, Phase::Move, 180.0 - by, 460.0, phone.now);
        phone
            .shell
            .touch(1, Phase::Move, 220.0 + by, 460.0, phone.now);
    }
    phone.shell.touch(0, Phase::Up, 140.0, 460.0, phone.now);
    phone.shell.touch(1, Phase::Up, 260.0, 460.0, phone.now);
    phone.rest();
    assert!(phone.page().ends_with("at 3.0"), "{}", phone.page());
    phone.edge();
    assert_eq!(phone.page(), "/home/Pictures: p.png");
}

#[test]
fn long_work_can_be_stopped() {
    let mut phone = files();
    phone.disk().slow = true;
    phone.go(home(0));
    phone.hold(line(0));
    phone.go(COPY);
    phone.go(HERE);
    phone.frames(120);
    assert!(phone.disk().work.is_some());
    // One can go on looking around, and it is still there.
    phone.tap(BACK);
    phone.frames(120);
    assert_eq!(phone.page(), "/home: Documents, Downloads, Pictures");
    phone.go((WIDTH - 56.0, HEIGHT - 81.0));
    assert!(phone.disk().log.contains(&FileCommand::Cancel));
    assert!(phone.disk().work.is_none());
}

#[test]
fn trouble_is_told_until_somebody_saw_it() {
    let mut phone = files();
    phone.go(home(0));
    phone.hold(line(0));
    phone.go(DELETE);
    phone.disk().refuses = Some("It cannot be changed.".to_owned());
    phone.go((YES, LOW));
    phone.disk().refuses = None;
    assert!(phone.disk().has("/home/Documents/a.txt"));
    phone.frames(1200);
    let drawn = phone.drawn();
    phone.go((200.0, HEIGHT - 72.0));
    assert!(phone.drawn() < drawn);
}

#[test]
fn strange_names_do_no_harm() {
    let mut phone = files();
    let names: [&[u8]; 6] = [
        b"\xFF\xFE\x80",
        b"two\nlines",
        "\u{202E}gnp.exe".as_bytes(),
        &[b'w'; 255],
        " ".as_bytes(),
        "\u{0301}\u{0301}\u{0301}".as_bytes(),
    ];
    for name in names {
        let path = Path::new(DOCUMENTS).join(OsStr::from_bytes(name));
        phone.disk().files.insert(path, Some("x".to_owned()));
    }
    phone.go(home(0));
    for i in 0..9 {
        phone.go(line(i));
        assert!(!phone.page().starts_with("/home/Documents:"), "{i}");
        phone.go(BACK);
        phone.hold(line(i));
        phone.go(DETAILS);
        assert!(phone.page().starts_with("about "), "{i} {}", phone.page());
        phone.go(BACK);
    }
}

#[test]
fn thousands_of_files_are_no_more_work_than_a_few() {
    let mut phone = files();
    for i in 0..5000 {
        let path = Path::new(DOCUMENTS).join(format!("file {i}"));
        phone.disk().files.insert(path, Some(String::new()));
    }
    phone.go(home(0));
    assert!(phone.drawn() < 1500, "{}", phone.drawn());
    phone.swipe((200.0, 700.0), (200.0, 200.0), 0.05);
    phone.rest();
    assert!(phone.drawn() < 1500, "{}", phone.drawn());
}

#[test]
fn without_files_nothing_offers_them() {
    let mut phone = Phone::new("home");
    phone.open(FILES);
    phone.rest();
    assert_eq!(phone.page(), "/home: ");
    phone.go(PLUS);
    assert!(phone.shell.file_commands().is_empty());
    let mut phone = Phone::new("writing");
    phone.go((WIDTH - 42.0, 109.0));
    assert!(phone.shell.file_commands().is_empty());
}

#[test]
fn a_note_goes_to_one_file_however_often_it_is_saved() {
    let mut phone = Phone::new("home");
    phone.disk = Some(Disk::new());
    phone.open(NOTES);
    phone.rest();
    phone.go(PLUS);
    phone.write("we");
    let save = (WIDTH - 42.0, 109.0);
    phone.go(save);
    assert_eq!(phone.disk().text("/home/Documents/We.txt"), Some("We"));
    // Nothing changed, so there is nothing to do.
    let before = phone.disk().log.len();
    phone.go(save);
    assert_eq!(phone.disk().log.len(), before);
    phone.write("t");
    phone.go(save);
    assert_eq!(phone.disk().text("/home/Documents/We.txt"), Some("Wet"));
    assert!(!phone.disk().has("/home/Documents/Wet.txt"));
}

#[test]
fn a_drawing_is_saved_as_a_picture() {
    let mut phone = Phone::new("home");
    phone.disk = Some(Disk::new());
    phone.open(DRAW);
    phone.rest();
    let save = (WIDTH - 14.0 - 132.0, HEIGHT - 71.0);
    phone.go(save);
    assert!(!phone.disk().has("/home/Pictures/Drawing.png"));
    phone.swipe((80.0, 200.0), (300.0, 400.0), 0.2);
    phone.rest(); // the tools come back
    phone.go(save);
    let lines = phone.disk().text("/home/Pictures/Drawing.png").unwrap();
    assert!(lines.ends_with(" lines") && lines != "0 lines", "{lines}");
}
