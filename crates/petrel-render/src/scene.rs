// SPDX-License-Identifier: GPL-3.0-or-later
//! What to draw. A frame is a list of items, rebuilt from the state of the interface each time.

use std::sync::Arc;
use std::sync::atomic::{AtomicU64, Ordering};

use bytemuck::{Pod, Zeroable};

use crate::paper::Paper;

/// A colour that is not premultiplied: red, green, blue, opacity.
pub type Color = [f32; 4];

/// Reads `0xRRGGBB`.
pub const fn rgb(hex: u32, alpha: f32) -> Color {
    [
        ((hex >> 16) & 255) as f32 / 255.0,
        ((hex >> 8) & 255) as f32 / 255.0,
        (hex & 255) as f32 / 255.0,
        alpha,
    ]
}

pub fn mix(a: Color, b: Color, t: f32) -> Color {
    std::array::from_fn(|i| a[i] + (b[i] - a[i]) * t)
}

#[derive(Clone, Copy, Debug, Default, PartialEq)]
pub struct Rect {
    pub x: f32,
    pub y: f32,
    pub w: f32,
    pub h: f32,
}

impl Rect {
    pub const fn new(x: f32, y: f32, w: f32, h: f32) -> Self {
        Self { x, y, w, h }
    }

    pub fn center(&self) -> (f32, f32) {
        (self.x + self.w / 2.0, self.y + self.h / 2.0)
    }

    pub fn contains(&self, x: f32, y: f32) -> bool {
        x >= self.x && x < self.x + self.w && y >= self.y && y < self.y + self.h
    }

    pub fn grow(&self, by: f32) -> Self {
        Self::new(
            self.x - by,
            self.y - by,
            self.w + by * 2.0,
            self.h + by * 2.0,
        )
    }

    /// The same shape at `scale` of its size, around a point.
    pub fn scaled(&self, scale: f32, (x, y): (f32, f32)) -> Self {
        Self::new(
            x + (self.x - x) * scale,
            y + (self.y - y) * scale,
            self.w * scale,
            self.h * scale,
        )
    }
}

/// The same layout as `Item` in item.glsl.
#[repr(C)]
#[derive(Clone, Copy, Debug, Pod, Zeroable)]
pub(crate) struct Item {
    pub rect: [f32; 4],
    pub clip: [f32; 4],
    pub fill: Color,
    pub lit: Color,
    pub look: [f32; 4],
    pub more: [f32; 4],
}

pub(crate) const SHAPE: f32 = 0.0;
pub(crate) const GLYPH: f32 = 1.0;
pub(crate) const PICTURE: f32 = 2.0;
pub(crate) const FUSED: f32 = 3.0;
pub(crate) const SHADOW: f32 = 4.0;
pub(crate) const MEMBER: f32 = 5.0;
pub(crate) const LINE: f32 = 6.0;
pub(crate) const VEIL: f32 = 7.0;
/// The place of the mask, plus one, is added to the kind as a multiple of this.
pub(crate) const KINDS: f32 = 8.0;

/// The blur level of glass that is as soft as the veil it is on. As in item.glsl.
pub(crate) const OF_VEIL: f32 = 100.0;

/// Where the light on a shape is.
#[derive(Clone, Copy, Debug)]
pub enum Light {
    None,
    /// Lit within `reach` of a point.
    Around {
        x: f32,
        y: f32,
        reach: f32,
        color: Color,
    },
    /// Lit from the left edge up to `x`.
    UpTo {
        x: f32,
        color: Color,
    },
}

/// What a shape lets through of the things behind it, always blurred.
#[derive(Clone, Copy, Debug, PartialEq)]
pub enum Glass {
    /// Nothing: it is plain paint.
    None,
    /// Blurred this far. Each step doubles it, and a whole number needs half the work.
    Own(f32),
    /// As soft as the veil that the shape is on. That is the cheapest.
    OfVeil,
}

/// How a shape looks.
#[derive(Clone, Copy, Debug)]
pub struct Look {
    pub radius: f32,
    pub fill: Color,
    pub glass: Glass,
    pub light: Light,
}

impl Look {
    pub fn paint(fill: Color, radius: f32) -> Self {
        Self {
            radius,
            fill,
            glass: Glass::None,
            light: Light::None,
        }
    }

    pub fn glass(tint: Color, radius: f32, glass: Glass) -> Self {
        Self {
            glass,
            ..Self::paint(tint, radius)
        }
    }

    pub fn lit(self, light: Light) -> Self {
        Self { light, ..self }
    }
}

/// How much red, green and blue of the picture go into the red, the green and the blue of the screen.
#[derive(Clone, Copy, Debug, PartialEq)]
pub struct Tone(pub [[f32; 3]; 3]);

impl Tone {
    pub const PLAIN: Self = Self([[1.0, 0.0, 0.0], [0.0, 1.0, 0.0], [0.0, 0.0, 1.0]]);

    /// More or less colour: 0 is grey, 1 as it is.
    pub fn colourful(much: f32) -> Self {
        const SEEN: [f32; 3] = [0.2126, 0.7152, 0.0722];
        Self(std::array::from_fn(|to| {
            std::array::from_fn(|from| {
                SEEN[from] * (1.0 - much) + if to == from { much } else { 0.0 }
            })
        }))
    }

