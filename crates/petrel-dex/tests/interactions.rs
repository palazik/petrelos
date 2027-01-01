// SPDX-License-Identifier: GPL-3.0-or-later
//! Uses small apps as a finger would.
use petrel_dex::*;

struct Font;

impl Measure for Font {
    fn width(&self, text: &str, size: f32, _: bool) -> f32 {
        text.len() as f32 * size * 0.5
    }
}

/// An app, and what time it is for it.
struct Phone {
    app: App,
    now: u64,
}

impl Phone {
    fn new(apk: &[u8], store: Store) -> Self {
        fn send<T: Send>() {}
        send::<App>();
        let screen = Screen {
            width: 360.,
            height: 640.,
            density: 2.,
            dark: false,
        };
        let apk = Apk::read(apk.to_vec()).unwrap();
        let app = App::start(apk, screen, store, Box::new(Font)).unwrap();
        let mut phone = Self { app, now: 0 };
        phone.rest(0);
        phone
    }

    /// Lets time pass, with a frame every 8 ms.
    fn rest(&mut self, time: u64) {
        let end = self.now + time;
        loop {
            self.app.tick(self.now);
            if self.now >= end {
                break;
            }
            self.now = (self.now + 8).min(end);
        }
        assert_eq!(self.app.problems(), [""; 0]);
    }

    fn texts(&self) -> Vec<(f32, f32, &str)> {
        let texts = self.app.frame().iter().filter_map(|draw| match draw {
            Draw::Text {
                x, baseline, text, ..
            } => Some((x + 2., baseline - 4., text.as_str())),
            _ => None,
        });
        texts.collect()
    }

    fn has(&self, label: &str) {
        let texts = self.texts();
        assert!(
            texts.iter().any(|t| t.2 == label),
            "no {label} in {texts:?}"
        );
    }

    /// The finger stays as long as a real one does.
    fn tap(&mut self, x: f32, y: f32) {
        self.app.touch(Touch::Down, x, y);
        self.rest(32);
        self.app.touch(Touch::Up, x, y);
        // A list shows for 64 ms what was touched before it does anything.
        self.rest(80);
    }

    /// Taps what has this label. If there are several, the lowest one.
    fn press(&mut self, label: &str) {
        let texts = self.texts();
        let found = texts.iter().filter(|t| t.2 == label);
        let found = found.max_by(|a, b| a.1.total_cmp(&b.1));
        let &(x, y, _) = found.unwrap_or_else(|| panic!("no {label} in {texts:?}"));
        self.tap(x, y);
    }

    fn picture(&self) -> Picture {
        let mut all = self.app.frame().iter().filter_map(|draw| match draw {
            Draw::Picture { picture, .. } => Some(picture.clone()),
            _ => None,
        });
        all.next().unwrap()
    }
}

macro_rules! open {
    ($name:literal) => {
        Phone::new(
            include_bytes!(concat!("apps/", $name, ".apk")),
            Store::default(),
        )
    };
}

#[test]
fn counter() {
    let data = include_bytes!("apps/Counter.apk");
    let mut phone = Phone::new(data, Store::default());
    phone.has("Count 0");
    phone.press("Increment");
    phone.press("Increment");
    phone.has("Count 2");
    phone.app.pause();
    phone.app.resume();
    let mut next = Phone::new(data, phone.app.store());
    next.has("Count 2");
    assert!(!next.app.back());
    assert!(next.app.finished());
}

#[test]
fn calculator() {
    let mut phone = open!("Calculator");
    for key in ["7", "8", "C", "7", "+", "8", "="] {
        phone.press(key);
    }
    phone.has("15");
}

#[test]
fn todo() {
    let mut phone = open!("Todo");
    // The field is right below the bar.
    phone.tap(40., 100.);
    assert!(phone.app.wants_keyboard());
    phone.app.text("Buy teax");
    phone.app.backspace();
    phone.rest(16);
    phone.press("Add");
    phone.has("Buy tea");
    phone.has("Tasks 1");
    phone.press("Buy tea");
    phone.has("Done Buy tea");
    phone.has("Tasks 0");
    // The first way back puts the keyboard away.
    assert!(phone.app.back());
    assert!(!phone.app.wants_keyboard());
}

#[test]
fn stopwatch() {
    let mut phone = open!("Stopwatch");
    phone.rest(500);
    phone.press("Start");
    phone.rest(900);
    phone.has("Seconds 0");
    phone.rest(100);
    phone.has("Seconds 1");
    phone.press("Stop");
    phone.rest(3000);
    phone.has("Seconds 1");
    // Nothing moves any more, so there is nothing to wake up for.
    assert_eq!(phone.app.next_wake(), None);
}

#[test]
fn target() {
    let mut phone = open!("Target");
    phone.has("Score 0");
    phone.tap(60., 176.);
    phone.has("Score 1");
    phone.tap(60., 176.);
    phone.has("Score 1");
    phone.tap(240., 336.);
    phone.has("Score 2");
}

#[test]
fn files() {
    let data = include_bytes!("apps/Files.apk");
    let mut phone = Phone::new(data, Store::default());
    phone.has("Empty");
    phone.press("Write");
    Phone::new(data, phone.app.store()).has("Read 42");
    Phone::new(data, Store::default()).has("Empty");
}

#[test]
fn countdown() {
    let mut phone = open!("Countdown");
    phone.rest(504);
    phone.has("Left 2000");
    phone.rest(496);
    phone.has("Left 1000");
    phone.rest(1000);
    phone.has("Finished");
    assert_eq!(phone.app.next_wake(), None)
}

#[test]
fn rows_scroll() {
    let mut phone = open!("Rows");
    phone.press("1");
    assert_eq!(phone.app.title(), "Row 1");
    phone.app.touch(Touch::Down, 50., 500.);
    for i in 1..=10 {
        phone.rest(8);
        phone.app.touch(Touch::Move, 50., 500. - 30. * i as f32);
    }
    phone.rest(8);
    phone.app.touch(Touch::Up, 50., 200.);
    phone.rest(3000);
    // The bar has the title, and the first row may be half below it.
    let (x, y, label) = phone.texts()[2];
    let row = format!("Row {label}");
    assert_ne!(row, "Row 1");
    phone.tap(x, y);
    assert_eq!(phone.app.title(), row);
}

#[test]
fn memory_is_used_again() {
    let mut phone = open!("Pressure");
    for _ in 0..100 {
        phone.press("Allocate");
    }
    phone.has("Round 100");
}

#[test]
fn threads_wait_for_each_other() {
    let mut phone = open!("Workers");
    // One of them sleeps for 100 ms and keeps the others out.
    phone.rest(88);
    assert_eq!(phone.app.title(), "Workers");
    phone.rest(400);
    phone.has("Received 42");
    assert_eq!(phone.app.title(), "Done 25042");
    assert_eq!(phone.app.next_wake(), None);
}

#[test]
fn a_picture_that_changes_is_a_new_one() {
    let mut phone = open!("Surface");
    phone.rest(8);
    let red = phone.picture();
    phone.rest(100);
    let blue = phone.picture();
    assert_ne!(red.identity, blue.identity);
    assert_eq!(&red.rgba[..4], &[255, 0, 0, 255]);
    assert_eq!(&blue.rgba[..4], &[0, 0, 255, 255]);
}
