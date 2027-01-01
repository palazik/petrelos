// SPDX-License-Identifier: GPL-3.0-or-later
//! Draws the interface with Vulkan. It does not open a device or show anything itself, so the phone
//! and a window on a PC use the same code.

mod gpu;
mod painter;
mod paper;
mod plan;
mod scene;
mod sheet;
mod smaller;
mod text;

pub use gpu::{Gpu, Renderer, SLOTS, Target, features};
pub use painter::{Align, Drop, Painter, Place};
pub use paper::{Land, Paper};
pub use plan::{Cost, Plan, Planner};
pub use scene::{Behind, Color, Glass, Light, Look, Photo, Rect, Scene, Tone, Veil, mix, rgb};
pub use sheet::Stamp;
pub use smaller::Smaller;
pub use text::{Face, Icon, Text};
