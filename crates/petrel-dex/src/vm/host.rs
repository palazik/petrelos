// SPDX-License-Identifier: GPL-3.0-or-later
//! The world around an app: its screen, what it has saved, and what it was told and has said.
use super::app::{Clock, Draw, Measure, Screen, Touch};
use super::*;
use crate::wish::{Document, MOST_WISHES, Opened, Waiting, Wish};
use crate::{Store, res::Device, res::Resources};
use std::collections::VecDeque;

/// More events than this are not kept for an app that does not listen.
const MOST: usize = 1000;
const PROBLEMS: usize = 128;

pub(super) enum Event {
    Touch(Touch, f32, f32),
    Text(String),
    Backspace,
    Back,
    Pause,
    Resume,
    /// The internet came or went.
    Online,
    /// Somebody tapped a notification.
    Notice(String),
    /// How it is opened, the number of a file, a space, and its type.
    Opens(String),
    /// A file was chosen, or none.
    Given(Option<u64>),
}

pub(super) struct Host {
    pub screen: Screen,
    pub measure: Box<dyn Measure + Send>,
    pub store: Store,
    pub clock: Clock,
    pub resources: Resources,
    /// Whether the phone itself is higher than wide, and whether the last frame was made for the other way.
    pub upright: bool,
    pub frame_wide: bool,
    pub inbox: VecDeque<Event>,
    /// The text of the last event.
    pub typed: String,
    pub frame: Vec<Draw>,
    /// How many frames there were.
    pub frames: u64,
    pub changed: bool,
    pub shapes: HashMap<u64, canvas::Kept>,
    pub shape_bytes: usize,
    pub title: String,
    pub toast: Option<String>,
    pub wishes: Vec<Wish>,
    /// Whether there is something in the clipboard, and what is known of it: until when somebody waits
    /// for it, and the answer.
    pub has_clip: bool,
    pub clip_until: Option<i64>,
    pub clip: Option<Option<String>>,
    pub clip_for: usize,
    /// Who waits for files, how often somebody did, and the names of those that are known.
    pub waiting: Vec<Waiting>,
    pub asked: u64,
    pub names: HashMap<u64, String>,
    /// A service wants to go on while nobody sees the app.
    pub busy: bool,
    pub vibrator: Option<Box<dyn FnMut(u64) + Send>>,
    pub keyboard: bool,
    /// Whether there is a way to the internet for apps.
    pub online: bool,
    pub lines: native::net::Lines,
    pub finished: bool,
    /// The file that it was started for, as in `Event::Opens`.
    pub opens: String,
    /// Only the icon is wanted, and here it is. True if it covers the whole tile.
    pub draws_icon: bool,
    pub icon: Option<(Picture, bool)>,
    /// What the app writes for those who made it, if somebody looks for a fault.
    pub log: Option<Vec<String>>,
    /// The last time that was given out in nanoseconds. Each one is later than that before.
    pub nanos: i64,
}

/// What the app brings for a screen like this.
fn resources(apk: &Apk, screen: &Screen) -> Result<Resources, Error> {
    let device = Device {
        sdk: apk.sdk,
        width: screen.width as u32,
        height: screen.height as u32,
        density: (screen.density * 160.) as u32,
        dark: screen.dark,
    };
    Ok(match apk.files.has("resources.arsc") {
        true => Resources::read(&apk.files.file("resources.arsc")?, &device)?,
        false => Resources::default(),
    })
}

impl Host {
    /// Lets the app know a file that is opened with it, and says so in the words of `Event::Opens`.
    pub fn opened(&mut self, opened: Opened) -> String {
        let Document { id, name } = opened.file;
        self.names.insert(id, name);
        let way = if opened.sent { 's' } else { 'v' };
        format!("{way}{id} {}", opened.kind)
    }

    pub fn new(
        apk: &Apk,
        screen: Screen,
        store: Store,
        measure: Box<dyn Measure + Send>,
        clock: Clock,
    ) -> Result<Self, Error> {
        Ok(Self {
            resources: resources(apk, &screen)?,
            frame_wide: false,
            upright: screen.width <= screen.height,
            screen,
            measure,
            store,
            clock,
            inbox: VecDeque::new(),
            typed: String::new(),
            frame: vec![],
            frames: 0,
            changed: false,
            shapes: HashMap::new(),
            shape_bytes: 0,
            title: apk.info.label.clone(),
            toast: None,
            wishes: Vec::new(),
            has_clip: false,
            clip_until: None,
            clip: None,
            clip_for: 0,
            waiting: Vec::new(),
            asked: 0,
            names: HashMap::new(),
            busy: false,
            vibrator: None,
            keyboard: false,
            online: false,
            lines: native::net::Lines::default(),
            finished: false,
            opens: String::new(),
            draws_icon: false,
            icon: None,
            // Otherwise it begins when somebody asks for it first.
            log: std::env::var_os("LOG").map(|_| vec![]),
            nanos: 0,
        })
    }

    pub fn wish(&mut self, wish: Wish) {
        if self.wishes.len() < MOST_WISHES {
            self.wishes.push(wish);
        }
    }

    pub fn tell(&mut self, event: Event) {
        // A finger that moves only matters for where it is now.
        if let (Event::Touch(Touch::Move, ..), Some(last @ Event::Touch(Touch::Move, ..))) =
            (&event, self.inbox.back_mut())
        {
            *last = event;
        } else if self.inbox.len() < MOST {
            self.inbox.push_back(event);
        }
    }

    /// Whether the app has the screen turned by a quarter.
    pub fn turned(&self) -> bool {
        self.upright != (self.screen.width <= self.screen.height)
    }

    pub fn show(&mut self, list: Vec<Draw>) {
        self.frame = list;
        self.frame_wide = self.turned();
        self.frames += 1;
        self.changed = true;
    }
}

impl Vm {
    /// Makes the screen wider than high, or higher than wide. True if it was not.
    pub(super) fn turn_screen(&mut self, wide: bool) -> Result<bool, Stop> {
        let screen = &mut self.host.screen;
        if (screen.width > screen.height) == wide {
            return Ok(false);
        }
        std::mem::swap(&mut screen.width, &mut screen.height);
        self.host.resources = resources(&self.apk, &self.host.screen)?;
        // Touches that were made on the old one have no place any more.
        self.host
            .inbox
            .retain(|event| !matches!(event, Event::Touch(..)));
        self.host
            .inbox
            .push_back(Event::Touch(Touch::Cancel, 0., 0.));
        Ok(true)
    }

    pub(super) fn problem(&mut self, text: String) {
        let problems = &mut self.apk.problems;
        if problems.len() < PROBLEMS && !problems.contains(&text) {
            problems.push(text);
        }
    }
}
