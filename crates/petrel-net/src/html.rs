// SPDX-License-Identifier: GPL-3.0-or-later
//! Turns a web page into something to read: headings, paragraphs, lists, pictures and links.
//!
//! It does not build a tree. Elements that are open lie on a stack of limited height, each with the
//! look that was before it, and text goes into blocks as it comes. So a page can be nested as deeply
//! as it wants.

use petrel_shell::{Block, BlockKind, Picture, Run, WebPage};
use url::Url;

use crate::tags::{Tag, Token, Tokens};

/// Elements that lie deeper are not noticed, but their text is.
const DEEPEST: usize = 200;
const MOST_BLOCKS: usize = 20_000;
const MOST_TEXT: usize = 2 << 20;
const MOST_LINKS: usize = 20_000;
const MOST_ANCHORS: usize = 5_000;
/// A longer paragraph is cut in two, so that the shell can lay it out step by step.
const MOST_IN_BLOCK: usize = 8192;
/// A page with less text than this may have nothing to read without its scripts.
const LITTLE: usize = 200;

/// So many links one below the other are a menu, if they come before anything to read.
const MENU: usize = 5;
/// A paragraph with more text than this is something to read.
const PROSE: usize = 120;

/// Where the page says that a part belongs.
#[derive(Clone, Copy, PartialEq, Eq)]
enum Part {
    /// What the page is about.
    Main,
    Body,
    /// Menus, and what is above, below and beside.
    Side,
}

/// How text looks, from all the elements around it.
#[derive(Clone, Copy)]
struct Look {
    bold: bool,
    code: bool,
    /// Spaces and line ends count.
    exact: bool,
    hidden: bool,
    caption: bool,
    quote: bool,
    heading: u8,
    depth: u8,
    link: Option<usize>,
    part: Part,
}

struct Open {
    name: String,
    /// The look around it.
    before: Look,
    /// The number of the last item, if it is a list with numbers.
    count: Option<i64>,
}

struct Reader {
    base: Url,
    page: WebPage,
    parts: Vec<Part>,
    open: Vec<Open>,
    look: Look,
    runs: Vec<Run>,
    /// How much text is in `runs`.
    long: usize,
    /// How much there is on the whole page.
    text: usize,
    /// A space comes before the next letter.
    space: bool,
    /// The next text is in another cell of the table.
    cell: bool,
    /// The sign of a list item that has no text yet.
    sign: Option<String>,
    /// That sign was text on the page, and not a list of its own.
    numbered: bool,
    scripts: bool,
    /// The page says that another one comes soon.
    turn: Option<Url>,
}

/// A page, and where it leads at once if it is only there for that.
pub struct Readable {
    pub page: WebPage,
    pub turn: Option<Url>,
}

pub fn read(html: &str, url: &Url) -> Readable {
    let mut reader = Reader {
        base: url.clone(),
        page: WebPage::default(),
        parts: Vec::new(),
        open: Vec::new(),
        look: Look {
            bold: false,
            code: false,
            exact: false,
            hidden: false,
            caption: false,
            quote: false,
            heading: 0,
            depth: 0,
            link: None,
            part: Part::Body,
        },
        runs: Vec::new(),
        long: 0,
        text: 0,
        space: false,
        cell: false,
        sign: None,
        numbered: false,
        scripts: false,
        turn: None,
    };
    for token in Tokens::new(html) {
        if reader.page.blocks.len() >= MOST_BLOCKS || reader.text >= MOST_TEXT {
            reader.page.cut = true;
            break;
        }
        match token {
            Token::Text(text) => reader.write(&text),
            Token::Open(tag) => reader.begin(&tag),
            Token::Close(name) => reader.end(&name),
        }
    }
    reader.finish(url)
}

