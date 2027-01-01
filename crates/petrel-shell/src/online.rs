// SPDX-License-Identifier: GPL-3.0-or-later
//! The apps that use the internet, with fingers and a made-up internet.

use std::sync::Arc;

use crate::apps::{FILES, WEATHER, WEB, weather, web};
use crate::files::Asker;
use crate::tests::Phone;
use crate::{
    Found, HEIGHT, Key, Link, NetAnswer, NetCommand, Offer, Phase, Spot, WIDTH, WebPage, Wifi,
};

const PLUS: (f32, f32) = (WIDTH - 62.0, 785.0);

impl Phone {
    /// Draws until nothing moves, and returns what was asked for.
    fn asks(&mut self) -> Vec<(Asker, NetCommand)> {
        self.rest();
        self.shell.net_commands()
    }

    fn tell(&mut self, asker: Asker, answer: NetAnswer) {
        assert!(self.shell.set_net(vec![(asker, answer)]));
        self.rest();
    }

    fn spell(&mut self, text: &str) {
        for letter in text.chars() {
            self.shell.write(Key::Char(letter));
            self.frames(2);
        }
    }

    fn says(&self, app: usize) -> String {
        self.shell.stage.text(app)
    }
}

fn spot(name: &str) -> Spot {
    Spot {
        name: name.to_owned(),
        region: "Example Land".to_owned(),
        latitude: 1.0,
        longitude: 2.0,
    }
}

fn joined(joined: bool) -> Wifi {
    Wifi {
        present: true,
        on: true,
        link: if joined {
            Link::Joined {
                name: "Example".to_owned(),
                bars: 3,
                address: String::new(),
            }
        } else {
            Link::None
        },
        ..Wifi::default()
    }
}

/// The weather app with one place, and the question for its weather.
fn with_a_place() -> (Phone, Asker) {
    let mut phone = Phone::new("home");
    phone.shell.set_net(Vec::new());
    phone.shell.stage.launch(WEATHER);
    assert_eq!(phone.asks(), [], "nothing is asked before there is a place");
    phone.tap(PLUS);
    phone.rest();
    phone.spell("Ex");
    let asked = phone.asks();
    let [(asker, NetCommand::Places(name))] = asked.as_slice() else {
        panic!("{asked:?}");
    };
    assert_eq!(name, "Ex");
    phone.tell(
        *asker,
        NetAnswer::Places(Ok(vec![spot("Example"), spot("Other")])),
    );
    phone.tap((200.0, 248.0));
    let asked = phone.asks();
    let [(asker, NetCommand::Weather(1.0, 2.0))] = asked.as_slice() else {
        panic!("{asked:?}");
    };
    assert_eq!(phone.says(WEATHER), "Example…");
    (phone, *asker)
}

#[test]
fn a_place_is_found_and_gets_its_weather() {
    let (mut phone, asker) = with_a_place();
    let report = Arc::new(weather::example(61, 5.0, 2));
    phone.tell(asker, NetAnswer::Weather(Ok(Arc::clone(&report))));
    assert_eq!(phone.says(WEATHER), "Example 5");
    assert_eq!(phone.asks(), [], "it is fresh");
    // Its page, with a finger on the hours, and the way back.
    phone.tap((200.0, 200.0));
    phone.rest();
    phone.swipe((100.0, 560.0), (300.0, 560.0), 0.3);
    phone.rest();
    phone.now += 1500.0;
    let asked = phone.asks();
    assert!(
        matches!(asked.as_slice(), [(_, NetCommand::Weather(..))]),
        "it is old: {asked:?}"
    );
    // It can be pulled away, and then its weather is not wanted any more.
    phone.swipe((5.0, 500.0), (350.0, 500.0), 0.1);
    phone.rest();
    phone.swipe((350.0, 200.0), (40.0, 200.0), 0.2);
    assert_eq!(
        phone.asks(),
        [(
            Asker {
                app: 0,
                number: asked[0].0.number
            },
            NetCommand::Cancel(asked[0].0.number)
        )]
    );
    assert_eq!(phone.says(WEATHER), "");
}

