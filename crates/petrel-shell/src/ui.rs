// SPDX-License-Identifier: GPL-3.0-or-later
//! A small toolkit. An app describes its page anew in every frame, and asks right there whether
//! something was touched.
//!
//! What stays between frames is in `Memory`: a spring for everything that moves, how far things are
//! scrolled, and what each finger holds. Every spring has its own pace, so any number of things can move
//! at the same time, and all of them can be turned around at any point.

use std::collections::HashMap;

use petrel_motion::{Spring, VelocityTracker, rubber_band};
use petrel_render::{Align, Color, Face, Icon, Light, Look, Painter, Place, Rect, mix, rgb};

use crate::marking::Marking;
use crate::system::System;
use crate::{BOLD, HEAVY, HEIGHT, MARGIN, MEDIUM, Phase, REGULAR, WIDTH, faded, icons, lerp, part};

pub(crate) type Id = u64;

/// Names something on a page. Names only need to differ within an app.
pub(crate) const fn id(name: &str) -> Id {
    let bytes = name.as_bytes();
    let mut hash = 0xCBF2_9CE4_8422_2325_u64;
    let mut i = 0;
    while i < bytes.len() {
        hash = (hash ^ bytes[i] as u64).wrapping_mul(0x0100_0000_01B3);
        i += 1;
    }
    hash
}

/// One of several things with the same name.
pub(crate) const fn nth(id: Id, n: usize) -> Id {
    (id ^ (n as u64)
        .wrapping_add(1)
        .wrapping_mul(0x9E37_79B9_7F4A_7C15))
    .wrapping_mul(0x0100_0000_01B3)
}

/// What a finger can do with a place on the screen.
#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub(crate) enum Kind {
    Tap,
    /// A tap, or held for a moment and then dragged.
    Long,
    /// Dragged from the first touch on, in any direction, by several fingers.
    Drag,
    /// Dragged sideways, and tapped.
    Slide,
    /// A key: it counts when the next finger comes down, too, and a finger can slide to another one.
    Key,
    /// A key that offers more when it is held. The finger then drags.
    More,
    /// A key that repeats while it is held.
    Repeat,
    /// Everything on it moves up and down.
    Scroll,
    /// Everything on it moves sideways.
    Swipe,
    /// Nothing behind it can be touched.
    Wall,
}

impl Kind {
    fn is_key(self) -> bool {
        matches!(self, Self::Key | Self::More)
    }
}

#[derive(Clone, Copy)]
struct Hit {
    id: Id,
    kind: Kind,
    /// Left, top, right and bottom in points of the whole screen.
    area: [f32; 4],
}

impl Hit {
    fn contains(&self, x: f32, y: f32, room: f32) -> bool {
        let [left, top, right, bottom] = self.area;
        x >= left - room && x < right + room && y >= top - room && y < bottom + room
    }
}

#[derive(Clone, Copy, PartialEq, Eq)]
enum State {
    /// Not clear yet what it wants.
    Waiting,
    Scrolling,
    Dragging,
    /// It does nothing any more.
    Done,
}

struct Finger {
    slot: usize,
    x0: f32,
    y0: f32,
    x: f32,
    y: f32,
    since: f64,
    repeated: f64,
    state: State,
    target: Option<Hit>,
    scroll: Option<Id>,
    swipe: Option<Id>,
    /// What gets the samples while it drags.
    drags: Id,
    /// Where the scrolled page was when the finger took it.
    from: f64,
    vx: VelocityTracker,
    vy: VelocityTracker,
}

/// What a dragging finger did, in the coordinates of whoever asks.
#[derive(Clone, Copy, Debug)]
pub(crate) struct Sample {
    pub finger: usize,
    pub phase: Phase,
    pub x: f32,
    pub y: f32,
    /// Where it came down.
    pub x0: f32,
    pub y0: f32,
    /// Points per second. Only known when it lifts.
    pub vx: f32,
    pub vy: f32,
}

struct Scroll {
    offset: f64,
    velocity: f64,
    edge: Spring,
    bouncing: bool,
    held: bool,
    most: f64,
    view: f64,
    frame: u64,
    /// The scope it was drawn in.
    of: Id,
}

/// A flick loses this share of its speed each second, as a power of e.
const FRICTION: f64 = 2.1;
const SLOP: f32 = 8.0;
const LONG: f64 = 0.38;

impl Scroll {
    fn new(of: Id) -> Self {
        Self {
            of,
            offset: 0.0,
            velocity: 0.0,
            edge: Spring::new(0.0, 0.42, 1.0),
            bouncing: false,
            held: false,
            most: 0.0,
            view: HEIGHT as f64,
            frame: 0,
        }
    }

    fn moving(&self) -> bool {
        self.held || self.bouncing || self.velocity != 0.0
    }

    fn bounce(&mut self) {
        let to = self.offset.clamp(0.0, self.most);
        self.edge.jump(self.offset);
        self.edge.release(self.velocity);
        self.edge.set_target(to);
        self.bouncing = true;
        self.velocity = 0.0;
    }

    fn advance(&mut self, dt: f64) {
        if self.held {
            return;
        }
        if self.bouncing {
            self.edge.advance(dt);
            self.edge
                .set_target(self.edge.target().clamp(0.0, self.most));
            self.bouncing = !self.edge.settled(0.15);
            self.offset = self.edge.value();
            return;
        }
        if self.velocity != 0.0 {
            let kept = (-FRICTION * dt).exp();
            self.offset += self.velocity * (1.0 - kept) / FRICTION;
            self.velocity *= kept;
            if self.velocity.abs() < 6.0 {
                self.velocity = 0.0;
            }
        }
        if self.offset < 0.0 || self.offset > self.most {
            self.bounce();
        }
    }

    /// Moves with a finger, and more slowly past the ends.
    fn drag(&mut self, to: f64) {
        let within = to.clamp(0.0, self.most);
        self.offset = within + rubber_band(to - within, self.view);
    }

    fn let_go(&mut self, velocity: f64) {
        self.held = false;
        self.velocity = if velocity.abs() > 40.0 { velocity } else { 0.0 };
        if self.offset < 0.0 || self.offset > self.most {
            self.bounce();
        }
    }
}

/// What a key on the keyboard writes.
#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub enum Key {
    Char(char),
    Delete,
    Enter,
    Left,
    Right,
    /// What a real keyboard says with Ctrl, and the bar at a selected text.
    Copy,
    Cut,
    Paste,
    All,
    Undo,
    Redo,
}

impl Key {
    /// What a letter means together with Ctrl.
    pub fn command(letter: char) -> Option<Self> {
        match letter.to_ascii_lowercase() {
            'c' => Some(Self::Copy),
            'x' => Some(Self::Cut),
            'v' => Some(Self::Paste),
            'a' => Some(Self::All),
            'z' => Some(Self::Undo),
            'y' => Some(Self::Redo),
            _ => None,
        }
    }
}

/// What the phone's motor shall do.
#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub enum Feel {
    /// Barely there: a key, a step.
    Tick,
    /// Something was switched or picked up.
    Click,
    /// Something wrong or over.
    Heavy,
}

struct Moving {
    spring: Spring,
    frame: u64,
}