/// Elements that begin a new line, and end the paragraph before them.
fn is_block(name: &str) -> bool {
    matches!(
        name,
        "address"
            | "article"
            | "aside"
            | "blockquote"
            | "body"
            | "center"
            | "dd"
            | "details"
            | "dialog"
            | "dir"
            | "div"
            | "dl"
            | "dt"
            | "fieldset"
            | "figcaption"
            | "figure"
            | "footer"
            | "form"
            | "h1"
            | "h2"
            | "h3"
            | "h4"
            | "h5"
            | "h6"
            | "header"
            | "hgroup"
            | "hr"
            | "legend"
            | "li"
            | "main"
            | "menu"
            | "nav"
            | "ol"
            | "p"
            | "pre"
            | "search"
            | "section"
            | "summary"
            | "table"
            | "caption"
            | "tbody"
            | "tfoot"
            | "thead"
            | "tr"
            | "ul"
    )
}

/// Elements that have no end, and nothing in them.
fn is_empty(name: &str) -> bool {
    matches!(
        name,
        "area"
            | "base"
            | "br"
            | "col"
            | "embed"
            | "hr"
            | "img"
            | "input"
            | "link"
            | "meta"
            | "param"
            | "source"
            | "track"
            | "wbr"
    )
}

/// Elements that say nothing here: they need scripts, or somebody who sends the form.
fn is_hidden(tag: &Tag) -> bool {
    let style = tag.value("style").unwrap_or_default();
    let style = || style.chars().filter(|c| !c.is_whitespace());
    let small = matches!(tag.name.as_str(), "a" | "button" | "i" | "span");
    // Meant for programs that read a page aloud, because others see it in another way.
    let spoken = tag.value("class").is_some_and(|class| {
        let mut names = class.split_ascii_whitespace();
        names.any(|name| matches!(name, "sr-only" | "visually-hidden" | "screen-reader-text"))
    });
    matches!(
        tag.name.as_str(),
        "audio"
            | "button"
            | "canvas"
            | "datalist"
            | "iframe"
            | "label"
            | "math"
            | "noembed"
            | "noframes"
            | "object"
            | "rp"
            | "script"
            | "select"
            | "style"
            | "svg"
            | "template"
            | "textarea"
            | "video"
    ) || tag.has("hidden")
        || spoken
        || small && tag.value("aria-hidden") == Some("true")
        || style()
            .take(300)
            .collect::<String>()
            .contains("display:none")
}

impl Reader {
    fn begin(&mut self, tag: &Tag) {
        let name = tag.name.as_str();
        self.close_before(name);
        if is_block(name) {
            self.flush();
        }
        if matches!(name, "ul" | "ol") {
            self.let_number_go();
        }
        if let Some(anchor) = tag
            .value("id")
            .or(tag.value("name").filter(|_| name == "a"))
        {
            self.anchor(anchor);
        }
        match name {
            "base" => {
                if let Some(Ok(base)) = tag.value("href").map(|to| self.base.join(to)) {
                    self.base = base;
                }
            }
            "meta" => self.meta(tag),
            "br" if !self.look.hidden => self.line_end(),
            "hr" if !self.look.hidden => self.push(BlockKind::Rule, Vec::new()),
            "img" if !self.look.hidden => self.picture(tag),
            _ => {}
        }
        self.scripts |= name == "script";
        // What is hidden has to be noticed a bit longer, or a script would be read as text.
        let hides = is_hidden(tag);
        let deepest = DEEPEST + if hides { 20 } else { 0 };
        if is_empty(name) || self.open.len() >= deepest {
            return;
        }
        self.open.push(Open {
            name: name.to_owned(),
            before: self.look,
            count: (name == "ol").then(|| {
                let start = tag
                    .value("start")
                    .and_then(|start| start.trim().parse().ok());
                start.unwrap_or(1_i64).saturating_sub(1)
            }),
        });
        self.look.hidden |= hides;
        self.change_look(tag);
    }

