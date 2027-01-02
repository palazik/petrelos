// SPDX-License-Identifier: GPL-3.0-or-later
//! What happened while nobody looked. Only things that really did: each notice is posted by the part
//! that knows of it.
//!
//! A new one comes in at the top for a moment. Then it stays on the lock screen and above the controls
//! until somebody throws it aside, taps it or clears all.

use std::borrow::Cow;

use petrel_motion::Spring;
use petrel_render::{Align, Color, Glass, Icon, Look, Painter, Rect, rgb};

use crate::apps::{APPS, SETTINGS};
use crate::system::{Charge, System};
use crate::wifi::fit;
use crate::{BOLD, FOAM, MARGIN, MEDIUM, WIDTH, ease, faded, icons, lerp, part, time};

/// How many are kept.
const MOST: usize = 30;
/// How many fit on a screen at once.
const SHOWN: usize = 3;
/// How long a new one stays at the top, in seconds.
const STAYS: f64 = 4.5;
const TALL: f32 = 58.0;
const GAP: f32 = 8.0;
const ROUND: f32 = 22.0;
const LEFT: f32 = MARGIN - 6.0;
const WIDE: f32 = WIDTH - LEFT * 2.0;
/// Where the first one is above the controls, and on the lock screen.
pub(crate) const IN_CONTROLS: f32 = 192.0;
pub(crate) const ON_LOCK: f32 = 322.0;

/// Where a tap on a notice leads: an app, and one of its pages.
pub(crate) type Goal = Option<(usize, Option<String>)>;

#[derive(Clone, Debug)]
pub(crate) struct Notice {
    /// A new one takes the place of an older one about the same thing.
    pub about: Cow<'static, str>,
    pub icon: Icon,
    pub color: u32,
    pub title: String,
    pub text: String,
    pub goal: Goal,
}

struct Kept {
    notice: Notice,
    /// Local time when it was posted, if that is known.
    wall: Option<i64>,
    /// Which place it has, from above. It slides there.
    place: Spring,
    /// How far it is thrown aside.
    aside: Spring,
    leaves: bool,
}

/// Where a finger is that came down on a notice.
struct Finger {
    slot: usize,
    x0: f32,
    y0: f32,
    time: f64,
    /// Which one, by its number in the list.
    on: Target,
    sideways: bool,
}

#[derive(Clone, Copy, PartialEq, Eq)]
enum Target {
    Kept(usize),
    Banner,
    Clear,
}

pub(crate) enum Tap {
    Nothing,
    /// The finger is not for anybody else.
    Taken,
    /// It is for somebody else after all, and came down here.
    Passed((f32, f32), f64),
    Open(Goal),
}

/// Where the notices are now.
#[derive(Clone, Copy, Debug, PartialEq)]
pub(crate) struct Scene {
    /// Where the first one is.
    pub top: f32,
    /// From 0 to 1, how much they are there.
    pub come: f32,
    /// A finger can reach them.
    pub open: bool,
    /// A new one may come in at the top.
    pub banner: bool,
    /// The list can be cleared.
    pub clears: bool,
}

pub(crate) struct Notices {
    kept: Vec<Kept>,
    /// The newest one, at the top for a moment, and since when.
    banner: Option<(Notice, f64)>,
    /// How far it has come.
    come: Spring,
    finger: Option<Finger>,
    scene: Scene,
    charge: Option<Charge>,
    /// How much the button that clears them is there.
    clears: Spring,
}

impl Notices {
    pub fn new() -> Self {
        Self {
            kept: Vec::new(),
            banner: None,
            come: Spring::new(0.0, 0.4, 0.84),
            finger: None,
            scene: Scene {
                top: IN_CONTROLS,
                come: 0.0,
                open: false,
                banner: false,
                clears: false,
            },
            charge: None,
            clears: Spring::new(0.0, 0.26, 1.0),
        }
    }

    #[cfg(test)]
    pub fn is_empty(&self) -> bool {
        self.kept.iter().all(|kept| kept.leaves)
    }

