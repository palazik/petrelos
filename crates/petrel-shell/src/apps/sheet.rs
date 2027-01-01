// SPDX-License-Identifier: GPL-3.0-or-later
//! A long text that can be written in. Only the paragraph that changes is broken into lines again, and
//! only the lines that are seen are drawn, so it stays quick however long it is.

use std::borrow::Cow;
use std::cmp::Ordering;
use std::collections::HashMap;

use petrel_render::{Align, Look, Painter, Rect};

use crate::marking::{About, Lens, Text, closest};
use crate::ui::{Id, Key, Ui, id, nth};
use crate::writing::{End, word};
use crate::{HEIGHT, REGULAR, WIDTH};

const SIZE: f32 = 16.0;
const LINE: f32 = 24.0;
const LEFT: f32 = 24.0;
const WIDE: f32 = WIDTH - LEFT * 2.0;
/// Letters are set a little looser than they are measured.
const LOOSE: f32 = 0.0028 * SIZE;

/// A paragraph, and a place in it in bytes.
type Place = (usize, usize);

#[derive(Default)]
struct Paragraph {
    text: String,
    /// Where each line begins and ends, in bytes.
    lines: Vec<(usize, usize)>,
}

#[derive(Default)]
pub(super) struct Sheet {
    paragraphs: Vec<Paragraph>,
    /// The paragraph, and the place in it in bytes.
    cursor: (usize, usize),
    /// Where the selection began. It reaches to the cursor.
    anchor: Option<(usize, usize)>,
    /// The word that a finger holds.
    held: Option<(Place, Place)>,
    /// Where the first line was drawn.
    top: f32,
    /// How much is written, in bytes.
    long: usize,
    /// How wide each letter is.
    widths: HashMap<char, f32>,
}

/// Breaks a paragraph after spaces, or anywhere in a word that is longer than a line.
fn lines(text: &str, mut wide: impl FnMut(char) -> f32) -> Vec<(usize, usize)> {
    let mut lines = Vec::new();
    let (mut from, mut used) = (0, 0.0);
    // The last place to break at, and how much of the line was used there.
    let mut space: Option<(usize, f32)> = None;
    for (i, c) in text.char_indices() {
        let w = wide(c);
        while used + w > WIDE && c != ' ' && i > from {
            let (at, before) = space.take().unwrap_or((i, used));
            lines.push((from, at));
            from = at;
            used -= before;
        }
        used += w;
        if c == ' ' {
            space = Some((i + 1, used));
        }
    }
    lines.push((from, text.len()));
    lines
}

/// A line without signs that have no shape.
fn shown(text: &str) -> Cow<'_, str> {
    if !text.contains(char::is_control) {
        return text.into();
    }
    let text = text.replace('\t', "    ");
    text.replace(char::is_control, "").into()
}

fn spread(p: &mut Painter, text: &str) -> f32 {
    let text = shown(text);
    p.width(&text, SIZE, REGULAR) + text.chars().count() as f32 * LOOSE
}

impl Sheet {
    pub fn new(text: &str) -> Self {
        let paragraphs = text.split('\n').map(|text| Paragraph {
            text: text.to_owned(),
            lines: Vec::new(),
        });
        Self {
            paragraphs: paragraphs.collect(),
            cursor: (0, 0),
            anchor: None,
            held: None,
            top: 0.0,
            long: text.len(),
            widths: HashMap::new(),
        }
    }

    pub fn text(&self) -> String {
        let texts: Vec<&str> = self.paragraphs.iter().map(|p| p.text.as_str()).collect();
        texts.join("\n")
    }

    /// In bytes.
    pub fn long(&self) -> usize {
        self.long
    }

    /// Where the selection begins and ends, if there is one.
    fn selection(&self) -> Option<(Place, Place)> {
        let anchor = self.anchor.filter(|&anchor| anchor != self.cursor)?;
        Some((anchor.min(self.cursor), anchor.max(self.cursor)))
    }

    pub fn selected(&self) -> String {
        let Some((from, to)) = self.selection() else {
            return String::new();
        };
        let mut all = String::new();
        for at in from.0..=to.0 {
            let text = &self.paragraphs[at].text;
            let start = if at == from.0 { from.1 } else { 0 };
            let end = if at == to.0 { to.1 } else { text.len() };
            all.push_str(&text[start..end]);
            if at < to.0 {
                all.push('\n');
            }
        }
        all
    }