pub(crate) struct Memory {
    springs: HashMap<Id, Moving>,
    scrolls: HashMap<Id, Scroll>,
    /// What can be touched: as it was drawn last, and as it is drawn now.
    hits: Vec<Hit>,
    next: Vec<Hit>,
    fingers: Vec<Finger>,
    taps: Vec<(Id, f32, f32)>,
    longs: Vec<Id>,
    samples: Vec<(Id, Sample)>,
    /// Whose samples were asked for since the last frame.
    asked: Vec<Id>,
    /// Small things that widgets remember.
    numbers: HashMap<Id, f32>,
    pub feels: Vec<Feel>,
    pub focus: Option<Id>,
    pub typed: Vec<Key>,
    /// Every letter counts as it is, so the keyboard makes none large by itself.
    pub exact: bool,
    pub marking: Marking,
    focus_frame: u64,
    /// How far the keyboard is up, from 0 to 1.
    pub board: Spring,
    frame: u64,
    pub now: f64,
    dt: f64,
    pub moving: bool,
    /// Something on the screen changes with the seconds.
    pub seconds: bool,
}

impl Memory {
    pub fn new() -> Self {
        Self {
            springs: HashMap::new(),
            scrolls: HashMap::new(),
            hits: Vec::new(),
            next: Vec::new(),
            fingers: Vec::new(),
            taps: Vec::new(),
            longs: Vec::new(),
            samples: Vec::new(),
            asked: Vec::new(),
            numbers: HashMap::new(),
            feels: Vec::new(),
            focus: None,
            typed: Vec::new(),
            exact: false,
            marking: Marking::default(),
            focus_frame: 0,
            board: Spring::new(0.0, 0.32, 1.0),
            frame: 1,
            now: 0.0,
            dt: 0.0,
            moving: false,
            seconds: false,
        }
    }

    /// All pages in this scope are at their tops again.
    pub fn back_to_top(&mut self, scope: Id) {
        self.scrolls.retain(|_, scroll| scroll.of != scope);
    }

    /// What was tapped since the last frame, in order.
    pub fn tapped(&self) -> impl Iterator<Item = Id> {
        self.taps.iter().map(|tap| tap.0)
    }

    /// Whether a finger holds something on a page.
    pub fn busy(&self) -> bool {
        self.fingers
            .iter()
            .any(|finger| finger.state != State::Done)
    }

    pub fn begin(&mut self, dt: f64) {
        self.frame += 1;
        self.dt = dt;
        self.moving = false;
        self.seconds = false;
        self.exact = false;
        let (frame, now) = (self.frame, self.now);
        for finger in &mut self.fingers {
            let Some(target) = finger.target else {
                continue;
            };
            match (finger.state, target.kind) {
                (State::Waiting, Kind::Long) => {
                    self.moving = true; // it has to notice when the time is up
                    if now - finger.since > LONG {
                        finger.state = State::Dragging;
                        finger.drags = target.id;
                        self.longs.push(target.id);
                        self.feels.push(Feel::Click);
                        let sample = sample(finger, Phase::Down, now);
                        self.samples.push((target.id, sample));
                    }
                }
                (State::Waiting, Kind::More) => {
                    self.moving = true;
                    if now - finger.repeated > LONG {
                        finger.state = State::Dragging;
                        finger.drags = target.id;
                        self.longs.push(target.id);
                        self.feels.push(Feel::Click);
                    }
                }
                (State::Waiting, Kind::Repeat) => {
                    self.moving = true;
                    if now - finger.since > 0.42 && now - finger.repeated > 0.055 {
                        finger.repeated = now;
                        self.taps.push((target.id, finger.x, finger.y));
                    }
                }
                _ => {}
            }
        }
        self.board
            .set_target(if self.focus.is_some() { 1.0 } else { 0.0 });
        self.board.advance(dt);
        self.moving |= !self.board.settled(0.001);
        // Things that were not drawn for a while start again without movement.
        if frame % 512 == 0 {
            self.springs.retain(|_, moving| frame - moving.frame < 512);
        }
    }

    /// True if there is more to show.
    pub fn end(&mut self) -> bool {
        // Whatever a touch changed may be drawn already, so it all is drawn once more.
        let again = !self.taps.is_empty()
            || !self.longs.is_empty()
            || self.samples.iter().any(|s| self.asked.contains(&s.0))
            || !self.typed.is_empty();
        self.taps.clear();
        self.longs.clear();
        // Whoever is not drawn now has to hear later that the finger is gone, or it holds on forever.
        self.samples.retain_mut(|(id, sample)| {
            if sample.phase == Phase::Up {
                sample.phase = Phase::Cancel; // too late for a flick
                (sample.vx, sample.vy) = (0.0, 0.0);
            }
            sample.phase != Phase::Move && !self.asked.contains(id)
        });
        self.asked.clear();
        // The keyboard is drawn after the app, which reads this in the next frame.
        if self.focus.is_none() {
            self.typed.clear();
        }
        std::mem::swap(&mut self.hits, &mut self.next);
        self.next.clear();
        if self.focus.is_some() && self.focus_frame + 1 < self.frame {
            self.focus = None;
            self.moving = true;
        }
        self.moving || again
    }

    /// True if there is something to touch.
    pub fn down(&mut self, slot: usize, x: f32, y: f32, time: f64) -> bool {
        // Fast typing: the next key comes down before the last one is up.
        for finger in &mut self.fingers {
            if finger.state == State::Waiting
                && let Some(target) = finger.target
                && target.kind.is_key()
            {
                self.taps.push((target.id, finger.x, finger.y));
                finger.state = State::Done;
            }
        }
        let (mut target, mut scroll, mut swipe) = (None, None, None);
        for hit in self.hits.iter().rev() {
            if !hit.contains(x, y, 0.0) {
                continue;
            }
            match hit.kind {
                Kind::Wall => {
                    if target.is_none() {
                        target = Some(*hit);
                    }
                    break;
                }
                Kind::Scroll => scroll = scroll.or(Some(hit.id)),
                Kind::Swipe => swipe = swipe.or(Some(hit.id)),
                _ if target.is_none() => target = Some(*hit),
                _ => {}
            }
        }
        if target.is_none() && scroll.is_none() && swipe.is_none() {
            return false;
        }
        let mut finger = Finger {
            slot,
            x0: x,
            y0: y,
            x,
            y,
            since: time,
            repeated: time,
            state: State::Waiting,
            target,
            scroll,
            swipe,
            drags: 0,
            from: 0.0,
            vx: VelocityTracker::new(),
            vy: VelocityTracker::new(),
        };
        finger.vx.add(time, x as f64);
        finger.vy.add(time, y as f64);
        // A touch stops a moving page, and does nothing else.
        if let Some(scrolled) = scroll.and_then(|id| self.scrolls.get_mut(&id))
            && scrolled.moving()
        {
            scrolled.held = true;
            scrolled.velocity = 0.0;
            scrolled.bouncing = false;
            finger.state = State::Scrolling;
            finger.from = scrolled.offset;
        } else if let Some(target) = target {
            match target.kind {
                Kind::Drag => {
                    finger.state = State::Dragging;
                    finger.drags = target.id;
                    self.samples
                        .push((target.id, sample(&finger, Phase::Down, time)));
                }
                Kind::Repeat => self.taps.push((target.id, x, y)),
                Kind::Wall => finger.state = State::Done,
                _ => {}
            }
        }
        self.fingers.push(finger);
        true
    }

