// SPDX-License-Identifier: GPL-3.0-or-later
//! A monkey with the phone: everything a hand can do, at random, but the same for the same seed.
//!
//! `MONKEY=5000 cargo test -p petrel-shell monkey` plays more rounds than usual.

use crate::filing::Disk;
use crate::shortcuts::Shortcut;
use crate::system::{TIMES, Timer};
use crate::tests::{BOTTOM, Phone};
use crate::visiting::invite;
use crate::{Charge, HEIGHT, Key, Phase, Request, WIDTH, apps::APPS, keyboard};

struct Random(u64);

impl Random {
    fn new(seed: u64) -> Self {
        // Seeds beside each other shall not begin alike.
        Self((seed + 1).wrapping_mul(0x9E37_79B9_7F4A_7C15))
    }

    fn below(&mut self, most: usize) -> usize {
        self.0 ^= self.0 << 13;
        self.0 ^= self.0 >> 7;
        self.0 ^= self.0 << 17;
        ((self.0 >> 11) % most as u64) as usize
    }

    fn between(&mut self, from: f32, to: f32) -> f32 {
        from + (to - from) * self.below(1000) as f32 / 1000.0
    }

    /// The edges matter most.
    fn place(&mut self) -> (f32, f32) {
        let x = match self.below(6) {
            0 => 5.0,
            _ => self.between(0.0, WIDTH),
        };
        let y = match self.below(7) {
            0 | 1 => BOTTOM,
            2 => 12.0,
            _ => self.between(0.0, HEIGHT),
        };
        (x, y)
    }
}

const FINGERS: usize = 4;

struct Monkey {
    phone: Phone,
    random: Random,
    down: [Option<(f32, f32)>; FINGERS],
}

impl Monkey {
    fn new(seed: u64) -> Self {
        let mut random = Random::new(seed);
        let poses = [
            "home",
            "lock",
            "recents",
            "settings",
            "notes",
            "draw",
            "files",
            "files",
            "folder",
            "folder-open",
            "folder-name",
        ];
        let mut phone = Phone::new(poses[random.below(poses.len())]);
        phone.shell.set_can_vibrate();
        phone.disk = Some(Disk::new());
        phone.shell.set_can_light();
        invite(&mut phone, "One");
        invite(&mut phone, "Two");
        phone.shell.set_measurement("");
        if random.below(4) == 0 {
            phone.shell.system.passcode = Some("2580".to_owned());
        }
        Self {
            phone,
            random,
            down: [None; FINGERS],
        }
    }

    fn touch(&mut self, finger: usize, phase: Phase, (x, y): (f32, f32)) {
        self.phone.shell.touch(finger, phase, x, y, self.phone.now);
        let there = matches!(phase, Phase::Down | Phase::Move);
        self.down[finger] = there.then_some((x, y));
    }

    fn some_frames(&mut self, most: usize) {
        for _ in 0..self.random.below(most) {
            self.frame();
        }
    }

    fn frame(&mut self) {
        self.phone.frame();
        // What the phone does when it is asked to.
        if self.phone.shell.requests().contains(&Request::Lock) {
            self.lock();
        }
        assert!(self.phone.shell.memory.is_sound(), "a number is broken");
        for (i, app) in APPS.iter().enumerate() {
            let ((open, place, lift), r) = (self.phone.window(i), self.phone.shell.stage.card(i));
            let sum = open + place + lift + f64::from(r.x + r.y + r.w + r.h);
            assert!(sum.is_finite(), "{} is at {r:?}", app.name);
        }
    }

    fn lock(&mut self) {
        self.phone.shell.lock();
        self.phone.shell.wake();
    }

    fn lift(&mut self, finger: usize) {
        if let Some(at) = self.down[finger] {
            let taken = self.random.below(6) == 0;
            let phase = if taken { Phase::Cancel } else { Phase::Up };
            self.touch(finger, phase, at);
        }
    }

    /// A finger that is not on the glass yet comes down.
    fn press(&mut self, at: (f32, f32)) -> usize {
        let finger = self.random.below(FINGERS);
        self.lift(finger);
        self.touch(finger, Phase::Down, at);
        finger
    }

    fn swipe(&mut self, from: (f32, f32), to: (f32, f32), steps: usize) {
        let finger = self.press(from);
        for step in 1..=steps {
            self.frame();
            // Locking takes the fingers away.
            if self.down[finger].is_some() {
                let t = step as f32 / steps as f32;
                let at = (from.0 + (to.0 - from.0) * t, from.1 + (to.1 - from.1) * t);
                self.touch(finger, Phase::Move, at);
            }
        }
        // Some rest on the glass for longer.
        if self.random.below(6) != 0 {
            self.lift(finger);
        }
    }