    /// Puts something in the place of what is selected, or at the cursor.
    pub fn put(&mut self, new: &str) {
        let (from, to) = self.selection().unwrap_or((self.cursor, self.cursor));
        self.long = self.long + new.len() - self.selected().len();
        self.anchor = None;
        let end = self.paragraphs[to.0].text.split_off(to.1);
        self.paragraphs.drain(from.0 + 1..=to.0);
        let first = &mut self.paragraphs[from.0];
        first.text.truncate(from.1);
        first.lines.clear();
        let mut parts = new.split('\n');
        first.text.push_str(parts.next().unwrap_or_default());
        let more = parts.map(|text| Paragraph {
            text: text.to_owned(),
            lines: Vec::new(),
        });
        let mut more: Vec<_> = more.collect();
        let at = from.0 + more.len();
        let last = more.last_mut().unwrap_or(first);
        self.cursor = (at, last.text.len());
        last.text.push_str(&end);
        self.paragraphs.splice(from.0 + 1..from.0 + 1, more);
    }

    /// The place before the cursor, and the one after it.
    fn around(&self) -> (Place, Place) {
        let (at, byte) = self.cursor;
        let text = &self.paragraphs[at].text;
        let before = match text[..byte].chars().next_back() {
            Some(c) => (at, byte - c.len_utf8()),
            None if at > 0 => (at - 1, self.paragraphs[at - 1].text.len()),
            None => (at, byte),
        };
        let after = match text[byte..].chars().next() {
            Some(c) => (at, byte + c.len_utf8()),
            None if at + 1 < self.paragraphs.len() => (at + 1, 0),
            None => (at, byte),
        };
        (before, after)
    }

    /// True if the text changed.
    pub fn press(&mut self, key: Key) -> bool {
        let selection = self.selection();
        let (before, after) = self.around();
        match key {
            Key::Enter => self.put("\n"),
            Key::Char(c) => self.put(c.encode_utf8(&mut [0; 4])),
            Key::Delete => {
                if selection.is_none() {
                    self.anchor = Some(before);
                }
                let some = self.selection().is_some();
                self.put("");
                return some;
            }
            Key::Left => {
                self.cursor = selection.map_or(before, |(from, _)| from);
                self.anchor = None;
                return false;
            }
            Key::Right => {
                self.cursor = selection.map_or(after, |(_, to)| to);
                self.anchor = None;
                return false;
            }
            Key::All => {
                let last = self.paragraphs.len() - 1;
                self.cursor = (last, self.paragraphs[last].text.len());
                self.anchor = Some((0, 0));
                return false;
            }
            Key::Copy | Key::Cut | Key::Paste | Key::Undo | Key::Redo => return false,
        }
        true
    }

    /// Breaks into lines what has none yet. Returns how many there are.
    fn arrange(&mut self, p: &mut Painter) -> usize {
        let widths = &mut self.widths;
        let mut count = 0;
        for paragraph in &mut self.paragraphs {
            if paragraph.lines.is_empty() {
                paragraph.lines = lines(&paragraph.text, |c| {
                    *widths.entry(c).or_insert_with(|| {
                        let mut buffer = [0; 4];
                        spread(p, c.encode_utf8(&mut buffer))
                    })
                });
            }
            count += paragraph.lines.len();
        }
        count
    }

