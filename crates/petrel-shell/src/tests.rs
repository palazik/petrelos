// SPDX-License-Identifier: GPL-3.0-or-later
//! Fingers on the whole shell, with everything drawn as on the phone, except for the pixels.

use super::*;
use crate::filing::Disk;
use crate::visiting::Runner;
use petrel_render::{Behind, Planner};

const FRAME: f64 = 1.0 / 120.0;
pub(crate) const BOTTOM: f32 = HEIGHT - 8.0;

pub(crate) struct Phone {
    pub shell: Shell,
    pub scene: Scene,
    text: Text,
    pub now: f64,
    /// Without one there are no files.
    pub disk: Option<Disk>,
    /// Without one no Android app can run.
    pub android: Option<Runner>,
}

impl Phone {
    pub fn new(pose: &str) -> Self {
        let mut phone = Self {
            shell: Shell::new(),
            scene: Scene::default(),
            text: Text::new(),
            now: 0.0,
            disk: None,
            android: None,
        };
        phone.shell.set_time(0.0, Some(1_798_744_500));
        assert!(phone.shell.pose(pose));
        phone.frame();
        phone
    }

    pub fn frame(&mut self) -> bool {
        self.now += FRAME;
        self.shell
            .set_time(self.now, Some(1_798_744_500 + self.now as i64));
        let moves = self
            .shell
            .frame(FRAME, &mut self.scene, &mut self.text, (1440, 3168));
        let disk = self.disk.as_mut();
        let files = disk.is_some_and(|disk| disk.exchange(&mut self.shell));
        let android = self.android.as_mut();
        moves | files | android.is_some_and(|runner| runner.exchange(&mut self.shell))
    }

    /// How many things are drawn.
    pub fn drawn(&self) -> usize {
        self.scene.len()
    }

    pub fn frames(&mut self, count: usize) {
        for _ in 0..count {
            self.frame();
        }
    }

    pub fn rest(&mut self) {
        let end = (0..1500).position(|_| !self.frame());
        assert!(
            end.is_some(),
            "it comes to rest in {}",
            self.shell.showing()
        );
    }

    /// Types a passcode on the lock screen.
    pub fn enter(&mut self, code: &str) {
        for digit in code.bytes().map(|digit| usize::from(digit - b'0')) {
            let i = if digit == 0 { 10 } else { digit - 1 };
            let x = WIDTH / 2.0 + ((i % 3) as f32 - 1.0) * 106.0;
            self.tap((x, 382.0 + 41.0 + (i / 3) as f32 * 98.0));
            self.frames(30);
        }
    }

    /// What rings never rests.
    pub fn rest_while_ringing(&mut self) {
        self.frames(150);
    }

    /// The same, unless the game goes on by itself.
    pub fn rest_or_fly(&mut self) {
        if self.showing() == "Glide" {
            self.frames(200);
        } else {
            self.rest();
        }
    }

    pub fn tap(&mut self, (x, y): (f32, f32)) {
        self.shell.touch(0, Phase::Down, x, y, self.now);
        self.frames(3);
        self.shell.touch(0, Phase::Up, x, y, self.now);
        self.frame();
    }

    /// Moves a finger in a straight line at an even speed.
    pub fn swipe(&mut self, from: (f32, f32), to: (f32, f32), seconds: f64) {
        self.drag(from, to, seconds, 0.0);
    }

    /// The same, and rests before it lifts.
    fn drag(&mut self, from: (f32, f32), to: (f32, f32), seconds: f64, rest: f64) {
        self.shell.touch(0, Phase::Down, from.0, from.1, self.now);
        let steps = (seconds / FRAME) as i32;
        for i in 1..=steps {
            let t = i as f32 / steps as f32;
            let (x, y) = (lerp(from.0, to.0, t), lerp(from.1, to.1, t));
            self.frame();
            self.shell.touch(0, Phase::Move, x, y, self.now);
        }
        self.frames((rest / FRAME) as usize);
        self.shell.touch(0, Phase::Up, to.0, to.1, self.now);
        self.frame();
    }

    pub fn open(&mut self, i: usize) {
        self.tap(self.shell.stage.icon(i));
    }

    pub fn close(&mut self) {
        self.swipe((200.0, BOTTOM), (200.0, BOTTOM - 220.0), 0.1);
    }

    pub fn showing(&self) -> &'static str {
        self.shell.showing()
    }

    pub fn window(&self, i: usize) -> (f64, f64, f64) {
        self.shell.stage.is_open(i)
    }
}

#[test]
fn a_flick_unlocks_and_a_short_drag_does_not() {
    let mut phone = Phone::new("lock");
    phone.swipe((200.0, 700.0), (200.0, 640.0), 0.6);
    phone.rest();
    assert_eq!(phone.showing(), "lock");
    phone.swipe((200.0, 700.0), (200.0, 600.0), 0.07);
    phone.rest();
    assert_eq!(phone.showing(), "home");
}

#[test]
fn every_app_opens_and_closes() {
    let mut phone = Phone::new("home");
    for (i, app) in apps::APPS.iter().enumerate() {
        phone.open(i);
        phone.rest();
        assert_eq!(phone.showing(), app.name);
        assert_eq!(phone.window(i).0, 1.0);
        phone.close();
        phone.rest();
        assert_eq!(phone.showing(), "home");
        assert_eq!(phone.window(i).0, 0.0);
    }
}

#[test]
fn an_opening_app_can_be_caught() {
    let mut phone = Phone::new("home");
    phone.open(5);
    phone.frames(8);
    let before = phone.window(5).0;
    assert!(before > 0.1 && before < 0.95, "{before}");
    phone.close();
    phone.rest();
    assert_eq!(phone.showing(), "home");
}

#[test]
fn only_the_bottom_edge_closes_an_app() {
    for frames in [0, 5, 20, 60, 400] {
        let mut phone = Phone::new("home");
        phone.open(3);
        phone.frames(frames);
        phone.swipe((200.0, 700.0), (200.0, 300.0), 0.1);
        phone.rest();
        assert_eq!(phone.showing(), "Settings", "after {frames} frames");
        assert_eq!(phone.window(3).0, 1.0);
    }
}

#[test]
fn another_app_opens_while_one_still_closes() {
    let mut phone = Phone::new("home");
    phone.open(5);
    phone.rest();
    phone.close();
    phone.frames(4);
    assert!(phone.window(5).0 > 0.1);
    phone.open(0);
    phone.frames(3);
    assert!(phone.window(5).0 > 0.0 && phone.window(0).0 > 0.0);
    phone.rest();
    assert_eq!(phone.showing(), "Clock");
    assert_eq!(phone.window(5).0, 0.0);
    // And the one that closes can be opened again.
    phone.close();
    phone.frames(4);
    phone.open(0);
    phone.rest();
    assert_eq!(phone.showing(), "Clock");
    assert_eq!(phone.window(0).0, 1.0);
}

#[test]
fn a_swipe_along_the_bottom_switches_apps() {
    let mut phone = Phone::new("home");
    phone.open(0);
    phone.rest();
    phone.close();
    phone.rest();
    phone.open(5);
    phone.rest();
    phone.swipe((120.0, BOTTOM), (300.0, BOTTOM - 4.0), 0.1);
    phone.frames(2);
    assert!(phone.window(5).1 > 0.0);
    phone.rest();
    assert_eq!(phone.showing(), "Clock");
    // There is nothing before the first one.
    phone.swipe((120.0, BOTTOM), (300.0, BOTTOM - 4.0), 0.1);
    phone.rest();
    assert_eq!(phone.showing(), "Clock");
    assert_eq!(phone.window(0).1, 0.0);
    phone.swipe((300.0, BOTTOM), (120.0, BOTTOM - 4.0), 0.1);
    phone.rest();
    assert_eq!(phone.showing(), "Calculator");
    assert_eq!(phone.window(5), (1.0, 0.0, 0.0));
}

#[test]
fn recent_apps_as_cards() {
    let mut phone = Phone::new("home");
    for i in [0, 5, 3] {
        phone.open(i);
        phone.rest();
        phone.close();
        phone.rest();
    }
    // From the home screen, and from an app.
    phone.swipe((200.0, BOTTOM), (200.0, BOTTOM - 120.0), 0.2);
    phone.rest();
    assert_eq!(phone.showing(), "recents");
    phone.tap(phone.shell.stage.card(3).center());
    phone.rest();
    assert_eq!(phone.showing(), "Settings");
    phone.drag((200.0, BOTTOM), (200.0, BOTTOM - 170.0), 0.4, 0.2);
    phone.rest();
    assert_eq!(phone.showing(), "recents");
    // Throw the one in the middle away. Its neighbour takes the place.
    let (x, y) = phone.shell.stage.card(3).center();
    phone.swipe((x, y), (x, y - 260.0), 0.12);
    phone.rest();
    assert_eq!(phone.showing(), "recents");
    assert_eq!(phone.window(3).0, 0.0);
    assert_eq!(phone.window(5), (1.0, 0.0, 1.0));
    // Move to the other one and open it.
    phone.swipe((120.0, 400.0), (300.0, 400.0), 0.15);
    phone.rest();
    assert_eq!(phone.window(0).1, 0.0);
    phone.tap((200.0, 430.0));
    phone.rest();
    assert_eq!(phone.showing(), "Clock");
    // All away at once.
    phone.drag((200.0, BOTTOM), (200.0, BOTTOM - 170.0), 0.4, 0.2);
    phone.rest();
    phone.tap((WIDTH / 2.0, 786.0));
    phone.rest();
    assert_eq!(phone.showing(), "home");
}

#[test]
fn icons_can_be_moved() {
    let mut phone = Phone::new("home");
    let (from, to) = (phone.shell.stage.icon(4), phone.shell.stage.icon(0));
    // Right above the other one, it would go into a folder with it.
    let beside = (to.0 - 34.0, to.1);
    phone.shell.touch(0, Phase::Down, from.0, from.1, phone.now);
    phone.frames(60);
    for i in 1..=30 {
        let t = i as f32 / 30.0;
        let (x, y) = (lerp(from.0, beside.0, t), lerp(from.1, beside.1, t));
        phone.shell.touch(0, Phase::Move, x, y, phone.now);
        phone.frame();
    }
    phone
        .shell
        .touch(0, Phase::Up, beside.0, beside.1, phone.now);
    phone.rest();
    assert_eq!(phone.showing(), "home");
    assert_eq!(
        (phone.shell.stage.icon(4), phone.shell.stage.icon(0)),
        (to, from)
    );
}

#[test]
fn controls_open_toggle_and_close() {
    let mut phone = Phone::new("home");
    phone.swipe((300.0, 20.0), (300.0, 330.0), 0.25);
    phone.rest();
    assert_eq!(phone.showing(), "controls");
    phone.tap(controls::tile(controls::STAY_ON).center());
    phone.rest();
    assert_eq!(phone.shell.timeout(), None);
    let (x, y) = controls::TRACK.center();
    let before = phone.shell.brightness();
    phone.swipe((x, y), (x + 60.0, y), 0.2);
    phone.rest();
    assert!(phone.shell.brightness() > before + 0.1);
    assert_eq!(phone.showing(), "controls");
    phone.swipe((200.0, 840.0), (200.0, 600.0), 0.1);
    phone.rest();
    assert_eq!(phone.shell.stage.levels(), (1.0, 0.0));
}