    fn change_look(&mut self, tag: &Tag) {
        let look = &mut self.look;
        match tag.value("role") {
            Some("navigation" | "banner" | "contentinfo" | "search" | "complementary") => {
                look.part = Part::Side;
            }
            Some("main") => look.part = Part::Main,
            _ => {}
        }
        match tag.name.as_str() {
            "b" | "strong" | "dt" | "summary" => look.bold = true,
            "th" => (look.bold, self.cell) = (true, true),
            "td" => self.cell = true,
            "code" | "kbd" | "samp" | "tt" => look.code = true,
            "pre" | "listing" | "xmp" | "plaintext" => look.exact = true,
            "blockquote" => look.quote = true,
            "figcaption" | "caption" => look.caption = true,
            "ul" | "ol" | "menu" | "dir" => look.depth = look.depth.saturating_add(1),
            "li" => self.item(tag),
            "main" | "article" => look.part = Part::Main,
            // On top of an article it belongs to that.
            "header" if look.part != Part::Main => look.part = Part::Side,
            "nav" | "footer" | "aside" => look.part = Part::Side,
            "a" => {
                let to = tag.value("href").and_then(|to| self.address(to));
                self.look.link = to.and_then(|to| self.link(to));
            }
            name => {
                let level = name.strip_prefix('h').and_then(|level| level.parse().ok());
                if let Some(level @ 1..=6) = level {
                    look.heading = level;
                }
            }
        }
    }

    /// Ends what cannot go on when this begins: many pages leave out the ends.
    fn close_before(&mut self, name: &str) {
        let (ends, stops): (&[&str], &[&str]) = match name {
            "li" => (&["li"], &["ul", "ol", "menu", "dir"]),
            "dt" | "dd" => (&["dt", "dd"], &["dl"]),
            "td" | "th" => (&["td", "th"], &["tr", "table"]),
            "tr" => (&["tr"], &["table"]),
            "tbody" | "tfoot" => (&["tbody", "thead"], &["table"]),
            "a" => (&["a"], &["table"]),
            _ if is_block(name) => (&["p"], &["button", "table", "li", "div"]),
            _ => return,
        };
        let inside = self.open.iter().rposition(|open| {
            let open = open.name.as_str();
            ends.contains(&open) || stops.contains(&open)
        });
        if let Some(at) = inside
            && ends.contains(&self.open[at].name.as_str())
        {
            self.close(at);
        }
    }

    fn end(&mut self, name: &str) {
        if is_block(name) {
            self.flush();
        }
        // What is in a table ends nothing outside of it.
        let inner = !matches!(name, "table" | "body" | "html" | "main" | "article" | "div");
        for at in (0..self.open.len()).rev() {
            if self.open[at].name == name {
                return self.close(at);
            }
            if inner && self.open[at].name == "table" {
                return;
            }
        }
    }

    /// Ends an open element, and all in it.
    fn close(&mut self, at: usize) {
        if self.open[at..].iter().any(|open| is_block(&open.name)) {
            self.flush();
        }
        if self.open[at].name == "li" {
            self.let_number_go();
            self.sign = None; // it was empty
        }
        self.look = self.open[at].before;
        self.open.truncate(at);
    }

    /// The sign of a list item waits for its text.
    fn item(&mut self, tag: &Tag) {
        self.let_number_go();
        let list = self.open.iter_mut().rev();
        let mut list = list
            .skip(1)
            .filter(|open| matches!(open.name.as_str(), "ul" | "ol" | "menu" | "dir"));
        let count = list.next().and_then(|list| list.count.as_mut());
        self.sign = Some(match count {
            Some(count) => {
                let told = tag
                    .value("value")
                    .and_then(|value| value.trim().parse().ok());
                *count = told.unwrap_or(count.saturating_add(1));
                format!("{count}.")
            }
            None => String::new(),
        });
        self.look.depth = self.look.depth.max(1);
    }

    fn write(&mut self, text: &str) {
        let inside = self.open.last().map(|open| open.name.as_str());
        if inside == Some("title") {
            // Pictures that are drawn with lines have titles, too.
            if self.page.title.is_empty() && !self.look.hidden {
                self.page.title = tidy(text, 300);
            }
            return;
        }
        if self.look.hidden {
            return;
        }
        if self.look.exact {
            self.exact(text);
            return;
        }
        let mut from = 0;
        for (at, c) in text.char_indices().chain([(text.len(), ' ')]) {
            if !(c.is_ascii_whitespace() || at == text.len()) {
                continue;
            }
            if from < at {
                self.word(&text[from..at]);
            }
            if at < text.len() {
                self.space = true;
                from = at + 1;
            }
        }
    }