    /// True if the finger belongs to a page.
    pub fn moved(&mut self, slot: usize, x: f32, y: f32, time: f64) -> bool {
        let Some(finger) = self.fingers.iter_mut().find(|finger| finger.slot == slot) else {
            return false;
        };
        (finger.x, finger.y) = (x, y);
        finger.vx.add(time, x as f64);
        finger.vy.add(time, y as f64);
        let (dx, dy) = (x - finger.x0, y - finger.y0);
        if finger.state == State::Waiting {
            let kind = finger.target.map(|target| target.kind);
            if kind.is_some_and(|kind| kind.is_key() || kind == Kind::Repeat) {
                // The finger may slide to the next key.
                let under = self.hits.iter().rev();
                let key = under
                    .filter(|hit| hit.kind.is_key())
                    .find(|hit| hit.contains(x, y, 0.0));
                if kind != Some(Kind::Repeat)
                    && let Some(key) = key
                {
                    if finger.target.is_none_or(|old| old.id != key.id) {
                        finger.repeated = time; // it is held from now on
                    }
                    finger.target = Some(*key);
                }
            } else if dx.hypot(dy) > SLOP {
                let aside = dx.abs() > dy.abs();
                let drags = match (kind, aside) {
                    (Some(Kind::Slide), true) => finger.target.map(|target| target.id),
                    (_, true) => finger.swipe,
                    _ => None,
                };
                let gone = finger.target.is_none_or(|t| !t.contains(x, y, 14.0));
                if let Some(id) = drags {
                    finger.state = State::Dragging;
                    finger.drags = id;
                    // It goes on from here, so that nothing jumps.
                    (finger.x0, finger.y0) = (x, y);
                    self.samples.push((id, sample(finger, Phase::Down, time)));
                } else if !aside
                    && let Some(scrolled) = finger.scroll.and_then(|id| self.scrolls.get_mut(&id))
                {
                    finger.state = State::Scrolling;
                    (finger.x0, finger.y0) = (x, y);
                    scrolled.held = true;
                    scrolled.velocity = 0.0;
                    scrolled.bouncing = false;
                    finger.from = scrolled.offset;
                } else if gone {
                    finger.state = State::Done;
                }
            }
        }
        match finger.state {
            State::Scrolling => {
                if let Some(scrolled) = finger.scroll.and_then(|id| self.scrolls.get_mut(&id)) {
                    scrolled.drag(finger.from - f64::from(y - finger.y0));
                }
            }
            State::Dragging => {
                let sample = sample(finger, Phase::Move, time);
                self.samples.push((finger.drags, sample));
            }
            _ => {}
        }
        true
    }

    /// True if the finger belonged to a page.
    pub fn up(&mut self, slot: usize, time: f64, cancelled: bool) -> bool {
        let Some(at) = self.fingers.iter().position(|finger| finger.slot == slot) else {
            return false;
        };
        let finger = self.fingers.remove(at);
        match finger.state {
            State::Waiting if !cancelled => {
                if let Some(target) = finger.target
                    && target.kind != Kind::Repeat
                {
                    self.taps.push((target.id, finger.x, finger.y));
                }
            }
            State::Scrolling => {
                if let Some(scrolled) = finger.scroll.and_then(|id| self.scrolls.get_mut(&id)) {
                    scrolled.let_go(-finger.vy.velocity(time));
                }
            }
            State::Dragging => {
                let phase = if cancelled { Phase::Cancel } else { Phase::Up };
                self.samples
                    .push((finger.drags, sample(&finger, phase, time)));
            }
            _ => {}
        }
        true
    }

    /// Whether a page scrolls now, by itself or with a finger.
    pub fn scrolls(&self) -> bool {
        let seen = |scroll: &&Scroll| scroll.frame + 1 >= self.frame;
        self.scrolls.values().filter(seen).any(Scroll::moving)
    }

    /// Another frame is needed.
    pub fn wake(&mut self) {
        self.moving = true;
    }

    /// Takes a finger away that has gone somewhere and is still not for anything. True if it was one.
    pub fn give_up(&mut self, slot: usize, x: f32, y: f32) -> bool {
        let far = |finger: &Finger| {
            let waits = matches!(finger.state, State::Waiting | State::Done);
            finger.slot == slot && waits && (x - finger.x0).hypot(y - finger.y0) > SLOP
        };
        let at = self.fingers.iter().position(far);
        at.map(|at| self.fingers.remove(at)).is_some()
    }

    /// Takes everything away from the fingers, because something came in front.
    pub fn let_go(&mut self, time: f64) {
        while let Some(finger) = self.fingers.first() {
            let slot = finger.slot;
            self.up(slot, time, true);
        }
        self.hits.clear();
    }
}

#[cfg(test)]
impl Memory {
    /// How far the page that is farthest from its top is from there.
    #[cfg(test)]
    pub fn scrolled(&self) -> f64 {
        let all = self.scrolls.values().map(|scroll| scroll.offset);
        all.fold(0.0, f64::max)
    }

    /// Whether all numbers are numbers: what moves, what scrolls and what can be touched.
    pub fn is_sound(&self) -> bool {
        let springs = self.springs.values().map(|moving| moving.spring.value());
        let scrolls = self.scrolls.values().map(|scroll| scroll.offset);
        let hits = self.hits.iter().flat_map(|hit| hit.area).map(f64::from);
        springs.chain(scrolls).chain(hits).all(f64::is_finite)
    }
}

fn sample(finger: &Finger, phase: Phase, time: f64) -> Sample {
    let lifts = phase == Phase::Up;
    let speed = |tracker: &VelocityTracker| {
        if lifts {
            tracker.velocity(time) as f32
        } else {
            0.0
        }
    };
    Sample {
        finger: finger.slot,
        phase,
        x: finger.x,
        y: finger.y,
        x0: finger.x0,
        y0: finger.y0,
        vx: speed(&finger.vx),
        vy: speed(&finger.vy),
    }
}

/// The colours of an app.
#[derive(Clone, Copy)]
pub(crate) struct Theme {
    /// 0 light, 1 dark.
    pub dark: f32,
    pub ink: Color,
    /// For what matters less.
    pub soft: Color,
    pub paper: Color,
    pub card: Color,
    pub line: Color,
    pub accent: Color,
    /// Writing on the accent.
    pub on_accent: Color,
    pub alert: Color,
}

impl Theme {
    pub fn new(dark: f32, accent: Color) -> Self {
        let ink = mix(rgb(0x0A222C, 1.0), rgb(0xEFF6F5, 1.0), dark);
        Self {
            dark,
            ink,
            soft: faded(ink, 0.62),
            paper: mix(rgb(0xE9F0EF, 1.0), rgb(0x0A171E, 1.0), dark),
            card: mix(rgb(0xFBFDFC, 1.0), rgb(0x15272F, 1.0), dark),
            line: faded(ink, 0.10),
            accent,
            on_accent: rgb(0xF7FBFA, 1.0),
            alert: mix(rgb(0xD9502F, 1.0), rgb(0xFF7A4D, 1.0), dark),
        }
    }
}

/// How a button looks.
#[derive(Clone, Copy, PartialEq, Eq)]
pub(crate) enum Style {
    Accent,
    Quiet,
    Alert,
}

pub(crate) const ROW: f32 = 60.0;

