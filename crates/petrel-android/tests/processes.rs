// SPDX-License-Identifier: GPL-3.0-or-later
//! Real processes, with the small apps that `petrel-dex` has for its own tests.

use std::path::{Path, PathBuf};
use std::process::Command;
use std::sync::Arc;
use std::sync::atomic::{AtomicBool, Ordering};
use std::time::{Duration, Instant};

use petrel_android::{Android, Lines, NetAsk, NetFailure, NetNews, Tell};
use petrel_shell::{
    AndroidCommand, AndroidDraw, AndroidFile, AndroidLooks, AndroidNews, Phase, Shell,
};

const PROGRAM: &str = env!("CARGO_BIN_EXE_petrel-android-check");
/// Where the button of `Counter.apk` is, a little lower and left.
const BUTTON: (f32, f32) = (160.0, 107.0);

struct Place(PathBuf);

impl Place {
    fn new(name: &str) -> Self {
        let name = format!("petrel-android-{name}-{}", std::process::id());
        let place = std::env::temp_dir().join(name);
        std::fs::create_dir_all(place.join("empty")).unwrap();
        std::fs::create_dir_all(place.join("root/home")).unwrap();
        Self(place)
    }

    fn put(&self, name: &str) {
        let apps = Path::new(env!("CARGO_MANIFEST_DIR")).join("../petrel-dex/tests/apps");
        std::fs::copy(apps.join(name), self.0.join("root/home").join(name)).unwrap();
    }

    fn android(&self) -> Android {
        let (root, empty) = (self.0.join("root"), self.0.join("empty"));
        Android::new(root, empty, PROGRAM.into(), || {})
    }
}

impl Drop for Place {
    fn drop(&mut self) {
        let _ = std::fs::remove_dir_all(&self.0);
    }
}

/// Waits for news that fit.
fn wait<T>(android: &mut Android, mut fits: impl FnMut(AndroidNews) -> Option<T>) -> T {
    let end = Instant::now() + Duration::from_secs(20);
    while Instant::now() < end {
        for news in android.pass(Vec::new()) {
            if let Some(found) = fits(news) {
                return found;
            }
        }
        std::thread::sleep(Duration::from_millis(2));
    }
    panic!("nothing came");
}

/// Waits until a text that fits is on the screen, and returns where it is.
fn text(android: &mut Android, wanted: &str) -> (f32, f32) {
    let mut last = String::new();
    let end = Instant::now() + Duration::from_secs(20);
    while Instant::now() < end {
        for news in android.pass(Vec::new()) {
            match news {
                AndroidNews::Frame { frame, .. } => {
                    last.clear();
                    for draw in &frame.draws {
                        if let AndroidDraw::Text {
                            x, baseline, text, ..
                        } = draw
                        {
                            if text.contains(wanted) {
                                return (*x, *baseline);
                            }
                            last += text;
                            last += "|";
                        }
                    }
                }
                AndroidNews::Over { why, .. } => panic!("it is over: {why:?}"),
                _ => {}
            }
        }
        std::thread::sleep(Duration::from_millis(2));
    }
    panic!("there is no {wanted:?} in {last:?}");
}

fn start(name: &str) -> Vec<AndroidCommand> {
    vec![AndroidCommand::Start {
        slot: 2,
        path: format!("/home/{name}").into(),
        looks: AndroidLooks::default(),
        online: false,
    }]
}

fn tap((x, y): (f32, f32)) -> Vec<AndroidCommand> {
    let touch = |phase| AndroidCommand::Touch {
        slot: 2,
        phase,
        x: x + 2.0,
        y: y - 4.0,
    };
    vec![touch(Phase::Down), touch(Phase::Up)]
}

#[test]
fn a_locked_process_can_do_nothing() {
    let place = Place::new("locked");
    let output = Command::new(PROGRAM)
        .arg(place.0.join("empty"))
        .output()
        .unwrap();
    let words = String::from_utf8_lossy(&output.stdout);
    assert_eq!(
        words.trim(),
        "locked: nothing works\nlocked with libraries: nothing works"
    );
    // A folder with something in it is not empty.
    let output = Command::new(PROGRAM).arg(&place.0).output().unwrap();
    assert!(!output.status.success());
}

