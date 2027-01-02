// SPDX-License-Identifier: GPL-3.0-or-later
//! Android apps under fingers. The apps are only made up here: `petrel-android` runs real ones.

use std::sync::Arc;

use petrel_render::Stamp;

use crate::android::{
    AndroidCommand, AndroidDraw, AndroidFile, AndroidFrame, AndroidInfo, AndroidNews, GUESTS,
};
use crate::apps::{APPS, FILES};
use crate::tests::Phone;
use crate::{HEIGHT, Phase, Shell, WIDTH, keyboard, rgb};

const FIRST: usize = APPS.len();
const BACK: (f32, f32) = (34.0, 70.0);

/// An app that counts taps, writes what is typed, and stops when it reads "x".
pub(crate) struct Runner {
    pub log: Vec<AndroidCommand>,
    /// For each place on the home screen: whether it runs, taps, and text.
    runs: [Option<(usize, String)>; GUESTS],
    news: Vec<AndroidNews>,
    icon: Arc<Stamp>,
}

impl Runner {
    pub fn new() -> Self {
        Self {
            log: Vec::new(),
            runs: Default::default(),
            news: Vec::new(),
            icon: Arc::new(Stamp::new((8, 8), vec![200; 256]).unwrap()),
        }
    }

    fn picture(&self, slot: usize) -> Option<AndroidNews> {
        let (taps, text) = self.runs[slot].as_ref()?;
        let mut draws = vec![
            // Clips that nobody closes must not reach what the shell draws after it.
            AndroidDraw::Clip {
                x: 0.0,
                y: 0.0,
                w: 90.0,
                h: 900.0,
            },
            AndroidDraw::Pop,
            AndroidDraw::Pop,
        ];
        draws.push(AndroidDraw::Text {
            x: 20.0,
            baseline: 60.0,
            size: 20.0,
            bold: true,
            spacing: 0.0,
            color: rgb(0, 1.0),
            text: format!("{taps} {text}"),
        });
        draws.push(AndroidDraw::Outline {
            x: 20.0,
            y: 100.0,
            w: 100.0,
            h: 50.0,
            radius: 10.0,
            width: 2.0,
            color: rgb(0, 1.0),
        });
        draws.push(AndroidDraw::Picture {
            x: 20.0,
            y: 200.0,
            w: 100.0,
            h: 50.0,
            alpha: 1.0,
            picture: Arc::clone(&self.icon),
        });
        draws.push(AndroidDraw::Clip {
            x: 0.0,
            y: 0.0,
            w: 1.0,
            h: 1.0,
        });
        let types = *taps > 1;
        let frame = Arc::new(AndroidFrame {
            draws,
            types,
            turned: false,
        });
        Some(AndroidNews::Frame { slot, frame })
    }

    pub fn exchange(&mut self, shell: &mut Shell) -> bool {
        for command in shell.android_commands() {
            let mut changed = None;
            match &command {
                AndroidCommand::Look(path) => {
                    let info = AndroidInfo {
                        package: "org.example.taps".to_owned(),
                        name: "Taps".to_owned(),
                        version: "1.0".to_owned(),
                        icon: Some(Arc::clone(&self.icon)),
                        whole: None,
                        wants: vec!["internet".to_owned()],
                        opens: vec!["text/*".to_owned()],
                        takes: Vec::new(),
                    };
                    self.news.push(AndroidNews::Looked {
                        path: path.clone(),
                        info: Ok(info),
                    });
                }
                AndroidCommand::Start { slot, .. } => {
                    self.runs[*slot] = Some((0, String::new()));
                    changed = Some(*slot);
                }
                AndroidCommand::Touch { slot, phase, .. } => {
                    if let Some(run) = &mut self.runs[*slot]
                        && *phase == Phase::Up
                    {
                        run.0 += 1;
                        changed = Some(*slot);
                    }
                }
                AndroidCommand::Type { slot, text } if text == "x" => {
                    self.runs[*slot] = None;
                    let why = Some("It did something wrong.".to_owned());
                    self.news.push(AndroidNews::Over { slot: *slot, why });
                }
                AndroidCommand::Type { slot, text } => {
                    if let Some(run) = &mut self.runs[*slot] {
                        run.1.push_str(text);
                        changed = Some(*slot);
                    }
                }
                AndroidCommand::Back(slot) => {
                    self.runs[*slot] = None;
                    let slot = *slot;
                    self.news.push(AndroidNews::Over { slot, why: None });
                }
                AndroidCommand::Install { package, .. } => {
                    let copy = format!("/apps/{package}.apk").into();
                    self.news.push(AndroidNews::Installed(Ok(copy)));
                }
                AndroidCommand::Uninstall { slot, .. } => self.runs[*slot] = None,
                AndroidCommand::Stop(slot) => self.runs[*slot] = None,
                AndroidCommand::Delete(_)
                | AndroidCommand::Show { .. }
                | AndroidCommand::OpenNotice { .. }
                | AndroidCommand::Clip { .. }
                | AndroidCommand::Give { .. }
                | AndroidCommand::Online { .. }
                | AndroidCommand::Open { .. } => {}
            }
            self.news
                .extend(changed.and_then(|slot| self.picture(slot)));
            self.log.push(command);
        }
        shell.set_android(std::mem::take(&mut self.news))
    }
}

