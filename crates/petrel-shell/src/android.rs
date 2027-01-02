// SPDX-License-Identifier: GPL-3.0-or-later
//! What the shell and whoever runs Android apps say to each other. The shell never sees an app's code:
//! it sends touches and gets lists of things to draw.

use std::path::PathBuf;
use std::sync::Arc;

use petrel_render::{Color, Face, Stamp};

use crate::apps::APPS;
use crate::files::FileKind;
use crate::system::System;
use crate::{BOLD, HEIGHT, Phase, REGULAR, WIDTH};

/// How many Android apps the home screen has room for.
pub(crate) const GUESTS: usize = 24;
/// What the shell keeps of each app: the status bar, and the way back.
pub(crate) const HEAD: f32 = 92.0;
const FOOT: f32 = 30.0;
/// The part of the screen that an Android app has, in points.
pub const ANDROID_SIZE: (f32, f32) = (WIDTH, HEIGHT - HEAD - FOOT);

/// The letters of Android apps, for whoever has to know how wide they are.
pub fn android_face(bold: bool) -> Face {
    if bold { BOLD } else { REGULAR }
}

/// How the interface looks, and how many minutes its clock is ahead of UTC.
#[derive(Clone, Copy, Debug, Default, PartialEq)]
pub struct AndroidLooks {
    pub dark: bool,
    pub bold: bool,
    pub zone: i64,
}

/// What an .apk file says about itself.
#[derive(Clone, Debug, Default)]
pub struct AndroidInfo {
    pub package: String,
    pub name: String,
    pub version: String,
    pub icon: Option<Arc<Stamp>>,
    /// The colour around the icon, if it covers the whole tile and leaves the shape to us.
    pub whole: Option<Color>,
    /// The names of what it wants to be allowed.
    pub wants: Vec<String>,
    /// The types of files that it can open, and of those that it takes from others, as "text/*".
    pub opens: Vec<String>,
    pub takes: Vec<String>,
}

/// One thing to draw, in points from the top left corner of the app.
#[derive(Clone, Debug)]
pub enum AndroidDraw {
    Shape {
        x: f32,
        y: f32,
        w: f32,
        h: f32,
        radius: f32,
        color: Color,
    },
    /// A box whose edge is this soft to both sides.
    Shadow {
        x: f32,
        y: f32,
        w: f32,
        h: f32,
        radius: f32,
        soft: f32,
        color: Color,
    },
    Outline {
        x: f32,
        y: f32,
        w: f32,
        h: f32,
        radius: f32,
        width: f32,
        color: Color,
    },
    Text {
        x: f32,
        baseline: f32,
        size: f32,
        bold: bool,
        spacing: f32,
        color: Color,
        text: String,
    },
    Picture {
        x: f32,
        y: f32,
        w: f32,
        h: f32,
        alpha: f32,
        picture: Arc<Stamp>,
    },
    /// Only what is within is seen, until the `Pop` that belongs to it.
    Clip {
        x: f32,
        y: f32,
        w: f32,
        h: f32,
    },
    Pop,
    Line {
        from: (f32, f32),
        to: (f32, f32),
        width: f32,
        color: Color,
    },
}

#[derive(Clone, Debug, Default)]
pub struct AndroidFrame {
    pub draws: Vec<AndroidDraw>,
    /// A text field waits for letters.
    pub types: bool,
    /// The app is as wide as its part of the screen is high. Its top is at the right.
    pub turned: bool,
}

/// A file for an app.
#[derive(Clone, Debug, PartialEq, Eq)]
pub enum AndroidFile {
    There { path: PathBuf, writes: bool },
    New { folder: PathBuf, name: String },
}

/// What an app wants from the files.
#[derive(Clone, Debug, PartialEq, Eq)]
pub(crate) struct Picking {
    pub slot: usize,
    /// The name of the app.
    pub app: String,
    types: String,
    /// What a new file shall be called, for which it wants a place.
    pub saves: Option<String>,
}

impl Picking {
    /// Whether the app can use such a file. What nobody here knows better is up to the app.
    pub fn takes(&self, kind: FileKind) -> bool {
        let of = |start: &str| self.types.split(' ').any(|own| own.starts_with(start));
        self.saves.is_none()
            && match kind {
                FileKind::Folder | FileKind::Link { .. } | FileKind::Special => false,
                FileKind::Picture => of("image/") || of("*"),
                FileKind::Film => of("video/") || of("*"),
                FileKind::Text => of("text/") || of("application/") || of("*"),
                FileKind::Package => of("application/") || of("*"),
                FileKind::Other => !self.types.split(' ').all(|own| own.starts_with("image/")),
            }
    }
}

