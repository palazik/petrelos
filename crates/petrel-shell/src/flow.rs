// SPDX-License-Identifier: GPL-3.0-or-later
//! Lists that never jump: a new row makes room for itself, one that leaves closes the gap, and one
//! that changes places slides there.

use std::hash::{DefaultHasher, Hash, Hasher};

use petrel_motion::Spring;
use petrel_render::Rect;

use crate::ui::Ui;

struct Row<T> {
    key: u64,
    value: T,
    /// Its number in the list, or none while it leaves.
    at: Option<usize>,
    /// From 0 to 1, how much of its room it has.
    there: Spring,
    /// How far it still is from its place.
    slip: Spring,
    place: f32,
    tall: f32,
    /// The rows have another order than before.
    moved: bool,
}

pub(crate) struct Flow<T> {
    rows: Vec<Row<T>>,
    /// The frame in which it was on the screen last.
    frame: u64,
    /// Something is still on its way.
    pub moves: bool,
}

impl<T> Default for Flow<T> {
    fn default() -> Self {
        Self {
            rows: Vec::new(),
            frame: 0,
            moves: false,
        }
    }
}

/// Tells rows apart.
pub(crate) fn key(of: impl Hash) -> u64 {
    let mut hasher = DefaultHasher::new();
    of.hash(&mut hasher);
    hasher.finish()
}

impl<T> Flow<T> {
    /// What is in the list now, each with its key. Nothing moves if the list was not on the screen in
    /// the frame before.
    pub fn set(&mut self, ui: &Ui, new: impl IntoIterator<Item = (u64, T)>) {
        let frame = ui.frame();
        let known = self.frame + 1 >= frame;
        self.frame = frame;
        if !known {
            self.rows.clear();
        }
        self.fill(new, known);
    }

    fn fill(&mut self, new: impl IntoIterator<Item = (u64, T)>, known: bool) {
        let mut old: Vec<Option<Row<T>>> = self.rows.drain(..).map(Some).collect();
        let before: Vec<u64> = old.iter().flatten().map(|row| row.key).collect();
        let (mut last, mut mixed) = (None, false);
        for (at, (key, value)) in new.into_iter().enumerate() {
            // Two can look the same. Then the first one that is left is taken.
            let was = old
                .iter()
                .position(|row| row.as_ref().is_some_and(|row| row.key == key));
            let mut row = match was.and_then(|was| old[was].take()) {
                Some(row) => Row { value, ..row },
                None => Row {
                    key,
                    value,
                    at: None,
                    there: Spring::new(if known { 0.0 } else { 1.0 }, 0.34, 0.95),
                    slip: Spring::new(0.0, 0.36, 0.9),
                    place: 0.0,
                    tall: 0.0,
                    moved: false,
                },
            };
            row.at = Some(at);
            row.moved = was.is_some();
            mixed |= was.is_some() && was < last;
            row.there.set_target(1.0);
            last = last.max(was);
            self.rows.push(row);
        }
        if !mixed {
            self.rows.iter_mut().for_each(|row| row.moved = false);
        }
        // Those that leave stay behind the one that was before them.
        for (i, row) in old.into_iter().enumerate() {
            let Some(mut row) = row else {
                continue;
            };
            row.at = None;
            row.there.set_target(0.0);
            let above = i.checked_sub(1).map(|above| before[above]);
            let above = above.and_then(|key| self.rows.iter().position(|row| row.key == key));
            self.rows.insert(above.map_or(0, |above| above + 1), row);
        }
    }

    /// Finds the places below `top`, for rows that are as tall as `tall` says. Returns how tall all of
    /// them are together.
    pub fn arrange(&mut self, ui: &mut Ui, top: f32, tall: impl FnMut(&mut Ui, &T) -> f32) -> f32 {
        let dt = ui.dt();
        let (sum, moving) = self.place(ui, dt, top, tall);
        self.moves = moving;
        if moving {
            ui.keep_moving();
        }
        sum
    }

    fn place<C>(
        &mut self,
        context: &mut C,
        dt: f64,
        top: f32,
        mut tall: impl FnMut(&mut C, &T) -> f32,
    ) -> (f32, bool) {
        let mut y = top;
        let mut moving = false;
        for row in &mut self.rows {
            row.there.advance(dt);
            if std::mem::take(&mut row.moved) {
                // It goes on from where it is seen.
                row.slip.jump(f64::from(row.place - y));
                row.slip.set_target(0.0);
            }
            row.slip.advance(dt);
            moving |= !row.there.settled(0.002) | !row.slip.settled(0.2);
            row.tall = tall(context, &row.value);
            row.place = y + row.slip.value() as f32;
            y += row.tall * row.there.value().max(0.0) as f32;
        }
        self.rows
            .retain(|row| row.at.is_some() || row.there.value() > 0.004);
        (y - top, moving)
    }