#[test]
fn an_app_runs_saves_and_goes_on() {
    let place = Place::new("counter");
    place.put("Counter.apk");
    let mut android = place.android();
    android.pass(vec![AndroidCommand::Look("/home/Counter.apk".into())]);
    let info = wait(&mut android, |news| match news {
        AndroidNews::Looked { info, .. } => Some(info.unwrap()),
        _ => None,
    });
    assert!(!info.name.is_empty() && !info.package.is_empty());
    // Its icon is drawn by its own process, and covers the tile.
    assert!(info.icon.is_some());
    let blue = [0x20, 0x40, 0x60, 0xff].map(|value: u8| f32::from(value) / 255.0);
    let whole = info.whole.expect("the icon covers the tile");
    for (is, expected) in whole.iter().zip(blue) {
        assert!((is - expected).abs() < 0.01, "{whole:?}");
    }

    android.pass(start("Counter.apk"));
    text(&mut android, "Count 0");
    let button = BUTTON;
    android.pass(tap(button));
    text(&mut android, "Count 1");
    android.pass(tap(button));
    text(&mut android, "Count 2");
    // Its card is thrown away, and it is opened again at once.
    for count in 3..8 {
        android.pass(tap(button));
        android.pass(vec![AndroidCommand::Stop(2)]);
        android.pass(start("Counter.apk"));
        text(&mut android, &format!("Count {count}"));
    }
}

#[test]
fn an_app_that_is_left_before_it_has_started_starts() {
    let place = Place::new("left");
    place.put("Counter.apk");
    let mut android = place.android();
    let show = |seen| AndroidCommand::Show {
        slot: 2,
        seen,
        clip: false,
    };
    android.pass(start("Counter.apk"));
    android.pass(vec![show(false)]);
    text(&mut android, "Count 0");
    android.pass(vec![show(true)]);
    let button = BUTTON;
    android.pass(tap(button));
    text(&mut android, "Count 1");
    // And one that is closed before it has started does no harm.
    android.pass(start("Counter.apk"));
    android.pass(vec![AndroidCommand::Stop(2)]);
    android.pass(start("Counter.apk"));
    text(&mut android, "Count 1");
}

#[test]
fn an_installed_app_does_not_need_its_file_and_leaves_nothing() {
    let place = Place::new("install");
    place.put("Counter.apk");
    let mut android = place.android();
    let installed = |android: &mut Android, path: &str, package: &str| {
        android.pass(vec![AndroidCommand::Install {
            slot: 2,
            path: path.into(),
            package: package.to_owned(),
        }]);
        wait(android, |news| match news {
            AndroidNews::Installed(result) => Some(result),
            _ => None,
        })
    };
    android.pass(vec![AndroidCommand::Look("/home/Counter.apk".into())]);
    let package = wait(&mut android, |news| match news {
        AndroidNews::Looked { info, .. } => Some(info.unwrap().package),
        _ => None,
    });
    let copy = installed(&mut android, "/home/Counter.apk", &package).unwrap();
    std::fs::remove_file(place.0.join("root/home/Counter.apk")).unwrap();
    let start = || {
        vec![AndroidCommand::Start {
            slot: 2,
            path: copy.clone(),
            looks: AndroidLooks::default(),
            online: false,
        }]
    };
    android.pass(start());
    text(&mut android, "Count 0");
    let button = BUTTON;
    android.pass(tap(button));
    text(&mut android, "Count 1");
    // A file that is gone does not harm the copy.
    assert!(installed(&mut android, "/home/Counter.apk", &package).is_err());
    let apps = place.0.join("root/apps");
    assert_eq!(apps.read_dir().unwrap().count(), 1);

    // It is closed, and has not saved everything yet when it is uninstalled.
    android.pass(tap(button));
    android.pass(vec![AndroidCommand::Stop(2)]);
    android.pass(vec![AndroidCommand::Uninstall {
        slot: 2,
        package: package.clone(),
    }]);
    assert_eq!(apps.read_dir().unwrap().count(), 0);
    place.put("Counter.apk");
    assert_eq!(
        installed(&mut android, "/home/Counter.apk", &package).unwrap(),
        copy
    );
    android.pass(start());
    text(&mut android, "Count 0");
    // No name leads out of the folder.
    for name in ["", "../home/evil", ".hidden", "a/b", "a b"] {
        assert!(
            installed(&mut android, "/home/Counter.apk", name).is_err(),
            "{name:?}"
        );
    }
}