#[derive(Clone, Debug, PartialEq)]
pub enum AndroidCommand {
    /// Reads what an .apk file says about itself.
    Look(PathBuf),
    /// Keeps a copy of an .apk file as an app of the phone, so that the file is not needed any more.
    Install {
        slot: usize,
        path: PathBuf,
        package: String,
    },
    /// Ends an app, and removes its copy and everything it saved.
    Uninstall {
        slot: usize,
        package: String,
    },
    /// Runs one in a place on the home screen, instead of what ran there.
    Start {
        slot: usize,
        path: PathBuf,
        looks: AndroidLooks,
        /// Whether it may use the internet, and there is one.
        online: bool,
    },
    Touch {
        slot: usize,
        phase: Phase,
        x: f32,
        y: f32,
    },
    Type {
        slot: usize,
        text: String,
    },
    Delete(usize),
    Back(usize),
    /// Whether anybody sees it. If not, it rests.
    Show {
        slot: usize,
        seen: bool,
        /// Whether there is anything in the clipboard.
        clip: bool,
    },
    /// Somebody tapped one of its notifications.
    OpenNotice {
        slot: usize,
        key: String,
    },
    /// The file that was chosen for an app, or `None` if there is none.
    Give {
        slot: usize,
        package: String,
        file: Option<AndroidFile>,
    },
    /// A file that the user opens with an app, or sends to it. If the app does not run, its start comes
    /// next.
    Open {
        slot: usize,
        package: String,
        path: PathBuf,
        writes: bool,
        /// Its type, as "text/plain".
        kind: String,
        sent: bool,
    },
    /// What is in the clipboard, as an answer. `None` if it may not know.
    Clip {
        slot: usize,
        text: Option<String>,
    },
    /// The same when it has changed.
    Online {
        slot: usize,
        on: bool,
    },
    Stop(usize),
}

#[derive(Clone, Debug)]
pub enum AndroidNews {
    Looked {
        path: PathBuf,
        info: Result<AndroidInfo, String>,
    },
    /// Where the copy is that the phone keeps of an app, or why there is none.
    Installed(Result<PathBuf, String>),
    Frame {
        slot: usize,
        frame: Arc<AndroidFrame>,
    },
    /// A short message.
    Says {
        slot: usize,
        text: String,
    },
    Vibrates {
        slot: usize,
        long: bool,
    },
    /// Shows a notification, instead of an older one with this key.
    Notice {
        slot: usize,
        key: String,
        title: String,
        text: String,
        quiet: bool,
    },
    Withdrawn {
        slot: usize,
        key: String,
    },
    /// Puts a text into the clipboard, or wants to know what is in it.
    Copies {
        slot: usize,
        text: String,
    },
    Pastes {
        slot: usize,
    },
    /// Wants a file to be chosen, of one of these types. With a name it is a place for a new one.
    Picks {
        slot: usize,
        types: String,
        saves: Option<String>,
    },
    /// Opens an address of the web.
    Browses {
        slot: usize,
        url: String,
    },
    /// It is over. If it did not end by itself, this is why.
    Over {
        slot: usize,
        why: Option<String>,
    },
}

impl AndroidNews {
    fn slot(&self) -> Option<usize> {
        match self {
            Self::Looked { .. } | Self::Installed(_) => None,
            Self::Frame { slot, .. }
            | Self::Says { slot, .. }
            | Self::Vibrates { slot, .. }
            | Self::Notice { slot, .. }
            | Self::Withdrawn { slot, .. }
            | Self::Copies { slot, .. }
            | Self::Pastes { slot }
            | Self::Browses { slot, .. }
            | Self::Picks { slot, .. }
            | Self::Over { slot, .. } => Some(*slot),
        }
    }
}

/// An Android app that is installed.
#[derive(Clone, Debug)]
pub(crate) struct Guest {
    /// The copy that the phone keeps.
    pub path: PathBuf,
    pub info: AndroidInfo,
}

/// What the shell knows about Android apps.
#[derive(Default)]
pub(crate) struct Guests {
    /// Whether there is somebody who can run them.
    pub can_run: bool,
    pub all: [Option<Guest>; GUESTS],
    /// The .apk file that was looked at last.
    pub looked: Option<(PathBuf, Result<AndroidInfo, String>)>,
    /// The app that is being installed, its place, and the file it comes from.
    pub installs: Option<(usize, Guest)>,
    /// The file that could not be installed, and why.
    pub failed: Option<(PathBuf, String)>,
    /// The app that is uninstalled with one more tap.
    pub doubted: Option<usize>,
    /// The copy of an app that was uninstalled last.
    pub gone: Option<PathBuf>,
    pub commands: Vec<AndroidCommand>,
    news: Vec<AndroidNews>,
    /// The app that shall be opened, or taken from the home screen, by its place among all.
    pub opens: Option<usize>,
    pub leaves: Option<usize>,
    /// The app whose page in the files shall be shown.
    pub about: Option<usize>,
    /// The apps that the user does not let into the internet, and what each running one was told.
    pub kept_off: [bool; GUESTS],
    /// Those whose notifications the user does not want to see.
    pub muted: [bool; GUESTS],
    /// An app waits until somebody chooses a file for it.
    pub picking: Option<Picking>,
    online: [bool; GUESTS],
    /// What an earlier shell had installed: places and files.
    pub returns: Vec<(usize, PathBuf)>,
    /// The app in front has ended by itself.
    pub over: Vec<usize>,
}

