// SPDX-License-Identifier: GPL-3.0-or-later
//! Notes. They are kept in memory until PetrelOS restarts, and can be saved to Files as texts.

use std::path::PathBuf;

use petrel_render::{Align, Look, Painter, Rect, rgb};

use crate::apps::{App, NOTES};
use crate::files::{Contents, DOCUMENTS, FileAnswer, FileCommand, last};
use crate::keep::{fold, unfold};
use crate::ui::{Feel, Id, Key, Kind, Stack, Style, Ui, id, nth};
use crate::wifi::{fit, readable};
use crate::{BOLD, HEIGHT, MARGIN, MEDIUM, Phase, REGULAR, WIDTH, faded, icons, lerp, time};

const SIZE: f32 = 18.0;
const LINE: f32 = 27.0;
const LEFT: f32 = 28.0;
const WIDE: f32 = WIDTH - LEFT * 2.0;
const ROW: f32 = 88.0;
const TOP: f32 = 148.0;

/// Text with a place to write at, in bytes.
#[derive(Clone, Default)]
pub(crate) struct Writing {
    pub text: String,
    pub cursor: usize,
}

impl Writing {
    fn before(&self) -> Option<usize> {
        let last = self.text[..self.cursor].chars().next_back()?;
        Some(self.cursor - last.len_utf8())
    }

    pub fn press(&mut self, key: Key) {
        match key {
            Key::Char(c) => {
                self.text.insert(self.cursor, c);
                self.cursor += c.len_utf8();
            }
            Key::Enter => self.press(Key::Char('\n')),
            Key::Delete => {
                if let Some(before) = self.before() {
                    self.text.remove(before);
                    self.cursor = before;
                }
            }
            Key::Left => self.cursor = self.before().unwrap_or(0),
            Key::Right => {
                let next = self.text[self.cursor..].chars().next();
                self.cursor += next.map_or(0, char::len_utf8);
            }
        }
    }

    /// Where each line begins and ends, in bytes. Lines break after spaces.
    fn lines(&self, mut wide: impl FnMut(&str) -> f32) -> Vec<(usize, usize)> {
        let mut lines = Vec::new();
        let mut start = 0;
        for part in self.text.split('\n') {
            let end = start + part.len();
            let (mut from, mut at, mut used) = (start, start, 0.0);
            for word in part.split_inclusive(' ') {
                let long = wide(word);
                if used + wide(word.trim_end()) > WIDE && at > from {
                    lines.push((from, at));
                    (from, used) = (at, 0.0);
                }
                if wide(word.trim_end()) > WIDE {
                    // No line has room for it, so it breaks anywhere.
                    for (i, c) in word.char_indices() {
                        let long = wide(c.encode_utf8(&mut [0; 4]));
                        if used + long > WIDE && c != ' ' && at + i > from {
                            lines.push((from, at + i));
                            (from, used) = (at + i, 0.0);
                        }
                        used += long;
                    }
                    at += word.len();
                    continue;
                }
                at += word.len();
                used += long;
            }
            lines.push((from, end));
            start = end + 1;
        }
        lines
    }
}

struct Note {
    key: usize,
    writing: Writing,
    /// Local time of the last change.
    changed: Option<i64>,
    gone: bool,
    file: Saved,
}

/// The file that a note was saved to.
#[derive(Default)]
struct Saved {
    path: Option<PathBuf>,
    /// It has all that was written.
    whole: bool,
    /// The question whose answer it waits for.
    waits: Option<u64>,
    trouble: Option<String>,
}

/// What a text shall be called: like its first line.
fn file_name(text: &str) -> String {
    let line = text.lines().map(str::trim).find(|line| !line.is_empty());
    let name = readable(&line.unwrap_or_default().replace('/', "-"), 48);
    // One that begins with a dot is meant to be hidden.
    match name.trim_matches(['.', ' ']) {
        "" => "Note.txt".to_owned(),
        name => format!("{name}.txt"),
    }
}