/// Puts an app on the home screen.
pub(crate) fn invite(phone: &mut Phone, name: &str) {
    phone.android.get_or_insert_with(Runner::new);
    let info = AndroidInfo {
        package: name.to_owned(),
        name: name.to_owned(),
        ..AndroidInfo::default()
    };
    let android = &mut phone.shell.system.android;
    android.install("/home/Taps.apk".into(), info);
    phone.rest();
    assert!(phone.shell.system.android.find(name).is_some());
    log(phone);
}

/// A phone with the app on the home screen, open.
fn visited() -> Phone {
    let mut phone = Phone::new("home");
    invite(&mut phone, "Taps");
    phone.rest();
    // That it is installed is in the way otherwise.
    phone.shell.notices.forget();
    phone.open(FIRST);
    phone.rest();
    phone
}

fn log(phone: &mut Phone) -> Vec<AndroidCommand> {
    std::mem::take(&mut phone.android.as_mut().unwrap().log)
}

#[test]
fn an_app_opens_counts_and_rests_out_of_sight() {
    let mut phone = visited();
    assert_eq!(phone.showing(), "Android");
    assert!(matches!(
        log(&mut phone)[..],
        [
            AndroidCommand::Start { slot: 0, .. },
            AndroidCommand::Show { seen: true, .. }
        ]
    ));
    phone.tap((200.0, 300.0));
    phone.rest();
    assert_eq!(phone.shell.stage.text(FIRST), "1 ");
    let touch = log(&mut phone);
    let AndroidCommand::Touch { phase, x, y, .. } = touch[0] else {
        panic!("{touch:?}");
    };
    assert_eq!(phase, Phase::Down);
    assert!((x - 200.0).abs() + (y - 208.0).abs() < 0.01, "{x} {y}");

    phone.close();
    phone.rest();
    assert_eq!(phone.showing(), "home");
    let clip = false;
    let show = |seen| AndroidCommand::Show {
        slot: 0,
        seen,
        clip,
    };
    assert_eq!(log(&mut phone).last(), Some(&show(false)));
    phone.open(FIRST);
    phone.rest();
    assert_eq!(log(&mut phone), [show(true)], "it still runs");
    assert_eq!(phone.shell.stage.text(FIRST), "1 ");
    phone.shell.fall_asleep();
    phone.rest();
    assert_eq!(log(&mut phone), [show(false)], "the screen goes dark");
    phone.shell.rise();
    phone.rest();
    assert_eq!(log(&mut phone), [show(true)]);
    phone.shell.lock();
    assert_eq!(phone.shell.android_commands(), [show(false)]);
}

#[test]
fn typing_reaches_it_and_a_broken_app_starts_again() {
    let mut phone = visited();
    phone.tap((200.0, 300.0));
    phone.tap((200.0, 300.0));
    phone.rest();
    let board = HEIGHT - keyboard::TALL;
    assert!(phone.shell.memory.focus.is_some(), "the keyboard is up");
    // Somewhere on its second row are letters.
    phone.tap((WIDTH / 2.0, board + 90.0));
    phone.rest();
    let text = phone.shell.stage.text(FIRST);
    assert!(text.starts_with("2 ") && text.len() == 3, "{text:?}");

    phone.shell.write(crate::Key::Char('x'));
    phone.frames(2);
    phone.rest();
    assert_eq!(phone.showing(), "Android");
    assert_eq!(
        phone.shell.stage.text(FIRST),
        "2 y".replace('y', &text[2..])
    );
    log(&mut phone);
    // The button is the only thing there, so it is found from top to bottom.
    for y in (260..500).step_by(20) {
        phone.tap((WIDTH / 2.0, y as f32));
    }
    phone.rest();
    let starts = |command: &AndroidCommand| matches!(command, AndroidCommand::Start { .. });
    assert!(log(&mut phone).iter().any(starts));
}

