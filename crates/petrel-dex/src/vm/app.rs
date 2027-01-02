// SPDX-License-Identifier: GPL-3.0-or-later
//! A running app, as its host sees it.
use super::host::{Event, Host};
use super::*;
use crate::Store;
use crate::net::{NetAsk, NetNews};
use crate::wish::{Document, Opened, Wish};

/// Sizes in points, and how many pixels a point has.
#[derive(Clone, Copy, Debug, Default)]
pub struct Screen {
    pub width: f32,
    pub height: f32,
    pub density: f32,
    pub dark: bool,
}

/// What time it was when the app started, in milliseconds since 1970, and how many minutes the clocks
/// here are ahead of Greenwich.
#[derive(Clone, Copy, Debug)]
pub struct Clock {
    pub epoch_ms: i64,
    pub ahead: i32,
}

impl Default for Clock {
    /// The first day of 2027, so that a run that nobody gives a time is always the same.
    fn default() -> Self {
        Self {
            epoch_ms: 1_798_761_600_000,
            ahead: 0,
        }
    }
}

/// A closed line around a part of a letter.
pub type Outline = Vec<(f32, f32)>;

/// What the host knows about letters.
/// Since this version icons can cover the whole tile.
const ICONS: u32 = 26;

pub trait Measure {
    fn width(&self, text: &str, size: f32, bold: bool) -> f32;

    /// The shapes of letters, from the start of their baseline on, with y down. They are only needed
    /// where an app draws text on its own pictures, or turned.
    fn outline(&self, _text: &str, _size: f32, _bold: bool) -> Vec<Outline> {
        vec![]
    }
}

#[derive(Clone, Copy, PartialEq, Debug)]
pub enum Touch {
    Down,
    Move,
    Up,
    Cancel,
}

/// A thing on the screen, in points.
#[derive(Clone, Debug)]
pub enum Draw {
    Rect {
        x: f32,
        y: f32,
        w: f32,
        h: f32,
        radius: f32,
        color: u32,
    },
    /// A box whose edge is this soft to both sides.
    Shadow {
        x: f32,
        y: f32,
        w: f32,
        h: f32,
        radius: f32,
        soft: f32,
        color: u32,
    },
    Outline {
        x: f32,
        y: f32,
        w: f32,
        h: f32,
        radius: f32,
        width: f32,
        color: u32,
    },
    Text {
        x: f32,
        baseline: f32,
        size: f32,
        bold: bool,
        /// How much further apart the letters are than they usually are.
        spacing: f32,
        color: u32,
        text: String,
    },
    Picture {
        x: f32,
        y: f32,
        w: f32,
        h: f32,
        /// From 0, which is not seen, to 1.
        alpha: f32,
        picture: Picture,
    },
    Clip {
        x: f32,
        y: f32,
        w: f32,
        h: f32,
    },
    Pop,
    Line {
        x: f32,
        y: f32,
        x2: f32,
        y2: f32,
        width: f32,
        color: u32,
    },
    Circle {
        x: f32,
        y: f32,
        radius: f32,
        color: u32,
    },
}

pub struct App {
    vm: Vm,
    paused: bool,
}

struct NoLetters;

impl Measure for NoLetters {
    fn width(&self, _: &str, _: f32, _: bool) -> f32 {
        0.
    }
}

/// Draws the icon of an app that has none which is simply a picture. Nothing of the app itself runs
/// for that. True if it covers the whole tile, and is not made for a certain shape of it.
pub fn draw_icon(mut apk: Apk) -> Option<(Picture, bool)> {
    // Those that cover the tile are marked as meant for newer versions.
    apk.sdk = apk.sdk.max(ICONS);
    let screen = Screen {
        width: 360.,
        height: 640.,
        density: 4.,
        dark: false,
    };
    let clock = Clock::default();
    let mut host = Host::new(&apk, screen, Store::default(), Box::new(NoLetters), clock).ok()?;
    host.draws_icon = true;
    let mut vm = Vm::new(apk, host).ok()?;
    vm.begin().ok()?;
    vm.pump(false).ok()?;
    vm.host.icon.take()
}

impl App {
    pub fn start(
        apk: Apk,
        screen: Screen,
        store: Store,
        measure: Box<dyn Measure + Send>,
    ) -> Result<Self, Error> {
        Self::start_at(apk, screen, store, measure, Clock::default(), false, None)
    }

    /// Starts an app at a certain time, with the internet if it is there, and maybe for a file.
    pub fn start_at(
        apk: Apk,
        screen: Screen,
        store: Store,
        measure: Box<dyn Measure + Send>,
        clock: Clock,
        online: bool,
        opens: Option<Opened>,
    ) -> Result<Self, Error> {
        Self::start_with(apk, screen, store, measure, clock, online, opens, None)
    }

