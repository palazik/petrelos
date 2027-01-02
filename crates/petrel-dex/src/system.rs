// SPDX-License-Identifier: GPL-3.0-or-later
//! The resources that belong to Android itself, as far as apps ask for them: colours, a few texts, and
//! themes. The numbers are Android's, the looks are PetrelOS's own. Pictures are only names here, which
//! start with `@petrel/`. The runtime draws them.
use crate::res::{Bag, Name, Value, kind};
use std::collections::{BTreeMap, HashMap};
use std::sync::OnceLock;

/// The version of Android whose framework this is like.
pub(crate) const SDK: u32 = 23;

const COLOR: u8 = 0x1c;
const DIMENSION: u8 = 5;
const NUMBER: u8 = 0x10;
const TRUTH: u8 = 0x12;
const FLOAT: u8 = 4;

fn color(color: u32) -> Value {
    Value::new(COLOR, color)
}

fn points(points: u32) -> Value {
    Value::new(DIMENSION, points << 8 | 1)
}

fn letters(size: u32) -> Value {
    Value::new(DIMENSION, size << 8 | 2)
}

fn truth(yes: bool) -> Value {
    Value::new(TRUTH, if yes { u32::MAX } else { 0 })
}

fn style(id: u32) -> Value {
    Value::new(kind::REFERENCE, 0x0103_0000 | id)
}

fn attribute(id: u32) -> Value {
    Value::new(kind::ATTRIBUTE, 0x0101_0000 | id)
}

fn text(text: &str) -> Value {
    Value {
        text: Some(Name::from(text)),
        ..Value::new(kind::STRING, 0)
    }
}

const COLORS: &[(u32, u32)] = &[
    (0x0000, 0xffaaaaaa),
    (0x0001, 0xffffffff),
    (0x0002, 0xffffffff),
    (0x0003, 0xff1d2024),
    (0x0004, 0xff1d2024),
    (0x0005, 0xffb6bcc6),
    (0x0006, 0xffb6bcc6),
    (0x0007, 0xff5c6370),
    (0x0008, 0xff5c6370),
    (0x0009, 0xffffffff),
    (0x000a, 0xff000000),
    (0x000b, 0xffffffff),
    (0x000c, 0xff000000),
    (0x000d, 0x00000000),
    (0x000e, 0xff000000),
    (0x000f, 0xffffffff),
    (0x0010, 0xff8a909a),
    (0x0011, 0xff808080),
    (0x0012, 0xff33b5e5),
    (0x0013, 0xff0099cc),
    (0x0014, 0xff99cc00),
    (0x0015, 0xff669900),
    (0x0016, 0xffff4444),
    (0x0017, 0xffcc0000),
    (0x0018, 0xffffbb33),
    (0x0019, 0xffff8800),
    (0x001a, 0xffaa66cc),
    (0x001b, 0xff00ddff),
];

/// What is behind everything, in light and in dark. Apps ask for it as a resource.
const BEHIND: [u32; 2] = [0xfffafafa, 0xff151618];

const TEXTS: &[(u32, &str)] = &[
    (0x00, "Cancel"),
    (0x01, "Copy"),
    (0x02, "Copy URL"),
    (0x03, "Cut"),
    (0x09, "No"),
    (0x0a, "OK"),
    (0x0b, "Paste"),
    (0x0c, "Search"),
    (0x0d, "Select all"),
    (0x0e, "Unknown"),
    (0x0f, "Untitled"),
    (0x13, "Yes"),
    (0x14, "Attention"),
    (0x16, "Select text"),
    (0x1a, "Autofill"),
];