#[test]
fn the_home_screen_shows_the_first_place() {
    let mut phone = Phone::new("home");
    phone.shell.set_net(Vec::new());
    phone.rest();
    assert!(
        phone.shell.net_commands().is_empty(),
        "nobody chose a place"
    );
    let kept = "place\t1\t2\tExample\tLand\n".to_owned();
    let mut texts = vec![String::new(); crate::apps::APPS.len()];
    texts[WEATHER] = kept;
    phone.shell.stage.restore(&[], &texts);
    phone.rest();
    let asked = phone.shell.net_commands();
    let [(asker, NetCommand::Weather(..))] = asked[..] else {
        panic!("{asked:?}");
    };
    let report = Arc::new(weather::example(61, -3.0, 2));
    phone
        .shell
        .set_net(vec![(asker, NetAnswer::Weather(Ok(report)))]);
    phone.rest();
    let sky = phone.shell.system.sky.clone().unwrap();
    assert_eq!((sky.heat.as_str(), sky.sky), ("−3°", 61));
    phone.rest();
    assert!(phone.shell.net_commands().is_empty(), "it is fresh");
    // It leads to the place, behind the date.
    phone.tap((185.0, 160.0));
    phone.rest();
    assert_eq!(phone.showing(), "Weather");
}

#[test]
fn what_fails_is_said_and_tried_again() {
    let (mut phone, asker) = with_a_place();
    phone.tell(
        asker,
        NetAnswer::Weather(Err("The server sleeps.".to_owned())),
    );
    assert_eq!(phone.says(WEATHER), "Example: The server sleeps.");
    assert_eq!(phone.asks(), [], "not at once");
    phone.now += 60.0;
    assert_eq!(phone.asks().len(), 1);
}

#[test]
fn without_a_connection_nothing_is_asked_until_there_is_one() {
    let (mut phone, asker) = with_a_place();
    phone.shell.set_wifi(joined(false));
    phone.tell(asker, NetAnswer::Weather(Err("No way.".to_owned())));
    phone.now += 600.0;
    assert_eq!(phone.asks(), []);
    phone.shell.set_wifi(joined(true));
    assert_eq!(phone.asks().len(), 1);
}

#[test]
fn only_the_last_search_counts() {
    let mut phone = Phone::new("home");
    phone.shell.set_net(Vec::new());
    phone.shell.stage.launch(WEATHER);
    phone.rest();
    phone.tap(PLUS);
    phone.rest();
    phone.spell("Ab");
    let first = phone.asks()[0].0;
    phone.spell("c");
    let asked = phone.asks();
    assert_eq!(asked[0].1, NetCommand::Cancel(first.number));
    assert_eq!(asked[1].1, NetCommand::Places("Abc".to_owned()));
    // One that was on its way already changes nothing.
    phone
        .shell
        .set_net(vec![(first, NetAnswer::Places(Ok(vec![spot("Wrong")])))]);
    phone.rest();
    phone.tap((200.0, 248.0));
    assert!(phone.asks().is_empty());
    assert_eq!(phone.says(WEATHER), "");
}

/// The way to other pages, at the bottom.
fn foot(i: usize) -> (f32, f32) {
    (WIDTH / 2.0 - 85.0 + i as f32 * 57.0, HEIGHT - 66.0)
}

/// Opens an address in the web app. Returns the question for it.
fn with_an_address(text: &str) -> (Phone, Asker, String) {
    let mut phone = Phone::new("home");
    phone.shell.set_net(Vec::new());
    phone.shell.stage.launch(WEB);
    assert_eq!(phone.asks(), []);
    phone.tap((200.0, 175.0));
    phone.rest();
    phone.spell(text);
    phone.shell.write(Key::Enter);
    let asked = phone.asks();
    let [(asker, NetCommand::Page(url))] = asked.as_slice() else {
        panic!("{asked:?}");
    };
    (phone, *asker, url.clone())
}

