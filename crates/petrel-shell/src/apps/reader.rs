// SPDX-License-Identifier: GPL-3.0-or-later
//! Shows a web page as text. It can be very long, so it is broken into lines step by step, and only what
//! is seen is drawn. Pictures are asked for when they come near.

use std::collections::HashMap;
use std::sync::Arc;

use petrel_motion::Spring;
use petrel_render::{Align, Color, Face, Look, Painter, Rect, Stamp, rgb};

use crate::apps::WEB;
use crate::marking::{About, Lens, Text, closest};
use crate::net::{NetAnswer, NetCommand};
use crate::reading::{Block, BlockKind, Picture, Run, WebPage, WebPicture};
use crate::ui::{Id, Key, Kind, Ui, nth};
use crate::wifi::fit;
use crate::writing::{End, word};
use crate::{BOLD, HEAVY, HEIGHT, MARGIN, REGULAR, WIDTH, faded, icons};

const WIDE: f32 = WIDTH - MARGIN * 2.0;
/// Where a page begins, below the bar with its address.
const TOP: f32 = 112.0;
/// So much text is broken into lines in one frame.
const STEP: usize = 8_000;
/// How far outside of the screen pictures are asked for already.
const NEAR: f32 = 700.0;
/// A taller picture is made smaller.
const TALLEST: f32 = 440.0;
/// So many are kept. Each takes up to 1.3 MB.
const MOST_PICTURES: usize = 40;
/// Most of a page has to be in letters that there are shapes for.
const ENOUGH: f32 = 0.7;

/// A place in the text of a block: a run, and a byte in it.
type Place = (usize, usize);
/// A block, and a place in it.
type Deep = (usize, usize, usize);

#[derive(Clone, Copy, Debug, PartialEq)]
struct Line {
    from: Place,
    to: Place,
}

/// Where a block is, once it is broken into lines.
struct Laid {
    top: f32,
    tall: f32,
    lines: Vec<Line>,
}

/// How wide each letter is, at a size of 1.
#[derive(Default)]
struct Widths {
    /// Those that most of a page is made of are found without a search.
    plain: Vec<(Face, [f32; 128])>,
    others: HashMap<(Face, char), f32>,
}

impl Widths {
    fn of(&mut self, p: &mut Painter, face: Face, letter: char) -> f32 {
        let mut measure = |letter: char| p.width(letter.encode_utf8(&mut [0; 4]), 1.0, face);
        if !letter.is_ascii() {
            let wide = self.others.entry((face, letter));
            return *wide.or_insert_with(|| measure(letter));
        }
        let known = self.plain.iter().find(|(own, _)| *own == face);
        if let Some((_, all)) = known {
            return all[letter as usize];
        }
        let all = std::array::from_fn(|i| measure(i as u8 as char));
        self.plain.push((face, all));
        all[letter as usize]
    }
}

pub(super) struct Reader {
    pub page: WebPage,
    laid: Vec<Laid>,
    widths: Widths,
    /// How large and how bold its letters were when it was laid out.
    scale: f32,
    bold: bool,
    /// Menus and the like are shown, too.
    pub whole: bool,
    /// How much there is of the blocks that came with that.
    more: Spring,
    /// Much of it is in letters that have no shape here.
    pub foreign: bool,
    /// Where to go once it is laid out that far.
    pub goal: Option<Goal>,
    /// What is selected reaches from here to there.
    anchor: Option<Deep>,
    cursor: Deep,
    /// The word that a finger holds.
    held: Option<(Deep, Deep)>,
}

#[derive(Clone, Copy, Debug, PartialEq)]
pub(super) enum Goal {
    Block(usize),
    /// How far it was scrolled before.
    Offset(f32),
}

/// What somebody wants to do with something on the page.
#[derive(Debug, PartialEq)]
pub(super) enum Act {
    Go(String),
    /// Held for longer: to save what is there.
    Keep(String),
}

/// How a block looks.
struct Style {
    size: f32,
    step: f32,
    face: Face,
    /// The space above it.
    gap: f32,
    left: f32,
    /// The space that it keeps at the right.
    right: f32,
}

