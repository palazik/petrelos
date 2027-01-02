// SPDX-License-Identifier: GPL-3.0-or-later
//! Regular expressions as Java has them. A pattern becomes a small program, and that is tried with one
//! list of things to come back to, so a pattern can take long but cannot go deep.

use super::letters;
use icu_properties::props::Script;

const CASE: u32 = 2;
const COMMENTS: u32 = 4;
const LINES: u32 = 8;
const LITERAL: u32 = 16;
const ALL: u32 = 32;

/// How large a program may get, and how deep groups may be in each other.
const MOST: usize = 30_000;
const DEEP: usize = 100;
/// How many steps one search may take.
const PATIENCE: u64 = 30_000_000;

#[derive(Clone, Debug)]
enum Set {
    Range(u32, u32),
    Digit,
    Word,
    Space,
    Letter,
    Upper,
    Lower,
    /// One bit for each kind of letter.
    Kinds(u32),
    Script(Script),
    /// Bits of `letters::more`.
    More(u32),
    Not(Box<Set>),
    Any(Vec<Set>),
    Both(Box<Set>, Box<Set>),
}

impl Set {
    fn has(&self, c: u32) -> bool {
        let letter = || char::from_u32(c);
        match self {
            Self::Range(a, b) => (*a..=*b).contains(&c),
            Self::Digit => (48..58).contains(&c),
            Self::Word => c < 128 && (c as u8 == b'_' || (c as u8).is_ascii_alphanumeric()),
            Self::Space => matches!(c, 9..=13 | 32),
            Self::Letter => letter().is_some_and(char::is_alphabetic),
            Self::Upper => letter().is_some_and(char::is_uppercase),
            Self::Lower => letter().is_some_and(char::is_lowercase),
            Self::Kinds(some) => some >> letters::kind(c) & 1 != 0,
            Self::Script(script) => letters::is_script(c, *script),
            Self::More(some) => letters::more(c) as u32 & some != 0,
            Self::Not(set) => !set.has(c),
            Self::Any(sets) => sets.iter().any(|s| s.has(c)),
            Self::Both(a, b) => a.has(c) && b.has(c),
        }
    }

    /// As above, where large and small letters are the same.
    fn has_any_case(&self, c: u32) -> bool {
        self.has(c)
            || char::from_u32(c).is_some_and(|c| {
                self.has(single(c.to_lowercase(), c)) || self.has(single(c.to_uppercase(), c))
            })
    }
}

fn single(mut letters: impl Iterator<Item = char>, or: char) -> u32 {
    match (letters.next(), letters.next()) {
        (Some(c), None) => c as u32,
        _ => or as u32,
    }
}

fn fold(unit: u16) -> u16 {
    if unit < 128 {
        return (unit as u8).to_ascii_lowercase().into();
    }
    char::from_u32(unit.into()).map_or(unit, |c| single(c.to_lowercase(), c) as u16)
}

#[derive(Clone, Debug)]
enum Node {
    Empty,
    Unit(u16, bool),
    Set(Set, bool),
    Start(bool),
    End(bool),
    Finish,
    Begin,
    Border(bool),
    Back(usize, bool),
    Group(Option<usize>, Box<Node>),
    Row(Vec<Node>),
    Either(Vec<Node>),
    Repeat(Box<Node>, u32, Option<u32>, Greed),
    /// Ahead or behind, and whether it must not match.
    Look(Box<Node>, bool, bool),
    Whole(Box<Node>),
}

impl Node {
    /// How many units it takes at least and at most.
    fn width(&self) -> (usize, usize) {
        match self {
            Node::Unit(..) => (1, 1),
            Node::Set(..) => (1, 2),
            Node::Back(..) => (0, usize::MAX),
            Node::Group(_, node) | Node::Whole(node) => node.width(),
            Node::Row(all) => all.iter().map(Node::width).fold((0, 0), |a, b| {
                (a.0.saturating_add(b.0), a.1.saturating_add(b.1))
            }),
            Node::Either(all) => all
                .iter()
                .map(Node::width)
                .reduce(|a, b| (a.0.min(b.0), a.1.max(b.1)))
                .unwrap_or_default(),
            Node::Repeat(node, from, to, _) => {
                let (least, most) = node.width();
                let to = to.map_or(usize::MAX, |to| to as usize);
                (
                    least.saturating_mul(*from as usize),
                    most.saturating_mul(to),
                )
            }
            _ => (0, 0),
        }
    }
}

#[derive(Clone, Copy, Debug, PartialEq)]
enum Greed {
    Most,
    Least,
    Whole,
}

#[derive(Debug)]
enum Step {
    Unit(u16, bool),
    Set(Set, bool),
    /// Tries the first place, and later the second.
    Split(usize, usize),
    Jump(usize),
    Save(usize),
    /// Goes on only if something was read since a mark was set.
    Mark(usize),
    Moved(usize),
    Start(bool),
    End(bool),
    Finish,
    Begin,
    Border(bool),
    Back(usize, bool),
    /// What is inside runs by itself, until `Done`.
    Inside(Kind, usize),
    Done,
}

#[derive(Clone, Copy, Debug, PartialEq)]
enum Kind {
    Ahead(bool),
    /// Whether it must not match, and how many units it can take.
    Behind(bool, usize, usize),
    Whole,
}

pub(crate) struct Pattern {
    steps: Vec<Step>,
    groups: usize,
    names: Vec<(String, usize)>,
    marks: usize,
    /// How many units it takes at least.
    least: usize,
}