#[derive(Clone, Copy, PartialEq, Eq)]
enum Page {
    List,
    Note(usize),
}

pub(crate) struct Notes {
    pages: Stack<Page>,
    notes: Vec<Note>,
    made: usize,
    step: Option<Option<Page>>,
    /// The note a finger pulls aside, and how far.
    pulled: Option<(usize, f32)>,
}

const FIELD: Id = id("field");

impl Notes {
    pub fn new() -> Self {
        Self {
            pages: Stack::new(Page::List),
            notes: Vec::new(),
            made: 0,
            step: None,
            pulled: None,
        }
    }

    fn list(&mut self, ui: &mut Ui) {
        ui.page(id("list"), "Notes", false, |ui| {
            let t = ui.theme;
            let mut y = TOP;
            let mut open = None;
            for i in 0..self.notes.len() {
                let note = &self.notes[i];
                let key = nth(id("note"), note.key);
                // Notes below close the gap, each with its own spring.
                let own = note.key;
                let there = f32::from(u8::from(!note.gone));
                let shown = ui.from(nth(key, 1), 0.0, there, 0.34, 0.92);
                let at = y;
                y += (ROW + 10.0) * shown.max(0.0);
                if note.gone && shown < 0.01 {
                    continue;
                }
                let base = Rect::new(MARGIN - 4.0, at, WIDTH - MARGIN * 2.0 + 8.0, ROW);
                if !note.gone {
                    ui.hot(nth(key, 2), base, Kind::Swipe);
                    ui.hot(key, base, Kind::Tap);
                }
                for s in ui.samples(nth(key, 2)) {
                    self.pulled = Some((own, (s.x - s.x0).min(0.0)));
                    if matches!(s.phase, Phase::Up | Phase::Cancel) {
                        self.pulled = None;
                        let far = s.x - s.x0 + s.vx * 0.12 < -170.0;
                        if far && s.phase == Phase::Up {
                            self.notes[i].gone = true;
                            ui.feel(Feel::Click);
                        }
                    }
                }
                let note = &self.notes[i];
                let pull = self.pulled.filter(|pulled| pulled.0 == note.key);
                let aside = match (pull, note.gone) {
                    (Some((_, x)), _) => ui.to(nth(key, 3), x, 0.04, 1.0),
                    (_, true) => ui.to(nth(key, 3), -WIDTH, 0.36, 1.0),
                    _ => ui.to(nth(key, 3), 0.0, 0.36, 0.82),
                };
                let down = ui.pressed(key);
                if ui.tapped(key).is_some() {
                    open = Some(Page::Note(note.key));
                }
                let red = (-aside / 170.0).clamp(0.0, 1.0);
                if red > 0.02 {
                    let back = Rect::new(base.x + base.w + aside, base.y, -aside, base.h);
                    let (x, y) = (base.x + base.w - 34.0, base.center().1);
                    ui.clipped(back, |ui| {
                        ui.p.icon(x, y, icons::TRASH, lerp(18.0, 27.0, red), t.alert);
                    });
                }
                let scale = (1.0 - down * 0.03) * lerp(0.92, 1.0, shown);
                ui.group((aside, 0.0), scale, base.center(), shown.min(1.0), |ui| {
                    ui.p.shape(base, Look::paint(t.card, 24.0));
                    let mut lines = note.writing.text.lines().filter(|l| !l.trim().is_empty());
                    let title = lines.next().unwrap_or("Empty note");
                    let title = short(ui.p, title, 18.0, base.w - 40.0);
                    let x = base.x + 20.0;
                    ui.p.text(x, base.y + 38.0, &title, 18.0, BOLD, t.ink, Align::Left);
                    let when = note.changed.map_or(String::new(), |changed| {
                        format!(
                            "{}, {}",
                            time::day(changed),
                            time::minute(changed, ui.system.long_hours)
                        )
                    });
                    let detail = match lines.next() {
                        Some(line) => short(ui.p, line, 14.5, base.w - 40.0),
                        None => when,
                    };
                    ui.p.text(
                        x,
                        base.y + 63.0,
                        &detail,
                        14.5,
                        REGULAR,
                        t.soft,
                        Align::Left,
                    );
                });
            }
            if self.notes.iter().all(|note| note.gone) {
                let (x, y) = (WIDTH / 2.0, 330.0);
                ui.p.icon(x, y, icons::NOTES, 54.0, faded(t.ink, 0.25));
                ui.p.text(
                    x,
                    y + 58.0,
                    "Nothing written yet",
                    19.0,
                    MEDIUM,
                    t.ink,
                    Align::Center,
                );
                let hint = "Tap the pen to begin. Pull a note to the left to delete it.";
                ui.p.text(x, y + 84.0, hint, 13.5, REGULAR, t.soft, Align::Center);
            }
            if open.is_some() {
                self.step = Some(open);
            }
            y + 90.0
        });
        // Those that have left for good.
        if !ui.memory.moving {
            self.notes.retain(|note| !note.gone);
        }
        let at = (WIDTH - 62.0, HEIGHT - 86.0);
        ui.p.shadow(
            Rect::new(at.0 - 32.0, at.1 - 28.0, 64.0, 64.0),
            32.0,
            14.0,
            rgb(0x04121A, 0.25),
        );
        if ui.round(id("new"), at, 64.0, icons::DRAW, Style::Accent) {
            self.made += 1;
            self.notes.insert(
                0,
                Note {
                    key: self.made,
                    writing: Writing::default(),
                    changed: ui.system.wall,
                    gone: false,
                    file: Saved::default(),
                },
            );
            self.step = Some(Some(Page::Note(self.made)));
            ui.focus(FIELD);
        }
    }