    fn word(&mut self, word: &str) {
        if self.long >= MOST_IN_BLOCK {
            self.flush();
        }
        let first = self.runs.last().is_none_or(|run| run.text.ends_with('\n'));
        if std::mem::take(&mut self.cell) && !first {
            self.add("  ·  ", true);
        } else if self.space && !first {
            self.add_space();
        }
        self.space = false;
        self.add(word, false);
    }

    /// A space beside a link does not belong to it.
    fn add_space(&mut self) {
        let (inside, next) = (self.look.link.is_some(), self.look.link);
        match self.runs.last_mut() {
            Some(last) if last.link.is_none() || last.link == next => {
                last.text.push(' ');
                self.long += 1;
                self.text += 1;
            }
            _ => self.add(" ", inside),
        }
    }

    /// Adds to the paragraph, in the look that text has now.
    fn add(&mut self, text: &str, plain: bool) {
        // What is not seen only makes trouble.
        let seen = |c: &char| {
            !matches!(c, '\u{AD}' | '\u{200B}'..='\u{200F}' | '\u{2028}'..='\u{202E}' | '\u{2060}'..='\u{206F}' | '\u{FEFF}')
                && (*c == '\n' || !c.is_control())
        };
        let run = Run {
            text: text.chars().filter(seen).collect(),
            bold: self.look.bold && !plain,
            code: self.look.code && !plain,
            link: self.look.link.filter(|_| !plain),
        };
        if run.text.is_empty() {
            return;
        }
        self.long += run.text.len();
        self.text += run.text.len();
        match self.runs.last_mut() {
            Some(last) if (last.bold, last.code, last.link) == (run.bold, run.code, run.link) => {
                last.text.push_str(&run.text);
            }
            // On the page itself there would be some space between two buttons.
            Some(last) if last.link.is_some() && run.link.is_some() && last.link != run.link => {
                let space = Run {
                    text: "  ".to_owned(),
                    ..Run::default()
                };
                self.runs.extend([space, run]);
            }
            _ => self.runs.push(run),
        }
    }

    fn exact(&mut self, text: &str) {
        for line in text.split_inclusive('\n') {
            if self.long >= MOST_IN_BLOCK {
                self.flush();
            }
            // A line can be as long as the page.
            let mut rest = line;
            while !rest.is_empty() {
                let mut end = rest.len().min(MOST_IN_BLOCK);
                while !rest.is_char_boundary(end) {
                    end -= 1;
                }
                self.add(&rest[..end].replace('\t', "    "), false);
                rest = &rest[end..];
                if !rest.is_empty() {
                    self.flush();
                }
            }
        }
    }

    fn line_end(&mut self) {
        // Two of them are what was used before there were paragraphs.
        if self.runs.last().is_some_and(|run| run.text.ends_with('\n')) && !self.look.exact {
            self.flush();
        } else if !self.runs.is_empty() {
            self.add("\n", false);
        }
        self.space = false;
    }

