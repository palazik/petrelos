// SPDX-License-Identifier: GPL-3.0-or-later
//! Made-up pages, for pictures and tests.

use super::{Entry, Load, Loading, Page, State, View, Web};
use crate::reading::{Block, BlockKind, Offer, Picture, Run, WebPage};

fn run(text: &str) -> Run {
    Run {
        text: text.to_owned(),
        ..Run::default()
    }
}

fn link(text: &str, to: usize) -> Run {
    Run {
        link: Some(to),
        ..run(text)
    }
}

fn block(kind: BlockKind, runs: Vec<Run>) -> Block {
    Block {
        kind,
        runs,
        depth: 0,
        quote: false,
    }
}

pub(crate) fn example() -> WebPage {
    let bold = |text| Run {
        bold: true,
        ..run(text)
    };
    let code = |text| Run {
        code: true,
        ..run(text)
    };
    let item = |sign: &str, text, depth| Block {
        depth,
        ..block(BlockKind::Item(sign.to_owned()), vec![run(text)])
    };
    let picture = Picture {
        url: "https://example.com/petrel.jpg".to_owned(),
        words: "A petrel above the waves".to_owned(),
        size: Some((640.0, 300.0)),
        link: None,
    };
    let blocks = vec![
        block(BlockKind::Heading(1), vec![run("Birds of the open sea")]),
        block(
            BlockKind::Paragraph,
            vec![
                bold("Petrels"),
                run(" live far from land and come back only to "),
                link("breed", 0),
                run(". This example has all the kinds of text that a page can have, and a "),
                link("link that is long enough to go on in the next line", 1),
                run("."),
            ],
        ),
        block(BlockKind::Picture(picture), Vec::new()),
        block(BlockKind::Caption, vec![run("The words below a picture")]),
        block(BlockKind::Heading(2), vec![run("What they need")]),
        item("", "Wind, because they glide", 1),
        item(
            "",
            "Small fish, and a longer entry that does not fit on one line",
            1,
        ),
        item("1.", "A list within a list", 2),
        item("2.", "Its second entry", 2),
        Block {
            quote: true,
            ..block(
                BlockKind::Paragraph,
                vec![run(
                    "Somebody else said this, and it stands a little to the side.",
                )],
            )
        },
        block(
            BlockKind::Paragraph,
            vec![
                run("The command "),
                code("cargo run"),
                run(" stands in a line."),
            ],
        ),
        block(
            BlockKind::Code,
            vec![run("fn main() {\n    println!(\"Hello\");\n}")],
        ),
        block(BlockKind::Rule, Vec::new()),
        block(BlockKind::Heading(3), vec![run("The end")]),
        block(BlockKind::Paragraph, vec![link("To the top", 2)]),
        block(BlockKind::Paragraph, vec![link("Menu", 0)]),
    ];
    WebPage {
        url: "https://www.example.com/birds".to_owned(),
        title: "Birds of the open sea".to_owned(),
        front: blocks.len() - 1,
        blocks,
        links: ["breed", "long", "birds#top"]
            .map(|to| format!("https://www.example.com/{to}"))
            .to_vec(),
        anchors: vec![("top".to_owned(), 0), ("end".to_owned(), 13)],
        ..WebPage::default()
    }
}

pub(super) fn pose(web: &mut Web, name: &str) {
    *web = Web::new();
    let entry = |title: &str, url: &str| Entry {
        title: title.to_owned(),
        url: url.to_owned(),
    };
    web.marks = vec![
        entry("Birds of the open sea", "https://www.example.com/birds"),
        entry(
            "An example with a title that is much too long for one line",
            "https://example.org/long",
        ),
    ];
    web.past = vec![
        entry("Example Domain", "https://example.com/"),
        entry("Birds of the open sea", "https://www.example.com/birds"),
    ];
    let offer = Offer {
        url: "https://example.com/Example.apk".to_owned(),
        name: "Example.apk".to_owned(),
        size: Some(7_400_000),
    };
    let load = |state| Load {
        key: 900,
        name: offer.name.clone(),
        url: offer.url.clone(),
        state,
    };
    let going = Loading::Going {
        number: 0,
        done: 2_900_000,
        all: Some(7_400_000),
    };
    let (url, state) = match name {
        "web-new" => {
            *web = Web::new();
            return;
        }
        "web" => {
            web.loads.push(load(going));
            return;
        }
        "web-failed" => (
            "https://example.com/",
            State::Failed("The server does not answer.".to_owned()),
        ),
        "web-file" => (
            "https://example.com/Example.apk",
            State::File(offer.clone()),
        ),
        "web-saving" => {
            web.loads.push(load(going));
            (
                "https://example.com/Example.apk",
                State::File(offer.clone()),
            )
        }
        "web-saved" => {
            web.loads.push(load(Loading::Saved(
                "/home/Downloads/Example.apk".to_owned(),
            )));
            (
                "https://example.com/Example.apk",
                State::File(offer.clone()),
            )
        }
        "web-loading" => ("https://www.example.com/birds", State::Nothing),
        _ => {
            web.posed = Some(WebPage {
                empty: name == "web-empty",
                ..example()
            });
            ("https://www.example.com/birds", State::Nothing)
        }
    };
    let key = 1;
    web.made = key;
    web.views.push(View {
        key,
        url: url.to_owned(),
        guess: name == "web-failed",
        asked: None,
        state,
        offset: 0.0,
        seen: None,
        come: petrel_motion::Spring::new(1.0, 0.32, 1.0),
    });
    web.pages.jump(&[Page::Start, Page::View(key)]);
}
