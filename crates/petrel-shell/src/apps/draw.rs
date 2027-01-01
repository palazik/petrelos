// SPDX-License-Identifier: GPL-3.0-or-later
//! Drawing with as many fingers as there are. A drawing can be saved to Files as a picture, and it
//! outlives a restart of the interface.

use std::fmt::Write;

use petrel_motion::Spring;
use petrel_render::{Align, Color, Look, Rect, rgb};

use crate::apps::{App, DRAW};
use crate::files::{Contents, Drawing, DrawnLine, FileAnswer, FileCommand, PICTURES, last};
use crate::ui::{Feel, Id, Style, Ui, id, nth};
use crate::wifi::fit;
use crate::{HEIGHT, MEDIUM, Phase, WIDTH, faded, icons, lerp};

/// 0 stands for the ink of the page, so that it can be seen in the dark too.
const COLORS: [u32; 7] = [
    0, 0x2C7F86, 0xD9502F, 0xE0A030, 0x55803C, 0x6460B4, 0xB04A72,
];
const WIDTHS: [f32; 3] = [3.0, 7.0, 16.0];
/// What the renderer can take in one frame, with room for everything else.
const MOST: usize = 13_000;
/// How long it tells where a drawing was saved, in seconds.
const STAY: f64 = 4.0;
/// The part of the screen that is the paper.
const PAPER: Rect = Rect::new(0.0, 48.0, WIDTH, HEIGHT - 48.0 - 40.0);
const CANVAS: Id = id("canvas");

struct Point {
    x: f32,
    y: f32,
    wide: f32,
}

struct Stroke {
    points: Vec<Point>,
    color: usize,
    wide: f32,
    /// How much of it is there. Taken back, it runs backwards to its beginning.
    shown: Spring,
    finger: Option<usize>,
    /// The same in words, made once it is done.
    words: String,
}

impl Stroke {
    /// Its colour and the points in tenths: where, and how wide.
    fn in_words(&self) -> String {
        let tenths = |value: f32| (value * 10.0).round() as i32;
        let mut words = self.color.to_string();
        for p in &self.points {
            let (x, y, wide) = (tenths(p.x), tenths(p.y), tenths(p.wide));
            let _ = write!(words, " {x} {y} {wide}");
        }
        words.push('\n');
        words
    }

    /// None if it is not one.
    fn read(words: &str) -> Option<Self> {
        let mut numbers = words.split(' ').map(|word| word.parse::<i32>().ok());
        let color = usize::try_from(numbers.next()??).ok()?;
        let numbers: Vec<i32> = numbers.collect::<Option<_>>()?;
        let (points, rest) = numbers.as_chunks::<3>();
        let fine = |p: &[i32; 3]| {
            p[0].unsigned_abs() < 9000 && p[1].unsigned_abs() < 9000 && (1..400).contains(&p[2])
        };
        if color >= COLORS.len()
            || points.is_empty()
            || !rest.is_empty()
            || !points.iter().all(fine)
        {
            return None;
        }
        let points = points.iter().map(|p| {
            let [x, y, wide] = p.map(|value| value as f32 / 10.0);
            Point { x, y, wide }
        });
        let mut stroke = Self {
            points: points.collect(),
            color,
            wide: 0.0,
            shown: Spring::new(1.0, 0.5, 1.0),
            finger: None,
            words: String::new(),
        };
        stroke.words = stroke.in_words();
        Some(stroke)
    }
}

pub(crate) struct Draw {
    strokes: Vec<Stroke>,
    color: usize,
    wide: usize,
    /// Everything that is there was saved.
    saved: bool,
    /// The question whose answer it waits for.
    waits: Option<u64>,
    /// Where it was saved or why not, whether it is bad news, and since when it is known.
    news: Option<(String, bool, f64)>,
}

impl Draw {
    pub fn new() -> Self {
        Self {
            strokes: Vec::new(),
            color: 1,
            wide: 1,
            saved: false,
            waits: None,
            news: None,
        }
    }

    /// The drawing as it is seen now.
    fn sheet(&self, ui: &Ui) -> Drawing {
        let mut lines = Vec::new();
        let onto = |p: &Point| (p.x - PAPER.x, p.y - PAPER.y);
        for stroke in &self.strokes {
            if stroke.shown.target() == 0.0 {
                continue; // it is being taken back
            }
            let color = color(ui, stroke.color);
            if let [only] = stroke.points.as_slice() {
                lines.push(DrawnLine {
                    from: onto(only),
                    to: onto(only),
                    width: only.wide * 1.2,
                    color,
                });
            }
            lines.extend(stroke.points.windows(2).map(|pair| DrawnLine {
                from: onto(&pair[0]),
                to: onto(&pair[1]),
                width: (pair[0].wide + pair[1].wide) / 2.0,
                color,
            }));
        }
        Drawing {
            width: PAPER.w,
            height: PAPER.h,
            paper: ui.theme.card,
            lines,
        }
    }