pub(crate) struct Ui<'a, 'p> {
    pub p: &'a mut Painter<'p>,
    pub memory: &'a mut Memory,
    pub system: &'a mut System,
    pub theme: Theme,
    /// Keeps the names of one app apart from those of another.
    pub scope: Id,
    /// Nothing here can be touched, because something else is in front.
    pub deaf: bool,
    /// This is the app that the keyboard writes to.
    pub front: bool,
    /// Where the next row of a card goes, and how many rows came before it.
    pub y: f32,
    rows: usize,
}

impl<'a, 'p> Ui<'a, 'p> {
    pub fn new(
        p: &'a mut Painter<'p>,
        memory: &'a mut Memory,
        system: &'a mut System,
        theme: Theme,
        scope: Id,
        deaf: bool,
    ) -> Self {
        Self {
            p,
            memory,
            system,
            theme,
            scope,
            deaf,
            front: false,
            y: 0.0,
            rows: 0,
        }
    }

    pub fn own(&self, id: Id) -> Id {
        id ^ self.scope
    }

    /// Seconds on a clock that never jumps.
    pub fn now(&self) -> f64 {
        self.memory.now
    }

    /// The time since the last frame. It runs slower when animations are set to.
    pub fn dt(&self) -> f64 {
        self.memory.dt
    }

    /// Counts the frames.
    pub fn frame(&self) -> u64 {
        self.memory.frame
    }

    /// Asks for another frame after this one.
    pub fn keep_moving(&mut self) {
        self.memory.moving = true;
    }

    /// Asks for a frame at the next full second.
    pub fn each_second(&mut self) {
        self.memory.seconds = true;
    }

    pub fn feel(&mut self, feel: Feel) {
        self.memory.feels.push(feel);
    }

    // Groups

    pub fn group(
        &mut self,
        by: (f32, f32),
        scale: f32,
        around: (f32, f32),
        opacity: f32,
        draw: impl FnOnce(&mut Self),
    ) {
        if opacity > 0.002 {
            let before = self.p.enter(by, scale, around, opacity);
            draw(self);
            self.p.leave(before);
        }
    }

    pub fn clipped(&mut self, rect: Rect, draw: impl FnOnce(&mut Self)) {
        let before: Place = self.p.enter_clip(rect);
        draw(self);
        self.p.leave(before);
    }

    /// Seen only within a rectangle with round corners.
    pub fn rounded(&mut self, rect: Rect, radius: f32, draw: impl FnOnce(&mut Self)) {
        let before = self.p.enter_round(rect, radius);
        draw(self);
        self.p.leave(before);
    }

    // Movement

    /// Moves something towards `target`, from wherever it is. The first time it is there at once.
    /// `response` is about how long it takes in seconds, and a damping of 1 does not overshoot.
    pub fn to(&mut self, id: Id, target: f32, response: f64, damping: f64) -> f32 {
        self.from(id, target, target, response, damping)
    }

    /// The same, but it starts at `start` when it appears.
    pub fn from(&mut self, id: Id, start: f32, target: f32, response: f64, damping: f64) -> f32 {
        let (id, frame) = (self.own(id), self.memory.frame);
        let entry = self.memory.springs.entry(id).or_insert_with(|| Moving {
            spring: Spring::new(f64::from(start), response, damping),
            frame: frame - 1,
        });
        if entry.frame + 1 < frame {
            entry.spring = Spring::new(f64::from(start), response, damping);
        }
        entry.spring.tune(response, damping);
        entry.spring.set_target(f64::from(target));
        if entry.frame != frame {
            entry.spring.advance(self.memory.dt);
        }
        entry.frame = frame;
        let size = (f64::from(target - start).abs()).max(1.0);
        self.memory.moving |= !entry.spring.settled(size * 0.0008);
        entry.spring.value() as f32
    }

    /// Gives a push to something that `to` moves.
    pub fn kick(&mut self, id: Id, velocity: f32) {
        let id = self.own(id);
        if let Some(moving) = self.memory.springs.get_mut(&id) {
            moving.spring.release(f64::from(velocity));
        }
        self.memory.moving = true;
    }

    /// Moves a spring that the app keeps itself.
    pub fn spring(&mut self, spring: &mut Spring, small: f64) -> f32 {
        spring.advance(self.memory.dt);
        let rests =
            spring.settled(small) || spring.value() == spring.target() && spring.velocity() == 0.0;
        self.memory.moving |= !rests;
        spring.value() as f32
    }

    // Touch

    /// Lets fingers find a place.
    pub fn hot(&mut self, id: Id, rect: Rect, kind: Kind) {
        if self.p.opacity() > 0.4 {
            self.hot_unseen(id, rect, kind);
        }
    }

    /// The same for something that is only just coming.
    pub fn hot_unseen(&mut self, id: Id, rect: Rect, kind: Kind) {
        let area = self.p.seen(rect);
        if self.deaf || area[2] <= area[0] || area[3] <= area[1] {
            return;
        }
        let id = self.own(id);
        self.memory.next.push(Hit { id, kind, area });
    }

    /// Where it was tapped, if it was.
    pub fn tapped(&mut self, id: Id) -> Option<(f32, f32)> {
        let id = self.own(id);
        let at = self.memory.taps.iter().position(|tap| tap.0 == id)?;
        let (_, x, y) = self.memory.taps.remove(at);
        // Removed, so that it counts only once. What it changes needs another frame.
        self.memory.moving = true;
        Some(self.p.local((x, y)))
    }

    /// Which of some keys were tapped. Two can be within one frame, and the first one comes first.
    pub fn pressed_keys<T: Copy>(&mut self, keys: &[(Id, T)]) -> Vec<T> {
        let scope = self.scope;
        let means = |id: Id| keys.iter().find(|key| key.0 ^ scope == id);
        let mut pressed = Vec::new();
        self.memory.taps.retain(|tap| {
            let key = means(tap.0);
            pressed.extend(key.map(|key| key.1));
            key.is_none()
        });
        self.memory.moving |= !pressed.is_empty();
        pressed
    }

    pub fn tap(&mut self, id: Id, rect: Rect) -> bool {
        self.hot(id, rect, Kind::Tap);
        self.tapped(id).is_some()
    }

    /// Whether a finger was held on it for long enough.
    pub fn long(&mut self, id: Id) -> bool {
        let id = self.own(id);
        self.memory.longs.contains(&id)
    }

    /// What fingers did since the last frame with something that can be dragged.
    pub fn samples(&mut self, id: Id) -> Vec<Sample> {
        let id = self.own(id);
        self.memory.asked.push(id);
        let p = &*self.p;
        let (zero, one) = (p.local((0.0, 0.0)), p.local((1.0, 0.0)));
        let scale = one.0 - zero.0;
        self.memory
            .samples
            .iter()
            .filter(|(own, _)| *own == id)
            .map(|(_, s)| {
                let ((x, y), (x0, y0)) = (p.local((s.x, s.y)), p.local((s.x0, s.y0)));
                Sample {
                    x,
                    y,
                    x0,
                    y0,
                    vx: s.vx * scale,
                    vy: s.vy * scale,
                    ..*s
                }
            })
            .collect()
    }

    /// Something that fingers move from the first touch on.
    pub fn drag(&mut self, id: Id, rect: Rect) -> Vec<Sample> {
        self.hot(id, rect, Kind::Drag);
        self.samples(id)
    }

