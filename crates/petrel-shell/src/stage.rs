// SPDX-License-Identifier: GPL-3.0-or-later
//! What is where on the screen: the lock screen, the open apps, the cards of the recent ones, the
//! controls, and the gestures that lead from one to the other.

use std::path::Path;

use petrel_motion::{Spring, VelocityTracker, project, rubber_band};
use petrel_render::{Align, Behind, Glass, Look, Painter, Rect, Veil, mix, rgb};

use crate::apps::{self, ALL, APPS, App, CLOCK, FILES, SETTINGS, WEATHER, WEB, time_left};
use crate::controls::{self, Controls, Part};
use crate::film;
use crate::find::{Find, TRAVEL};
use crate::home::Home;
use crate::keyboard::Keyboard;
use crate::marking;
use crate::notices::{Goal, IN_CONTROLS, ON_LOCK, Scene};
use crate::shortcuts::{CORNERS, PLACES, Shortcut};
use crate::system::{Bell, Charge, LIGHTS, Link, Request, System, Timer};
use crate::taste::CLOCKS;
use crate::ui::{Feel, Kind, Memory, Style, Theme, Ui, id, nth};
use crate::wifi::fit;
use crate::{
    BOLD, FOAM, HEAVY, HEIGHT, INK, MARGIN, MEDIUM, WIDTH, ease, faded, icons, lerp, part, time,
};

/// How far from the bottom edge a finger takes hold of the open app.
const EDGE: f32 = 40.0;
const LOCK_TRAVEL: f64 = 430.0;
const PULL_TRAVEL: f64 = 420.0;
/// How much speed is kept each millisecond, to tell where a flick is going.
const FLICK: f64 = 0.99;
/// A card is this much smaller than the app.
const SHRINK: f64 = 0.36;
/// How far a finger pulls an app up until it is a card.
const LIFT: f64 = HEIGHT as f64 * SHRINK / 2.0;
/// How long a finger rests on a tile until its page opens, in seconds.
const HOLD: f64 = 0.38;
/// From one open app to the one beside it.
const STEP: f32 = WIDTH + 20.0;

/// How far out of focus things are, as the strength of a veil: behind an app, behind the cards, on the
/// way from the lock screen, behind the keypad, and behind the controls.
const BEHIND_APP: f32 = 2.8;
const BEHIND_CARDS: f32 = 3.8;
const UNLOCKING: f32 = 2.6;
const BEHIND_PAD: f32 = 3.4;
const BEHIND_FRONT: f32 = 4.2;
/// How far a finger rises from the bottom edge of the home screen until the cards come.
const RISE: f32 = 34.0;
/// What lies over things that are behind something.
const SHADE: u32 = 0x04121A;

/// An app on the screen.
struct Window {
    /// 0 the icon, 1 the open app.
    open: Spring,
    /// 0 the whole screen, 1 a card.
    lift: Spring,
    /// 0 in the middle, 1 beside it to the right.
    place: Spring,
    /// How far it is from its height.
    y: Spring,
    /// Where it was when a finger took it.
    from: (f64, f64, f64),
    /// It is thrown away.
    gone: bool,
    /// How much farther out it is than its place says, while it comes in beside a lifted app.
    aside: Spring,
    /// It moves out at the side, because the app in front goes home.
    leaves: bool,
    /// Its app shall begin anew as soon as the card is out of sight.
    ends: bool,
}

impl Window {
    /// Open, or a card, and it stays so.
    fn stays(&self) -> bool {
        self.open.target() == 1.0 && !self.gone && !self.leaves
    }

    /// From the middle of the screen to the middle of the open app, and how large it is.
    fn beside(&self) -> (f32, f32) {
        let lift = self.lift.value() as f32;
        let place = self.place.value() as f32;
        let size = (1.0 - SHRINK as f32 * lift).max(0.3);
        // A finger that only moves sideways has the next app right beside the first.
        let aside = self.aside.value() as f32 * (lift * 3.0).clamp(0.0, 1.0);
        let place = place + aside.copysign(place);
        (place * STEP * size, size)
    }

    /// Whether the open app is beside the screen.
    fn is_out(&self) -> bool {
        let (x, size) = self.beside();
        x.abs() >= (WIDTH + WIDTH * size) / 2.0
    }
}

#[derive(Clone, Copy)]
enum Grip {
    Lock {
        from: f64,
    },
    Pad,
    Pull {
        from: f64,
        part: Option<Part>,
    },
    Slide {
        from: f64,
    },
    /// An open app, taken at the bottom edge.
    App,
    /// The cards. `card` is the one under the finger, and `up` whether it moves that one or them all.
    Cards {
        card: Option<usize>,
        up: Option<bool>,
    },
    Home,
    /// The pages of the home screen.
    Pages {
        from: f64,
    },
    /// From the bottom edge of the home screen.
    Rise,
    /// The page that searches. `edge` is whether it was taken at the bottom edge.
    Find {
        from: f64,
        edge: bool,
    },
}

struct Touch {
    finger: usize,
    x0: f32,
    y0: f32,
    since: f64,
    moved: bool,
    grip: Grip,
    vx: VelocityTracker,
    vy: VelocityTracker,
}

pub(crate) struct Stage {
    apps: Vec<Box<dyn App>>,
    /// One for each app. All of them can move at the same time.
    windows: Vec<Window>,
    /// The app that was opened last. It may be closing.
    front: usize,
    /// The apps that were opened, the newest last.
    row: Vec<usize>,
    home: Home,
    /// How wide the tiles there are, and the radius of their corners.
    tile: (f32, f32),
    /// Apps fade instead of flying.
    calm: bool,
    /// A finger that came down on an icon. It may turn the page or bring the controls all the same.
    on_icon: Option<(usize, f32, f32, f64)>,
    /// 0 locked, 1 unlocked.
    lock: Spring,
    /// 1 while it asks for the passcode.
    pad: Spring,
    typed: String,
    /// How close a finger from the bottom edge of the home screen is to bringing the cards.
    rise: Spring,
    /// 0 away, 1 the controls are down.
    pull: Spring,
    pub controls: Controls,
    keyboard: Keyboard,
    /// The keyboard is on the home screen, for the name of a folder.
    names_folder: bool,
    /// The message at the top that something is over.
    alert: Spring,
    /// The app whose passcode was typed. It is asked for again once that app is left.
    cleared: Option<usize>,
    /// The app that the passcode of the lock screen was typed for.
    passed: Option<usize>,
    /// When and where the last tap was that hit nothing.
    tapped: Option<(f64, f32, f32)>,
    /// Where a notice leads that was tapped before the passcode was typed.
    then: Goal,
    /// How many wrong passcodes were typed in a row, and until when there is no other try.
    wrong: u32,
    barred: f64,
    /// What rings, or did last.
    bell: Bell,
    /// How far the page is there that searches.
    search: Spring,
    find: Find,
    /// It was just opened.
    begins: bool,
    /// The small sign at the top that something still runs.
    pill: Spring,
    /// What the held power key offers.
    menu: Spring,
    /// 0 dark, 1 the screen is on.
    pub wake: Spring,
    touch: Option<Touch>,
    /// What the frame rate tile shows in the corner.
    pub frames: String,
}

fn settle(spring: &mut Spring, velocity: f64) {
    // The end nearest to where the finger's speed would carry it.
    let goes = spring.value() + project(velocity, FLICK) * 1.6;
    spring.release(velocity);
    spring.set_target(if goes > 0.5 { 1.0 } else { 0.0 });
}

/// From 0 to 1, and most of it at the beginning.
fn soon(t: f32) -> f32 {
    1.0 - (1.0 - t) * (1.0 - t)
}

/// Follows a finger, and more slowly past the ends.
fn past(v: f64, room: f64) -> f64 {
    if v > 1.0 {
        1.0 + rubber_band(v - 1.0, room)
    } else if v < 0.0 {
        rubber_band(v, room)
    } else {
        v
    }
}

/// Whose touches and pages are whose.
fn scope(i: usize) -> crate::ui::Id {
    nth(id("app"), i)
}

/// How large the shortcuts on the lock screen are.
const CORNER: f32 = 54.0;

fn corner(place: usize) -> (f32, f32) {
    let x = if place == CORNERS { 52.0 } else { WIDTH - 52.0 };
    (x, HEIGHT - 62.0)
}

/// How many wrong passcodes in a row are for free.
const TRIES: u32 = 5;

/// A small battery and its level, ending at `right`. Returns where it begins.
fn battery(
    ui: &mut Ui,
    right: f32,
    charge: Charge,
    color: petrel_render::Color,
    percent: bool,
    saves: bool,
) -> f32 {
    let body = Rect::new(right - 27.0, 22.5, 24.0, 13.0);
    let level = f32::from(charge.percent.min(100)) / 100.0;
    let fill = match charge {
        Charge { charging: true, .. } => rgb(0x3FBF7F, 1.0),
        _ if saves => rgb(0xE5B23C, 1.0),
        Charge { percent, .. } if percent <= 15 => rgb(0xFF7A4D, 1.0),
        _ => color,
    };
    ui.p.shape(body, Look::paint(faded(color, 0.28), 4.0));
    let knob = Rect::new(right - 2.0, body.center().1 - 2.5, 2.0, 5.0);
    ui.p.shape(knob, Look::paint(faded(color, 0.5), 1.0));
    let full = Rect::new(body.x + 2.0, body.y + 2.0, body.w - 4.0, body.h - 4.0);
    let part = Rect::new(full.x, full.y, (full.w * level).max(2.5), full.h);
    ui.p.shape(part, Look::paint(fill, 2.2_f32.min(part.w / 2.0)));
    if !percent {
        return body.x;
    }
    let text = format!("{}%", charge.percent);
    ui.p.text(body.x - 6.0, 34.0, &text, 14.0, BOLD, color, Align::Right);
    body.x - 6.0 - ui.p.width(&text, 14.0, BOLD)
}

impl Stage {
    pub fn new() -> Self {
        let window = |_| Window {
            open: Spring::new(0.0, 0.38, 0.86),
            lift: Spring::new(0.0, 0.36, 0.92),
            place: Spring::new(0.0, 0.38, 0.92),
            y: Spring::new(0.0, 0.36, 0.86),
            from: (0.0, 0.0, 0.0),
            gone: false,
            aside: Spring::new(0.0, 0.34, 1.0),
            leaves: false,
            ends: false,
        };
        Self {
            apps: crate::apps::all(),
            windows: (0..ALL).map(window).collect(),
            front: 0,
            row: Vec::new(),
            home: Home::new(),
            tile: (64.0, 21.0),
            calm: false,
            on_icon: None,
            lock: Spring::new(0.0, 0.42, 1.0),
            pad: Spring::new(0.0, 0.36, 0.95),
            typed: String::new(),
            rise: Spring::new(0.0, 0.36, 1.0),
            pull: Spring::new(0.0, 0.36, 0.88),
            controls: Controls::new(),
            keyboard: Keyboard::new(),
            names_folder: false,
            alert: Spring::new(0.0, 0.42, 0.78),
            then: None,
            cleared: None,
            passed: None,
            tapped: None,
            wrong: 0,
            barred: 0.0,
            bell: Bell::Timer,
            search: Spring::new(0.0, 0.36, 0.92),
            find: Find::default(),
            begins: false,
            pill: Spring::new(0.0, 0.36, 0.8),
            menu: Spring::new(0.0, 0.36, 1.0),
            wake: Spring::new(1.0, 0.34, 1.0),
            touch: None,
            frames: String::new(),
        }
    }