fn style(block: &Block, scale: f32) -> Style {
    let inset = f32::from(block.depth.min(6)) * 18.0 + if block.quote { 16.0 } else { 0.0 };
    let (size, step, face, gap) = match block.kind {
        BlockKind::Heading(1) => (27.0, 33.0, HEAVY, 22.0),
        BlockKind::Heading(2) => (21.5, 28.0, BOLD, 24.0),
        BlockKind::Heading(3) => (18.5, 25.0, BOLD, 20.0),
        BlockKind::Heading(_) => (16.5, 24.0, BOLD, 16.0),
        BlockKind::Caption => (14.0, 20.0, REGULAR, 7.0),
        BlockKind::Code => (14.0, 20.0, REGULAR, 12.0),
        BlockKind::Item(_) => (16.5, 24.5, REGULAR, 7.0),
        BlockKind::Rule => (0.0, 1.0, REGULAR, 20.0),
        BlockKind::Paragraph | BlockKind::Picture(_) => (16.5, 25.0, REGULAR, 13.0),
    };
    let code = if block.kind == BlockKind::Code {
        12.0
    } else {
        0.0
    };
    let step = if block.kind == BlockKind::Rule {
        step
    } else {
        step * scale
    };
    Style {
        size: size * scale,
        step,
        face,
        gap: gap + code,
        left: MARGIN + inset + code,
        right: MARGIN + code,
    }
}

/// Breaks text after spaces and where the page says so, or anywhere in a word that is too long.
fn lines(runs: &[Run], most: f32, mut wide: impl FnMut(&Run, char) -> f32) -> Vec<Line> {
    let mut lines = Vec::new();
    let (mut from, mut used) = ((0, 0), 0.0);
    // The last place to break at, and how much of the line was used there.
    let mut space: Option<(Place, f32)> = None;
    for (r, run) in runs.iter().enumerate() {
        for (i, c) in run.text.char_indices() {
            let (here, after) = ((r, i), (r, i + c.len_utf8()));
            if c == '\n' {
                lines.push(Line { from, to: here });
                (from, used, space) = (after, 0.0, None);
                continue;
            }
            let w = wide(run, c);
            while used + w > most && c != ' ' && here > from {
                let (at, before) = space.take().unwrap_or((here, used));
                lines.push(Line { from, to: at });
                (from, used) = (at, used - before);
            }
            used += w;
            if c == ' ' {
                space = Some((after, used));
            }
        }
    }
    let end = runs
        .last()
        .map_or((0, 0), |run| (runs.len() - 1, run.text.len()));
    lines.push(Line { from, to: end });
    lines
}

impl Reader {
    pub fn new(mut page: WebPage, p: &Painter) -> Self {
        let first = page.blocks.iter().take(6);
        let mut first = first.filter(|block| matches!(block.kind, BlockKind::Heading(1 | 2)));
        // A page without a heading has at least a title.
        if first.next().is_none() && !page.title.is_empty() {
            let title = Block {
                kind: BlockKind::Heading(1),
                runs: vec![Run {
                    text: page.title.clone(),
                    ..Run::default()
                }],
                depth: 0,
                quote: false,
            };
            page.blocks.insert(0, title);
            page.front += 1;
            page.anchors.iter_mut().for_each(|(_, at)| *at += 1);
        }
        let texts = page.blocks.iter().flat_map(|block| &block.runs);
        let letters = texts.flat_map(|run| run.text.chars());
        let letters = letters.filter(|c| c.is_alphabetic()).take(3000);
        let (all, known) = letters.fold((0, 0), |(all, known), c| {
            (all + 1, known + usize::from(p.has(c)))
        });
        Self {
            foreign: (known as f32) < all as f32 * ENOUGH,
            page,
            laid: Vec::new(),
            widths: Widths::default(),
            scale: 1.0,
            bold: false,
            whole: false,
            more: Spring::new(1.0, 0.36, 1.0),
            goal: None,
            anchor: None,
            cursor: (0, 0, 0),
            held: None,
        }
    }

    /// Where a part of the address after "#" leads.
    pub fn anchor(&self, name: &str) -> Option<Goal> {
        let all = self.page.anchors.iter();
        let found = all.clone().find(|(known, _)| known == name);
        found.map(|(_, at)| Goal::Block(*at))
    }

    /// Shows what is left out at first, too.
    pub fn show_all(&mut self) {
        self.whole = true;
        self.more.jump(0.0);
        self.more.set_target(1.0);
    }

    fn end(&self) -> usize {
        let all = self.page.blocks.len();
        if self.whole {
            all
        } else {
            self.page.front.min(all)
        }
    }

    fn bottom(&self) -> f32 {
        self.laid
            .last()
            .map_or(TOP - 8.0, |laid| laid.top + laid.tall)
    }

