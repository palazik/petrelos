// SPDX-License-Identifier: GPL-3.0-or-later
//! One line of text that is typed.

use petrel_render::{Align, Look, Rect};

use super::notes::Writing;
use crate::ui::{Feel, Id, Key, Ui, nth};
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
    let mut entered = false;
    for key in ui.typed(id) {
        match key {
            Key::Enter => entered = true,
            Key::Char(c) if line.text.len() + c.len_utf8() > most => ui.feel(Feel::Heavy),
            key => {
                line.press(key);
            }
        }
    }
    if ui.tap(id, r) {
        ui.focus(id);
    }
    let t = ui.theme;
    let y = r.center().1 + 6.0;
    // As the painter sets it: letters this small are a little apart.
    let before = &line.text[..line.cursor];
    let caret = ui.p.width(before, SIZE, REGULAR) + before.chars().count() as f32 * 0.0015 * SIZE;
    // It follows the cursor.
    let by = (caret + 4.0 - r.w).max(0.0);
    ui.clipped(r, |ui| {
        if line.text.is_empty() {
            let color = faded(t.ink, 0.38);
            ui.p.text(r.x + 3.0, y, hint, SIZE, REGULAR, color, Align::Left);
        }
        ui.p.text(r.x - by, y, &line.text, SIZE, REGULAR, t.ink, Align::Left);
        if ui.focused(id) {
            let at = ui.to(nth(id, 1), caret - by, 0.09, 1.0);
            let mark = Rect::new(r.x + at, r.center().1 - 12.0, 2.2, 24.0);
            ui.p.shape(mark, Look::paint(t.accent, 1.1));
        }
    });
    entered
}