/// A single value of Android's own.
pub(crate) fn entry(id: u32) -> Option<(&'static Value, u32)> {
    static VALUES: OnceLock<HashMap<u32, Value>> = OnceLock::new();
    let values = VALUES.get_or_init(|| {
        let mut map = HashMap::new();
        for &(id, value) in COLORS {
            map.insert(0x0106_0000 | id, color(value));
        }
        for (i, value) in BEHIND.into_iter().enumerate() {
            map.insert(0x0106_ff00 | i as u32, color(value));
        }
        for &(id, value) in TEXTS {
            map.insert(0x0104_0000 | id, text(value));
        }
        for (id, millis) in [(0, 200), (1, 400), (2, 500)] {
            map.insert(0x010e_0000 | id, Value::new(NUMBER, millis));
        }
        for (id, size) in [
            (0, 48),
            (1, 128),
            (2, 128),
            (3, 320),
            (4, 280),
            (5, 64),
            (6, 64),
        ] {
            map.insert(0x0105_0000 | id, points(size));
        }
        map
    });
    if let Some(value) = values.get(&id) {
        return Some((value, 0));
    }
    // The runtime knows pictures, lists and ways to move by their number.
    static MADE: OnceLock<HashMap<u32, Value>> = OnceLock::new();
    let made = MADE.get_or_init(|| {
        let mut map = HashMap::new();
        for (kind, name, count) in [
            (0x0108_0000, "picture", 0xc0),
            (0x0109_0000, "layout", 0x20),
            (0x010a_0000, "motion", 0x20),
            (0x010b_0000, "animator", 2),
            (0x010c_0000, "pace", 0x1b),
        ] {
            for i in 0..count {
                map.insert(kind | i, text(&format!("@petrel/{name}/{i}")));
            }
        }
        map
    });
    made.get(&id).map(|value| (value, 0))
}

const OVERLAY: u8 = 1;
const LIGHT: u8 = 2;
const DARK_BAR: u8 = 4;
const NO_BAR: u8 = 8;
const FULL: u8 = 16;
const DIALOG: u8 = 32;
const CLEAR: u8 = 64;
/// Changes nothing.
const PLAIN: u8 = 128;

/// The themes by the last part of their number, and what they are like.
#[rustfmt::skip]
const THEMES: &[(u32, u8)] = &[
    (0x5, 0), (0x6, 8), (0x7, 24), (0x8, 0), (0x9, 8), (0xa, 24), (0xb, 32), (0xc, 2), (0xd,
    10), (0xe, 26), (0xf, 64), (0x10, 72), (0x11, 88), (0x54, 8), (0x55, 72), (0x59, 72), (0x5a,
    74), (0x5e, 0), (0x5f, 8), (0x60, 24), (0x61, 0), (0x62, 2), (0x69, 0), (0x6a, 8), (0x6b,
    0), (0x6c, 8), (0x6d, 24), (0x6e, 2), (0x6f, 32), (0x70, 32), (0x71, 40), (0x72, 40), (0x73,
    34), (0x74, 34), (0x75, 42), (0x76, 42), (0x77, 0), (0x78, 8), (0x79, 2), (0x7a, 10), (0x7b,
    72), (0x7c, 74), (0x7d, 0), (0x7e, 8), (0x7f, 8), (0xf0, 10), (0xf1, 26), (0x119, 6),
    (0x128, 0), (0x129, 8), (0x12a, 24), (0x12b, 2), (0x12c, 10), (0x12d, 26), (0x12e, 32),
    (0x12f, 32), (0x130, 40), (0x131, 40), (0x132, 34), (0x133, 34), (0x134, 42), (0x135, 42),
    (0x136, 0), (0x137, 8), (0x138, 2), (0x139, 10), (0x13a, 72), (0x13b, 74), (0x13c, 0),
    (0x13d, 8), (0x13e, 8), (0x13f, 6), (0x1dd, 8), (0x1de, 10), (0x1df, 8), (0x1e0, 10),
    (0x1e1, 8), (0x1e2, 10), (0x1e3, 8), (0x1e4, 10), (0x223, 0), (0x224, 0), (0x225, 32),
    (0x226, 32), (0x227, 32), (0x228, 40), (0x229, 40), (0x22a, 32), (0x22b, 0), (0x22c, 8),
    (0x22d, 8), (0x22e, 8), (0x22f, 24), (0x230, 8), (0x231, 8), (0x232, 72), (0x233, 0),
    (0x234, 8), (0x235, 0), (0x236, 8), (0x237, 2), (0x238, 6), (0x239, 34), (0x23a, 34),
    (0x23b, 34), (0x23c, 42), (0x23d, 42), (0x23e, 34), (0x23f, 2), (0x240, 10), (0x241, 10),
    (0x242, 26), (0x243, 10), (0x244, 10), (0x245, 74), (0x246, 10), (0x247, 128), (0x248, 128),
    (0x249, 128), (0x24a, 3), (0x24b, 1), (0x24c, 1), (0x2d0, 0), (0x2d1, 32), (0x2d2, 34),
    (0x2d5, 2), (0x2d6, 33), (0x2d7, 33), (0x2d8, 6), (0x2e2, 0), (0x2e3, 2), (0x2e4, 3),
];