fn a_page(change: impl FnOnce(&mut WebPage)) -> NetAnswer {
    let mut page = web::example();
    change(&mut page);
    NetAnswer::Page(Ok(Found::Page(page.into())))
}

fn page_of(asked: &[(Asker, NetCommand)]) -> (Asker, &str) {
    let page = |(asker, command): &(Asker, NetCommand)| match command {
        NetCommand::Page(url) => Some((*asker, url.clone())),
        _ => None,
    };
    let found = asked.iter().position(|one| page(one).is_some());
    match &asked[found.unwrap_or_else(|| panic!("no page in {asked:?}"))] {
        (asker, NetCommand::Page(url)) => (*asker, url),
        _ => unreachable!(),
    }
}

#[test]
fn a_page_is_read_and_its_links_lead_on_and_back() {
    let (mut phone, asker, url) = with_an_address("example.com");
    assert_eq!(url, "https://example.com");
    phone.tell(asker, a_page(|_| {}));
    let birds = "https://www.example.com/birds (Birds of the open sea)";
    assert_eq!(phone.says(WEB), birds);
    // Its picture is asked for, and nothing else.
    let asked = phone.asks();
    assert!(
        matches!(asked.as_slice(), [(_, NetCommand::Picture(url, false))] if url.ends_with("petrel.jpg")),
        "{asked:?}"
    );
    phone.tell(asked[0].0, NetAnswer::Picture(Err("No.".to_owned())));
    // "breed" is the first word of the second line.
    phone.tap((40.0, 210.0));
    let asked = phone.asks();
    let (asker, url) = page_of(&asked);
    assert_eq!(url, "https://www.example.com/breed");
    phone.tell(
        asker,
        a_page(|page| (page.url, page.title) = (url.to_owned(), "Two".to_owned())),
    );
    assert_eq!(phone.says(WEB), "https://www.example.com/breed (Two)");
    // Back with the arrow and with a finger from the edge, and forward again.
    phone.tap(foot(0));
    phone.rest();
    assert_eq!(phone.says(WEB), birds);
    phone.tap(foot(1));
    phone.rest();
    assert_eq!(phone.says(WEB), "https://www.example.com/breed (Two)");
    phone.swipe((5.0, 500.0), (350.0, 500.0), 0.1);
    phone.rest();
    assert_eq!(phone.says(WEB), birds);
    phone.swipe((5.0, 500.0), (350.0, 500.0), 0.1);
    phone.rest();
    assert_eq!(phone.says(WEB), "start");
    assert!(
        phone
            .asks()
            .iter()
            .all(|(_, command)| matches!(command, NetCommand::Picture(..)))
    );
}

#[test]
fn what_is_held_is_saved_with_progress_and_shown_in_files() {
    let (mut phone, asker, _) = with_an_address("example.com");
    phone.tell(asker, a_page(|_| {}));
    phone.shell.touch(0, Phase::Down, 40.0, 210.0, phone.now);
    phone.frames(70);
    phone.shell.touch(0, Phase::Up, 40.0, 210.0, phone.now);
    phone.asks();
    assert_eq!(phone.says(WEB), "file breed");
    phone.tap((200.0, 317.0));
    let asked = phone.asks();
    let [(asker, NetCommand::Save(url))] = asked.as_slice() else {
        panic!("{asked:?}");
    };
    assert_eq!(url, "https://www.example.com/breed");
    phone.tell(*asker, NetAnswer::Saving(70, Some(100)));
    assert_eq!(phone.says(WEB), "file breed, breed 70");
    // It goes on while somebody reads something else.
    phone.tap(foot(3));
    phone.rest();
    assert_eq!(phone.says(WEB), "start, breed 70");
    phone.tell(
        *asker,
        NetAnswer::Saved(Ok("/home/Downloads/breed.png".into())),
    );
    assert_eq!(phone.says(WEB), "start, /home/Downloads/breed.png");
    phone.tap((150.0, 265.0));
    phone.rest();
    assert_eq!(phone.shell.stage.showing(), crate::apps::APPS[FILES].name);
}