#[test]
fn restarting_needs_a_second_tap() {
    let mut phone = Phone::new("controls");
    let restart = controls::tile(controls::RESTART).center();
    phone.tap(restart);
    phone.rest();
    assert_eq!(phone.shell.requests(), []);
    phone.tap(restart);
    phone.tap(controls::tile(controls::POWER_OFF).center());
    assert_eq!(phone.shell.requests(), []);
    phone.tap(restart);
    phone.tap(restart);
    assert_eq!(phone.shell.requests(), [Request::Restart]);
    phone.tap(controls::tile(controls::SCREEN_OFF).center());
    assert_eq!(phone.shell.requests(), [Request::ScreenOff]);
}

#[test]
fn settings_lead_to_pages_and_back() {
    let mut phone = Phone::new("home");
    phone.open(3);
    phone.rest();
    let still = phone.scene.clone();
    phone.tap((200.0, 178.0)); // Display
    phone.rest();
    // The slider for the brightness is at the top.
    let before = phone.shell.brightness();
    phone.swipe((220.0, 190.0), (150.0, 190.0), 0.2);
    phone.rest();
    assert!(phone.shell.brightness() < before - 0.1);
    phone.tap((100.0, 320.0)); // 60 Hz
    phone.rest();
    assert_eq!(phone.shell.refresh_rate(), 60);
    // From the left edge back to the list, which looks as before except for the value.
    phone.swipe((6.0, 400.0), (240.0, 400.0), 0.12);
    phone.rest();
    assert_eq!(phone.showing(), "Settings");
    assert!(phone.scene.len().abs_diff(still.len()) < 4);
    phone.tap((200.0, 298.0)); // Look
    phone.rest();
    phone.tap((290.0, 180.0)); // Dark
    phone.rest();
    assert!(phone.shell.system.dark);
}

#[test]
fn a_passcode_has_to_be_typed_twice_and_then_opens() {
    let mut phone = Phone::new("passcode");
    let key = |digit: usize| {
        let i = if digit == 0 { 10 } else { digit - 1 };
        let x = WIDTH / 2.0 + ((i % 3) as f32 - 1.0) * 106.0;
        (x, 41.0 + (i / 3) as f32 * 98.0)
    };
    for digit in [2, 5, 8, 0, 2, 5, 8, 0] {
        let (x, y) = key(digit);
        phone.tap((x, y + 310.0));
        phone.frames(30);
    }
    phone.rest();
    assert_eq!(phone.shell.system.passcode.as_deref(), Some("2580"));
    phone.shell.lock();
    phone.rest();
    phone.swipe((200.0, 700.0), (200.0, 400.0), 0.1);
    phone.rest();
    assert_eq!(phone.showing(), "passcode");
    for digit in [1, 1, 1, 1, 2, 5, 8, 0] {
        let (x, y) = key(digit);
        phone.tap((x, y + 382.0));
        phone.frames(30);
        if digit == 1 {
            assert_eq!(phone.showing(), "passcode");
        }
    }
    phone.rest();
    assert_eq!(phone.showing(), "Settings");
}

#[test]
fn a_note_is_typed_with_two_thumbs() {
    let mut phone = Phone::new("home");
    phone.open(1);
    phone.rest();
    phone.tap((WIDTH - 62.0, HEIGHT - 86.0));
    phone.rest();
    let step = WIDTH / 10.0;
    let top = HEIGHT - keyboard::TALL + 10.0;
    let e = (step * 2.5, top + 29.0);
    let o = (step * 8.5, top + 29.0);
    // The second one comes down before the first one lifts.
    phone.shell.touch(0, Phase::Down, e.0, e.1, phone.now);
    phone.frames(2);
    phone.shell.touch(1, Phase::Down, o.0, o.1, phone.now);
    phone.frames(2);
    phone.shell.touch(0, Phase::Up, e.0, e.1, phone.now);
    phone.shell.touch(1, Phase::Up, o.0, o.1, phone.now);
    phone.rest();
    // Three keys from different rows, all before the next frame.
    for (key, line) in [(0.5, 1.0), (1.5, 0.0), (0.7, 0.0)] {
        let (x, y) = (step * key, top + 29.0 + 58.0 * line);
        phone.shell.touch(0, Phase::Down, x, y, phone.now);
        phone.shell.touch(0, Phase::Up, x, y, phone.now);
    }
    phone.rest();
    // Back in the list there is a note, and the keyboard is gone.
    phone.swipe((6.0, 300.0), (260.0, 300.0), 0.12);
    phone.rest();
    assert_eq!(phone.shell.memory.board.value(), 0.0);
    assert_eq!(phone.shell.stage.text(1), "Eoawq");
}

#[test]
fn a_timer_rings_over_everything() {
    let mut phone = Phone::new("home");
    phone.shell.system.timer = Timer::Runs {
        until: phone.now + 2.0,
        whole: 2.0,
    };
    phone.frames(200);
    assert!(!phone.shell.rings());
    phone.frames(150);
    assert!(phone.shell.rings());
    assert!(phone.shell.feels().contains(&Feel::Heavy));
    phone.tap((WIDTH / 2.0, 108.0));
    phone.rest();
    assert!(!phone.shell.rings());
}

#[test]
fn locking_keeps_the_app() {
    let mut phone = Phone::new("calendar");
    phone.shell.lock();
    phone.rest();
    assert_eq!(phone.showing(), "lock");
    phone.swipe((200.0, 700.0), (200.0, 400.0), 0.1);
    phone.rest();
    assert_eq!(phone.showing(), "Calendar");
}

#[test]
fn the_time_redraws_only_what_shows_it() {
    let mut phone = Phone::new("home");
    phone.rest();
    let start = 1_798_744_500;
    assert!(!phone.shell.set_time(phone.now, Some(start + 7)));
    assert!(phone.shell.set_time(phone.now, Some(start + 60)));
    let mut phone = Phone::new("clock");
    phone.rest();
    assert!(phone.shell.set_time(phone.now, Some(start + 50)));
}

#[test]
fn a_cancelled_touch_is_not_a_tap() {
    let mut phone = Phone::new("home");
    let (x, y) = phone.shell.stage.icon(0);
    phone.shell.touch(0, Phase::Down, x, y, phone.now);
    phone.frame();
    phone.shell.touch(0, Phase::Cancel, x, y, phone.now);
    phone.rest();
    assert_eq!(phone.showing(), "home");
}

const POSES: [&str; 51] = [
    "lock",
    "asking",
    "unlocking",
    "home",
    "opening",
    "alert",
    "beside",
    "recents",
    "pulling",
    "controls",
    "clock",
    "stopwatch",
    "timer",
    "notes",
    "writing",
    "draw",
    "calendar",
    "calculator",
    "monitor",
    "glide",
    "test",
    "touch",
    "flying",
    "settings",
    "display",
    "look",
    "wallpaper",
    "movement",
    "private",
    "access",
    "locked-app",
    "telling",
    "gestures",
    "shortcut",
    "locking",
    "passcode",
    "time",
    "developer",
    "about",
    "power",
    "wifi",
    "wifi-password",
    "controls-wifi",
    "controls-radios",
    "bluetooth",
    "gadget",
    "pairing",
    "pairing-code",
    "pairing-type",
    "shot",
    "files",
];

#[test]
fn every_pose_draws_and_rests() {
    for pose in POSES {
        let mut phone = Phone::new(pose);
        assert!(!phone.scene.is_empty());
        assert!(phone.scene.len() < 8000, "{pose} is too much to draw");
        if !matches!(pose, "flying" | "alert") {
            phone.rest();
        }
    }
}

/// Fingers everywhere, at random: nothing may break, and it always comes to rest.
#[test]
fn careless_fingers() {
    let mut seed = 7_u32;
    let mut random = |most: u32| {
        seed ^= seed << 13;
        seed ^= seed >> 17;
        seed ^= seed << 5;
        seed % most
    };
    let mut phone = Phone::new("home");
    let mut down = [None; 3];
    for _ in 0..12_000 {
        let finger = random(3) as usize;
        let place = |random: &mut dyn FnMut(u32) -> u32| {
            // The edges matter most.
            let y = match random(5) {
                0 => HEIGHT - 5.0,
                1 => 10.0,
                _ => random(871) as f32,
            };
            (random(396) as f32, y)
        };
        match down[finger] {
            None => {
                let (x, y) = place(&mut random);
                phone.shell.touch(finger, Phase::Down, x, y, phone.now);
                down[finger] = Some((x, y));
            }
            Some((x, y)) => match random(6) {
                0 | 1 => {
                    let phase = if random(9) == 0 {
                        Phase::Cancel
                    } else {
                        Phase::Up
                    };
                    phone.shell.touch(finger, phase, x, y, phone.now);
                    down[finger] = None;
                }
                _ => {
                    let x = x + random(61) as f32 - 30.0;
                    let y = y + random(81) as f32 - 40.0;
                    phone.shell.touch(finger, Phase::Move, x, y, phone.now);
                    down[finger] = Some((x, y));
                }
            },
        }
        phone.frames(random(4) as usize);
        phone.shell.requests();
    }
    for (finger, at) in down.into_iter().enumerate() {
        if let Some((x, y)) = at {
            phone.shell.touch(finger, Phase::Up, x, y, phone.now);
        }
    }
    phone.shell.system.timer = Timer::Off;
    phone.shell.system.stopwatch = Default::default();
    phone.shell.lock();
    phone.rest();
}

#[test]
fn the_power_menu_answers_everywhere() {
    let (off, restart, lock) = ((373.0, 312.0), (373.0, 424.0), (373.0, 536.0));
    for pose in ["home", "lock", "controls", "settings", "recents"] {
        let mut phone = Phone::new(pose);
        // Also while a finger holds something.
        phone
            .shell
            .touch(1, Phase::Down, 200.0, HEIGHT - 8.0, phone.now);
        phone.shell.show_power_menu();
        phone.rest();
        assert_eq!(phone.showing(), "power menu", "over {pose}");
        phone.shell.touch(1, Phase::Up, 200.0, 700.0, phone.now);
        phone.rest();
        assert_eq!(phone.showing(), "power menu", "over {pose}");
        assert!(phone.shell.requests().is_empty());

        phone.tap((60.0, 700.0));
        phone.rest();
        assert_ne!(phone.showing(), "power menu", "a tap beside closes it");
        assert!(phone.shell.requests().is_empty());
    }
    for (at, request) in [
        (off, Request::PowerOff),
        (restart, Request::Restart),
        (lock, Request::Lock),
    ] {
        let mut phone = Phone::new("home");
        phone.shell.show_power_menu();
        phone.rest();
        phone.tap(at);
        assert_eq!(phone.shell.requests(), [request]);
        phone.rest();
        assert_eq!(phone.showing(), "home");
    }
}

#[test]
fn it_sinks_into_the_dark_and_can_be_brought_back() {
    let mut phone = Phone::new("settings");
    phone.shell.fall_asleep();
    phone.frames(6);
    assert!(!phone.shell.is_dark());
    phone.shell.rise();
    phone.rest();
    assert_eq!(phone.showing(), "Settings");
    phone.shell.fall_asleep();
    phone.frames(50);
    assert!(phone.shell.is_dark(), "within 0.42 s");
    phone.shell.lock();
    phone.shell.wake();
    phone.rest();
    assert_eq!(phone.showing(), "lock");
}