struct Reader<'a> {
    text: &'a [u16],
    at: usize,
    flags: u32,
    groups: usize,
    names: Vec<(String, usize)>,
    depth: usize,
}

type Read<T> = Result<T, String>;

impl Reader<'_> {
    fn peek(&self) -> Option<char> {
        let unit = u32::from(*self.text.get(self.at)?);
        Some(char::from_u32(unit).unwrap_or('\u{fffd}'))
    }

    fn eat(&mut self, text: &str) -> bool {
        let units: Vec<u16> = text.encode_utf16().collect();
        let rest = self.text.get(self.at..);
        let found = rest.is_some_and(|rest| rest.starts_with(&units));
        if found {
            self.at += units.len();
        }
        found
    }

    /// The next letter, which may be two units long.
    fn point(&mut self) -> Read<u32> {
        let first = *self
            .text
            .get(self.at)
            .ok_or("Unexpected end of the pattern")?;
        self.at += 1;
        if let (0xd800..0xdc00, Some(&second @ 0xdc00..0xe000)) = (first, self.text.get(self.at)) {
            self.at += 1;
            return Ok(0x10000 + ((u32::from(first) - 0xd800) << 10) + u32::from(second) - 0xdc00);
        }
        Ok(first.into())
    }

    fn either(&mut self) -> Read<Node> {
        self.depth += 1;
        if self.depth > DEEP {
            return Err("Too many groups in each other".into());
        }
        let flags = self.flags;
        let mut ways = vec![self.row()?];
        while self.eat("|") {
            ways.push(self.row()?);
        }
        self.flags = flags;
        self.depth -= 1;
        Ok(if ways.len() == 1 {
            ways.remove(0)
        } else {
            Node::Either(ways)
        })
    }

    fn row(&mut self) -> Read<Node> {
        let mut nodes = vec![];
        while let Some(c) = self.peek() {
            if matches!(c, '|' | ')') {
                break;
            }
            if self.flags & COMMENTS != 0 {
                if c.is_ascii_whitespace() {
                    self.at += 1;
                    continue;
                }
                if c == '#' {
                    while self.peek().is_some_and(|c| c != '\n') {
                        self.at += 1;
                    }
                    continue;
                }
            }
            if self.eat("\\Q") {
                while !self.eat("\\E") && self.at < self.text.len() {
                    nodes.push(Node::Unit(self.text[self.at], self.flags & CASE != 0));
                    self.at += 1;
                }
                continue;
            }
            let node = self.atom()?;
            nodes.push(self.repeated(node)?);
        }
        Ok(Node::Row(nodes))
    }

    fn repeated(&mut self, mut node: Node) -> Read<Node> {
        loop {
            let (least, most) = match self.peek() {
                Some('*') => (0, None),
                Some('+') => (1, None),
                Some('?') => (0, Some(1)),
                Some('{') => {
                    self.at += 1;
                    if !self.peek().is_some_and(|c| c.is_ascii_digit()) {
                        self.at += 1;
                        return Err("Illegal repetition".into());
                    }
                    let least = self.number()?;
                    let most = if self.eat(",") {
                        (self.peek().is_some_and(|c| c.is_ascii_digit()))
                            .then(|| self.number())
                            .transpose()?
                    } else {
                        Some(least)
                    };
                    let closed = self.peek() == Some('}');
                    if !closed || most.is_some_and(|m| m < least) {
                        self.at += 1;
                        return Err(if closed {
                            "Illegal repetition range".into()
                        } else {
                            "Unclosed counted closure".into()
                        });
                    }
                    (least, most)
                }
                _ => return Ok(node),
            };
            self.at += 1;
            let greed = if self.eat("?") {
                Greed::Least
            } else if self.eat("+") {
                Greed::Whole
            } else {
                Greed::Most
            };
            node = Node::Repeat(Box::new(node), least, most, greed);
            if let Some(one @ ('*' | '+' | '?')) = self.peek() {
                self.at += 1;
                return Err(format!("Dangling meta character '{one}'"));
            }
        }
    }

    fn number(&mut self) -> Read<u32> {
        let mut value = None;
        while let Some(digit) = self.peek().and_then(|c| c.to_digit(10)) {
            let larger = value.unwrap_or(0u64) * 10 + u64::from(digit);
            self.at += 1;
            if larger > 0x7fff_ffff {
                return Err("Illegal repetition range".into());
            }
            value = Some(larger);
        }
        let value = value.map(|v| v.min(100_000) as u32);
        value.ok_or_else(|| "the pattern lacks a number".into())
    }

    fn atom(&mut self) -> Read<Node> {
        let case = self.flags & CASE != 0;
        let c = self.point()?;
        Ok(match char::from_u32(c).unwrap_or('\u{fffd}') {
            '.' => {
                let end = Set::Any(vec![
                    Set::Range(10, 10),
                    Set::Range(13, 13),
                    Set::Range(0x85, 0x85),
                    Set::Range(0x2028, 0x2029),
                ]);
                if self.flags & ALL != 0 {
                    Node::Set(Set::Range(0, u32::MAX), false)
                } else {
                    Node::Set(Set::Not(Box::new(end)), false)
                }
            }
            '^' => Node::Start(self.flags & LINES != 0),
            '$' => Node::End(self.flags & LINES != 0),
            '[' => Node::Set(self.set()?, case),
            '(' => self.group()?,
            '\\' if self.at == self.text.len() => {
                self.at += 1;
                return Err("Unescaped trailing backslash".into());
            }
            '\\' => self.escape()?,
            '{' => {
                self.at += 1;
                return Err("Illegal repetition".into());
            }
            one @ ('*' | '+' | '?') => return Err(format!("Dangling meta character '{one}'")),
            _ => letter(c, case),
        })
    }

    fn group(&mut self) -> Read<Node> {
        if !self.eat("?") {
            let number = self.groups;
            self.groups += 1;
            return self.closed(|node| Node::Group(Some(number), node));
        }
        if self.eat(":") {
            return self.closed(|node| Node::Group(None, node));
        }
        for (mark, behind, not) in [
            ("=", false, false),
            ("!", false, true),
            ("<=", true, false),
            ("<!", true, true),
        ] {
            if self.eat(mark) {
                return self.closed(|node| Node::Look(node, behind, not));
            }
        }
        if self.eat(">") {
            return self.closed(Node::Whole);
        }
        if self.eat("<") {
            let mut name = String::new();
            while let Some(c) = self.peek().filter(|&c| c != '>') {
                name.push(c);
                self.at += 1;
            }
            self.at += 1;
            let good = |c: char| c.is_ascii_alphanumeric();
            if let Some(bad) = name.chars().position(|c| !good(c)) {
                self.at = self.at - name.encode_utf16().count() + bad;
                return Err(match bad {
                    0 => "capturing group name does not start with a Latin letter".into(),
                    _ => "named capturing group is missing trailing '>'".to_owned(),
                });
            }
            if name.is_empty() || name.starts_with(|c: char| c.is_ascii_digit()) {
                self.at -= name.len();
                return Err("capturing group name does not start with a Latin letter".into());
            }
            if self.at > self.text.len() {
                return Err("named capturing group is missing trailing '>'".into());
            }
            if self.names.iter().any(|n| n.0 == name) {
                return Err(format!("Named capturing group <{name}> is already defined"));
            }
            let number = self.groups;
            self.groups += 1;
            self.names.push((name, number));
            return self.closed(|node| Node::Group(Some(number), node));
        }
        // Flags, for what is inside or for all that follows.
        let mut on = true;
        let mut flags = self.flags;
        loop {
            let c = self.point().unwrap_or_else(|_| {
                self.at += 1;
                0
            });
            let flag = match char::from_u32(c).unwrap_or(' ') {
                '-' => {
                    on = false;
                    continue;
                }
                'i' => CASE,
                'x' => COMMENTS,
                'm' => LINES,
                's' => ALL,
                'u' | 'd' | 'U' => 0,
                ')' => {
                    self.flags = flags;
                    return Ok(Node::Empty);
                }
                ':' => {
                    let before = std::mem::replace(&mut self.flags, flags);
                    let node = self.closed(|node| Node::Group(None, node))?;
                    self.flags = before;
                    return Ok(node);
                }
                _ => return Err("Unknown inline modifier".into()),
            };
            flags = if on { flags | flag } else { flags & !flag };
        }
    }

    fn closed(&mut self, make: impl FnOnce(Box<Node>) -> Node) -> Read<Node> {
        let node = self.either()?;
        if !self.eat(")") {
            self.at += 1;
            return Err("Unclosed group".into());
        }
        Ok(make(Box::new(node)))
    }

    fn escape(&mut self) -> Read<Node> {
        let case = self.flags & CASE != 0;
        if let Some(set) = self.class()? {
            return Ok(Node::Set(set, false));
        }
        let c = self.point()?;
        Ok(match char::from_u32(c).unwrap_or('\u{fffd}') {
            'b' => Node::Border(true),
            'B' => Node::Border(false),
            'A' => Node::Start(false),
            'G' => Node::Begin,
            'Z' => Node::End(false),
            'z' => Node::Finish,
            'R' => Node::Either(vec![
                Node::Row(vec![Node::Unit(13, false), Node::Unit(10, false)]),
                Node::Set(
                    Set::Any(vec![
                        Set::Range(10, 13),
                        Set::Range(0x85, 0x85),
                        Set::Range(0x2028, 0x2029),
                    ]),
                    false,
                ),
            ]),
            'k' => {
                let rest = String::from_utf16_lossy(self.text.get(self.at..).unwrap_or_default());
                let Some(rest) = rest.strip_prefix('<') else {
                    self.at += 1;
                    return Err("\\k is not followed by '<' for named capturing group".into());
                };
                let Some((name, _)) = rest.split_once('>') else {
                    self.at = self.text.len() + 1;
                    return Err("named capturing group is missing trailing '>'".into());
                };
                self.at += name.encode_utf16().count() + 2;
                let found = self.names.iter().find(|n| n.0 == name);
                let unknown = || format!("named capturing group <{name}> does not exist");
                Node::Back(found.ok_or_else(unknown)?.1, case)
            }
            '1'..='9' => {
                let mut number = (c - 48) as usize;
                while let Some(digit) = self.peek().and_then(|c| c.to_digit(10)) {
                    let larger = number * 10 + digit as usize;
                    if larger >= self.groups {
                        break;
                    }
                    number = larger;
                    self.at += 1;
                }
                Node::Back(number, case)
            }
            _ => letter(self.special(c)?, case),
        })
    }

    /// A letter that is written with a backslash.
    fn special(&mut self, c: u32) -> Read<u32> {
        let digits = |reader: &mut Self, count: usize, base: u32| -> Read<u32> {
            let mut value = 0;
            for _ in 0..count {
                let digit = reader.peek().and_then(|c| c.to_digit(base));
                reader.at += 1;
                value = value * base
                    + digit.ok_or(match count {
                        2 => "Illegal hexadecimal escape sequence",
                        _ => "Illegal Unicode escape sequence",
                    })?;
            }
            Ok(value)
        };
        Ok(match char::from_u32(c).unwrap_or('\u{fffd}') {
            't' => 9,
            'n' => 10,
            'r' => 13,
            'f' => 12,
            'a' => 7,
            'e' => 27,
            'x' => digits(self, 2, 16)?,
            'u' => digits(self, 4, 16)?,
            '0' => {
                let mut value = 0;
                for _ in 0..3 {
                    let Some(digit) = self.peek().and_then(|c| c.to_digit(8)) else {
                        break;
                    };
                    value = value * 8 + digit;
                    self.at += 1;
                }
                value
            }
            'c' => self.point()? ^ 64,
            c if c.is_ascii_alphabetic() => {
                return Err("Illegal/unsupported escape sequence".into());
            }
            _ => c,
        })
    }

    /// A kind of letters, behind a backslash.
    fn class(&mut self) -> Read<Option<Set>> {
        let Some(c) = self.peek() else {
            return Ok(None);
        };
        let set = match c.to_ascii_lowercase() {
            'd' => Set::Digit,
            'w' => Set::Word,
            's' => Set::Space,
            'h' => Set::Any(vec![
                Set::Range(9, 9),
                Set::Range(32, 32),
                Set::Range(0xa0, 0xa0),
                Set::Range(0x2000, 0x200a),
            ]),
            'v' => Set::Any(vec![
                Set::Range(10, 13),
                Set::Range(0x85, 0x85),
                Set::Range(0x2028, 0x2029),
            ]),
            'p' => {
                self.at += 1;
                let name = if self.eat("{") {
                    let mut name = String::new();
                    while let Some(c) = self.peek().filter(|&c| c != '}') {
                        name.push(c);
                        self.at += 1;
                    }
                    if self.at == self.text.len() {
                        self.at += 1;
                        return Err("Unclosed character family".into());
                    }
                    name
                } else {
                    self.peek()
                        .ok_or("Unexpected end of the pattern")?
                        .to_string()
                };
                let known = property(&name);
                self.at += usize::from(known.is_err());
                known?
            }
            _ => return Ok(None),
        };
        self.at += 1;
        Ok(Some(if c.is_ascii_uppercase() {
            Set::Not(Box::new(set))
        } else {
            set
        }))
    }

    /// What stands between brackets.
    fn set(&mut self) -> Read<Set> {
        self.depth += 1;
        if self.depth > DEEP {
            return Err("Too many groups in each other".into());
        }
        let not = self.eat("^");
        let mut sets = vec![];
        let mut first = true;
        let mut both: Option<Set> = None;
        loop {
            if self.at >= self.text.len() {
                return Err("Unclosed character class".into());
            }
            if !first && self.eat("]") {
                break;
            }
            first = false;
            if self.eat("&&") {
                let left = Set::Any(std::mem::take(&mut sets));
                both = Some(match both {
                    Some(before) => Set::Both(Box::new(before), Box::new(left)),
                    None => left,
                });
                continue;
            }
            if self.eat("[") {
                sets.push(self.set()?);
                continue;
            }
            let Some(from) = self.member(&mut sets)? else {
                continue;
            };
            let next = self.text.get(self.at + 1).copied();
            if self.peek() == Some('-') && next.is_some_and(|c| c != 93 && c != 91) {
                self.at += 1;
                let Some(to) = self.member(&mut sets)? else {
                    sets.extend([Set::Range(from, from), Set::Range(45, 45)]);
                    continue;
                };
                if to < from {
                    return Err("Illegal character range".into());
                }
                sets.push(Set::Range(from, to));
            } else {
                sets.push(Set::Range(from, from));
            }
        }
        self.depth -= 1;
        let mut set = Set::Any(sets);
        if let Some(before) = both {
            set = Set::Both(Box::new(before), Box::new(set));
        }
        Ok(if not { Set::Not(Box::new(set)) } else { set })
    }

    /// One letter in brackets, or nothing if it was a whole kind of them.
    fn member(&mut self, sets: &mut Vec<Set>) -> Read<Option<u32>> {
        if !self.eat("\\") {
            return self.point().map(Some);
        }
        if self.at == self.text.len() {
            self.at += 1;
            return Err("Unclosed character class".into());
        }
        if let Some(set) = self.class()? {
            sets.push(set);
            return Ok(None);
        }
        if self.eat("Q") {
            while !self.eat("\\E") && self.at < self.text.len() {
                let c = self.point()?;
                sets.push(Set::Range(c, c));
            }
            return Ok(None);
        }
        let c = self.point()?;
        if c == 98 {
            return Ok(Some(8));
        }
        self.special(c).map(Some)
    }
}