    /// Whether a finger is on it now.
    pub fn held(&self, id: Id) -> bool {
        let id = self.own(id);
        self.memory.fingers.iter().any(|finger| {
            let waits = finger.state == State::Waiting;
            waits && finger.target.is_some_and(|target| target.id == id)
                || finger.state == State::Dragging && finger.drags == id
        })
    }

    /// Whether a finger drags it, after it was held or from the first touch on.
    pub fn drags(&self, id: Id) -> bool {
        let id = self.own(id);
        let drags = |finger: &Finger| finger.state == State::Dragging && finger.drags == id;
        self.memory.fingers.iter().any(drags)
    }

    /// From 0 to 1 while a finger presses it, and softly back.
    pub fn pressed(&mut self, id: Id) -> f32 {
        let held = self.held(id);
        let response = if held { 0.10 } else { 0.28 };
        self.to(nth(id, 7001), f32::from(u8::from(held)), response, 1.0)
    }

    // Typing

    /// Brings up the keyboard and sends what is typed here.
    pub fn focus(&mut self, id: Id) {
        if self.memory.focus != Some(self.own(id)) {
            self.memory.marking.rest();
        }
        self.memory.focus = Some(self.own(id));
        self.memory.focus_frame = self.memory.frame + 1;
        self.memory.moving = true;
    }

    /// Puts the keyboard away.
    pub fn unfocus(&mut self) {
        self.memory.focus = None;
        self.memory.moving = true;
    }

    pub fn focused(&self, id: Id) -> bool {
        self.memory.focus == Some(self.own(id))
    }

    /// What was typed since the last frame. An app asks in every frame, or the keyboard goes away.
    pub fn typed(&mut self, id: Id) -> Vec<Key> {
        if !self.focused(id) {
            return Vec::new();
        }
        self.memory.focus_frame = self.memory.frame;
        let typed = std::mem::take(&mut self.memory.typed);
        self.memory.moving |= !typed.is_empty();
        typed
    }

    /// Where the free part of the screen ends: at the keyboard, or at the bottom edge.
    pub fn bottom(&self) -> f32 {
        let up = if self.front {
            self.memory.board.value() as f32
        } else {
            0.0
        };
        HEIGHT - lerp(30.0, crate::keyboard::TALL, up)
    }

    // Pages

    /// A part of the page that scrolls. `draw` starts at 0 and returns how tall its content is.
    pub fn scroll(&mut self, id: Id, area: Rect, draw: impl FnOnce(&mut Self, f32) -> f32) {
        self.hot(id, area, Kind::Scroll);
        let own = self.own(id);
        let (frame, dt) = (self.memory.frame, self.memory.dt);
        let of = self.scope;
        let scroll = (self.memory.scrolls.entry(own)).or_insert_with(|| Scroll::new(of));
        if scroll.frame != frame {
            scroll.advance(dt);
            scroll.frame = frame;
        }
        scroll.view = f64::from(area.h);
        let (offset, moving) = (scroll.offset as f32, scroll.moving());
        self.memory.moving |= moving && !scroll.held;
        let mut tall = 0.0;
        self.clipped(area, |ui| {
            ui.group((0.0, area.y - offset), 1.0, (0.0, 0.0), 1.0, |ui| {
                tall = draw(ui, offset);
            });
        });
        let most = f64::from((tall - area.h).max(0.0));
        if let Some(scroll) = self.memory.scrolls.get_mut(&own) {
            let shorter = most < scroll.most && scroll.offset > most && !scroll.held;
            scroll.most = most;
            if shorter && !scroll.bouncing {
                scroll.bounce();
                self.memory.moving = true;
            }
        }
        // The bar shows only while it moves.
        let shown = if moving && most > 1.0 { 1.0 } else { 0.0 };
        let shown = self.to(nth(id, 7002), shown, 0.3, 1.0);
        if shown > 0.01 && most > 1.0 {
            let long = (area.h * area.h / tall).max(36.0);
            let at = (offset / most as f32).clamp(0.0, 1.0) * (area.h - long - 8.0);
            let bar = Rect::new(area.x + area.w - 6.0, area.y + 4.0 + at, 3.0, long);
            let color = faded(self.theme.ink, 0.28 * shown);
            self.p.shape(bar, Look::paint(color, 1.5));
        }
    }

    pub fn scrolled(&self, id: Id) -> f32 {
        let scroll = self.memory.scrolls.get(&self.own(id));
        scroll.map_or(0.0, |scroll| scroll.offset as f32)
    }

    /// Moves just far enough that a part of the page can be seen, above the keyboard if it is there.
    pub fn scroll_into_view(&mut self, id: Id, top: f32, bottom: f32) {
        let end = match self.memory.focus {
            Some(_) => HEIGHT - crate::keyboard::TALL,
            None => HEIGHT - 60.0,
        };
        let (least, most) = (bottom - end + 12.0, top - 100.0);
        let own = self.own(id);
        if let Some(scroll) = self.memory.scrolls.get_mut(&own)
            && !scroll.held
        {
            let now = scroll.offset as f32;
            let least = least.max(0.0);
            let wanted = now.clamp(least, most.max(least));
            if wanted != now {
                scroll.most = scroll.most.max(f64::from(wanted));
                scroll.edge.jump(scroll.offset);
                scroll.edge.set_target(f64::from(wanted));
                scroll.bouncing = true;
                scroll.velocity = 0.0;
                self.memory.moving = true;
            }
        }
    }

    /// Goes to a place on a page at once.
    pub fn scroll_to(&mut self, id: Id, offset: f32) {
        let own = self.own(id);
        if let Some(scroll) = self.memory.scrolls.get_mut(&own) {
            scroll.offset = f64::from(offset.max(0.0));
            scroll.most = scroll.most.max(scroll.offset);
            (scroll.velocity, scroll.bouncing) = (0.0, false);
            self.memory.moving = true;
        }
    }

    /// Something above what is seen became taller. What is seen stays where it is, also while a finger
    /// moves it.
    pub fn keep_place(&mut self, id: Id, by: f32) {
        let own = self.own(id);
        if let Some(scroll) = self.memory.scrolls.get_mut(&own) {
            scroll.offset += f64::from(by);
            scroll.most += f64::from(by);
        }
        for finger in &mut self.memory.fingers {
            if finger.scroll == Some(own) {
                finger.from += f64::from(by);
            }
        }
    }

    /// Goes down with what grows at the end of a part that scrolls. False if a finger wants to go
    /// somewhere else.
    pub fn scroll_along(&mut self, id: Id, bottom: f32) -> bool {
        let own = self.own(id);
        let Some(scroll) = self.memory.scrolls.get_mut(&own).filter(|own| !own.held) else {
            return false;
        };
        scroll.offset = scroll.offset.max(f64::from(bottom) - scroll.view);
        scroll.velocity = 0.0;
        true
    }

    /// Forgets how far a page that is gone was scrolled.
    pub fn forget_scroll(&mut self, id: Id) {
        let own = self.own(id);
        self.memory.scrolls.remove(&own);
    }

    /// Back to the top.
    pub fn scroll_to_start(&mut self, id: Id) {
        let own = self.own(id);
        self.memory.scrolls.remove(&own);
    }