/// After the rehearsal, opening an app draws no letter for the first time.
#[test]
fn the_rehearsal_covers_what_follows() {
    let mut phone = Phone::new("lock");
    Shell::rehearse(&mut phone.text, (1440, 3168));
    let before = phone.text.drawn();
    phone.swipe((206.0, 700.0), (206.0, 300.0), 0.12);
    phone.rest();
    for i in 0..apps::APPS.len() {
        phone.open(i);
        phone.close();
    }
    let after = phone.text.drawn();
    assert!(after.1 < 0.9, "{:.2} of the atlas is taken", after.1);
    let more = after.0 - before.0;
    assert!(more < 40, "{more} of {} were new", before.0);
}

#[test]
fn a_passcode_hides_what_is_behind() {
    let mut phone = Phone::new("home");
    phone.open(1);
    phone.shell.system.passcode = Some("1234".to_owned());
    phone.shell.lock();
    phone.rest();
    let (x, y) = (206.0, 800.0);
    phone.shell.touch(0, Phase::Down, x, y, phone.now);
    for i in 1..=70 {
        phone.frame();
        let up = i as f32 * 10.0;
        phone.shell.touch(0, Phase::Move, x, y - up, phone.now);
        assert_eq!(phone.shell.stage.unlocked(), 0.0, "after {up} points");
    }
    phone.shell.touch(0, Phase::Up, x, 100.0, phone.now);
    phone.rest();
    assert_eq!(phone.showing(), "passcode");
    // Icons behind the keypad do not take its touches.
    for y in [600.0, 700.0, 780.0] {
        for x in [60.0, 150.0, 260.0, 350.0] {
            phone.tap((x, y));
            assert_eq!(phone.shell.stage.unlocked(), 0.0);
        }
    }
}

#[test]
fn a_closed_app_keeps_what_was_made_in_it() {
    let mut phone = Phone::new("writing");
    let before = phone.shell.stage.text(1);
    assert!(!before.is_empty());
    phone.close();
    phone.swipe((206.0, BOTTOM), (206.0, 700.0), 0.3);
    phone.rest();
    assert_eq!(phone.showing(), "recents");
    let (x, y) = phone.shell.stage.card(1).center();
    phone.swipe((x, y), (x, y - 300.0), 0.1);
    phone.rest();
    assert_eq!(phone.shell.stage.text(1), before);
}

#[test]
fn a_note_is_only_thrown_away_by_a_finger_that_lifts() {
    for menu in [true, false] {
        let mut phone = Phone::new("notes");
        let before = phone.shell.stage.text(1);
        phone.shell.touch(0, Phase::Down, 330.0, 190.0, phone.now);
        for i in 1..=30 {
            phone.frame();
            let x = 330.0 - i as f32 * 9.0;
            phone.shell.touch(0, Phase::Move, x, 190.0, phone.now);
        }
        if menu {
            phone.shell.show_power_menu();
        } else {
            phone.shell.touch(0, Phase::Up, 60.0, 190.0, phone.now);
        }
        phone.rest();
        assert_eq!(phone.shell.stage.text(1) == before, menu);
    }
}

#[test]
fn apps_open_and_close_without_vibration() {
    let mut phone = Phone::new("home");
    for i in 0..apps::APPS.len() {
        phone.open(i);
        phone.rest();
        phone.close();
        phone.rest();
        assert!(phone.shell.feels().is_empty(), "{}", apps::APPS[i].name);
    }
}

/// A finger that wipes over all of the glass passes the test for touch, and nothing less does.
#[test]
fn the_touch_test_needs_every_corner() {
    let mut phone = Phone::new("test");
    let first = (200.0, 180.0);
    phone.tap(first);
    phone.rest();
    let wipe = |phone: &mut Phone, rows: std::ops::Range<u8>| {
        for row in rows {
            let y = 74.0 + f32::from(row) * 43.8;
            phone.swipe((4.0, y), (WIDTH - 4.0, y), 0.15);
        }
    };
    let done = (WIDTH / 2.0, 428.0);
    wipe(&mut phone, 0..17);
    phone.tap(done);
    phone.rest();
    assert!(!phone.shell.stage.text(8).contains("touch"));
    phone.tap(first);
    phone.rest();
    wipe(&mut phone, 0..18);
    phone.tap(done);
    phone.rest();
    assert!(phone.shell.stage.text(8).contains("touch"));
    assert_eq!(phone.showing(), "Test");
}

/// Opens and closes apps as fast as hands can, at any moment of the movement before. Whatever is
/// seen moves from where it was: nothing pops up, vanishes or leaps.
#[test]
fn fast_hands_see_no_jumps() {
    let mut seed = 7_u64;
    let mut random = |most: u64| {
        seed ^= seed << 13;
        seed ^= seed >> 7;
        seed ^= seed << 17;
        seed % most
    };
    let mut phone = Phone::new("home");
    let mut watch = Watch::default();
    for _ in 0..600 {
        for _ in 0..random(30) {
            watch.frame(&mut phone);
        }
        if phone.showing() == "home" {
            let i = random(apps::APPS.len() as u64) as usize;
            let (x, y) = phone.shell.stage.icon(i);
            phone.shell.touch(0, Phase::Down, x, y, phone.now);
            (0..4).for_each(|_| watch.frame(&mut phone));
            phone.shell.touch(0, Phase::Up, x, y, phone.now);
            watch.frame(&mut phone);
            assert_eq!(phone.showing(), apps::APPS[i].name);
        } else {
            let (x, steps) = (60.0 + random(300) as f32, 5 + random(9));
            phone.shell.touch(0, Phase::Down, x, BOTTOM, phone.now);
            for step in 1..=steps {
                watch.frame(&mut phone);
                let y = BOTTOM - 260.0 * step as f32 / steps as f32;
                phone.shell.touch(0, Phase::Move, x, y, phone.now);
            }
            watch.frame(&mut phone);
            phone
                .shell
                .touch(0, Phase::Up, x, BOTTOM - 260.0, phone.now);
            watch.frame(&mut phone);
            assert_eq!(phone.showing(), "home");
        }
    }
}

/// Every app's frame in the picture before, and how open it was.
#[derive(Default)]
struct Watch(Vec<(f64, Rect)>);

impl Watch {
    fn frame(&mut self, phone: &mut Phone) {
        phone.frame();
        let apps = 0..apps::APPS.len();
        let now: Vec<_> = apps
            .map(|i| (phone.window(i).0, phone.shell.stage.card(i)))
            .collect();
        for (i, (new, old)) in now.iter().zip(&self.0).enumerate() {
            let (is, was) = (seen(new), seen(old));
            let ((x, y), (x0, y0)) = (new.1.center(), old.1.center());
            let way = (x - x0)
                .abs()
                .max((y - y0).abs())
                .max((new.1.h - old.1.h).abs());
            // As small as an icon, it may come and go: the icon itself is there.
            let pops =
                is == 0.0 && was > 60.0 && old.0 > 0.15 || was == 0.0 && is > 60.0 && new.0 > 0.15;
            let leaps = is > 0.0 && was > 0.0 && way > 190.0;
            assert!(
                !pops && !leaps,
                "{} at {:.2} s: {old:?}, then {new:?}",
                apps::APPS[i].name,
                phone.now
            );
        }
        self.0 = now;
    }
}

/// How much of an app's width is on the screen, if it is drawn at all.
fn seen((open, r): &(f64, Rect)) -> f32 {
    if *open <= 0.002 || r.y >= HEIGHT || r.y + r.h <= 0.0 {
        return 0.0;
    }
    ((r.x + r.w).min(WIDTH) - r.x.max(0.0)).max(0.0)
}

fn network(name: &str, bars: u8, security: Security) -> Network {
    Network {
        name: name.to_owned(),
        bars,
        security,
    }
}

fn radio() -> Wifi {
    Wifi {
        present: true,
        on: true,
        scanning: false,
        networks: vec![
            network("Example Open", 1, Security::Open),
            network("Example Locked", 4, Security::Personal),
            network("Example Office", 2, Security::Unsupported),
        ],
        link: Link::None,
        timed: false,
    }
}

/// The page with the networks, opened with fingers. The strongest one is at 290, the next at 356.
fn wifi_page(wifi: Wifi) -> Phone {
    let mut phone = Phone::new("home");
    phone.shell.set_wifi(wifi);
    phone.open(3);
    phone.rest();
    phone.tap((200.0, 178.0));
    phone.rest();
    phone
}

fn type_a(phone: &mut Phone, count: usize) {
    let a = (WIDTH * 0.05, HEIGHT - keyboard::TALL + 97.0);
    for _ in 0..count {
        phone.tap(a);
    }
    phone.rest();
}

const JOIN: (f32, f32) = (200.0, 318.0);

#[test]
fn without_a_radio_there_is_no_wifi() {
    for pose in ["home", "settings", "controls"] {
        let mut without = Phone::new(pose);
        without.rest();
        let mut told = Phone::new(pose);
        // Whatever else it says.
        let wifi = Wifi {
            present: false,
            link: Link::Joined {
                name: "Example".to_owned(),
                bars: 4,
                address: String::new(),
            },
            ..radio()
        };
        told.shell.set_wifi(wifi);
        told.rest();
        assert_eq!(without.scene.len(), told.scene.len(), "{pose}");
        told.shell.set_wifi(radio());
        told.rest();
        if pose == "settings" {
            // The list is longer than the screen, so it is the first row that tells.
            told.tap((200.0, 177.0));
            told.rest();
            assert!(told.shell.system.watches_wifi);
            continue;
        }
        let more = told.scene.len() > without.scene.len();
        assert_eq!(more, pose != "home", "{pose}");
        told.shell.set_time(told.now + 60.0, None);
        assert!(told.shell.wifi_commands().is_empty());
    }
}

#[test]
fn it_looks_for_networks_only_while_the_page_is_open() {
    let mut phone = wifi_page(radio());
    assert_eq!(phone.shell.wifi_commands(), [WifiCommand::Scan]);
    assert_eq!(phone.shell.wifi_commands(), []);
    let later = |phone: &mut Phone, by: f64| {
        phone.now += by;
        phone.shell.set_time(phone.now, None);
        phone.shell.wifi_commands()
    };
    assert_eq!(later(&mut phone, 8.0), []);
    assert_eq!(later(&mut phone, 3.0), [WifiCommand::Scan]);
    phone.close();
    phone.rest();
    assert_eq!(later(&mut phone, 30.0), []);
    phone.open(3);
    phone.rest();
    assert_eq!(phone.shell.wifi_commands(), [WifiCommand::Scan]);
    phone.shell.lock();
    assert_eq!(later(&mut phone, 30.0), []);
}

#[test]
fn an_open_network_is_joined_with_a_tap_and_left_again() {
    let mut phone = wifi_page(radio());
    phone.shell.wifi_commands();
    phone.tap((200.0, 356.0)); // The one that cannot be joined
    phone.rest();
    assert_eq!(phone.shell.wifi_commands(), []);
    phone.tap((200.0, 422.0));
    phone.rest();
    let name = "Example Open".to_owned();
    let join = WifiCommand::Join {
        name: name.clone(),
        password: None,
    };
    assert_eq!(phone.shell.wifi_commands(), [join]);
    assert_eq!(phone.shell.system.wifi.link, Link::Joining(name.clone()));
    // An old message on its way does not turn it back, but a new one counts.
    phone.shell.set_wifi(radio());
    assert_eq!(
        phone.shell.system.wifi.link,
        Link::Joining("Example Open".to_owned())
    );
    let link = Link::Joined {
        name,
        bars: 2,
        address: "192.0.2.9".to_owned(),
    };
    assert!(phone.shell.set_wifi(Wifi { link, ..radio() }));
    phone.rest();
    phone.tap((200.0, 325.0)); // Disconnect
    phone.rest();
    assert_eq!(phone.shell.wifi_commands(), [WifiCommand::Leave]);
}

