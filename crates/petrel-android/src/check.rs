// SPDX-License-Identifier: GPL-3.0-or-later
//! `petrel-android-check EMPTY_FOLDER [APK]` locks itself in as it does with Android apps, and says
//! what it can still do. That should be nothing. It makes the folder if there is none. With an app it
//! runs that one before, and says what is on its screen and how long it took.

use std::path::{Path, PathBuf};
use std::process::{Command, exit};
use std::time::{Duration, Instant};

use petrel_android::Android;
use petrel_shell::{AndroidCommand, AndroidDraw, AndroidLooks, AndroidNews};

/// How this program asks itself to lock itself in, for an app with libraries or for one without.
const WAYS: [&str; 2] = ["--plain", "--libraries"];

fn main() {
    petrel_android::run_if_asked();
    let words: Vec<PathBuf> = std::env::args_os().skip(1).map(PathBuf::from).collect();
    let way = WAYS
        .iter()
        .position(|way| words.first().is_some_and(|word| word == Path::new(way)));
    if let (Some(way), Some(empty)) = (way, words.get(1)) {
        exit(escape(empty, way == 1));
    }
    let Some(empty) = words.first() else {
        eprintln!("petrel-android-check EMPTY_FOLDER [APK]");
        exit(2);
    };
    let _ = std::fs::create_dir(empty);
    if let Some(apk) = words.get(1)
        && let Err(why) = run(empty.clone(), apk)
    {
        println!("the app does not run: {why}");
        exit(1);
    }
    // Once a process is locked, it cannot do anything else, so each way has one of its own.
    let program = std::env::current_exe().unwrap_or_default();
    for way in WAYS {
        let status = Command::new(&program).arg(way).arg(empty).status();
        if !status.is_ok_and(|status| status.success()) {
            exit(1);
        }
    }
}

fn escape(empty: &Path, libraries: bool) -> i32 {
    let with = if libraries { " with libraries" } else { "" };
    match petrel_android::try_to_escape(empty, libraries) {
        Ok(escapes) if escapes.is_empty() => {
            println!("locked{with}: nothing works");
            0
        }
        Ok(escapes) => {
            println!("NOT LOCKED{with}: it {}", escapes.join(", "));
            1
        }
        Err(why) => {
            println!("it cannot be locked{with}: {why}");
            1
        }
    }
}

fn run(empty: PathBuf, apk: &Path) -> Result<(), String> {
    let program = std::env::current_exe().map_err(|error| error.to_string())?;
    let folder = apk.parent().ok_or("no folder")?.to_owned();
    let name = apk.file_name().ok_or("no file")?;
    let start = Instant::now();
    let mut android = Android::new(folder, empty, program, || {});
    let mut commands = vec![AndroidCommand::Start {
        slot: 0,
        path: Path::new("/").join(name),
        looks: AndroidLooks::default(),
        online: false,
    }];
    while start.elapsed() < Duration::from_secs(60) {
        for news in android.pass(std::mem::take(&mut commands)) {
            match news {
                AndroidNews::Frame { frame, .. } => {
                    let texts = frame.draws.iter().filter_map(|draw| match draw {
                        AndroidDraw::Text { text, .. } => Some(text.as_str()),
                        _ => None,
                    });
                    let texts = texts.collect::<Vec<_>>().join(" | ");
                    println!("after {:?}: {texts}", start.elapsed());
                    return Ok(());
                }
                AndroidNews::Over { why, .. } => return Err(format!("{why:?}")),
                _ => {}
            }
        }
        std::thread::sleep(Duration::from_millis(2));
    }
    Err("nothing came".into())
}
