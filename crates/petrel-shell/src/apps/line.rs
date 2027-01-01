// SPDX-License-Identifier: GPL-3.0-or-later
//! One line of text that is typed.

use petrel_render::{Align, Look, Rect};

use crate::marking::{Lines, Paper, shown};
use crate::ui::{Id, Ui, nth};
use crate::writing::{End, Writing};
use crate::{REGULAR, faded};

const SIZE: f32 = 18.0;

/// Draws the line and writes what is typed into it. `most` is how many bytes it may have. True if
/// Enter was tapped.
pub(crate) fn field(
    ui: &mut Ui,
    id: Id,
    r: Rect,
    (line, hint, most): (&mut Writing, &str, usize),
) -> bool {
    let typed = ui.write(id, line, Paper::line(most));
    let y = r.center().1 + 6.0;
    if line.text.is_empty() {
        let color = faded(ui.theme.ink, 0.38);
        ui.p.text(r.x + 3.0, y, hint, SIZE, REGULAR, color, Align::Left);
    }
    show(ui, id, (r, r), line, Set::plain(SIZE));
    typed.enter
}

/// How a line is set.
#[derive(Clone, Copy)]
pub(crate) struct Set {
    pub size: f32,
    /// Letters are dots.
    pub dots: bool,
    /// It cannot be copied.
    pub secret: bool,
}

impl Set {
    pub const fn plain(size: f32) -> Self {
        Self {
            size,
            dots: false,
            secret: false,
        }
    }
}

/// Draws a line that can be longer than its place, and lets a finger place the cursor and select.
/// `touch` is where it can be touched, and `r` is where the text goes.
pub(crate) fn show(ui: &mut Ui, id: Id, (touch, r): (Rect, Rect), line: &mut Writing, set: Set) {
    let t = ui.theme;
    let (size, middle) = (set.size, r.center().1);
    let all = [(0, line.text.len())];
    let mut held = line.held.take();
    let mut lines = Lines {
        left: r.x - line.shift,
        writing: line,
        rows: &all,
        top: middle - 13.0,
        step: 26.0,
        size,
        dots: set.dots,
    };
    ui.touch_text(id, touch, &mut lines, &mut held);
    lines.writing.held = held;
    let focused = ui.focused(id);

    // It follows the end that moves, or the cursor.
    let eye = match (ui.memory.marking.held(), lines.writing.anchor) {
        (Some(End::Anchor), Some(anchor)) if focused => anchor,
        _ => lines.writing.cursor,
    };
    let eye = lines.place(ui.p, eye).0 - lines.left;
    let text = shown(&lines.writing.text, set.dots);
    let most = (ui.p.spread(&text, size, REGULAR) + 4.0 - r.w).max(0.0);
    let shift = lines.writing.shift;
    let goal = shift
        .clamp((eye + 4.0 - r.w).max(0.0), eye.max(0.0))
        .min(most);
    let part = if focused {
        1.0 - (-ui.dt() * 24.0).exp() as f32
    } else {
        1.0
    };
    let next = shift + (goal - shift) * part;
    let next = if (goal - next).abs() < 0.2 {
        goal
    } else {
        next
    };
    if next != goal {
        ui.keep_moving();
    }
    lines.writing.shift = next;
    lines.left = r.x - next;

    let y = middle + size * 0.34;
    ui.clipped(r.grow(1.0), |ui| {
        if focused {
            lines.light(ui);
        }
        ui.p.text(lines.left, y, &text, size, REGULAR, t.ink, Align::Left);
        if focused {
            let at = ui.to(nth(id, 1), eye, 0.09, 1.0);
            if lines.writing.selection().is_none() {
                let mark = Rect::new(lines.left + at, middle - 12.0, 2.2, 24.0);
                ui.p.shape(mark, Look::paint(t.accent, 1.1));
            }
        }
    });
    if focused {
        lines.mark(ui, id, r.grow(4.0), set.secret);
    }
}
