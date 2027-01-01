// SPDX-License-Identifier: GPL-3.0-or-later
//! Fetches something and writes it out, to try the client against a real server.
//!
//!   cargo run -p petrel-net --example get -- https://example.com

use std::error::Error;
use std::io::{Write, stdout};
use std::sync::Arc;
use std::sync::atomic::AtomicBool;
use std::time::Duration;

use petrel_net::http::{Client, Rules, Stop};

fn main() -> Result<(), Box<dyn Error>> {
    let address = std::env::args().nth(1).ok_or("an address is missing")?;
    let client = Client::new(Arc::new(AtomicBool::new(true)))?;
    let rules = Rules {
        accept: "text/html,*/*;q=0.5",
        packed: true,
        time: Some(Duration::from_secs(60)),
        local: true,
        secure: false,
    };
    let mut answer = client.get(&address.parse()?, rules, &Stop::default())?;
    eprintln!("{} {} {:?}", answer.url, answer.kind, answer.length);
    let (bytes, more) = answer.body.read_all(4_000_000)?;
    eprintln!(
        "{} bytes, more: {more}, cut: {}",
        bytes.len(),
        answer.body.is_cut()
    );
    Ok(stdout().write_all(&bytes)?)
}