fn letter(c: u32, case: bool) -> Node {
    match u16::try_from(c) {
        Ok(unit) => Node::Unit(if case { fold(unit) } else { unit }, case),
        Err(_) => Node::Set(Set::Range(c, c), case),
    }
}

fn property(name: &str) -> Read<Set> {
    let some = |sets: Vec<Set>| Set::Any(sets);
    let (upper, lower) = (Set::Range(65, 90), Set::Range(97, 122));
    let unknown = || format!("Unknown character property name {{{name}}}");
    let script = |name: &str| letters::script_named(name).map(Set::Script);
    let block = |name: &str| letters::block_named(name).map(|(from, to)| Set::Range(from, to));
    if let Some((what, of)) = name.split_once('=') {
        return match what.to_ascii_lowercase().as_str() {
            "script" | "sc" => script(of),
            "block" | "blk" => block(of),
            _ => letters::kinds(of).map(Set::Kinds),
        }
        .ok_or_else(unknown);
    }
    if let Some(block) = name.strip_prefix("In").and_then(block) {
        return Ok(block);
    }
    let is = name.strip_prefix("Is");
    Ok(match is.unwrap_or(name).to_ascii_uppercase().as_str() {
        "ALPHABETIC" | "JAVAALPHABETIC" => Set::Letter,
        "UPPERCASE" | "JAVAUPPERCASE" => Set::Upper,
        "LOWERCASE" | "JAVALOWERCASE" => Set::Lower,
        "IDEOGRAPHIC" | "JAVAIDEOGRAPHIC" => Set::More(1 << 9),
        "EMOJI" => Set::More(1),
        "EMOJI_PRESENTATION" => Set::More(1 << 1),
        "EMOJI_MODIFIER" => Set::More(1 << 2),
        "EMOJI_MODIFIER_BASE" => Set::More(1 << 3),
        "EMOJI_COMPONENT" => Set::More(1 << 4),
        "EXTENDED_PICTOGRAPHIC" => Set::More(1 << 5),
        "JAVALETTER" | "LETTER" => Set::Kinds(0b11_1110),
        "JAVADIGIT" => Set::Kinds(1 << 9),
        "JAVALETTERORDIGIT" => Set::Kinds(0b10_0011_1110),
        "JAVAWHITESPACE" | "WHITE_SPACE" | "WHITESPACE" => some(vec![
            Set::Space,
            Set::Range(0x1c, 0x1f),
            Set::Kinds(0b111 << 12),
        ]),
        "PUNCTUATION" => Set::Kinds(letters::kinds("P").unwrap_or_default()),
        "CONTROL" => Set::Kinds(1 << 15),
        "ASSIGNED" => Set::Not(Box::new(Set::Kinds(1))),
        "LOWER" => lower,
        "UPPER" => upper,
        "ASCII" => Set::Range(0, 127),
        "ALPHA" => some(vec![upper, lower]),
        "DIGIT" => Set::Digit,
        "ALNUM" => some(vec![upper, lower, Set::Digit]),
        "PUNCT" => some(vec![
            Set::Range(33, 47),
            Set::Range(58, 64),
            Set::Range(91, 96),
            Set::Range(123, 126),
        ]),
        "GRAPH" => Set::Range(33, 126),
        "PRINT" => Set::Range(32, 126),
        "BLANK" => some(vec![Set::Range(9, 9), Set::Range(32, 32)]),
        "CNTRL" => some(vec![Set::Range(0, 31), Set::Range(127, 127)]),
        "XDIGIT" => some(vec![Set::Digit, Set::Range(65, 70), Set::Range(97, 102)]),
        "SPACE" => Set::Space,
        "L1" => Set::Range(0, 255),
        "ALL" => Set::Range(0, 0x10_ffff),
        _ => letters::kinds(is.unwrap_or(name))
            .map(Set::Kinds)
            .or_else(|| script(is.unwrap_or(name)))
            .ok_or_else(unknown)?,
    })
}