    fn note(&mut self, ui: &mut Ui, key: usize) {
        let Some(at) = self.notes.iter().position(|note| note.key == key) else {
            return;
        };
        let wall = ui.system.wall;
        let note = &mut self.notes[at];
        let typed = ui.typed(FIELD);
        let changed = !typed.is_empty();
        for key in typed {
            let long = note.writing.text.len();
            note.writing.press(key);
            if note.writing.text.len() != long {
                note.changed = wall;
                note.file.whole = false;
                note.file.trouble = None;
            }
        }
        let t = ui.theme;
        let scroll = nth(id("text"), key);
        let title = note.changed.map_or("Note".to_owned(), time::day);
        let went = ui.page(scroll, &title, true, |ui| {
            let lines = note
                .writing
                .lines(|text| ui.p.width(text, SIZE, REGULAR) + text.len() as f32 * 0.0015 * SIZE);
            let tall = (lines.len() as f32 * LINE + 60.0).max(500.0);
            let area = Rect::new(0.0, TOP - 10.0, WIDTH, tall);
            ui.hot(FIELD, area, Kind::Tap);
            if let Some((x, y)) = ui.tapped(FIELD) {
                let row = ((y - TOP) / LINE).clamp(0.0, lines.len() as f32 - 1.0) as usize;
                note.writing.cursor = nearest(ui.p, &note.writing.text, lines[row], x - LEFT);
                ui.focus(FIELD);
            }
            for (i, &(from, to)) in lines.iter().enumerate() {
                let y = TOP + i as f32 * LINE + 20.0;
                let text = &note.writing.text[from..to];
                ui.p.text(LEFT, y, text, SIZE, REGULAR, t.ink, Align::Left);
            }
            let cursor = note.writing.cursor;
            let row = lines
                .iter()
                .rposition(|line| line.0 <= cursor)
                .unwrap_or_default();
            let text = &note.writing.text[lines[row].0..cursor];
            let x = LEFT + spread(ui.p, text);
            let y = TOP + row as f32 * LINE;
            if ui.focused(FIELD) {
                // It glides to where the next letter will be.
                let x = ui.to(id("cursor x"), x, 0.09, 1.0);
                let y = ui.to(id("cursor y"), y, 0.12, 1.0);
                let caret = Rect::new(x - 0.6, y + 2.0, 2.2, LINE - 3.0);
                ui.p.shape(caret, Look::paint(t.accent, 1.1));
                if changed {
                    ui.scroll_into_view(scroll, y, y + LINE);
                }
            } else if note.writing.text.is_empty() {
                let color = faded(t.ink, 0.35);
                ui.p.text(
                    LEFT,
                    TOP + 20.0,
                    "Write something",
                    SIZE,
                    REGULAR,
                    color,
                    Align::Left,
                );
            }
            TOP + lines.len() as f32 * LINE + 40.0
        });
        if ui.system.has_files {
            keep(ui, scroll, &mut self.notes[at]);
        }
        if went {
            self.step = Some(None);
            ui.unfocus();
        }
    }
}