#[test]
fn it_talks_to_the_phone() {
    let mut phone = visited();
    log(&mut phone);
    let tell = |phone: &mut Phone, news| {
        phone.android.as_mut().unwrap().news.push(news);
        phone.frames(2);
        phone.rest();
    };
    let notice = |title: &str| AndroidNews::Notice {
        slot: 0,
        key: "1".to_owned(),
        title: title.to_owned(),
        text: "It is me".to_owned(),
        quiet: false,
    };
    let text = "secret".to_owned();
    tell(&mut phone, AndroidNews::Copies { slot: 0, text });
    assert_eq!(phone.shell.memory.marking.clip, "secret");
    tell(&mut phone, AndroidNews::Pastes { slot: 0 });
    let text = Some("secret".to_owned());
    assert_eq!(log(&mut phone), [AndroidCommand::Clip { slot: 0, text }]);
    // Whoever looks at the app needs no banner.
    tell(&mut phone, notice("Hello"));
    assert_eq!(phone.shell.notices.titles(), ["Taps: Hello"]);
    assert_eq!(phone.shell.notices.banner(), None);

    phone.close();
    phone.rest();
    log(&mut phone);
    let url = "https://petrel.test/".to_owned();
    tell(&mut phone, AndroidNews::Pastes { slot: 0 });
    tell(&mut phone, AndroidNews::Browses { slot: 0, url });
    let text = "other".to_owned();
    tell(&mut phone, AndroidNews::Copies { slot: 0, text });
    assert_eq!(log(&mut phone), [], "nobody sees it");
    assert_eq!(phone.showing(), "home");
    assert_eq!(phone.shell.memory.marking.clip, "secret");
    phone.shell.notices.forget();
    let moment = AndroidNews::Withdrawn {
        slot: 0,
        key: "1".to_owned(),
    };
    tell(&mut phone, moment);
    tell(&mut phone, notice("Taps"));
    assert_eq!(phone.shell.notices.titles(), ["Taps"]);
    // The banner leads to what it is about.
    assert_eq!(phone.shell.notices.banner(), Some("Taps"));
    phone.tap((WIDTH / 2.0, 70.0));
    phone.rest();
    assert_eq!(phone.showing(), "Android");
    let open = |command: &AndroidCommand| matches!(command, AndroidCommand::OpenNotice { slot: 0, key } if key == "1");
    assert!(log(&mut phone).iter().any(open));

    phone.close();
    phone.rest();
    for n in 0..12 {
        let news = AndroidNews::Notice {
            slot: 0,
            key: n.to_string(),
            title: n.to_string(),
            text: String::new(),
            quiet: true,
        };
        tell(&mut phone, news);
    }
    let all = phone.shell.notices.titles();
    assert_eq!((all.len(), all[0], all[7]), (8, "Taps: 11", "Taps: 4"));
    // A quiet change stays where it is.
    let change = AndroidNews::Notice {
        slot: 0,
        key: "5".to_owned(),
        title: "half".to_owned(),
        text: String::new(),
        quiet: true,
    };
    assert!(!phone.shell.set_android(Vec::new()));
    assert!(phone.shell.set_android(vec![change]), "it is drawn");
    assert_eq!(phone.shell.notices.titles()[6], "Taps: half");
    phone.open(FIRST);
    phone.rest();

    phone.shell.system.android.muted[0] = true;
    phone.shell.notices.forget();
    tell(&mut phone, notice("Hello"));
    assert!(phone.shell.notices.titles().is_empty());
    for (url, showing) in [("file:///etc", "Android"), ("https://petrel.test/", "Web")] {
        let url = url.to_owned();
        tell(&mut phone, AndroidNews::Browses { slot: 0, url });
        assert_eq!(phone.showing(), showing);
    }
}