    /// Whether the app in front is open, or a card, and stays so.
    fn opened(&self) -> bool {
        let window = &self.windows[self.front];
        window.open.target() == 1.0 && !window.gone
    }

    /// Whether the recent apps are shown as cards.
    fn overview(&self) -> bool {
        self.opened() && self.windows[self.front].lift.target() == 1.0
    }

    // For the rehearsal

    pub fn unlock(&mut self) {
        self.lock.set_target(1.0);
    }

    /// Goes where a notice leads. With a passcode, that has to be typed first.
    pub fn follow(&mut self, goal: Goal, system: &mut System) {
        if self.lock.target() == 1.0 {
            system.visit = goal;
        } else if system.passcode.is_some() {
            self.then = goal;
            self.pad.release(0.0);
            self.pad.set_target(1.0);
        } else {
            self.lock.release(0.0);
            self.lock.set_target(1.0);
            system.visit = goal;
        }
    }

    /// Does what was chosen for a place. An app on the lock screen asks for the passcode first.
    pub fn run(&mut self, place: usize, system: &mut System) {
        match system.shortcuts.of[place] {
            Shortcut::Torch if system.can_light => system.torch = !system.torch,
            Shortcut::App(app) => {
                // Whatever is in front makes way.
                self.pull.set_target(0.0);
                self.search.set_target(0.0);
                self.follow(Some((app, None)), system);
            }
            _ => {}
        }
    }

    /// The shortcut in a corner of the lock screen under a finger.
    fn corner(&self, system: &System, x: f32, y: f32) -> Option<usize> {
        let free = self.pad.target() == 0.0 && self.pad.value() < 0.3;
        let hit = |&place: &usize| {
            let (cx, cy) = corner(place);
            (x - cx).hypot(y - cy) < CORNER / 2.0 + 8.0
        };
        let places = (CORNERS..PLACES.len()).filter(|_| free);
        let mut there = places.filter(|&i| system.shortcuts.of[i].icon(system).is_some());
        there.find(hit)
    }

    /// A tap where nothing is. The second one shortly after the first switches the screen off.
    fn tap_nothing(&mut self, system: &mut System, (x, y): (f32, f32), time: f64) {
        let last = self.tapped.take();
        let twice = last
            .is_some_and(|(since, x0, y0)| time - since < 0.35 && (x - x0).hypot(y - y0) < 48.0);
        if !system.shortcuts.taps {
        } else if twice {
            system.requests.push(Request::ScreenOff);
        } else {
            self.tapped = Some((time, x, y));
        }
    }

    /// Where notices are now.
    pub fn notices(&self, system: &System) -> Scene {
        let pull = (self.pull.value() as f32).clamp(0.0, 1.0);
        let free = self.alert.target() == 0.0 && self.menu.target() == 0.0;
        if pull > 0.0 || self.pull.target() == 1.0 {
            return Scene {
                top: IN_CONTROLS + (self.pull.value() as f32 - 1.0).max(0.0) * 80.0,
                come: part(pull, 0.45, 1.0),
                open: free && self.pull.target() == 1.0 && pull > 0.8,
                banner: false,
                clears: true,
            };
        }
        let lock = self.lock.value() as f32;
        let shows = system.taste.tells_locked;
        let pad = part(self.pad.value() as f32, 0.0, 0.5);
        let locked = self.lock.target() == 0.0;
        Scene {
            top: ON_LOCK,
            come: if shows {
                (1.0 - part(lock, 0.08, 0.5))
                    * (1.0 - pad)
                    * self.wake.value().clamp(0.0, 1.0) as f32
            } else {
                0.0
            },
            open: free && shows && locked && self.pad.target() == 0.0,
            banner: free && !locked,
            clears: false,
        }
    }

    pub fn places(&self) -> impl Iterator<Item = usize> {
        self.home.places()
    }

    pub fn folders(&self) -> impl Iterator<Item = (usize, &str, &[usize])> {
        self.home.folders()
    }

    pub fn restore_folders(&mut self, folders: Vec<(usize, String, Vec<usize>)>) {
        self.home.restore_folders(folders);
    }

    /// Some weather, for pictures.
    pub fn pose_sky(&mut self) {
        self.apps[WEATHER].pose("weather-places");
    }

    /// What apps want to have back after the interface began anew.
    pub fn kept(&self) -> impl Iterator<Item = (usize, String)> {
        let apps = self.apps.iter().take(APPS.len()).enumerate();
        apps.map(|(i, app)| (i, app.keep()))
    }

    pub fn restore(&mut self, places: &[(usize, usize)], kept: &[String]) {
        self.home.restore(places);
        for (app, kept) in self.apps.iter_mut().zip(kept) {
            app.restore(kept);
        }
    }

    pub fn launch(&mut self, i: usize) {
        self.open(i);
    }

    pub fn leave(&mut self, memory: &mut Memory) {
        self.go_home(memory, 0.0);
    }

    pub fn cards(&mut self) {
        self.show_cards();
    }

    pub fn pull_down(&mut self) {
        self.pull.set_target(1.0);
    }

    /// Opens the menu of the power key. Whatever a finger held is let go.
    pub fn show_menu(&mut self, memory: &mut Memory) {
        self.cancel(memory);
        self.menu.set_target(1.0);
        memory.feels.push(Feel::Heavy);
    }

    /// The controls make way, and there is nothing of them or of the menu any more.
    pub fn clear(&mut self) {
        self.pull.release(0.0);
        self.pull.set_target(0.0);
    }

    pub fn is_clear(&self) -> bool {
        self.pull.value() < 0.01 && self.menu.value() < 0.01
    }

    /// Where the sign of a film is: beside the time, unless that is somewhere else.
    pub fn film_place(&self) -> film::Place {
        let lock = ease((self.lock.value() as f32).clamp(0.0, 1.0));
        let pull = ease((self.pull.value() as f32).clamp(0.0, 1.0));
        film::Place {
            x: lerp(24.0, 78.0, lock * (1.0 - pull)),
            free: self.alert.target() == 0.0 && self.menu.target() == 0.0,
        }
    }

