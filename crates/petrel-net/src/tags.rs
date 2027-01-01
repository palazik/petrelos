// SPDX-License-Identifier: GPL-3.0-or-later
//! Cuts HTML into texts and tags. It goes once through the page from start to end, takes anything
//! that comes, and never looks back, so a page cannot make it slow.

use std::borrow::Cow;

use crate::signs::{LONGEST, named};

#[derive(Debug, PartialEq)]
pub enum Token<'a> {
    Text(Cow<'a, str>),
    Open(Tag),
    /// The name of an element that ends.
    Close(String),
}

#[derive(Debug, Default, PartialEq)]
pub struct Tag {
    /// In small letters.
    pub name: String,
    values: Vec<(String, String)>,
}

/// More in one tag is left out. Real pages have about a dozen.
const MOST_VALUES: usize = 64;
/// A longer value is no address and no name. Pictures that are in the page itself are left out with
/// this, too.
const MOST_VALUE: usize = 8192;

impl Tag {
    pub fn value(&self, name: &str) -> Option<&str> {
        let found = self.values.iter().find(|(known, _)| known == name);
        found.map(|(_, value)| value.as_str())
    }

    pub fn has(&self, name: &str) -> bool {
        self.value(name).is_some()
    }
}

/// What is in these is no HTML, and ends only with their own end.
const RAW: [&str; 9] = [
    "iframe",
    "noembed",
    "noframes",
    "plaintext",
    "script",
    "style",
    "textarea",
    "title",
    "xmp",
];

pub struct Tokens<'a> {
    html: &'a str,
    at: usize,
    /// The element whose raw text comes next.
    raw: Option<String>,
}

impl<'a> Tokens<'a> {
    pub fn new(html: &'a str) -> Self {
        Self {
            html,
            at: 0,
            raw: None,
        }
    }

    fn rest(&self) -> &'a str {
        &self.html[self.at..]
    }

    /// Goes behind the next `end`, or to the end of the page.
    fn skip_past(&mut self, end: &str) {
        let found = self.rest().find(end);
        self.at = found.map_or(self.html.len(), |i| self.at + i + end.len());
    }

    fn raw_text(&mut self, name: &str) -> Option<Token<'a>> {
        let rest = self.rest();
        let end = raw_end(rest, name).unwrap_or(rest.len());
        self.at += end;
        let text = &rest[..end];
        if text.is_empty() {
            return None;
        }
        Some(Token::Text(match name {
            "title" | "textarea" => unescape(text, false),
            _ => text.into(),
        }))
    }

    /// The tag after a "<", if it is one.
    fn tag(&mut self) -> Option<Token<'a>> {
        let rest = self.rest();
        let bytes = rest.as_bytes();
        match *bytes.get(1)? {
            b'/' if bytes.get(2).is_some_and(u8::is_ascii_alphabetic) => {
                self.at += 2;
                let name = self.name();
                self.values();
                Some(Token::Close(name))
            }
            letter if letter.is_ascii_alphabetic() => {
                self.at += 1;
                let name = self.name();
                let values = self.values();
                if RAW.contains(&name.as_str()) {
                    self.raw = Some(name.clone());
                }
                Some(Token::Open(Tag { name, values }))
            }
            _ => None,
        }
    }

    fn name(&mut self) -> String {
        let rest = self.rest();
        let end = rest.find(|c: char| c.is_ascii_whitespace() || matches!(c, '>' | '/'));
        let name = &rest[..end.unwrap_or(rest.len())];
        self.at += name.len();
        // No element has such a long name, and it is kept for a while.
        name.chars()
            .take(32)
            .collect::<String>()
            .to_ascii_lowercase()
    }

    /// Reads to the end of a tag.
    fn values(&mut self) -> Vec<(String, String)> {
        let mut values = Vec::new();
        loop {
            let rest = self.rest();
            let blank = |c: char| c.is_ascii_whitespace() || c == '/';
            let trimmed = rest.trim_start_matches(blank);
            self.at += rest.len() - trimmed.len();
            if trimmed.is_empty() {
                return values;
            }
            if trimmed.starts_with('>') {
                self.at += 1;
                return values;
            }
            // A "=" in front belongs to the name: that is what browsers do, and it goes on.
            let first = trimmed.chars().next().map_or(1, char::len_utf8);
            let end = trimmed[first..].find(|c: char| blank(c) || matches!(c, '>' | '='));
            let end = end.map_or(trimmed.len(), |end| end + first);
            self.at += end;
            let name = &trimmed[..end];
            let value = self.single_value();
            if values.len() < MOST_VALUES && name.len() <= 32 {
                let value = value.filter(|value| value.len() <= MOST_VALUE);
                let value = unescape(value.unwrap_or_default(), true).into_owned();
                values.push((name.to_ascii_lowercase(), value));
            }
        }
    }

    fn single_value(&mut self) -> Option<&'a str> {
        let trimmed = self.rest().trim_ascii_start();
        let value = trimmed.strip_prefix('=')?.trim_ascii_start();
        self.at = self.html.len() - value.len();
        for quote in ['"', '\''] {
            if let Some(inside) = value.strip_prefix(quote) {
                let end = inside.find(quote);
                self.at = end.map_or(self.html.len(), |end| self.at + end + 2);
                return Some(&inside[..end.unwrap_or(inside.len())]);
            }
        }
        let end = value.find(|c: char| c.is_ascii_whitespace() || c == '>');
        let value = &value[..end.unwrap_or(value.len())];
        self.at += value.len();
        Some(value)
    }
}