#[test]
fn what_the_radio_never_confirms_is_taken_back() {
    let mut phone = wifi_page(radio());
    phone.tap((200.0, 178.0));
    phone.rest();
    assert!(
        phone
            .shell
            .wifi_commands()
            .contains(&WifiCommand::On(false))
    );
    assert!(!phone.shell.system.wifi.on);
    assert!(phone.shell.set_time(phone.now + 5.0, None));
    assert!(phone.shell.system.wifi.on);
}

#[test]
fn a_password_is_typed_sent_and_forgotten() {
    let mut phone = wifi_page(radio());
    phone.shell.wifi_commands();
    phone.tap((200.0, 290.0));
    phone.rest();
    type_a(&mut phone, 7);
    assert_eq!(phone.shell.stage.text(3), "aaaaaaa", "no large letter");
    phone.tap(JOIN);
    phone.rest();
    assert_eq!(phone.shell.wifi_commands(), [], "seven are not enough");
    phone.tap((348.0, 216.0)); // Shows it
    type_a(&mut phone, 1);
    phone.tap(JOIN);
    phone.rest();
    let commands = phone.shell.wifi_commands();
    let name = "Example Locked".to_owned();
    let sent = WifiCommand::Join {
        name: name.clone(),
        password: Some("aaaaaaaa".to_owned()),
    };
    assert!(commands.contains(&sent));
    assert!(!format!("{commands:?}").contains("aaaa"));
    assert_eq!(phone.shell.stage.text(3), "");
    assert_eq!(phone.shell.memory.board.value(), 0.0);

    // It was wrong: the page comes back with the keyboard.
    phone.shell.set_wifi(Wifi {
        link: Link::Problem {
            name,
            problem: Problem::WrongPassword,
        },
        ..radio()
    });
    phone.rest();
    assert_eq!(phone.shell.memory.board.value(), 1.0);
    type_a(&mut phone, 70);
    assert_eq!(phone.shell.stage.text(3).len(), 63);
    // Shown, and only dots again once the phone was locked.
    phone.tap((348.0, 216.0));
    phone.rest();
    assert!(phone.shell.stage.text(3).starts_with("shown: a"));
    phone.shell.lock();
    phone.rest();
    phone.swipe((200.0, 700.0), (200.0, 400.0), 0.1);
    phone.rest();
    assert_eq!(phone.showing(), "Settings");
    assert_eq!(phone.shell.stage.text(3).len(), 63);
    // Leaving the page forgets it, too.
    phone.swipe((6.0, 300.0), (260.0, 300.0), 0.12);
    phone.rest();
    assert_eq!(phone.shell.stage.text(3), "");
    assert_eq!(phone.shell.memory.board.value(), 0.0);
}

#[test]
fn the_list_stays_under_a_finger() {
    let mut phone = wifi_page(radio());
    phone.shell.wifi_commands();
    phone.shell.touch(0, Phase::Down, 200.0, 290.0, phone.now);
    phone.frames(3);
    let mut wifi = radio();
    wifi.networks[0].bars = 4;
    wifi.networks[1].bars = 1;
    wifi.networks
        .insert(0, network("Example New", 4, Security::Open));
    phone.shell.set_wifi(wifi);
    phone.frames(60);
    phone.shell.touch(0, Phase::Up, 200.0, 290.0, phone.now);
    phone.rest();
    type_a(&mut phone, 1);
    assert_eq!(phone.shell.stage.text(3), "a", "it asks for the password");
}

#[test]
fn strange_names_stay_in_their_places() {
    let mut wifi = radio();
    for name in [
        "網".repeat(32),
        String::new(),
        "\u{202E}Example\0\u{7}\n".to_owned(),
        "W".repeat(32),
    ] {
        wifi.networks.push(network(&name, 9, Security::Personal));
        wifi.link = Link::Joined {
            name,
            bars: 9,
            address: "2001:db8::".repeat(9),
        };
        let mut phone = wifi_page(wifi.clone());
        phone.swipe((300.0, 20.0), (300.0, 330.0), 0.25);
        phone.rest();
        assert_eq!(phone.showing(), "controls");
    }
    let mut text = Text::new();
    let mut scene = Scene::default();
    let mut p = Painter::new(&mut scene, &mut text, (1440, 3168), 1440.0 / WIDTH, true);
    for name in ["網".repeat(32), "W".repeat(32)] {
        let short = wifi::fit(&mut p, &name, 17.0, MEDIUM, 276.0);
        assert!(short.ends_with('…') && p.width(&short, 17.0, MEDIUM) <= 276.0);
    }
}

#[test]
fn the_wifi_tile_switches_and_leads_to_its_page() {
    let mut phone = Phone::new("controls");
    phone.shell.set_wifi(radio());
    phone.rest();
    let tile = controls::tile(controls::WIFI);
    assert!(tile.y + tile.h + 5.0 < controls::TRACK.y - 5.0);
    phone.tap(tile.center());
    phone.rest();
    assert_eq!(phone.shell.wifi_commands(), [WifiCommand::On(false)]);
    assert_eq!(phone.showing(), "controls");
    let (x, y) = tile.center();
    phone.shell.touch(0, Phase::Down, x, y, phone.now);
    phone.frames(70);
    phone.shell.touch(0, Phase::Up, x, y, phone.now);
    phone.rest();
    assert_eq!(phone.showing(), "Settings");
    assert!(phone.shell.system.watches_wifi);
    assert_eq!(phone.shell.wifi_commands(), [], "it is still off");
}

/// Puts a finger down, moves it there in some steps and leaves it on the glass.
fn hold(phone: &mut Phone, from: (f32, f32), to: (f32, f32)) {
    phone.shell.touch(0, Phase::Down, from.0, from.1, phone.now);
    for i in 1..=20 {
        phone.frame();
        let t = i as f32 / 20.0;
        let (x, y) = (lerp(from.0, to.0, t), lerp(from.1, to.1, t));
        phone.shell.touch(0, Phase::Move, x, y, phone.now);
    }
    phone.frame();
}

fn lock_and_unlock(phone: &mut Phone) {
    phone.shell.lock();
    phone.rest();
    phone.swipe((200.0, 700.0), (200.0, 400.0), 0.1);
    phone.rest();
}

#[test]
fn a_page_half_way_back_is_let_go_when_it_locks() {
    let mut phone = Phone::new("display");
    let whole = phone.scene.len();
    hold(&mut phone, (6.0, 400.0), (150.0, 400.0));
    lock_and_unlock(&mut phone);
    assert_eq!(phone.showing(), "Settings");
    assert_eq!(phone.scene.len(), whole, "one page, and not two halves");
    // The same for a month in the calendar: it would never come to rest.
    let mut phone = Phone::new("calendar");
    hold(&mut phone, (300.0, 400.0), (150.0, 400.0));
    lock_and_unlock(&mut phone);
}

#[test]
fn an_icon_in_the_hand_is_let_go_when_an_app_opens() {
    let mut phone = Phone::new("home");
    let (from, other) = (phone.shell.stage.icon(4), phone.shell.stage.icon(0));
    phone.shell.touch(0, Phase::Down, from.0, from.1, phone.now);
    phone.frames(60);
    let (x, y) = (from.0 + 30.0, from.1 - 160.0);
    phone.shell.touch(0, Phase::Move, x, y, phone.now);
    phone.frame();
    phone
        .shell
        .touch(1, Phase::Down, other.0, other.1, phone.now);
    phone.frame();
    phone.shell.touch(1, Phase::Up, other.0, other.1, phone.now);
    phone.frames(200);
    assert_eq!(phone.showing(), "Clock");
    phone.shell.touch(0, Phase::Up, x, y, phone.now);
    phone.rest();
    phone.close();
    phone.rest();
    assert_eq!(phone.shell.stage.icon(4), from);
}

#[test]
fn the_brightness_is_let_go_when_it_locks() {
    let mut phone = Phone::new("controls");
    let (x, y) = controls::TRACK.center();
    hold(&mut phone, (x, y), (x + 60.0, y));
    lock_and_unlock(&mut phone);
    // The slider follows what is set elsewhere again.
    phone.shell.system.brightness = 0.2;
    phone.rest();
    assert_eq!(phone.shell.stage.controls.brightness(), 0.2);
}

#[test]
fn an_app_caught_while_it_opens_goes_on_under_the_power_menu() {
    for up in [0.0, 120.0] {
        let mut phone = Phone::new("home");
        for i in [0, 5] {
            phone.open(i);
            phone.rest();
            phone.close();
            phone.rest();
        }
        phone.open(5);
        phone.frames(6);
        assert!(phone.window(5).0 < 0.95);
        hold(&mut phone, (200.0, BOTTOM), (200.0, BOTTOM - up));
        phone.shell.show_power_menu();
        phone.rest();
        phone.tap((60.0, 700.0));
        phone.rest();
        assert_eq!(phone.window(5), (1.0, 0.0, 0.0), "after {up} points");
        assert!(phone.window(0).2 == 0.0, "after {up} points");
    }
}

#[test]
fn the_bar_at_the_top_covers_what_is_behind_it() {
    let mut phone = Phone::new("home");
    phone.open(1);
    phone.rest();
    for _ in 0..12 {
        phone.tap((WIDTH - 62.0, HEIGHT - 86.0));
        phone.rest();
        phone.tap((200.0, HEIGHT - keyboard::TALL + 40.0));
        phone.rest();
        phone.swipe((6.0, 300.0), (260.0, 300.0), 0.12);
        phone.rest();
    }
    phone.drag((200.0, 700.0), (200.0, 300.0), 0.3, 0.2);
    phone.rest();
    let list = phone.scene.len();
    phone.tap((200.0, 70.0));
    phone.rest();
    assert_eq!(phone.scene.len(), list, "no note opens");
    phone.tap((200.0, 140.0));
    phone.rest();
    assert_ne!(phone.scene.len(), list, "but one that is seen does");
}

#[test]
fn an_empty_note_goes_away_with_its_card() {
    let mut phone = Phone::new("home");
    phone.open(1);
    phone.rest();
    let empty = phone.scene.len();
    phone.tap((WIDTH - 62.0, HEIGHT - 86.0));
    phone.rest();
    phone.close();
    phone.swipe((206.0, BOTTOM), (206.0, 700.0), 0.3);
    phone.rest();
    let (x, y) = phone.shell.stage.card(1).center();
    phone.swipe((x, y), (x, y - 300.0), 0.1);
    phone.rest();
    phone.open(1);
    phone.rest();
    assert_eq!(phone.scene.len(), empty);
}

#[test]
fn a_long_timer_stays_in_its_sign() {
    let (mut scene, mut text) = (Scene::default(), Text::new());
    let mut p = Painter::new(&mut scene, &mut text, (1440, 3168), 1440.0 / WIDTH, true);
    let short = stage::pill_for(&mut p, "59:59");
    let long = stage::pill_for(&mut p, "11:59:59");
    assert_eq!((short.w, long.center().0), (84.0, WIDTH / 2.0));
    let room = long.w - 31.0;
    assert!(room > p.width("11:59:59", 14.5, HEAVY) + 10.0);
}