    /// The button that saves it.
    fn keep(&mut self, ui: &mut Ui, at: (f32, f32)) {
        let some = self.strokes.iter().any(|s| s.shown.target() > 0.0);
        let ready = some && !self.saved && self.waits.is_none();
        let lit = ui.to(id("can save"), f32::from(u8::from(some)), 0.24, 1.0);
        let deaf = ui.deaf;
        ui.deaf |= !ready;
        let mut save = false;
        ui.group((0.0, 0.0), 1.0, at, lerp(0.35, 1.0, lit), |ui| {
            let icon = if self.saved && some {
                icons::CHECK
            } else {
                icons::SAVE
            };
            save = ui.round(id("save"), at, 42.0, icon, Style::Quiet);
        });
        ui.deaf = deaf;
        if save {
            let command = FileCommand::Save {
                folder: PICTURES.into(),
                name: "Drawing.png".into(),
                contents: Contents::Drawing(self.sheet(ui)),
            };
            self.waits = Some(ui.system.ask_files(DRAW, command));
            self.saved = true;
        }
    }

    fn listen(&mut self, ui: &mut Ui) {
        while let Some((number, answer)) = ui.system.file_answer(DRAW) {
            if self.waits != Some(number) {
                continue;
            }
            self.waits = None;
            if let FileAnswer::Done(result) = answer {
                self.saved &= result.is_ok();
                let bad = result.is_err();
                let text = match result {
                    Ok(path) => format!("Saved in Pictures as {}", last(&path)),
                    Err(why) => format!("Not saved. {why}"),
                };
                self.news = Some((text, bad, ui.now()));
            }
        }
        if let Some((_, _, since)) = self.news {
            ui.each_second();
            if ui.now() - since > STAY {
                self.news = None;
            }
        }
    }

    /// Draws on to a point, with `room` for so many more on the way.
    fn add(stroke: &mut Stroke, x: f32, y: f32, room: usize) {
        let wide = stroke.wide;
        let Some(last) = stroke.points.last() else {
            stroke.points.push(Point { x, y, wide });
            return;
        };
        let away = (x - last.x).hypot(y - last.y);
        if away < 1.2 {
            return;
        }
        // A quick stroke is thinner, like ink. The change is spread, so that it never shows a step.
        let wanted = wide * lerp(1.15, 0.55, (away / 26.0).min(1.0));
        let now = last.wide + (wanted - last.wide) * 0.22;
        let count = stroke.points.len();
        let before = if count > 1 {
            let p = &stroke.points[count - 2];
            (p.x, p.y)
        } else {
            (last.x, last.y)
        };
        let (ax, ay, a_wide) = (last.x, last.y, last.wide);
        // A curve through the points instead of corners: it leaves in the direction it came from.
        let steps = (away / 5.0).ceil().clamp(1.0, 12.0) as usize;
        let along = (ax - before.0, ay - before.1);
        let long = along.0.hypot(along.1).max(0.01);
        let reach = away * 0.33;
        let bend = (ax + along.0 / long * reach, ay + along.1 / long * reach);
        for i in 1..=steps.min(room) {
            let t = i as f32 / steps as f32;
            let (a, b, c) = ((1.0 - t) * (1.0 - t), 2.0 * t * (1.0 - t), t * t);
            stroke.points.push(Point {
                x: a * ax + b * bend.0 + c * x,
                y: a * ay + b * bend.1 + c * y,
                wide: lerp(a_wide, now, t),
            });
        }
    }
}

fn color(ui: &Ui, i: usize) -> Color {
    if i == 0 {
        ui.theme.ink
    } else {
        rgb(COLORS[i], 1.0)
    }
}

impl App for Draw {
    fn keep(&self) -> String {
        let all = self.strokes.iter();
        let there = all.filter(|stroke| stroke.shown.target() > 0.0);
        let words = there.map(|stroke| {
            if stroke.words.is_empty() {
                stroke.in_words() // a finger still draws it
            } else {
                stroke.words.clone()
            }
        });
        words.collect()
    }

    fn restore(&mut self, kept: &str) {
        // Ten fingers may have begun when it was full.
        let mut room = MOST + 10;
        for stroke in kept.lines().filter_map(Stroke::read) {
            let Some(left) = room.checked_sub(stroke.points.len()) else {
                break;
            };
            room = left;
            self.strokes.push(stroke);
        }
    }

