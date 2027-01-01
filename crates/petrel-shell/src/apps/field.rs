// SPDX-License-Identifier: GPL-3.0-or-later
//! One line to write in. It follows the cursor if there is more in it than fits.

use petrel_render::{Align, Look, Painter, Rect};

use super::notes::Writing;
use crate::ui::{Feel, Id, Key, Ui, nth};
use crate::{REGULAR, icons, ui::Style};

const SIZE: f32 = 17.0;

#[derive(Default)]
pub(super) struct Field {
    writing: Writing,
}

/// What was done with it since the last frame.
#[derive(Clone, Copy, Default)]
pub(super) struct Typed {
    pub changed: bool,
    pub enter: bool,
}

/// How far the cursor is from the start of the line.
fn spread(p: &mut Painter, text: &str) -> f32 {
    p.width(text, SIZE, REGULAR) + text.chars().count() as f32 * 0.002 * SIZE
}

impl Field {
    pub fn text(&self) -> &str {
        &self.writing.text
    }

    pub fn set(&mut self, text: &str) {
        text.clone_into(&mut self.writing.text);
        self.writing.cursor = text.len();
    }

    /// Takes in what was typed. `exact` is for what has no sentences in it.
    pub fn typed(&mut self, ui: &mut Ui, id: Id, exact: bool, most: usize) -> Typed {
        let mut done = Typed::default();
        for key in ui.typed(id) {
            match key {
                Key::Enter => done.enter = true,
                Key::Char(_) if self.writing.text.len() >= most => ui.feel(Feel::Heavy),
                key => {
                    let before = self.writing.text.len();
                    self.writing.press(key);
                    done.changed |= self.writing.text.len() != before;
                }
            }
        }
        if exact && ui.focused(id) {
            ui.memory.exact = true;
        }
        done
    }

    /// Draws it with a sign in front, and with a way to empty it. True if that was used.
    pub fn show(
        &mut self,
        ui: &mut Ui,
        id: Id,
        r: Rect,
        icon: petrel_render::Icon,
        hint: &str,
    ) -> bool {
        let t = ui.theme;
        let y = r.center().1;
        let full = !self.writing.text.is_empty();
        let end = if full { 50.0 } else { 16.0 };
        let area = Rect::new(r.x + 46.0, r.y, r.w - 46.0 - end, r.h);
        let text = &self.writing.text;
        let caret = spread(ui.p, &text[..self.writing.cursor]);
        let by = (caret + 4.0 - area.w).max(0.0);
        ui.hot(id, r, crate::ui::Kind::Tap);
        if let Some((x, _)) = ui.tapped(id) {
            if ui.focused(id) {
                self.writing.cursor = self.nearest(ui.p, x - area.x + by);
            }
            ui.focus(id);
        }
        ui.p.shape(r, Look::paint(t.card, (r.h / 2.0).min(24.0)));
        ui.p.icon(r.x + 26.0, y, icon, 20.0, t.soft);
        let text = &self.writing.text;
        ui.clipped(area, |ui| {
            let base = y + 6.0;
            if !full {
                let hint_color = crate::faded(t.ink, 0.45);
                ui.p.text(area.x, base, hint, SIZE, REGULAR, hint_color, Align::Left);
            }
            ui.p.text(area.x - by, base, text, SIZE, REGULAR, t.ink, Align::Left);
            if ui.focused(id) {
                let at = ui.to(nth(id, 1), caret - by, 0.09, 1.0);
                let line = Rect::new(area.x + at, y - 12.0, 2.2, 24.0);
                ui.p.shape(line, Look::paint(t.accent, 1.1));
            }
        });
        if !full {
            return false;
        }
        let at = (r.x + r.w - 26.0, y);
        let emptied = ui.round(nth(id, 2), at, 30.0, icons::CLOSE, Style::Quiet);
        if emptied {
            self.writing = Writing::default();
            ui.focus(id);
        }
        emptied
    }

    /// The place between two letters that is closest to `x`.
    fn nearest(&self, p: &mut Painter, x: f32) -> usize {
        let text = &self.writing.text;
        let ends = text.char_indices().map(|(at, _)| at).chain([text.len()]);
        let mut best = (f32::MAX, 0);
        for at in ends {
            let away = (spread(p, &text[..at]) - x).abs();
            if away < best.0 {
                best = (away, at);
            }
        }
        best.1
    }
}
