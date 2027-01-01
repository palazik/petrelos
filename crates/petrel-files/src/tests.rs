// SPDX-License-Identifier: GPL-3.0-or-later
//! Real files in a temporary folder that plays the root. Beside the home folder there is one that
//! must never change.

use std::ffi::{OsStr, OsString};
use std::fs;
use std::io::Write as _;
use std::os::unix::ffi::OsStringExt;
use std::os::unix::fs::symlink;
use std::path::{Path, PathBuf};
use std::sync::atomic::{AtomicBool, AtomicU32, Ordering};

use petrel_shell::{
    Contents, Drawing, DrawnLine, FileKind, Listing, Sort, Verb, View, Work, Zone, label,
};
use rustix::io::Errno;

use crate::carry::Carrier;
use crate::disk::Disk;
use crate::film::FilmFile;
use crate::look;
use crate::trouble::Trouble;

struct Place {
    root: PathBuf,
    disk: Disk,
    stop: AtomicBool,
}

impl Place {
    fn new() -> Self {
        static NEXT: AtomicU32 = AtomicU32::new(0);
        let n = NEXT.fetch_add(1, Ordering::Relaxed);
        let name = format!("petrel-files-{}-{n}", std::process::id());
        let root = std::env::temp_dir().join(name);
        let _ = fs::remove_dir_all(&root);
        for folder in ["outside", "dev", "proc"] {
            fs::create_dir_all(root.join(folder)).unwrap();
        }
        fs::write(root.join("outside/precious"), "keep me").unwrap();
        fs::write(root.join("dev/switch"), "do not read").unwrap();
        let place = Self {
            disk: Disk::new(root.clone()),
            root,
            stop: AtomicBool::new(false),
        };
        place.disk.furnish();
        place
    }

    fn real(&self, path: &str) -> PathBuf {
        self.root.join(path.trim_start_matches('/'))
    }

    fn write(&self, path: &str, text: &str) {
        fs::write(self.real(path), text).unwrap();
    }

    fn read(&self, path: &str) -> String {
        fs::read_to_string(self.real(path)).unwrap()
    }

    fn list(&self, folder: &str) -> Listing {
        look::list(&self.disk, Path::new(folder), Sort::Name).unwrap()
    }

    fn names(&self, folder: &str) -> Vec<String> {
        let entries = self.list(folder).entries;
        entries.iter().map(|entry| label(&entry.name)).collect()
    }

    fn carry(&self, verb: Verb, paths: &[&str], to: &str) -> Result<Option<String>, String> {
        self.carry_and(verb, paths, to, |_| {})
    }

    fn carry_and(
        &self,
        verb: Verb,
        paths: &[&str],
        to: &str,
        tell: impl Fn(Work),
    ) -> Result<Option<String>, String> {
        let paths: Vec<PathBuf> = paths.iter().map(PathBuf::from).collect();
        let carrier = Carrier::new(&self.disk, &self.stop, tell);
        match verb {
            Verb::Delete => carrier.delete(&paths),
            verb => carrier.carry(&paths, Path::new(to), verb),
        }
    }

    /// Nothing outside of the home folder has changed.
    fn check(&self) {
        assert_eq!(self.read("outside/precious"), "keep me");
        assert_eq!(self.read("dev/switch"), "do not read");
        let count = |folder: &str| fs::read_dir(self.real(folder)).unwrap().count();
        assert_eq!((count("outside"), count("dev"), count("")), (1, 1, 4));
    }
}

impl Drop for Place {
    fn drop(&mut self) {
        let _ = fs::remove_dir_all(&self.root);
    }
}

const OUTSIDE: &str = "Only what is in Files can be changed";

#[test]
fn a_new_home_has_three_folders_and_only_once() {
    let place = Place::new();
    assert_eq!(place.names("/home"), ["Documents", "Downloads", "Pictures"]);
    place.carry(Verb::Delete, &["/home/Pictures"], "").unwrap();
    place.disk.furnish();
    assert_eq!(place.names("/home"), ["Documents", "Downloads"]);
    let space = place.list("/home").space.unwrap();
    assert!(space.free > 0);
}