/// Where "</name" begins, in large or small letters.
fn raw_end(text: &str, name: &str) -> Option<usize> {
    let bytes = text.as_bytes();
    let mut from = 0;
    while let Some(found) = text[from..].find("</") {
        let at = from + found;
        let after = at + 2 + name.len();
        let same = bytes.get(at + 2..after);
        let ends = bytes.get(after);
        if same.is_some_and(|same| same.eq_ignore_ascii_case(name.as_bytes()))
            && ends.is_none_or(|c| c.is_ascii_whitespace() || matches!(c, b'>' | b'/'))
        {
            return Some(at);
        }
        from = at + 2;
    }
    None
}

impl<'a> Iterator for Tokens<'a> {
    type Item = Token<'a>;

    fn next(&mut self) -> Option<Token<'a>> {
        loop {
            if let Some(name) = self.raw.take()
                && let Some(text) = self.raw_text(&name)
            {
                return Some(text);
            }
            let rest = self.rest();
            if rest.is_empty() {
                return None;
            }
            if !rest.starts_with('<') {
                let end = rest.find('<').unwrap_or(rest.len());
                self.at += end;
                return Some(Token::Text(unescape(&rest[..end], false)));
            }
            if rest.starts_with("<!--") {
                self.at += 2; // "<!-->" is a whole one
                self.skip_past("-->");
            } else if rest.starts_with("<![CDATA[") {
                self.skip_past("]]>");
            } else if rest.starts_with("<!") || rest.starts_with("<?") || rest.starts_with("</>") {
                self.skip_past(">");
            } else if let Some(tag) = self.tag() {
                return Some(tag);
            } else {
                self.at += 1;
                return Some(Token::Text("<".into()));
            }
        }
    }
}

/// Puts signs in the place of their names. In the value of a tag, "&copy=1" is part of an address.
fn unescape(text: &str, strict: bool) -> Cow<'_, str> {
    let Some(first) = text.find('&') else {
        return text.into();
    };
    let mut out = String::with_capacity(text.len());
    out.push_str(&text[..first]);
    let mut rest = &text[first..];
    while let Some(after) = rest.strip_prefix('&') {
        let long = after.bytes().take(LONGEST + 2);
        let long = long
            .take_while(|c| c.is_ascii_alphanumeric() || *c == b'#')
            .count();
        let (name, behind) = after.split_at(long);
        let ends = behind.starts_with(';');
        let usual = ["amp", "lt", "gt", "quot", "nbsp", "copy"].contains(&name);
        match named(name).filter(|_| ends || usual && !strict) {
            Some(sign) => {
                out.push(sign);
                rest = &behind[usize::from(ends)..];
            }
            None => {
                out.push('&');
                rest = after;
            }
        }
        let next = rest.find('&').unwrap_or(rest.len());
        out.push_str(&rest[..next]);
        rest = &rest[next..];
    }
    out.into()
}

#[cfg(test)]
mod tests {
    use super::*;

    fn all(html: &str) -> Vec<String> {
        let show = |token| match token {
            Token::Text(text) => text.into_owned(),
            Token::Close(name) => format!("</{name}>"),
            Token::Open(tag) => {
                let values = tag
                    .values
                    .iter()
                    .map(|(name, value)| format!(" {name}={value}"));
                format!("<{}{}>", tag.name, values.collect::<String>())
            }
        };
        Tokens::new(html).map(show).collect()
    }

    #[test]
    fn tags_and_texts() {
        assert_eq!(
            all("a<B C='1 > 0' d=x/y e>b</b >"),
            ["a", "<b c=1 > 0 d=x/y e=>", "b", "</b>"]
        );
        assert_eq!(
            all("<br/><img src=\"a&amp;b&copy=1\">"),
            ["<br>", "<img src=a&b&copy=1>"]
        );
        assert_eq!(
            all("1 < 2 &lt; 3 &amp &unknown; AT&T"),
            ["1 ", "<", " 2 < 3 & &unknown; AT&T"]
        );
        assert_eq!(
            all("<!DOCTYPE html>a<!-- <b> -->b<!-->c<?x?>d</>e"),
            ["a", "b", "c", "d", "e"]
        );
    }

    #[test]
    fn scripts_are_no_html() {
        let html = "<script>if (a<b) '</scripts>'</SCRIPT ><title>a &amp; <b></title>c";
        let wanted = [
            "<script>",
            "if (a<b) '</scripts>'",
            "</script>",
            "<title>",
            "a & <b>",
            "</title>",
            "c",
        ];
        assert_eq!(all(html), wanted);
    }

    #[test]
    fn what_never_ends_ends_with_the_page() {
        for html in [
            "<", "</", "<a", "<a b", "<a b=", "<a b='", "<!--", "<!", "<script>", "</a", "&", "&#",
        ] {
            assert!(all(html).len() <= 2, "{html}");
        }
        assert_eq!(all("<a href='x"), ["<a href=x>"]);
    }
}