#[test]
fn what_is_no_app_says_so_and_no_way_leads_out() {
    let place = Place::new("broken");
    std::fs::write(place.0.join("root/home/Broken.apk"), b"PK\x03\x04 nothing").unwrap();
    std::fs::write(place.0.join("secret.apk"), b"secret").unwrap();
    std::os::unix::fs::symlink("../../secret.apk", place.0.join("root/home/Link.apk")).unwrap();
    let mut android = place.android();
    for path in [
        "/home/Broken.apk",
        "/home/None.apk",
        "/home/Link.apk",
        "/home",
    ] {
        android.pass(vec![AndroidCommand::Look(path.into())]);
        let why = wait(&mut android, |news| match news {
            AndroidNews::Looked { info, .. } => Some(info.unwrap_err()),
            _ => None,
        });
        assert!(why.len() > 5, "{path}: {why}");
        assert_eq!(
            why.contains("cannot be read"),
            path != "/home/Broken.apk",
            "{why}"
        );
    }
    let start = AndroidCommand::Start {
        slot: 0,
        path: "/home/Broken.apk".into(),
        looks: AndroidLooks {
            dark: true,
            ..AndroidLooks::default()
        },
        online: false,
    };
    android.pass(vec![start]);
    let why = wait(&mut android, |news| match news {
        AndroidNews::Over { slot: 0, why } => Some(why),
        _ => None,
    });
    assert!(why.is_some());
}

#[test]
fn the_shell_opens_an_app_and_gets_its_picture() {
    let place = Place::new("shell");
    place.put("Stopwatch.apk");
    let mut android = place.android();
    let mut shell = Shell::new();
    assert!(android.exchange(&mut shell), "it can run apps now");
    assert!(!android.exchange(&mut shell));
}

/// Everybody is found, and nobody lets anybody in.
struct Refuses(Tell, Arc<AtomicBool>);

impl Lines for Refuses {
    fn ask(&mut self, ask: NetAsk) {
        match ask {
            NetAsk::Find { line, .. } => (self.0)(NetNews::Found {
                line,
                addresses: vec!["192.0.2.1".to_owned()],
            }),
            NetAsk::Open { line, .. } => (self.0)(NetNews::Failed {
                line,
                why: NetFailure::Refused,
                text: "refused".to_owned(),
            }),
            _ => {}
        }
    }
}

impl Drop for Refuses {
    fn drop(&mut self) {
        self.1.store(true, Ordering::Relaxed);
    }
}

#[test]
fn an_app_reaches_what_the_user_lets_it_reach() {
    let place = Place::new("net");
    place.put("Fetch.apk");
    let mut android = place.android();
    let closed = Arc::new(AtomicBool::new(false));
    let tells = Arc::clone(&closed);
    android.set_net(Arc::new(move |tell| {
        Box::new(Refuses(tell, Arc::clone(&tells)))
    }));
    let mut commands = start("Fetch.apk");
    if let AndroidCommand::Start { online, .. } = &mut commands[0] {
        *online = true;
    }
    android.pass(commands);
    let button = text(&mut android, "Refused");
    android.pass(tap(button));
    text(&mut android, "ConnectException");
    assert!(!closed.load(Ordering::Relaxed));
    let off = AndroidCommand::Online { slot: 2, on: false };
    android.pass(vec![off]);
    assert!(closed.load(Ordering::Relaxed));
    android.pass(tap(button));
    text(&mut android, "UnknownHostException");
}