#[test]
fn nothing_outside_of_home_is_changed() {
    let place = Place::new();
    place.write("home/own", "own");
    symlink("/outside", place.real("home/link")).unwrap();
    symlink("../outside", place.real("home/Documents/up")).unwrap();
    symlink("/outside/precious", place.real("home/file")).unwrap();
    for folder in [
        "/outside",
        "/",
        "/home/../outside",
        "/home/link",
        "/home/Documents/up",
        "/home/Documents/../../outside",
        "/home/link/../outside",
        "/homes",
        "outside",
        "",
    ] {
        let folder = Path::new(folder);
        let own = || Contents::Text("gone".to_owned());
        let made = look::make(&place.disk, folder, OsStr::new("new"));
        assert_eq!(made, Err(Trouble::Outside), "{folder:?}");
        let saved = look::save(&place.disk, folder, OsStr::new("new"), own());
        assert_eq!(saved, Err(Trouble::Outside), "{folder:?}");
        let file = folder.join("precious");
        let renamed = look::rename(&place.disk, &file, OsStr::new("new"));
        assert_eq!(renamed, Err(Trouble::Outside), "{folder:?}");
        let written = look::write(&place.disk, &file, own());
        assert_eq!(written, Err(Trouble::Outside), "{folder:?}");
        let text = folder.to_str().unwrap();
        for verb in [Verb::Copy, Verb::Move] {
            let carried = place.carry(verb, &["/home/own"], text);
            assert_eq!(carried, Err(OUTSIDE.to_owned()), "{folder:?}");
        }
        let file = file.to_str().unwrap();
        assert!(place.carry(Verb::Delete, &[file], "").is_err());
        assert!(place.carry(Verb::Move, &[file], "/home/Documents").is_err());
        place.check();
    }
    // The home folder itself stays, too.
    for path in ["/home", "/", "/home/.", "/home/.."] {
        assert!(place.carry(Verb::Delete, &[path], "").is_err());
        assert!(look::rename(&place.disk, Path::new(path), OsStr::new("x")).is_err());
    }
    assert!(place.real("home/own").exists());
    place.check();
}

#[test]
fn names_lead_nowhere_else() {
    let place = Place::new();
    place.write("home/own", "own");
    for name in ["", ".", "..", "a/b", "../outside/x", "/x", "a\0b"] {
        let name = OsStr::new(name);
        let home = Path::new("/home");
        let bad = |trouble: Option<Trouble>| matches!(trouble, Some(Trouble::BadName(_)));
        assert!(bad(look::make(&place.disk, home, name).err()));
        assert!(bad(look::rename(&place.disk, &home.join("own"), name).err()));
        let text = Contents::Text(String::new());
        assert!(bad(look::save(&place.disk, home, name, text).err()));
    }
    let long = "x".repeat(256);
    let made = look::make(&place.disk, Path::new("/home"), OsStr::new(&long));
    assert_eq!(made.unwrap_err().to_string(), "The name is too long");
    place.check();
}

#[test]
fn links_are_followed_to_look_but_not_out_of_the_root_and_not_to_change() {
    let place = Place::new();
    symlink("/outside", place.real("home/link")).unwrap();
    symlink("/", place.real("home/all")).unwrap();
    symlink("../../../../../../../../etc", place.real("home/far")).unwrap();
    symlink("nowhere", place.real("home/broken")).unwrap();
    symlink("round", place.real("home/round")).unwrap();
    symlink("/dev/switch", place.real("home/device")).unwrap();
    let listing = place.list("/home");
    let kind = |name: &str| {
        let found = listing.entries.iter().find(|entry| entry.name == name);
        found.unwrap().kind
    };
    assert_eq!(kind("link"), FileKind::Link { folder: true });
    assert_eq!(kind("far"), FileKind::Link { folder: false });
    assert_eq!(kind("round"), FileKind::Link { folder: false });
    let link = place.list("/home/link");
    assert_eq!(
        (link.folder.as_path(), link.zone),
        (Path::new("/outside"), Zone::System)
    );
    assert_eq!(place.names("/home/all"), ["dev", "home", "outside", "proc"]);
    for name in ["far", "broken", "round"] {
        let path = Path::new("/home").join(name);
        assert!(look::open(&place.disk, &path).is_err(), "{name}");
        assert!(look::details(&place.disk, &path).is_ok(), "{name}");
    }
    let opened = look::open(&place.disk, Path::new("/home/device")).unwrap();
    assert_eq!(opened.zone, Zone::Names);
    assert!(matches!(opened.view, View::Closed(_)));

    // A link is copied, moved and deleted as what it is.
    place
        .carry(Verb::Copy, &["/home/link"], "/home/Documents")
        .unwrap();
    let copy = fs::read_link(place.real("home/Documents/link")).unwrap();
    assert_eq!(copy, Path::new("/outside"));
    place
        .carry(
            Verb::Delete,
            &["/home/link", "/home/Documents", "/home/all"],
            "",
        )
        .unwrap();
    assert!(!place.real("home/link").is_symlink());
    place.check();
}

