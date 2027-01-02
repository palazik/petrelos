// SPDX-License-Identifier: GPL-3.0-or-later
//! What the letters of the world are, from the tables of Unicode.
use icu_normalizer::{ComposingNormalizerBorrowed, DecomposingNormalizerBorrowed};
use icu_properties::props::{
    BidiClass, BidiMirrored, BinaryProperty, Emoji, EmojiComponent, EmojiModifier,
    EmojiModifierBase, EmojiPresentation, ExtendedPictographic, GeneralCategory, IdContinue,
    IdStart, Ideographic, Script,
};
use icu_properties::{CodePointMapData, CodePointSetData, PropertyNamesLong, PropertyParser};
use std::sync::LazyLock;

/// The kind of a letter, numbered as in `java.lang.Character`.
pub(super) fn kind(c: u32) -> u32 {
    let kind = CodePointMapData::<GeneralCategory>::new().get32(c) as u32;
    // Java has no kind 17.
    if kind > 16 { kind + 1 } else { kind }
}

/// Kinds as one bit each, by the short name that patterns use.
pub(super) fn kinds(name: &str) -> Option<u32> {
    let some: &[u32] = match name {
        "Cn" => &[0],
        "Lu" => &[1],
        "Ll" => &[2],
        "Lt" => &[3],
        "Lm" => &[4],
        "Lo" => &[5],
        "L" => &[1, 2, 3, 4, 5],
        "LC" => &[1, 2, 3],
        "LD" => &[1, 2, 3, 4, 5, 9],
        "Mn" => &[6],
        "Me" => &[7],
        "Mc" => &[8],
        "M" => &[6, 7, 8],
        "Nd" => &[9],
        "Nl" => &[10],
        "No" => &[11],
        "N" => &[9, 10, 11],
        "Zs" => &[12],
        "Zl" => &[13],
        "Zp" => &[14],
        "Z" => &[12, 13, 14],
        "Cc" => &[15],
        "Cf" => &[16],
        "Co" => &[18],
        "Cs" => &[19],
        "C" => &[0, 15, 16, 18, 19],
        "Pd" => &[20],
        "Ps" => &[21],
        "Pe" => &[22],
        "Pc" => &[23],
        "Po" => &[24],
        "Pi" => &[29],
        "Pf" => &[30],
        "P" => &[20, 21, 22, 23, 24, 29, 30],
        "Sm" => &[25],
        "Sc" => &[26],
        "Sk" => &[27],
        "So" => &[28],
        "S" => &[25, 26, 27, 28],
        _ => return None,
    };
    Some(some.iter().map(|kind| 1 << kind).sum())
}

/// One bit for each of these, in this order.
pub(super) fn more(c: u32) -> i64 {
    fn has<P: BinaryProperty>(c: u32) -> bool {
        CodePointSetData::new::<P>().contains32(c)
    }
    [
        has::<Emoji>(c),
        has::<EmojiPresentation>(c),
        has::<EmojiModifier>(c),
        has::<EmojiModifierBase>(c),
        has::<EmojiComponent>(c),
        has::<ExtendedPictographic>(c),
        has::<IdStart>(c),
        has::<IdContinue>(c),
        has::<BidiMirrored>(c),
        has::<Ideographic>(c),
    ]
    .iter()
    .enumerate()
    .map(|(i, &is)| i64::from(is) << i)
    .sum()
}

/// In which direction it is written, numbered as in `java.lang.Character`.
pub(super) fn direction(c: u32) -> i64 {
    const JAVA: [BidiClass; 23] = [
        BidiClass::LeftToRight,
        BidiClass::RightToLeft,
        BidiClass::ArabicLetter,
        BidiClass::EuropeanNumber,
        BidiClass::EuropeanSeparator,
        BidiClass::EuropeanTerminator,
        BidiClass::ArabicNumber,
        BidiClass::CommonSeparator,
        BidiClass::NonspacingMark,
        BidiClass::BoundaryNeutral,
        BidiClass::ParagraphSeparator,
        BidiClass::SegmentSeparator,
        BidiClass::WhiteSpace,
        BidiClass::OtherNeutral,
        BidiClass::LeftToRightEmbedding,
        BidiClass::LeftToRightOverride,
        BidiClass::RightToLeftEmbedding,
        BidiClass::RightToLeftOverride,
        BidiClass::PopDirectionalFormat,
        BidiClass::LeftToRightIsolate,
        BidiClass::RightToLeftIsolate,
        BidiClass::FirstStrongIsolate,
        BidiClass::PopDirectionalIsolate,
    ];
    if c > 0x10_ffff || kind(c) == 0 {
        return -1;
    }
    let class = CodePointMapData::<BidiClass>::new().get32(c);
    JAVA.iter()
        .position(|&one| one == class)
        .map_or(-1, |at| at as i64)
}