/// What all themes have, in light and in dark.
#[rustfmt::skip]
const LOOKS: &[(u32, u32, u32)] = &[
    (0x0030, 0xff1d2024, 0xffe8eaee), // colorForeground
    (0x04e2, 0xffffffff, 0xff24272c), // colorBackgroundFloating
    (0x0036, 0xff1d2024, 0xffe8eaee), // textColorPrimary
    (0x0037, 0xff1d2024, 0xffe8eaee), // and where it is never faint
    (0x003b, 0xff1d2024, 0xffe8eaee),
    (0x0038, 0xff5c6370, 0xffb6bcc6), // textColorSecondary
    (0x003c, 0xff5c6370, 0xffb6bcc6),
    (0x0212, 0xff5c6370, 0xffb6bcc6), // textColorTertiary
    (0x0039, 0xffe8eaee, 0xff1d2024), // the same the other way around
    (0x003d, 0xffe8eaee, 0xff1d2024),
    (0x028b, 0xffe8eaee, 0xff1d2024),
    (0x003a, 0xffb6bcc6, 0xff5c6370),
    (0x0213, 0xffb6bcc6, 0xff5c6370),
    (0x009a, 0xff8a909a, 0xff7c828c), // textColorHint
    (0x003f, 0xff7c828c, 0xff8a909a),
    (0x0099, 0x552f7f86, 0x556cc3c4), // textColorHighlight
    (0x034f, 0x556cc3c4, 0x552f7f86),
    (0x009b, 0xff2f7f86, 0xff6cc3c4), // textColorLink
    (0x0350, 0xff6cc3c4, 0xff2f7f86),
    (0x0306, 0xff1d2024, 0xffe8eaee), // textColorAlertDialogListItem
    (0x0351, 0xff1d2024, 0xffe8eaee), // editTextColor
    (0x0361, 0xff1d2024, 0xffe8eaee), // actionMenuTextColor
    (0x0435, 0xff2f7f86, 0xff6cc3c4), // colorAccent
    (0x042a, 0xff2f7f86, 0xff6cc3c4), // colorControlActivated
    (0x0429, 0xff5c6370, 0xffb6bcc6), // colorControlNormal
    (0x042c, 0x1f000000, 0x33ffffff), // colorControlHighlight
    (0x042b, 0xffe1e7f0, 0xff343842), // colorButtonNormal
    (0x0433, 0xfff1f3f6, 0xff1e2024), // colorPrimary
    (0x0434, 0xffe1e4ea, 0xff101113), // colorPrimaryDark
    (0x0451, 0xffe1e4ea, 0xff101113), // statusBarColor
    (0x0452, 0xff000000, 0xff000000), // navigationBarColor
    (0x04ce, 0xff2f7f86, 0xff6cc3c4), // colorEdgeEffect
    (0x0543, 0xffc0392b, 0xffff8a80), // colorError
    (0x038d, 0x1f000000, 0x33ffffff), // the colours of pressed and chosen things
    (0x038e, 0x1f000000, 0x33ffffff),
    (0x038f, 0x1f000000, 0x33ffffff),
    (0x0390, 0x332f7f86, 0x336cc3c4),
    (0x0391, 0x332f7f86, 0x336cc3c4),
    (0x0061, 0xffffffff, 0xff24272c), // panelColorBackground
];

const PICTURES: &[(u32, &str)] = &[
    (0x030e, "pressed"),    // selectableItemBackground
    (0x045c, "pressed"),    // and the same without an edge
    (0x039c, "pressed"),    // actionBarItemBackground
    (0x02f0, "pressed"),    // listChoiceBackgroundIndicator
    (0x034e, "pressed"),    // detailsElementBackground
    (0x00fb, "pressed"),    // listSelector
    (0x02fd, "chosen"),     // activatedBackgroundIndicator
    (0x0219, "radio"),      // listChoiceIndicatorSingle
    (0x021a, "check"),      // listChoiceIndicatorMultiple
    (0x0352, "edit"),       // editTextBackground
    (0x0214, "divider"),    // listDivider
    (0x032c, "divider"),    // dividerHorizontal
    (0x030a, "divider"),    // dividerVertical
    (0x039b, "nothing"),    // actionBarDivider
    (0x030b, "back"),       // homeAsUpIndicator
    (0x02dc, "close"),      // actionModeCloseDrawable
    (0x0479, "picture/82"), // actionModeShareDrawable
    (0x0355, "picture/39"), // alertDialogIcon
    (0x0362, "cursor"),     // textCursorDrawable
];