    fn act(&mut self) {
        let at = self.random.place();
        match self.random.below(19) {
            0..=2 => {
                let finger = self.press(at);
                self.some_frames(5);
                self.lift(finger);
            }
            3..=5 => {
                let to = self.random.place();
                let steps = 2 + self.random.below(25);
                self.swipe(at, to, steps);
            }
            6 => {
                self.press(at);
            }
            7 | 8 => {
                for finger in 0..FINGERS {
                    if let Some((x, y)) = self.down[finger] {
                        let (dx, dy) = (
                            self.random.between(-60.0, 60.0),
                            self.random.between(-90.0, 90.0),
                        );
                        self.touch(finger, Phase::Move, (x + dx, y + dy));
                    }
                }
            }
            9 => {
                let finger = self.press(at);
                for _ in 0..55 {
                    self.frame();
                }
                if self.down[finger].is_some() && self.random.below(2) == 0 {
                    let to = self.random.place();
                    self.touch(finger, Phase::Move, to);
                    self.frame();
                }
                self.lift(finger);
            }
            16 | 17 => {
                // One icon is carried onto or beside another, or out of a folder.
                let [from, to] = [0; 2].map(|_| {
                    let icon = self.random.below(APPS.len() + 2);
                    self.phone.shell.stage.icon(icon)
                });
                let by = self.random.between(-45.0, 45.0);
                let finger = self.press(from);
                for _ in 0..55 {
                    self.frame();
                }
                self.touch(finger, Phase::Move, (to.0 + by, to.1));
                self.some_frames(40);
                self.lift(finger);
            }
            10 if self.random.below(4) == 0 => {
                self.phone.shell.system.shortcuts.taps ^= true;
                let size = self.random.below(4);
                let system = &mut self.phone.shell.system;
                (system.text_size, system.calm, system.bold) = (size, size > 2, size > 1);
                let app = self.random.below(APPS.len());
                self.phone.shell.system.private[app] ^= true;
                self.phone.shell.system.shortcuts.of[0] =
                    Shortcut::App(self.random.below(APPS.len()));
                self.phone.shell.press_twice();
            }
            10 if self.random.below(2) == 0 => self.phone.shell.show_power_menu(),
            10 => self.lock(),
            11 => {
                self.phone.shell.fall_asleep();
                self.some_frames(30);
                self.phone.shell.rise();
            }
            12 | 13 => {
                for _ in 0..1 + self.random.below(12) {
                    let top = HEIGHT - keyboard::TALL;
                    let key = (
                        self.random.between(0.0, WIDTH),
                        self.random.between(top, HEIGHT - 42.0),
                    );
                    let finger = self.press(key);
                    self.some_frames(3);
                    self.lift(finger);
                }
                // A word is held, and something is done with it, as from a real keyboard.
                let at = self.random.place();
                let finger = self.press(at);
                for _ in 0..55 {
                    self.frame();
                }
                self.lift(finger);
                for _ in 0..self.random.below(4) {
                    let letter = ['c', 'x', 'v', 'a', 'z', 'y'][self.random.below(6)];
                    self.phone
                        .shell
                        .write(Key::command(letter).expect("it is one of them"));
                    self.some_frames(4);
                }
            }
            14 | 15 => {
                let icon = self.random.below(APPS.len() + 2);
                let at = self.phone.shell.stage.icon(icon);
                let finger = self.press(at);
                self.frame();
                self.lift(finger);
            }
            _ => match self.random.below(6) {
                0 => {
                    let until = self.phone.now + 0.4;
                    self.phone.shell.system.timer = Timer::Runs { until, whole: 0.4 };
                }
                1 => {
                    self.phone.shell.stop_ringing();
                }
                2 => {
                    let charge = Charge {
                        percent: self.random.below(101) as u8,
                        charging: self.random.below(2) == 0,
                    };
                    self.phone.shell.system.saver.at = self.random.below(4);
                    self.phone.shell.set_charge(Some(charge));
                }
                3 => {
                    let taste = &mut self.phone.shell.system.taste;
                    (taste.shape, taste.size) = (self.random.below(4), self.random.below(3));
                    (taste.paint, taste.clock) = (self.random.below(3), self.random.below(4));
                }
                4 => {
                    let now = self.phone.now;
                    let alarms = &mut self.phone.shell.system.alarms;
                    alarms.list.truncate(3);
                    alarms.list.push(crate::alarm::Alarm::new(400));
                    alarms.ring(0, now);
                }
                _ => self.phone.shell.system.timeout = TIMES[self.random.below(4)].1,
            },
        }
        self.some_frames(20);
    }

    /// Everything lifts, and what runs by itself ends.
    fn rest(&mut self) {
        for finger in 0..FINGERS {
            self.lift(finger);
        }
        let shell = &mut self.phone.shell;
        shell.system.timer = Timer::Off;
        shell.system.alarms.stop();
        shell.notices.forget();
        shell.system.stopwatch = Default::default();
        (shell.system.slow, shell.system.pace) = (false, 1);
        // A swipe would catch controls that still move away, and not the app.
        self.phone.frames(100);
        if self.phone.showing() == "Glide" {
            // The bird flies on for as long as it can.
            self.phone.close();
        }
        self.phone.rest();
        self.phone.shell.requests();
        self.check();
    }

