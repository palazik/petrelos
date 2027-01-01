// SPDX-License-Identifier: GPL-3.0-or-later
//! Reads a page like the browser does and writes out what would be shown.
//!
//!   cargo run -p petrel-net --example read -- https://example.com

use std::error::Error;
use std::io::{Read, stdin};

use petrel_net::html::read;
use petrel_shell::{BlockKind, Run};

fn main() -> Result<(), Box<dyn Error>> {
    let address = std::env::args().nth(1).ok_or("an address is missing")?;
    let mut html = String::new();
    stdin().read_to_string(&mut html)?;
    let start = std::time::Instant::now();
    let page = read(&html, &address.parse()?).page;
    eprintln!("{} ms", start.elapsed().as_millis());
    println!(
        "TITLE {} (empty: {}, cut: {})",
        page.title, page.empty, page.cut
    );
    for (i, block) in page.blocks.iter().enumerate() {
        if i == page.front {
            println!("======== the rest of the page");
        }
        let show = |run: &Run| match run.link {
            Some(link) => format!(
                "[{}|{}]",
                run.text,
                page.links[link].chars().take(50).collect::<String>()
            ),
            None => run.text.clone(),
        };
        let text: String = block.runs.iter().map(show).collect();
        match &block.kind {
            BlockKind::Picture(picture) => println!("PICTURE {picture:?}"),
            kind => println!("{}{kind:?} {text}", "  ".repeat(block.depth.into())),
        }
    }
    Ok(())
}