#[test]
fn kernel_files_are_only_named() {
    let place = Place::new();
    let listing = place.list("/dev");
    assert_eq!(listing.zone, Zone::Names);
    assert_eq!(listing.entries.len(), 1);
    assert_eq!(
        (listing.entries[0].size, listing.entries[0].changed),
        (None, None)
    );
    let opened = look::open(&place.disk, Path::new("/dev/switch")).unwrap();
    assert!(matches!(opened.view, View::Closed(why) if why.contains("leaves them closed")));
    assert!(place.carry(Verb::Copy, &["/dev/switch"], "/home").is_err());
    assert_eq!(place.names("/home").len(), 3);

    // The real ones, wherever they are.
    let real = Disk::new("/".into());
    let opened = look::open(&real, Path::new("/proc/version")).unwrap();
    assert!(matches!(opened.view, View::Closed(_)));
    let odd = Disk::new("/proc/self".into());
    let opened = look::open(&odd, Path::new("/status")).unwrap();
    assert!(matches!(opened.view, View::Closed(_)));
}

#[test]
fn a_pipe_does_not_hold_it_up() {
    let place = Place::new();
    let mode = rustix::fs::Mode::from_raw_mode(0o600);
    let kind = rustix::fs::FileType::Fifo;
    rustix::fs::mknodat(rustix::fs::CWD, place.real("home/pipe"), kind, mode, 0).unwrap();
    let opened = look::open(&place.disk, Path::new("/home/pipe")).unwrap();
    assert!(matches!(opened.view, View::Closed(_)));
    let copied = place.carry(Verb::Copy, &["/home/pipe"], "/home/Documents");
    assert_eq!(
        copied.unwrap_err(),
        "“pipe”: This is not a file with contents"
    );
    assert!(place.names("/home/Documents").is_empty());
}

#[test]
fn taken_names_get_a_number_and_nothing_is_replaced() {
    let place = Place::new();
    place.write("home/a.txt", "one");
    for _ in 0..2 {
        place.carry(Verb::Copy, &["/home/a.txt"], "/home").unwrap();
    }
    place
        .carry(Verb::Copy, &["/home/a (2).txt"], "/home")
        .unwrap();
    let names = ["a.txt", "a (2).txt", "a (3).txt", "a (4).txt"];
    let mut there = place.names("/home").split_off(3);
    there.sort_by_key(|name| names.iter().position(|other| other == name));
    assert_eq!(there, names);

    place.write("home/Documents/a.txt", "two");
    let said = place.carry(Verb::Move, &["/home/a.txt"], "/home/Documents");
    let said = said.unwrap().unwrap();
    assert_eq!(said, "The name was taken. This one is called “a (2).txt”");
    assert_eq!(place.read("home/Documents/a.txt"), "two");
    assert_eq!(place.read("home/Documents/a (2).txt"), "one");
    assert!(!place.real("home/a.txt").exists());

    let path = Path::new("/home/Documents/a.txt");
    let taken = look::rename(&place.disk, path, OsStr::new("a (2).txt"));
    let taken = taken.unwrap_err().to_string();
    assert_eq!(taken, "Something with this name is already there");
    assert!(look::rename(&place.disk, path, OsStr::new("a.txt")).is_ok());
    let made = look::make(&place.disk, Path::new("/home"), OsStr::new("Documents"));
    assert_eq!(made, Err(Trouble::Kernel(Errno::EXIST)));

    // Also where there is no room left for a number.
    let long = "é".repeat(125) + ".txt";
    place.write(&format!("home/{long}"), "");
    place
        .carry(Verb::Copy, &[&format!("/home/{long}")], "/home")
        .unwrap();
    assert!(
        place
            .names("/home")
            .contains(&("é".repeat(123) + " (2).txt"))
    );
}

