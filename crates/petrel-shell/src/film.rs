// SPDX-License-Identifier: GPL-3.0-or-later
//! Films of the screen: whether one is being made, and the red sign at the top that tells so and ends
//! it. Whoever draws the shell makes them, and the shell only asks for it.

use std::path::PathBuf;

use petrel_motion::Spring;
use petrel_render::{Color, Look, Rect, rgb};

use crate::notices::Notice;
use crate::ui::Ui;
use crate::{FOAM, apps, files, icons, time};

const RED: Color = rgb(0xD63A2B, 1.0);
const SIZE: f32 = 13.5;
const TOP: f32 = 17.0;
const TALL: f32 = 24.0;

/// What kind of film is asked for.
#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub struct Filming {
    /// As large as the screen, and not half of it in both directions.
    pub full: bool,
}

/// What the rest of the shell knows about it.
#[derive(Default)]
pub(crate) struct Film {
    /// Somebody is there who makes them.
    pub can: bool,
    pub wanted: bool,
    /// What is in front shall go away first, so that the film does not begin with it.
    pub clears: bool,
    /// Since when it runs.
    pub since: Option<f64>,
    pub full: bool,
    /// Fingers are seen in it.
    pub fingers: bool,
    /// Keys for a passcode or a hidden password are on the screen, and the film must not show which ones
    /// are pressed.
    pub hides: bool,
}

impl Film {
    pub fn toggle(&mut self) {
        self.wanted = self.can && !self.wanted;
        self.clears = self.wanted;
    }

    pub fn is_asked(&self) -> Filming {
        Filming { full: self.full }
    }

    /// Whether fingers are drawn. `always` is for somebody who wants to see them without a film, too.
    pub fn shows_fingers(&self, always: bool) -> bool {
        !self.hides && (always || (self.fingers && self.since.is_some()))
    }
}

/// Where the sign may be.
#[derive(Clone, Copy)]
pub(crate) struct Place {
    /// Its left side: beside the time, if that is at the top.
    pub x: f32,
    /// Nothing else is in front of it.
    pub free: bool,
}

pub(crate) struct Sign {
    come: Spring,
    /// What it covers, while a finger can reach it.
    area: Option<Rect>,
    finger: Option<(usize, (f32, f32), f64)>,
    press: Spring,
    /// The last time it told, in seconds.
    told: i64,
}

pub(crate) enum Tap {
    Nothing,
    /// The finger is not for anybody else.
    Taken,
    /// It is for somebody else after all, and came down here.
    Passed((f32, f32), f64),
    End,
}

/// "0:07". Hours are minutes too: there is no room for more.
fn passed(seconds: i64) -> String {
    format!("{}:{:02}", seconds / 60, seconds % 60)
}

impl Sign {
    pub fn new() -> Self {
        Self {
            come: Spring::new(0.0, 0.36, 0.8),
            area: None,
            finger: None,
            press: Spring::new(0.0, 0.16, 1.0),
            told: 0,
        }
    }

    /// True if it has to tell another time.
    pub fn check(&self, film: &Film, now: f64) -> bool {
        film.since
            .is_some_and(|since| (now - since) as i64 != self.told)
    }

    /// The screen goes off.
    pub fn forget(&mut self) {
        self.finger = None;
        self.press.jump(0.0);
    }

    pub fn down(&mut self, finger: usize, (x, y): (f32, f32), time: f64) -> Tap {
        if self.finger.is_some() || !self.area.is_some_and(|area| area.contains(x, y)) {
            return Tap::Nothing;
        }
        self.finger = Some((finger, (x, y), time));
        self.press.set_target(1.0);
        Tap::Taken
    }

    pub fn moved(&mut self, finger: usize, (x, y): (f32, f32)) -> Tap {
        let Some((_, from, time)) = self.finger.filter(|own| own.0 == finger) else {
            return Tap::Nothing;
        };
        if (x - from.0).hypot(y - from.1) < 9.0 {
            return Tap::Taken;
        }
        // It pulls at the controls.
        self.finger = None;
        self.press.set_target(0.0);
        Tap::Passed(from, time)
    }

