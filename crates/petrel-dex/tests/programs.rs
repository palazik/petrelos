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

/// What a program says, and some of them wait for their threads first.
fn said(apk: &[u8]) -> String {
    let mut app = run(apk).unwrap();
    let start = std::time::Instant::now();
    while app.problems().is_empty() && start.elapsed().as_secs() < 60 {
        std::thread::sleep(std::time::Duration::from_millis(1));
        app.tick(start.elapsed().as_millis() as u64);
    }
    app.problems().join("\n")
}

macro_rules! programs {
    ($($test:ident $name:literal)*) => {
        $(#[test]
        fn $test() {
            let said = said(include_bytes!(concat!("apps/", $name, ".apk")));
            let text = include_str!(concat!("apps/", $name, ".txt"));
            for (ours, real) in said.lines().zip(text.lines()) {
                assert_eq!(ours, real);
            }
            assert_eq!(said, text);
        })*
    };
}

// Each of them says what it says on a real JDK.
programs! {
    check_is_as_in_java "Check"
    library_is_as_in_java "Library"
    web_is_as_in_java "Web"
    scripts_is_as_in_java "Scripts"
    codes_is_as_in_java "Codes"
    times_is_as_in_java "Times"
    mirrors_is_as_in_java "Mirrors"
    gather_is_as_in_java "Gather"
    together_is_as_in_java "Together"
    words_is_as_in_java "Words"
    bytes_is_as_in_java "Bytes"
    papers_is_as_in_java "Papers"
    turns_is_as_in_java "Turns"
    finds_is_as_in_java "Finds"
    places_is_as_in_java "Places"
    money_is_as_in_java "Money"
    heaps_is_as_in_java "Heaps"
    links_is_as_in_java "Links"
    doors_is_as_in_java "Doors"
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

#[test]
fn documents_and_photos_are_written() {
    assert_eq!(
        said(include_bytes!("apps/Exports.apk")),
        "pdf true true true true\nphoto 6 Somebody else null 8\nphoto 6 Somebody else null 8\n\
         note On its way 100\nplace null 12:30\nradio null 0"
    );
}

#[test]
fn layers_and_tapes_look_like_what_was_drawn() {
    assert_eq!(
        said(include_bytes!("apps/Layers.apk")),
        "picture true\nnode true\nnested true\nmoved later 0 ff2060c0\nfaint 802060c0\nwide ff2060c0 ff30a040\n\
         ring ffffe0a0 ff8020a0 ffffe0a0\nblurred true\nitself 0\nasks Rect(0, 0 - 10, 10) 2 true"
    );
}