#[test]
fn a_service_goes_on_while_nobody_sees_it() {
    let place = Place::new("talks");
    place.put("Talks.apk");
    let mut android = place.android();
    android.pass(start("Talks.apk"));
    let button = text(&mut android, "Serve");
    android.pass(tap(button));
    let beat = |wanted: &'static str| {
        move |news| match news {
            AndroidNews::Notice { key, text, .. } if text == wanted => Some(key),
            _ => None,
        }
    };
    wait(&mut android, beat("0"));
    android.pass(vec![AndroidCommand::Show {
        slot: 2,
        seen: false,
        clip: false,
    }]);
    // The last beat and the end of it come together.
    let mut beats = Vec::new();
    wait(&mut android, |news| {
        match news {
            AndroidNews::Notice { text, .. } => beats.push(text),
            AndroidNews::Withdrawn { .. } => return Some(()),
            AndroidNews::Frame { .. } => panic!("nobody sees it"),
            _ => {}
        }
        None
    });
    assert_eq!(beats, ["1", "2", "3"]);
}

#[test]
fn it_reads_and_writes_only_what_was_chosen() {
    let place = Place::new("chosen");
    place.put("Talks.apk");
    let home = place.0.join("root/home");
    std::fs::write(home.join("a.txt"), "old").unwrap();
    let mut android = place.android();
    android.pass(start("Talks.apk"));
    let open = text(&mut android, "Open");
    // The buttons stand below each other.
    let create = (open.0, open.1 + 48.0);
    let choose = |android: &mut Android, at: (f32, f32), file: AndroidFile| {
        android.pass(tap(at));
        wait(android, |news| {
            matches!(news, AndroidNews::Picks { .. }).then_some(())
        });
        android.pass(vec![AndroidCommand::Give {
            slot: 2,
            package: "test".to_owned(),
            file: Some(file),
        }]);
    };
    let old = |writes| AndroidFile::There {
        path: "/home/a.txt".into(),
        writes,
    };
    let holds = |android: &mut Android, name: &str, wanted: &str| {
        let until = Instant::now() + Duration::from_secs(10);
        loop {
            let text = std::fs::read_to_string(home.join(name)).unwrap_or_default();
            if text == wanted {
                return;
            }
            assert!(Instant::now() < until, "{name}: {text:?}");
            android.pass(Vec::new());
            std::thread::sleep(Duration::from_millis(10));
        }
    };
    choose(&mut android, open, old(true));
    holds(&mut android, "a.txt", "old+ours");
    // There is one with that name, and it stays as it is.
    let new = AndroidFile::New {
        folder: "/home".into(),
        name: "a.txt".to_owned(),
    };
    choose(&mut android, create, new);
    holds(&mut android, "a (2).txt", "+ours");
    holds(&mut android, "a.txt", "old+ours");
}

#[test]
fn files_are_opened_with_apps() {
    let place = Place::new("opens");
    place.put("Talks.apk");
    let home = place.0.join("root/home");
    std::fs::write(home.join("a.txt"), "old").unwrap();
    std::fs::write(home.join("b.txt"), "second").unwrap();
    let mut android = place.android();
    let open = |name: &str, writes| AndroidCommand::Open {
        slot: 2,
        package: "test".to_owned(),
        path: format!("/home/{name}").into(),
        writes,
        kind: "text/plain".to_owned(),
        sent: false,
    };
    // One that does not run yet is started for it.
    android.pass(vec![open("a.txt", true)]);
    android.pass(start("Talks.apk"));
    text(&mut android, "a.txt text/plain: old");
    assert_eq!(
        std::fs::read_to_string(home.join("a.txt")).unwrap(),
        "old+ours"
    );
    android.pass(vec![open("b.txt", false)]);
    text(
        &mut android,
        "b.txt text/plain: second but This file can only be read",
    );
    assert_eq!(
        std::fs::read_to_string(home.join("b.txt")).unwrap(),
        "second"
    );
}