/// Saves a note to Files, beside its title, and tells where it is.
fn keep(ui: &mut Ui, page: Id, note: &mut Note) {
    let t = ui.theme;
    let empty = note.writing.text.trim().is_empty();
    let ready = !empty && !note.file.whole && note.file.waits.is_none();
    let offset = ui.scrolled(page);
    let at = (WIDTH - 42.0, 109.0 - offset.clamp(0.0, 47.0));
    let come = ui.to(nth(page, 1), f32::from(u8::from(!empty)), 0.24, 1.0);
    let deaf = ui.deaf;
    ui.deaf |= !ready;
    let mut save = false;
    ui.group((0.0, 0.0), 1.0, at, come.clamp(0.0, 1.0), |ui| {
        let icon = if note.file.whole {
            icons::CHECK
        } else {
            icons::SAVE
        };
        save = ui.round(nth(page, 2), at, 44.0, icon, Style::Quiet);
    });
    ui.deaf = deaf;
    if save {
        let contents = Contents::Text(note.writing.text.clone());
        let command = match note.file.path.clone() {
            Some(path) => FileCommand::Write { path, contents },
            None => FileCommand::Save {
                folder: DOCUMENTS.into(),
                name: file_name(&note.writing.text).into(),
                contents,
            },
        };
        note.file.waits = Some(ui.system.ask_files(NOTES, command));
        note.file.whole = true;
        note.file.trouble = None;
    }
    let (text, color) = match (&note.file.trouble, &note.file.path) {
        (Some(why), _) => (format!("Not saved. {why}"), t.alert),
        (None, Some(path)) if note.file.whole => {
            (format!("Saved in Documents as {}", last(path)), t.soft)
        }
        _ => return,
    };
    let shown = 1.0 - (offset / 20.0).clamp(0.0, 1.0);
    let text = fit(ui.p, &text, 13.5, MEDIUM, WIDTH - 88.0);
    let color = faded(color, shown);
    ui.p.text(61.0, 77.0, &text, 13.5, MEDIUM, color, Align::Left);
}

/// The width of a line as it is drawn, with the space between its letters.
fn spread(p: &mut Painter, text: &str) -> f32 {
    let tracking = (0.004_f32 - 0.00062 * (SIZE - 14.0)).clamp(-0.04, 0.008);
    p.width(text, SIZE, REGULAR) + text.chars().count() as f32 * tracking * SIZE
}

/// The place in a line that is closest to `x`.
fn nearest(p: &mut Painter, text: &str, (from, to): (usize, usize), x: f32) -> usize {
    let mut best = (f32::MAX, from);
    let ends = text[from..to].char_indices().map(|(i, _)| from + i);
    for at in ends.chain([to]) {
        let away = (spread(p, &text[from..at]) - x).abs();
        if away < best.0 {
            best = (away, at);
        }
    }
    best.1
}

