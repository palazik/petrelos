// SPDX-License-Identifier: GPL-3.0-or-later
//! Text that somebody writes: where the next letter goes, what is selected, and what was there before.

use crate::ui::Key;

/// So many changes can be taken back, and so much text is kept for that in bytes.
const MOST: (usize, usize) = (400, 400_000);

/// One of the two ends of what is selected. Without a selection there is only the cursor.
#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub(crate) enum End {
    Cursor,
    Anchor,
}

/// Text with a place to write at, in bytes.
#[derive(Clone, Default)]
pub(crate) struct Writing {
    pub text: String,
    pub cursor: usize,
    /// Where the selection began. It reaches to the cursor.
    pub anchor: Option<usize>,
    /// How far a single line is moved aside, in points.
    pub shift: f32,
    /// The word that a finger holds.
    pub held: Option<(usize, usize)>,
    past: Vec<Change>,
    next: Vec<Change>,
}

/// Some text that took the place of another.
#[derive(Clone)]
struct Change {
    at: usize,
    old: String,
    new: String,
    /// It was typed letter by letter, so more can be added to it.
    typed: bool,
}

impl Change {
    fn size(&self) -> usize {
        self.old.len() + self.new.len()
    }

    /// Adds what was typed right after it or deleted right before it. What was typed is taken back word
    /// by word.
    fn takes(&mut self, more: &Self) -> bool {
        if !(self.typed && more.typed) {
            return false;
        }
        if more.old.is_empty() && more.at == self.at + self.new.len() && !self.new.is_empty() {
            let ended = self.new.ends_with(char::is_whitespace);
            if ended && !more.new.starts_with(char::is_whitespace) {
                return false;
            }
            self.new.push_str(&more.new);
            return true;
        }
        let deletes = self.new.is_empty() && more.new.is_empty();
        if deletes && more.at + more.old.len() == self.at {
            self.old.insert_str(0, &more.old);
            self.at = more.at;
            return true;
        }
        false
    }
}

fn is_letter(c: char) -> bool {
    c.is_alphanumeric() || matches!(c, '_' | '\'' | '’')
}

/// The word around a place in a text. Empty if there is none.
pub(crate) fn word(text: &str, at: usize) -> (usize, usize) {
    let before = text[..at].char_indices().rev();
    let from = before.take_while(|(_, c)| is_letter(*c)).last();
    let mut after = text[at..].char_indices();
    let to = after.find(|(_, c)| !is_letter(*c));
    (
        from.map_or(at, |(from, _)| from),
        to.map_or(text.len(), |(to, _)| at + to),
    )
}

impl Writing {
    /// With the cursor at the end.
    pub fn of(text: impl Into<String>) -> Self {
        let text = text.into();
        Self {
            cursor: text.len(),
            text,
            ..Self::default()
        }
    }

    fn before(&self) -> Option<usize> {
        let last = self.text[..self.cursor].chars().next_back()?;
        Some(self.cursor - last.len_utf8())
    }

    /// Where the selection begins and ends, if there is one.
    pub fn selection(&self) -> Option<(usize, usize)> {
        let anchor = self.anchor.filter(|&anchor| anchor != self.cursor)?;
        Some((anchor.min(self.cursor), anchor.max(self.cursor)))
    }

    pub fn selected(&self) -> &str {
        self.selection()
            .map_or("", |(from, to)| &self.text[from..to])
    }

    pub fn select(&mut self, from: usize, to: usize) {
        self.cursor = to;
        self.anchor = (from != to).then_some(from);
    }

    pub fn go(&mut self, to: usize) {
        self.select(to, to);
    }

    /// Puts something in the place of what is selected, or at the cursor.
    pub fn put(&mut self, new: &str) {
        self.replace(new, false);
    }

    fn replace(&mut self, new: &str, typed: bool) {
        let (from, to) = self.selection().unwrap_or((self.cursor, self.cursor));
        self.anchor = None;
        if from == to && new.is_empty() {
            return;
        }
        let change = Change {
            at: from,
            old: self.text[from..to].to_owned(),
            new: new.to_owned(),
            typed,
        };
        self.text.replace_range(from..to, new);
        self.cursor = from + new.len();
        self.next.clear();
        if !self.past.last_mut().is_some_and(|last| last.takes(&change)) {
            self.past.push(change);
        }
        let mut kept = self.past.iter().map(Change::size).sum::<usize>();
        while self.past.len() > MOST.0 || kept > MOST.1 {
            kept -= self.past.remove(0).size();
        }
    }

    pub fn press(&mut self, key: Key) {
        let selection = self.selection();
        match key {
            Key::Char(c) => self.replace(c.encode_utf8(&mut [0; 4]), true),
            Key::Enter => self.press(Key::Char('\n')),
            Key::Delete => {
                let before = self.before().unwrap_or(self.cursor);
                if selection.is_none() {
                    self.anchor = Some(before);
                }
                self.replace("", selection.is_none());
            }
            Key::Left => match selection {
                Some((from, _)) => self.go(from),
                None => self.go(self.before().unwrap_or(0)),
            },
            Key::Right => match selection {
                Some((_, to)) => self.go(to),
                None => {
                    let next = self.text[self.cursor..].chars().next();
                    self.go(self.cursor + next.map_or(0, char::len_utf8));
                }
            },
            Key::All => self.select(0, self.text.len()),
            Key::Undo => self.undo(),
            Key::Redo => self.redo(),
            // These need what was copied: see `Ui::write`.
            Key::Copy | Key::Cut | Key::Paste => {}
        }
    }