    /// Draws the lines that can be seen on a page, below `top`. With `field` it can be written in.
    /// `moved` tells that the cursor shall be brought into view. Returns how tall all of it is.
    pub fn show(&mut self, ui: &mut Ui, page: Id, top: f32, field: Option<Id>, moved: bool) -> f32 {
        let tall = self.arrange(ui.p) as f32 * LINE;
        let ink = ui.theme.ink;
        let offset = ui.scrolled(page);
        let seen = (offset - LINE, offset + HEIGHT);
        self.top = top;
        let area = Rect::new(0.0, top - 10.0, WIDTH, tall.max(500.0) + 70.0);
        let mut moved = moved;
        if let Some(field) = field {
            let mut held = self.held.take();
            moved |= ui.touch_text(field, area, self, &mut held);
            self.held = held;
        }
        let writes = field.is_some_and(|field| ui.focused(field));
        let selection = self.selection().filter(|_| writes);
        let light = ui.mark_color();
        let mut y = top;
        let mut caret = None;
        for (i, paragraph) in self.paragraphs.iter().enumerate() {
            let own = self.cursor.0 == i;
            let end = y + paragraph.lines.len() as f32 * LINE;
            if !own && (end < seen.0 || y > seen.1) {
                y = end;
                continue;
            }
            let on = paragraph.lines.iter().rposition(|l| l.0 <= self.cursor.1);
            for (n, &(from, to)) in paragraph.lines.iter().enumerate() {
                if own && on == Some(n) {
                    caret = Some((spread(ui.p, &paragraph.text[from..self.cursor.1]), y));
                }
                if y > seen.0 && y < seen.1 {
                    if let Some((a, b)) =
                        lit(selection, i, (from, to), n + 1 == paragraph.lines.len())
                    {
                        let x = LEFT + spread(ui.p, &paragraph.text[from..a]);
                        let more = if b > to { 5.0 } else { 0.0 };
                        let end = LEFT + spread(ui.p, &paragraph.text[from..b.min(to)]) + more;
                        let r = Rect::new(x, y, end - x, LINE);
                        ui.p.shape(r, Look::paint(light, 4.0_f32.min(r.w / 2.0)));
                    }
                    let text = shown(&paragraph.text[from..to]);
                    let base = y + 17.5;
                    ui.p.text(LEFT, base, &text, SIZE, REGULAR, ink, Align::Left);
                }
                y += LINE;
            }
        }
        if let (Some(field), Some((x, y))) = (field, caret)
            && ui.focused(field)
        {
            // It glides to where the next letter will be.
            let x = ui.to(id("sheet x"), LEFT + x, 0.09, 1.0);
            let glided = ui.to(nth(id("sheet x"), 1), y, 0.12, 1.0);
            if selection.is_none() {
                let r = Rect::new(x - 0.6, glided + 1.5, 2.2, LINE - 3.0);
                ui.p.shape(r, Look::paint(ui.theme.accent, 1.1));
            }
            let held = ui.memory.marking.held();
            let anchor = self.anchor.and(selection).and(self.anchor);
            let spot = anchor.map(|anchor| self.spot(ui.p, anchor));
            if moved {
                let eye = spot
                    .filter(|_| held == Some(End::Anchor))
                    .map_or(y, |spot| spot.1);
                ui.scroll_into_view(page, eye, eye + LINE);
            }
            let about = About {
                secret: false,
                reads: false,
                empty: self.long == 0,
                all: self.selection() == Some(((0, 0), self.end())),
            };
            let cursor = self.spot(ui.p, self.cursor);
            ui.mark_text(field, area, (cursor, spot, LINE), about, |ui, end| {
                let at = anchor.filter(|_| end == End::Anchor).unwrap_or(self.cursor);
                self.lens(ui.p, at)
            });
        }
        tall
    }

    fn end(&self) -> Place {
        let last = self.paragraphs.len() - 1;
        (last, self.paragraphs[last].text.len())
    }

    /// The line that a place is in: its number in the paragraph, and where it begins and ends.
    fn line(&self, at: Place) -> (usize, (usize, usize)) {
        let lines = &self.paragraphs[at.0].lines;
        let n = lines.iter().rposition(|line| line.0 <= at.1);
        let n = n.unwrap_or_default();
        (n, lines.get(n).copied().unwrap_or_default())
    }

    /// The left edge of a place, and the top of its line.
    fn spot(&self, p: &mut Painter, at: Place) -> (f32, f32) {
        let before = self.paragraphs[..at.0].iter();
        let before: usize = before.map(|paragraph| paragraph.lines.len()).sum();
        let (n, (from, _)) = self.line(at);
        let x = LEFT + spread(p, &self.paragraphs[at.0].text[from..at.1]);
        (x, self.top + (before + n) as f32 * LINE)
    }

    fn lens(&self, p: &mut Painter, at: Place) -> Lens {
        let (_, (from, to)) = self.line(at);
        let text = &self.paragraphs[at.0].text;
        let (a, b) = self.selection().unwrap_or((at, at));
        let mut along = |place: Place| {
            let end = match place.0.cmp(&at.0) {
                Ordering::Less => from,
                Ordering::Equal => place.1.clamp(from, to),
                Ordering::Greater => to,
            };
            spread(p, &text[from..end])
        };
        Lens {
            at: along(at),
            light: (along(a), along(b)),
            text: shown(&text[from..to]).into_owned(),
            size: SIZE,
        }
    }
}

/// The part of a line that is selected. It reaches past the end if the next paragraph is, too.
fn lit(
    selection: Option<(Place, Place)>,
    paragraph: usize,
    (from, to): (usize, usize),
    last: bool,
) -> Option<(usize, usize)> {
    let (a, b) = selection?;
    if paragraph < a.0 || paragraph > b.0 {
        return None;
    }
    let start = if paragraph == a.0 {
        a.1.max(from)
    } else {
        from
    };
    let end = match paragraph < b.0 {
        true if last => to + 1,
        true => to,
        false => b.1.min(to),
    };
    (end > start).then_some((start, end))
}