#[test]
fn a_download_can_be_stopped_and_fail() {
    let (mut phone, asker, _) = with_an_address("example.com/a.apk");
    let offer = Offer {
        url: "https://example.com/a.apk".to_owned(),
        name: "a.apk".to_owned(),
        size: Some(100),
    };
    phone.tell(asker, NetAnswer::Page(Ok(Found::File(offer))));
    phone.tap((200.0, 317.0));
    let first = phone.asks()[0].0;
    phone.tap((WIDTH - 54.0, 308.0));
    assert!(
        matches!(phone.asks().as_slice(), [(_, NetCommand::Cancel(number))] if *number == first.number)
    );
    assert_eq!(phone.says(WEB), "file a.apk");
    phone.tap((200.0, 317.0));
    let second = phone.asks()[0].0;
    // What was on its way for the first one means nothing.
    phone
        .shell
        .set_net(vec![(first, NetAnswer::Saving(9, None))]);
    phone.tell(
        second,
        NetAnswer::Saved(Err("There is no space left.".to_owned())),
    );
    assert_eq!(
        phone.says(WEB),
        "file a.apk, a.apk: There is no space left."
    );
}

#[test]
fn a_notice_tells_of_a_download_that_nobody_looks_at() {
    let (mut phone, asker, _) = with_an_address("example.com");
    phone.shell.set_net(vec![(
        asker,
        NetAnswer::Saved(Ok("/home/Downloads/a.png".into())),
    )]);
    assert_eq!(phone.shell.notices.titles().len(), 0);
    phone.shell.stage.launch(WEATHER);
    phone.rest();
    phone.shell.set_net(vec![(
        asker,
        NetAnswer::Saved(Ok("/home/Downloads/a.png".into())),
    )]);
    assert_eq!(phone.shell.notices.titles().len(), 1);
}

#[test]
fn a_page_without_encryption_is_only_opened_if_somebody_wants_it() {
    let (mut phone, asker, _) = with_an_address("example.com");
    phone.tell(asker, NetAnswer::Page(Err("No.".to_owned())));
    assert_eq!(phone.says(WEB), "https://example.com: No.");
    phone.tap((200.0, 300.0));
    let asked = phone.asks();
    assert_eq!(page_of(&asked).1, "http://example.com");
}

#[test]
fn a_very_long_page_is_laid_out_and_keeps_its_place() {
    let (mut phone, asker, _) = with_an_address("example.com");
    let long = |page: &mut WebPage| {
        let block = page.blocks[1].clone();
        page.blocks.extend(std::iter::repeat_n(block, 1500));
        page.front = page.blocks.len();
    };
    phone.tell(asker, a_page(long));
    for _ in 0..4 {
        phone.swipe((200.0, 700.0), (200.0, 200.0), 0.1);
    }
    phone.rest();
    let before = phone.shell.memory.scrolled();
    assert!(before > 1000.0, "{before}");
    // Loading it again leads back to where it was.
    phone.tap((WIDTH - 39.0, 72.0));
    let asked = phone.asks();
    phone.tell(page_of(&asked).0, a_page(long));
    let after = phone.shell.memory.scrolled();
    assert!((before - after).abs() < 2.0, "{before} and {after}");
}

#[test]
fn a_list_closes_its_gap_without_a_jump() {
    // Right below the top of the first page that was visited.
    let first = (150.0, 519.0);
    let opened = |wait: bool| {
        let mut phone = Phone::new("web");
        phone.shell.set_net(Vec::new());
        phone.rest();
        phone.tap((WIDTH - 46.0, 384.0)); // a bookmark goes away
        if wait {
            phone.rest();
        }
        phone.tap(first);
        let asked = phone.asks();
        page_of(&asked).1.to_owned()
    };
    assert_eq!(opened(false), "https://example.com/", "it is still there");
    assert_eq!(opened(true), "https://www.example.com/birds", "it moved up");
}