    /// Lays out more of the page. True if there is more to do.
    fn lay(&mut self, p: &mut Painter, pictures: &Pictures) -> bool {
        let goal = self.goal;
        let far = |reader: &Self| match goal {
            Some(Goal::Block(at)) => {
                let top = reader.laid.get(at).map(|laid| laid.top);
                top.is_some_and(|top| reader.bottom() > top + HEIGHT)
            }
            Some(Goal::Offset(offset)) => reader.bottom() > offset + HEIGHT,
            None => true,
        };
        let mut done = 0;
        while self.laid.len() < self.end() && (done < STEP || !far(self)) {
            let at = self.laid.len();
            let block = &mut self.page.blocks[at];
            for run in &mut block.runs {
                done += run.text.len() + 20;
                if !run.text.is_ascii() {
                    // Signs without a shape would all look the same.
                    (run.text).retain(|c| c == '\n' || p.has(c) || c.is_alphanumeric());
                }
            }
            let block = &self.page.blocks[at];
            let style = style(block, self.scale);
            let widths = &mut self.widths;
            let loose =
                p.spread("aa", style.size, style.face) - p.width("aa", style.size, style.face);
            let most = WIDTH - style.left - style.right;
            let (gap, tall, lines) = match &block.kind {
                BlockKind::Picture(picture) => {
                    let (_, tall) = pictures.room(picture, most);
                    (if tall > 0.0 { style.gap } else { 0.0 }, tall, Vec::new())
                }
                BlockKind::Rule => (style.gap, style.step, Vec::new()),
                _ => {
                    let lines = lines(&block.runs, most, |run, c| {
                        let face = face_of(run, &style);
                        widths.of(p, face, c) * style.size + loose
                    });
                    (style.gap, lines.len() as f32 * style.step, lines)
                }
            };
            let top = self.bottom() + gap;
            // What is around code belongs to it.
            let tall = if block.kind == BlockKind::Code {
                tall + 12.0
            } else {
                tall
            };
            self.laid.push(Laid { top, tall, lines });
        }
        self.laid.len() < self.end()
    }

    /// The place of a picture changes when it comes. Returns how much was added above `offset`, and
    /// whether one is still on its way.
    fn fit_pictures(
        &mut self,
        pictures: &Pictures,
        seen: std::ops::Range<usize>,
        offset: f32,
        dt: f64,
    ) -> (f32, bool) {
        let (mut by, mut above, mut moves) = (0.0, 0.0, false);
        let part = 1.0 - (-dt * 16.0).exp() as f32;
        for i in seen.start..self.laid.len() {
            if by == 0.0 && i >= seen.end {
                break;
            }
            self.laid[i].top += by;
            let block = &self.page.blocks[i];
            let BlockKind::Picture(picture) = &block.kind else {
                continue;
            };
            let style = style(block, self.scale);
            let (_, tall) = pictures.room(picture, WIDTH - style.left - style.right);
            let mut more = tall - self.laid[i].tall;
            if i < seen.end && more != 0.0 {
                let hidden = self.laid[i].top + self.laid[i].tall <= offset + TOP
                    || self.laid[i].top > offset + HEIGHT;
                if !hidden && more.abs() > 0.5 {
                    // Somebody sees it grow.
                    more *= part;
                    moves = true;
                }
                if self.laid[i].top + self.laid[i].tall <= offset + TOP {
                    above += more;
                }
                self.laid[i].tall += more;
                by += more;
            }
        }
        (above, moves)
    }