    /// Then each colour only this strong.
    pub fn times(self, by: [f32; 3]) -> Self {
        Self(std::array::from_fn(|to| self.0[to].map(|v| v * by[to])))
    }

    /// As the shader wants it: column by column, with four numbers in each.
    pub(crate) fn columns(self) -> [[f32; 4]; 3] {
        std::array::from_fn(|from| [self.0[0][from], self.0[1][from], self.0[2][from], 0.0])
    }
}

/// A picture from a file.
#[derive(Debug)]
pub struct Photo {
    pub(crate) id: u64,
    pub(crate) size: (u32, u32),
    /// Red, green, blue and an unused byte for each pixel, row by row.
    pub(crate) pixels: Vec<u8>,
}

impl Photo {
    /// How wide and how tall one can be. There is room for one more pixel at the edges.
    pub const MOST: u32 = PLATE - 1;

    /// `None` if the pixels do not fit the size, or the size does not fit the renderer.
    pub fn new(size: (u32, u32), pixels: Vec<u8>) -> Option<Self> {
        static NEXT: AtomicU64 = AtomicU64::new(1);
        let fits = (1..=Self::MOST).contains(&size.0) && (1..=Self::MOST).contains(&size.1);
        let whole = pixels.len() == size.0 as usize * size.1 as usize * 4;
        (fits && whole).then(|| Self {
            id: NEXT.fetch_add(1, Ordering::Relaxed),
            size,
            pixels,
        })
    }

    /// Every photo has a number of its own, above 0.
    pub fn id(&self) -> u64 {
        self.id
    }

    pub fn size(&self) -> (u32, u32) {
        self.size
    }

    pub fn pixels(&self) -> &[u8] {
        &self.pixels
    }
}

/// How wide and how tall the renderer's own copy of a photo is.
pub(crate) const PLATE: u32 = 2048;
/// In the last number of a picture's item: it shows the photo.
pub(crate) const OF_PHOTO: f32 = 2.0;
/// The same for a part of the sheet.
pub(crate) const OF_SHEET: f32 = 3.0;

/// The two places where a veil can hang. Each blurs everything that was drawn before it.
#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub enum Behind {
    /// Between the home screen and the apps.
    Apps,
    /// Between all of that and the controls.
    Front,
}

/// A blur over the whole screen that comes and goes without a jump.
#[derive(Clone, Copy, Debug, PartialEq)]
pub struct Veil {
    /// 0 is sharp. Up to 1 a slightly soft picture comes in over the sharp one, and from there on each
    /// step blurs twice as far.
    pub strength: f32,
    /// Lies over all of it.
    pub tint: Color,
}

/// Where a veil hangs, and what is asked of it.
#[derive(Clone, Copy, Debug)]
pub(crate) struct Hung {
    /// Everything before this item is behind it. If the veil can be seen, this is the veil itself.
    pub at: usize,
    pub seen: bool,
    pub strength: f32,
    /// Some glass shows the same as the veil.
    pub shared: bool,
    /// The lowest and the highest level that glass in front of it wants for itself.
    pub own: Option<(f32, f32)>,
}

/// All things from back to front, with up to two veils between them.
#[derive(Clone, Default)]
pub struct Scene {
    pub(crate) items: Vec<Item>,
    pub(crate) veils: [Option<Hung>; 2],
    /// Where the wallpaper is in the list.
    pub(crate) ground: Option<usize>,
    /// Left, top, right and bottom of what an app covers. The wallpaper and the veil on it are not
    /// drawn there.
    pub(crate) hole: Option<[f32; 4]>,
    pub(crate) paper: Option<Paper>,
    pub(crate) photo: Option<Arc<Photo>>,
    /// Is the wallpaper instead of the paper.
    pub(crate) backdrop: Option<Arc<Photo>>,
    /// What the screen does to all colours, or nothing.
    pub(crate) tone: Option<Tone>,
    /// How often the sheet had begun again when this was made.
    pub(crate) sheet: u64,
}

impl Scene {
    /// The wallpaper. It is painted again only when it changes.
    pub fn set_paper(&mut self, paper: Paper) {
        self.paper = Some(paper);
    }

    /// The photo that `Painter::photo` shows. A new one takes a few frames to arrive on the GPU, and is
    /// not drawn before.
    pub fn set_photo(&mut self, photo: Option<Arc<Photo>>) {
        self.photo = photo;
    }

    /// A photo as the wallpaper. Until it has arrived on the GPU, the last wallpaper stays.
    pub fn set_backdrop(&mut self, photo: Option<Arc<Photo>>) {
        self.backdrop = photo;
    }

    /// Changes the colours of the whole screen.
    pub fn set_tone(&mut self, tone: Option<Tone>) {
        self.tone = tone;
    }

    pub fn clear(&mut self) {
        self.items.clear();
        self.veils = [None; 2];
        self.ground = None;
        self.hole = None;
    }

    /// All that is drawn, to compare two frames.
    pub fn bytes(&self) -> &[u8] {
        bytemuck::cast_slice(&self.items)
    }

    /// How many things there are to draw.
    pub fn len(&self) -> usize {
        self.items.len()
    }

    pub fn is_empty(&self) -> bool {
        self.items.is_empty()
    }

    /// How strong a veil is, or 0 where none hangs.
    pub fn strength(&self, behind: Behind) -> f32 {
        self.veils[behind as usize].map_or(0.0, |veil| veil.strength)
    }
}