    fn show(&mut self, ui: &mut Ui) {
        self.listen(ui);
        let t = ui.theme;
        let all = Rect::new(0.0, 0.0, WIDTH, HEIGHT);
        ui.p.shape(all, Look::paint(t.card, 0.0));
        let mut used: usize = self.strokes.iter().map(|stroke| stroke.points.len()).sum();
        let full = used >= MOST;
        for s in ui.drag(CANVAS, PAPER) {
            let own = |stroke: &&mut Stroke| stroke.finger == Some(s.finger);
            match s.phase {
                Phase::Down if !full => {
                    self.saved = false;
                    let mut stroke = Stroke {
                        points: Vec::new(),
                        color: self.color,
                        wide: WIDTHS[self.wide],
                        shown: Spring::new(1.0, 0.5, 1.0),
                        finger: Some(s.finger),
                        words: String::new(),
                    };
                    Self::add(&mut stroke, s.x, s.y, 1);
                    used += 1;
                    self.strokes.push(stroke);
                }
                Phase::Move if !full => {
                    self.saved = false;
                    if let Some(stroke) = self.strokes.iter_mut().find(own) {
                        let before = stroke.points.len();
                        Self::add(stroke, s.x, s.y, MOST.saturating_sub(used));
                        used += stroke.points.len() - before;
                    }
                }
                Phase::Up | Phase::Cancel => {
                    if let Some(stroke) = self.strokes.iter_mut().find(own) {
                        stroke.finger = None;
                        stroke.words = stroke.in_words();
                    }
                }
                _ => {}
            }
        }
        for stroke in &mut self.strokes {
            let shown = ui.spring(&mut stroke.shown, 0.004).clamp(0.0, 1.0);
            let ink = color(ui, stroke.color);
            let count = (stroke.points.len() as f32 * shown).ceil() as usize;
            let points = &stroke.points[..count.min(stroke.points.len())];
            if let [only] = points {
                let at = (only.x, only.y);
                ui.p.line(at, at, only.wide * 1.2, ink);
            }
            for pair in points.windows(2) {
                let (a, b) = (&pair[0], &pair[1]);
                ui.p.line((a.x, a.y), (b.x, b.y), (a.wide + b.wide) / 2.0, ink);
            }
        }
        self.strokes
            .retain(|stroke| stroke.shown.value() > 0.0 || stroke.shown.target() > 0.0);
        if let Some((text, bad, _)) = &self.news {
            let text = fit(ui.p, text, 15.0, MEDIUM, WIDTH - 40.0);
            let color = if *bad { t.alert } else { t.soft };
            let x = WIDTH / 2.0;
            ui.p.text(x, 74.0, &text, 15.0, MEDIUM, color, Align::Center);
        }
        if self.strokes.is_empty() {
            let hint = "Draw with one finger, or with all ten";
            let color = faded(t.ink, 0.35);
            ui.p.text(WIDTH / 2.0, 380.0, hint, 17.0, MEDIUM, color, Align::Center);
        } else if full && self.news.is_none() {
            let hint = "The page is full";
            ui.p.text(
                WIDTH / 2.0,
                74.0,
                hint,
                15.0,
                MEDIUM,
                t.alert,
                Align::Center,
            );
        }

        // The tools step aside while somebody draws.
        let busy = f32::from(u8::from(ui.held(CANVAS)));
        let away = ui.to(id("away"), busy, 0.34, 1.0);
        let bar = Rect::new(14.0, HEIGHT - 156.0, WIDTH - 28.0, 112.0);
        let deaf = ui.deaf;
        ui.deaf |= busy > 0.5;
        ui.group(
            (0.0, away * 36.0),
            1.0,
            bar.center(),
            1.0 - away * 0.85,
            |ui| {
                ui.p.shadow(bar, 30.0, 16.0, rgb(0x04121A, 0.18));
                ui.p.shape(bar, Look::paint(t.paper, 30.0));
                ui.hot(id("bar"), bar, crate::ui::Kind::Wall);
                let step = (bar.w - 24.0) / COLORS.len() as f32;
                for i in 0..COLORS.len() {
                    let key = nth(id("color"), i);
                    let (x, y) = (bar.x + 12.0 + (i as f32 + 0.5) * step, bar.y + 32.0);
                    if ui.tap(key, Rect::new(x - step / 2.0, bar.y, step, 58.0)) {
                        self.color = i;
                        ui.feel(Feel::Tick);
                    }
                    let on = f32::from(u8::from(self.color == i));
                    let on = ui.to(nth(key, 1), on, 0.3, 0.6);
                    let half = 13.0 + on * 5.0 - ui.pressed(key) * 2.0;
                    let dot = Rect::new(x - half, y - half, half * 2.0, half * 2.0);
                    let fill = color(ui, i);
                    ui.p.shape(dot, Look::paint(fill, half));
                    let hole = 5.0 * on.max(0.0);
                    let inner = Rect::new(x - hole, y - hole, hole * 2.0, hole * 2.0);
                    ui.p.shape(inner, Look::paint(t.paper, hole));
                }
                for (i, wide) in WIDTHS.into_iter().enumerate() {
                    let key = nth(id("wide"), i);
                    let (x, y) = (bar.x + 38.0 + i as f32 * 48.0, bar.y + 82.0);
                    let area = Rect::new(x - 22.0, y - 20.0, 44.0, 40.0);
                    if ui.tap(key, area.grow(2.0)) {
                        self.wide = i;
                        ui.feel(Feel::Tick);
                    }
                    let on = f32::from(u8::from(self.wide == i));
                    let on = ui.to(nth(key, 1), on, 0.26, 0.9);
                    ui.p.shape(area, Look::paint(faded(t.ink, 0.10 * on), 20.0));
                    let ink = color(ui, self.color);
                    ui.p.line((x - 9.0, y + 3.0), (x + 9.0, y - 3.0), wide, ink);
                }
                let y = bar.y + 82.0;
                if ui.system.has_files {
                    self.keep(ui, (bar.x + bar.w - 140.0, y));
                }
                let there = |stroke: &&mut Stroke| stroke.shown.target() > 0.0;
                if ui.round(
                    id("undo"),
                    (bar.x + bar.w - 86.0, y),
                    42.0,
                    icons::UNDO,
                    Style::Quiet,
                ) && let Some(last) = self.strokes.iter_mut().rev().find(there)
                {
                    last.shown.set_target(0.0);
                    self.saved = false;
                }
                if ui.round(
                    id("clear"),
                    (bar.x + bar.w - 32.0, y),
                    42.0,
                    icons::TRASH,
                    Style::Quiet,
                ) {
                    for stroke in &mut self.strokes {
                        stroke.shown.set_target(0.0);
                    }
                }
            },
        );
        ui.deaf = deaf;
    }