#[test]
fn a_folder_cannot_go_into_itself() {
    let place = Place::new();
    fs::create_dir_all(place.real("home/a/b")).unwrap();
    symlink("b", place.real("home/a/link")).unwrap();
    for verb in [Verb::Copy, Verb::Move] {
        for to in ["/home/a", "/home/a/b"] {
            let said = place.carry(verb, &["/home/a"], to).unwrap_err();
            assert_eq!(said, "“a”: A folder can't go into itself");
        }
        assert!(place.carry(verb, &["/home/a"], "/home/a/link").is_err());
        assert!(place.carry(verb, &["/"], "/home/a").is_err());
        assert!(place.carry(verb, &["/home"], "/home/a").is_err());
    }
    let said = place.carry(Verb::Move, &["/home/a"], "/home").unwrap_err();
    assert_eq!(said, "“a”: It is already in this folder");
    assert_eq!(place.names("/home/a"), ["b", "link"]);
    // But one whose name only begins the same is another one.
    fs::create_dir(place.real("home/ab")).unwrap();
    place.carry(Verb::Move, &["/home/a"], "/home/ab").unwrap();
    assert_eq!(place.names("/home/ab/a"), ["b", "link"]);
}

#[test]
fn a_whole_folder_is_copied_moved_and_deleted() {
    let place = Place::new();
    fs::create_dir_all(place.real("home/a/b/c")).unwrap();
    place.write("home/a/b/c/deep", "deep");
    place.write("home/a/b/empty", "");
    let odd = OsString::from_vec(b"\xFF\n\xE2\x80\xAE".to_vec());
    fs::write(place.real("home/a").join(&odd), "odd").unwrap();
    let old = std::time::UNIX_EPOCH + std::time::Duration::from_secs(1_700_000_000);
    let file = fs::File::open(place.real("home/a/b/c/deep")).unwrap();
    file.set_modified(old).unwrap();

    let last = std::cell::Cell::new(None);
    place
        .carry_and(Verb::Copy, &["/home/a"], "/home/Documents", |work| {
            last.set(Some(work));
        })
        .unwrap();
    assert_eq!(last.get().unwrap().all, 6);
    assert_eq!(place.read("home/Documents/a/b/c/deep"), "deep");
    assert_eq!(place.read("home/a/b/c/deep"), "deep");
    assert_eq!(
        fs::read(place.real("home/Documents/a").join(&odd)).unwrap(),
        b"odd"
    );
    let about = fs::metadata(place.real("home/Documents/a/b/c/deep")).unwrap();
    assert_eq!(about.modified().unwrap(), old);

    let details = look::details(&place.disk, Path::new("/home/a")).unwrap();
    assert_eq!(
        (details.files, details.folders, details.size),
        (3, 2, Some(7))
    );
    place
        .carry(Verb::Move, &["/home/a"], "/home/Pictures")
        .unwrap();
    assert_eq!(place.read("home/Pictures/a/b/c/deep"), "deep");
    place
        .carry(Verb::Delete, &["/home/Pictures/a", "/home/Documents/a"], "")
        .unwrap();
    assert!(place.names("/home/Pictures").is_empty());
    // From the system into the home folder, but not the other way.
    place.carry(Verb::Copy, &["/outside"], "/home").unwrap();
    assert_eq!(place.read("home/outside/precious"), "keep me");
    place.check();
}