    /// Ends the paragraph.
    fn flush(&mut self) {
        (self.space, self.cell, self.long) = (false, false, 0);
        let mut runs = std::mem::take(&mut self.runs);
        // Links to the heading that they are in.
        runs.retain(|run| run.link.is_none() || !matches!(run.text.trim(), "§" | "#" | "¶"));
        while let Some(last) = runs.last_mut() {
            last.text.truncate(last.text.trim_end().len());
            if !last.text.is_empty() {
                break;
            }
            runs.pop();
        }
        while let Some(first) = runs.first_mut() {
            let lines = first.text.len() - first.text.trim_start_matches('\n').len();
            first.text.drain(..lines);
            if !first.text.is_empty() {
                break;
            }
            runs.remove(0);
        }
        if runs.is_empty() {
            return;
        }
        // On some pages the numbers of a list are paragraphs, or cells of a table.
        if let [
            Run {
                text, link: None, ..
            },
        ] = runs.as_slice()
            && text.len() <= 5
            && let Some(number) = text.strip_suffix('.')
            && !number.is_empty()
            && number.bytes().all(|c| c.is_ascii_digit())
            && !self.look.exact
        {
            let number = text.clone();
            self.let_number_go();
            (self.sign, self.numbered) = (Some(number), true);
            return;
        }
        let kind = if self.look.exact {
            BlockKind::Code
        } else if self.look.heading > 0 {
            BlockKind::Heading(self.look.heading)
        } else if self.look.caption {
            BlockKind::Caption
        } else if let Some(sign) = self.sign.take() {
            BlockKind::Item(sign)
        } else {
            BlockKind::Paragraph
        };
        self.push(kind, runs);
    }

    /// A number that no text followed is only a number.
    fn let_number_go(&mut self) {
        if std::mem::take(&mut self.numbered)
            && let Some(text) = self.sign.take()
        {
            let run = Run {
                text,
                ..Run::default()
            };
            self.push(BlockKind::Paragraph, vec![run]);
        }
    }

    fn push(&mut self, kind: BlockKind, runs: Vec<Run>) {
        self.let_number_go();
        let is_item = matches!(kind, BlockKind::Item(_));
        let depth = self.look.depth.max(u8::from(is_item));
        self.page.blocks.push(Block {
            kind,
            runs,
            depth,
            quote: self.look.quote,
        });
        self.parts.push(self.look.part);
    }

    fn anchor(&mut self, name: &str) {
        if !name.is_empty() && name.len() <= 200 && self.page.anchors.len() < MOST_ANCHORS {
            let at = self.page.blocks.len();
            self.page.anchors.push((name.to_owned(), at));
        }
    }

    /// Where something leads, if it is on the web.
    fn address(&self, to: &str) -> Option<Url> {
        let url = self.base.join(to.trim()).ok()?;
        let url = direct(url);
        (matches!(url.scheme(), "http" | "https") && url.as_str().len() < 4096).then_some(url)
    }

    fn link(&mut self, to: Url) -> Option<usize> {
        let links = &mut self.page.links;
        if links.len() >= MOST_LINKS {
            return None;
        }
        links.push(to.into());
        Some(links.len() - 1)
    }

    fn picture(&mut self, tag: &Tag) {
        let side = |name| {
            let value = tag.value(name)?.trim().trim_end_matches("px");
            value
                .parse()
                .ok()
                .filter(|side: &f32| side.is_finite() && *side >= 0.0)
        };
        let size = side("width").zip(side("height"));
        let words = tidy(tag.value("alt").unwrap_or_default(), 300);
        // Small ones are signs, or count who reads the page.
        let small = |side: Option<f32>| side.is_some_and(|side| side < 32.0);
        let url = if small(side("width")) || small(side("height")) {
            None
        } else {
            self.source(tag)
        };
        let Some(url) = url else {
            // A link that is only a picture needs a name.
            if self.look.link.is_some() && !words.is_empty() {
                self.write(&words);
            }
            return;
        };
        self.flush();
        // Pages that load their pictures with scripts often have each one again for those without.
        if self.open.iter().any(|open| open.name == "noscript")
            && let Some(Block {
                kind: BlockKind::Picture(last),
                ..
            }) = self.page.blocks.last()
            && last.url == url.as_str()
        {
            return;
        }
        let picture = Picture {
            url: url.into(),
            words,
            size: size.filter(|(w, h)| *w >= 1.0 && *h >= 1.0),
            link: self.look.link,
        };
        self.push(BlockKind::Picture(picture), Vec::new());
    }