impl Pattern {
    pub fn new(text: &[u16], flags: u32) -> Read<Self> {
        let mut reader = Reader {
            text,
            at: 0,
            flags,
            groups: 1,
            names: vec![],
            depth: 0,
        };
        let node = if flags & LITERAL != 0 {
            Node::Row(
                text.iter()
                    .map(|&u| letter(u.into(), flags & CASE != 0))
                    .collect(),
            )
        } else {
            // With the place where it went wrong before the words.
            let whole = reader
                .either()
                .and_then(|node| match reader.at < text.len() {
                    true => Err("Unmatched closing ')'".into()),
                    false => Ok(node),
                });
            whole.map_err(|text| format!("{}:{text}", reader.at as i64 - 1))?
        };
        let mut pattern = Self {
            steps: vec![],
            groups: reader.groups,
            names: reader.names,
            marks: 0,
            least: node.width().0,
        };
        pattern.write(&node)?;
        pattern.add(Step::Done)?;
        Ok(pattern)
    }

    pub fn groups(&self) -> usize {
        self.groups - 1
    }

    pub fn named(&self, name: &str) -> Option<usize> {
        self.names.iter().find(|n| n.0 == name).map(|n| n.1)
    }

    /// The groups that have a name.
    pub fn names(&self) -> &[(String, usize)] {
        &self.names
    }