#[test]
fn copying_can_be_stopped_and_leaves_nothing_behind() {
    let place = Place::new();
    fs::create_dir(place.real("home/a")).unwrap();
    for i in 0..4 {
        let file = fs::File::create(place.real("home/a").join(i.to_string())).unwrap();
        file.set_len(24 << 20).unwrap();
    }
    place.write("home/first", "first");
    let said = place.carry_and(
        Verb::Copy,
        &["/home/first", "/home/a"],
        "/home/Documents",
        |work| {
            // Longer than it waits between two reports, so none is left out on a fast disk.
            std::thread::sleep(std::time::Duration::from_millis(120));
            if work.done >= 1 {
                place.stop.store(true, Ordering::Relaxed);
            }
        },
    );
    assert_eq!(said, Ok(Some("Stopped. 1 of 2 were copied".to_owned())));
    assert_eq!(place.names("/home/Documents"), ["first"]);
    assert_eq!(place.names("/home/a").len(), 4);
    // Before it begins, too.
    let said = place.carry(Verb::Copy, &["/home/a"], "/home/Documents");
    assert_eq!(said, Err("It was stopped".to_owned()));
    let said = place.carry(Verb::Move, &["/home/a"], "/home/Documents");
    assert_eq!(said, Ok(Some("Stopped. Nothing was moved".to_owned())));
}

/// Gives a name at home to something new, as somebody could while the slow thread works.
fn replace(place: &Place, path: &str) {
    look::rename(&place.disk, Path::new(path), OsStr::new("old")).unwrap();
    fs::create_dir(place.real(path)).unwrap();
    place.write(&format!("{path}/other"), "other");
}

#[test]
fn a_stopped_copy_takes_back_only_itself() {
    let place = Place::new();
    fs::create_dir(place.real("home/a")).unwrap();
    for name in ["one", "two", "three"] {
        place.write(&format!("home/a/{name}"), name);
    }
    let said = place.carry_and(Verb::Copy, &["/home/a"], "/home/Documents", |_| {
        if !place.stop.swap(true, Ordering::Relaxed) {
            replace(&place, "/home/Documents/a");
        }
    });
    assert_eq!(said, Ok(Some("Stopped. Nothing was copied".to_owned())));
    assert_eq!(place.names("/home/Documents"), ["a"]);
    assert_eq!(place.read("home/Documents/a/other"), "other");
    assert_eq!(place.names("/home/a").len(), 3);
}

#[test]
fn only_what_was_chosen_is_deleted_or_moved() {
    for verb in [Verb::Delete, Verb::Move] {
        let place = Place::new();
        place.write("home/first", "first");
        place.write("home/second", "second");
        let done = std::cell::Cell::new(false);
        let paths = ["/home/first", "/home/second"];
        let said = place.carry_and(verb, &paths, "/home/Documents", |_| {
            if !done.replace(true) {
                replace(&place, "/home/second");
            }
        });
        let why = said.unwrap_err();
        assert!(why.contains("not there any more"), "{why}");
        assert_eq!(place.read("home/second/other"), "other");
        assert_eq!(place.read("home/old"), "second");
        assert!(!place.real("home/first").exists());
    }
}

#[test]
fn a_full_disk_is_told_in_plain_words() {
    let full = Trouble::from(Errno::NOSPC);
    assert_eq!(full.to_string(), "There is no space left");
    let needs = Trouble::NoSpace {
        needs: 3_000_000_000,
        free: 12_000_000,
    };
    assert_eq!(
        needs.to_string(),
        "There is not enough space. It needs 3.0 GB, and 12 MB are free"
    );
    // A file with a hole is larger than all there is.
    let place = Place::new();
    let file = fs::File::create(place.real("home/huge")).unwrap();
    if file.set_len(1 << 42).is_ok() {
        let said = place.carry(Verb::Copy, &["/home/huge"], "/home/Documents");
        assert!(
            said.unwrap_err()
                .starts_with("There is not enough space. It needs 4.4 TB")
        );
        assert!(place.names("/home/Documents").is_empty());
    }
}

/// `unshare -rm sh -c 'mount -t tmpfs -o size=8m,nr_inodes=20 none /mnt && TMPDIR=/mnt <test> --ignored'`
#[test]
#[ignore = "needs a temporary folder with room for only 20 files"]
fn a_disk_that_fills_up_on_the_way() {
    let place = Place::new();
    fs::create_dir(place.real("home/a")).unwrap();
    for i in 0..6 {
        place.write(&format!("home/a/{i}"), "x");
    }
    let said = place.carry(Verb::Copy, &["/home/a"], "/home/Documents");
    let said = said.unwrap_err();
    assert!(said.ends_with("There is no space left"), "{said}");
    assert!(place.names("/home/Documents").is_empty(), "no half copy");
}