    /// A page with a large title that shrinks into the bar at the top while the page scrolls. True if
    /// the way back was tapped. `draw` returns where the content ends.
    pub fn page(
        &mut self,
        id: Id,
        title: &str,
        back: bool,
        draw: impl FnOnce(&mut Self) -> f32,
    ) -> bool {
        let area = Rect::new(0.0, 0.0, WIDTH, self.bottom() + 30.0);
        let paper = self.theme.paper;
        self.p
            .shape(Rect::new(0.0, 0.0, WIDTH, HEIGHT), Look::paint(paper, 0.0));
        self.scroll(id, area, |ui, _| draw(ui) + 44.0);
        let offset = self.scrolled(id);
        let small = part(offset, 0.0, 56.0);
        let bar = part(offset, 24.0, 60.0);
        if bar > 0.0 {
            let head = Rect::new(0.0, 0.0, WIDTH, 92.0);
            self.p
                .shape(head, Look::paint(faded(paper, 0.97 * bar), 0.0));
            let line = Rect::new(0.0, 91.5, WIDTH, 0.7);
            let color = faded(self.theme.ink, 0.10 * bar);
            self.p.shape(line, Look::paint(color, 0.0));
            if bar > 0.5 {
                self.hot(nth(id, 7013), head, Kind::Tap); // what is behind it cannot be tapped
            }
        }
        let size = lerp(38.0, 21.0, small) + (-offset).max(0.0) * 0.035;
        let x = if back {
            lerp(60.0, 56.0, small)
        } else {
            lerp(26.0, 28.0, small)
        };
        let y = 122.0 - offset.clamp(0.0, 47.0) + (-offset).max(0.0) * 0.6;
        let ink = self.theme.ink;
        self.p.text(x, y, title, size, HEAVY, ink, Align::Left);
        if !back {
            return false;
        }
        let key = nth(id, 7003);
        let hit = Rect::new(4.0, y - 42.0, 54.0, 63.0);
        let went = self.tap(key, hit);
        let down = self.pressed(key);
        let middle = y - size * 0.34;
        self.p
            .icon(34.0 - down * 4.0, middle, icons::BACK, 28.0, ink);
        went
    }

    // Rows on cards

    /// The writing above a card.
    pub fn heading(&mut self, text: &str) {
        self.y += 12.0;
        let (y, soft) = (self.y + 14.0, self.theme.soft);
        self.p
            .text(MARGIN + 16.0, y, text, 14.0, MEDIUM, soft, Align::Left);
        self.y += 26.0;
    }

    /// The small writing below a card.
    pub fn note(&mut self, text: &str) {
        let (y, soft) = (self.y, self.theme.soft);
        let wide = WIDTH - MARGIN * 2.0 - 32.0;
        self.y = y + self.paragraph(MARGIN + 16.0, y + 12.0, wide, text, 13.5, REGULAR, soft) + 8.0;
    }

    /// Writes several lines. Returns how tall they are.
    #[allow(clippy::too_many_arguments)]
    pub fn paragraph(
        &mut self,
        x: f32,
        y: f32,
        wide: f32,
        text: &str,
        size: f32,
        face: Face,
        color: Color,
    ) -> f32 {
        let mut line = String::new();
        let (mut at, step) = (y, size * 1.38);
        for word in text.split(' ') {
            let longer = if line.is_empty() {
                word.to_owned()
            } else {
                format!("{line} {word}")
            };
            if !line.is_empty() && self.p.width(&longer, size, face) > wide {
                self.p.text(x, at, &line, size, face, color, Align::Left);
                at += step;
                word.clone_into(&mut line);
            } else {
                line = longer;
            }
        }
        self.p.text(x, at, &line, size, face, color, Align::Left);
        at + step - y
    }

    /// Begins a card for this many rows.
    pub fn card(&mut self, rows: usize) {
        self.card_of(rows as f32 * ROW);
    }

    /// Begins a card of some height.
    pub fn card_of(&mut self, tall: f32) {
        let r = Rect::new(MARGIN - 4.0, self.y, WIDTH - MARGIN * 2.0 + 8.0, tall);
        self.p.shape(r, Look::paint(self.theme.card, 24.0));
        self.rows = 0;
    }

    /// Takes the next row, `tall` points high.
    pub fn next_row(&mut self, tall: f32) -> Rect {
        let r = Rect::new(MARGIN - 4.0, self.y, WIDTH - MARGIN * 2.0 + 8.0, tall);
        if self.rows > 0 {
            let line = Rect::new(r.x + 16.0, r.y, r.w - 32.0, 0.8);
            self.p.shape(line, Look::paint(self.theme.line, 0.0));
        }
        self.rows += 1;
        self.y += tall;
        r
    }

    /// Space between two cards.
    pub fn space(&mut self, by: f32) {
        self.y += by;
    }

    pub fn row_light(&mut self, id: Id, r: Rect) {
        let down = self.pressed(id);
        if down > 0.004 {
            let color = faded(self.theme.ink, 0.07 * down);
            let r = Rect::new(r.x + 4.0, r.y + 4.0, r.w - 8.0, r.h - 8.0);
            self.p.shape(r, Look::paint(color, 20.0));
        }
    }

    /// A row that leads to another page.
    pub fn link(&mut self, id: Id, icon: Option<(Icon, Color)>, title: &str, value: &str) -> bool {
        let r = self.next_row(ROW);
        let went = self.tap(id, r);
        self.row_light(id, r);
        let (ink, soft) = (self.theme.ink, self.theme.soft);
        let y = r.center().1;
        let mut x = r.x + 18.0;
        if let Some((icon, color)) = icon {
            let tile = Rect::new(r.x + 13.0, y - 18.0, 36.0, 36.0);
            self.p.shape(tile, Look::paint(color, 12.0));
            let (cx, cy) = tile.center();
            self.p.icon(cx, cy, icon, 21.0, rgb(0xF7FBFA, 1.0));
            x = r.x + 62.0;
        }
        self.p
            .text(x, y + 6.0, title, 17.0, MEDIUM, ink, Align::Left);
        let right = r.x + r.w - 34.0;
        self.p
            .text(right, y + 5.5, value, 15.5, REGULAR, soft, Align::Right);
        let color = faded(ink, 0.35);
        self.p
            .icon(r.x + r.w - 20.0, y, icons::FORWARD, 19.0, color);
        went
    }

    pub fn info(&mut self, title: &str, value: &str) {
        let r = self.next_row(52.0);
        let (ink, soft, y) = (self.theme.ink, self.theme.soft, r.center().1 + 5.5);
        self.p
            .text(r.x + 18.0, y, title, 16.0, REGULAR, soft, Align::Left);
        let right = r.x + r.w - 18.0;
        self.p.text(right, y, value, 16.0, BOLD, ink, Align::Right);
    }

    /// A row with a switch. True if it was tapped.
    pub fn switch(&mut self, id: Id, title: &str, detail: &str, on: bool) -> bool {
        let r = self.next_row(if detail.is_empty() { ROW } else { 72.0 });
        let tapped = self.tap(id, r);
        if tapped {
            self.feel(Feel::Click);
        }
        let (ink, soft, y) = (self.theme.ink, self.theme.soft, r.center().1);
        let first = if detail.is_empty() { y + 6.0 } else { y - 4.0 };
        self.p
            .text(r.x + 18.0, first, title, 17.0, MEDIUM, ink, Align::Left);
        self.p.text(
            r.x + 18.0,
            y + 17.0,
            detail,
            13.5,
            REGULAR,
            soft,
            Align::Left,
        );
        self.knob(id, (r.x + r.w - 46.0, y), on);
        tapped
    }