impl Guests {
    /// True if the picture changes with it.
    pub fn tell(&mut self, news: Vec<AndroidNews>) -> bool {
        let new = !news.is_empty() || !self.can_run;
        self.can_run = true;
        for news in news {
            match news {
                AndroidNews::Looked { path, info } => {
                    let returns = self.returns.iter().position(|own| own.1 == path);
                    match (returns.map(|at| self.returns.remove(at)), info) {
                        (Some((slot, path)), Ok(info)) => {
                            self.all[slot].get_or_insert(Guest { path, info });
                        }
                        (Some(_), Err(_)) => {}
                        (None, info) => self.looked = Some((path, info)),
                    }
                }
                AndroidNews::Installed(result) => {
                    if let Some((slot, guest)) = self.installs.take() {
                        match result {
                            Ok(path) => self.all[slot] = Some(Guest { path, ..guest }),
                            Err(why) => self.failed = Some((guest.path, why)),
                        }
                    }
                }
                // Only the newest picture counts.
                AndroidNews::Frame { slot, .. } => {
                    let old = |news: &AndroidNews| matches!(news, AndroidNews::Frame { slot: of, .. } if *of == slot);
                    self.news.retain(|news| !old(news));
                    self.news.push(news);
                }
                _ => self.news.push(news),
            }
        }
        new
    }

    /// An app waits for a file from now on.
    pub(crate) fn ask_for_file(
        &mut self,
        slot: usize,
        app: String,
        types: String,
        saves: Option<String>,
    ) {
        if let Some(old) = self.picking.take() {
            self.give(old.slot, None);
        }
        self.picking = Some(Picking {
            slot,
            app,
            types,
            saves,
        });
    }

    /// Gives an app the file that it waits for, or tells it that there is none.
    pub(crate) fn give(&mut self, slot: usize, file: Option<AndroidFile>) {
        self.picking.take_if(|picking| picking.slot == slot);
        if let Some(guest) = &self.all[slot] {
            let package = guest.info.package.clone();
            self.commands.push(AndroidCommand::Give {
                slot,
                package,
                file,
            });
        }
    }

    /// What shall be done since the last call. Apps hear in time whether they may use the internet.
    pub fn take_commands(&mut self, internet: bool) -> Vec<AndroidCommand> {
        let mut commands = Vec::with_capacity(self.commands.len());
        let all: [bool; GUESTS] = std::array::from_fn(|slot| {
            let guest = self.all[slot].as_ref();
            let wants = guest.is_some_and(|guest| guest.info.wants_internet());
            internet && wants && !self.kept_off[slot]
        });
        for mut command in self.commands.drain(..) {
            if let AndroidCommand::Start { slot, online, .. } = &mut command {
                (*online, self.online[*slot]) = (all[*slot], all[*slot]);
            }
            commands.push(command);
        }
        for (slot, on) in all.into_iter().enumerate() {
            if self.online[slot] != on {
                self.online[slot] = on;
                commands.push(AndroidCommand::Online { slot, on });
            }
        }
        commands
    }

    /// What is new about one app.
    pub fn news(&mut self, slot: usize) -> Vec<AndroidNews> {
        self.news
            .extract_if(.., |news| news.slot() == Some(slot))
            .collect()
    }

    pub fn find(&self, package: &str) -> Option<usize> {
        let same = |guest: &Option<Guest>| {
            guest
                .as_ref()
                .is_some_and(|guest| guest.info.package == package)
        };
        self.all.iter().position(same)
    }

    /// Installs an app, in the place of an older one if there is one. Nothing happens if there is no
    /// room.
    pub fn install(&mut self, path: PathBuf, info: AndroidInfo) {
        let free = || self.all.iter().position(Option::is_none);
        let old = self.find(&info.package);
        let Some(slot) = old.or_else(free).filter(|_| self.installs.is_none()) else {
            return;
        };
        if old.is_some() {
            self.commands.push(AndroidCommand::Stop(slot));
            self.news(slot);
            self.leaves = Some(APPS.len() + slot);
        }
        if old.is_none() {
            (self.kept_off[slot], self.muted[slot]) = (false, false);
        }
        self.failed = None;
        self.gone = None;
        self.commands.push(AndroidCommand::Install {
            slot,
            path: path.clone(),
            package: info.package.clone(),
        });
        self.installs = Some((slot, Guest { path, info }));
    }