#[test]
fn small_things_are_easy_to_hit() {
    // The sign of the stopwatch, just above it.
    let mut phone = Phone::new("home");
    phone.shell.system.stopwatch.toggle(0.0);
    phone.frames(120);
    phone.tap((WIDTH / 2.0, 9.0));
    phone.frames(200);
    assert_eq!(phone.showing(), "Clock");
    // How wide a stroke is.
    let mut phone = Phone::new("draw");
    phone.rest();
    phone.shell.feels();
    phone.tap((52.0, HEIGHT - 95.5));
    assert_eq!(phone.shell.feels(), [Feel::Tick]);
    // The way back.
    let mut phone = Phone::new("display");
    let page = phone.scene.len();
    phone.tap((30.0, 140.0));
    phone.rest();
    assert_ne!(phone.scene.len(), page);
}

#[test]
fn a_swipe_that_locks_at_once_does_not_move_the_calendar() {
    let mut phone = Phone::new("calendar");
    phone.rest();
    let month = phone.scene.len();
    phone.shell.touch(0, Phase::Down, 300.0, 400.0, phone.now);
    phone.shell.touch(0, Phase::Move, 280.0, 400.0, phone.now);
    lock_and_unlock(&mut phone);
    assert_eq!(phone.scene.len(), month);
}

/// How far out of focus things are, and how much is done for that.
impl Phone {
    fn blur(&self) -> (f32, f32) {
        let at = |behind| self.scene.strength(behind);
        (at(Behind::Apps), at(Behind::Front))
    }

    fn blur_passes(&self) -> usize {
        Planner::default().plan(&self.scene).blur_passes()
    }
}

#[test]
fn nothing_at_rest_is_blurred_unless_something_is_in_front() {
    let open = ["controls", "recents", "asking", "power", "alert", "beside"];
    for pose in POSES {
        if pose.starts_with("controls") || open.contains(&pose) || pose == "flying" {
            continue;
        }
        let mut phone = Phone::new(pose);
        if ["unlocking", "opening", "pulling"].contains(&pose) {
            assert!(phone.blur_passes() > 0, "{pose}");
            continue;
        }
        phone.rest();
        assert_eq!(phone.blur_passes(), 0, "{pose}");
    }
    // And it goes away again after everything that brings it.
    let mut phone = Phone::new("lock");
    phone.swipe((200.0, 700.0), (200.0, 500.0), 0.1);
    phone.rest();
    assert_eq!(phone.blur_passes(), 0);
    phone.open(3);
    phone.rest();
    assert_eq!(phone.blur_passes(), 0);
    phone.close();
    phone.rest();
    assert_eq!(phone.blur_passes(), 0);
    phone.swipe((300.0, 20.0), (300.0, 330.0), 0.25);
    phone.rest();
    assert!(phone.blur_passes() > 0);
    phone.swipe((200.0, 840.0), (200.0, 600.0), 0.1);
    phone.rest();
    assert_eq!(phone.blur_passes(), 0);
}

/// Drags a finger up and down along `x` between two heights, and returns the strengths on the way.
fn wander(phone: &mut Phone, x: f32, (from, to): (f32, f32)) -> Vec<(f32, f32)> {
    phone.shell.touch(0, Phase::Down, x, from, phone.now);
    let mut all = Vec::new();
    for i in 0..=720 {
        // Slowly and fast, and back before it arrives.
        let t = i as f32 / 720.0;
        let y = lerp(from, to, (t * t * 22.0).sin().abs() * 0.9);
        phone.shell.touch(0, Phase::Move, x, y, phone.now);
        phone.frame();
        all.push(phone.blur());
    }
    phone.shell.touch(0, Phase::Cancel, x, from, phone.now);
    for _ in 0..120 {
        phone.frame();
        all.push(phone.blur());
    }
    all
}

#[test]
fn blur_follows_a_finger_without_jumps() {
    let ways: [(&str, f32, (f32, f32)); 5] = [
        ("home", 300.0, (20.0, 440.0)),
        ("settings", 300.0, (20.0, 440.0)),
        ("lock", 200.0, (760.0, 330.0)),
        ("settings", 200.0, (BOTTOM, 620.0)),
        ("home", 200.0, (BOTTOM, BOTTOM - 30.0)),
    ];
    for (pose, x, way) in ways {
        let mut phone = Phone::new("home");
        // Something for the cards.
        phone.open(3);
        phone.rest();
        phone.close();
        phone.rest();
        match pose {
            "lock" => phone.shell.lock(),
            "settings" => phone.open(3),
            _ => {}
        }
        phone.rest();
        let all = wander(&mut phone, x, way);
        let most = all.iter().map(|s| s.0.max(s.1)).fold(0.0, f32::max);
        assert!(most > 0.8, "{pose} {way:?}: only {most}");
        for (i, pair) in all.windows(2).enumerate() {
            let (a, b) = (pair[0], pair[1]);
            // Behind an app that fills the screen there is nothing to blur.
            let hidden = a.0 == 0.0 || b.0 == 0.0;
            let apps = if hidden && pose == "settings" {
                0.0
            } else {
                (a.0 - b.0).abs()
            };
            let front = (a.1 - b.1).abs();
            // The finger's own speed is at most 27 points a frame here.
            assert!(
                apps < 0.75 && front < 0.75,
                "{pose} at {i}: {a:?}, then {b:?}"
            );
        }
    }
}

#[test]
fn the_blur_belongs_to_where_the_finger_is() {
    let mut phone = Phone::new("home");
    let at = |phone: &mut Phone, y: f32| {
        phone.shell.touch(0, Phase::Move, 300.0, y, phone.now);
        phone.frame();
        phone.blur().1
    };
    phone.shell.touch(0, Phase::Down, 300.0, 20.0, phone.now);
    let way: Vec<f32> = (0..20).map(|i| 30.0 + i as f32 * 20.0).collect();
    let down: Vec<f32> = way.iter().map(|&y| at(&mut phone, y)).collect();
    let up: Vec<f32> = way.iter().rev().map(|&y| at(&mut phone, y)).collect();
    assert!(down.windows(2).all(|pair| pair[0] < pair[1]), "{down:?}");
    assert!(down.iter().eq(up.iter().rev()), "{down:?}, back {up:?}");
}

#[test]
fn without_blur_it_only_gets_darker() {
    let mut phone = Phone::new("home");
    phone.open(3);
    phone.rest();
    phone.tap((200.0, 178.0)); // Display
    phone.rest();
    phone.tap((200.0, 495.0)); // Blur
    assert!(!phone.shell.system.blur);
    phone.shell.touch(0, Phase::Down, 300.0, 20.0, phone.now);
    for step in 0..30 {
        let y = 20.0 + step as f32 * 12.0;
        phone.shell.touch(0, Phase::Move, 300.0, y, phone.now);
        phone.frame();
        assert_eq!((phone.blur_passes(), phone.blur()), (0, (0.0, 0.0)));
    }
    phone.shell.touch(0, Phase::Up, 300.0, 368.0, phone.now);
    phone.rest();
    assert_eq!(phone.showing(), "controls");
    for pose in POSES {
        let phone = Phone::new(&format!("plain-{pose}"));
        assert_eq!(phone.blur_passes(), 0, "{pose}");
    }
    // It is back at once, too.
    phone.shell.system.blur = true;
    phone.frame();
    assert!(phone.blur_passes() > 0);
}

#[test]
fn an_app_whose_card_was_thrown_away_begins_at_the_top() {
    let mut phone = Phone::new("home");
    let scrolled = |phone: &Phone| phone.shell.memory.scrolled();
    phone.open(0);
    phone.rest();
    phone.swipe((200.0, 700.0), (200.0, 300.0), 0.2);
    phone.rest();
    let before = scrolled(&phone);
    assert!(before > 100.0, "{before}");
    // Only leaving it keeps the place.
    phone.close();
    phone.rest();
    phone.open(0);
    phone.rest();
    assert_eq!(scrolled(&phone), before);
    phone.shell.stage.cards();
    phone.rest();
    assert_eq!(phone.showing(), "recents");
    phone.swipe((200.0, 450.0), (200.0, 60.0), 0.08);
    phone.frame();
    assert_eq!(
        scrolled(&phone),
        before,
        "the card does not jump on its way out"
    );
    phone.rest();
    assert_eq!(phone.showing(), "home");
    phone.open(0);
    phone.rest();
    assert_eq!(scrolled(&phone), 0.0);
}

#[test]
fn two_digits_within_one_frame_keep_their_order() {
    let mut phone = Phone::new("calculator");
    phone.rest();
    let key = |row: usize, column: usize| {
        let wide = (WIDTH - MARGIN * 2.0 - 30.0) / 4.0;
        let x = MARGIN + column as f32 * (wide + 10.0) + wide / 2.0;
        (x, 386.0 + row as f32 * 88.0 + 39.0)
    };
    for (finger, (x, y)) in [key(3, 0), key(1, 2)].into_iter().enumerate() {
        phone.shell.touch(finger, Phase::Down, x, y, phone.now);
        phone.shell.touch(finger, Phase::Up, x, y, phone.now);
    }
    phone.rest();
    assert_eq!(phone.shell.stage.text(5), "19");
}

#[test]
fn nothing_under_the_power_menu_can_be_swiped_away() {
    let mut phone = Phone::new("notes");
    phone.rest();
    let before = phone.shell.stage.text(apps::NOTES);
    assert!(!before.is_empty());
    for y in [170.0, 210.0, 250.0] {
        phone.shell.show_power_menu();
        phone.rest();
        phone.swipe((330.0, y), (40.0, y), 0.15);
        phone.rest();
    }
    assert_eq!(phone.shell.stage.text(apps::NOTES), before);
}

#[test]
fn a_card_whose_finger_was_taken_away_stays() {
    let mut phone = Phone::new("recents");
    phone.rest();
    let (x, y) = (WIDTH / 2.0, 430.0);
    phone.shell.touch(0, Phase::Down, x, y, phone.now);
    for i in 1..=30 {
        phone.frame();
        let y = y - i as f32 * 9.0;
        phone.shell.touch(0, Phase::Move, x, y, phone.now);
    }
    phone.shell.touch(0, Phase::Cancel, x, y - 270.0, phone.now);
    phone.rest();
    assert_eq!(phone.shell.stage.card(6).center().0.round(), WIDTH / 2.0);
}

/// Takes an icon and carries it along some points, half a second at each.
fn carry(phone: &mut Phone, from: (f32, f32), way: &[(f32, f32)]) {
    phone.shell.touch(0, Phase::Down, from.0, from.1, phone.now);
    phone.frames(60);
    let mut last = from;
    for &to in way {
        for i in 1..=12 {
            let t = i as f32 / 12.0;
            let (x, y) = (lerp(last.0, to.0, t), lerp(last.1, to.1, t));
            phone.shell.touch(0, Phase::Move, x, y, phone.now);
            phone.frame();
        }
        phone.frames(80);
        last = to;
    }
    phone.shell.touch(0, Phase::Up, last.0, last.1, phone.now);
    phone.rest();
}