    /// The same, with somebody who can run the app's own libraries.
    #[expect(clippy::too_many_arguments)]
    pub fn start_with(
        apk: Apk,
        screen: Screen,
        store: Store,
        measure: Box<dyn Measure + Send>,
        clock: Clock,
        online: bool,
        opens: Option<Opened>,
        bridge: Option<Box<dyn crate::Bridge>>,
    ) -> Result<Self, Error> {
        let sizes = [screen.width, screen.height, screen.density];
        if !sizes
            .iter()
            .all(|v| v.is_finite() && *v > 0. && *v <= 32768.)
        {
            return Err("invalid screen".into());
        }
        if apk.info.main_activity.is_empty() {
            return Err("missing launcher activity".into());
        }
        let mut host = Host::new(&apk, screen, store, measure, clock)?;
        host.online = online;
        host.opens = opens.map(|opened| host.opened(opened)).unwrap_or_default();
        let mut vm = Vm::new(apk, host)?;
        vm.jni.bridge = bridge;
        vm.begin().map_err(|stop| vm.describe(stop))?;
        vm.pump(false)?;
        if let (true, Some(why)) = (vm.host.finished, vm.apk.problems.last()) {
            return Err(why.clone());
        }
        Ok(Self { vm, paused: false })
    }

    /// Whether the last frame is for a screen that is turned by a quarter: its width is the height of ours.
    pub fn frame_turned(&self) -> bool {
        self.vm.host.frame_wide
    }

    pub fn frame(&self) -> &[Draw] {
        &self.vm.host.frame
    }

    pub fn title(&self) -> &str {
        &self.vm.host.title
    }

    /// What the app has written for those who made it since the last time. Kept from the first call on.
    pub fn log(&mut self) -> Vec<String> {
        self.vm.host.log.replace(vec![]).unwrap_or_default()
    }

    pub fn problems(&self) -> &[String] {
        &self.vm.apk.problems
    }

    pub fn finished(&self) -> bool {
        self.vm.host.finished
    }

    /// Who is told when the app wants to vibrate, and for how many milliseconds.
    pub fn set_vibrator(&mut self, handler: Box<dyn FnMut(u64) + Send>) {
        self.vm.host.vibrator = Some(handler);
    }

    pub fn toast(&mut self) -> Option<String> {
        self.vm.host.toast.take()
    }

    pub fn store(&self) -> Store {
        self.vm.host.store.clone()
    }

    pub fn wants_keyboard(&self) -> bool {
        self.vm.host.keyboard
    }

    /// When the app wants its next tick, if it wants one.
    pub fn next_wake(&self) -> Option<u64> {
        if self.rests() || self.finished() {
            return None;
        }
        self.vm.next_time().map(|at| at.max(self.vm.now) as u64)
    }

    /// How many instructions the app may run for one event before it counts as stuck.
    pub fn set_step_budget(&mut self, steps: usize) {
        self.vm.budget = steps.max(1) as u64;
    }

    /// Starts to count where the app spends its time.
    pub fn count_places(&mut self) {
        self.vm.places = Some(HashMap::new());
    }

    /// Where the app was found most often: how often, and the methods that were running, the last one first.
    pub fn places(&self) -> Vec<(u64, Vec<String>)> {
        let name = |&m: &u32| {
            let method = &self.vm.methods[m as usize];
            let class = class::plain(&self.vm.classes[method.class as usize].name);
            format!("{class}.{}", method.name)
        };
        let all = self.vm.places.iter().flatten();
        let mut all: Vec<_> = all
            .map(|(path, n)| (*n, path.iter().map(name).collect()))
            .collect();
        all.sort_by(|a, b| b.cmp(a));
        all
    }

    pub fn instructions(&self) -> u64 {
        self.vm.instructions
    }

    /// Lets the app run. True if the screen changed.
    fn run(&mut self, tick: bool) -> bool {
        if self.finished() {
            return false;
        }
        self.vm.host.changed = false;
        if let Err(why) = self.vm.pump(tick) {
            self.vm.host.finished = true;
            self.vm.host.toast = Some(why.clone());
            self.vm.problem(why);
        }
        self.vm.host.changed
    }

    fn tell(&mut self, event: Event) {
        self.vm.host.tell(event);
        self.vm.unpark(0);
        self.run(false);
    }

    pub fn touch(&mut self, t: Touch, x: f32, y: f32) {
        if x.is_finite() && y.is_finite() {
            self.tell(Event::Touch(t, x, y));
        }
    }

