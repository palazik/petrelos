// SPDX-License-Identifier: GPL-3.0-or-later
//! What somebody means with what they typed, and how addresses are shown. The part that fetches them
//! reads them properly; here it is enough to take them apart.

use std::fmt::Write;

use crate::wifi::plain;

/// Shows results without scripts, and does not remember who searched.
const ENGINE: &str = "https://html.duckduckgo.com/html/?q=";

#[derive(Debug, PartialEq)]
pub struct Target {
    pub url: String,
    /// Encryption was not asked for. If it does not work, somebody may want to go on without it.
    pub guess: bool,
}

/// An address, or a search for what was typed.
pub fn target(text: &str) -> Option<Target> {
    let text = text.trim();
    if text.is_empty() {
        return None;
    }
    let small = text.to_ascii_lowercase();
    let (url, guess) = if small.starts_with("http://") || small.starts_with("https://") {
        (text.to_owned(), false)
    } else if is_address(text) {
        (format!("https://{text}"), true)
    } else {
        (format!("{ENGINE}{}", escape(text)), false)
    };
    Some(Target { url, guess })
}

/// "example.com/page", "192.168.1.1" or "localhost:80", but not "what is 1.5" or "e.g."
fn is_address(text: &str) -> bool {
    if text.contains(char::is_whitespace) {
        return false;
    }
    let name = text.split(['/', '?', '#']).next().unwrap_or_default();
    let (name, port) = name.split_once(':').unwrap_or((name, "80"));
    if port.parse::<u16>().is_err() {
        return false;
    }
    if name == "localhost" || name.parse::<std::net::Ipv4Addr>().is_ok() {
        return true;
    }
    let mut parts = name.split('.');
    let good = |part: &str| {
        !part.is_empty()
            && part
                .chars()
                .all(|c| c.is_alphanumeric() || matches!(c, '-' | '_'))
    };
    let last = name.rsplit('.').next().unwrap_or_default();
    parts.clone().count() > 1
        && parts.all(good)
        && last.chars().count() >= 2
        && last.chars().any(char::is_alphabetic)
}

fn escape(text: &str) -> String {
    let mut out = String::new();
    for byte in text.bytes() {
        match byte {
            b'a'..=b'z' | b'A'..=b'Z' | b'0'..=b'9' | b'-' | b'_' | b'.' | b'~' => {
                out.push(byte.into())
            }
            b' ' => out.push('+'),
            _ => drop(write!(out, "%{byte:02X}")),
        }
    }
    out
}

/// The name of the server, as it is shown.
pub fn host(url: &str) -> String {
    let rest = url.split_once("://").map_or(url, |(_, rest)| rest);
    let name = rest.split(['/', '?', '#']).next().unwrap_or_default();
    // What is in front of a "@" only pretends to be a server.
    let name = name.rsplit('@').next().unwrap_or_default();
    plain(name.strip_prefix("www.").unwrap_or(name))
}

/// Others on the way can read and change what comes from there.
pub fn is_open(url: &str) -> bool {
    url.get(..5)
        .is_some_and(|start| start.eq_ignore_ascii_case("http:"))
}

/// The address of a page, and the name of a place on it.
pub fn split(url: &str) -> (&str, &str) {
    url.split_once('#').unwrap_or((url, ""))
}

/// How a file may be called that is at this address.
pub fn last_name(url: &str) -> String {
    let path = url.split(['?', '#']).next().unwrap_or_default();
    let path = path.split_once("://").map_or(path, |(_, path)| path);
    let last = path
        .split('/')
        .skip(1)
        .filter(|part| !part.is_empty())
        .last();
    last.map_or_else(|| host(url), plain)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn addresses_and_searches() {
        for address in [
            "example.com",
            "a-b.example.com/x y".trim_end_matches(" y"),
            "192.168.1.1",
            "localhost:8080/a",
            "ērglis.lv",
            "example.com?a=b",
        ] {
            let wanted = Target {
                url: format!("https://{address}"),
                guess: true,
            };
            assert_eq!(target(address), Some(wanted));
        }
        for search in [
            "petrel",
            "what is 1.5",
            "1.5",
            "e.g.",
            "a..b",
            "file:///etc/passwd",
            "javascript:alert(1)",
            "a.b:c",
        ] {
            let target = target(search).unwrap();
            assert!(target.url.starts_with(ENGINE) && !target.guess, "{search}");
        }
        assert_eq!(target(" \n"), None);
        assert_eq!(
            target("C++ & é").unwrap().url,
            format!("{ENGINE}C%2B%2B+%26+%C3%A9")
        );
        assert_eq!(target("HTTP://A.com").unwrap().url, "HTTP://A.com");
    }

    #[test]
    fn parts_of_an_address() {
        assert_eq!(
            host("https://www.example.com:8080/a@b?c"),
            "example.com:8080"
        );
        assert_eq!(host("https://bank.com@evil.com/"), "evil.com");
        assert!(is_open("HTTP://a") && !is_open("https://a") && !is_open("é"));
        assert_eq!(split("a#b#c"), ("a", "b#c"));
        assert_eq!(last_name("https://a.com/b/c.apk?d/e"), "c.apk");
        assert_eq!(last_name("https://a.com/"), "a.com");
    }
}