    /// The address of a picture that can be shown.
    fn source(&self, tag: &Tag) -> Option<Url> {
        let mut set = ["srcset", "data-srcset"].into_iter();
        let set = set.find_map(|name| smallest_enough(tag.value(name)?));
        // With scripts, the real one would be put in place later.
        let plain = ["data-src", "data-original", "data-lazy-src", "src"].into_iter();
        let plain = plain.filter_map(|name| tag.value(name));
        let mut all = set
            .into_iter()
            .chain(plain)
            .filter_map(|to| self.address(to));
        all.find(|url| {
            let path = url.path().to_ascii_lowercase();
            // Those of the search engine only count what somebody did.
            let counts = is_engine(url) && path.starts_with("/t/");
            let drawn = path.ends_with(".svg") || path.ends_with(".gif");
            !counts && !drawn && !path.contains("placeholder")
        })
        .map(|mut url| {
            // A safe page does not ask for anything openly.
            if self.base.scheme() == "https" {
                let _ = url.set_scheme("https");
            }
            url
        })
    }

    fn meta(&mut self, tag: &Tag) {
        let refresh = tag.value("http-equiv").unwrap_or_default();
        if !refresh.eq_ignore_ascii_case("refresh") || self.turn.is_some() {
            return;
        }
        let content = tag.value("content").unwrap_or_default();
        let Some((time, to)) = content.split_once([';', ',']) else {
            return;
        };
        let to = to.trim();
        let to = match to.get(..3) {
            Some(start) if start.eq_ignore_ascii_case("url") => {
                to[3..].trim_start().trim_start_matches('=').trim()
            }
            _ => to,
        };
        if time.trim().parse().is_ok_and(|time: f32| time <= 5.0) {
            self.turn = self.address(to.trim_matches(['"', '\'']));
        }
    }

    fn finish(mut self, url: &Url) -> Readable {
        self.flush();
        self.let_number_go();
        let mut page = self.page;
        page.url = url.as_str().to_owned();
        page.empty = self.scripts && self.text < LITTLE;
        find_menus(&page.blocks, &mut self.parts);
        let long = |part: Part| {
            let blocks = page.blocks.iter().zip(&self.parts);
            let blocks = blocks.filter(|(_, its)| **its == part);
            let runs = blocks.flat_map(|(block, _)| &block.runs);
            runs.map(|run| run.text.len()).sum::<usize>()
        };
        // Some pages mark only a small part, or the whole page as a menu.
        let first = match (long(Part::Main), long(Part::Body), long(Part::Side)) {
            (main, body, _) if main >= LITTLE && main * 3 >= body => vec![Part::Main],
            (main, body, side) if (main + body) * 10 >= side => vec![Part::Main, Part::Body],
            _ => vec![Part::Main, Part::Body, Part::Side],
        };
        sort(&mut page, &self.parts, &first);
        Readable {
            page,
            turn: self.turn.filter(|to| to != url),
        }
    }
}

/// Many pages have a menu in front of their text and do not say that it is one.
fn find_menus(blocks: &[Block], parts: &mut [Part]) {
    let long = |block: &Block| block.runs.iter().map(|run| run.text.len()).sum::<usize>();
    let is_prose = |block: &Block| block.kind == BlockKind::Paragraph && long(block) > PROSE;
    let Some(text) = blocks.iter().position(is_prose) else {
        return;
    };
    let is_entry = |block: &Block| {
        matches!(block.kind, BlockKind::Item(_))
            && long(block) < PROSE / 2
            && block.runs.iter().all(|run| run.link.is_some())
    };
    let mut from = 0;
    for group in blocks[..text].chunk_by(|a, b| is_entry(a) == is_entry(b)) {
        if group.len() >= MENU && is_entry(&group[0]) {
            parts[from..from + group.len()].fill(Part::Side);
        }
        from += group.len();
    }
}