    /// Draws what is seen of the page. Returns where it ends, and what somebody wants.
    pub fn show(
        &mut self,
        ui: &mut Ui,
        page: Id,
        offset: f32,
        pictures: &mut Pictures,
    ) -> (f32, Option<Act>) {
        let (scale, bold) = (ui.system.text_scale(), ui.system.bold);
        if (self.scale, self.bold) != (scale, bold) {
            // It is laid out again, and goes on with what was at the top.
            let top = offset + TOP;
            let at = self.laid.partition_point(|laid| laid.top + laid.tall < top);
            if at > 0 {
                self.goal = Some(Goal::Block(at));
            }
            (self.scale, self.bold) = (scale, bold);
            self.laid.clear();
            self.widths = Widths::default();
        }
        if self.lay(ui.p, pictures) {
            ui.keep_moving();
        }
        let first = |y: f32| self.laid.partition_point(|laid| laid.top + laid.tall < y);
        let near = first(offset - NEAR)
            ..first(offset + HEIGHT + NEAR)
                .saturating_add(1)
                .min(self.laid.len());
        for block in &self.page.blocks[near.clone()] {
            if let BlockKind::Picture(picture) = &block.kind {
                pictures.want(ui, &picture.url, self.page.local);
            }
        }
        let (by, moves) = self.fit_pictures(pictures, near.clone(), offset, ui.dt());
        self.more.advance(ui.dt());
        if moves || !self.more.settled(0.002) {
            ui.keep_moving();
        }
        let more = self.more.value().clamp(0.004, 1.0) as f32;
        if by != 0.0 {
            ui.keep_place(page, by);
        }
        if let Some(goal) = self.goal.take() {
            let to = match goal {
                Goal::Block(at) => self.laid.get(at).map_or(0.0, |laid| laid.top - TOP),
                Goal::Offset(offset) => offset,
            };
            ui.scroll_to(page, to.min((self.bottom() - HEIGHT / 2.0).max(0.0)));
        }
        self.select(ui, page);
        let mut act = None;
        let mut asked = Vec::new();
        for i in near {
            let laid = &self.laid[i];
            if laid.top + laid.tall < offset || laid.top > offset + HEIGHT {
                continue;
            }
            let mut link = |ui: &mut Ui, link: usize, rect: Rect| {
                let key = nth(nth(page, 50), link);
                ui.hot(key, rect, Kind::Long);
                let down = ui.pressed(key);
                if !asked.contains(&link) {
                    asked.push(link);
                    let to = &self.page.links[link];
                    if ui.long(key) {
                        act = Some(Act::Keep(to.clone()));
                    } else if ui.tapped(key).is_some() {
                        act = Some(Act::Go(to.clone()));
                    }
                }
                down
            };
            let here = if i < self.page.front { 1.0 } else { more };
            ui.group((0.0, 0.0), 1.0, (0.0, 0.0), here, |ui| {
                self.block(ui, page, i, offset, pictures, &mut link);
            });
            // A picture that leads nowhere can still be kept.
            if let BlockKind::Picture(picture) = &self.page.blocks[i].kind
                && picture.link.is_none()
                && pictures.is_here(&picture.url)
            {
                let key = nth(nth(page, 51), i);
                ui.hot(key, Rect::new(0.0, laid.top, WIDTH, laid.tall), Kind::Long);
                if ui.long(key) {
                    act = Some(Act::Keep(picture.url.clone()));
                }
            }
        }
        (self.bottom(), act)
    }

    fn block(
        &self,
        ui: &mut Ui,
        page: Id,
        i: usize,
        offset: f32,
        pictures: &Pictures,
        link: &mut dyn FnMut(&mut Ui, usize, Rect) -> f32,
    ) {
        let (block, laid) = (&self.page.blocks[i], &self.laid[i]);
        let style = style(block, self.scale);
        let t = ui.theme;
        if block.quote {
            // It reaches up to the one before, if that is part of it.
            let joined = i > 0 && self.page.blocks[i - 1].quote;
            let up = if joined { style.gap } else { 0.0 };
            let x = style.left - 16.0;
            let bar = Rect::new(x, laid.top - up, 3.0, laid.tall + up);
            ui.p.shape(bar, Look::paint(faded(t.accent, 0.55), 1.5));
        }
        match &block.kind {
            BlockKind::Rule => {
                let line = Rect::new(MARGIN, laid.top, WIDE, 0.8);
                return ui.p.shape(line, Look::paint(faded(t.ink, 0.16), 0.0));
            }
            BlockKind::Picture(picture) => {
                let most = WIDTH - style.left - style.right;
                let (wide, tall) = pictures.room(picture, most);
                if tall > 0.0 {
                    let r = Rect::new(style.left, laid.top, wide, tall);
                    let down = picture.link.map_or(0.0, |to| link(ui, to, r));
                    let key = nth(nth(page, 52), i);
                    // While its place still grows, the text below it stays free.
                    let room = Rect::new(0.0, r.y, WIDTH, laid.tall);
                    if (laid.tall - tall).abs() > 0.5 {
                        ui.clipped(room, |ui| pictures.draw(ui, key, r, picture, down));
                    } else {
                        pictures.draw(ui, key, r, picture, down);
                    }
                }
                return;
            }
            BlockKind::Code => {
                let r = Rect::new(
                    style.left - 12.0,
                    laid.top - 12.0,
                    WIDTH - style.left - style.right + 24.0,
                    laid.tall + 12.0,
                );
                ui.p.shape(r, Look::paint(faded(t.ink, 0.055), 14.0));
            }
            BlockKind::Item(sign) => {
                let y = laid.top + style.step / 2.0;
                if sign.is_empty() {
                    let dot = Rect::new(style.left - 12.0, y - 2.4, 4.8, 4.8);
                    ui.p.shape(dot, Look::paint(t.soft, 2.4));
                } else {
                    let sign: String = sign.chars().take(8).collect();
                    ui.p.text(
                        style.left - 5.0,
                        y + 5.4,
                        &sign,
                        14.0,
                        REGULAR,
                        t.soft,
                        Align::Right,
                    );
                }
            }
            _ => {}
        }
        let ink = if block.kind == BlockKind::Caption {
            t.soft
        } else {
            t.ink
        };
        let from = ((offset - laid.top) / style.step).floor().max(0.0) as usize;
        let count = (HEIGHT / style.step) as usize + 2;
        for (n, line) in laid.lines.iter().enumerate().skip(from).take(count) {
            let y = laid.top + n as f32 * style.step;
            self.line(ui, i, &style, line, y, ink, link);
        }
    }

