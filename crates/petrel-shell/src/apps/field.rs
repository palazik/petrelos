// SPDX-License-Identifier: GPL-3.0-or-later
//! One line to write in. It follows the cursor if there is more in it than fits.

use petrel_render::{Align, Look, Rect};

use super::line::{self, Set};
use super::notes::Writing;
use crate::marking::Paper;
use crate::ui::{Id, Ui, nth};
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

impl Field {
    pub fn text(&self) -> &str {
        &self.writing.text
    }

    pub fn set(&mut self, text: &str) {
        self.writing = Writing::of(text);
    }

    /// Takes in what was typed. `exact` is for what has no sentences in it.
    pub fn typed(&mut self, ui: &mut Ui, id: Id, exact: bool, most: usize) -> Typed {
        let typed = ui.write(id, &mut self.writing, Paper::line(most));
        if exact && ui.focused(id) {
            ui.memory.exact = true;
        }
        Typed {
            changed: typed.changed,
            enter: typed.enter,
        }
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
        ui.p.shape(r, Look::paint(t.card, (r.h / 2.0).min(24.0)));
        ui.p.icon(r.x + 26.0, y, icon, 20.0, t.soft);
        if !full {
            let color = crate::faded(t.ink, 0.45);
            ui.p.text(area.x, y + 6.0, hint, SIZE, REGULAR, color, Align::Left);
        }
        line::show(ui, id, (r, area), &mut self.writing, Set::plain(SIZE));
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
}
