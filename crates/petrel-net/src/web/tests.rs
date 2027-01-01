// SPDX-License-Identifier: GPL-3.0-or-later

use std::cell::RefCell;
use std::fs;

use petrel_shell::WebPage;

use super::*;
use crate::http::tests::{client, serve};

fn answer(head: &str, body: &[u8]) -> Vec<u8> {
    let head = format!(
        "HTTP/1.1 200 OK\r\nContent-Length: {}\r\n{head}\r\n",
        body.len()
    );
    [head.as_bytes(), body].concat()
}

fn found(answers: Vec<Vec<u8>>) -> Result<Found> {
    let (url, _) = serve(answers);
    page(&client(), url.as_str(), &Stop::default())
}

fn read(head: &str, body: &[u8]) -> WebPage {
    match found(vec![answer(head, body)]) {
        Ok(Found::Page(page)) => *page,
        other => panic!("{head}: {other:?}"),
    }
}

fn first_text(page: &WebPage) -> &str {
    &page.blocks[0].runs[0].text
}

#[test]
fn letters_of_all_kinds() {
    let html = "Content-Type: text/html\r\n";
    let told = "Content-Type: text/html; charset=windows-1257\r\n";
    assert_eq!(first_text(&read(html, "ā€".as_bytes())), "ā€");
    assert_eq!(first_text(&read(html, b"\xE9\x80")), "é€");
    assert_eq!(first_text(&read(told, b"\xE2")), "ā");
    let own = b"<meta charset='iso-8859-2'>\xB1";
    assert_eq!(first_text(&read(html, own)), "ą");
    assert_eq!(first_text(&read(told, own)), "±");
    // It cannot have been that, or nobody could have read it.
    let wrong = "<meta charset=utf-16>é".as_bytes();
    assert_eq!(first_text(&read(html, wrong)), "é");
    assert!(read(html, b"x").local);
}

#[test]
fn pages_texts_and_files() {
    assert_eq!(first_text(&read("", b" <p>a")), "a");
    assert_eq!(first_text(&read("", b"a <p>")), "a <p>");
    assert_eq!(
        first_text(&read("Content-Type: application/json\r\n", b"{}")),
        "{}"
    );
    let file = |head: &str, body: &[u8]| match found(vec![answer(head, body)]) {
        Ok(Found::File(offer)) => (offer.name, offer.size),
        other => panic!("{head}: {other:?}"),
    };
    let name = |name: &str| (name.to_owned(), Some(2));
    assert_eq!(
        file("Content-Type: application/pdf\r\n", b"ab"),
        name("first.pdf")
    );
    assert_eq!(file("", b"a\0"), name("first"));
    let attached =
        "Content-Type: text/html\r\nContent-Disposition: attachment; filename=\"../a b.apk\"\r\n";
    assert_eq!(file(attached, b"ab"), name("-a b.apk"));
}

#[test]
fn a_page_leads_to_the_next_but_not_forever() {
    let html = "Content-Type: text/html\r\n";
    let (next, _) = serve(vec![answer(html, b"there")]);
    let turn = format!("<meta http-equiv=refresh content='0;url={next}'>x");
    assert_eq!(first_text(&read(html, turn.as_bytes())), "there");
}

#[test]
fn names_are_only_names() {
    assert_eq!(clean(" ../../etc/passwd "), "-..-etc-passwd");
    assert_eq!(clean(".hidden"), "hidden");
    assert_eq!(clean("a\u{202E}gpj.apk\0"), "agpj.apk-");
    assert_eq!(clean("..."), "");
    let long = clean(&format!("{}.tar", "é".repeat(300)));
    assert!(long.len() <= 201 && long.ends_with("é.tar"));
}

struct Root(PathBuf);

impl Root {
    fn new(name: &str) -> Self {
        let path = std::env::temp_dir().join(format!("petrel-net-{}-{name}", std::process::id()));
        fs::create_dir(&path).unwrap();
        Self(path)
    }

    fn names(&self) -> Vec<String> {
        let names = fs::read_dir(self.0.join("home/Downloads")).unwrap();
        names
            .map(|entry| entry.unwrap().file_name().into_string().unwrap())
            .collect()
    }
}

impl Drop for Root {
    fn drop(&mut self) {
        let _ = fs::remove_dir_all(&self.0);
    }
}

#[test]
fn a_file_is_saved_whole_or_not_at_all() {
    let root = Root::new("save");
    let save = |answer: Vec<u8>, stop: &Stop| {
        let (url, _) = serve(vec![answer]);
        let told = RefCell::new(Vec::new());
        let tell = |done, all| told.borrow_mut().push((done, all));
        let saved = save(&client(), &root.0, url.as_str(), stop, tell);
        (saved, told.into_inner())
    };
    let bytes = vec![7; 300_000];
    let (saved, told) = save(
        answer("Content-Type: image/png\r\n", &bytes),
        &Stop::default(),
    );
    assert_eq!(saved.unwrap(), Path::new("/home/Downloads/first.png"));
    assert_eq!(told[0], (0, Some(300_000)));
    assert_eq!(
        fs::read(root.0.join("home/Downloads/first.png")).unwrap(),
        bytes
    );

    let half = b"HTTP/1.1 200 OK\r\nContent-Length: 9\r\n\r\nhalf".to_vec();
    assert_eq!(save(half, &Stop::default()).0, Err(Trouble::Lost));
    let huge = b"HTTP/1.1 200 OK\r\nContent-Length: 99999999999999\r\n\r\nx".to_vec();
    let Err(Trouble::Said(why)) = save(huge, &Stop::default()).0 else {
        panic!("there is no room for it");
    };
    assert!(why.contains("first"), "{why}");
    let stop = Stop::default();
    stop.stop();
    assert_eq!(save(answer("", b"x"), &stop).0, Err(Trouble::Stopped));
    assert_eq!(root.names(), ["first.png"]);
}

#[test]
fn a_picture_comes_small_and_only_from_outside() {
    let file = include_bytes!("../../../petrel-files/src/two-colours.jpg");
    let (url, _) = serve(vec![answer("Content-Type: image/jpeg\r\n", file)]);
    let picture = |local| super::picture(&client(), url.as_str(), local, &Stop::default());
    assert_eq!(picture(false).err(), Some(Trouble::Local));
    let picture = picture(true).unwrap();
    assert_eq!((picture.size, picture.stamp.size()), ((16, 8), (16, 8)));
}