    /// Draws the rows from above. A row that leaves has no number, and no finger reaches it.
    pub fn draw(&self, ui: &mut Ui, mut draw: impl FnMut(&mut Ui, &T, Option<usize>, Rect)) {
        for row in &self.rows {
            let there = row.there.value().clamp(0.0, 1.0) as f32;
            let r = Rect::new(0.0, row.place, crate::WIDTH, row.tall);
            let deaf = ui.deaf;
            ui.deaf |= row.at.is_none();
            if there > 0.998 {
                draw(ui, &row.value, row.at, r);
            } else {
                let seen = Rect::new(r.x, r.y, r.w, r.h * there);
                ui.clipped(seen, |ui| {
                    ui.group((0.0, 0.0), 1.0, (0.0, 0.0), there, |ui| {
                        draw(ui, &row.value, row.at, r)
                    });
                });
            }
            ui.deaf = deaf;
        }
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    fn set(flow: &mut Flow<char>, text: &str) {
        flow.fill(text.chars().map(|c| (key(c), c)), true);
    }

    fn frame(flow: &mut Flow<char>) -> (f32, bool) {
        flow.place(&mut (), 1.0 / 120.0, 0.0, |(), _| 10.0)
    }

    fn rest(flow: &mut Flow<char>) -> f32 {
        for _ in 0..240 {
            let (tall, moving) = frame(flow);
            if !moving {
                return tall;
            }
        }
        panic!("it never comes to rest");
    }

    fn places(flow: &Flow<char>) -> Vec<(char, f32)> {
        let rows = flow.rows.iter();
        rows.map(|row| (row.value, row.place.round())).collect()
    }

    #[test]
    fn rows_come_and_go_without_a_jump() {
        let mut flow = Flow::default();
        flow.fill("abc".chars().map(|c| (key(c), c)), false);
        assert_eq!(frame(&mut flow).0, 30.0);
        set(&mut flow, "ac");
        let (tall, moving) = frame(&mut flow);
        assert!(tall > 28.0 && moving, "{tall}");
        assert_eq!(flow.rows[1].at, None);
        assert_eq!(rest(&mut flow).round(), 20.0);
        assert_eq!(places(&flow), [('a', 0.0), ('c', 10.0)]);
        set(&mut flow, "xac");
        assert!(frame(&mut flow).0 < 22.0);
        assert_eq!(rest(&mut flow).round(), 30.0);
    }

    #[test]
    fn a_row_that_comes_back_turns_around() {
        let mut flow = Flow::default();
        flow.fill("ab".chars().map(|c| (key(c), c)), false);
        frame(&mut flow);
        set(&mut flow, "a");
        for _ in 0..12 {
            frame(&mut flow);
        }
        let (half, _) = frame(&mut flow);
        assert!(half > 11.0 && half < 19.0, "{half}");
        set(&mut flow, "ab");
        let (next, _) = frame(&mut flow);
        assert!((next - half).abs() < 2.0, "{half} {next}");
        assert_eq!(rest(&mut flow).round(), 20.0);
        assert_eq!(flow.rows.len(), 2);
    }

    #[test]
    fn rows_change_places() {
        let mut flow = Flow::default();
        flow.fill("abc".chars().map(|c| (key(c), c)), false);
        frame(&mut flow);
        set(&mut flow, "cab");
        frame(&mut flow);
        // Every row is still close to where it was.
        for (c, place) in places(&flow) {
            let was = match c {
                'a' => 0.0,
                'b' => 10.0,
                _ => 20.0,
            };
            assert!((place - was).abs() < 4.0, "{c} {place}");
        }
        rest(&mut flow);
        assert_eq!(places(&flow), [('c', 0.0), ('a', 10.0), ('b', 20.0)]);
    }

    #[test]
    fn two_that_look_the_same_are_two() {
        let mut flow = Flow::default();
        flow.fill("aa".chars().map(|c| (key(c), c)), false);
        set(&mut flow, "aa");
        assert_eq!(rest(&mut flow).round(), 20.0);
        set(&mut flow, "a");
        assert_eq!(rest(&mut flow).round(), 10.0);
    }
}
