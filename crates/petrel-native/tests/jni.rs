// SPDX-License-Identifier: GPL-3.0-or-later
//! Runs a library that Android's own compiler has made. `tests/app/rebuild.sh` packs it.
use petrel_dex::{Apk, App, Clock, Measure, Screen, Store};

struct Letters;

impl Measure for Letters {
    fn width(&self, text: &str, size: f32, _: bool) -> f32 {
        text.chars().count() as f32 * size * 0.5
    }
}

#[test]
fn a_library_says_the_same_as_on_a_real_jdk() {
    let apk = Apk::read(include_bytes!("app/Native.apk").to_vec()).expect("it is an app");
    let files = apk
        .libraries(petrel_native::FOLDER)
        .expect("they are whole");
    let native = petrel_native::load(files);
    assert_eq!(native.missing(), []);
    let screen = Screen {
        width: 360.,
        height: 640.,
        density: 2.,
        dark: false,
    };
    let (store, letters) = (Store::default(), Box::new(Letters));
    let bridge = Some(Box::new(native) as _);
    let app = App::start_with(
        apk,
        screen,
        store,
        letters,
        Clock::default(),
        false,
        None,
        bridge,
    );
    let mut app = app.unwrap();
    let start = std::time::Instant::now();
    while app.problems().is_empty() && start.elapsed().as_secs() < 20 {
        std::thread::sleep(std::time::Duration::from_millis(1));
        app.tick(start.elapsed().as_millis() as u64);
    }
    let said = app.problems().join("\n");
    let text = include_str!("app/Native.txt");
    for (ours, real) in said.lines().zip(text.lines()) {
        assert_eq!(ours, real);
    }
    assert_eq!(said, text);
}