#[test]
fn texts_pictures_and_the_rest() {
    let place = Place::new();
    let open = |path: &str| look::open(&place.disk, Path::new(path)).unwrap().view;
    place.write("home/a", "Grüße\n");
    assert!(matches!(open("/home/a"), View::Text { text, whole: true } if text == "Grüße\n"));
    // Cut in the middle of a letter.
    let long = "x".to_owned() + &"é".repeat(100_000);
    place.write("home/long", &long);
    let View::Text { text, whole } = open("/home/long") else {
        panic!("a long text is one, too");
    };
    assert!(!whole && long.starts_with(&text) && text.len() == (128 << 10) - 1);
    fs::write(place.real("home/bytes"), vec![0xFF; 9000]).unwrap();
    assert!(matches!(open("/home/bytes"), View::Bytes(bytes) if bytes.len() == 4096));
    place.write("home/zero", "a\0b");
    assert!(matches!(open("/home/zero"), View::Bytes(_)));
    place.write("home/App.APK", "PK");
    assert!(matches!(open("/home/App.APK"), View::Package));
    fs::write(place.real("home/bad.png"), b"\x89PNG\r\n\x1A\nrubbish").unwrap();
    assert!(matches!(open("/home/bad.png"), View::Closed(why) if why.contains("damaged")));
}

#[test]
fn a_drawing_becomes_a_picture_and_comes_back() {
    let place = Place::new();
    let drawing = |width: f32| Drawing {
        width,
        height: 30.0,
        paper: [1.0, 1.0, 1.0, 1.0],
        lines: vec![DrawnLine {
            from: (5.0, 15.0),
            to: (25.0, 15.0),
            width: 6.0,
            color: [1.0, 0.0, 0.0, 1.0],
        }],
    };
    let save = |width: f32| {
        let folder = Path::new("/home/Pictures");
        let contents = Contents::Drawing(drawing(width));
        let path = look::save(&place.disk, folder, OsStr::new("Drawing.png"), contents);
        look::open(&place.disk, &path.unwrap()).unwrap()
    };
    let opened = save(40.0);
    let View::Picture { photo, size } = opened.view else {
        panic!("it is a picture");
    };
    assert_eq!((size, photo.size()), ((120, 90), (120, 90)));
    let pixel = |x: usize, y: usize| &photo.pixels()[(y * 120 + x) * 4..][..3];
    assert_eq!(pixel(45, 45), [255, 0, 0]);
    assert_eq!(pixel(45, 20), [255, 255, 255]);
    // A large one is made smaller for the screen, and keeps its shape.
    let opened = save(1200.0);
    assert_eq!(opened.path, Path::new("/home/Pictures/Drawing (2).png"));
    let View::Picture { photo, size } = opened.view else {
        panic!("it is a picture");
    };
    assert_eq!((size, photo.size()), ((3600, 90), (2047, 51)));
}

#[test]
fn saving_replaces_all_of_a_file_or_nothing() {
    let place = Place::new();
    let text = |text: &str| Contents::Text(text.to_owned());
    let folder = Path::new("/home/Documents");
    let path = look::save(&place.disk, folder, OsStr::new("Note.txt"), text("one")).unwrap();
    look::write(&place.disk, &path, text("two")).unwrap();
    assert_eq!(place.read("home/Documents/Note.txt"), "two");
    assert_eq!(
        place.names("/home/Documents"),
        ["Note.txt"],
        "no drafts stay"
    );
    let onto = look::write(&place.disk, folder, text("three"));
    assert_eq!(onto, Err(Trouble::NotAFile));
    // The folder is made again if somebody deleted it.
    place.carry(Verb::Delete, &["/home/Documents"], "").unwrap();
    look::save(&place.disk, folder, OsStr::new("Note.txt"), text("four")).unwrap();
    assert_eq!(place.read("home/Documents/Note.txt"), "four");
}