#[test]
fn a_file_is_chosen_for_it() {
    let mut phone = visited();
    phone.disk = Some(crate::filing::Disk::new());
    log(&mut phone);
    let picks = |saves: Option<&str>| AndroidNews::Picks {
        slot: 0,
        types: "text/*".to_owned(),
        saves: saves.map(str::to_owned),
    };
    let tell = |phone: &mut Phone, news| {
        phone.android.as_mut().unwrap().news.push(news);
        phone.frames(2);
        phone.rest();
    };
    let given = |phone: &mut Phone| {
        let give = |command| match command {
            AndroidCommand::Give { file, .. } => Some(file),
            _ => None,
        };
        log(phone).into_iter().filter_map(give).collect::<Vec<_>>()
    };
    let cancel = (WIDTH / 2.0, HEIGHT - 70.0);
    tell(&mut phone, picks(None));
    assert_eq!(phone.showing(), "Files");
    assert_eq!(given(&mut phone), []);
    phone.tap(cancel);
    phone.rest();
    assert_eq!(phone.showing(), "Android");
    assert_eq!(given(&mut phone), [None]);

    // Whoever comes back by another way has chosen nothing either.
    tell(&mut phone, picks(None));
    phone.close();
    phone.rest();
    assert_eq!(given(&mut phone), []);
    phone.open(FIRST);
    phone.rest();
    assert_eq!(given(&mut phone), [None]);
    assert!(phone.shell.system.android.picking.is_none());

    // Downloads, and the only file in it, which is no text.
    tell(&mut phone, picks(None));
    for at in [(200.0, 348.0), (200.0, 208.0)] {
        phone.tap(at);
        phone.frames(4);
        phone.rest();
    }
    assert_eq!(phone.showing(), "Files");
    let any = AndroidNews::Picks {
        slot: 0,
        types: "*/*".to_owned(),
        saves: None,
    };
    phone.tap(cancel);
    phone.rest();
    given(&mut phone);
    tell(&mut phone, any);
    for at in [(200.0, 348.0), (200.0, 208.0)] {
        phone.tap(at);
        phone.frames(4);
        phone.rest();
    }
    assert_eq!(phone.showing(), "Android");
    let all = given(&mut phone);
    let [Some(AndroidFile::There { path, writes: true })] = &all[..] else {
        panic!("{all:?}");
    };
    assert!(path.starts_with("/home/Downloads"), "{path:?}");

    tell(&mut phone, picks(Some("../a/b.txt")));
    phone.tap((WIDTH * 0.75, HEIGHT - 70.0));
    phone.rest();
    assert_eq!(phone.showing(), "Android");
    let file = AndroidFile::New {
        folder: "/home".into(),
        name: "a b.txt".to_owned(),
    };
    assert_eq!(given(&mut phone), [Some(file)]);

    // Behind the user's back nothing opens.
    phone.close();
    phone.rest();
    tell(&mut phone, picks(None));
    assert_eq!(phone.showing(), "home");
    assert_eq!(given(&mut phone), [None]);
}

#[test]
fn back_ends_it_and_a_thrown_card_stops_it() {
    let mut phone = visited();
    phone.tap(BACK);
    phone.frames(4);
    phone.rest();
    assert_eq!(phone.showing(), "home");
    log(&mut phone);
    phone.open(FIRST);
    phone.rest();
    assert!(matches!(
        log(&mut phone)[..],
        [AndroidCommand::Start { .. }, AndroidCommand::Show { .. }]
    ));
    phone.swipe((200.0, HEIGHT - 8.0), (200.0, HEIGHT - 280.0), 0.5);
    phone.rest();
    if phone.showing() != "recents" {
        phone.shell.stage.cards();
        phone.rest();
    }
    phone.swipe((200.0, 450.0), (200.0, 60.0), 0.08);
    phone.rest();
    assert!(log(&mut phone).contains(&AndroidCommand::Stop(0)));
}

#[test]
fn a_file_is_opened_with_it() {
    let mut phone = Phone::new("home");
    phone.disk = Some(crate::filing::Disk::new());
    invite(&mut phone, "Texts");
    let guest = phone.shell.system.android.all[0].as_mut().unwrap();
    guest.info.opens = vec!["text/*".to_owned()];
    phone.open(FILES);
    phone.rest();
    // Documents, and the first text in it.
    for at in [(200.0, 268.0), (200.0, 286.0)] {
        phone.tap(at);
        phone.frames(4);
        phone.rest();
    }
    let text = phone.shell.stage.text(FILES);
    assert!(text.starts_with("/home/Documents/"), "{text}");
    for at in [(WIDTH - 36.0, 109.0), (200.0, 217.0)] {
        assert_eq!(phone.showing(), "Files");
        log(&mut phone);
        phone.tap(at);
        phone.frames(4);
        phone.rest();
    }
    assert_eq!(phone.showing(), "Android");
    let log = log(&mut phone);
    let [
        AndroidCommand::Open { slot: 0, path, .. },
        AndroidCommand::Start { .. },
        ..,
    ] = &log[..]
    else {
        panic!("{log:?}");
    };
    assert!(path.starts_with("/home/Documents"), "{path:?}");
}