    pub fn size(&self) -> usize {
        self.steps.len() * size_of::<Step>()
    }

    fn add(&mut self, step: Step) -> Read<usize> {
        if self.steps.len() >= MOST {
            return Err("The pattern is too large".into());
        }
        self.steps.push(step);
        Ok(self.steps.len() - 1)
    }

    fn write(&mut self, node: &Node) -> Read<()> {
        match node {
            Node::Empty => (),
            Node::Unit(unit, case) => drop(self.add(Step::Unit(*unit, *case))?),
            Node::Set(set, case) => drop(self.add(Step::Set(set.clone(), *case))?),
            Node::Start(lines) => drop(self.add(Step::Start(*lines))?),
            Node::End(lines) => drop(self.add(Step::End(*lines))?),
            Node::Finish => drop(self.add(Step::Finish)?),
            Node::Begin => drop(self.add(Step::Begin)?),
            Node::Border(is) => drop(self.add(Step::Border(*is))?),
            Node::Back(group, case) => drop(self.add(Step::Back(*group, *case))?),
            Node::Row(nodes) => {
                for node in nodes {
                    self.write(node)?;
                }
            }
            Node::Group(None, node) => self.write(node)?,
            Node::Group(Some(number), node) => {
                self.add(Step::Save(2 * number))?;
                self.write(node)?;
                self.add(Step::Save(2 * number + 1))?;
            }
            Node::Either(ways) => {
                let mut ends = vec![];
                for (i, way) in ways.iter().enumerate() {
                    if i + 1 == ways.len() {
                        self.write(way)?;
                        break;
                    }
                    let split = self.add(Step::Split(0, 0))?;
                    self.write(way)?;
                    ends.push(self.add(Step::Jump(0))?);
                    self.steps[split] = Step::Split(split + 1, self.steps.len());
                }
                for end in ends {
                    self.steps[end] = Step::Jump(self.steps.len());
                }
            }
            Node::Repeat(node, least, most, greed) => {
                if *greed == Greed::Whole {
                    let again = Node::Repeat(node.clone(), *least, *most, Greed::Most);
                    return self.inside(Kind::Whole, &again);
                }
                self.repeat(node, *least, *most, *greed == Greed::Least)?;
            }
            Node::Look(node, behind, not) => {
                let kind = if *behind {
                    {
                        let (least, most) = node.width();
                        Kind::Behind(*not, least, most)
                    }
                } else {
                    Kind::Ahead(*not)
                };
                self.inside(kind, node)?;
            }
            Node::Whole(node) => self.inside(Kind::Whole, node)?,
        }
        Ok(())
    }