#[test]
fn an_icon_goes_to_the_next_page_and_opens_from_there() {
    let mut phone = Phone::new("home");
    phone.rest();
    let from = phone.shell.stage.icon(5);
    carry(
        &mut phone,
        from,
        &[(WIDTH - 6.0, 600.0), (WIDTH / 2.0, 560.0)],
    );
    let there = phone.shell.stage.icon(5);
    assert!((0.0..WIDTH).contains(&there.0), "{there:?}");
    assert!(phone.shell.stage.icon(6).0 < 0.0, "it is another page");
    // The dock is on all of them.
    assert!((0.0..WIDTH).contains(&phone.shell.stage.icon(0).0));
    // Back to the first page, and no farther.
    for _ in 0..2 {
        phone.swipe((60.0, 300.0), (330.0, 300.0), 0.12);
        phone.rest();
    }
    assert!((0.0..WIDTH).contains(&phone.shell.stage.icon(6).0));
    assert!(phone.shell.stage.icon(5).0 > WIDTH);
    // A swipe may begin on an icon, and does not open it.
    let on = phone.shell.stage.icon(6);
    phone.swipe(on, (on.0 - 200.0, on.1), 0.12);
    phone.rest();
    assert_eq!(phone.showing(), "home");
    assert_eq!(phone.shell.stage.icon(5), there);
    phone.open(5);
    phone.rest();
    assert_eq!(phone.showing(), "Calculator");
    phone.close();
    phone.rest();
    assert_eq!(phone.shell.stage.icon(5), there);
    // An app from the first page goes home to the first page.
    phone.swipe((60.0, 300.0), (330.0, 300.0), 0.12);
    phone.rest();
    phone.open(6);
    phone.rest();
    phone.close();
    phone.rest();
    assert!((0.0..WIDTH).contains(&phone.shell.stage.icon(6).0));
}

#[test]
fn an_icon_moves_between_the_dock_and_a_page() {
    let mut phone = Phone::new("home");
    phone.rest();
    let from = phone.shell.stage.icon(0);
    carry(
        &mut phone,
        from,
        &[(WIDTH - 6.0, 600.0), (WIDTH / 2.0, 560.0)],
    );
    let there = phone.shell.stage.icon(0);
    assert!((0.0..WIDTH).contains(&there.0) && there.1 < 700.0);
    phone.swipe((60.0, 300.0), (330.0, 300.0), 0.12);
    phone.rest();
    assert_eq!(phone.shell.stage.icon(0).0, there.0 + WIDTH);
}

/// The apps in each folder.
fn folders(phone: &Phone) -> Vec<Vec<usize>> {
    let all = phone.shell.stage.folders();
    all.map(|folder| folder.2.to_vec()).collect()
}

#[test]
fn icons_make_a_folder_and_leave_it() {
    let mut phone = Phone::new("home");
    phone.rest();
    let [from, other, third] = [5, 6, 7].map(|i| phone.shell.stage.icon(i));
    carry(&mut phone, from, &[other]);
    assert_eq!(folders(&phone), [[6, 5]]);
    let near = |a: (f32, f32), b: (f32, f32)| (a.0 - b.0).hypot(a.1 - b.1) < 30.0;
    assert!(near(phone.shell.stage.icon(5), other) && near(phone.shell.stage.icon(6), other));
    // Another one goes into the same.
    carry(&mut phone, third, &[other]);
    assert_eq!(folders(&phone), [[6, 5, 7]]);
    // It opens, and the apps are large and apart. A tap beside it closes it.
    phone.tap(other);
    phone.rest();
    assert!(!near(phone.shell.stage.icon(5), phone.shell.stage.icon(6)));
    assert_eq!(phone.showing(), "home");
    phone.tap((200.0, 120.0));
    phone.rest();
    assert!(near(phone.shell.stage.icon(7), other));
    // An app opens from it, and goes home into it.
    phone.tap(other);
    phone.rest();
    phone.open(7);
    phone.rest();
    assert_eq!(phone.showing(), "Glide");
    phone.close();
    phone.rest();
    assert!(near(phone.shell.stage.icon(7), other));
    // Within the panel they change places, and outside of it they leave.
    phone.tap(other);
    phone.rest();
    let [a, b] = [6, 7].map(|i| phone.shell.stage.icon(i));
    carry(&mut phone, a, &[b]);
    assert_eq!(folders(&phone), [[5, 7, 6]]);
    let first = phone.shell.stage.icon(5);
    carry(&mut phone, first, &[(150.0, 640.0)]);
    assert_eq!(folders(&phone), [[7, 6]]);
    assert!(near(phone.shell.stage.icon(5), (150.0, 640.0)));
    // The last but one takes the folder along: the other app has its place.
    phone.tap(other);
    phone.rest();
    let at = phone.shell.stage.icon(7);
    carry(&mut phone, at, &[(330.0, 640.0)]);
    assert!(folders(&phone).is_empty());
    assert_eq!(phone.shell.stage.icon(6), other);
    phone.open(6);
    phone.rest();
    assert_eq!(phone.showing(), "Monitor");
}

#[test]
fn an_icon_in_the_hand_leads_to_no_empty_page() {
    let mut phone = Phone::new("home");
    phone.rest();
    let from = phone.shell.stage.icon(0);
    // Between two rows, so that it takes no place on the new page.
    carry(&mut phone, from, &[(WIDTH - 4.0, 700.0)]);
    assert!((0.0..WIDTH).contains(&phone.shell.stage.icon(5).0));
}

#[test]
fn only_one_icon_is_in_the_hand() {
    let mut phone = Phone::new("home");
    phone.rest();
    let [a, b] = [5, 6].map(|i| phone.shell.stage.icon(i));
    phone.shell.touch(0, Phase::Down, a.0, a.1, phone.now);
    phone.frames(60);
    phone
        .shell
        .touch(0, Phase::Move, a.0 - 10.0, a.1 - 250.0, phone.now);
    phone.frames(5);
    phone.shell.touch(1, Phase::Down, b.0, b.1, phone.now);
    phone.frames(80);
    phone
        .shell
        .touch(0, Phase::Up, a.0 - 10.0, a.1 - 250.0, phone.now);
    phone.shell.touch(1, Phase::Up, b.0, b.1, phone.now);
    phone.rest();
    let now = phone.shell.stage.icon(5);
    let row = (644.0 - now.1) / 104.0;
    assert!(row.fract() == 0.0, "{now:?} is no place");
    assert_eq!(phone.shell.stage.icon(6), b);
}

#[test]
fn a_lock_ends_what_a_finger_did_to_a_folder() {
    let mut phone = Phone::new("folder");
    phone.rest();
    let (place, _, _) = phone.shell.stage.folders().next().unwrap();
    phone.tap(phone.shell.stage.icon(2));
    phone.rest();
    let at = phone.shell.stage.icon(2);
    phone.shell.touch(0, Phase::Down, at.0, at.1, phone.now);
    phone.frames(60);
    phone.shell.touch(0, Phase::Move, 200.0, 250.0, phone.now);
    phone.frames(3);
    assert_eq!(folders(&phone).len(), 1, "the other app is alone");
    let kept = phone.shell.keep();
    assert!(kept.contains(&format!("place {place} Glide")), "{kept}");
    phone.shell.lock();
    assert_eq!(phone.shell.stage.places().nth(7), Some(place));
    assert!(
        kept.lines()
            .filter(|line| line.starts_with("folder"))
            .count()
            == 1
    );
}

#[test]
fn a_folder_moves_and_gets_a_name() {
    let mut phone = Phone::new("folder");
    phone.rest();
    let name = |phone: &Phone| {
        let first = phone.shell.stage.folders().next();
        first.map(|folder| (folder.0, folder.1.to_owned()))
    };
    let (place, _) = name(&phone).unwrap();
    let small = phone.shell.stage.icon(2);
    // Held and carried away, all of it goes.
    carry(&mut phone, (small.0 + 12.0, small.1), &[(150.0, 640.0)]);
    let (moved, _) = name(&phone).unwrap();
    assert!(moved != place && folders(&phone).len() == 2);
    let small = phone.shell.stage.icon(2);
    phone.tap(small);
    phone.rest();
    let icon = phone.shell.stage.icon(2);
    phone.tap((WIDTH / 2.0, icon.1 - 72.0));
    phone.rest();
    for c in "ing".chars() {
        phone.shell.write(crate::Key::Char(c));
    }
    phone.rest();
    assert_eq!(name(&phone).unwrap().1, "Playing");
    for _ in 0..9 {
        phone.shell.write(crate::Key::Delete);
    }
    phone.shell.write(crate::Key::Enter);
    phone.rest();
    assert_eq!(name(&phone).unwrap().1, "Folder", "never without a name");
    // From the bottom edge it closes, and so it does with the lock.
    phone.swipe((200.0, BOTTOM), (200.0, 500.0), 0.1);
    phone.rest();
    assert!((phone.shell.stage.icon(2).0 - small.0).abs() < 2.0);
    assert_eq!(phone.showing(), "home");
}

#[test]
fn controls_come_down_from_an_icon_too() {
    let mut phone = Phone::new("home");
    phone.rest();
    let (x, y) = phone.shell.stage.icon(9);
    phone.swipe((x, y), (x, y + 300.0), 0.2);
    phone.rest();
    assert_eq!(phone.showing(), "controls");
}

#[test]
fn an_alarm_is_set_rings_and_comes_back() {
    let mut phone = Phone::new("alarm");
    phone.rest();
    phone.shell.system.alarms.list.clear();
    phone.rest();
    // It is 19:15, so the new one is for 20:00.
    phone.tap((WIDTH / 2.0, 658.0));
    phone.rest();
    let minute = |phone: &Phone| phone.shell.system.alarms.list[0].minute;
    assert_eq!(minute(&phone), 20 * 60);
    // The wheel with the minutes goes on by three, and the one with the hours back by one.
    phone.swipe((280.0, 260.0), (280.0, 260.0 - 46.0 * 3.0), 1.2);
    phone.rest();
    phone.tap((110.0, 180.0));
    phone.rest();
    let now = minute(&phone);
    assert!(now / 60 == 19 && (2..8).contains(&(now % 60)), "{now}");
    phone.shell.system.alarms.list[0].minute = 19 * 60 + 16;
    phone.shell.lock();
    phone.frames(70 * 120);
    assert!(phone.shell.rings());
    assert!(phone.shell.feels().contains(&Feel::Heavy));
    // Any key lets it come back later, and the button ends it.
    assert!(phone.shell.stop_ringing() && !phone.shell.rings());
    assert!(phone.shell.system.alarms.list[0].again.is_some());
    let now = phone.now;
    phone.shell.system.alarms.ring(0, now);
    phone.rest_while_ringing();
    phone.tap((WIDTH - 90.0, 108.0));
    phone.rest();
    assert!(!phone.shell.rings() && !phone.shell.system.alarms.list[0].on);
}

fn charge(percent: u8, charging: bool) -> Option<Charge> {
    Some(Charge { percent, charging })
}

#[test]
fn a_notice_comes_waits_and_leads_somewhere() {
    let mut phone = Phone::new("home");
    phone.shell.set_charge(charge(21, false));
    phone.rest();
    assert!(phone.shell.notices.is_empty());
    phone.shell.set_charge(charge(20, false));
    phone.rest();
    assert_eq!(phone.shell.notices.banner(), Some("Battery low"));
    // It stands still without a single frame, and then it leaves.
    phone.now += 5.0;
    phone
        .shell
        .set_time(phone.now, Some(1_798_744_500 + phone.now as i64));
    phone.rest();
    assert_eq!(phone.shell.notices.banner(), None);
    assert_eq!(phone.shell.notices.titles(), ["Battery low"]);
    // The same news twice is one notice, and the cable takes it away.
    phone.shell.set_charge(charge(10, false));
    assert_eq!(phone.shell.notices.titles(), ["Battery very low"]);
    phone.shell.set_charge(charge(5, false));
    assert_eq!(phone.shell.notices.titles(), ["Battery almost empty"]);
    phone.shell.set_charge(charge(6, true));
    assert!(phone.shell.notices.is_empty());

    let path = PathBuf::from("/home/Pictures/Example.png");
    phone.shell.shot_saved(Ok(path));
    phone.rest();
    assert_eq!(phone.shell.notices.banner(), None);
    phone.swipe((200.0, 10.0), (200.0, 500.0), 0.2);
    phone.rest();
    assert_eq!(phone.showing(), "controls");
    phone.tap((WIDTH / 2.0, notices::IN_CONTROLS + 20.0));
    phone.rest();
    assert_eq!(phone.showing(), "Files");
    assert!(phone.shell.notices.is_empty());
}