    /// Keeps one. It also comes in at the top, unless it is `quiet`.
    pub fn post(&mut self, mut notice: Notice, system: &System, quiet: bool) {
        let app = notice.goal.as_ref().map(|goal| goal.0);
        if app.and_then(|app| system.silent.get(app)) == Some(&true) {
            return;
        }
        // The settings have no secrets in theirs.
        if let Some(app) = app.filter(|&app| app != SETTINGS && system.is_private(app)) {
            APPS[app].name.clone_into(&mut notice.title);
            "Open it to see what is new".clone_into(&mut notice.text);
        }
        let same = |kept: &&mut Kept| !kept.leaves && kept.notice.about == notice.about;
        if quiet && let Some(kept) = self.kept.iter_mut().find(same) {
            // Only its words change. It stays where it is, also under a finger.
            if let Some((shown, _)) = self.banner.as_mut().filter(|b| b.0.about == notice.about) {
                shown.clone_from(&notice);
            }
            kept.notice = notice;
            return;
        }
        self.let_go();
        self.kept.retain(|kept| kept.notice.about != notice.about);
        if !quiet && !system.taste.quiet {
            self.banner = Some((notice.clone(), system.now));
            self.come.set_target(1.0);
        }
        let mut place = Spring::new(-1.0, 0.4, 0.9);
        place.set_target(0.0);
        let kept = Kept {
            notice,
            wall: system.wall,
            place,
            aside: Spring::new(0.0, 0.3, 1.0),
            leaves: false,
        };
        self.kept.insert(0, kept);
        self.kept.truncate(MOST);
        self.arrange();
    }

    /// Takes one back that is not true any more.
    pub fn withdraw(&mut self, about: &str) {
        self.take_back(|notice| notice.about == about);
    }

    /// Makes room for one more that leads to this app, of which there may be `most`.
    pub fn make_room(&mut self, app: usize, about: &str, most: usize) {
        let of_it = |kept: &&Kept| {
            let goal = kept.notice.goal.as_ref();
            goal.is_some_and(|goal| goal.0 == app) && kept.notice.about != about
        };
        let all: Vec<_> = self.kept.iter().filter(of_it).collect();
        if all.len() >= most
            && let Some(oldest) = all.last()
        {
            let oldest = oldest.notice.about.clone();
            self.withdraw(&oldest);
        }
    }

    /// Takes those back that lead to an app that is not there any more.
    pub fn forget_apps(&mut self, there: impl Fn(usize) -> bool) {
        let gone = |notice: &Notice| notice.goal.as_ref().is_some_and(|goal| !there(goal.0));
        if self.kept.iter().any(|kept| gone(&kept.notice)) {
            self.take_back(gone);
        }
    }

    fn take_back(&mut self, gone: impl Fn(&Notice) -> bool) {
        self.let_go();
        self.kept.retain(|kept| !gone(&kept.notice));
        if self.banner.as_ref().is_some_and(|(notice, _)| gone(notice)) {
            self.banner = None;
        }
        self.arrange();
    }

    /// Looks at the battery, and says so when it is nearly empty or full, or when the saver `begins`.
    pub fn watch(&mut self, charge: Option<Charge>, begins: bool, system: &System) {
        let before = std::mem::replace(&mut self.charge, charge);
        let Some(now) = charge else {
            return;
        };
        let was = before.unwrap_or(now);
        if now.charging && !was.charging {
            self.withdraw("battery");
        }
        let fell = |to: u8| !now.charging && was.percent > to && now.percent <= to;
        let (title, text, color) = if fell(5) {
            ("Battery almost empty", "It switches off soon", 0xC8503A)
        } else if begins {
            ("Battery saver is on", "It ends on the charger", 0xA87A28)
        } else if fell(10) {
            ("Battery very low", "Time to plug it in", 0xC8503A)
        } else if fell(20) {
            ("Battery low", "A tap leads to the battery saver", 0xC8503A)
        } else if now.charging && was.percent < 100 && now.percent == 100 {
            ("Battery full", "It can come off the cable", 0x3B7350)
        } else {
            return;
        };
        let notice = Notice {
            about: "battery".into(),
            icon: icons::BATTERY,
            color,
            title: title.to_owned(),
            text: format!("{}%. {text}", now.percent),
            goal: Some((SETTINGS, Some("battery".to_owned()))),
        };
        self.post(notice, system, false);
    }