    /// Only the switch itself, around a point.
    pub fn knob(&mut self, id: Id, (x, y): (f32, f32), on: bool) {
        let down = self.pressed(id);
        let target = f32::from(u8::from(on));
        let at = self.to(nth(id, 7004), target, 0.32, 0.72);
        let lit = self.to(nth(id, 7005), target, 0.22, 1.0).clamp(0.0, 1.0);
        let track = Rect::new(x - 27.0, y - 16.0, 54.0, 32.0);
        let off = faded(self.theme.ink, 0.17);
        self.p
            .shape(track, Look::paint(mix(off, self.theme.accent, lit), 16.0));
        // The knob stretches a little under the finger.
        let wide = 24.0 + down * 6.0;
        let left = track.x + 4.0 + at * (track.w - 8.0 - wide);
        let knob = Rect::new(left, track.y + 4.0, wide, 24.0);
        let shade = rgb(0x04121A, 0.16);
        self.p.shadow(knob, 12.0, 5.0, shade);
        self.p.shape(knob, Look::paint(rgb(0xFFFFFF, 1.0), 12.0));
    }

    /// A row where one of a few things is chosen. The light moves to the new one.
    pub fn choice(
        &mut self,
        id: Id,
        title: &str,
        options: &[&str],
        chosen: usize,
    ) -> Option<usize> {
        let tall = if title.is_empty() { 64.0 } else { 100.0 };
        let r = self.next_row(tall);
        let ink = self.theme.ink;
        self.p.text(
            r.x + 18.0,
            r.y + 32.0,
            title,
            17.0,
            MEDIUM,
            ink,
            Align::Left,
        );
        let bar = Rect::new(r.x + 14.0, r.y + tall - 54.0, r.w - 28.0, 42.0);
        self.segments(id, bar, options, chosen)
    }

    pub fn segments(
        &mut self,
        id: Id,
        bar: Rect,
        options: &[&str],
        chosen: usize,
    ) -> Option<usize> {
        let round = bar.h / 2.0;
        let track = faded(self.theme.ink, 0.08);
        self.p.shape(bar, Look::paint(track, round));
        let step = bar.w / options.len() as f32;
        let at = self.to(nth(id, 7006), chosen as f32, 0.34, 0.8);
        // Its leading edge hurries ahead, so it stretches on the way.
        let ahead = self.to(nth(id, 7007), chosen as f32, 0.22, 0.95);
        let (low, high) = (at.min(ahead), at.max(ahead));
        let lit = Rect::new(
            bar.x + low * step + 3.0,
            bar.y + 3.0,
            step * (1.0 + high - low) - 6.0,
            bar.h - 6.0,
        );
        self.p
            .shape(lit, Look::paint(self.theme.accent, round - 3.0));
        let mut picked = None;
        for (i, option) in options.iter().enumerate() {
            let r = Rect::new(bar.x + i as f32 * step, bar.y, step, bar.h);
            if self.tap(nth(id, i), r.grow(4.0)) && i != chosen {
                picked = Some(i);
                self.feel(Feel::Click);
            }
            let near = (1.0 - (at - i as f32).abs()).clamp(0.0, 1.0);
            let color = mix(self.theme.ink, self.theme.on_accent, near);
            let down = self.pressed(nth(id, i));
            let size = 15.0 - down * 0.8;
            let (x, y) = r.center();
            self.p
                .text(x, y + 5.2, option, size, BOLD, color, Align::Center);
        }
        picked
    }

    /// A row with a slider from 0 to 1. The new value, if a finger moved it.
    pub fn slider(&mut self, id: Id, icon: Icon, title: &str, value: f32) -> Option<f32> {
        let r = self.next_row(82.0);
        self.level(
            id,
            Rect::new(r.x + 12.0, r.y + 12.0, r.w - 24.0, 58.0),
            icon,
            title,
            value,
        )
    }

    /// A bar of light up to the finger.
    pub fn level(
        &mut self,
        id: Id,
        base: Rect,
        icon: Icon,
        title: &str,
        value: f32,
    ) -> Option<f32> {
        self.hot(id, base, Kind::Slide);
        let mut new = None;
        let mut pull = 0.0;
        for s in self.samples(id) {
            let start = nth(id, 7008);
            let before = self.memory.numbers.entry(start).or_insert(value).to_owned();
            if matches!(s.phase, Phase::Up | Phase::Cancel) {
                self.memory.numbers.remove(&start);
                continue;
            }
            let wanted = before + (s.x - s.x0) / base.w;
            let within = wanted.clamp(0.0, 1.0);
            pull = rubber_band(f64::from((wanted - within) * 2.0), 1.0) as f32;
            new = Some(within);
        }
        if let Some((x, _)) = self.tapped(id) {
            new = Some(((x - base.x) / base.w).clamp(0.0, 1.0));
        }
        let held = self.held(id);
        if held && new.is_none() {
            pull = self
                .memory
                .numbers
                .get(&nth(id, 7009))
                .copied()
                .unwrap_or(0.0);
        }
        self.memory.numbers.insert(nth(id, 7009), pull);
        let pull = if held {
            self.to(nth(id, 7010), pull, 0.05, 1.0)
        } else {
            self.to(nth(id, 7010), 0.0, 0.3, 0.6)
        };
        let grown = self.to(nth(id, 7011), f32::from(u8::from(held)), 0.24, 0.9);
        let shown = new.unwrap_or(value);
        let level = if held {
            self.to(nth(id, 7012), shown, 0.03, 1.0)
        } else {
            self.to(nth(id, 7012), shown, 0.26, 1.0)
        };
        let tall = base.h + grown * 6.0 - pull.abs() * 8.0;
        let r = Rect::new(
            base.x + pull.min(0.0) * 14.0,
            base.center().1 - tall / 2.0,
            base.w + pull.abs() * 14.0,
            tall,
        );
        let edge = r.x + r.w * level;
        let light = Light::UpTo {
            x: edge,
            color: self.theme.accent,
        };
        let track = faded(self.theme.ink, 0.09);
        self.p.shape(r, Look::paint(track, 20.0).lit(light));
        let middle = base.center().1;
        let all = r.grow(4.0);
        let lit = Rect::new(all.x, all.y, edge - all.x, all.h);
        let unlit = Rect::new(edge, all.y, all.x + all.w - edge, all.h);
        let percent = format!("{:.0}%", level * 100.0);
        for (area, color) in [(lit, self.theme.on_accent), (unlit, self.theme.ink)] {
            if area.w > 0.0 {
                self.clipped(area, |ui| {
                    ui.p.icon(base.x + 30.0, middle, icon, 25.0, color);
                    let y = middle + 5.6;
                    ui.p.text(base.x + 56.0, y, title, 16.0, MEDIUM, color, Align::Left);
                    let right = base.x + base.w - 18.0;
                    ui.p.text(right, y, &percent, 16.0, BOLD, color, Align::Right);
                });
            }
        }
        new
    }