    #[allow(clippy::too_many_arguments)]
    fn line(
        &self,
        ui: &mut Ui,
        i: usize,
        style: &Style,
        line: &Line,
        y: f32,
        ink: Color,
        link: &mut dyn FnMut(&mut Ui, usize, Rect) -> f32,
    ) {
        let t = ui.theme;
        let block = &self.page.blocks[i];
        let base = y + style.step / 2.0 + style.size * 0.345;
        let mut x = style.left;
        for r in line.from.0..=line.to.0 {
            let Some(run) = block.runs.get(r) else {
                return;
            };
            let from = if r == line.from.0 { line.from.1 } else { 0 };
            let to = if r == line.to.0 {
                line.to.1
            } else {
                run.text.len()
            };
            let Some(text) = run.text.get(from..to).filter(|text| !text.is_empty()) else {
                continue;
            };
            let face = face_of(run, style);
            let wide = ui.p.spread(text, style.size, face);
            let around = Rect::new(x - 3.0, y + 1.0, wide + 6.0, style.step - 2.0);
            if run.code && block.kind != BlockKind::Code {
                ui.p.shape(around, Look::paint(faded(t.ink, 0.065), 5.0));
            }
            if let Some((a, b)) = self.selection() {
                let (a, b) = (a.max((i, r, from)), b.min((i, r, to)));
                if a < b {
                    let mut along = |to: Deep| ui.p.spread(&run.text[from..to.2], style.size, face);
                    let (a, b) = (along(a), along(b));
                    let light = Rect::new(x + a, y, b - a, style.step);
                    let color = ui.mark_color();
                    ui.p.shape(light, Look::paint(color, 3.0_f32.min(light.w / 2.0)));
                }
            }
            let color = match run.link {
                Some(to) => {
                    let down = link(ui, to, around);
                    if down > 0.01 {
                        ui.p.shape(around, Look::paint(faded(t.accent, 0.2 * down), 6.0));
                    }
                    link_color(t.dark)
                }
                None => ink,
            };
            ui.p.text(x, base, text, style.size, face, color, Align::Left);
            x += wide;
        }
    }
}

/// Selecting and copying
impl Reader {
    /// Where the selection begins and ends, if there is one.
    fn selection(&self) -> Option<(Deep, Deep)> {
        let anchor = self.anchor.filter(|&anchor| anchor != self.cursor)?;
        Some((anchor.min(self.cursor), anchor.max(self.cursor)))
    }

    fn all(&self) -> (Deep, Deep) {
        let last = self.end().saturating_sub(1);
        let runs = self.page.blocks.get(last).map(|block| &block.runs);
        let end = runs.and_then(|runs| Some((runs.len() - 1, runs.last()?.text.len())));
        let (run, byte) = end.unwrap_or_default();
        ((0, 0, 0), (last, run, byte))
    }