    pub fn showing(&self) -> &'static str {
        if self.menu.target() == 1.0 {
            "power menu"
        } else if self.pull.target() == 1.0 {
            "controls"
        } else if self.search.target() == 1.0 {
            "search"
        } else if self.pad.target() == 1.0 {
            "passcode"
        } else if self.lock.target() == 0.0 {
            "lock"
        } else if self.overview() {
            "recents"
        } else if self.opened() {
            APPS.get(self.front).map_or("Android", |app| app.name)
        } else {
            "home"
        }
    }

    /// The app that somebody uses now.
    pub fn front_app(&self) -> Option<usize> {
        let covered = [&self.menu, &self.pull, &self.search, &self.pad];
        let seen = self.lock.target() == 1.0 && covered.iter().all(|one| one.target() == 0.0);
        (seen && self.opened() && !self.overview()).then_some(self.front)
    }

    /// Lets go of whatever a finger held, as if it had not been there.
    fn cancel(&mut self, memory: &mut Memory) {
        memory.let_go(memory.now);
        if self.touch.take().is_some() {
            let own = [
                &mut self.lock,
                &mut self.pad,
                &mut self.pull,
                &mut self.rise,
                &mut self.search,
            ];
            own.into_iter().for_each(|spring| spring.release(0.0));
            self.release(0.0, 0.0, 0.0);
            self.home.settle();
            self.controls.let_go();
            // The app may have been caught while it opened, and others have come in beside it.
            let front = &mut self.windows[self.front];
            front.open.release(0.0);
            let lift = front.lift.target();
            for &i in &self.row {
                if self.windows[i].stays() {
                    self.windows[i].lift.set_target(lift);
                }
            }
            self.arrange();
        }
    }

    pub fn lock(&mut self, system: &System) {
        self.touch = None;
        self.controls.let_go();
        self.home.settle();
        self.home.finish(system);
        self.lock.jump(0.0);
        self.pad.jump(0.0);
        self.rise.jump(0.0);
        self.pull.jump(0.0);
        self.search.jump(0.0);
        self.menu.jump(0.0);
        self.then = None;
        self.typed.clear();
        let open = self.opened();
        for (i, window) in self.windows.iter_mut().enumerate() {
            window
                .open
                .jump(f64::from(u8::from(open && i == self.front)));
            window.lift.jump(0.0);
            window.place.jump(0.0);
            window.y.jump(0.0);
            window.gone = false;
            window.leaves = false;
            window.aside.jump(0.0);
        }
    }

    // Apps

    fn position(&self, app: usize) -> Option<usize> {
        self.row.iter().position(|&other| other == app)
    }

    /// Sends every open app to its place beside the front one.
    fn arrange(&mut self) {
        let front = self.position(self.front).unwrap_or(0) as f64;
        for (at, &i) in self.row.iter().enumerate() {
            // One that is on its way to its icon goes on with that.
            if self.windows[i].stays() {
                self.windows[i].place.set_target(at as f64 - front);
            }
        }
    }

    /// Lets the finger's hold on all apps go.
    fn release(&mut self, places: f64, lift: f64, y: f64) {
        for window in self.windows.iter_mut().filter(|window| window.stays()) {
            window.place.release(places);
            window.lift.release(lift);
            window.y.release(y);
        }
    }

    fn open(&mut self, i: usize) {
        for (other, window) in self.windows.iter_mut().enumerate() {
            // An app that is still closing goes on with that.
            if other != i && window.stays() {
                if window.is_out() {
                    window.open.jump(0.0);
                } else {
                    window.open.set_target(0.0);
                }
            }
        }
        self.front = i;
        self.typed.clear();
        self.cleared = self.passed.take().filter(|&app| app == i);
        self.apps[i].opened();
        self.row.retain(|&app| app != i);
        self.row.push(i);
        let window = &mut self.windows[i];
        window.gone = false;
        window.leaves = false;
        window.aside.set_target(0.0);
        if window.open.value() < 0.02 {
            window.lift.jump(0.0);
            window.place.jump(0.0);
            window.y.jump(0.0);
        }
        window.open.release(window.open.velocity());
        window.open.set_target(1.0);
        window.lift.set_target(0.0);
        window.place.set_target(0.0);
        window.y.set_target(0.0);
    }

    /// The app flies back to its icon, and those beside it move out. Cards all fly to their icons.
    fn go_home(&mut self, memory: &mut Memory, velocity: f64) {
        memory.focus = None;
        let front = &self.windows[self.front];
        let cards = front.lift.target() == 1.0;
        self.home
            .turn_to(self.front, front.open.value() >= 1.0 && !cards);
        for (i, window) in self.windows.iter_mut().enumerate() {
            if !window.stays() {
                continue;
            }
            if i != self.front && !cards {
                window.leaves = true;
                window.aside.set_target(1.0);
                let side = 1.4_f64.copysign(window.place.value());
                window.place.set_target(side);
            } else if window.place.value().abs() < 1.7 && window.open.value() > 0.0 {
                window.open.release(velocity);
                window.open.set_target(0.0);
            } else {
                window.open.jump(0.0);
            }
        }
    }

    /// Makes cards out of all recent apps. From the home screen they come out of their icons.
    fn show_cards(&mut self) {
        let Some(&newest) = self.row.last() else {
            return;
        };
        if !self.opened() {
            self.front = newest;
        }
        let front = self.position(self.front).unwrap_or(0) as f64;
        for (at, &i) in self.row.iter().enumerate() {
            let window = &mut self.windows[i];
            let place = at as f64 - front;
            if window.open.value() < 0.02 {
                window.lift.jump(1.0);
                window.place.jump(place);
                window.y.jump(0.0);
                window.open.jump(0.0);
            }
            window.gone = false;
            window.leaves = false;
            window.aside.set_target(0.0);
            window.open.set_target(1.0);
            window.lift.set_target(1.0);
            window.place.set_target(place);
            window.y.set_target(0.0);
        }
    }

    /// Throws a card away. The others close the gap.
    fn close(&mut self, i: usize, velocity: f64) {
        let Some(at) = self.position(i) else {
            return;
        };
        let window = &mut self.windows[i];
        window.y.release(velocity.min(-900.0));
        window.y.set_target(-f64::from(HEIGHT));
        window.gone = true;
        window.ends = true;
        self.row.remove(at);
        if i == self.front {
            match self.row.get(at.min(self.row.len().saturating_sub(1))) {
                Some(&next) => self.front = next,
                None => return,
            }
        }
        self.arrange();
    }

    /// Apps whose cards were thrown away begin anew. Not before the card is out of sight, or opened
    /// again: on the way out it still shows what was there.
    pub fn end_closed(&mut self, memory: &mut Memory) {
        for (i, window) in self.windows.iter_mut().enumerate() {
            if window.ends && !window.gone {
                window.ends = false;
                self.apps[i].closed();
                memory.back_to_top(scope(i));
            }
        }
    }

    /// The screen goes off, and with it all apps out of sight.
    pub fn rest(&mut self, system: &mut System) {
        for app in &mut self.apps {
            app.after(system, false);
        }
    }

    /// What apps asked for while they were drawn.
    pub fn after(&mut self, memory: &mut Memory, system: &mut System) {
        let lit = self.wake.value() > 0.002;
        let sky = system.sky.clone();
        for app in &mut self.apps {
            app.after(system, lit);
        }
        memory.moving |= sky != system.sky; // the home screen shows it
        for i in std::mem::take(&mut system.android.over) {
            if self.opened() && self.front == i {
                self.go_home(memory, 0.0);
                // It ended by itself, so there is nothing to come back to.
                self.row.retain(|&app| app != i);
            } else {
                self.forget(i);
            }
            memory.wake();
        }
        if let Some(i) = system.android.leaves.take() {
            self.forget(i);
            memory.wake();
        }
        let about = system.android.about.take();
        if let Some(guest) = about.and_then(|slot| system.guest(slot)) {
            self.show_file(&guest.path);
            memory.wake();
        }
        if let Some(i) = system.android.opens.take() {
            self.open(i);
            memory.wake();
        }
        // Whoever leaves an app has to type its passcode again.
        let stays = self.opened() && !self.overview() && self.lock.target() == 1.0;
        self.cleared.take_if(|app| !stays || *app != self.front);
        if let Some((i, page)) = system.visit.take() {
            if let Some(page) = page {
                self.apps[i].visit(&page);
            }
            self.pull.release(0.0);
            self.pull.set_target(0.0);
            self.open(i);
            memory.wake();
        }
    }

    /// Opens the files with this one in front, unless the phone is locked.
    pub fn show_file(&mut self, path: &Path) {
        if self.lock.target() == 0.0 {
            return;
        }
        self.pull.release(0.0);
        self.pull.set_target(0.0);
        self.apps[FILES].visit(&path.to_string_lossy());
        self.open(FILES);
    }

    /// An app that is not on the home screen any more has no card either.
    fn forget(&mut self, i: usize) {
        if let Some(at) = self.position(i) {
            self.row.remove(at);
            self.windows[i].ends = true;
            self.windows[i].open.jump(0.0);
            self.arrange();
        }
    }

    /// Whether everything that moves was moved for `dt` seconds. False once it all rests.
    pub fn advance(&mut self, dt: f64, system: &System) -> bool {
        let wide = system.taste.tile();
        self.tile = (wide, system.taste.radius(wide));
        self.calm = system.calm;
        let bell = system.bell();
        let rings = bell.is_some();
        if let Some((bell, _)) = bell {
            self.bell = bell;
        }
        self.alert.set_target(f64::from(u8::from(rings)));
        let runs = system.stopwatch.since.is_some() || matches!(system.timer, Timer::Runs { .. });
        let in_clock = self.opened() && self.front == CLOCK && !self.overview();
        let shows = runs && !in_clock && self.pull.target() == 0.0;
        self.pill.set_target(f64::from(u8::from(shows)));

        let mut moving = self.controls.advance(dt, system);
        let small = 0.0004;
        let own = [
            &mut self.lock,
            &mut self.pad,
            &mut self.rise,
            &mut self.pull,
            &mut self.search,
            &mut self.alert,
            &mut self.pill,
            &mut self.menu,
            &mut self.wake,
        ];
        let windows = self.windows.iter_mut().flat_map(|window| {
            [
                (&mut window.open, small),
                (&mut window.lift, small),
                (&mut window.place, small),
                (&mut window.aside, small),
                (&mut window.y, 0.1),
            ]
        });
        for (spring, small) in own.into_iter().map(|spring| (spring, small)).chain(windows) {
            spring.advance(dt);
            moving |= !spring.settled(small) && spring.velocity() != 0.0
                || spring.value() != spring.target();
        }
        for window in &mut self.windows {
            let thrown = window.gone && window.y.value() < -f64::from(HEIGHT) * 0.9;
            if thrown {
                window.open.jump(0.0);
                window.gone = false;
            }
            if window.leaves && window.is_out() {
                window.open.jump(0.0);
                window.leaves = false;
            }
            if window.open.value() == 0.0 && window.open.target() == 0.0 {
                window.lift.jump(0.0);
                window.place.jump(0.0);
                window.aside.jump(0.0);
                window.y.jump(0.0);
            }
        }
        moving || rings
    }

    // Fingers

    pub fn down(
        &mut self,
        memory: &mut Memory,
        system: &mut System,
        finger: usize,
        (x, y): (f32, f32),
        time: f64,
    ) {
        if self.touch.is_some() {
            return;
        }
        let grip = if self.alert.target() == 1.0 || self.menu.target() == 1.0 {
            memory.down(finger, x, y, time);
            return;
        } else if self.pull.target() == 1.0 || self.pull.value() > 0.3 {
            match self.controls.hit(x, y) {
                Some(Part::Brightness) if self.pull.value() > 0.8 => Grip::Slide {
                    from: self.controls.grab(),
                },
                part => {
                    if let Some(Part::Toggle(i)) = part {
                        self.controls.press(i, true);
                    }
                    Grip::Pull {
                        from: self.pull.value(),
                        part,
                    }
                }
            }
        } else if self.search.target() == 1.0 && y >= 52.0 {
            let edge = y > HEIGHT - EDGE;
            if !edge && memory.down(finger, x, y, time) {
                return;
            }
            Grip::Find {
                from: self.search.value(),
                edge,
            }
        } else if self.pad.target() == 1.0 {
            if memory.down(finger, x, y, time) {
                return;
            }
            Grip::Pad
        } else if self.lock.target() == 0.0 {
            Grip::Lock {
                from: self.lock.value(),
            }
        } else if y < 52.0 && !memory.busy() {
            Grip::Pull {
                from: self.pull.value(),
                part: None,
            }
        } else if self.opened() {
            if y > HEIGHT - EDGE {
                Grip::App
            } else if self.overview() {
                if memory.down(finger, x, y, time) {
                    return;
                }
                Grip::Cards {
                    card: self.card_at(x, y),
                    up: None,
                }
            } else {
                memory.down(finger, x, y, time);
                return;
            }
        } else if self.home.is_open() {
            // Only the folder can be touched. From the edge, a finger closes it.
            if y > HEIGHT - EDGE {
                memory.focus = None;
                self.home.shut(false);
            } else {
                memory.down(finger, x, y, time);
            }
            return;
        } else if y > HEIGHT - EDGE {
            Grip::Rise
        } else if memory.down(finger, x, y, time) {
            self.on_icon = Some((finger, x, y, time));
            return;
        } else {
            Grip::Home
        };
        // Catch a moving thing where it is.
        match grip {
            // With a passcode, it is the keypad that comes with the finger, and not what is behind.
            Grip::Lock { .. } if system.passcode.is_some() => {}
            Grip::Lock { from } => self.lock.hold(from),
            Grip::Pull { from, .. } => self.pull.hold(from),
            Grip::Find { from, .. } => self.search.hold(from),
            Grip::App | Grip::Cards { .. } => {
                memory.let_go(time);
                let app = matches!(grip, Grip::App);
                for (i, window) in self.windows.iter_mut().enumerate() {
                    if app && i != self.front && window.stays() && window.is_out() {
                        window.open.jump(0.0); // it comes in again if the finger wants it
                    }
                    let now = (window.place.value(), window.lift.value(), window.y.value());
                    window.from = now;
                }
            }
            _ => {}
        }
        let (mut vx, mut vy) = (VelocityTracker::new(), VelocityTracker::new());
        vx.add(time, f64::from(x));
        vy.add(time, f64::from(y));
        self.touch = Some(Touch {
            finger,
            x0: x,
            y0: y,
            since: time,
            moved: false,
            grip,
            vx,
            vy,
        });
    }

    fn card_at(&self, x: f32, y: f32) -> Option<usize> {
        let back = (1.0, (WIDTH / 2.0, HEIGHT / 2.0));
        self.row
            .iter()
            .copied()
            .find(|&i| self.shape(i, back).0.contains(x, y))
    }

    pub fn moved(
        &mut self,
        memory: &mut Memory,
        system: &mut System,
        finger: usize,
        (x, y): (f32, f32),
        time: f64,
    ) {
        if memory.moved(finger, x, y, time) {
            let started = self.on_icon.filter(|on| on.0 == finger);
            let Some((_, x0, y0, since)) = started.filter(|_| memory.give_up(finger, x, y)) else {
                return;
            };
            self.on_icon = None;
            if self.touch.is_none() && !self.opened() && self.lock.target() == 1.0 {
                let (mut vx, mut vy) = (VelocityTracker::new(), VelocityTracker::new());
                vx.add(since, f64::from(x0));
                vy.add(since, f64::from(y0));
                self.touch = Some(Touch {
                    finger,
                    x0,
                    y0,
                    since,
                    moved: true,
                    grip: Grip::Home,
                    vx,
                    vy,
                });
            }
        }
        let Some(touch) = &mut self.touch else {
            return;
        };
        if touch.finger != finger {
            return;
        }
        touch.vx.add(time, f64::from(x));
        touch.vy.add(time, f64::from(y));
        let (mx, my) = (f64::from(x - touch.x0), f64::from(y - touch.y0));
        touch.moved |= mx.hypot(my) > 9.0;
        let moved = touch.moved;
        match touch.grip {
            Grip::Lock { .. } if system.passcode.is_some() => {
                self.pad.hold(past(-my / LOCK_TRAVEL * 1.3, 0.1).max(0.0));
            }
            Grip::Lock { from } => self.lock.hold(past(from - my / LOCK_TRAVEL, 0.2)),
            Grip::Pull { from, part } => {
                if let Some(Part::Toggle(i)) = part
                    && moved
                {
                    self.controls.press(i, false);
                }
                self.pull.hold(past(from + my / PULL_TRAVEL, 0.2).max(0.0));
            }
            Grip::Slide { from } => {
                self.controls.slide(from, mx);
                system.brightness = self.controls.brightness();
            }
            Grip::App => self.pull_app(mx, my),
            Grip::Cards { card, up } if moved => {
                let up = up.unwrap_or(card.is_some() && my.abs() > mx.abs());
                touch.grip = Grip::Cards { card, up: Some(up) };
                if let Some(i) = card.filter(|_| up) {
                    let window = &mut self.windows[i];
                    // Down leads nowhere.
                    let to = window.from.2 + my;
                    window
                        .y
                        .hold(if to > 0.0 { rubber_band(to, 90.0) } else { to });
                } else {
                    self.push_row(mx, f64::from(STEP) * (1.0 - SHRINK));
                }
            }
            Grip::Home if my > 14.0 && my > mx.abs() => {
                touch.y0 = y;
                touch.grip = Grip::Pull {
                    from: self.pull.value(),
                    part: None,
                };
                self.pull.hold(self.pull.value());
            }
            Grip::Home if -my > 14.0 && -my > mx.abs() => {
                touch.y0 = y;
                let from = self.search.value();
                touch.grip = Grip::Find { from, edge: false };
                self.search.hold(from);
            }
            Grip::Find { from, edge } => {
                let way = if edge { -my.abs() } else { -my };
                self.search.hold(past(from + way / TRAVEL, 0.1).max(0.0));
            }
            Grip::Home if mx.abs() > 12.0 && mx.abs() > my.abs() => {
                touch.x0 = x;
                touch.grip = Grip::Pages {
                    from: self.home.page(),
                };
            }
            Grip::Pages { from } => self.home.swipe(system, from, mx),
            Grip::Rise if !self.row.is_empty() => {
                let near = part(-my as f32, 0.0, RISE);
                self.rise.hold(f64::from(near));
                if near == 1.0 {
                    self.rise.release(0.0);
                    self.touch = None;
                    self.show_cards();
                    memory.feels.push(Feel::Tick);
                }
            }
            _ => {}
        }
    }

    /// Moves all open apps sideways with a finger.
    fn push_row(&mut self, mx: f64, step: f64) {
        let first = self.row.first().map_or(0.0, |&i| self.windows[i].from.0);
        let last = self.row.last().map_or(0.0, |&i| self.windows[i].from.0);
        let by = mx / step;
        // Beyond the first and the last one there is nothing.
        let by = if first + by > 0.0 {
            -first + rubber_band(first + by, 0.6)
        } else if last + by < 0.0 {
            -last + rubber_band(last + by, 0.6)
        } else {
            by
        };
        for &i in &self.row {
            let window = &mut self.windows[i];
            if window.stays() {
                window.place.hold(window.from.0 + by);
            }
        }
    }

    /// The bottom edge of the app stays under the finger, and all others come along.
    fn pull_app(&mut self, mx: f64, my: f64) {
        let front = self.position(self.front).unwrap_or(0) as f64;
        let now = {
            let window = &self.windows[self.front];
            (
                window.from.0,
                window.from.1,
                window.from.2,
                window.open.value(),
                window.lift.value(),
            )
        };
        for (at, &i) in self.row.iter().enumerate() {
            let window = &mut self.windows[i];
            if i == self.front {
                if now.3 < 1.0 {
                    window.open.hold(now.3);
                    window.open.set_target(1.0);
                }
            } else if !window.stays() {
                window.from = (now.0 + at as f64 - front, now.1, 0.0);
                if window.open.value() == 0.0 {
                    window.place.jump(window.from.0);
                    window.lift.jump(now.4);
                    window.aside.jump(1.0);
                    window.y.jump(0.0);
                    if window.is_out() {
                        window.open.jump(1.0);
                        window.aside.set_target(0.0);
                    }
                }
            }
        }
        let wanted = now.1 - my / LIFT;
        let lift = past(wanted, 0.5);
        self.push_row(mx, f64::from(STEP) * (1.0 - SHRINK * lift.clamp(0.0, 1.0)));
        for &i in &self.row {
            let window = &mut self.windows[i];
            if !window.stays() {
                continue;
            }
            window.lift.hold(lift);
            // Once it is a card, it goes on upwards.
            let more = (wanted - 1.0).max(0.0) * LIFT;
            window.y.hold(window.from.2 - more * 0.75);
        }
    }

    pub fn up(
        &mut self,
        memory: &mut Memory,
        system: &mut System,
        finger: usize,
        time: f64,
        cancelled: bool,
    ) {
        self.on_icon.take_if(|on| on.0 == finger);
        if memory.up(finger, time, cancelled) {
            return;
        }
        if self
            .touch
            .as_ref()
            .is_none_or(|touch| touch.finger != finger)
        {
            return;
        }
        let Some(touch) = self.touch.take() else {
            return;
        };
        let (vx, vy) = if cancelled {
            (0.0, 0.0)
        } else {
            (touch.vx.velocity(time), touch.vy.velocity(time))
        };
        let tapped = !touch.moved && !cancelled;
        match touch.grip {
            Grip::Lock { .. } => {
                if tapped {
                    match self.corner(system, touch.x0, touch.y0) {
                        Some(place) => {
                            memory.feels.push(Feel::Click);
                            self.run(place, system);
                            return;
                        }
                        None => self.tap_nothing(system, (touch.x0, touch.y0), time),
                    }
                }
                if system.passcode.is_some() {
                    settle(&mut self.pad, -vy / LOCK_TRAVEL);
                    self.typed.clear();
                } else {
                    settle(&mut self.lock, -vy / LOCK_TRAVEL);
                }
            }
            Grip::Pad => {
                if tapped || vy > 200.0 {
                    self.then = None;
                    self.pad.set_target(0.0);
                }
            }
            Grip::Pull { from, part } => {
                if let Some(Part::Toggle(i)) = part {
                    self.controls.press(i, false);
                    if tapped {
                        memory.feels.push(Feel::Click);
                        match self.controls.toggle(system, i, (touch.x0, touch.y0)) {
                            Some(Request::Lock) => {
                                self.lock.set_target(0.0);
                                // It would be in front of the lock screen.
                                self.search.release(0.0);
                                self.search.set_target(0.0);
                                self.pull.release(0.0);
                                self.pull.set_target(0.0);
                                return;
                            }
                            request => system.requests.extend(request),
                        }
                    }
                }
                if tapped && part == Some(Part::Battery) && self.lock.target() == 1.0 {
                    self.settings("battery");
                } else if tapped {
                    self.pull.release(0.0);
                    let stay = part.is_some() && from > 0.5;
                    self.pull.set_target(f64::from(u8::from(stay)));
                    let on_pill =
                        self.pill.target() == 1.0 && pill().grow(9.0).contains(touch.x0, touch.y0);
                    if from < 0.5 && on_pill {
                        self.open(CLOCK);
                    }
                } else {
                    settle(&mut self.pull, vy / PULL_TRAVEL);
                }
            }
            Grip::Slide { .. } => {
                self.controls.let_go();
                system.brightness = self.controls.brightness();
            }
            Grip::App => self.let_app_go(memory, vx, vy, tapped),
            Grip::Cards { card, up } => {
                if tapped {
                    match card {
                        Some(i) => {
                            self.front = i;
                            self.arrange();
                            for window in &mut self.windows {
                                window.lift.set_target(0.0);
                            }
                        }
                        None => self.go_home(memory, 0.0),
                    }
                    return;
                }
                match card.filter(|_| up == Some(true)) {
                    Some(i) => {
                        let goes = self.windows[i].y.value() + project(vy, FLICK);
                        if goes < -170.0 && !cancelled {
                            memory.feels.push(Feel::Click);
                            self.close(i, vy);
                            if self.row.is_empty() {
                                self.windows[self.front].open.set_target(1.0);
                            }
                        } else {
                            self.windows[i].y.release(vy);
                            self.windows[i].y.set_target(0.0);
                        }
                    }
                    None => {
                        let speed = vx / (f64::from(STEP) * (1.0 - SHRINK));
                        self.choose(speed, 3.0);
                        self.release(speed, 0.0, 0.0);
                        self.arrange();
                    }
                }
            }
            Grip::Rise => self.rise.release(0.0),
            Grip::Find { .. } if tapped => {
                self.search.release(0.0);
                self.stop_search(memory);
            }
            Grip::Find { edge, .. } => {
                let speed = if edge { -vy.abs() } else { -vy };
                let was = self.search.target() == 1.0;
                settle(&mut self.search, speed / TRAVEL);
                if self.search.target() == 0.0 {
                    self.stop_search(memory);
                } else if !was {
                    self.begins = true;
                }
            }
            Grip::Pages { from } => self.home.let_go(system, from, vx),
            Grip::Home if tapped => self.tap_nothing(system, (touch.x0, touch.y0), time),
            Grip::Home => {}
        }
    }

    fn stop_search(&mut self, memory: &mut Memory) {
        self.search.set_target(0.0);
        self.begins = false;
        memory.focus = None;
    }

    /// Takes the app as the front one that a flick would bring to the middle.
    fn choose(&mut self, speed: f64, most: f64) {
        let now = self.windows[self.front].place.value();
        let goes = now + project(speed, FLICK).clamp(-most, most);
        let front = self.position(self.front).unwrap_or(0) as f64;
        let near = |i: &usize| {
            let place = self.position(*i).unwrap_or(0) as f64 - front;
            (place + goes).abs()
        };
        let best = self
            .row
            .iter()
            .copied()
            .min_by(|a, b| near(a).total_cmp(&near(b)));
        self.front = best.unwrap_or(self.front);
    }

    fn let_app_go(&mut self, memory: &mut Memory, vx: f64, vy: f64, tapped: bool) {
        let window = &self.windows[self.front];
        let (lift, place) = (window.lift.value(), window.place.value());
        let was_cards = window.lift.target() == 1.0;
        let step = f64::from(STEP) * (1.0 - SHRINK * lift.clamp(0.0, 1.0));
        let sideways = vx.abs() > vy.abs() * 1.1 && vx.abs() > 160.0 || place.abs() > 0.45;
        self.release(vx / step, -vy / LIFT, vy.min(0.0) * 0.4);
        // An app that was caught while it opened goes on with that.
        self.windows[self.front].open.release(0.0);
        self.windows[self.front].open.set_target(1.0);
        for &i in &self.row {
            self.windows[i].y.set_target(0.0);
        }
        let to = if tapped {
            f64::from(u8::from(was_cards))
        } else if vy < -420.0 && !sideways || was_cards && lift > 1.1 {
            self.go_home(memory, vy / 900.0);
            return;
        } else if lift > 0.34 && vy < 260.0 && (!sideways || lift > 0.7) {
            memory.focus = None;
            memory.feels.push(Feel::Tick);
            1.0
        } else {
            0.0
        };
        if !tapped {
            self.choose(vx / step, 0.9);
        }
        if to == 1.0 {
            self.show_cards();
        } else {
            let window = &mut self.windows[self.front];
            window.leaves = false;
            window.aside.set_target(0.0);
            window.open.set_target(1.0);
            self.arrange();
            for &i in &self.row {
                self.windows[i].lift.set_target(0.0);
            }
        }
        if self.windows[self.front].place.target() != place && to == 0.0 {
            memory.focus = None;
        }
    }

    /// A finger that rests on the tile of Wi-Fi or Bluetooth opens the page about it.
    fn held_tile(&mut self, ui: &mut Ui) {
        let Some(touch) = &self.touch else {
            return;
        };
        let Grip::Pull {
            from: 0.5..,
            part: Some(part),
        } = touch.grip
        else {
            return;
        };
        let page = match part {
            Part::Toggle(controls::WIFI) => "wifi",
            Part::Toggle(controls::BLUETOOTH) => "bluetooth",
            Part::Toggle(controls::SAVER) | Part::Battery => "battery",
            _ => return,
        };
        if touch.moved || self.lock.target() == 0.0 {
            return;
        }
        ui.keep_moving(); // it has to notice when the time is up
        if ui.now() - touch.since < HOLD {
            return;
        }
        self.touch = None;
        if let Part::Toggle(tile) = part {
            self.controls.press(tile, false);
        }
        self.settings(page);
        ui.feel(Feel::Click);
    }

    /// Opens a page of the settings.
    fn settings(&mut self, page: &str) {
        self.pull.release(0.0);
        self.pull.set_target(0.0);
        self.apps[SETTINGS].visit(page);
        self.open(SETTINGS);
    }

    // Drawing

    /// The frame of an app on the screen, its corners, and how much larger than an icon it is.
    fn shape(&self, i: usize, (back, center): (f32, (f32, f32))) -> (Rect, f32) {
        let window = &self.windows[i];
        let open = window.open.value() as f32;
        let a = open.clamp(0.0, 1.0);
        let lift = window.lift.value() as f32;
        let place = window.place.value() as f32;
        let icon = if self.calm {
            // It comes where it stays, and only fades.
            Rect::new(0.0, 0.0, WIDTH, HEIGHT).scaled(0.94, (WIDTH / 2.0, HEIGHT / 2.0))
        } else {
            self.home.icon(i, self.tile.0).scaled(back, center)
        };
        let (beside, size) = window.beside();
        let (cx, cy) = icon.center();
        let w = lerp(icon.w, WIDTH * size, open).max(20.0);
        let h = lerp(icon.h, HEIGHT * size, open).max(20.0);
        let x = lerp(cx, WIDTH / 2.0 + beside, open);
        let y = lerp(cy, HEIGHT / 2.0 + window.y.value() as f32, open);
        // Square corners only when it fills the screen.
        let apart = part(place.abs(), 0.0, 0.06).max(part(lift, 0.0, 0.10));
        let round = lerp(
            if self.calm {
                44.0
            } else {
                self.tile.1 * icon.w / self.tile.0
            },
            44.0 * size,
            part(a, 0.0, 0.6),
        );
        let radius = round * (1.0 - part(a, 0.97, 1.0) * (1.0 - apart));
        (Rect::new(x - w / 2.0, y - h / 2.0, w, h), radius)
    }

    /// How much an app covers of the top of the screen. Two side by side count together.
    fn covered(&self) -> f32 {
        let covers = |window: &Window| {
            let open = (window.open.value() as f32).clamp(0.0, 1.0);
            let beside = (window.place.value() as f32).abs().min(1.0);
            open * (1.0 - beside) * (1.0 - part(window.lift.value() as f32, 0.02, 0.12))
        };
        self.windows.iter().map(covers).sum::<f32>().min(1.0)
    }

    /// How open the most open app is.
    fn most_open(&self) -> f32 {
        let open = |window: &Window| {
            let y = part(-window.y.value() as f32, 200.0, HEIGHT);
            window.open.value() as f32 * if window.gone { 1.0 - y } else { 1.0 }
        };
        self.windows.iter().map(open).fold(0.0, f32::max)
    }

    pub fn world(&mut self, p: &mut Painter, memory: &mut Memory, system: &mut System, t: Theme) {
        let ui = &mut Ui::new(p, memory, system, t, id("stage"), false);
        let blur = ui.system.blurs();
        let lock = self.lock.value() as f32;
        let pad = self.pad.value() as f32;
        // Both come in front of everything.
        let pull = self.pull.value().max(self.search.value()).clamp(0.0, 1.0) as f32;
        let l = lock.clamp(0.0, 1.0);
        let shown = ease(part(lock, 0.30, 1.0));
        let a = self.most_open().clamp(0.0, 1.0) * shown;
        let window = &self.windows[self.front];
        let (open, beside) = (window.open.value() as f32, window.place.value().abs());
        let cards = (window.lift.value() as f32).clamp(0.0, 1.0) * a;
        let near = self.rise.value() as f32;
        // There is nothing to see of the wallpaper behind an app that fills the screen.
        let fills = |window: &Window| {
            let away =
                window.place.value().abs() + window.lift.value().abs() + window.y.value().abs();
            window.open.value() >= 1.0 && away == 0.0
        };
        let covered = self.windows.iter().any(fills) && shown >= 1.0;
        let asks = pad.clamp(0.0, 1.0) * (1.0 - l);
        let dim = soon(a) * 0.20 + cards * 0.10 + asks * 0.30 + near * 0.05;
        if !covered {
            // Whatever comes in front pushes it a little farther away.
            let zoom = 1.13 - l * 0.05 - soon(a) * 0.05 - pull * 0.02;
            let waking = (1.0 - self.wake.value() as f32) * 0.10;
            // Without blur, home makes way, and it is enough if the wallpaper gets darker.
            let dim = if blur { 0.0 } else { dim * 1.5 };
            let tint = rgb(SHADE, (l * 0.10 + dim).min(0.6));
            ui.p.wallpaper(zoom + waking, tint);
        }

        // Home follows from below, and moves back when something is in front of it. Not farther than
        // this, because fast fingers aim at where the icons will be.
        let back = (1.0 - a * 0.07 - cards * 0.02 - near * 0.02) * (1.0 - pull * 0.05);
        let center = (WIDTH / 2.0, HEIGHT / 2.0);
        let rise = (lock - 1.0).max(0.0) * -120.0;
        // Out of focus, some of its colour stays behind the controls. In focus, it has to make way.
        let clear = if blur {
            (1.0 - part(cards, 0.2, 0.9)) * (1.0 - part(pull, 0.05, 0.5) * 0.75)
        } else {
            (1.0 - part(a, 0.55, 1.0)) * (1.0 - part(pull, 0.0, 0.42))
        };
        // Large writing would only be a smear behind what is written there.
        let written = 1.0 - part(pull, 0.05, 0.6);
        let opacity = if covered { 0.0 } else { shown * clear };
        // Icons can be touched as soon as an app begins to close, before they are seen.
        let least = if self.opened() { 0.0 } else { 0.0025 };
        ui.deaf =
            self.opened() || pull > 0.1 || self.alert.target() == 1.0 || self.lock.target() == 0.0;
        let mut tapped = None;
        ui.group((0.0, rise), back, center, opacity.max(least), |ui| {
            let front = (open != 0.0 && beside < 0.5).then_some((self.front, open));
            let windows = &self.windows;
            let away = |i: usize| windows[i].open.value().abs() > 0.002;
            tapped = self
                .home
                .show(ui, part(lock, 0.30, 1.0), written, front, away);
        });
        ui.deaf = false;
        if covered {
            self.home.shut(true);
        }

        if !covered && blur {
            // The look moves from the lock screen to what is behind it, and focuses there.
            let focuses = part(l, 0.0, 0.3) * (1.0 - ease(part(l, 0.3, 1.0)));
            // The strongest counts, and there is no edge where another one takes over.
            let strength = [
                lerp(BEHIND_APP, BEHIND_CARDS, cards) * soon(a),
                BEHIND_PAD * asks,
                UNLOCKING * focuses,
                1.2 * near,
            ];
            let strength = strength.iter().map(|s| s * s).sum::<f32>().sqrt();
            let tint = rgb(SHADE, dim);
            ui.p.veil(Behind::Apps, Veil { strength, tint });
        }
        if !covered && shown >= 1.0 {
            self.cover(ui.p, rise, (back, center));
        }
        self.lock_screen(ui, lock, pad);
        ui.group((0.0, rise), 1.0, center, shown, |ui| {
            // The front one last. Apps that close are in front of cards.
            let others = (0..ALL).filter(|&i| i != self.front);
            for i in others.chain([self.front]).collect::<Vec<_>>() {
                let open = self.windows[i].open.value() as f32;
                if open > 0.002 {
                    let come = if self.calm { part(open, 0.0, 0.8) } else { 1.0 };
                    ui.group((0.0, 0.0), 1.0, (0.0, 0.0), come, |ui| {
                        self.app(ui, i, (back, center), pull);
                    });
                }
            }
            self.close_all(ui, cards);
        });
        ui.scope = id("stage");
        self.names_folder |= self.home.is_naming();
        if self.names_folder {
            ui.front = true;
            if Keyboard::hides(ui) {
                ui.unfocus();
            }
            marking::show(ui);
            self.keyboard.show(ui);
            ui.front = false;
            self.names_folder = self.home.is_naming() || ui.memory.board.value() > 0.002;
        }
        if let Some(i) = tapped {
            self.open(i);
        }
        if !self.has_front() {
            self.status(ui);
        }
    }

    /// Leaves out what is behind the largest app.
    fn cover(&self, p: &mut Painter, rise: f32, back: (f32, (f32, f32))) {
        let mut largest = (0.0, Rect::default());
        for i in 0..ALL {
            let open = self.windows[i].open.value();
            // What fades lets through what is behind.
            if open <= 0.002 || self.calm && open < 0.995 {
                continue;
            }
            let (frame, radius) = self.shape(i, back);
            // Within this, its round corners cut nothing off.
            let inner = frame.grow(if radius > 0.5 {
                -radius * 0.4 - 2.0
            } else {
                0.0
            });
            let seen = |from: f32, size: f32, most: f32| (from + size).min(most) - from.max(0.0);
            let (w, h) = (
                seen(inner.x, inner.w, WIDTH),
                seen(inner.y + rise, inner.h, HEIGHT),
            );
            if w > 0.0 && h > 0.0 && w * h > largest.0 {
                largest = (w * h, Rect::new(inner.x, inner.y + rise, inner.w, inner.h));
            }
        }
        if largest.0 > 0.0 {
            p.cover(largest.1);
        }
    }

    fn lock_screen(&mut self, ui: &mut Ui, lock: f32, pad: f32) {
        let l = lock.clamp(0.0, 1.0);
        // It leaves upwards, the way the finger goes.
        let gone = part(lock, 0.08, 0.5);
        let from = (WIDTH / 2.0, 500.0);
        let clear = 1.0 - part(pad, 0.0, 0.6);
        let day = day(ui.system);
        ui.group(
            (0.0, -lock * 200.0 + (1.0 - self.wake.value() as f32) * 34.0),
            1.0 - l * 0.05,
            from,
            1.0 - gone,
            |ui| {
                let color = faded(FOAM, clear);
                ui.p.text(34.0, 252.0, &day, 21.0, MEDIUM, color, Align::Left);
                // The alarm that comes within a day.
                let wall = ui.system.wall.unwrap_or(0);
                let next = ui.system.alarms.next(wall);
                if let Some(next) = next.filter(|next| next - wall < 86_400) {
                    let x = 34.0 + ui.p.width(&day, 21.0, MEDIUM) + 26.0;
                    ui.p.icon(x, 245.0, icons::BELL, 19.0, color);
                    let text = time::minute(next, ui.system.long_hours);
                    ui.p.text(x + 14.0, 252.0, &text, 21.0, MEDIUM, color, Align::Left);
                }
                let message = fit(ui.p, &ui.system.taste.message, 17.0, MEDIUM, WIDTH - 68.0);
                let soft = faded(FOAM, 0.85 * clear);
                ui.p.text(34.0, 280.0, &message, 17.0, MEDIUM, soft, Align::Left);
                // What comes next is private in the same way as notices.
                let long = ui.system.long_hours;
                let tells = ui.system.taste.tells_locked && !ui.system.is_private(apps::CALENDAR);
                let next = ui.system.events.next_text(wall, long);
                if let Some((text, _)) = next.filter(|_| tells) {
                    let y = if message.is_empty() { 280.0 } else { 306.0 };
                    ui.p.icon(43.0, y - 6.0, icons::CALENDAR, 18.0, soft);
                    let text = fit(ui.p, &text, 17.0, MEDIUM, WIDTH - 98.0);
                    ui.p.text(60.0, y, &text, 17.0, MEDIUM, soft, Align::Left);
                }
                let soft = faded(FOAM, 0.75 * clear);
                let y = HEIGHT - 44.0;
                ui.p.text(
                    WIDTH / 2.0,
                    y,
                    "Swipe up to unlock",
                    16.0,
                    MEDIUM,
                    soft,
                    Align::Center,
                );
                self.corners(ui, clear);
                if pad > 0.002 {
                    self.ask(ui, pad);
                }
            },
        );
    }

    /// Two round shortcuts at the bottom of the lock screen.
    fn corners(&mut self, ui: &mut Ui, clear: f32) {
        let held = self
            .touch
            .as_ref()
            .filter(|touch| matches!(touch.grip, Grip::Lock { .. }) && !touch.moved);
        let held = held.and_then(|touch| self.corner(ui.system, touch.x0, touch.y0));
        for place in CORNERS..PLACES.len() {
            let shortcut = ui.system.shortcuts.of[place];
            let Some(icon) = shortcut.icon(ui.system) else {
                continue;
            };
            let key = nth(id("corner"), place);
            let down = ui.to(key, f32::from(u8::from(held == Some(place))), 0.12, 1.0);
            let lit = shortcut == Shortcut::Torch && ui.system.torch;
            let lit = ui.to(nth(key, 1), f32::from(u8::from(lit)), 0.2, 1.0);
            let (x, y) = corner(place);
            let size = CORNER * (1.0 - 0.08 * down);
            let r = Rect::new(x - size / 2.0, y - size / 2.0, size, size);
            let back = faded(FOAM, lerp(0.16, 0.95, lit.max(down * 0.2)) * clear);
            ui.p.shape(r, Look::paint(back, size / 2.0));
            let color = mix(FOAM, rgb(0x0A222C, 1.0), lit);
            ui.p.icon(x, y, icon, 25.0, faded(color, clear));
        }
    }

    fn ask(&mut self, ui: &mut Ui, pad: f32) {
        let come = ease(pad.clamp(0.0, 1.0));
        let deaf = ui.deaf;
        ui.deaf |= self.pad.target() == 0.0;
        ui.group((0.0, (1.0 - pad) * 130.0), 1.0, (0.0, 0.0), come, |ui| {
            if self.passcode(ui, FOAM, 0.16) {
                self.pad.set_target(0.0);
                self.lock.set_target(1.0);
                // It counts for what comes next, too.
                self.cleared = self.opened().then_some(self.front);
                self.passed = self.then.as_ref().map(|then| then.0);
                ui.system.visit = self.then.take();
            }
        });
        ui.deaf = deaf;
    }

    /// Dots and keys for the passcode. True once it was typed.
    fn passcode(&mut self, ui: &mut Ui, ink: petrel_render::Color, fill: f32) -> bool {
        let x = WIDTH / 2.0;
        let key = nth(controls::PAD, 1);
        let long = ui.system.passcode.as_ref().map_or(4, String::len);
        ui.p.text(x, 296.0, "Passcode", 19.0, MEDIUM, ink, Align::Center);
        controls::dots(ui, key, (x, 334.0), (self.typed.len(), long), ink);
        let wait = self.barred - ui.now();
        if wait > 0.0 {
            ui.each_second();
            let text = format!("Too many tries. Wait {}", time_left(wait));
            let soft = faded(ink, 0.8);
            ui.p.text(x, 366.0, &text, 15.0, MEDIUM, soft, Align::Center);
        }
        let free = ui.to(nth(key, 98), f32::from(u8::from(wait <= 0.0)), 0.3, 1.0);
        let mut pressed = Vec::new();
        ui.group((0.0, 0.0), 1.0, (0.0, 0.0), lerp(0.55, 1.0, free), |ui| {
            pressed = controls::pad(ui, controls::PAD, 382.0, faded(ink, fill), ink);
        });
        // Its keys still catch fingers, which would put it away otherwise.
        for key in pressed.into_iter().filter(|_| wait <= 0.0) {
            match key {
                '<' => {
                    self.typed.pop();
                }
                digit if self.typed.len() < long => self.typed.push(digit),
                _ => {}
            }
        }
        if self.typed.len() < long {
            return false;
        }
        let typed = std::mem::take(&mut self.typed);
        if ui.system.passcode.as_ref() == Some(&typed) {
            (self.wrong, self.barred) = (0, 0.0);
            return true;
        }
        self.wrong += 1;
        if self.wrong >= TRIES {
            // Half a minute, and twice as long after every other wrong one.
            let more = (self.wrong - TRIES).min(5);
            self.barred = ui.now() + 30.0 * f64::from(1 << more);
        }
        ui.feel(Feel::Heavy);
        ui.kick(nth(key, 99), 1100.0);
        false
    }

    /// What an app that asks for the passcode shows until it was typed, also as a card.
    fn locked_app(&mut self, ui: &mut Ui, i: usize, info: &apps::Face) {
        let t = ui.theme;
        let all = Rect::new(0.0, 0.0, WIDTH, HEIGHT);
        ui.p.shape(all, Look::paint(t.paper, 0.0));
        ui.hot(id("cover"), all, Kind::Wall);
        let (x, y) = (WIDTH / 2.0, 176.0);
        let tile = Rect::new(x - 32.0, y - 32.0, 64.0, 64.0);
        let skin = apps::skin(ui.system, info, tile.w, false);
        apps::tile(ui.p, info, tile, skin, 1.0);
        let text = format!("{} is locked", info.name);
        let text = fit(ui.p, &text, 19.0, MEDIUM, WIDTH - 60.0);
        ui.p.text(x, 248.0, &text, 19.0, MEDIUM, t.soft, Align::Center);
        let asks = i == self.front && !self.overview();
        let come = ui.to(id("cover pad"), f32::from(u8::from(asks)), 0.24, 1.0);
        ui.group((0.0, 0.0), 1.0, (0.0, 0.0), come, |ui| {
            if self.passcode(ui, t.ink, 0.08) {
                self.cleared = Some(i);
                ui.feel(Feel::Click);
            }
        });
    }

    #[cfg(test)]
    pub fn is_cleared(&self, app: usize) -> bool {
        self.cleared == Some(app)
    }

    /// An open app is its icon, only larger.
    fn app(&mut self, ui: &mut Ui, i: usize, back: (f32, (f32, f32)), pull: f32) {
        let (frame, radius) = self.shape(i, back);
        let window = &self.windows[i];
        let a = (window.open.value() as f32).clamp(0.0, 1.0);
        let lift = window.lift.value() as f32;
        let out = frame.x >= WIDTH || frame.x + frame.w <= 0.0 || frame.y + frame.h <= 0.0;
        if out {
            return;
        }
        let front = i == self.front;
        let rests = window.place.value().abs() < 0.08 && lift < 0.04;
        let ready = front && a > 0.6 && window.open.target() == 1.0 && rests;
        let hidden = self.alert.target() == 1.0 || self.menu.target() == 1.0;
        let locked = self.lock.target() == 0.0 || hidden;
        let page = ease(part(a, 0.04, 0.34));
        if radius > 0.5 {
            let dark = rgb(0x02090D, 0.45 * part(a, 0.0, 0.3));
            ui.p.shadow_around(frame, radius, 24.0, dark);
        }
        let Some(info) = apps::face(ui.system, i) else {
            return;
        };
        let theme = ui.theme;
        let tile = apps::color(ui.system, &info);
        let wide = self.tile.0;
        let color = mix(tile, theme.paper, page);
        ui.p.shape(frame, Look::paint(color, radius));
        let (x, y) = frame.center();
        ui.group(
            (0.0, 0.0),
            frame.w / wide,
            (x, y),
            if self.calm {
                0.0
            } else {
                1.0 - part(a, 0.02, 0.26)
            },
            |ui| {
                if info.stamp.is_some() {
                    let r = Rect::new(x - wide / 2.0, y - wide / 2.0, wide, wide);
                    info.picture(ui.p, r, radius * wide / frame.w);
                } else {
                    ui.p.icon(x, y, info.icon, wide / 2.0, FOAM);
                }
            },
        );
        ui.scope = scope(i);
        ui.deaf = !ready || pull > 0.05 || locked;
        ui.front = front;
        ui.rounded(frame, radius, |ui| {
            let size = frame.w / WIDTH;
            ui.group((frame.x, frame.y), size, (0.0, 0.0), page, |ui| {
                let hides = ui.system.is_private(i) && self.cleared != Some(i);
                let covers = ui.to(id("covers"), f32::from(u8::from(hides)), 0.24, 1.0);
                if hides && front {
                    ui.memory.focus = None;
                }
                if covers < 0.998 && !hides {
                    self.apps[i].show(ui);
                }
                if covers > 0.002 {
                    ui.group((0.0, 0.0), 1.0, (0.0, 0.0), covers, |ui| {
                        self.locked_app(ui, i, &info)
                    });
                }
                if front {
                    if Keyboard::hides(ui) {
                        ui.unfocus();
                    }
                    marking::show(ui);
                    self.keyboard.show(ui);
                }
            });
        });
        ui.scope = id("stage");
        ui.deaf = false;
        ui.front = false;
        let named = part(lift, 0.55, 1.0) * a;
        if named > 0.0 {
            let tile = Rect::new(frame.x + 6.0, frame.y - 40.0, 28.0, 28.0);
            let skin = apps::skin(ui.system, &info, tile.w, false);
            apps::tile(ui.p, &info, tile, skin, named);
            let y = tile.center().1;
            let name = fit(ui.p, &info.name, 16.0, BOLD, frame.w - 60.0);
            let ink = faded(FOAM, named);
            ui.p.text(tile.x + 37.0, y + 5.5, &name, 16.0, BOLD, ink, Align::Left);
        }
    }

    fn close_all(&mut self, ui: &mut Ui, cards: f32) {
        if cards < 0.02 {
            return;
        }
        ui.deaf = !self.overview();
        let r = Rect::new(WIDTH / 2.0 - 66.0, 762.0, 132.0, 50.0);
        let come = ease(part(cards, 0.5, 1.0));
        ui.theme = Theme::new(1.0, ui.theme.accent);
        let key = id("close all");
        let mut all = false;
        ui.group((0.0, (1.0 - come) * 40.0), 1.0, (0.0, 0.0), come, |ui| {
            all = ui.button(key, r, "Close all", Style::Quiet);
        });
        if all {
            // One after the other, but all in the air at the same time.
            for (at, i) in self.row.clone().into_iter().rev().enumerate() {
                self.close(i, -900.0 - at as f64 * 420.0);
            }
        }
        ui.deaf = false;
    }

    /// Whether something is in front of everything else.
    pub fn has_front(&self) -> bool {
        self.pull.value() > 0.001
            || self.search.value() > 0.001
            || self.alert.value() > 0.002
            || self.menu.value() > 0.002
    }

    /// The controls and messages, over a blurred picture of the rest.
    pub fn front(&mut self, p: &mut Painter, memory: &mut Memory, system: &mut System, t: Theme) {
        let ui = &mut Ui::new(p, memory, system, t, id("front"), false);
        self.held_tile(ui);
        let pull = self.pull.value() as f32;
        let menu = (self.menu.value() as f32).clamp(0.0, 1.0);
        let search = (self.search.value() as f32).clamp(0.0, 1.0);
        let q = pull.clamp(0.0, 1.0).max(menu).max(search);
        // White pages need more shade than the wallpaper does.
        let shade = lerp(0.40, 0.66, self.covered());
        let shade = if ui.system.blurs() {
            shade
        } else {
            shade + 0.2
        };
        let near = soon(q);
        let veil = Veil {
            strength: near * BEHIND_FRONT,
            tint: rgb(0x04161E, near * shade),
        };
        ui.p.veil(Behind::Front, veil);
        if search > 0.001 {
            self.searching(ui, search, pull);
        }
        if pull > 0.001 {
            let day = day(ui.system);
            self.controls.draw(ui.p, pull, &day);
        }
        self.status(ui);
        self.power_menu(ui, menu);
        self.ring(ui);
    }

    /// The page that searches comes from below, and makes way for the controls.
    fn searching(&mut self, ui: &mut Ui, search: f32, pull: f32) {
        let free = self.alert.target() == 0.0 && self.menu.target() == 0.0;
        let free = free && self.lock.target() == 1.0;
        let open = self.search.target() == 1.0 && self.pull.target() == 0.0 && free;
        let accent = ui.theme.accent;
        let theme = std::mem::replace(&mut ui.theme, Theme::new(1.0, accent));
        ui.deaf = !open || pull > 0.1;
        ui.front = true;
        if std::mem::take(&mut self.begins) {
            self.find.open(ui);
        }
        let come = ease(part(search, 0.1, 0.9)) * (1.0 - part(pull, 0.0, 0.4));
        let mut goal = None;
        ui.group((0.0, (1.0 - search) * 120.0), 1.0, (0.0, 0.0), come, |ui| {
            goal = self.find.show(ui, &self.apps);
        });
        if Keyboard::hides(ui) {
            ui.unfocus();
        }
        marking::show(ui);
        self.keyboard.show(ui);
        (ui.front, ui.deaf, ui.theme) = (false, false, theme);
        if goal.is_some() {
            ui.unfocus();
            self.search.set_target(0.0);
            ui.system.visit = goal;
        }
    }

    /// The buttons come out of the edge where the power key is, one after the other.
    fn power_menu(&mut self, ui: &mut Ui, menu: f32) {
        if menu < 0.002 {
            return;
        }
        let open = self.menu.target() == 1.0;
        ui.deaf = !open || self.alert.target() == 1.0;
        let all = id("power menu");
        let screen = Rect::new(0.0, 0.0, WIDTH, HEIGHT);
        ui.hot_unseen(nth(all, 8), screen, Kind::Wall);
        let mut close = ui.tap(nth(all, 9), screen);
        ui.theme = Theme::new(1.0, ui.theme.accent);
        let record = match ui.system.film.wanted {
            true => "Stop recording",
            false => "Record screen",
        };
        let buttons = [
            ("Power off", icons::POWER, Style::Alert),
            ("Restart", icons::RESTART, Style::Accent),
            ("Lock", icons::LOCK, Style::Quiet),
            (record, icons::RECORD, Style::Quiet),
        ];
        let count = if ui.system.film.can { 4 } else { 3 };
        for (i, (label, icon, style)) in buttons.into_iter().enumerate().take(count) {
            let wanted = if open { 1.0 } else { 0.0 };
            let response = 0.32 + 0.07 * i as f64;
            let come = ui.from(nth(all, 20 + i), 0.0, wanted, response, 0.8);
            let y = 312.0 + 112.0 * i as f32;
            let x = WIDTH - 66.0;
            let off = ((1.0 - come) * 190.0, 0.0);
            let opacity = part(come, 0.0, 0.5) * part(menu, 0.0, 0.4);
            let mut tapped = false;
            ui.group(off, 1.0, (x, y), opacity, |ui| {
                let line = Rect::new(150.0, y - 44.0, WIDTH - 150.0, 88.0);
                let at = (x - 60.0, y + 7.0);
                ui.p.text(at.0, at.1, label, 20.0, BOLD, FOAM, Align::Right);
                tapped = ui.tap(nth(all, 40 + i), line);
                tapped |= ui.round(nth(all, i), (x, y), 84.0, icon, style);
            });
            if tapped {
                close = true;
                match [Request::PowerOff, Request::Restart, Request::Lock].get(i) {
                    Some(&request) => ui.system.requests.push(request),
                    None => ui.system.film.toggle(),
                }
            }
        }
        if close {
            self.menu.set_target(0.0);
        }
        ui.deaf = false;
    }

    /// The timer is over, or it is time to get up.
    fn ring(&mut self, ui: &mut Ui) {
        let come = self.alert.value() as f32;
        if come < 0.002 {
            return;
        }
        let mut swing = 0.0;
        let bell = ui.system.bell();
        if let Some((_, since)) = bell {
            let time = (ui.now() - since) as f32;
            // The bell swings about once a second, and rests in between.
            let beat = (time * 1.1).fract();
            swing = (beat * 30.0).sin() * (1.0 - part(beat, 0.0, 0.55));
            if beat < (ui.dt() * 1.1) as f32 {
                ui.feel(Feel::Heavy);
            }
        }
        let y = 14.0 - (1.0 - come) * 190.0;
        let r = Rect::new(MARGIN - 6.0, y, WIDTH - MARGIN * 2.0 + 12.0, 132.0);
        ui.p.shadow(r, 34.0, 26.0, rgb(0x02090D, 0.45));
        ui.p.shape(r, Look::glass(rgb(0x0C2933, 0.72), 34.0, Glass::Own(5.0)));
        let (icon, title) = match self.bell {
            Bell::Timer => (icons::HOURGLASS, "The timer is over".to_owned()),
            Bell::Alarm(minute) => {
                let (time, long) = (i64::from(minute) * 60, ui.system.long_hours);
                let half = if long { "" } else { time::half(time) };
                let text = format!("It is {}{half}", time::minute(time, long));
                (icons::BELL, text)
            }
        };
        let (x, y) = (r.x + 40.0 + swing * 4.0, r.y + 40.0);
        ui.p.icon(x, y, icon, 30.0, crate::ALERT);
        let (x, y) = (r.x + 68.0, r.y + 47.0);
        ui.p.text(x, y, &title, 20.0, BOLD, FOAM, Align::Left);
        let button = Rect::new(r.x + 14.0, r.y + 70.0, r.w - 28.0, 48.0);
        if self.bell == Bell::Timer {
            if ui.button(id("stop"), button, "Stop", Style::Accent) && bell.is_some() {
                ui.system.timer = Timer::Off;
            }
            return;
        }
        let half = (button.w - 10.0) / 2.0;
        let left = Rect::new(button.x, button.y, half, button.h);
        let right = Rect::new(button.x + half + 10.0, button.y, half, button.h);
        let dark = Theme::new(1.0, ui.theme.accent);
        let theme = std::mem::replace(&mut ui.theme, dark);
        if ui.button(id("later"), left, "In 10 minutes", Style::Quiet) {
            ui.system.alarms.put_off(ui.system.wall);
        }
        ui.theme = theme;
        if ui.button(id("stop"), right, "Stop", Style::Accent) {
            ui.system.alarms.stop();
        }
    }

    /// The time is one object: large on the lock screen, small in the corner, large again above the
    /// controls.
    fn status(&self, ui: &mut Ui) {
        let lock = self.lock.value() as f32;
        let q = (self.pull.value() as f32).max(0.0);
        let l = ease(lock.clamp(0.0, 1.0));
        let c = ease(q.min(1.0));
        let pad = ease((self.pad.value() as f32).clamp(0.0, 1.0)) * (1.0 - l);
        let a = self.covered() * l;
        let in_app = part(a, 0.55, 0.95) * (1.0 - part(q, 0.0, 0.35));
        // The game has a sky of its own.
        let ink = if APPS.get(self.front).is_some_and(|app| app.name == "Glide") {
            FOAM
        } else {
            mix(INK, FOAM, ui.theme.dark)
        };
        let color = mix(FOAM, ink, in_app);
        // Sizes change evenly to the eye when they change by the same factor.
        let big = 124.0 * (15.5_f32 / 124.0).powf(l) * (1.0 - pad * 0.28);
        let size = big * (64.0 / big).powf(c);
        let base = lerp(
            lerp(208.0 - pad * 26.0, 34.0, l) + (lock.min(0.0) * -60.0),
            142.0,
            c,
        );
        let x = lerp(lerp(30.0, 28.0, l), 26.0, c);
        let rise = (1.0 - self.wake.value() as f32) * 22.0 * (1.0 - l);
        let at = (x, base + rise + (q - 1.0).max(0.0) * 60.0);
        if let Some(wall) = ui.system.wall {
            let text = time::minute(wall, ui.system.long_hours);
            ui.group(at, size / 64.0, (0.0, 0.0), 1.0, |ui| {
                // The letters of the lock screen become those of everything else on the way.
                let (_, face, much) = CLOCKS[ui.system.taste.clock];
                let t = if face == HEAVY {
                    1.0
                } else {
                    part(l, 0.28, 0.46)
                };
                if t < 1.0 {
                    let size = 64.0 * lerp(much, 1.0, l);
                    let color = faded(color, 1.0 - t);
                    ui.p.text(0.0, 0.0, &text, size, face, color, Align::Left);
                }
                if t > 0.0 {
                    ui.p.text(0.0, 0.0, &text, 64.0, HEAVY, faded(color, t), Align::Left);
                }
            });
        }
        let mut right = WIDTH - 28.0;
        if let Some(charge) = ui.system.charge {
            let percent = ui.system.taste.percent;
            let saves = ui.system.saver.on;
            right = battery(ui, right, charge, color, percent, saves) - 14.0;
        }
        let radio = &ui.system.wifi;
        if let Link::Joined { bars, .. } = radio.link
            && radio.present
            && radio.on
        {
            let bars = ui.to(id("wifi bars"), f32::from(bars), 0.3, 1.0);
            for (i, wave) in icons::WAVES.into_iter().enumerate() {
                let lit = (bars.max(1.0) - i as f32).clamp(0.0, 1.0);
                let [r, g, b, a] = color;
                let color = [r, g, b, a * lerp(0.3, 1.0, lit)];
                ui.p.icon(right - 10.0, 28.0, wave, 20.0, color);
            }
            right -= 20.0 + 10.0;
        }
        if !self.frames.is_empty() {
            // The sign of a timer needs the place in the middle.
            let y = lerp(34.0, 54.0, (self.pill.value() as f32).clamp(0.0, 1.0));
            let right = lerp(
                right,
                WIDTH - 28.0,
                (self.pill.value() as f32).clamp(0.0, 1.0),
            );
            ui.p.text(right, y, &self.frames, 14.0, BOLD, color, Align::Right);
        }
        self.sign(ui, q, color, in_app);
        let bar = Rect::new(WIDTH / 2.0 - 68.0, HEIGHT - 15.0, 136.0, 5.0);
        ui.p.shape(bar, Look::paint(faded(color, 0.85 * l), 2.5));
    }

    /// The timer or the stopwatch, while it runs and its app is not in front.
    fn sign(&self, ui: &mut Ui, q: f32, color: petrel_render::Color, in_app: f32) {
        let come = self.pill.value() as f32 * (1.0 - part(q, 0.0, 0.3));
        if come < 0.01 {
            return;
        }
        ui.each_second();
        let now = ui.now();
        let (icon, text) = match ui.system.timer_left(now) {
            Some(left) => (icons::HOURGLASS, time_left(left)),
            None => {
                let elapsed = ui.system.stopwatch.elapsed(now).floor();
                (icons::CLOCK, time_left(elapsed))
            }
        };
        let r = pill_for(ui.p, &text);
        let fill = mix(rgb(0x04161E, 0.42), faded(color, 0.10), in_app);
        ui.group(
            (0.0, (come - 1.0) * 30.0),
            come.max(0.1),
            r.center(),
            come.min(1.0),
            |ui| {
                ui.p.shape(r, Look::paint(fill, r.h / 2.0));
                let y = r.center().1;
                ui.p.icon(r.x + 18.0, y, icon, 15.0, color);
                ui.digits(r.x + 31.0, y + 5.0, &text, 14.5, color, Align::Left);
            },
        );
    }

    // For pictures

    pub fn pose(&mut self, name: &str, memory: &mut Memory, system: &mut System) -> bool {
        // How far a movement has come, if the name says so.
        let (name, far) = match name.split_once('@') {
            Some((name, far)) => (name, far.parse().ok()),
            None => (name, None),
        };
        let app = match name {
            "clock" | "stopwatch" | "timer" | "alarm" | "alarm-edit" => Some(0),
            "notes" | "writing" | "locked-app" => Some(1),
            "draw" => Some(2),
            "settings" | "display" | "look" | "looks" | "tiles" | "wallpaper" | "movement"
            | "access" | "private" | "telling" | "gestures" | "shortcut" | "locking"
            | "passcode" | "time" | "wifi" | "wifi-password" | "bluetooth" | "gadget"
            | "pairing" | "pairing-code" | "pairing-type" | "developer" | "about" | "power"
            | "battery" => Some(3),
            "calendar" | "event" => Some(4),
            "calculator" | "calculator-used" | "opening" | "lifting" | "covering" => Some(5),
            "monitor" => Some(6),
            "glide" | "flying" => Some(7),
            "test" | "touch" => Some(8),
            "files" => Some(9),
            _ if name.starts_with("weather") => Some(WEATHER),
            _ if name.starts_with("web") => Some(WEB),
            _ => None,
        };
        let (mut lock, mut pull) = (1.0, 0.0);
        self.pad.jump(0.0);
        self.search.jump(0.0);
        match name {
            "lock" => lock = 0.0,
            "search" | "search-typed" => {
                self.search.jump(1.0);
                self.begins = name == "search";
                if name == "search-typed" {
                    for c in "ca".chars() {
                        self.find.typed.press(crate::Key::Char(c));
                    }
                }
            }
            "asking" => {
                lock = 0.0;
                self.pad.jump(far.unwrap_or(1.0));
                self.typed = "12".to_owned();
            }
            "unlocking" => lock = far.unwrap_or(0.55),
            "folder" | "folder-open" | "folder-name" => {
                let folders = vec![
                    (8, "Play".to_owned(), vec![2, 7]),
                    (9, "Tools".to_owned(), vec![5, 6, 8, 9, 4]),
                ];
                self.home.restore_folders(folders);
                if name != "folder" {
                    self.home.pose(memory, 1, name == "folder-name");
                }
            }
            "home" | "alert" | "alarm-rings" | "beside" | "recents" | "rising" => {}
            "menu" => {
                self.show_menu(memory);
                self.menu.jump(far.unwrap_or(1.0));
            }
            "power" => {
                self.show_menu(memory);
                lock = 0.0;
            }
            "dawn" | "morning" | "noon" | "sunset" | "night" => {
                let light = |light: &(&str, f32)| light.0.eq_ignore_ascii_case(name);
                system.light = LIGHTS.iter().position(light);
                system.land = 1;
                lock = 0.0;
            }
            "pulling" | "covering" => pull = far.unwrap_or(0.5),
            "controls" | "controls-wifi" | "controls-radios" | "lighting" | "sliding" => pull = 1.0,
            _ if app.is_some() => {}
            _ => return false,
        }
        if matches!(
            name,
            "wifi" | "wifi-password" | "controls-wifi" | "controls-radios"
        ) {
            system.pose_wifi();
        }
        let blue = ["bluetooth", "gadget", "pairing", "controls-radios"];
        if blue.iter().any(|blue| name.starts_with(blue)) {
            system.pose_bluetooth(name);
        }
        self.touch = None;
        self.lock.jump(lock);
        self.pull.jump(pull);
        for window in &mut self.windows {
            window.open.jump(0.0);
            window.lift.jump(0.0);
            window.place.jump(0.0);
            window.y.jump(0.0);
            window.gone = false;
            window.leaves = false;
            window.aside.jump(0.0);
        }
        self.row.clear();
        if let Some(i) = app {
            self.apps[i].pose(name);
            self.front = i;
            self.row.push(i);
            let (open, lift) = match name {
                "opening" => (far.unwrap_or(0.45), 0.0),
                "lifting" => (1.0, far.unwrap_or(0.5)),
                _ => (1.0, 0.0),
            };
            self.windows[i].open.jump(open);
            self.windows[i].lift.jump(lift);
        }
        if matches!(name, "beside" | "recents" | "rising") {
            let cards = name != "beside";
            self.row = vec![0, 6, 3];
            self.front = 6;
            for (at, &i) in self.row.iter().enumerate() {
                let window = &mut self.windows[i];
                window.open.jump(far.unwrap_or(1.0));
                window.lift.jump(f64::from(u8::from(cards)));
                let aside = if cards { 0.0 } else { 0.35 };
                window.place.jump(at as f64 - 1.0 + aside);
            }
        }
        if name == "locked-app" {
            system.passcode = Some("258025".to_owned());
            system.private[apps::NOTES] = true;
        }
        if name == "writing" {
            memory.board.jump(1.0);
            memory.focus = Some(id("field") ^ nth(id("app"), 1));
        }
        if name == "wifi-password" {
            memory.board.jump(1.0);
            memory.focus = Some(id("wifi password") ^ nth(id("app"), SETTINGS));
        }
        if name == "alert" || name == "alarm-rings" {
            self.alert.jump(1.0);
        }
        self.controls.set_brightness(system.brightness);
        self.controls.pose(name);
        true
    }
}

