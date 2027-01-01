// SPDX-License-Identifier: GPL-3.0-or-later
//! Folders on the home screen: a few apps behind one icon, which opens into a panel.

use petrel_motion::Spring;
use petrel_render::Rect;

use crate::{MARGIN, WIDTH, lerp};

pub(crate) const FOLDERS: usize = 8;
/// So many apps fit one.
pub(crate) const MOST: usize = 12;
pub(crate) const NAME: &str = "Folder";
/// How long a name may be, in bytes.
pub(crate) const LONGEST: usize = 40;
const COLUMNS: usize = 4;
const ROW: f32 = 104.0;
/// From the top of the panel to the middle of the first icons, and from the last ones to its end.
const HEAD: f32 = 108.0;
const FOOT: f32 = 74.0;
/// How many apps are seen while it is closed.
const SEEN: usize = 9;
/// From one small icon to the next and how large they are, in parts of the folder's own one. There
/// are two beside each other, or three.
const TWO: (f32, f32) = (0.40, 0.33);
const THREE: (f32, f32) = (0.275, 0.225);

pub(crate) struct Folder {
    pub name: String,
    /// In their order. Android apps are in here too while they start.
    pub apps: Vec<usize>,
    /// 0 is an icon, 1 the panel.
    pub open: Spring,
    /// How much of its own tile there is. It goes when the last but one app has left.
    pub there: Spring,
    /// 0 is two small icons beside each other, 1 is three.
    dense: Spring,
    /// How far the small icons are moved down, so that they are in the middle.
    down: Spring,
    /// 1 while another icon is above it that would go into it.
    pub swells: Spring,
}

/// How close together the small icons are, and how far they have to move down.
fn layout(count: usize) -> (f64, f64) {
    let (dense, rows, step) = if count > 4 {
        (1.0, 3, THREE.0)
    } else {
        (0.0, 2, TWO.0)
    };
    let used = count.clamp(1, SEEN).div_ceil(rows);
    (dense, f64::from(step) * (rows - used) as f64 / 2.0)
}

impl Folder {
    pub fn new(name: String, apps: Vec<usize>) -> Self {
        let (dense, down) = layout(apps.len());
        Self {
            dense: Spring::new(dense, 0.3, 0.9),
            down: Spring::new(down, 0.3, 0.9),
            swells: Spring::new(0.0, 0.26, 0.8),
            name,
            apps,
            open: Spring::new(0.0, 0.38, 0.84),
            there: Spring::new(1.0, 0.24, 1.0),
        }
    }

    /// All its springs, and how close to their ends they stop.
    pub fn springs(&mut self, count: usize) -> [(&mut Spring, f64); 5] {
        let (dense, down) = layout(count);
        self.dense.set_target(dense);
        self.down.set_target(down);
        [
            (&mut self.open, 0.0005),
            (&mut self.there, 0.004),
            (&mut self.dense, 0.004),
            (&mut self.down, 0.002),
            (&mut self.swells, 0.004),
        ]
    }

    /// Nobody is in it any more.
    pub fn is_gone(&self) -> bool {
        self.apps.is_empty()
    }

    pub fn openness(&self) -> f32 {
        self.open.value() as f32
    }

    /// Where the small icon at a place is, within the folder's own one.
    pub fn small(&self, tile: Rect, at: usize) -> Rect {
        let at = at.min(SEEN - 1);
        let in_grid = |columns: usize, step: f32, size: f32| {
            let middle = (columns - 1) as f32 / 2.0;
            let (x, y) = ((at % columns) as f32, (at / columns) as f32);
            (
                (x - middle) * step * tile.w,
                (y - middle) * step * tile.w,
                size * tile.w,
            )
        };
        let (two, three) = (in_grid(2, TWO.0, TWO.1), in_grid(3, THREE.0, THREE.1));
        let dense = self.dense.value() as f32;
        let size = lerp(two.2, three.2, dense);
        let (cx, cy) = tile.center();
        let x = cx + lerp(two.0, three.0, dense);
        let y = cy + lerp(two.1, three.1, dense) + self.down.value() as f32 * tile.w;
        Rect::new(x - size / 2.0, y - size / 2.0, size, size)
    }
}

/// Whether the one at a place is seen while the folder is closed.
pub(crate) fn is_seen(at: usize) -> bool {
    at < SEEN
}

/// The panel for so many apps. With the keyboard it makes room.
pub(crate) fn panel(count: usize, keyboard: f32) -> Rect {
    let rows = count.div_ceil(COLUMNS).max(1);
    let tall = HEAD + (rows - 1) as f32 * ROW + FOOT;
    let y = 430.0 - tall / 2.0;
    let above = y.min(560.0 - tall).max(64.0);
    let y = lerp(y, above, keyboard);
    Rect::new(MARGIN - 6.0, y, WIDTH - (MARGIN - 6.0) * 2.0, tall)
}

/// The middle of the icon at a place in the panel.
pub(crate) fn slot(panel: Rect, at: usize) -> (f32, f32) {
    let step = (WIDTH - MARGIN * 2.0) / COLUMNS as f32;
    let (column, row) = (at % COLUMNS, at / COLUMNS);
    (
        MARGIN + step * (column as f32 + 0.5),
        panel.y + HEAD + row as f32 * ROW,
    )
}