    /// The text from one place to another. Each block is a line of its own.
    fn text(&self, from: Deep, to: Deep) -> String {
        let mut all = String::new();
        for i in from.0..=to.0 {
            let Some(block) = self.page.blocks.get(i) else {
                break;
            };
            if i > from.0 && !block.runs.is_empty() && !all.is_empty() {
                all.push('\n');
            }
            for (r, run) in block.runs.iter().enumerate() {
                let (a, b) = (from.max((i, r, 0)), to.min((i, r, run.text.len())));
                if a < b {
                    all.push_str(&run.text[a.2..b.2]);
                }
            }
        }
        all
    }

    /// The left edge of a place, and the top of its line. Below everything if it is not laid out yet.
    fn spot(&self, p: &mut Painter, at: Deep) -> (f32, f32) {
        let Some(laid) = self.laid.get(at.0) else {
            return (MARGIN, self.bottom());
        };
        let block = &self.page.blocks[at.0];
        let style = style(block, self.scale);
        let here = (at.1, at.2);
        let n = laid.lines.iter().rposition(|line| line.from <= here);
        let n = n.unwrap_or_default();
        let from = laid.lines.get(n).map_or(here, |line| line.from);
        let mut x = style.left;
        for r in from.0..=at.1 {
            let Some(run) = block.runs.get(r) else {
                break;
            };
            let start = if r == from.0 { from.1 } else { 0 };
            let end = if r == at.1 { at.2 } else { run.text.len() };
            let text = run.text.get(start..end).unwrap_or_default();
            x += p.spread(text, style.size, face_of(run, &style));
        }
        (x, laid.top + n as f32 * style.step)
    }

    /// A word that is held is selected, and what is selected can be copied.
    fn select(&mut self, ui: &mut Ui, page: Id) {
        let key = nth(page, 53);
        let area = Rect::new(0.0, TOP - 8.0, WIDTH, (self.bottom() - TOP + 16.0).max(1.0));
        let mut held = self.held.take();
        let moved = ui.touch_text(key, area, self, &mut held);
        self.held = held;
        if self.selection().is_none() || ui.memory.focus.is_some() {
            return;
        }
        match ui.memory.marking.order() {
            Some(Key::Copy) => {
                if let Some((from, to)) = self.selection() {
                    ui.memory.marking.clip = self.text(from, to);
                }
                self.anchor = None;
                return;
            }
            Some(Key::All) => {
                let (from, to) = self.all();
                (self.anchor, self.cursor) = (Some(from), to);
            }
            _ => {}
        }
        let (cursor, anchor) = (self.cursor, self.anchor.unwrap_or(self.cursor));
        let spots = (self.spot(ui.p, cursor), self.spot(ui.p, anchor));
        if moved {
            let pulls = ui.memory.marking.held() == Some(End::Anchor);
            let eye = if pulls { spots.1.1 } else { spots.0.1 };
            ui.scroll_into_view(page, eye, eye + 30.0);
        }
        let about = About {
            secret: false,
            reads: true,
            empty: false,
            all: self.selection() == Some(self.all()),
        };
        let tall = style(&self.page.blocks[cursor.0], self.scale).step;
        let marks = (spots.0, Some(spots.1), tall);
        ui.mark_text(key, area, marks, about, |ui, end| {
            self.lens(ui.p, if end == End::Anchor { anchor } else { cursor })
        });
    }

    fn lens(&self, p: &mut Painter, at: Deep) -> Lens {
        let style = style(&self.page.blocks[at.0], self.scale);
        let size = style.size.min(24.0);
        let (from, to) = self.line_of(at);
        let (a, b) = self.selection().unwrap_or((at, at));
        let mut along = |to_here: Deep| {
            let text = self.text(from, to_here.clamp(from, to));
            p.spread(&text, size, REGULAR)
        };
        Lens {
            at: along(at),
            light: (along(a), along(b)),
            text: self.text(from, to),
            size,
        }
    }

    /// Where the line of a place begins and ends.
    fn line_of(&self, at: Deep) -> (Deep, Deep) {
        let lines = self.laid.get(at.0).map(|laid| laid.lines.iter());
        let line = lines.and_then(|mut lines| lines.rfind(|line| line.from <= (at.1, at.2)));
        line.map_or((at, at), |line| {
            (
                (at.0, line.from.0, line.from.1),
                (at.0, line.to.0, line.to.1),
            )
        })
    }
}

impl Text for Reader {
    type Place = Deep;
    const READS: bool = true;