impl Text for Sheet {
    type Place = Place;

    fn nearest(&mut self, p: &mut Painter, x: f32, y: f32) -> Place {
        let mut line = ((y - self.top) / LINE).max(0.0) as usize;
        let last = self.paragraphs.len() - 1;
        for (i, paragraph) in self.paragraphs.iter().enumerate() {
            let count = paragraph.lines.len();
            if line >= count && i < last {
                line -= count;
                continue;
            }
            let Some(&(from, to)) = paragraph.lines.get(line.min(count.saturating_sub(1))) else {
                return (i, 0);
            };
            let text = &paragraph.text[from..to];
            return (i, from + closest(text, x - LEFT, |text| spread(p, text)));
        }
        self.cursor
    }

    fn word(&self, at: Place) -> (Place, Place) {
        let (from, to) = word(&self.paragraphs[at.0].text, at.1);
        ((at.0, from), (at.0, to))
    }

    fn ends(&self) -> (Place, Option<Place>) {
        (self.cursor, self.selection().and(self.anchor))
    }

    fn set(&mut self, cursor: Place, anchor: Option<Place>) {
        (self.cursor, self.anchor) = (cursor, anchor);
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn writing_over_lines() {
        let mut sheet = Sheet::new("ab\n\ncd");
        for key in [Key::Right, Key::Right, Key::Right, Key::Right, Key::Right] {
            assert!(!sheet.press(key));
        }
        assert_eq!(sheet.cursor, (2, 1));
        assert!(sheet.press(Key::Enter));
        assert!(sheet.press(Key::Char('é')));
        assert_eq!(sheet.text(), "ab\n\nc\néd");
        for _ in 0..4 {
            assert!(sheet.press(Key::Delete));
        }
        assert_eq!((sheet.text().as_str(), sheet.cursor), ("ab\nd", (1, 0)));
        assert_eq!(sheet.long(), sheet.text().len());
        for _ in 0..3 {
            sheet.press(Key::Delete);
        }
        assert!(!sheet.press(Key::Delete));
        assert_eq!((sheet.text().as_str(), sheet.long()), ("d", 1));
        sheet.press(Key::Left);
        assert_eq!(sheet.cursor, (0, 0));
    }

    #[test]
    fn what_is_selected_goes_over_paragraphs() {
        let mut sheet = Sheet::new("one two\nthree\n\nfour");
        sheet.set((3, 2), Some((0, 4)));
        assert_eq!(sheet.selected(), "two\nthree\n\nfo");
        sheet.put("x\ny");
        assert_eq!(
            (sheet.text().as_str(), sheet.cursor),
            ("one x\nyur", (1, 1))
        );
        assert_eq!(sheet.long(), sheet.text().len());
        sheet.press(Key::All);
        assert_eq!(sheet.selected(), "one x\nyur");
        assert!(sheet.press(Key::Delete));
        assert_eq!((sheet.text().as_str(), sheet.long()), ("", 0));
        let all = Some(((0, 4), (2, 1)));
        assert_eq!(lit(all, 0, (0, 4), false), None);
        assert_eq!(lit(all, 0, (4, 7), true), Some((4, 8)));
        assert_eq!(lit(all, 1, (0, 3), false), Some((0, 3)));
        assert_eq!(lit(all, 2, (0, 5), true), Some((0, 1)));
    }

    #[test]
    fn lines_lose_nothing() {
        let parts = |text: &str| {
            let lines = lines(text, |_| WIDE / 8.0);
            let texts = lines.iter().map(|&(a, b)| text[a..b].to_owned());
            texts.collect::<Vec<_>>()
        };
        assert_eq!(parts("one two three"), ["one two ", "three"]);
        assert_eq!(parts(""), [""]);
        assert_eq!(parts("ab ccccccccccéé d"), ["ab ", "cccccccc", "ccéé d"]);
        assert_eq!(parts("12345678 12345678"), ["12345678 ", "12345678"]);
        let text = "x yy zzz ".repeat(40);
        assert_eq!(parts(&text).concat(), text);
    }

    #[test]
    fn signs_without_a_shape_are_left_out() {
        assert_eq!(shown("a\tb\r\u{7}"), "a    b");
        assert!(matches!(shown("plain"), Cow::Borrowed(_)));
    }
}