    pub fn up(&mut self, finger: usize, cancelled: bool) -> Tap {
        if self.finger.take_if(|own| own.0 == finger).is_none() {
            return Tap::Nothing;
        }
        self.press.set_target(0.0);
        if cancelled || self.area.is_none() {
            Tap::Taken
        } else {
            Tap::End
        }
    }

    /// True while it moves.
    pub fn draw(&mut self, ui: &mut Ui, place: Place) -> bool {
        let since = ui.system.film.since;
        let there = since.is_some() && place.free;
        self.come.set_target(f64::from(u8::from(there)));
        self.come.advance(ui.dt());
        self.press.advance(ui.dt());
        let moving = !self.come.settled(0.002) | !self.press.settled(0.002);
        if let Some(since) = since {
            self.told = ((ui.now() - since) as i64).max(0);
        }
        let come = self.come.value() as f32;
        if come < 0.01 {
            self.area = None;
            return moving;
        }
        let text = passed(self.told);
        let wide = ui.digits_width(&text, SIZE) + 31.0;
        let r = Rect::new(place.x, TOP, wide, TALL);
        // A finger needs more room than the eye.
        let reach = Rect::new(r.x - 9.0, 0.0, r.w + 18.0, r.y + r.h + 10.0);
        self.area = there.then_some(reach);
        let size = come.max(0.1) * (1.0 - self.press.value() as f32 * 0.08);
        let up = (0.0, (come - 1.0) * 26.0);
        ui.group(up, size, r.center(), come.min(1.0), |ui| {
            ui.p.shape(r, Look::paint(RED, TALL / 2.0));
            let y = r.center().1;
            let dot = Rect::new(r.x + 10.0, y - 3.5, 7.0, 7.0);
            ui.p.shape(dot, Look::paint(FOAM, 2.0));
            let align = petrel_render::Align::Left;
            ui.digits(r.x + 21.0, y + 4.8, &text, SIZE, FOAM, align);
        });
        moving
    }
}

/// What the file is called.
pub(crate) fn name(wall: Option<i64>) -> String {
    let Some(wall) = wall else {
        return "Recording.mp4".to_owned();
    };
    let second = wall.rem_euclid(86_400);
    let (hour, minute) = (second / 3600, second / 60 % 60);
    format!("Recording {} {hour:02}.{minute:02}.mp4", time::day(wall))
}