    fn nearest(&mut self, p: &mut Painter, x: f32, y: f32) -> Deep {
        let writes = |laid: &Laid| !laid.lines.is_empty();
        let i = self.laid.partition_point(|laid| laid.top + laid.tall < y);
        // A picture has no letters: the text after it, or the one before.
        let after = self.laid.iter().skip(i).position(writes).map(|by| i + by);
        let Some(i) = after.or_else(|| self.laid.iter().rposition(writes)) else {
            return (0, 0, 0);
        };
        let (block, laid) = (&self.page.blocks[i], &self.laid[i]);
        let style = style(block, self.scale);
        let n = ((y - laid.top) / style.step).max(0.0) as usize;
        let line = laid.lines[n.min(laid.lines.len() - 1)];
        let mut left = style.left;
        for r in line.from.0..=line.to.0 {
            let Some(run) = block.runs.get(r) else {
                break;
            };
            let from = if r == line.from.0 { line.from.1 } else { 0 };
            let to = if r == line.to.0 {
                line.to.1
            } else {
                run.text.len()
            };
            let text = run.text.get(from..to).unwrap_or_default();
            let face = face_of(run, &style);
            let wide = p.spread(text, style.size, face);
            if x < left + wide || r == line.to.0 {
                let wide = |text: &str| p.spread(text, style.size, face);
                return (i, r, from + closest(text, x - left, wide));
            }
            left += wide;
        }
        (i, line.to.0, line.to.1)
    }

    fn word(&self, at: Deep) -> (Deep, Deep) {
        let runs = &self.page.blocks[at.0].runs;
        let (from, to) = runs.get(at.1).map_or((0, 0), |run| word(&run.text, at.2));
        ((at.0, at.1, from), (at.0, at.1, to))
    }

    fn ends(&self) -> (Deep, Option<Deep>) {
        (self.cursor, self.selection().and(self.anchor))
    }

    fn set(&mut self, cursor: Deep, anchor: Option<Deep>) {
        (self.cursor, self.anchor) = (cursor, anchor);
    }
}

fn face_of(run: &Run, style: &Style) -> Face {
    if run.bold && style.face == REGULAR {
        BOLD
    } else {
        style.face
    }
}

fn link_color(dark: f32) -> Color {
    petrel_render::mix(rgb(0x1A6C9C, 1.0), rgb(0x7FC4EA, 1.0), dark)
}

/// A picture somewhere between being asked for and being here.
enum State {
    Asked(u64),
    Here(WebPicture),
    /// It did not come.
    Nothing,
}

struct Shown {
    state: State,
    /// When it was near the screen for the last time.
    used: f64,
}

/// The pictures of all pages.
#[derive(Default)]
pub(super) struct Pictures {
    all: HashMap<String, Shown>,
}

impl Pictures {
    fn is_here(&self, url: &str) -> bool {
        matches!(
            self.all.get(url),
            Some(Shown {
                state: State::Here(_),
                ..
            })
        )
    }

    fn want(&mut self, ui: &mut Ui, url: &str, local: bool) {
        let now = ui.now();
        if let Some(shown) = self.all.get_mut(url) {
            shown.used = now;
            return;
        }
        if ui.system.is_offline() {
            return;
        }
        let asked = ui
            .system
            .net
            .ask(WEB, NetCommand::Picture(url.to_owned(), local));
        let shown = Shown {
            state: State::Asked(asked),
            used: now,
        };
        self.all.insert(url.to_owned(), shown);
    }

    /// True if it was the answer to a question for a picture.
    pub fn hear(&mut self, number: u64, answer: NetAnswer) -> Option<NetAnswer> {
        let NetAnswer::Picture(result) = answer else {
            return Some(answer);
        };
        let asked =
            |shown: &&mut Shown| matches!(shown.state, State::Asked(asked) if asked == number);
        if let Some(shown) = self.all.values_mut().find(asked) {
            shown.state = result.map_or(State::Nothing, State::Here);
        }
        None
    }

    /// Gives up what nobody waits for any more, and forgets the oldest.
    pub fn tidy(&mut self, ui: &mut Ui) {
        let now = ui.now();
        self.all.retain(|_, shown| match shown.state {
            State::Asked(number) if now - shown.used > 1.0 => {
                ui.system.net.cancel(number);
                false
            }
            _ => true,
        });
        let here = |shown: &&Shown| matches!(shown.state, State::Here(_));
        if self.all.values().filter(here).count() > MOST_PICTURES {
            let mut used: Vec<f64> = self
                .all
                .values()
                .filter(here)
                .map(|shown| shown.used)
                .collect();
            used.sort_by(f64::total_cmp);
            let old = used[used.len() - MOST_PICTURES];
            self.all
                .retain(|_, shown| shown.used >= old || shown.used == now);
        }
    }