    pub fn button(&mut self, id: Id, r: Rect, label: &str, style: Style) -> bool {
        let tapped = self.tap(id, r.grow(4.0));
        let down = self.pressed(id);
        if tapped {
            self.feel(Feel::Click);
        }
        let t = self.theme;
        let (fill, color) = match style {
            Style::Accent => (t.accent, t.on_accent),
            Style::Quiet => (faded(t.ink, 0.09), t.ink),
            Style::Alert => (t.alert, t.on_accent),
        };
        let fill = mix(fill, [t.ink[0], t.ink[1], t.ink[2], fill[3]], down * 0.16);
        let round = (r.h / 2.0).min(26.0);
        self.group((0.0, 0.0), 1.0 - down * 0.05, r.center(), 1.0, |ui| {
            ui.p.shape(r, Look::paint(fill, round));
            let (x, y) = r.center();
            ui.p.text(x, y + 6.0, label, 17.0, BOLD, color, Align::Center);
        });
        tapped
    }

    /// A round button with an icon.
    pub fn round(
        &mut self,
        id: Id,
        (x, y): (f32, f32),
        size: f32,
        icon: Icon,
        style: Style,
    ) -> bool {
        let r = Rect::new(x - size / 2.0, y - size / 2.0, size, size);
        let tapped = self.tap(id, r.grow(6.0));
        let down = self.pressed(id);
        if tapped {
            self.feel(Feel::Click);
        }
        let t = self.theme;
        let (fill, color) = match style {
            Style::Accent => (t.accent, t.on_accent),
            Style::Quiet => (faded(t.ink, 0.09 + down * 0.08), t.ink),
            Style::Alert => (t.alert, t.on_accent),
        };
        self.group((0.0, 0.0), 1.0 - down * 0.10, (x, y), 1.0, |ui| {
            ui.p.shape(r, Look::paint(fill, size / 2.0));
            ui.p.icon(x, y, icon, size * 0.48, color);
        });
        tapped
    }

    /// Digits that all take the same room, so that a running clock stands still.
    /// How much room `digits` takes.
    pub fn digits_width(&mut self, text: &str, size: f32) -> f32 {
        let digit = self.p.width("0", size, HEAVY);
        let digit = digit.max(self.p.width("4", size, HEAVY)) * 0.97;
        let mut all = 0.0;
        for c in text.chars() {
            all += match c {
                '0'..='9' => digit,
                _ => self.p.width(c.encode_utf8(&mut [0; 4]), size, HEAVY),
            };
        }
        all
    }

    pub fn digits(&mut self, x: f32, y: f32, text: &str, size: f32, color: Color, align: Align) {
        let wide = self
            .p
            .width("0", size, HEAVY)
            .max(self.p.width("4", size, HEAVY))
            * 0.97;
        let room = |p: &mut Painter, c: &str| {
            if c.as_bytes()[0].is_ascii_digit() {
                wide
            } else {
                p.width(c, size, HEAVY)
            }
        };
        let mut buffer = [0; 4];
        let all = self.digits_width(text, size);
        let mut x = match align {
            Align::Left => x,
            Align::Center => x - all / 2.0,
            Align::Right => x - all,
        };
        for c in text.chars() {
            let c = c.encode_utf8(&mut buffer);
            let room = room(self.p, c);
            let middle = x + room / 2.0;
            self.p.text(middle, y, c, size, HEAVY, color, Align::Center);
            x += room;
        }
    }
}

/// Pages on top of each other. The way to the next one and back can be turned around at any point.
pub(crate) struct Stack<T> {
    pages: Vec<T>,
    /// Which page is in front, and where the picture is on its way there.
    front: usize,
    depth: Spring,
    from: f64,
}

impl<T: Copy + PartialEq> Stack<T> {
    pub fn new(first: T) -> Self {
        Self {
            pages: vec![first],
            front: 0,
            depth: Spring::new(0.0, 0.36, 1.0),
            from: 0.0,
        }
    }

    pub fn push(&mut self, page: T) {
        self.pages.truncate(self.front + 1);
        self.pages.push(page);
        self.front += 1;
        self.depth.release(self.depth.velocity());
        self.depth.set_target(self.front as f64);
    }

    pub fn pop(&mut self) {
        self.front = self.front.saturating_sub(1);
        self.depth.release(self.depth.velocity());
        self.depth.set_target(self.front as f64);
    }

    /// The pages from the first one to the one in front.
    pub fn way(&self) -> &[T] {
        &self.pages[..=self.front]
    }

    /// Whether a page is there, also if it is just leaving.
    pub fn contains(&self, page: T) -> bool {
        self.pages.contains(&page)
    }

    pub fn front(&self) -> T {
        self.pages[self.front]
    }

    /// Goes straight to a page, for the start and for pictures.
    pub fn jump(&mut self, pages: &[T]) {
        self.pages = pages.to_vec();
        self.front = pages.len() - 1;
        self.depth.jump(self.front as f64);
    }

    /// Draws the page in front, and while it moves the one below. A finger from the left edge goes back.
    pub fn show(&mut self, ui: &mut Ui, mut draw: impl FnMut(&mut Ui, T)) {
        const EDGE: Id = id("the edge that goes back");
        for s in ui.samples(EDGE) {
            match s.phase {
                Phase::Down => {
                    self.from = self.depth.value();
                    self.depth.hold(self.from);
                }
                Phase::Move => {
                    let to = self.from - f64::from((s.x - s.x0) / WIDTH);
                    self.depth
                        .hold(to.clamp(0.0, self.from.max(self.front as f64)));
                }
                Phase::Up | Phase::Cancel => {
                    let speed = -f64::from(s.vx / WIDTH);
                    self.depth.release(speed);
                    let goes = self.depth.value() + speed * 0.12;
                    if self.front > 0 && goes < self.front as f64 - 0.4 {
                        self.front -= 1;
                    }
                    self.depth.set_target(self.front as f64);
                }
            }
        }
        let depth = ui.spring(&mut self.depth, 0.0006);
        if self.depth.value() == self.depth.target() {
            self.pages.truncate(self.front + 1);
        }
        let low = depth.floor().max(0.0) as usize;
        for i in low..=low + 1 {
            let Some(&page) = self.pages.get(i) else {
                break;
            };
            let away = i as f32 - depth; // 1: still to the right, -1: covered
            if away >= 1.0 || away <= -1.0 {
                continue;
            }
            // The page below moves only a little, and darkens.
            let calm = ui.system.calm;
            let x = if calm {
                away.max(0.0) * 26.0
            } else if away > 0.0 {
                away * WIDTH
            } else {
                away * WIDTH * 0.28
            };
            let deaf = ui.deaf;
            ui.deaf |= i != self.front || away.abs() > 0.25;
            let all = Rect::new(0.0, 0.0, WIDTH, HEIGHT);
            if away > 0.0 && !calm {
                let dark = rgb(0x02090D, 0.30 * (1.0 - away));
                let edge = Rect::new(x, 0.0, WIDTH, HEIGHT);
                ui.p.shadow(edge, 0.0, 18.0, dark);
            }
            let window = Rect::new(x, 0.0, WIDTH, HEIGHT);
            ui.clipped(window, |ui| {
                let come = if calm { 1.0 - away.max(0.0) } else { 1.0 };
                ui.group((x, 0.0), 1.0, (0.0, 0.0), come, |ui| draw(ui, page));
            });
            if away < 0.0 && !calm {
                let dark = rgb(0x02090D, -away * 0.28);
                ui.p.shape(all, Look::paint(dark, 0.0));
            }
            ui.deaf = deaf;
        }
        if self.front > 0 {
            ui.hot(EDGE, Rect::new(0.0, 96.0, 26.0, HEIGHT - 96.0), Kind::Swipe);
        }
    }
}