    fn pose(&mut self, _: &str) {
        for (i, wide) in WIDTHS.into_iter().enumerate() {
            let mut stroke = Stroke {
                points: Vec::new(),
                color: i,
                wide,
                shown: Spring::new(1.0, 0.5, 1.0),
                finger: None,
                words: String::new(),
            };
            for step in 0..60 {
                let t = step as f32 / 59.0;
                let y = 220.0 + i as f32 * 110.0 + (t * 9.0 + i as f32).sin() * 46.0;
                Self::add(&mut stroke, 40.0 + t * 316.0, y, MOST);
            }
            self.strokes.push(stroke);
        }
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn a_stroke_has_no_gaps_and_ends_at_the_finger() {
        let mut stroke = Stroke {
            points: Vec::new(),
            color: 0,
            wide: 7.0,
            shown: Spring::new(1.0, 0.5, 1.0),
            finger: None,
            words: String::new(),
        };
        for (x, y) in [(10.0, 10.0), (50.0, 12.0), (80.0, 60.0), (81.0, 60.2)] {
            Draw::add(&mut stroke, x, y, MOST);
        }
        for pair in stroke.points.windows(2) {
            assert!((pair[0].x - pair[1].x).hypot(pair[0].y - pair[1].y) < 12.0);
        }
        let last = stroke.points.last().unwrap();
        assert_eq!((last.x, last.y), (80.0, 60.0));
    }

    #[test]
    fn a_full_page_is_kept_whole() {
        let mut draw = Draw::new();
        let mut stroke = Stroke::read("1 10 10 30").unwrap();
        stroke.wide = 3.0;
        stroke.finger = Some(0);
        for i in 0..3000 {
            let room = MOST - stroke.points.len();
            Draw::add(&mut stroke, (i % 2) as f32 * 300.0, 100.0, room);
        }
        assert_eq!(stroke.points.len(), MOST);
        stroke.words.clear(); // the finger is still there
        draw.strokes.push(stroke);
        let mut next = Draw::new();
        next.restore(&draw.keep());
        assert_eq!(next.strokes[0].points.len(), MOST);
    }

    #[test]
    fn a_drawing_comes_back() {
        let mut stroke = Stroke::read("2 10 20 30 -15 8000 5").unwrap();
        assert_eq!((stroke.color, stroke.points.len()), (2, 2));
        assert_eq!((stroke.points[1].x, stroke.points[1].wide), (-1.5, 0.5));
        stroke.words = stroke.in_words();
        assert_eq!(stroke.words, "2 10 20 30 -15 8000 5\n");
        for bad in [
            "",
            "1",
            "9 1 1 10",
            "1 2 3",
            "1 a 2 3",
            "-1 1 1 10",
            "1 1 1 0",
            "1 99999 1 9",
            "1 -2147483648 1 9",
        ] {
            assert!(Stroke::read(bad).is_none(), "{bad}");
        }
        let mut draw = Draw::new();
        draw.restore("1 1 1 10\nrubbish\n3 5 5 20 9 9 20\n");
        assert_eq!(draw.keep(), "1 1 1 10\n3 5 5 20 9 9 20\n");
    }
}