const SIZES: &[(u32, u32)] = &[
    (0x004d, 64), // listPreferredItemHeight
    (0x0386, 80), // and the large and the small one
    (0x0387, 48),
    (0x03a3, 16), // the space at its sides
    (0x03a4, 16),
    (0x03bd, 16),
    (0x03be, 16),
    (0x02eb, 52), // actionBarSize
    (0x0571, 20), // dialogCornerRadius
    (0x04d3, 22), // dialogPreferredPadding
    (0x0063, 4),  // scrollbarSize
];

const BORDERLESS: u32 = 0x0259;
const BAR: u32 = 0x0277;

const STYLES: &[(u32, u32)] = &[
    (0x0040, 0x01f9), // textAppearanceLarge
    (0x0041, 0x01fb), // textAppearanceMedium
    (0x0042, 0x0206), // textAppearanceSmall
    (0x0043, 0x01fa), // and the same the other way around
    (0x0044, 0x01fc),
    (0x0045, 0x0207),
    (0x0034, 0x01ed), // textAppearance
    (0x0035, 0x01f8),
    (0x0207, 0x0215),     // textAppearanceButton
    (0x0301, 0x021b),     // textAppearanceLargePopupMenu
    (0x0302, 0x021c),     // textAppearanceSmallPopupMenu
    (0x039e, 0x0208),     // textAppearanceListItem
    (0x039f, 0x0208),     // textAppearanceListItemSmall
    (0x0432, 0x01f0),     // textAppearanceListItemSecondary
    (0x0360, 0x020c),     // actionMenuTextAppearance
    (0x005b, 0x0222),     // windowTitleStyle
    (0x032b, BORDERLESS), // borderlessButtonStyle
    (0x032f, BORDERLESS), // buttonBarButtonStyle
    (0x0489, BORDERLESS),
    (0x048a, BORDERLESS),
    (0x048b, BORDERLESS),
    (0x0048, 0x0258), // buttonStyle
    (0x0049, 0x025d), // buttonStyleSmall
    (0x004a, 0x0258), // buttonStyleInset
    (0x006e, 0x0269), // editTextStyle
    (0x006b, 0x0269), // autoCompleteTextViewStyle
    (0x0077, 0x0276), // progressBarStyle
    (0x0078, BAR),    // progressBarStyleHorizontal
    (0x0079, 0x0279), // progressBarStyleSmall
    (0x007a, 0x0278), // progressBarStyleLarge
    (0x020f, 0x027a), // progressBarStyleSmallTitle
    (0x0208, 0x0049), // listSeparatorTextViewStyle
];