    /// True if the one at the top begins to leave.
    pub fn check(&mut self, now: f64) -> bool {
        let held = (self.finger.as_ref()).is_some_and(|own| own.on == Target::Banner);
        let Some((_, since)) = &self.banner else {
            return false;
        };
        let over = !held && self.come.target() == 1.0 && now - since > STAYS;
        if over {
            self.come.set_target(0.0);
        }
        over
    }

    fn arrange(&mut self) {
        let mut place = 0.0;
        for kept in self.kept.iter_mut().filter(|kept| !kept.leaves) {
            kept.place.set_target(place);
            place += 1.0;
        }
    }

    fn clear(&mut self) {
        for kept in &mut self.kept {
            kept.leaves = true;
            kept.aside.set_target(f64::from(WIDTH));
        }
    }

    /// The finger is not for them any more, and what it held goes back.
    fn let_go(&mut self) {
        let Some(finger) = self.finger.take() else {
            return;
        };
        let (held, place) = match finger.on {
            Target::Kept(i) => (&mut self.kept[i].aside, 0.0),
            Target::Banner => (&mut self.come, 1.0),
            Target::Clear => return,
        };
        held.release(0.0);
        held.set_target(place);
    }

    /// The screen goes off.
    pub fn rest(&mut self) {
        self.let_go();
        self.banner = None;
        self.come.jump(0.0);
    }

    fn row(&self, place: f32) -> Rect {
        Rect::new(LEFT, self.scene.top + place * (TALL + GAP), WIDE, TALL)
    }

    /// Where the button is that clears all of them: below the last one.
    fn clearing(&self) -> Option<Rect> {
        let count = self.kept.iter().filter(|kept| !kept.leaves).count();
        (self.scene.clears && count > 0).then(|| self.button())
    }

    fn button(&self) -> Rect {
        Rect::new(LEFT + WIDE - 88.0, self.scene.top - 42.0, 88.0, 32.0)
    }

    const BANNER: Rect = Rect::new(LEFT, 12.0, WIDE, 68.0);

    fn at(&self, x: f32, y: f32) -> Option<Target> {
        if self.banner.is_some() && self.come.target() == 1.0 && Self::BANNER.contains(x, y) {
            return Some(Target::Banner);
        }
        if !self.scene.open {
            return None;
        }
        if self.clearing().is_some_and(|r| r.grow(6.0).contains(x, y)) {
            return Some(Target::Clear);
        }
        self.kept
            .iter()
            .position(|kept| {
                let place = kept.place.target() as f32;
                !kept.leaves && place < SHOWN as f32 && self.row(place).contains(x, y)
            })
            .map(Target::Kept)
    }

    pub fn down(&mut self, slot: usize, (x, y): (f32, f32), time: f64) -> Tap {
        if self.finger.is_some() {
            return Tap::Nothing;
        }
        let Some(on) = self.at(x, y) else {
            return Tap::Nothing;
        };
        self.finger = Some(Finger {
            slot,
            x0: x,
            y0: y,
            time,
            on,
            sideways: false,
        });
        Tap::Taken
    }

    pub fn moved(&mut self, slot: usize, (x, y): (f32, f32)) -> Tap {
        let Some(finger) = self.finger.as_mut().filter(|own| own.slot == slot) else {
            return Tap::Nothing;
        };
        let (mx, my) = (x - finger.x0, y - finger.y0);
        if finger.on == Target::Banner {
            self.come.hold(f64::from(1.0 + my.min(0.0) / 90.0));
            return Tap::Taken;
        }
        if !finger.sideways && mx.hypot(my) > 9.0 {
            if my.abs() > mx.abs() || finger.on == Target::Clear {
                // It pulls at what is behind.
                let (from, time) = ((finger.x0, finger.y0), finger.time);
                self.finger = None;
                return Tap::Passed(from, time);
            }
            finger.sideways = true;
        }
        if finger.sideways
            && let Target::Kept(i) = finger.on
        {
            self.kept[i].aside.hold(f64::from(mx));
        }
        Tap::Taken
    }

