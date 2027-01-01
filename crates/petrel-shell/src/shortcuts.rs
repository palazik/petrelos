// SPDX-License-Identifier: GPL-3.0-or-later
//! What a quick press or tap does, as the user chose it.

use petrel_render::Icon;

use crate::apps::{APPS, NOTES};
use crate::icons;
use crate::system::System;

/// The power key pressed twice, and the two corners of the lock screen.
pub(crate) const PLACES: [(&str, &str); 3] = [
    ("Press power twice", "power"),
    ("Left corner", "left"),
    ("Right corner", "right"),
];
pub(crate) const POWER: usize = 0;
/// The left corner, and the right one after it.
pub(crate) const CORNERS: usize = 1;

#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub(crate) enum Shortcut {
    Nothing,
    Torch,
    App(usize),
}

impl Shortcut {
    pub fn name(self) -> &'static str {
        match self {
            Self::Nothing => "Nothing",
            Self::Torch => "Torch",
            Self::App(app) => APPS[app].name,
        }
    }

    pub fn by_name(name: &str) -> Option<Self> {
        match name {
            "Nothing" => Some(Self::Nothing),
            "Torch" => Some(Self::Torch),
            name => APPS.iter().position(|app| app.name == name).map(Self::App),
        }
    }

    /// The sign for it. `None` if it does nothing on this phone.
    pub fn icon(self, system: &System) -> Option<Icon> {
        match self {
            Self::Torch if system.can_light => Some(icons::TORCH),
            Self::App(app) => Some(APPS[app].icon),
            _ => None,
        }
    }

    /// All there are to choose from.
    pub fn all(can_light: bool) -> impl Iterator<Item = Self> {
        let torch = can_light.then_some(Self::Torch);
        let apps = (0..APPS.len()).map(Self::App);
        [Self::Nothing].into_iter().chain(torch).chain(apps)
    }
}

#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub(crate) struct Shortcuts {
    /// Two taps where nothing is switch the screen off.
    pub taps: bool,
    pub of: [Shortcut; PLACES.len()],
}

impl Default for Shortcuts {
    fn default() -> Self {
        Self {
            taps: false,
            of: [Shortcut::Nothing, Shortcut::Torch, Shortcut::App(NOTES)],
        }
    }
}