    pub fn can_undo(&self) -> bool {
        !self.past.is_empty()
    }

    pub fn can_redo(&self) -> bool {
        !self.next.is_empty()
    }

    fn undo(&mut self) {
        if let Some(change) = self.past.pop() {
            let end = change.at + change.new.len();
            self.text.replace_range(change.at..end, &change.old);
            self.go(change.at + change.old.len());
            self.next.push(change);
        }
    }

    fn redo(&mut self) {
        if let Some(change) = self.next.pop() {
            let end = change.at + change.old.len();
            self.text.replace_range(change.at..end, &change.new);
            self.go(change.at + change.new.len());
            // What is typed from now on is a change of its own.
            self.past.push(Change {
                typed: false,
                ..change
            });
        }
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    fn press(writing: &mut Writing, keys: &str) {
        for c in keys.chars() {
            writing.press(match c {
                '<' => Key::Left,
                '>' => Key::Right,
                '#' => Key::Delete,
                '-' => Key::Undo,
                '+' => Key::Redo,
                c => Key::Char(c),
            });
        }
    }

    #[test]
    fn writing() {
        let mut writing = Writing::default();
        press(&mut writing, "aéx<<b");
        assert_eq!(writing.text, "abéx");
        press(&mut writing, ">#");
        assert_eq!((writing.text.as_str(), writing.cursor), ("abx", 2));
        press(&mut writing, "#####");
        assert_eq!((writing.text.as_str(), writing.cursor), ("x", 0));
    }

    #[test]
    fn what_is_selected_is_replaced() {
        let mut writing = Writing::of("one two three");
        writing.select(4, 7);
        assert_eq!(writing.selected(), "two");
        writing.press(Key::Char('é'));
        assert_eq!((writing.text.as_str(), writing.cursor), ("one é three", 6));
        writing.select(6, 0);
        assert_eq!(writing.selection(), Some((0, 6)));
        writing.press(Key::Delete);
        assert_eq!((writing.text.as_str(), writing.cursor), (" three", 0));
        writing.press(Key::All);
        writing.press(Key::Right);
        assert_eq!((writing.selection(), writing.cursor), (None, 6));
        writing.select(1, 6);
        writing.put("four five");
        assert_eq!(writing.text, " four five");
    }

    #[test]
    fn words() {
        let text = "Don't go, Éric";
        for (at, found) in [(0, "Don't"), (3, "Don't"), (5, "Don't"), (7, "go")] {
            let (from, to) = word(text, at);
            assert_eq!(&text[from..to], found, "{at}");
        }
        assert_eq!(word(text, 9), (9, 9));
        assert_eq!(word(text, text.len()), (10, text.len()));
        assert_eq!(word("", 0), (0, 0));
    }

    #[test]
    fn changes_are_taken_back_word_by_word() {
        let mut writing = Writing::default();
        press(&mut writing, "one two");
        press(&mut writing, "-");
        assert_eq!(writing.text, "one ");
        press(&mut writing, "-");
        assert!(writing.text.is_empty() && !writing.can_undo());
        press(&mut writing, "-++++");
        assert_eq!((writing.text.as_str(), writing.cursor), ("one two", 7));
        assert!(!writing.can_redo());
        // Letters that were deleted one after the other come back together.
        press(&mut writing, "###-");
        assert_eq!((writing.text.as_str(), writing.cursor), ("one two", 7));
        // Whatever is written now is the only way on.
        press(&mut writing, "-!");
        assert_eq!(
            (writing.text.as_str(), writing.can_redo()),
            ("one !", false)
        );
        writing.press(Key::All);
        writing.put("new");
        press(&mut writing, "-");
        assert_eq!(writing.text, "one !");
    }

    #[test]
    fn what_is_kept_of_changes_is_limited() {
        let mut writing = Writing::default();
        for _ in 0..1000 {
            writing.put("ab");
        }
        assert_eq!(writing.past.len(), MOST.0);
        writing.put(&"x".repeat(MOST.1 + 1));
        assert!(!writing.can_undo());
        writing.press(Key::Undo);
        assert_eq!(writing.text.len(), 2000 + MOST.1 + 1);
    }

    /// Many random changes, each of which is taken back and made again.
    #[test]
    fn all_changes_can_be_taken_back() {
        let (mut writing, mut seed) = (Writing::of("Ünï cödé\nlines"), 7_u64);
        let first = writing.text.clone();
        let mut random = |below: usize| {
            seed = seed.wrapping_mul(6_364_136_223_846_793_005).wrapping_add(1);
            (seed >> 33) as usize % below
        };
        for _ in 0..300 {
            let ends: Vec<usize> = (0..=writing.text.len())
                .filter(|&at| writing.text.is_char_boundary(at))
                .collect();
            let (a, b) = (ends[random(ends.len())], ends[random(ends.len())]);
            match random(6) {
                0 => writing.select(a, b),
                1 => writing.put("é x"),
                2 => writing.press(Key::Delete),
                3 => writing.go(a),
                _ => writing.press(Key::Char(['a', 'ß', ' '][random(3)])),
            }
        }
        let last = writing.text.clone();
        while writing.can_undo() {
            writing.press(Key::Undo);
        }
        assert_eq!(writing.text, first);
        while writing.can_redo() {
            writing.press(Key::Redo);
        }
        assert_eq!(writing.text, last);
    }
}