    fn check(&self) {
        let showing = self.phone.showing();
        for (i, app) in APPS.iter().enumerate() {
            let (open, place, lift) = self.phone.window(i);
            let at = format!("{} at {open} {place} {lift} in {showing}", app.name);
            assert!(open == 0.0 || open == 1.0, "{at}");
            assert!(place.fract() == 0.0, "{at}");
            assert!(lift == 0.0 || lift == 1.0, "{at}");
            if app.name == showing {
                assert_eq!((open, place, lift), (1.0, 0.0, 0.0), "{at}");
            }
            if showing == "home" {
                assert_eq!(open, 0.0, "{at}");
            }
            if showing == "recents" {
                assert_eq!(open, lift, "{at}");
            }
        }
        let (lock, pull) = self.phone.shell.stage.levels();
        assert!(lock.fract() == 0.0 && pull.fract() == 0.0, "{lock} {pull}");
    }

    /// Nothing that begins above the bottom edge closes the app in front.
    fn stays_open(&mut self) {
        // A notice may lead elsewhere.
        self.phone.shell.notices.forget();
        let before = self.phone.showing();
        if !APPS.iter().any(|app| app.name == before) {
            return;
        }
        let from = (
            self.random.between(0.0, WIDTH),
            self.random.between(53.0, HEIGHT - 42.0),
        );
        let to = self.random.place();
        self.phone.swipe(from, to, 0.1);
        self.phone.rest_or_fly();
        self.phone.shell.requests();
        assert_eq!(self.phone.showing(), before, "{from:?} to {to:?}");
    }

    /// The ways that everybody knows lead home from anywhere.
    fn go_home(&mut self) {
        let mut way = vec![self.phone.showing()];
        while self.phone.showing() != "home" {
            match self.phone.showing() {
                "power menu" => self.phone.tap((40.0, 780.0)),
                "passcode" => {
                    // Digits from before are taken back first.
                    (0..3).for_each(|_| self.phone.tap((304.0, 717.0)));
                    for digit in self.phone.shell.system.passcode.clone().unwrap().bytes() {
                        let i = [10, 0, 1, 2, 3, 4, 5, 6, 7, 8][usize::from(digit - b'0')];
                        let x = WIDTH / 2.0 + ((i % 3) as f32 - 1.0) * 106.0;
                        self.phone.tap((x, 423.0 + (i / 3) as f32 * 98.0));
                    }
                }
                _ => self.phone.swipe((200.0, BOTTOM), (200.0, 500.0), 0.1),
            }
            self.phone.rest_or_fly();
            self.check();
            way.push(self.phone.showing());
            assert!(way.len() < 7, "no way home: {way:?}");
        }
        // An open folder closes, like all else.
        if self.phone.shell.stage.has_open_folder() {
            self.phone.swipe((200.0, BOTTOM), (200.0, 500.0), 0.1);
            self.phone.rest();
            assert!(!self.phone.shell.stage.has_open_folder());
            assert_eq!(self.phone.showing(), "home");
        }
        // Every icon is in a place of its own, and works.
        let icons: Vec<_> = (0..APPS.len())
            .map(|i| self.phone.shell.stage.icon(i))
            .collect();
        let folders = self.phone.shell.stage.folders();
        let inside: Vec<usize> = folders.flat_map(|folder| folder.2.to_vec()).collect();
        for (i, a) in icons.iter().enumerate() {
            if inside.contains(&i) {
                continue;
            }
            for (_, b) in icons[..i]
                .iter()
                .enumerate()
                .filter(|(i, _)| !inside.contains(i))
            {
                let apart = (a.0 - b.0).hypot(a.1 - b.1);
                assert!(apart > 80.0, "{} is on another icon", APPS[i].name);
            }
        }
        let i = self.random.below(APPS.len());
        // It may be on another page.
        for _ in 0..3 {
            let (x, _) = self.phone.shell.stage.icon(i);
            let (from, to) = match x {
                x if x < 0.0 => (60.0, 340.0),
                x if x > WIDTH => (340.0, 60.0),
                _ => break,
            };
            self.phone.swipe((from, 260.0), (to, 260.0), 0.12);
            self.phone.rest();
        }
        if inside.contains(&i) {
            self.phone.open(i); // the folder
            self.phone.rest();
        }
        self.phone.open(i);
        self.phone.rest_or_fly();
        assert_eq!(self.phone.showing(), APPS[i].name);
    }
}

#[test]
fn a_monkey_never_gets_stuck() {
    let rounds = std::env::var("MONKEY").ok();
    let rounds = rounds.and_then(|text| text.parse().ok()).unwrap_or(16);
    let failed: Vec<_> = (0..rounds)
        .filter(|&seed| {
            let round = std::panic::catch_unwind(|| {
                let mut monkey = Monkey::new(seed);
                for _ in 0..2 {
                    for _ in 0..14 {
                        monkey.act();
                    }
                    monkey.rest();
                    monkey.stays_open();
                    monkey.go_home();
                }
            });
            round.is_err()
        })
        .collect();
    assert!(failed.is_empty(), "with the seeds {failed:?}");
}