    fn inside(&mut self, kind: Kind, node: &Node) -> Read<()> {
        let start = self.add(Step::Inside(kind, 0))?;
        self.write(node)?;
        self.add(Step::Done)?;
        self.steps[start] = Step::Inside(kind, self.steps.len());
        Ok(())
    }

    fn repeat(&mut self, node: &Node, least: u32, most: Option<u32>, lazy: bool) -> Read<()> {
        let way = |a, b| {
            if lazy {
                Step::Split(b, a)
            } else {
                Step::Split(a, b)
            }
        };
        for _ in 0..least {
            self.write(node)?;
        }
        let Some(most) = most else {
            let mark = self.marks;
            self.marks += 1;
            let start = self.add(Step::Split(0, 0))?;
            self.add(Step::Mark(mark))?;
            self.write(node)?;
            self.add(Step::Moved(mark))?;
            self.add(Step::Jump(start))?;
            self.steps[start] = way(start + 1, self.steps.len());
            return Ok(());
        };
        let mut starts = vec![];
        for _ in least..most {
            starts.push(self.add(Step::Split(0, 0))?);
            self.write(node)?;
        }
        for start in starts {
            self.steps[start] = way(start + 1, self.steps.len());
        }
        Ok(())
    }

    /// Looks for the pattern in a part of a text. `mode` is 0 to find it anywhere from `from` on, 1 if
    /// it must be all of the part, and 2 if it must begin at its start. `LOOKS_OUT` and `FREE` may be
    /// added to it. An error means that it took too long.
    pub fn search(
        &self,
        text: &[u16],
        from: usize,
        area: std::ops::Range<usize>,
        mode: u32,
        steps: &mut u64,
    ) -> Result<Found, ()> {
        let (looks_out, free) = (mode & LOOKS_OUT != 0, mode & FREE != 0);
        let mode = mode & 3;
        let first = if mode == 0 { from } else { area.start };
        // What begins with `^` fits at one place at most. Everything else is looked for as long as there
        // is still enough to read.
        let once = matches!(self.steps.first(), Some(Step::Start(false)));
        let last = match mode {
            0 if once => first + 1,
            0 => (area.end + 1).saturating_sub(self.least),
            _ => area.start + 1,
        };
        let mut run = Run {
            pattern: self,
            text,
            start: area.start,
            end: area.end,
            edges: if free { 0..text.len() } else { area.clone() },
            looks_out,
            first,
            hit: false,
            need: false,
            saves: vec![None; self.groups * 2],
            marks: vec![usize::MAX; self.marks],
            steps,
            full: mode == 1,
        };
        for at in first..last {
            // Most places do not even have the right first letter.
            if let Some(Step::Unit(unit, false)) = self.steps.first()
                && run.unit(at) != Some(*unit)
            {
                *run.steps += 1;
                continue;
            }
            run.saves.fill(None);
            if let Some(end) = run.go(0, at, 0, None)? {
                run.saves[0] = Some(at);
                run.saves[1] = Some(end);
                return Ok(Found {
                    groups: Some(run.saves),
                    hit: run.hit,
                    need: run.need,
                });
            }
        }
        Ok(Found {
            groups: None,
            hit: run.hit || mode == 0 && !once,
            need: run.need,
        })
    }
}

/// What is before and behind the part may be looked at, though not taken.
pub(crate) const LOOKS_OUT: u32 = 4;
/// The ends of the part are not the ends of the text.
pub(crate) const FREE: u32 = 8;

/// What a search says.
pub(crate) struct Found {
    /// Where each group begins and ends, if the pattern was found.
    pub groups: Option<Vec<Option<usize>>>,
    /// It looked for more than there was, so more text could change what it says.
    pub hit: bool,
    /// It only fits because the text ends there.
    pub need: bool,
}

struct Run<'a> {
    pattern: &'a Pattern,
    text: &'a [u16],
    /// What can be read now, and what `^` and `$` take for the ends.
    start: usize,
    end: usize,
    edges: std::ops::Range<usize>,
    looks_out: bool,
    hit: bool,
    need: bool,
    first: usize,
    saves: Vec<Option<usize>>,
    marks: Vec<usize>,
    steps: &'a mut u64,
    full: bool,
}

/// Something to come back to, or to put back on the way.
enum Back {
    Try(usize, usize),
    Save(usize, Option<usize>),
    Mark(usize, usize),
}