fn theme(flags: u8) -> Bag {
    if flags & PLAIN != 0 {
        let items = BTreeMap::new();
        return Bag { parent: 0, items };
    }
    let light = flags & LIGHT != 0;
    let mut items = BTreeMap::new();
    let mut set = |id: u32, value| items.insert(0x0101_0000 | id, value);
    for &(id, in_light, in_dark) in LOOKS {
        // What goes over a theme leaves the colours of the app as they are.
        if flags & OVERLAY != 0 && matches!(id, 0x0433..=0x0435 | 0x042a | 0x0451 | 0x0452 | 0x04ce)
        {
            continue;
        }
        set(id, color(if light { in_light } else { in_dark }));
    }
    let behind = 0x0106_ff00 | u32::from(!light);
    set(0x0031, Value::new(kind::REFERENCE, behind)); // colorBackground
    if flags & DARK_BAR != 0 {
        set(0x0433, color(0xff23272e));
        set(0x0434, color(0xff15171b));
        set(0x0431, style(0x024c)); // actionBarTheme
        set(0x048d, style(0x024a)); // actionBarPopupTheme
    }
    set(0x0590, truth(light));
    for &(id, name) in PICTURES {
        set(id, text(&format!("@petrel/{name}")));
    }
    for &(id, size) in SIZES {
        set(id, points(size));
    }
    for &(id, number) in STYLES {
        set(id, style(number));
    }
    set(0x0033, Value::new(FLOAT, 0.38f32.to_bits())); // disabledAlpha
    let dialog = if light { 0x023a } else { 0x0226 };
    set(0x0308, style(dialog)); // dialogTheme
    set(0x0309, style(dialog)); // alertDialogTheme
    if flags & OVERLAY == 0 {
        set(0x02cd, truth(flags & NO_BAR == 0)); // windowActionBar
        set(0x0056, truth(flags & NO_BAR != 0)); // windowNoTitle
        set(0x020d, truth(flags & FULL != 0)); // windowFullscreen
        set(0x0057, truth(flags & DIALOG != 0)); // windowIsFloating
        set(0x0058, truth(flags & (DIALOG | CLEAR) != 0)); // windowIsTranslucent
        let behind = match flags & (DIALOG | CLEAR) {
            0 => attribute(0x0031),
            DIALOG => text("@petrel/dialog"),
            _ => color(0),
        };
        set(0x0054, behind); // windowBackground
    }
    Bag { parent: 0, items }
}

/// How large and how heavy letters are. The names are `android.R.style.TextAppearance_…`.
#[rustfmt::skip]
const LETTERS: &[(&[u32], u32, bool)] = &[
    (&[0x42, 0xfd, 0x1af, 0x1f9, 0x1fa, 0x80, 0x110, 0x1c4], 22, false),
    (&[0x44, 0xff, 0x1b1, 0x1fb, 0x1fc], 18, false),
    (&[0x46, 0x101, 0x1b3, 0x206, 0x207, 0x64, 0x104, 0x204, 0x81, 0x111, 0x21c, 0x67, 0x1fe, 0x200, 0x1ff, 0x201], 14, false),
    (&[0x202, 0x1f1, 0x4d, 0x108], 12, false),
    (&[0x53, 0x116, 0x41, 0x117, 0x1f2, 0x20a, 0x209, 0x222, 0x20f, 0x210, 0x213, 0x112, 0x114, 0x1c6, 0x1b8], 20, true),
    (&[0x221, 0x20d, 0x20e, 0x211, 0x113, 0x115, 0x1f0], 14, false),
    (&[0x1ef, 0x215, 0x1ee, 0x4a, 0x106, 0x1ba, 0x2d4, 0x2de, 0x2df, 0x20c, 0x120, 0x49], 14, true),
    (&[0x3e, 0xfb, 0x1ed, 0x1f8, 0x208, 0x21b, 0x21e, 0x4e, 0x109, 0x220, 0x52, 0x217, 0x218, 0x103, 0x205, 0x63, 0x68, 0x203, 0x1fd], 16, false),
    (&[0x1f7], 24, false),
    (&[0x1f6], 34, false),
    (&[0x1f5], 45, false),
    (&[0x1f4], 56, false),
    (&[0x1f3], 112, false),
];

/// Small and gray, or for the other brightness.
const FAINT: &[u32] = &[
    0x46, 0x101, 0x1b3, 0x206, 0x204, 0x1f1, 0x20d, 0x221, 0x1f0, 0x49,
];
const INVERSE: &[u32] = &[0x1fa, 0x1fc, 0x207, 0x1f8, 0x20e, 0x210];

/// The styles `Widget_…_Button`, the small ones, and `Widget_…_EditText`.
const BUTTONS: &[u32] = &[
    0x14, 0x15, 0x8b, 0x8d, 0xb6, 0xb8, 0x141, 0x143, 0x175, 0x177, 0x258, 0x25c, 0x299, 0x29d,
    0x2d3, 0x2e0,
];
const SMALL_BUTTONS: &[u32] = &[0x16, 0x8c, 0xb7, 0x142, 0x176, 0x25d, 0x29e];
const FIELDS: &[u32] = &[
    0x23, 0x27, 0x90, 0x93, 0xbb, 0xbe, 0x147, 0x14a, 0x17b, 0x17e, 0x257, 0x269, 0x298, 0x2aa,
];