#[test]
fn files_installs_opens_and_uninstalls_it() {
    let mut phone = Phone::new("home");
    phone.disk = Some(crate::filing::Disk::new());
    phone.android = Some(Runner::new());
    phone.open(FILES);
    phone.rest();
    // Downloads, and the only file in it.
    for at in [(200.0, 348.0), (200.0, 208.0)] {
        phone.tap(at);
        phone.frames(4);
        phone.rest();
    }
    assert!(
        phone.shell.system.guest(0).is_none(),
        "looking is not installing"
    );
    let button = (WIDTH / 2.0, 287.0);
    phone.tap(button);
    phone.rest();
    assert_eq!(phone.showing(), "Files", "it does not open by itself");
    let guest = phone.shell.system.guest(0).expect("it is installed");
    assert_eq!(guest.path.to_str(), Some("/apps/org.example.taps.apk"));
    phone.tap(button);
    phone.rest();
    assert_eq!(phone.showing(), "Android");
    phone.close();
    phone.rest();
    phone.open(FILES);
    phone.rest();
    let uninstall = (WIDTH / 2.0, 540.0);
    phone.tap(uninstall);
    phone.rest();
    assert!(
        phone.shell.system.guest(0).is_some(),
        "one tap is not enough"
    );
    phone.tap(uninstall);
    phone.rest();
    assert!(phone.shell.system.guest(0).is_none());
    let went =
        |command: &AndroidCommand| matches!(command, AndroidCommand::Uninstall { slot: 0, .. });
    assert!(log(&mut phone).iter().any(went));
    phone.close();
    phone.rest();
    phone.open(FIRST);
    phone.rest();
    assert_eq!(phone.showing(), "home", "nothing is left in its place");
}

#[test]
fn an_icon_that_is_held_shows_what_the_app_is() {
    let mut phone = Phone::new("home");
    let mut disk = crate::filing::Disk::new();
    disk.install("/apps/Taps.apk");
    phone.disk = Some(disk);
    invite(&mut phone, "Taps");
    phone.rest();
    let (x, y) = phone.shell.stage.icon(FIRST);
    phone.shell.touch(0, Phase::Down, x, y, phone.now);
    phone.frames(90);
    phone.shell.touch(0, Phase::Up, x, y, phone.now);
    phone.rest();
    assert_eq!(phone.showing(), "Files");
    assert!(log(&mut phone).contains(&AndroidCommand::Look("/apps/Taps.apk".into())));
}

#[test]
fn an_app_stays_in_its_folder_until_it_is_uninstalled() {
    let mut phone = Phone::new("home");
    invite(&mut phone, "Taps");
    phone.rest();
    let folder = vec![(7, "Both".to_owned(), vec![0, 5, FIRST])];
    phone.shell.stage.restore_folders(folder);
    phone.rest();
    let apps = |phone: &Phone| -> Vec<Vec<usize>> {
        let all = phone.shell.stage.folders();
        all.map(|folder| folder.2.to_vec()).collect()
    };
    // In the next interface, its file is looked at first. Nobody answers here for a while.
    let mut next = Phone::new("home");
    next.shell.restore(&phone.shell.keep());
    let waits = next.shell.android_commands();
    assert!(matches!(waits[..], [AndroidCommand::Look(_)]), "{waits:?}");
    next.frames(200);
    assert_eq!(apps(&next), [[0, 5, FIRST]]);
    assert_eq!(next.shell.keep(), phone.shell.keep());
    // Uninstalled, it leaves, and another one in its slot has a place of its own.
    phone.shell.system.android.uninstall(0);
    phone.rest();
    assert_eq!(apps(&phone), [[0, 5]]);
    invite(&mut phone, "Other");
    phone.rest();
    assert_eq!(apps(&phone), [[0, 5]]);
    let (own, folder) = (phone.shell.stage.icon(FIRST), phone.shell.stage.icon(0));
    assert!((own.0 - folder.0).hypot(own.1 - folder.1) > 60.0);
}