impl Run<'_> {
    fn unit(&mut self, at: usize) -> Option<u16> {
        if at < self.end {
            return Some(self.text[at]);
        }
        self.hit = true;
        None
    }

    /// Runs until `Done` and returns where that was. `depth` is how many of these are in each other,
    /// which is never more than groups in the pattern. `to` is where it has to end, if that is known.
    fn go(
        &mut self,
        pc: usize,
        at: usize,
        depth: usize,
        to: Option<usize>,
    ) -> Result<Option<usize>, ()> {
        let steps = &self.pattern.steps;
        let (mut pc, mut at) = (pc, at);
        let mut backs: Vec<Back> = vec![];
        loop {
            *self.steps += 1;
            if *self.steps > PATIENCE || backs.len() > 2_000_000 {
                return Err(());
            }
            let fits = match &steps[pc] {
                Step::Unit(unit, case) => match self.unit(at) {
                    Some(u) if u == *unit || *case && fold(u) == *unit => {
                        at += 1;
                        true
                    }
                    _ => false,
                },
                Step::Set(set, case) => match self.point(at) {
                    Some((c, width))
                        if if *case {
                            set.has_any_case(c)
                        } else {
                            set.has(c)
                        } =>
                    {
                        at += width;
                        true
                    }
                    _ => false,
                },
                Step::Split(a, b) => {
                    backs.push(Back::Try(*b, at));
                    pc = *a;
                    continue;
                }
                Step::Jump(to) => {
                    pc = *to;
                    continue;
                }
                Step::Save(slot) => {
                    backs.push(Back::Save(*slot, self.saves[*slot]));
                    self.saves[*slot] = Some(at);
                    true
                }
                Step::Mark(mark) => {
                    backs.push(Back::Mark(*mark, self.marks[*mark]));
                    self.marks[*mark] = at;
                    true
                }
                Step::Moved(mark) => self.marks[*mark] != at,
                Step::Start(lines) => {
                    let end = self.edges.end;
                    self.hit |= *lines && at == end;
                    at == self.edges.start || *lines && at < end && self.text[at - 1] == 10
                }
                Step::End(lines) => {
                    let rest = &self.text[at..self.edges.end.max(at)];
                    let last = matches!(rest, [] | [10] | [13, 10]);
                    let line = *lines && !rest.is_empty() && matches!(rest[0], 10 | 13);
                    self.hit |= last && !line;
                    self.need |= last && !line;
                    last || line
                }
                Step::Finish => {
                    let last = at == self.edges.end;
                    self.hit |= last;
                    last
                }
                Step::Begin => at == self.first,
                Step::Border(is) => {
                    let (start, end) = match self.looks_out {
                        true => (0, self.text.len()),
                        false => (self.start, self.end),
                    };
                    let word = |i: usize| {
                        let c = self.text[i].into();
                        i < end && (Set::Word.has(c) || Set::Letter.has(c))
                    };
                    self.hit |= at >= end;
                    self.need |= at >= end;
                    ((at > start && word(at - 1)) != (at < end && word(at))) == *is
                }
                Step::Back(group, case) => {
                    let known = self.saves.get(2 * group).copied().flatten();
                    let end = self.saves.get(2 * group + 1).copied().flatten();
                    match (known, end) {
                        (Some(from), Some(to)) if from <= to => {
                            let part = &self.text[from..to];
                            let rest = self.text[at..self.end].get(..part.len());
                            self.hit |= rest.is_none();
                            let same = rest.is_some_and(|rest| {
                                rest == part
                                    || *case
                                        && rest.iter().zip(part).all(|(&a, &b)| fold(a) == fold(b))
                            });
                            at += if same { part.len() } else { 0 };
                            same
                        }
                        _ => false,
                    }
                }
                Step::Inside(kind, end) => match self.within(*kind, pc + 1, at, depth)? {
                    Some(to) => {
                        at = to;
                        pc = *end;
                        continue;
                    }
                    None => false,
                },
                Step::Done => {
                    let to = to.or((depth == 0 && self.full).then_some(self.end));
                    if to.is_none_or(|to| to == at) {
                        return Ok(Some(at));
                    }
                    false
                }
            };
            if fits {
                pc += 1;
                continue;
            }
            loop {
                match backs.pop() {
                    Some(Back::Try(to, place)) => {
                        (pc, at) = (to, place);
                        break;
                    }
                    Some(Back::Save(slot, old)) => self.saves[slot] = old,
                    Some(Back::Mark(mark, old)) => self.marks[mark] = old,
                    None => return Ok(None),
                }
            }
        }
    }

    /// Runs a part by itself. Returns where it goes on.
    fn within(
        &mut self,
        kind: Kind,
        pc: usize,
        at: usize,
        depth: usize,
    ) -> Result<Option<usize>, ()> {
        if kind == Kind::Whole {
            return self.go(pc, at, depth + 1, None);
        }
        let saves = self.saves.clone();
        let inside = (self.start, self.end);
        if self.looks_out {
            (self.start, self.end) = (0, self.text.len());
        }
        let (found, not) = match kind {
            Kind::Whole => unreachable!(),
            Kind::Ahead(not) => {
                // What must not come could still come.
                self.need |= not && at >= self.end;
                (self.go(pc, at, depth + 1, None)?.is_some(), not)
            }
            Kind::Behind(not, least, most) => {
                let mut found = false;
                let first = self.start.max(at.saturating_sub(most));
                let last = at.checked_sub(least).map_or(0, |last| last + 1);
                for from in (first..last).rev() {
                    if self.go(pc, from, depth + 1, Some(at))?.is_some() {
                        found = true;
                        break;
                    }
                }
                (found, not)
            }
        };
        (self.start, self.end) = inside;
        if not || !found {
            self.saves = saves;
        }
        Ok((found != not).then_some(at))
    }

    fn point(&mut self, at: usize) -> Option<(u32, usize)> {
        let first = self.unit(at)?;
        if let (0xd800..0xdc00, Some(&second @ 0xdc00..0xe000)) =
            (first, self.text[..self.end].get(at + 1))
        {
            let c = 0x10000 + ((u32::from(first) - 0xd800) << 10) + u32::from(second) - 0xdc00;
            return Some((c, 2));
        }
        Some((first.into(), 1))
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    fn find(pattern: &str, flags: u32, text: &str) -> Option<Vec<String>> {
        let units = |t: &str| t.encode_utf16().collect::<Vec<_>>();
        let pattern = Pattern::new(&units(pattern), flags).unwrap();
        let text = units(text);
        let found = pattern
            .search(&text, 0, 0..text.len(), 0, &mut 0)
            .unwrap()
            .groups?;
        let part = |g: &[Option<usize>]| match g {
            [Some(a), Some(b)] => String::from_utf16_lossy(&text[*a..*b]),
            _ => "-".into(),
        };
        Some(found.chunks(2).map(part).collect())
    }

    #[test]
    fn what_is_behind_is_found_quickly() {
        let text = "[a](b) ".repeat(20_000);
        let units: Vec<u16> = text.encode_utf16().collect();
        let pattern: Vec<u16> = r"(?<!`)\[(.+?)\]\(date: ?(\d+)\)(?!`)"
            .encode_utf16()
            .collect();
        let pattern = Pattern::new(&pattern, 0).unwrap();
        let mut steps = 0;
        let found = pattern.search(&units[..700], 0, 0..700, 0, &mut steps);
        assert!(found.unwrap().groups.is_none());
        assert!(steps < 1_000_000, "{steps}");
        assert_eq!(find("(?<=ab?c*)x", 0, "zx abccx").unwrap(), ["x"]);
        assert_eq!(find("(?<!ab|c)x", 0, "abx cx dx").unwrap(), ["x"]);
        assert!(find("(?<=aaa)x", 0, "aax").is_none());
    }

    #[test]
    fn patterns() {
        for (pattern, flags, text, groups) in [
            ("a[0-9]+b?", 0, "xxa123b", &["a123b"][..]),
            ("(\\d+)-(\\w*)", 0, "no 12-ab!", &["12-ab", "12", "ab"]),
            ("(a|b)*?c", 0, "abac", &["abac", "a"]),
            ("^\\s*$", LINES, "x\n  \ny", &["  "]),
            ("(?i)HeLLo", 0, "say hello", &["hello"]),
            (
                "(?<y>\\d{4})-\\k<y>",
                0,
                "1999-2000 2001-2001",
                &["2001-2001", "2001"],
            ),
            ("(?<=\\$)\\d+(?!\\d|%)", 0, "$45% $67", &["67"]),
            ("[a-z&&[^aeiou]]+", 0, "aeixyz", &["xyz"]),
            ("(x+x+)+y", 0, "xxxxy", &["xxxxy", "xxxx"]),
            ("a*+b", 0, "aaab", &["aaab"]),
            ("\\Qa.b\\E", 0, "axb a.b", &["a.b"]),
            ("(a)|(b)", 0, "b", &["b", "-", "b"]),
            ("\\bcat\\b", 0, "concat cat", &["cat"]),
            (".", 0, "😀", &["😀"]),
            ("()*x", 0, "x", &["x", "-"]),
        ] {
            let found = find(pattern, flags, text).unwrap_or_default();
            assert_eq!(found, groups, "{pattern}");
        }
        assert!(find("a+b", 0, "aaac").is_none());
    }

    #[test]
    fn nothing_takes_forever() {
        let units: Vec<u16> = "(x+x+)+y".encode_utf16().collect();
        let pattern = Pattern::new(&units, 0).unwrap();
        let text = vec![120; 200];
        assert!(pattern.search(&text, 0, 0..200, 0, &mut 0).is_err());
        for bad in [
            "(",
            "[a",
            "a{2",
            "*",
            "\\",
            "(?<n",
            "a{9999}{9999}",
            "\\p{Nope}",
        ] {
            let units: Vec<u16> = bad.encode_utf16().collect();
            assert!(Pattern::new(&units, 0).is_err(), "{bad}");
        }
        let deep: Vec<u16> = "(".repeat(5000).encode_utf16().collect();
        assert!(Pattern::new(&deep, 0).is_err());
    }

    #[test]
    fn broken_patterns_are_refused_and_nothing_else() {
        let signs: Vec<char> = "ab(?<n>)[^-]{2,}|*+\\QEdpkuxbBAzZ0#$.!:=&&"
            .chars()
            .collect();
        let text: Vec<u16> = "ab2 b#a".encode_utf16().collect();
        let mut state = 7u32;
        let mut next = || {
            state = state.wrapping_mul(1_103_515_245).wrapping_add(12345);
            (state >> 16) as usize
        };
        for _ in 0..50_000 {
            let units: Vec<u16> = (0..next() % 9)
                .map(|_| signs[next() % signs.len()] as u16)
                .collect();
            if let Ok(pattern) = Pattern::new(&units, 0) {
                let _ = pattern.search(&text, 0, 0..text.len(), 0, &mut 0);
            }
        }
    }
}