#[test]
fn a_photo_is_read_and_made_small() {
    let files: [&[u8]; 3] = [
        include_bytes!("two-colours.jpg"),
        include_bytes!("two-colours.webp"),
        include_bytes!("two-colours-exact.webp"),
    ];
    for file in files {
        let (whole, size, pixels) = crate::read_small(file.to_vec(), (8, 8)).unwrap();
        assert_eq!((whole, size), ((16, 8), (8, 4)));
        let near = |x: usize, color: [u8; 3]| {
            let p = &pixels[(size.0 as usize + x) * 4..][..4];
            let off = |i: usize| p[i].abs_diff(color[i]) < 24;
            assert!((0..3).all(off) && p[3] == 255, "{p:?} at {x}");
        };
        near(1, [0xD0, 0x40, 0x20]);
        near(6, [0x20, 0x40, 0xD0]);
        // Damage everywhere, and never more than an error.
        for at in 0..file.len() {
            for bit in [1, 0x80] {
                let mut bad = file.to_vec();
                bad[at] ^= bit;
                let _ = crate::read_small(bad, (640, 480));
            }
            let _ = crate::read_small(file[..at].to_vec(), (640, 480));
        }
    }
}

#[test]
fn what_arrives_in_pieces_is_whole_or_not_there() {
    let place = Place::new();
    let begin = || crate::Saving::begin(place.root.clone(), "a.bin", 0).unwrap();
    let names = || {
        let folder = place.root.join("home/Downloads");
        let all = std::fs::read_dir(folder).unwrap();
        let mut all: Vec<_> = all.map(|entry| entry.unwrap().file_name()).collect();
        all.sort();
        all
    };
    for path in ["/home/Downloads/a.bin", "/home/Downloads/a (2).bin"] {
        let mut saving = begin();
        saving.write(b"one ").unwrap();
        saving.write(b"two").unwrap();
        assert_eq!(saving.finish().unwrap(), Path::new(path));
        assert_eq!(
            std::fs::read(place.root.join(&path[1..])).unwrap(),
            b"one two"
        );
    }
    let mut given_up = begin();
    given_up.write(&[0; 9000]).unwrap();
    assert_eq!(names().len(), 3);
    drop(given_up);
    assert_eq!(names(), ["a (2).bin", "a.bin"]);
    for bad in ["../a", "", "a/b", ".."] {
        assert!(crate::Saving::begin(place.root.clone(), bad, 0).is_err());
    }
    assert!(crate::Saving::begin(place.root.clone(), "b", u64::MAX / 2).is_err());
}

#[test]
fn a_screenshot_can_be_the_first_file() {
    let place = Place::new();
    let save = || crate::save_picture(place.root.clone(), "a.png", (1, 1), &[1, 2, 3]);
    assert_eq!(save().unwrap(), Path::new("/home/Pictures/a.png"));
    assert_eq!(save().unwrap(), Path::new("/home/Pictures/a (2).png"));
}

#[test]
fn a_film_gets_a_name_of_its_own_among_the_videos() {
    let place = Place::new();
    let begin = |name: &str| FilmFile::begin(place.root.clone(), name);
    let (first, mut out) = begin("Recording 1 January 15.20.mp4").unwrap();
    out.write_all(b"first").unwrap();
    let (second, _) = begin("Recording 1 January 15.20.mp4").unwrap();
    assert_eq!(
        first.path(),
        Path::new("/home/Videos/Recording 1 January 15.20.mp4")
    );
    assert_ne!(first.path(), second.path());
    assert_eq!(place.names("/home/Videos").len(), 2);
    assert_eq!(place.read(first.path().to_str().unwrap()), "first");
    // One without a picture goes again, and only that one.
    second.remove();
    assert_eq!(
        place.names("/home/Videos"),
        ["Recording 1 January 15.20.mp4"]
    );
    for name in ["../outside/precious", "/outside/precious", "..", ""] {
        assert!(begin(name).is_err(), "{name}");
    }
    place.check();
}

#[test]
fn a_film_does_not_follow_a_link_out_of_home() {
    let place = Place::new();
    symlink(place.root.join("outside"), place.real("/home/Videos")).unwrap();
    assert!(FilmFile::begin(place.root.clone(), "Film.mp4").is_err());
    place.check();
}