/// The styles of Android's widgets, by the attribute of a theme that names them. They hold that attribute
/// themselves, and a widget that finds it there draws itself as we do.
const WIDGETS: &[(u32, &[u32])] = &[
    // seekBarStyle
    (0x007b, &[0x20, 0x9e, 0xcc, 0x155, 0x18c, 0x280, 0x2c4]),
    // progressBarStyle
    (
        0x0077,
        &[
            0x1c, 0x1d, 0x1e, 0x5b, 0x5c, 0x5d, 0x99, 0x9b, 0x9c, 0x9d, 0xc4, 0xc6, 0xc7, 0xc8,
            0xc9, 0xca, 0xcb, 0x150, 0x152, 0x153, 0x154, 0x184, 0x186, 0x187, 0x188, 0x189, 0x18a,
            0x18b, 0x276, 0x278, 0x279, 0x27a, 0x2b7, 0x2b9, 0x2ba, 0x2bb, 0x2bc, 0x2bd, 0x2be,
        ],
    ),
    // progressBarStyleHorizontal
    (0x0078, &[0x1f, 0x9a, 0xc5, 0x151, 0x185, 0x277, 0x2b8]),
    // ratingBarStyle
    (0x007c, &[0x21, 0x9f, 0xcd, 0x156, 0x18d, 0x27b, 0x2bf]),
    // ratingBarStyleSmall
    (0x007d, &[0xa1, 0xcf, 0x158, 0x18f, 0x27d, 0x2c1]),
    // ratingBarStyleIndicator
    (0x0210, &[0xa0, 0xce, 0x157, 0x18e, 0x27c, 0x2c0]),
    // buttonStyleToggle
    (0x004b, &[0x17, 0x8e, 0xb9, 0x144, 0x178, 0x25e, 0x29f]),
    // switchStyle
    (0x043f, &[0x2da, 0x2db]),
    // spinnerStyle
    (
        0x0081,
        &[
            0x28, 0x83, 0xa5, 0xd3, 0x15c, 0x193, 0x283, 0x284, 0x2c7, 0x2c8,
        ],
    ),
    // checkboxStyle
    (0x006c, &[0x19, 0x91, 0xbc, 0x148, 0x17c, 0x263, 0x2a4]),
    // radioButtonStyle
    (0x007e, &[0x1a, 0xa2, 0xd0, 0x159, 0x190, 0x264, 0x2a5]),
];