/// What a digit of any script is worth. Ten of them always stand in a row, from zero on.
pub(super) fn digit(c: u32) -> i64 {
    if kind(c) != 9 {
        return -1;
    }
    let before = (0..c).rev().take_while(|&c| kind(c) == 9).count();
    (before % 10) as i64
}

pub(super) fn script(c: u32) -> String {
    let script = CodePointMapData::<Script>::new().get32(c);
    PropertyNamesLong::<Script>::new()
        .get(script)
        .unwrap_or("Unknown")
        .to_uppercase()
}

pub(super) fn script_named(name: &str) -> Option<Script> {
    PropertyParser::<Script>::new().get_loose(name)
}

pub(super) fn is_script(c: u32, script: Script) -> bool {
    CodePointMapData::<Script>::new().get32(c) == script
}

/// From, to and name of each block.
static BLOCKS: LazyLock<Vec<(u32, u32, &str)>> = LazyLock::new(|| {
    include_str!("blocks.txt")
        .lines()
        .filter_map(|line| {
            let mut parts = line.split(' ');
            Some((
                parts.next()?.parse().ok()?,
                parts.next()?.parse().ok()?,
                parts.next()?,
            ))
        })
        .collect()
});

pub(super) fn block(c: u32) -> Option<&'static str> {
    let at = BLOCKS.partition_point(|block| block.1 < c);
    let &(from, _, name) = BLOCKS.get(at)?;
    (from <= c).then_some(name)
}

/// The first and the last letter of a block. It can be called `Latin-1 Supplement` or `LATIN_1_SUPPLEMENT`.
pub(super) fn block_named(name: &str) -> Option<(u32, u32)> {
    let plain = |name: &str| -> String {
        name.chars()
            .filter(char::is_ascii_alphanumeric)
            .map(|c| c.to_ascii_uppercase())
            .collect()
    };
    let name = match plain(name).as_str() {
        "GREEKANDCOPTIC" => "GREEK".into(),
        "COMBININGDIACRITICALMARKSFORSYMBOLS" => "COMBININGMARKSFORSYMBOLS".into(),
        "CYRILLICSUPPLEMENT" => "CYRILLICSUPPLEMENTARY".into(),
        _ => plain(name),
    };
    BLOCKS
        .iter()
        .find(|block| plain(block.2) == name)
        .map(|&(from, to, _)| (from, to))
}

/// Takes letters apart (0), together (1), or the same where letters that only look different are one (2, 3).
pub(super) fn normal(text: &[u16], form: i64) -> Vec<u16> {
    let mut out = Vec::with_capacity(text.len());
    let mut part = String::new();
    let change = |part: &mut String, out: &mut Vec<u16>| {
        let made = match form {
            0 => DecomposingNormalizerBorrowed::new_nfd().normalize(part),
            1 => ComposingNormalizerBorrowed::new_nfc().normalize(part),
            2 => DecomposingNormalizerBorrowed::new_nfkd().normalize(part),
            _ => ComposingNormalizerBorrowed::new_nfkc().normalize(part),
        };
        out.extend(made.encode_utf16());
        part.clear();
    };
    for c in char::decode_utf16(text.iter().copied()) {
        match c {
            Ok(c) => part.push(c),
            Err(half) => {
                change(&mut part, &mut out);
                out.push(half.unpaired_surrogate());
            }
        }
    }
    change(&mut part, &mut out);
    out
}

#[test]
fn letters_are_known() {
    assert_eq!(
        "aZ5 é١ǅ\u{300}—€"
            .chars()
            .map(|c| kind(c as u32))
            .collect::<Vec<_>>(),
        [2, 1, 9, 12, 2, 9, 3, 6, 20, 26]
    );
    assert_eq!([0x35, 0x665, 0x1d7d9, 0x61].map(digit), [5, 5, 1, -1]);
    assert_eq!(
        [0x61, 0x5d0, 0x627, 0x35, 0x300].map(direction),
        [0, 1, 2, 3, 8]
    );
    assert_eq!(script(0x436), "CYRILLIC");
    assert_eq!(block(0x3042), Some("HIRAGANA"));
    assert_eq!(block_named("Latin-1 Supplement"), Some((128, 255)));
    let text: Vec<u16> = "éй".encode_utf16().collect();
    let apart = normal(&text, 0);
    assert_eq!(apart.len(), 4);
    assert_eq!(normal(&apart, 1), text);
}
