// SPDX-License-Identifier: GPL-3.0-or-later
//! Runs small Java programs, which `tests/apps/rebuild.sh` packs.
use petrel_dex::*;

struct Letters;

impl Measure for Letters {
    fn width(&self, text: &str, size: f32, _: bool) -> f32 {
        text.chars().count() as f32 * size * 0.5
    }
}

fn run(apk: &[u8]) -> Result<App, Error> {
    let screen = Screen {
        width: 360.,
        height: 640.,
        density: 2.,
        dark: false,
    };
    let apk = Apk::read(apk.to_vec())?;
    App::start(apk, screen, Store::default(), Box::new(Letters))
}

#[test]
fn java_says_what_a_real_jdk_says() {
    for (apk, text) in [
        (
            &include_bytes!("apps/Check.apk")[..],
            include_str!("apps/Check.txt"),
        ),
        (
            include_bytes!("apps/Library.apk"),
            include_str!("apps/Library.txt"),
        ),
        (include_bytes!("apps/Web.apk"), include_str!("apps/Web.txt")),
        (
            include_bytes!("apps/Scripts.apk"),
            include_str!("apps/Scripts.txt"),
        ),
        (
            include_bytes!("apps/Codes.apk"),
            include_str!("apps/Codes.txt"),
        ),
        (
            include_bytes!("apps/Times.apk"),
            include_str!("apps/Times.txt"),
        ),
        (
            include_bytes!("apps/Mirrors.apk"),
            include_str!("apps/Mirrors.txt"),
        ),
    ] {
        let said = run(apk).unwrap().problems().join("\n");
        for (ours, real) in said.lines().zip(text.lines()) {
            assert_eq!(ours, real);
        }
        assert_eq!(said, text);
    }
}

#[test]
fn shapes_are_drawn_and_files_are_kept() {
    let app = run(include_bytes!("apps/Shapes.apk")).unwrap();
    assert_eq!(
        app.problems(),
        ["ffff0000 ff0000ff ffffffff 20.0,10.0 50.0 4"]
    );
    // Two pixels are a point here.
    let [
        Draw::Rect { x, w, color, .. },
        Draw::Text { text, .. },
        Draw::Picture { picture, .. },
    ] = app.frame()
    else {
        panic!("{:?}", app.frame());
    };
    assert_eq!((*x, *w, *color), (5., 50., 0xff0000ff));
    assert_eq!((text.as_str(), picture.width), ("Hello", 40));
}