    pub fn up(&mut self, slot: usize, cancelled: bool, now: f64) -> Tap {
        let Some(finger) = self.finger.take_if(|own| own.slot == slot) else {
            return Tap::Nothing;
        };
        match finger.on {
            Target::Banner => {
                let far = 1.0 - self.come.value();
                self.come.release(0.0);
                self.come.set_target(1.0);
                if far > 0.16 {
                    self.come.set_target(0.0);
                } else if let Some((_, since)) = self.banner.as_mut().filter(|_| far > 0.05) {
                    *since = now;
                } else if !cancelled && let Some((notice, _)) = &self.banner {
                    let (goal, about) = (notice.goal.clone(), notice.about.clone());
                    self.come.set_target(0.0);
                    if goal.is_some() {
                        self.kept.retain(|kept| kept.notice.about != about);
                        self.arrange();
                        return Tap::Open(goal);
                    }
                }
            }
            Target::Clear if !cancelled => self.clear(),
            Target::Clear => {}
            Target::Kept(i) => {
                let kept = &mut self.kept[i];
                let far = kept.aside.value();
                kept.aside.release(0.0);
                if !cancelled && far.abs() > 90.0 {
                    kept.leaves = true;
                    kept.aside.set_target(f64::from(WIDTH).copysign(far));
                    self.arrange();
                } else {
                    kept.aside.set_target(0.0);
                    if !cancelled && !finger.sideways && kept.notice.goal.is_some() {
                        let goal = self.kept.remove(i).notice.goal;
                        self.arrange();
                        return Tap::Open(goal);
                    }
                }
            }
        }
        Tap::Taken
    }

    /// Moves everything on. True while something moves.
    pub fn advance(&mut self, dt: f64, scene: Scene) -> bool {
        self.scene = scene;
        let mut moving = false;
        if self.banner.is_some() {
            if !scene.banner {
                // It is in the list, which is on the screen.
                self.come.set_target(0.0);
            }
            self.come.advance(dt);
            moving = !self.come.settled(0.004);
            if !moving && self.come.target() == 0.0 {
                self.banner = None;
            }
        }
        for kept in &mut self.kept {
            kept.place.advance(dt);
            kept.aside.advance(dt);
            moving |= !kept.place.settled(0.002) | !kept.aside.settled(0.2);
        }
        let clears = self.clearing().is_some();
        self.clears.set_target(f64::from(u8::from(clears)));
        self.clears.advance(dt);
        moving |= !self.clears.settled(0.004);
        let before = self.kept.len();
        if self.finger.is_none() {
            self.kept
                .retain(|kept| !kept.leaves || kept.aside.value().abs() < f64::from(WIDTH) * 0.95);
        }
        moving | (self.kept.len() != before)
    }

    pub fn draw(&self, p: &mut Painter, long: bool) {
        let come = self.scene.come;
        if come > 0.003 {
            let drop = (1.0 - ease(come)) * -46.0;
            p.group((0.0, drop), 1.0, (0.0, 0.0), come, |p| self.list(p, long));
        }
    }