/// Says where it is, or why there is none. `why` is there if it ended by itself.
pub(crate) fn notice(result: Result<PathBuf, String>, why: Option<&str>) -> Notice {
    let (title, text, goal) = match result {
        Ok(path) => {
            let name = files::label(path.file_name().unwrap_or_default());
            let goal = Some((apps::FILES, Some(path.to_string_lossy().into_owned())));
            match why {
                Some(why) => ("Recording ended", why.to_owned(), goal),
                None => ("Recording saved", name, goal),
            }
        }
        Err(why) => ("No recording", why, None),
    };
    Notice {
        about: "film".into(),
        icon: icons::FILM,
        color: 0xB4453A,
        title: title.to_owned(),
        text,
        goal,
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::Phase;
    use crate::controls;
    use crate::tests::Phone;

    fn films() -> Phone {
        let mut phone = Phone::new("home");
        phone.shell.set_can_film();
        phone.rest();
        phone
    }

    /// Asks for one and lets it begin.
    fn running() -> Phone {
        let mut phone = films();
        phone.shell.system.film.toggle();
        phone.rest();
        assert!(phone.shell.filming().is_some());
        phone.shell.film_runs();
        phone.rest();
        phone
    }

    #[test]
    fn names_tell_the_time() {
        assert_eq!(name(None), "Recording.mp4");
        let name = name(Some(1_798_744_500));
        assert_eq!(name, "Recording 31 December 19.15.mp4");
        assert_eq!(passed(754), "12:34");
    }

    #[test]
    fn it_begins_once_the_controls_are_gone() {
        let mut phone = films();
        phone.shell.system.taste.tiles[0] = controls::RECORD;
        phone.swipe((300.0, 10.0), (300.0, 500.0), 0.2);
        phone.rest();
        assert_eq!(phone.showing(), "controls");
        phone.tap(controls::tile(0).center());
        phone.frame();
        assert!(
            phone.shell.filming().is_none(),
            "the controls are still there"
        );
        phone.rest();
        assert_eq!(phone.showing(), "home");
        assert_eq!(phone.shell.filming(), Some(Filming { full: false }));
    }

    #[test]
    fn a_tap_on_the_sign_ends_it() {
        let mut phone = running();
        let sign = phone.shell.sign.area.unwrap().center();
        phone.tap(sign);
        assert!(phone.shell.filming().is_none());
        let path = PathBuf::from("/home/Videos/Recording.mp4");
        phone.shell.film_over(Ok(path), None);
        phone.rest();
        assert!(phone.shell.sign.area.is_none());
        assert!(!phone.shell.notices.is_empty());
    }

    #[test]
    fn the_controls_can_be_pulled_down_over_the_sign() {
        let mut phone = running();
        let (x, _) = phone.shell.sign.area.unwrap().center();
        phone.swipe((x, 10.0), (x, 500.0), 0.2);
        phone.rest();
        assert_eq!(phone.showing(), "controls");
        assert!(phone.shell.filming().is_some());
    }

    #[test]
    fn the_sign_tells_every_second() {
        let mut phone = running();
        let now = phone.now;
        phone.shell.set_time(now, None);
        assert!(!phone.shell.set_time(now, None));
        assert!(phone.shell.set_time(now + 1.0, None));
    }

    #[test]
    fn the_menu_of_the_power_key_has_it() {
        let mut phone = films();
        phone.shell.show_power_menu();
        phone.rest();
        phone.tap((330.0, 648.0));
        phone.rest();
        assert!(phone.shell.filming().is_some());
        // Nobody who could film: nothing is offered.
        let mut phone = Phone::new("home");
        phone.shell.show_power_menu();
        phone.rest();
        phone.tap((330.0, 648.0));
        phone.rest();
        assert!(!phone.shell.system.film.wanted);
    }

    #[test]
    fn a_passcode_is_not_in_it() {
        let mut phone = Phone::new("asking");
        let system = &mut phone.shell.system;
        (system.touches, system.film.fingers) = (true, true);
        system.film.since = Some(0.0);
        phone.rest();
        phone.shell.system.film.since = Some(phone.now);
        phone.frame();
        let rests = phone.scene.bytes().to_vec();
        // The key in the middle is held.
        let now = phone.now;
        phone.shell.touch(0, Phase::Down, 198.0, 521.0, now);
        phone.frames(20);
        assert_eq!(phone.showing(), "passcode");
        assert!(phone.shell.system.film.hides);
        assert!(rests == phone.scene.bytes(), "it can be seen");
        // Without a film it lights up.
        phone.shell.system.film.since = None;
        phone.frames(20);
        assert!(rests != phone.scene.bytes());
    }

    #[test]
    fn a_hidden_password_is_not_in_it() {
        let mut phone = Phone::new("wifi-password");
        phone.rest();
        let mut held = |since| {
            phone.shell.system.film.since = since;
            phone.frames(60);
            let rests = phone.scene.len();
            let now = phone.now;
            phone.shell.touch(0, Phase::Down, 198.0, 700.0, now);
            phone.frames(6);
            let (hides, more) = (phone.shell.system.film.hides, phone.scene.len() > rests);
            phone.shell.touch(0, Phase::Cancel, 198.0, 700.0, phone.now);
            phone.frames(60);
            (hides, more)
        };
        assert_eq!(held(None), (false, true));
        assert_eq!(held(Some(0.0)), (true, false));
    }

    #[test]
    fn a_failure_is_told() {
        let mut phone = running();
        phone
            .shell
            .film_over(Err("There is no room".to_owned()), None);
        assert!(phone.shell.filming().is_none());
        assert!(!phone.shell.notices.is_empty());
        let now = phone.now;
        phone.shell.touch(0, Phase::Cancel, 0.0, 0.0, now);
    }
}
