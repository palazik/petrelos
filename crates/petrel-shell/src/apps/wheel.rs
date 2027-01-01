// SPDX-License-Identifier: GPL-3.0-or-later
//! A wheel with numbers that a finger turns. It has no end.

use petrel_render::{Align, Rect};

use crate::ui::{Feel, Id, Ui, nth};
use crate::{BOLD, Phase, faded, part};

/// How far apart the numbers are.
const STEP: f32 = 46.0;

pub(crate) struct Wheel {
    /// Where it goes, in numbers. It counts on past the last one.
    at: f32,
    /// Where it was when a finger took it.
    from: f32,
    /// The number that was in the middle last.
    last: f32,
}

impl Wheel {
    pub fn new(value: usize) -> Self {
        let at = value as f32;
        Self {
            at,
            from: at,
            last: at,
        }
    }

    /// Draws it and lets fingers turn it. Returns the number it stops at.
    pub fn show(&mut self, ui: &mut Ui, id: Id, r: Rect, count: usize) -> usize {
        let key = nth(id, 1);
        let all = count as f32;
        for s in ui.drag(id, r) {
            match s.phase {
                Phase::Down => self.from = self.last,
                Phase::Move => self.at = self.from - (s.y - s.y0) / STEP,
                Phase::Up if (s.y - s.y0).abs() < 8.0 => {
                    // A tap on a number brings it to the middle.
                    let by = ((s.y - r.center().1) / STEP).round().clamp(-1.0, 1.0);
                    self.at = (self.from + by).round();
                }
                Phase::Up | Phase::Cancel => {
                    self.at = (self.at - (s.vy * 0.16 / STEP).clamp(-20.0, 20.0)).round();
                }
            }
        }
        let held = ui.held(id);
        if !held {
            self.at = self.at.round();
        }
        let shown = ui.to(key, self.at, if held { 0.05 } else { 0.42 }, 0.95);
        if shown.round() != self.last.round() {
            ui.feel(Feel::Tick);
        }
        self.last = shown;
        let (x, y) = r.center();
        let (ink, near) = (ui.theme.ink, shown.round());
        ui.clipped(r, |ui| {
            for i in -2..=2 {
                let number = near + i as f32;
                let far = number - shown;
                let fades = 1.0 - part(far.abs(), 0.35, 1.9) * 0.86;
                let size = 34.0 - 10.0 * part(far.abs(), 0.0, 1.5);
                let text = format!("{:02}", number.rem_euclid(all) as usize);
                let y = y + far * STEP * (1.0 - 0.07 * far.abs()) + size * 0.36;
                let color = faded(ink, fades);
                ui.p.text(x, y, &text, size, BOLD, color, Align::Center);
            }
        });
        self.at.round().rem_euclid(all) as usize
    }
}
