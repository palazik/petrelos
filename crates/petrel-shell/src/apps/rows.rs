// SPDX-License-Identifier: GPL-3.0-or-later
//! Cards with rows, and parts of a page, that make room for themselves and give it back without a jump.

use petrel_render::{Look, Rect};

use crate::flow::Flow;
use crate::ui::{Id, Ui};
use crate::{MARGIN, WIDTH};

const LEFT: f32 = MARGIN - 4.0;
const WIDE: f32 = WIDTH - LEFT * 2.0;

/// Something that is on the page only if `there`. It leaves as softly as it comes.
pub(super) fn part(ui: &mut Ui, key: Id, there: bool, draw: impl FnOnce(&mut Ui)) {
    let shown = ui.to(key, f32::from(u8::from(there)), 0.34, 1.0);
    let shown = shown.clamp(0.0, 1.0);
    if shown < 0.004 {
        return;
    }
    let (top, deaf) = (ui.y, ui.deaf);
    ui.deaf |= !there;
    ui.group((0.0, 0.0), 1.0, (0.0, 0.0), shown, draw);
    ui.deaf = deaf;
    ui.y = top + (ui.y - top) * shown;
}

/// A card with a row for everything in a list. A row that leaves has no number.
pub(super) fn card<T>(
    ui: &mut Ui,
    flow: &mut Flow<T>,
    tall: f32,
    mut draw: impl FnMut(&mut Ui, &T, Option<usize>, Rect),
) {
    let top = ui.y;
    let all = flow.arrange(ui, top, |_, _| tall);
    if all > 1.0 {
        let r = Rect::new(LEFT, top, WIDE, all);
        ui.p.shape(r, Look::paint(ui.theme.card, 24.0_f32.min(all / 2.0)));
    }
    flow.draw(ui, |ui, value, at, r| {
        let r = Rect::new(LEFT, r.y, WIDE, r.h);
        if r.y > top + 0.5 {
            let line = Rect::new(r.x + 16.0, r.y, r.w - 32.0, 0.8);
            ui.p.shape(line, Look::paint(ui.theme.line, 0.0));
        }
        draw(ui, value, at, r);
    });
    ui.y = top + all;
}