    pub fn text(&mut self, text: &str) {
        self.tell(Event::Text(text.chars().take(10_000).collect()));
    }

    pub fn backspace(&mut self) {
        self.tell(Event::Backspace);
    }

    /// False if the app is over after that.
    pub fn back(&mut self) -> bool {
        self.tell(Event::Back);
        !self.finished()
    }

    pub fn pause(&mut self) {
        if !self.paused {
            self.paused = true;
            self.tell(Event::Pause);
        }
    }

    pub fn resume(&mut self) {
        if self.paused {
            self.paused = false;
            self.tell(Event::Resume);
        }
    }

    /// Whether nothing happens in the app before it is resumed.
    fn rests(&self) -> bool {
        self.paused && !self.vm.host.busy
    }

    /// Whether the app wants to go on while nobody sees it: one of its services said so, with a
    /// notification. Then it needs ticks although it is paused.
    pub fn goes_on(&self) -> bool {
        self.vm.host.busy && !self.finished()
    }

    /// What the app wants from the phone, since the last call.
    pub fn wishes(&mut self) -> Vec<Wish> {
        std::mem::take(&mut self.vm.host.wishes)
    }

    /// Somebody has tapped a notification.
    pub fn open_notice(&mut self, key: &str) {
        self.tell(Event::Notice(key.to_owned()));
    }

    /// Whether there is anything in the clipboard.
    pub fn set_has_clip(&mut self, has: bool) {
        self.vm.host.has_clip = has;
    }

    /// The answer to `Wish::Paste`, or `None` if the app may not know.
    pub fn set_clip(&mut self, text: Option<String>) {
        if self.vm.host.clip_until.is_some() {
            self.vm.host.clip = Some(text);
            self.vm.unpark(self.vm.host.clip_for);
            self.run(false);
        }
    }

    /// The user opens a file with this app, or sends it one.
    pub fn open(&mut self, opened: Opened) {
        let words = self.vm.host.opened(opened);
        self.tell(Event::Opens(words));
    }

    /// The answer to `Wish::Pick`, or `None` if nothing was chosen.
    pub fn give(&mut self, file: Option<Document>) {
        let id = file.as_ref().map(|file| file.id);
        if let Some(file) = file {
            self.vm.host.names.insert(file.id, file.name);
        }
        self.tell(Event::Given(id));
    }

    /// The answer to `Wish::Read` and `Wish::Write`: the name of the file and what is in it, or why it
    /// did not work.
    pub fn answer_document(&mut self, ask: u64, answer: Result<(String, Vec<u8>), String>) {
        let waiting = self.vm.host.waiting.iter_mut().find(|one| one.ask == ask);
        if let Some(waiting) = waiting {
            waiting.answer = Some(answer);
            let thread = waiting.thread;
            self.vm.unpark(thread);
            self.run(false);
        }
    }

    /// Whether there is a way to the internet that the app may use. Without one it asks for nothing.
    /// When it is gone, so are all connections.
    pub fn set_online(&mut self, online: bool) {
        if self.vm.host.online != online {
            self.vm.set_online(online);
            self.tell(Event::Online);
        }
    }

    /// What the app wants from the internet, in the order in which it asked.
    pub fn net_asks(&mut self) -> Vec<NetAsk> {
        self.vm.net_asks()
    }

    /// Tells the app what became of it. Whoever waited for that goes on with the next `tick` or `work`.
    pub fn net_news(&mut self, news: NetNews) {
        self.vm.net_news(news);
    }

    /// Whether the app does something in the background that `work` can go on with.
    pub fn works(&self) -> bool {
        !self.rests() && !self.finished() && self.vm.works()
    }

    /// Lets the app go on in the background for some milliseconds, without a new frame: for the time in
    /// which the last one is on its way to the screen.
    pub fn work(&mut self, now_ms: u64) {
        if self.works() {
            self.vm.now = self.vm.now.max(now_ms.min(1 << 50) as i64);
            self.run(false);
        }
    }

    /// Lets the app do what it is time for. True if the screen changed.
    pub fn tick(&mut self, now_ms: u64) -> bool {
        if self.rests() {
            return false;
        }
        self.vm.now = self.vm.now.max(now_ms.min(1 << 50) as i64);
        self.run(true)
    }
}

impl Vm {
    /// Makes the first thread, which runs `petrel.Start`.
    fn begin(&mut self) -> Out<()> {
        let class = self.class("Ljava/lang/Thread;")?;
        let thread = self.new_object(class)?;
        let class = self.class("Lpetrel/Start;")?;
        let method = self.named_method(class, "main", "()V").ok_or(BAD)?;
        self.spawn(thread, method, &[])?;
        Ok(())
    }
}