/// Puts the parts that the page is about in front.
fn sort(page: &mut WebPage, parts: &[Part], first: &[Part]) {
    let is_front = |i: &usize| first.contains(&parts[*i]);
    let (front, rest): (Vec<_>, Vec<_>) = (0..page.blocks.len()).partition(is_front);
    page.front = front.len();
    let mut places = vec![0; parts.len() + 1];
    places[parts.len()] = parts.len();
    let mut old: Vec<_> = std::mem::take(&mut page.blocks)
        .into_iter()
        .map(Some)
        .collect();
    for (new, i) in front.into_iter().chain(rest).enumerate() {
        places[i] = new;
        page.blocks.extend(old[i].take());
    }
    for (_, at) in &mut page.anchors {
        *at = places[*at];
    }
}

/// One line, and not too long.
fn tidy(text: &str, most: usize) -> String {
    let words = text.split_whitespace().collect::<Vec<_>>().join(" ");
    let mut end = words.len().min(most);
    while !words.is_char_boundary(end) {
        end -= 1;
    }
    words[..end].to_owned()
}

/// From a list of sizes, the smallest picture that is large enough for this screen.
fn smallest_enough(set: &str) -> Option<&str> {
    let mut rest = set;
    let each = std::iter::from_fn(|| {
        rest = rest.trim_start_matches(|c: char| c == ',' || c.is_ascii_whitespace());
        let end = rest.find(|c: char| c.is_ascii_whitespace());
        let (word, after) = rest.split_at(end.unwrap_or(rest.len()));
        // An address can have commas in it, but not at its end: there one means that no size follows.
        let url = word.trim_end_matches(',');
        let size;
        (size, rest) = if url.len() < word.len() {
            ("", after)
        } else {
            after.split_once(',').unwrap_or((after, ""))
        };
        let size = size.split_ascii_whitespace().next().unwrap_or("1x");
        (!url.is_empty()).then_some((url, size))
    });
    let all = each.take(32).filter_map(|(url, size)| {
        let wide = match size.strip_suffix('x') {
            Some(times) => times.parse::<f32>().ok()? * 400.0,
            None => size.strip_suffix('w')?.parse().ok()?,
        };
        (wide.is_finite() && !url.starts_with("data:")).then_some((url, wide))
    });
    let all: Vec<_> = all.collect();
    let by_width = |a: &&(&str, f32), b: &&(&str, f32)| a.1.total_cmp(&b.1);
    let enough = all.iter().filter(|one| one.1 >= 640.0).min_by(by_width);
    enough.or(all.iter().max_by(by_width)).map(|one| one.0)
}

/// Where a link of the search engine really leads. Its own page in between only counts who goes there.
fn direct(url: Url) -> Url {
    if !is_engine(&url) || url.path() != "/l/" {
        return url;
    }
    let to = url.query_pairs().find(|(name, _)| name == "uddg");
    to.and_then(|(_, to)| Url::parse(&to).ok()).unwrap_or(url)
}

fn is_engine(url: &Url) -> bool {
    let host = url.host_str();
    host.is_some_and(|host| host == "duckduckgo.com" || host.ends_with(".duckduckgo.com"))
}

/// Something that is only text.
pub fn read_plain(text: &str, url: &Url) -> WebPage {
    let mut page = WebPage {
        url: url.as_str().to_owned(),
        cut: text.len() > MOST_TEXT,
        ..WebPage::default()
    };
    let (mut block, mut all) = (String::new(), 0);
    let mut push = |block: &mut String| {
        let text = std::mem::take(block);
        if !text.trim().is_empty() {
            page.blocks.push(Block {
                kind: BlockKind::Code,
                runs: vec![Run {
                    text: text.trim_end().to_owned(),
                    ..Run::default()
                }],
                depth: 0,
                quote: false,
            });
        }
    };
    for c in text.chars() {
        if all >= MOST_TEXT {
            break;
        }
        match c {
            '\t' => block.push_str("    "),
            '\n' => block.push(c),
            c if c.is_control() => {}
            c => block.push(c),
        }
        all += c.len_utf8();
        if block.len() >= MOST_IN_BLOCK || block.len() >= MOST_IN_BLOCK / 2 && c == '\n' {
            push(&mut block);
        }
    }
    push(&mut block);
    page.front = page.blocks.len();
    page
}

#[cfg(test)]
#[path = "html/tests.rs"]
mod tests;