    fn list(&self, p: &mut Painter, long: bool) {
        for kept in self.kept.iter().rev() {
            let place = kept.place.value() as f32;
            // What does not fit waits behind the last one.
            let seen = part(place, SHOWN as f32, SHOWN as f32 - 1.0) * part(place, -1.0, 0.0);
            if seen < 0.01 {
                continue;
            }
            let aside = kept.aside.value() as f32;
            let seen = seen * (1.0 - part(aside.abs(), 60.0, WIDTH));
            let r = self.row(place);
            p.group((aside, 0.0), 1.0, (0.0, 0.0), seen, |p| {
                p.shape(r, self.glass(ROUND));
                let when = kept.wall.map(|wall| time::minute(wall, long));
                write(p, r, &kept.notice, when.as_deref());
            });
        }
        let count = self.kept.iter().filter(|kept| !kept.leaves).count();
        let clears = self.clears.value().clamp(0.0, 1.0) as f32;
        if clears > 0.01 {
            let r = self.button();
            p.group((0.0, 0.0), 0.9 + 0.1 * clears, r.center(), clears, |p| {
                p.shape(r, self.glass(16.0));
                let (x, y) = r.center();
                let text = match count.saturating_sub(SHOWN) {
                    0 => "Clear".to_owned(),
                    more => format!("Clear, +{more}"),
                };
                let text = fit(p, &text, 13.5, MEDIUM, r.w - 8.0);
                p.text(x, y + 5.0, &text, 13.5, MEDIUM, FOAM, Align::Center);
            });
        } else if count > SHOWN {
            let y = self.row(SHOWN as f32).y + 12.0;
            let text = format!("and {} more", count - SHOWN);
            let soft = faded(FOAM, 0.7);
            p.text(WIDTH / 2.0, y, &text, 14.0, MEDIUM, soft, Align::Center);
        }
    }

    /// The controls have a veil behind them already.
    fn glass(&self, radius: f32) -> Look {
        let glass = if self.scene.clears {
            Glass::OfVeil
        } else {
            Glass::Own(5.0)
        };
        Look::glass(GLASS, radius, glass)
    }

    /// The newest one, over everything.
    pub fn draw_banner(&self, p: &mut Painter) {
        let Some((notice, _)) = &self.banner else {
            return;
        };
        let come = self.come.value() as f32;
        let r = Self::BANNER;
        let y = lerp(-r.h - 30.0, 0.0, come);
        p.group((0.0, y), 1.0, (0.0, 0.0), 1.0, |p| {
            p.shadow(r, 26.0, 20.0, rgb(0x02090D, 0.4));
            p.shape(r, Look::glass(rgb(0x0C2933, 0.78), 26.0, Glass::Own(5.0)));
            write(p, r, notice, None);
        });
    }

    #[cfg(test)]
    pub fn forget(&mut self) {
        self.kept.clear();
        self.rest();
    }

    #[cfg(test)]
    pub fn titles(&self) -> Vec<&str> {
        let there = self.kept.iter().filter(|kept| !kept.leaves);
        there.map(|kept| kept.notice.title.as_str()).collect()
    }

    #[cfg(test)]
    pub fn banner(&self) -> Option<&str> {
        let (notice, _) = self.banner.as_ref()?;
        Some(&notice.title)
    }
}

const GLASS: Color = rgb(0x0C2933, 0.62);

fn write(p: &mut Painter, r: Rect, notice: &Notice, when: Option<&str>) {
    let y = r.center().1;
    let sign = Rect::new(r.x + 12.0, y - 18.0, 36.0, 36.0);
    p.shape(sign, Look::paint(rgb(notice.color, 1.0), 12.0));
    p.icon(sign.center().0, y, notice.icon, 22.0, FOAM);
    let x = r.x + 60.0;
    let mut wide = r.w - 76.0;
    let soft = faded(FOAM, 0.75);
    if let Some(when) = when {
        let right = r.x + r.w - 16.0;
        p.text(right, y - 4.0, when, 13.0, MEDIUM, soft, Align::Right);
        wide -= p.width(when, 13.0, MEDIUM) + 10.0;
    }
    let title = fit(p, &notice.title, 15.5, BOLD, wide);
    p.text(x, y - 4.0, &title, 15.5, BOLD, FOAM, Align::Left);
    let text = fit(p, &notice.text, 14.0, MEDIUM, r.w - 76.0);
    p.text(x, y + 15.0, &text, 14.0, MEDIUM, soft, Align::Left);
}