/// As much of a line as fits.
fn short(p: &mut Painter, text: &str, size: f32, wide: f32) -> String {
    let mut text: String = text.chars().take(80).collect();
    if p.width(&text, size, BOLD) <= wide {
        return text;
    }
    while !text.is_empty() && p.width(&text, size, BOLD) > wide - size {
        text.pop();
    }
    format!("{}…", text.trim_end())
}

impl App for Notes {
    fn closed(&mut self) {
        self.pages.jump(&[Page::List]);
        self.pulled = None;
        self.notes
            .retain(|note| !note.writing.text.trim().is_empty());
    }

    fn show(&mut self, ui: &mut Ui) {
        while let Some((number, answer)) = ui.system.file_answer(NOTES) {
            let ours = |note: &&mut Note| note.file.waits == Some(number);
            if let FileAnswer::Done(result) = answer
                && let Some(note) = self.notes.iter_mut().find(ours)
            {
                note.file.waits = None;
                match result {
                    Ok(path) => note.file.path = Some(path),
                    Err(why) => {
                        ui.feel(Feel::Heavy);
                        (note.file.whole, note.file.trouble) = (false, Some(why));
                    }
                }
            }
        }
        let mut pages = std::mem::replace(&mut self.pages, Stack::new(Page::List));
        let before = pages.front();
        pages.show(ui, |ui, page| match page {
            Page::List => self.list(ui),
            Page::Note(key) => self.note(ui, key),
        });
        match self.step.take() {
            Some(Some(page)) => pages.push(page),
            Some(None) => pages.pop(),
            None => {}
        }
        if let Page::Note(key) = before
            && pages.front() == Page::List
        {
            // An empty note is not worth keeping.
            ui.unfocus();
            self.notes
                .retain(|note| note.key != key || !note.writing.text.trim().is_empty());
        }
        self.pages = pages;
    }

    #[cfg(test)]
    fn text(&self) -> String {
        let texts = self.notes.iter().map(|note| note.writing.text.as_str());
        texts.collect::<Vec<_>>().join("|")
    }

    fn find(&self, words: &str) -> Vec<(String, String, String)> {
        let there = self.notes.iter().filter(|note| !note.gone);
        let fits = there.filter(|note| {
            let text = note.writing.text.to_lowercase();
            words.split_whitespace().all(|word| text.contains(word))
        });
        let named = fits.map(|note| {
            let lines = note.writing.text.lines();
            let mut lines = lines
                .map(|line| readable(line.trim(), 80))
                .filter(|l| !l.is_empty());
            let title = lines.next().unwrap_or_default();
            let detail = lines.next().unwrap_or_else(|| "Note".to_owned());
            (title, detail, note.key.to_string())
        });
        named.collect()
    }

    fn visit(&mut self, page: &str) {
        let key = page.parse().ok();
        let note = self
            .notes
            .iter()
            .find(|note| Some(note.key) == key && !note.gone);
        if let Some(note) = note {
            self.pages.jump(&[Page::List, Page::Note(note.key)]);
        }
    }

    fn keep(&self) -> String {
        let notes = self.notes.iter().filter(|note| !note.gone);
        let lines = notes.map(|note| {
            let path = note.file.path.as_deref();
            let path = path.map_or(String::new(), |path| path.to_string_lossy().into_owned());
            // A star: the file does not have all of it.
            let path = match path.as_str() {
                "" => path,
                _ if note.file.whole => path,
                path => format!("*{path}"),
            };
            let path = if path.contains('\t') { "" } else { &path };
            let text = fold(&note.writing.text);
            format!("{}\t{}\t{text}\n", note.changed.unwrap_or(0), fold(path))
        });
        lines.collect()
    }

