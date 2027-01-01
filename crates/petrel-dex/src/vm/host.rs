// SPDX-License-Identifier: GPL-3.0-or-later
//! The world around an app: its screen, what it has saved, and what it was told and has said.
use super::app::{Clock, Draw, Measure, Screen, Touch};
use super::*;
use crate::{Store, res::Device, res::Resources, system};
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
}

pub(super) struct Host {
    pub screen: Screen,
    pub measure: Box<dyn Measure + Send>,
    pub store: Store,
    pub clock: Clock,
    pub resources: Resources,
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
    pub vibrator: Option<Box<dyn FnMut(u64) + Send>>,
    pub keyboard: bool,
    /// Whether there is a way to the internet for apps.
    pub online: bool,
    pub finished: bool,
    /// The last time that was given out in nanoseconds. Each one is later than that before.
    pub nanos: i64,
}

impl Host {
    pub fn new(
        apk: &Apk,
        screen: Screen,
        store: Store,
        measure: Box<dyn Measure + Send>,
        clock: Clock,
    ) -> Result<Self, Error> {
        let device = Device {
            sdk: system::SDK,
            width: screen.width as u32,
            height: screen.height as u32,
            density: (screen.density * 160.) as u32,
            dark: screen.dark,
        };
        let resources = match apk.files.has("resources.arsc") {
            true => Resources::read(&apk.files.file("resources.arsc")?, &device)?,
            false => Resources::default(),
        };
        Ok(Self {
            screen,
            measure,
            store,
            clock,
            resources,
            inbox: VecDeque::new(),
            typed: String::new(),
            frame: vec![],
            frames: 0,
            changed: false,
            shapes: HashMap::new(),
            shape_bytes: 0,
            title: apk.info.label.clone(),
            toast: None,
            vibrator: None,
            keyboard: false,
            online: false,
            finished: false,
            nanos: 0,
        })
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

    pub fn show(&mut self, list: Vec<Draw>) {
        self.frame = list;
        self.frames += 1;
        self.changed = true;
    }
}

impl Vm {
    pub(super) fn problem(&mut self, text: String) {
        let problems = &mut self.apk.problems;
        if problems.len() < PROBLEMS && !problems.contains(&text) {
            problems.push(text);
        }
    }
}
