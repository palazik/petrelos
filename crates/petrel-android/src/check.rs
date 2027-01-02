// SPDX-License-Identifier: GPL-3.0-or-later
//! `petrel-android-check EMPTY_FOLDER [APK]` locks itself in as it does with Android apps, and says
//! what it can still do. That should be nothing. It makes the folder if there is none. With an app it
//! runs that one before, and says what is on its screen and how long it took.

use std::path::{Path, PathBuf};
use std::process::exit;
use std::time::{Duration, Instant};

use petrel_android::Android;
use petrel_shell::{AndroidCommand, AndroidDraw, AndroidLooks, AndroidNews};

fn main() {
    petrel_android::run_if_asked();
    let mut words = std::env::args_os().skip(1).map(PathBuf::from);
    let Some(empty) = words.next() else {
        eprintln!("petrel-android-check EMPTY_FOLDER [APK]");
        exit(2);
    };
    let _ = std::fs::create_dir(&empty);
    // First the app: once this process is locked, it cannot start another one.
    if let Some(apk) = words.next()
        && let Err(why) = run(empty.clone(), &apk)
    {
        println!("the app does not run: {why}");
        exit(1);
    }
    match petrel_android::try_to_escape(&empty) {
        Ok(escapes) if escapes.is_empty() => println!("locked: nothing works"),
        Ok(escapes) => {
            println!("NOT LOCKED: it {}", escapes.join(", "));
            exit(1);
        }
        Err(why) => {
            println!("it cannot be locked: {why}");
            exit(1);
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