    fn restore(&mut self, kept: &str) {
        for line in kept.lines() {
            let mut parts = line.splitn(3, '\t');
            let (Some(changed), Some(path), Some(text)) =
                (parts.next(), parts.next(), parts.next())
            else {
                continue;
            };
            let path = Some(unfold(path)).filter(|path| !path.is_empty());
            let whole = path.as_ref().is_some_and(|path| !path.starts_with('*'));
            let path = path.map(|path| path.trim_start_matches('*').to_owned());
            self.made += 1;
            self.notes.push(Note {
                key: self.made,
                writing: Writing {
                    text: unfold(text),
                    cursor: 0,
                },
                changed: changed.parse().ok().filter(|&time| time > 0),
                gone: false,
                file: Saved {
                    whole,
                    path: path.map(PathBuf::from),
                    ..Saved::default()
                },
            });
        }
    }

    fn pose(&mut self, name: &str) {
        if name == "notes" || name == "writing" {
            for text in [
                "Milk, bread, apples\nand something nice",
                "Petrels glide on the air above the waves, and hardly ever need to beat their wings.\n\nThis is a longer note, to see how lines break.",
            ] {
                self.made += 1;
                self.notes.push(Note {
                    key: self.made,
                    writing: Writing {
                        text: text.to_owned(),
                        cursor: text.len(),
                    },
                    changed: Some(1_798_744_500),
                    gone: false,
                    file: Saved::default(),
                });
            }
        }
        if name == "writing" {
            self.pages.jump(&[Page::List, Page::Note(self.made)]);
        }
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn writing() {
        let mut writing = Writing::default();
        for c in "aéx".chars() {
            writing.press(Key::Char(c));
        }
        writing.press(Key::Left);
        writing.press(Key::Left);
        writing.press(Key::Char('b'));
        assert_eq!(writing.text, "abéx");
        writing.press(Key::Right);
        writing.press(Key::Delete);
        assert_eq!((writing.text.as_str(), writing.cursor), ("abx", 2));
        for _ in 0..5 {
            writing.press(Key::Delete);
        }
        assert_eq!((writing.text.as_str(), writing.cursor), ("x", 0));
    }

    #[test]
    fn the_longest_date_leaves_room_for_the_button() {
        let (mut scene, mut text) = (petrel_render::Scene::default(), petrel_render::Text::new());
        let p = &mut Painter::new(&mut scene, &mut text, (1440, 3168), 3.6, true);
        for month in 0..12 {
            let day = time::day((30 + month * 30) * 86_400);
            let wide = p.width(&day, 38.0, crate::HEAVY);
            assert!(60.0 + wide < WIDTH - 42.0 - 22.0, "{day} is {wide} wide");
        }
    }

    #[test]
    fn a_file_is_called_like_its_first_line() {
        assert_eq!(file_name("\n  Milk, bread \nand"), "Milk, bread.txt");
        assert_eq!(file_name("a/b/../c"), "a-b-..-c.txt");
        assert_eq!(file_name("..."), "Note.txt");
        assert_eq!(file_name(""), "Note.txt");
        assert_eq!(file_name(".profile"), "profile.txt");
        assert!(file_name(&"é".repeat(300)).len() < 255);
    }

    #[test]
    fn lines_break_after_spaces_and_lose_nothing() {
        let writing = Writing {
            text: "one two three\n\nfour".to_owned(),
            cursor: 0,
        };
        let lines = writing.lines(|text| text.len() as f32 * WIDE / 8.0);
        let texts: Vec<_> = lines.iter().map(|&(a, b)| &writing.text[a..b]).collect();
        assert_eq!(texts, ["one two ", "three", "", "four"]);
    }

    #[test]
    fn a_word_longer_than_a_line_breaks() {
        let writing = Writing {
            text: "ab ccccccccccccccccccéé d".to_owned(),
            cursor: 0,
        };
        let lines = writing.lines(|text| text.chars().count() as f32 * WIDE / 8.0);
        let texts: Vec<_> = lines.iter().map(|&(a, b)| &writing.text[a..b]).collect();
        assert_eq!(texts, ["ab ", "cccccccc", "cccccccc", "ccéé d"]);
    }
}