#[test]
fn notices_are_thrown_aside_or_cleared() {
    let mut phone = Phone::new("told-controls");
    phone.rest();
    assert_eq!(phone.shell.notices.titles().len(), 4);
    let y = notices::IN_CONTROLS + 20.0;
    phone.swipe((100.0, y), (330.0, y), 0.15);
    phone.rest();
    assert_eq!(phone.shell.notices.titles().len(), 3);
    assert_eq!(phone.showing(), "controls");
    // Pulling up at one puts the controls away.
    phone.swipe((200.0, y + 90.0), (200.0, 20.0), 0.15);
    phone.rest();
    assert_eq!(phone.showing(), "home");
    phone.swipe((200.0, 10.0), (200.0, 500.0), 0.2);
    phone.rest();
    phone.tap((WIDTH - MARGIN - 36.0, notices::IN_CONTROLS - 24.0));
    phone.rest();
    assert!(phone.shell.notices.is_empty());
}

#[test]
fn a_notice_on_the_lock_screen_asks_for_the_passcode() {
    let mut phone = Phone::new("told-lock");
    phone.shell.system.passcode = Some("2580".to_owned());
    phone.rest();
    phone.tap((WIDTH / 2.0, notices::ON_LOCK + 20.0));
    phone.rest();
    assert_eq!(phone.showing(), "passcode");
    phone.enter("2580");
    phone.rest();
    assert_eq!(phone.showing(), "Clock");
    // A swipe up that begins on a notice unlocks as anywhere else.
    phone.shell.system.passcode = None;
    phone.shell.lock();
    phone.rest();
    let y = notices::ON_LOCK + 30.0;
    phone.swipe((200.0, y), (200.0, y - 260.0), 0.12);
    phone.rest();
    assert_eq!(phone.showing(), "Clock");
}

#[test]
fn wrong_passcodes_have_to_wait() {
    let mut phone = Phone::new("lock");
    phone.shell.system.passcode = Some("2580".to_owned());
    phone.swipe((200.0, 700.0), (200.0, 300.0), 0.12);
    phone.rest();
    for _ in 0..5 {
        phone.enter("1111");
        phone.rest();
    }
    phone.enter("2580");
    phone.rest();
    assert_eq!(
        phone.showing(),
        "passcode",
        "nothing counts for half a minute"
    );
    // Neither does switching the screen off help.
    phone.shell.lock();
    phone.swipe((200.0, 700.0), (200.0, 300.0), 0.12);
    phone.rest();
    phone.enter("2580");
    phone.rest();
    assert_eq!(phone.showing(), "passcode");
    phone.now += 31.0;
    phone.frames(60);
    phone.enter("2580");
    phone.rest();
    assert_eq!(phone.showing(), "home");
}

#[test]
fn searching_finds_opens_and_goes_away() {
    let mut phone = Phone::new("home");
    phone.rest();
    let up = |phone: &mut Phone| {
        phone.swipe((200.0, 420.0), (200.0, 120.0), 0.12);
        phone.rest();
        assert_eq!(phone.showing(), "search");
        assert!(phone.shell.memory.focus.is_some());
    };
    let write = |phone: &mut Phone, text: &str| {
        for c in text.chars() {
            phone.shell.write(Key::Char(c));
        }
        phone.rest();
    };
    up(&mut phone);
    write(&mut phone, "calen");
    phone.shell.write(Key::Enter);
    phone.rest();
    assert_eq!(phone.showing(), "Calendar");
    phone.close();
    phone.rest();
    // It begins with an empty line, and the bottom edge closes it.
    up(&mut phone);
    write(&mut phone, "2+3");
    phone.tap((WIDTH / 2.0, 150.0));
    phone.rest();
    assert_eq!(phone.showing(), "Calculator");
    assert_eq!(phone.shell.stage.text(5), "2+3");
    phone.close();
    phone.rest();
    up(&mut phone);
    phone.swipe((200.0, BOTTOM), (200.0, 500.0), 0.12);
    phone.rest();
    assert_eq!(phone.showing(), "home");
    assert!(phone.shell.memory.focus.is_none());
    // A swipe may begin on an icon, and a small one does nothing.
    let (x, y) = phone.shell.stage.icon(8);
    phone.swipe((x, y), (x, y - 300.0), 0.12);
    phone.rest();
    assert_eq!(phone.showing(), "search");
    phone.shell.lock();
    phone.rest();
    assert_eq!(phone.showing(), "lock");
}

#[test]
fn tiles_can_be_others() {
    let mut phone = Phone::new("tiles");
    phone.rest();
    // The second place, and then a kind that was not there. Later one that was.
    let second = (WIDTH / 2.0 - 46.0, 200.0);
    phone.tap(second);
    phone.rest();
    let before = phone.shell.system.taste.tiles;
    let row = |i: usize| (WIDTH / 2.0, 148.0 + 196.0 + 14.0 + 29.0 + i as f32 * 58.0);
    phone.tap(row(4));
    phone.rest();
    let after = phone.shell.system.taste.tiles;
    assert_eq!((after[1], after[4]), (before[4], before[1]));
    phone.shell.system.taste.tiles = [11, 12, 13, 0, 1, 2, 3, 4];
    phone.swipe((200.0, 10.0), (200.0, 500.0), 0.2);
    phone.rest();
    for slot in 0..3 {
        phone.tap(controls::tile(slot).center());
        phone.rest();
    }
    let taste = &phone.shell.system.taste;
    assert!(taste.quiet && taste.tone == 3 && taste.warm == taste::When::Always);
    assert_eq!(phone.showing(), "controls");
}

#[test]
fn an_event_is_written_and_reminds() {
    let mut phone = Phone::new("home");
    phone.rest();
    phone.open(4);
    phone.rest();
    phone.tap((WIDTH - MARGIN - 38.0, 528.0 + 8.0 + 39.0));
    phone.rest();
    assert!(phone.shell.memory.focus.is_some());
    for c in "Ferry".chars() {
        phone.shell.write(Key::Char(c));
    }
    phone.shell.write(Key::Enter);
    phone.rest();
    // The page is longer than the screen.
    phone.swipe((60.0, 560.0), (60.0, 200.0), 0.3);
    phone.rest();
    for y in (HEIGHT as usize / 2..HEIGHT as usize - 50)
        .step_by(24)
        .rev()
    {
        if phone.shell.system.events.list.is_empty() {
            phone.tap((WIDTH / 2.0, y as f32));
            phone.rest();
        }
    }
    let event = phone.shell.system.events.list[0].clone();
    assert_eq!((event.title.as_str(), event.day), ("Ferry", 20_818));
    assert_eq!(phone.shell.stage.text(4), "");
    phone.shell.system.events.list[0].minute = Some(19 * 60 + 27);
    phone.shell.lock();
    phone.shell.feels();
    for _ in 0..130 {
        phone.now += 1.0;
        phone
            .shell
            .set_time(phone.now, Some(1_798_744_500 + phone.now as i64));
    }
    assert_eq!(phone.shell.notices.titles(), ["Ferry"]);
    assert!(phone.shell.lights_up() && !phone.shell.lights_up());
    assert!(phone.shell.feels().contains(&Feel::Heavy));
}

#[test]
fn a_held_key_offers_accents_and_the_globe_changes_the_language() {
    let mut phone = Phone::new("home");
    phone.open(1);
    phone.rest();
    phone.tap((WIDTH - 62.0, HEIGHT - 86.0));
    phone.rest();
    let top = HEIGHT - keyboard::TALL + 10.0;
    let e = (100.0, top + 29.0);
    // It lifts where it is, and then one further on.
    for by in [0.0, 42.0] {
        phone.shell.touch(0, Phase::Down, e.0, e.1, phone.now);
        phone.frames(60);
        phone
            .shell
            .touch(0, Phase::Move, e.0 + by, e.1 - 20.0, phone.now);
        phone.frames(10);
        phone
            .shell
            .touch(0, Phase::Up, e.0 + by, e.1 - 20.0, phone.now);
        phone.rest();
    }
    // Two spaces.
    let space = (210.0, top + 3.0 * 58.0 + 26.0);
    phone.tap(space);
    phone.tap(space);
    phone.rest();
    phone.shell.system.taste.switch_layout(9);
    phone.shell.system.taste.layout = 0;
    phone.rest();
    phone.tap((94.0, top + 3.0 * 58.0 + 26.0));
    phone.rest();
    assert_eq!(phone.shell.system.taste.layout, 9);
    // The i with a dot, large at the start of a sentence, and the last key of the first row.
    phone.tap((WIDTH - 20.0, top + 29.0 + 58.0));
    phone.tap((WIDTH - 15.0, top + 29.0));
    phone.rest();
    phone.swipe((6.0, 300.0), (260.0, 300.0), 0.12);
    phone.rest();
    assert_eq!(phone.shell.stage.text(1), "Éè. İü");
}

/// Somebody who cannot unlock it must not read what a search finds.
#[test]
fn the_lock_tile_closes_the_search() {
    let mut phone = Phone::new("search-typed");
    phone.rest();
    phone.shell.system.passcode = Some("2580".to_owned());
    assert_eq!(phone.showing(), "search");
    phone.swipe((300.0, 4.0), (300.0, 420.0), 0.2);
    phone.rest();
    let slot = (0..controls::SLOTS).find(|&i| phone.shell.system.taste.tiles[i] == controls::LOCK);
    phone.tap(controls::tile(slot.unwrap()).center());
    phone.rest();
    assert_eq!(phone.showing(), "lock");
    assert!(phone.shell.memory.focus.is_none());
    phone.tap((200.0, 170.0));
    phone.rest();
    assert_eq!(phone.showing(), "lock");
}

/// Whatever a finger held has to come to rest when it is taken away.
#[test]
fn nothing_hangs_half_way() {
    // A notice that is pushed aside while another one comes.
    let mut phone = Phone::new("told-lock");
    phone.rest();
    let (x, y) = (200.0, 360.0);
    phone.shell.touch(0, Phase::Down, x, y, phone.now);
    phone.frames(2);
    phone.shell.touch(0, Phase::Move, x + 60.0, y, phone.now);
    phone.frames(2);
    phone.shell.pose_notices();
    phone.shell.touch(0, Phase::Up, x + 60.0, y, phone.now);
    phone.rest();
    // The search, half open, and then the power menu.
    let mut phone = Phone::new("home");
    phone.rest();
    phone.shell.touch(0, Phase::Down, 200.0, 420.0, phone.now);
    for by in 1..=8 {
        phone
            .shell
            .touch(0, Phase::Move, 200.0, 420.0 - 20.0 * by as f32, phone.now);
        phone.frame();
    }
    phone.shell.show_power_menu();
    phone.shell.touch(0, Phase::Up, 200.0, 260.0, phone.now);
    phone.rest();
    // The pages of the home screen, when the screen goes off.
    let mut phone = Phone::new("home");
    phone.rest();
    phone.shell.touch(0, Phase::Down, 300.0, 420.0, phone.now);
    for by in 1..=8 {
        phone
            .shell
            .touch(0, Phase::Move, 300.0 - 20.0 * by as f32, 420.0, phone.now);
        phone.frame();
    }
    phone.shell.lock();
    phone.shell.wake();
    phone.rest();
}