    /// Pictures that did not come are asked for again.
    pub fn try_again(&mut self) {
        self.all
            .retain(|_, shown| !matches!(shown.state, State::Nothing));
    }

    /// How large it is on the page. Nothing if there is nothing to show.
    fn room(&self, picture: &Picture, most: f32) -> (f32, f32) {
        let real = match self.all.get(&picture.url).map(|shown| &shown.state) {
            Some(State::Nothing) if picture.words.is_empty() => return (0.0, 0.0),
            Some(State::Nothing) => return (most, 46.0),
            Some(State::Here(picture)) => {
                let (w, h) = picture.size;
                Some((w as f32, h as f32))
            }
            _ => None,
        };
        // The page knows how large it should look, and the picture knows its shape.
        let (w, h) = match (real, picture.size) {
            (Some((w, h)), Some((wide, _))) => (wide, h * wide / w),
            (Some(real), None) => real,
            (None, Some(told)) => told,
            (None, None) => (most, most * 0.56),
        };
        // One that is almost as wide as the page takes all of it.
        let scale = if w > most * 0.6 { most / w } else { 1.0 };
        let scale = scale.min(TALLEST / h.max(1.0));
        ((w * scale).max(1.0), (h * scale).max(1.0))
    }

    fn draw(&self, ui: &mut Ui, key: Id, r: Rect, picture: &Picture, down: f32) {
        let t = ui.theme;
        let radius = 12.0_f32.min(r.h / 4.0);
        let state = self.all.get(&picture.url).map(|shown| &shown.state);
        if matches!(state, Some(State::Nothing)) {
            ui.p.shape(r, Look::paint(faded(t.ink, 0.055), radius));
            ui.p.icon(r.x + 23.0, r.center().1, icons::PICTURE, 20.0, t.soft);
            let words = fit(ui.p, &picture.words, 14.0, REGULAR, r.w - 58.0);
            ui.p.text(
                r.x + 44.0,
                r.center().1 + 4.8,
                &words,
                14.0,
                REGULAR,
                t.soft,
                Align::Left,
            );
            return;
        }
        let stamp: Option<&Arc<Stamp>> = match state {
            Some(State::Here(picture)) => Some(&picture.stamp),
            _ => None,
        };
        let come = ui.to(key, if stamp.is_some() { 1.0 } else { 0.0 }, 0.3, 1.0);
        if come < 0.99 {
            ui.p.shape(r, Look::paint(faded(t.ink, 0.055), radius));
            if r.w > 60.0 && r.h > 60.0 {
                let (x, y) = r.center();
                ui.p.icon(x, y, icons::PICTURE, 26.0, faded(t.ink, 0.2));
            }
        }
        if let Some(stamp) = stamp {
            ui.group((0.0, 0.0), 1.0 - down * 0.02, r.center(), come, |ui| {
                ui.p.stamped(r, radius, stamp);
            });
        }
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    fn run(text: &str) -> Run {
        Run {
            text: text.to_owned(),
            ..Run::default()
        }
    }

    fn broken(runs: &[Run], most: usize) -> Vec<String> {
        let text = |line: &Line| {
            let mut text = String::new();
            for (r, run) in runs.iter().enumerate() {
                let from = if r == line.from.0 { line.from.1 } else { 0 };
                let to = if r == line.to.0 {
                    line.to.1
                } else {
                    run.text.len()
                };
                if (line.from.0..=line.to.0).contains(&r) {
                    text += &run.text[from..to];
                }
            }
            text
        };
        lines(runs, most as f32, |_, _| 1.0)
            .iter()
            .map(text)
            .collect()
    }

    #[test]
    fn lines_go_across_runs() {
        let runs = [run("one tw"), run("o three\nfo"), run("ur")];
        assert_eq!(broken(&runs, 8), ["one two ", "three", "four"]);
        assert_eq!(
            broken(&[run("ab ccccccéé d")], 4),
            ["ab ", "cccc", "ccéé ", "d"]
        );
        assert_eq!(broken(&[run("\n\na")], 4), ["", "", "a"]);
        assert_eq!(broken(&[], 4), [""]);
        // Even if nothing fits.
        assert_eq!(broken(&[run("abc")], 0), ["a", "b", "c"]);
    }
}