/// A style or a theme of Android's own.
pub(crate) fn bag(id: u32) -> Option<&'static Bag> {
    static BAGS: OnceLock<HashMap<u32, Bag>> = OnceLock::new();
    let bags = BAGS.get_or_init(|| {
        let mut map: HashMap<u32, Bag> = THEMES.iter().map(|t| (t.0, theme(t.1))).collect();
        for &(ids, size, bold) in LETTERS {
            for &id in ids {
                let shade = if INVERSE.contains(&id) {
                    0x0039
                } else if FAINT.contains(&id) {
                    0x0038
                } else {
                    0x0036
                };
                let items = [
                    (0x0101_0095, letters(size)),
                    (0x0101_0097, Value::new(NUMBER, bold.into())),
                    (0x0101_0098, attribute(shade)),
                ];
                map.insert(
                    id,
                    Bag {
                        parent: 0,
                        items: items.into(),
                    },
                );
            }
        }
        for id in [
            0x259, 0x25a, 0x25b, 0x29a, 0x29b, 0x29c, 0xe2, 0x16c, 0x2e1, 0x11a, 0x11b,
        ] {
            let items = [
                (0x0101_00d4, text("@petrel/pressed")),
                (0x0101_0034, style(0x0215)),
                (0x0101_0098, attribute(0x0435)),
                (0x0101_00af, Value::new(NUMBER, 0x11)),
                (0x0101_0140, points(48)),
                (0x0101_013f, points(64)),
                (0x0101_00d6, points(12)),
                (0x0101_00d8, points(12)),
                (0x0101_00e5, truth(true)),
                (0x0101_00da, truth(true)),
            ];
            map.insert(
                id,
                Bag {
                    parent: 0,
                    items: items.into(),
                },
            );
        }
        for (ids, small) in [(BUTTONS, false), (SMALL_BUTTONS, true)] {
            for &id in ids {
                let items = [
                    (0x0101_00d4, text("@petrel/button")),
                    (0x0101_0034, style(0x0215)),
                    (0x0101_0098, attribute(0x0036)),
                    (0x0101_00af, Value::new(NUMBER, 0x11)),
                    (0x0101_0140, points(if small { 36 } else { 48 })),
                    (0x0101_013f, points(if small { 48 } else { 88 })),
                    (0x0101_00e5, truth(true)),
                    (0x0101_00da, truth(true)),
                ];
                let items = items.into();
                map.insert(id, Bag { parent: 0, items });
            }
        }
        for &id in FIELDS {
            let items = [
                (0x0101_00d4, text("@petrel/edit")),
                (0x0101_0034, style(0x0218)),
                (0x0101_0098, attribute(0x0351)),
                (0x0101_00af, Value::new(NUMBER, 0x10)),
                (0x0101_00e5, truth(true)),
                (0x0101_00da, truth(true)),
                (0x0101_00db, truth(true)),
            ];
            let items = items.into();
            map.insert(id, Bag { parent: 0, items });
        }
        for id in [0x1f, 0x9a, 0xc5, 0x151, 0x185, 0x277, 0x2b8] {
            let items = [
                (0x0101_013a, truth(false)),
                (0x0101_0139, truth(false)),
                (0x0101_013c, text("@petrel/progress")),
                (0x0101_0140, points(16)),
                (0x0101_0120, points(16)),
            ];
            map.insert(
                id,
                Bag {
                    parent: 0,
                    items: items.into(),
                },
            );
        }
        // Circles that turn, of several sizes.
        let small = [
            0x1e, 0x9b, 0xc6, 0x152, 0x186, 0x279, 0x2bc, 0x27a, 0x2be, 0x9c, 0xc7,
        ];
        let large = [0x1d, 0x9d, 0xc8, 0x154, 0x188, 0x278, 0x2ba];
        let sized = small
            .map(|id| (id, 16))
            .into_iter()
            .chain(large.map(|id| (id, 76)));
        for (id, size) in sized {
            let sides = [0x013f, 0x011f, 0x0140, 0x0120];
            let items = sides.map(|side| (0x0101_0000 | side, points(size)));
            map.insert(
                id,
                Bag {
                    parent: 0,
                    items: items.into(),
                },
            );
        }
        for id in [
            0x18, 0x19, 0x1a, 0x91, 0xa2, 0xbc, 0xd0, 0x148, 0x159, 0x17c, 0x190, 0x263, 0x264,
            0x2a4, 0x2a5, 0x2da, 0x2db,
        ] {
            let items = [
                (0x0101_00af, Value::new(NUMBER, 0x0080_0013)),
                (0x0101_00da, truth(true)),
                (0x0101_00e5, truth(true)),
            ];
            let items = items.into();
            map.insert(id, Bag { parent: 0, items });
        }
        // The button at the start of a bar.
        for id in [0x1e8, 0x28b] {
            let items = [
                (0x0101_00d4, text("@petrel/pressed")),
                (0x0101_013f, points(56)),
                (0x0101_011d, Value::new(NUMBER, 5)),
            ];
            let items = items.into();
            map.insert(id, Bag { parent: 0, items });
        }
        for &(attribute, ids) in WIDGETS {
            for &id in ids {
                let bag = map.entry(id).or_insert_with(|| Bag {
                    parent: 0,
                    items: [].into(),
                });
                bag.items.insert(0x0101_0000 | attribute, truth(true));
            }
        }
        map
    });
    if id >> 16 != 0x0103 {
        return None;
    }
    bags.get(&(id & 0xffff))
}

#[test]
fn themes_are_light_or_dark() {
    let look = |id: u32, attr: u32| bag(id).unwrap().items[&attr].data;
    let behind = |id: u32| entry(look(id, 0x0101_0031)).unwrap().0.data;
    assert_eq!(behind(0x0103_0237), 0xfffafafa);
    assert_eq!(behind(0x0103_0224), 0xff151618);
    assert_eq!(look(0x0103_0241, 0x0101_0056), u32::MAX);
    assert!(bag(0x0103_ffff).is_none() && bag(0x7f03_0237).is_none());
    assert_eq!(entry(0x0104_000a).unwrap().0.text(), "OK");
}