#[test]
fn a_reminder_does_not_take_what_is_being_written() {
    let mut phone = Phone::new("event");
    phone.rest();
    phone.shell.system.visit = Some((4, Some("20830".to_owned())));
    phone.rest();
    phone.tap((WIDTH / 2.0, 714.0));
    phone.rest();
    let titles: Vec<_> = phone
        .shell
        .system
        .events
        .list
        .iter()
        .map(|own| &own.title)
        .collect();
    assert_eq!(titles, ["Ferry to the island"]);
}

#[test]
fn the_line_on_the_lock_screen_stays() {
    let mut phone = Phone::new("home");
    phone.shell.system.taste.message = "Found it? Call me".to_owned();
    phone.shell.system.visit = Some((crate::apps::SETTINGS, Some("locking".to_owned())));
    phone.rest();
    assert_eq!(phone.shell.system.taste.message, "Found it? Call me");
}

#[test]
fn the_saver_lowers_and_gives_everything_back() {
    let mut phone = Phone::new("home");
    phone.shell.set_brightness(0.8);
    phone.shell.system.saver.at = 2;
    phone.shell.set_charge(charge(21, false));
    let all = |shell: &Shell| {
        let blur = shell.system.blurs();
        (
            shell.refresh_rate(),
            blur,
            shell.timeout(),
            shell.patience(),
        )
    };
    let before = all(&phone.shell);
    phone.shell.set_charge(charge(20, false));
    phone.rest();
    assert_eq!(phone.shell.notices.banner(), Some("Battery saver is on"));
    assert_eq!(all(&phone.shell), (60, false, Some(30), 3.0));
    assert!((phone.shell.brightness() - 0.6).abs() < 0.01);
    // The next shell finds the screen as dark as it is, and the slider where it was.
    let mut next = Shell::new();
    next.set_time(0.0, Some(1_798_744_500));
    next.restore(&phone.shell.keep());
    next.set_brightness(phone.shell.brightness());
    assert!(next.saves() && (next.system.brightness - 0.8).abs() < 0.01);
    // What is chosen while it is on counts, and the rest comes back.
    phone.shell.system.set_blur(true);
    assert_eq!(all(&phone.shell), (60, true, Some(30), 3.0));
    phone.shell.set_charge(charge(20, true));
    phone.rest();
    assert_eq!(all(&phone.shell), before);
    assert!((phone.shell.brightness() - 0.8).abs() < 0.01);
}

#[test]
fn the_battery_in_the_controls_leads_to_its_page() {
    let mut phone = Phone::new("controls");
    phone.shell.set_charge(charge(60, false));
    phone.frame();
    phone.tap((WIDTH - 40.0, 28.0));
    phone.rest();
    assert_eq!(phone.showing(), "Settings");
    assert!(phone.shell.system.watches_battery);
}

/// Holds a finger still until what it holds is picked up, and lifts it.
fn press_long(phone: &mut Phone, (x, y): (f32, f32)) {
    phone.shell.touch(0, Phase::Down, x, y, phone.now);
    phone.frames(60);
    phone.shell.touch(0, Phase::Up, x, y, phone.now);
    phone.rest();
}

fn write(phone: &mut Phone, keys: &[Key]) {
    for &key in keys {
        phone.shell.write(key);
        phone.frame();
    }
    phone.rest();
}

#[test]
fn a_held_word_is_copied_cut_and_pasted() {
    let mut phone = Phone::new("writing");
    press_long(&mut phone, (100.0, 160.0));
    write(&mut phone, &[Key::Copy]);
    assert_eq!(phone.shell.memory.marking.clip, "glide");
    // Cut is the first thing in the bar, which is above the word.
    let bar = phone.shell.memory.marking.place();
    assert!(bar.y + bar.h < 150.0 && bar.y > 50.0, "{bar:?}");
    phone.tap((bar.x + 24.0, bar.center().1));
    phone.rest();
    let text = phone.shell.stage.text(1);
    assert!(text.contains("Petrels  on the air"), "{text}");
    write(&mut phone, &[Key::Undo]);
    assert!(phone.shell.stage.text(1).contains("Petrels glide on"));
    write(&mut phone, &[Key::Redo, Key::Paste, Key::Paste]);
    let text = phone.shell.stage.text(1);
    assert!(text.contains("Petrels glideglide on"), "{text}");
    write(&mut phone, &[Key::All, Key::Char('x')]);
    assert!(!phone.shell.stage.text(1).contains("Petrels"));
    // It is not among what is kept.
    assert!(!phone.shell.keep().contains("glideglide"));
}

#[test]
fn handles_follow_the_finger_past_each_other() {
    let mut phone = Phone::new("writing");
    press_long(&mut phone, (100.0, 160.0));
    let copied = |phone: &mut Phone| {
        write(phone, &[Key::Copy]);
        phone.shell.memory.marking.clip.clone()
    };
    assert_eq!(copied(&mut phone), "glide");
    // The right handle, to the end of the line below.
    let (left, right) = (85.0, 127.0);
    phone.swipe((right + 8.0, 186.0), (400.0, 213.0), 0.4);
    phone.rest();
    let long = copied(&mut phone);
    assert!(
        long.starts_with("glide on the air") && long.len() > 40,
        "{long}"
    );
    press_long(&mut phone, (100.0, 160.0));
    phone.swipe((right + 8.0, 186.0), (left - 40.0, 186.0), 0.4);
    phone.rest();
    let before = copied(&mut phone);
    assert!(
        "Petrels ".ends_with(&before) && !before.is_empty(),
        "{before}"
    );
}

#[test]
fn a_password_is_never_copied() {
    let mut phone = Phone::new("wifi-password");
    phone.shell.memory.marking.clip = "from before".to_owned();
    write(&mut phone, &[Key::All, Key::Copy, Key::Cut]);
    assert_eq!(phone.shell.memory.marking.clip, "from before");
    assert!(
        phone
            .shell
            .stage
            .text(apps::SETTINGS)
            .contains("example-only")
    );
    write(&mut phone, &[Key::Paste]);
    assert!(
        phone
            .shell
            .stage
            .text(apps::SETTINGS)
            .contains("from before")
    );
}

#[test]
fn a_page_of_the_web_can_be_copied() {
    let mut phone = Phone::new("web-page");
    phone.rest();
    let mut words = Vec::new();
    for y in [300.0, 340.0, 420.0, 520.0] {
        press_long(&mut phone, (120.0, y));
        let bar = phone.shell.memory.marking.place();
        // Nothing can be cut, so copying comes first.
        phone.tap((bar.x + 24.0, bar.center().1));
        phone.rest();
        words.push(std::mem::take(&mut phone.shell.memory.marking.clip));
    }
    words.retain(|word| !word.is_empty());
    assert!(words.len() > 1, "{words:?}");
    assert!(words.iter().all(|word| !word.contains(' ')), "{words:?}");
}

#[test]
fn two_taps_switch_the_screen_off_if_that_was_chosen() {
    for pose in ["lock", "home"] {
        let mut phone = Phone::new(pose);
        let empty = (300.0, 300.0);
        phone.tap(empty);
        phone.tap(empty);
        phone.rest();
        assert_eq!(phone.shell.requests(), [], "{pose}");
        phone.shell.system.shortcuts.taps = true;
        phone.tap(empty);
        phone.frames(60);
        phone.tap(empty);
        phone.rest();
        assert_eq!(phone.shell.requests(), [], "{pose}: too slow");
        phone.frames(60);
        phone.tap(empty);
        phone.tap(empty);
        assert_eq!(phone.shell.requests(), [Request::ScreenOff], "{pose}");
    }
}

#[test]
fn the_corners_of_the_lock_screen() {
    let (left, right) = ((52.0, HEIGHT - 62.0), (WIDTH - 52.0, HEIGHT - 62.0));
    let mut phone = Phone::new("lock");
    phone.shell.set_can_light();
    phone.tap(left);
    phone.rest();
    assert!(phone.shell.torch() && phone.showing() == "lock");
    // A finger that only begins there unlocks as usual.
    phone.swipe(left, (60.0, 300.0), 0.1);
    phone.rest();
    assert!(phone.shell.torch() && phone.showing() == "home");

    let mut phone = Phone::new("lock");
    phone.shell.system.passcode = Some("2580".to_owned());
    phone.tap(right);
    phone.rest();
    assert_eq!(phone.showing(), "passcode");
    phone.enter("2580");
    phone.rest();
    assert_eq!(phone.showing(), "Notes");

    phone.shell.system.shortcuts.of[0] = crate::shortcuts::Shortcut::App(0);
    assert!(phone.shell.has_double_press());
    phone.shell.press_twice();
    phone.rest();
    assert_eq!(phone.showing(), "Clock");
}

#[test]
fn a_locked_app_shows_nothing_before_the_passcode() {
    let mut phone = Phone::new("writing");
    phone.close();
    phone.rest();
    phone.shell.system.passcode = Some("258025".to_owned());
    phone.shell.system.private[apps::NOTES] = true;
    phone.open(apps::NOTES);
    phone.rest();
    let covered = phone.scene.len();
    // A wrong one, then the right one.
    for (code, opens) in [("111111", false), ("258025", true)] {
        phone.enter(code);
        phone.rest();
        assert_eq!(phone.shell.stage.is_cleared(apps::NOTES), opens, "{code}");
    }
    assert_ne!(phone.scene.len(), covered);
    // Whoever leaves it has to type it again.
    phone.close();
    phone.rest();
    phone.open(apps::NOTES);
    phone.rest();
    assert!(!phone.shell.stage.is_cleared(apps::NOTES));
    // The settings could switch it off.
    assert!(phone.shell.system.is_private(apps::SETTINGS));
    assert!(!phone.shell.system.is_private(apps::CLOCK));
    phone.shell.system.passcode = None;
    assert!(!phone.shell.system.is_private(apps::NOTES));
}

#[test]
fn larger_bolder_and_calmer() {
    let mut phone = Phone::new("home");
    let system = &mut phone.shell.system;
    (system.text_size, system.bold, system.calm) = (3, true, true);
    for app in [apps::NOTES, apps::WEB, apps::SETTINGS] {
        phone.open(app);
        phone.frames(8);
        // It is where it stays from the first frame on, but for a little.
        let r = phone.shell.stage.card(app);
        assert!(
            r.w > WIDTH * 0.9 && (r.center().0 - WIDTH / 2.0).abs() < 1.0,
            "{r:?}"
        );
        phone.rest();
        phone.close();
        phone.rest();
        assert_eq!(phone.showing(), "home");
    }
    // A page that is open already is laid out again.
    let mut phone = Phone::new("web-page");
    phone.rest();
    phone.shell.system.text_size = 3;
    phone.shell.memory.wake();
    phone.rest();
    press_long(&mut phone, (120.0, 250.0));
    let bar = phone.shell.memory.marking.place();
    assert!(bar.w > 0.0);
}