    /// Whether there is an app in a slot, or one that was there before the interface began anew and
    /// whose file is still looked at.
    pub fn is_kept(&self, slot: usize) -> bool {
        self.all[slot].is_some() || self.returns.iter().any(|own| own.0 == slot)
    }

    pub fn uninstall(&mut self, slot: usize) {
        let Some(guest) = self.all[slot].take() else {
            return;
        };
        self.doubted = None;
        (self.kept_off[slot], self.muted[slot]) = (false, false);
        self.gone = Some(guest.path);
        self.leaves = Some(APPS.len() + slot);
        self.commands.push(AndroidCommand::Uninstall {
            slot,
            package: guest.info.package,
        });
        self.news(slot);
    }
}

impl AndroidInfo {
    pub fn wants_internet(&self) -> bool {
        self.wants.iter().any(|want| want == "internet")
    }
}

impl System {
    pub fn guest(&self, slot: usize) -> Option<&Guest> {
        self.android.all.get(slot)?.as_ref()
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    fn info(package: &str) -> AndroidInfo {
        AndroidInfo {
            package: package.to_owned(),
            ..AndroidInfo::default()
        }
    }

    #[test]
    fn an_app_has_one_place_and_the_newest_frame_counts() {
        let mut guests = Guests::default();
        let add = |guests: &mut Guests, name: &str| {
            guests.install("/home/a.apk".into(), info(name));
            guests.tell(vec![AndroidNews::Installed(Ok("/apps/a.apk".into()))]);
            guests.find(name)
        };
        assert_eq!(add(&mut guests, "a"), Some(0));
        assert_eq!(add(&mut guests, "b"), Some(1));
        assert_eq!(add(&mut guests, "a"), Some(0));
        for i in 2..GUESTS {
            assert_eq!(add(&mut guests, &format!("c{i}")), Some(i));
        }
        assert_eq!(add(&mut guests, "d"), None);
        guests.uninstall(1);
        assert_eq!(add(&mut guests, "d"), Some(1));
        // What fails leaves the older one as it was.
        guests.install("/home/new.apk".into(), info("a"));
        guests.tell(vec![AndroidNews::Installed(Err("no room".into()))]);
        assert_eq!(guests.find("a"), Some(0));
        assert_eq!(
            guests.failed,
            Some(("/home/new.apk".into(), "no room".into()))
        );

        let frame = |slot, types| AndroidNews::Frame {
            slot,
            frame: Arc::new(AndroidFrame {
                types,
                ..AndroidFrame::default()
            }),
        };
        assert!(guests.tell(vec![frame(0, false), frame(1, false), frame(0, true)]));
        let news = guests.news(0);
        assert!(matches!(&news[..], [AndroidNews::Frame { frame, .. }] if frame.types));
        assert_eq!(guests.news(1).len(), 1);
        assert!(guests.news(1).is_empty());
        assert!(!guests.tell(Vec::new()));
    }

    #[test]
    fn apps_hear_whether_they_may_use_the_internet() {
        let mut guests = Guests::default();
        for (name, wants) in [("a", "internet"), ("b", "vibrate")] {
            let wants = vec![wants.to_owned()];
            let info = AndroidInfo {
                wants,
                ..info(name)
            };
            guests.install("/home/a.apk".into(), info);
            guests.tell(vec![AndroidNews::Installed(Ok("/apps/a.apk".into()))]);
        }
        let told = |guests: &mut Guests, internet| {
            let commands = guests.take_commands(internet).into_iter();
            let online = commands.filter_map(|command| match command {
                AndroidCommand::Online { slot, on } => Some((slot, on)),
                AndroidCommand::Start { slot, online, .. } => Some((slot, online)),
                _ => None,
            });
            online.collect::<Vec<_>>()
        };
        let start = |guests: &mut Guests| {
            guests.commands.push(AndroidCommand::Start {
                slot: 0,
                path: "/apps/a.apk".into(),
                looks: AndroidLooks::default(),
                online: false,
            });
        };
        assert_eq!(told(&mut guests, false), []);
        assert_eq!(told(&mut guests, true), [(0, true)]);
        assert_eq!(told(&mut guests, true), []);
        // A new process knows nothing.
        start(&mut guests);
        assert_eq!(told(&mut guests, true), [(0, true)]);
        guests.kept_off[0] = true;
        assert_eq!(told(&mut guests, true), [(0, false)]);
        start(&mut guests);
        assert_eq!(told(&mut guests, true), [(0, false)]);
        guests.kept_off[0] = false;
        assert_eq!(told(&mut guests, true), [(0, true)]);
        assert_eq!(told(&mut guests, false), [(0, false)]);
    }
}