fn pill() -> Rect {
    Rect::new(WIDTH / 2.0 - 42.0, 15.0, 84.0, 27.0)
}

/// Hours need more room.
pub(crate) fn pill_for(p: &mut Painter, text: &str) -> Rect {
    let r = pill();
    let more = (p.width(text, 14.5, HEAVY) + 42.0 - r.w).max(0.0);
    Rect::new(r.x - more / 2.0, r.y, r.w + more, r.h)
}

fn day(system: &System) -> String {
    match system.wall {
        Some(wall) => format!("{} {}", time::weekday(wall), time::day(wall)),
        None => "The time is not set".to_owned(),
    }
}

#[cfg(test)]
impl Stage {
    pub fn is_open(&self, i: usize) -> (f64, f64, f64) {
        let window = &self.windows[i];
        (
            window.open.value(),
            window.place.value(),
            window.lift.value(),
        )
    }

    pub fn unlocked(&self) -> f64 {
        self.lock.value()
    }

    pub fn levels(&self) -> (f64, f64) {
        (self.lock.value(), self.pull.value())
    }

    pub fn text(&self, i: usize) -> String {
        self.apps[i].text()
    }

    pub fn has_open_folder(&self) -> bool {
        self.home.is_open()
    }

    pub fn icon(&self, i: usize) -> (f32, f32) {
        self.home.icon(i, 64.0).center()
    }

    pub fn card(&self, i: usize) -> Rect {
        self.shape(i, (1.0, (0.0, 0.0))).0
    }
}
