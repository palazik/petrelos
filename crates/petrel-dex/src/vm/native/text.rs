// SPDX-License-Identifier: GPL-3.0-or-later
//! Strings and their builders. Both are lists of UTF-16 units.
use super::*;

pub(super) fn find(name: &str, shape: &str) -> Option<Native> {
    Some(match (name, shape) {
        ("length", _) => |vm, a| Ok(vm.chars(a[0])?.len() as i64),
        ("charAt", _) => |vm, a| {
            let units = vm.chars(a[0])?;
            match units.get(a[1] as i32 as u32 as usize) {
                Some(&unit) => Ok(i64::from(unit)),
                None => raise(BOUNDS, format!("length={}; index={}", units.len(), a[1])),
            }
        },
        ("substring", "(II)Ljava/lang/String;") => |vm, a| {
            let units = vm.chars(a[0])?;
            let part = range(a[1], a[2], units.len(), BOUNDS)?;
            if a[1] == 0 && part.len() == units.len() && vm.obj(a[0])?.class == vm.known.string {
                return Ok(a[0]);
            }
            let part = units[part].to_vec();
            vm.units(part)
        },
        ("equals", "(Ljava/lang/Object;)Z") => |vm, a| {
            if a[1] == 0 || a[0] == a[1] {
                return Ok((a[0] == a[1]).into());
            }
            let same =
                vm.obj(a[1])?.class == vm.known.string && vm.chars(a[0])? == vm.chars(a[1])?;
            Ok(same.into())
        },
        ("hashCode", _) => |vm, a| {
            let hash = |h: i32, &u: &u16| h.wrapping_mul(31).wrapping_add(i32::from(u));
            Ok(i64::from(vm.chars(a[0])?.iter().fold(0i32, hash)))
        },
        ("compareTo", "(Ljava/lang/String;)I") => compare,
        ("indexOf", "(II)I") => |vm, a| {
            let units = vm.chars(a[0])?;
            let from = (a[2].max(0) as usize).min(units.len());
            if a[1] > 0xffff {
                let mut pair = [0; 2];
                let letter = char::from_u32(a[1] as u32).unwrap_or('\0');
                return Ok(position(units, letter.encode_utf16(&mut pair), from));
            }
            let found = units[from..].iter().position(|&u| i64::from(u) == a[1]);
            Ok(found.map_or(-1, |i| (i + from) as i64))
        },
        ("lastIndexOf", "(II)I") => |vm, a| {
            let units = vm.chars(a[0])?;
            let end = (a[2].saturating_add(1).max(0) as usize).min(units.len());
            let found = units[..end].iter().rposition(|&u| i64::from(u) == a[1]);
            Ok(found.map_or(-1, |i| i as i64))
        },
        ("indexOf", "(Ljava/lang/String;I)I") => |vm, a| {
            let (units, part) = (vm.chars(a[0])?, vm.chars(a[1])?);
            Ok(position(
                units,
                part,
                (a[2].max(0) as usize).min(units.len()),
            ))
        },
        ("lastIndexOf", "(Ljava/lang/String;I)I") => |vm, a| {
            let (units, part) = (vm.chars(a[0])?, vm.chars(a[1])?);
            let Some(last) = units.len().checked_sub(part.len()) else {
                return Ok(-1);
            };
            if a[2] < 0 {
                return Ok(-1);
            }
            let last = last.min(a[2] as usize);
            let found = (0..=last).rev().find(|&i| units[i..].starts_with(part));
            Ok(found.map_or(-1, |i| i as i64))
        },
        ("startsWith", "(Ljava/lang/String;I)Z") => |vm, a| {
            let (units, part) = (vm.chars(a[0])?, vm.chars(a[1])?);
            let rest = usize::try_from(a[2]).ok().and_then(|i| units.get(i..));
            Ok(rest.is_some_and(|rest| rest.starts_with(part)).into())
        },
        ("toLowerCase", "()Ljava/lang/String;") => |vm, a| {
            let text = vm.text(a[0])?.to_lowercase();
            vm.string(&text)
        },
        ("toUpperCase", "()Ljava/lang/String;") => |vm, a| {
            let text = vm.text(a[0])?.to_uppercase();
            vm.string(&text)
        },
        ("trim", _) => |vm, a| {
            let units = vm.chars(a[0])?;
            let start = units.iter().position(|&u| u > 32).unwrap_or(units.len());
            let end = units.iter().rposition(|&u| u > 32).map_or(start, |i| i + 1);
            if end - start == units.len() {
                return Ok(a[0]);
            }
            let part = units[start..end].to_vec();
            vm.units(part)
        },
        ("replace", "(CC)Ljava/lang/String;") => |vm, a| {
            let (old, new) = (a[1] as u16, a[2] as u16);
            let units = vm.chars(a[0])?.iter();
            let units = units.map(|&u| if u == old { new } else { u }).collect();
            vm.units(units)
        },
        ("swap", _) => swap,
        ("toCharArray", _) => |vm, a| {
            let units = vm.chars(a[0])?.to_vec();
            let class = vm.class("[C")?;
            vm.add(class, Body::Chars(units)).map(i64::from)
        },
        ("getChars", _) => |vm, a| {
            let units = vm.chars(a[0])?;
            let part = units[range(a[1], a[2], units.len(), BOUNDS)?].to_vec();
            let Body::Chars(target) = vm.body(a[3])? else {
                return Err(BAD.into());
            };
            let end = a[4].saturating_add(part.len() as i64);
            let place = range(a[4], end, target.len(), ARRAY)?;
            target[place].copy_from_slice(&part);
            Ok(0)
        },
        ("intern", _) => |vm, a| {
            let units = vm.chars(a[0])?.to_vec();
            vm.intern(units).map(i64::from)
        },
        // Takes over a part of an array, a string or a builder.
        ("put", "([CII)V") => |vm, a| {
            let units = vm.chars(a[1])?;
            let part = units[range(a[2], a[2].saturating_add(a[3]), units.len(), BOUNDS)?].to_vec();
            vm.charge(part.len() * 2)?;
            *vm.body(a[0])? = Body::Chars(part);
            Ok(0)
        },
        ("take", _) => |vm, a| {
            let units = vm.chars(a[1])?.to_vec();
            vm.charge(units.len() * 2)?;
            *vm.body(a[0])? = Body::Chars(units);
            Ok(0)
        },
        ("decode", _) => decode,
        ("encode", _) => encode,
        // Builders.
        ("copy", _) => |vm, a| {
            let units = vm.chars(a[0])?.to_vec();
            vm.units(units)
        },
        ("add", "([CII)V") => |vm, a| {
            let units = vm.chars(a[1])?;
            let part = units[range(a[2], a[2].saturating_add(a[3]), units.len(), ARRAY)?].to_vec();
            extend(vm, a[0], &part)
        },
        ("append", _) if shape.starts_with("(Ljava/lang/String;)") => |vm, a| {
            if a[1] == 0 {
                return extend(vm, a[0], &[110, 117, 108, 108]);
            }
            let units = vm.chars(a[1])?.to_vec();
            extend(vm, a[0], &units)
        },
        ("append", _) if shape.starts_with("(C)") => |vm, a| extend(vm, a[0], &[a[1] as u16]),
        ("append", _) if shape.starts_with("(I)") || shape.starts_with("(J)") => |vm, a| {
            let units: Vec<u16> = a[1].to_string().encode_utf16().collect();
            extend(vm, a[0], &units)
        },
        // Puts a text in the place of a part.
        ("splice", _) => |vm, a| {
            let new = vm.chars(a[3])?.to_vec();
            let part = range(a[1], a[2], vm.chars(a[0])?.len(), BOUNDS)?;
            vm.charge(new.len() * 2)?;
            units_of(vm, a[0])?.splice(part, new);
            Ok(0)
        },
        ("setCharAt", _) => |vm, a| {
            let units = units_of(vm, a[0])?;
            let len = units.len();
            match units.get_mut(a[1] as i32 as u32 as usize) {
                Some(unit) => *unit = a[2] as u16,
                None => return raise(BOUNDS, format!("length={len}; index={}", a[1])),
            }
            Ok(0)
        },
        ("setLength", _) => |vm, a| {
            let len = index(a[1], 1 << 26, BOUNDS)?;
            let more = len.saturating_sub(vm.chars(a[0])?.len());
            vm.charge(more * 2)?;
            units_of(vm, a[0])?.resize(len, 0);
            Ok(0)
        },
        ("turn", _) => |vm, a| {
            let units = vm.chars(a[0])?;
            let text: String = char::decode_utf16(units.iter().copied())
                .map(|c| c.unwrap_or('\u{fffd}'))
                .collect::<Vec<_>>()
                .into_iter()
                .rev()
                .collect();
            *units_of(vm, a[0])? = text.encode_utf16().collect();
            Ok(0)
        },
        _ => return None,
    })
}

fn units_of(vm: &mut Vm, id: i64) -> Out<&mut Vec<u16>> {
    match vm.body(id)? {
        Body::Chars(units) => Ok(units),
        _ => Err(BAD.into()),
    }
}

fn extend(vm: &mut Vm, id: i64, more: &[u16]) -> Out {
    let units = units_of(vm, id)?;
    let before = units.capacity();
    if units.len() + more.len() > before {
        let need = (units.len() + more.len()).max(before * 2).max(16);
        vm.charge((need - before) * 2)?;
        let units = units_of(vm, id)?;
        units.reserve_exact(need - units.len());
    }
    units_of(vm, id)?.extend_from_slice(more);
    Ok(id)
}

fn compare(vm: &mut Vm, a: &[i64]) -> Out {
    let (one, two) = (vm.chars(a[0])?, vm.chars(a[1])?);
    let first = one.iter().zip(two).find(|(a, b)| a != b);
    Ok(match first {
        Some((&a, &b)) => i64::from(a) - i64::from(b),
        None => one.len() as i64 - two.len() as i64,
    })
}

/// Where a text has another one in it, at or behind a place.
fn position(units: &[u16], part: &[u16], from: usize) -> i64 {
    let Some(&first) = part.first() else {
        return from as i64;
    };
    let mut at = from;
    while let Some(i) = units[at..].iter().position(|&u| u == first) {
        if units[at + i..].starts_with(part) {
            return (at + i) as i64;
        }
        at += i + 1;
    }
    -1
}

/// Replaces all places where a text has another one.
fn swap(vm: &mut Vm, a: &[i64]) -> Out {
    let (units, old, new) = (vm.chars(a[0])?, vm.chars(a[1])?, vm.chars(a[2])?);
    let mut out = Vec::with_capacity(units.len());
    if old.is_empty() {
        out.extend_from_slice(new);
        for &unit in units {
            out.push(unit);
            out.extend_from_slice(new);
            if out.len() > 1 << 25 {
                return Err(Stop::Full);
            }
        }
    } else {
        let mut at = 0;
        loop {
            let next = position(units, old, at);
            if next < 0 {
                break;
            }
            out.extend_from_slice(&units[at..next as usize]);
            out.extend_from_slice(new);
            at = next as usize + old.len();
            if out.len() > 1 << 25 {
                return Err(Stop::Full);
            }
        }
        if at == 0 {
            return Ok(a[0]);
        }
        out.extend_from_slice(&units[at..]);
    }
    vm.units(out)
}

/// The older charsets, in the order of `java.nio.charset.Charset`, from its seventh on.
const OLD: [&encoding_rs::Encoding; 30] = {
    use encoding_rs::*;
    [
        WINDOWS_1250,
        WINDOWS_1251,
        WINDOWS_1252,
        WINDOWS_1253,
        WINDOWS_1254,
        WINDOWS_1255,
        WINDOWS_1256,
        WINDOWS_1257,
        WINDOWS_1258,
        ISO_8859_2,
        ISO_8859_3,
        ISO_8859_4,
        ISO_8859_5,
        ISO_8859_6,
        ISO_8859_7,
        ISO_8859_8,
        ISO_8859_13,
        ISO_8859_15,
        KOI8_R,
        KOI8_U,
        IBM866,
        MACINTOSH,
        WINDOWS_874,
        GBK,
        GBK,
        GB18030,
        BIG5,
        EUC_JP,
        EUC_KR,
        SHIFT_JIS,
    ]
};

fn old(kind: i64) -> Out<&'static encoding_rs::Encoding> {
    match usize::try_from(kind - 6).ok().and_then(|i| OLD.get(i)) {
        Some(charset) => Ok(charset),
        None => raise("java/nio/charset/UnsupportedCharsetException", ""),
    }
}

/// What the charset does not have becomes `?`.
fn old_bytes(text: &str, charset: &'static encoding_rs::Encoding) -> Vec<u8> {
    let mut encoder = charset.new_encoder();
    let (mut out, mut at) = (Vec::with_capacity(text.len() * 2 + 16), 0);
    loop {
        out.reserve((text.len() - at) * 2 + 16);
        let (result, read) =
            encoder.encode_from_utf8_to_vec_without_replacement(&text[at..], &mut out, true);
        at += read;
        match result {
            encoding_rs::EncoderResult::InputEmpty => return out,
            encoding_rs::EncoderResult::OutputFull => {}
            encoding_rs::EncoderResult::Unmappable(_) => out.push(b'?'),
        }
    }
}

/// The text that bytes stand for: in UTF-8, one letter for each byte, or UTF-16 in both orders.
fn decode(vm: &mut Vm, a: &[i64]) -> Out {
    let bytes = vm.bytes(a[1])?;
    let part = range(a[2], a[2].saturating_add(a[3]), bytes.len(), BOUNDS)?;
    let bytes: Vec<u8> = bytes[part].iter().map(|&b| b as u8).collect();
    let units: Vec<u16> = match a[4] {
        0 => String::from_utf8_lossy(&bytes).encode_utf16().collect(),
        1 => bytes.iter().map(|&b| u16::from(b)).collect(),
        2 => bytes
            .iter()
            .map(|&b| if b < 128 { u16::from(b) } else { 0xfffd })
            .collect(),
        kind if kind > 5 => {
            let charset = old(kind)?;
            let (text, _) = charset.decode_without_bom_handling(&bytes);
            text.encode_utf16().collect()
        }
        kind => {
            let (bytes, low) = match bytes[..] {
                [0xfe, 0xff, ..] if kind == 5 => (&bytes[2..], false),
                [0xff, 0xfe, ..] if kind == 5 => (&bytes[2..], true),
                _ => (&bytes[..], kind == 4),
            };
            bytes
                .chunks_exact(2)
                .map(|b| {
                    if low {
                        u16::from_le_bytes([b[0], b[1]])
                    } else {
                        u16::from_be_bytes([b[0], b[1]])
                    }
                })
                .collect()
        }
    };
    vm.charge(units.len() * 2)?;
    *vm.body(a[0])? = Body::Chars(units);
    Ok(0)
}

fn encode(vm: &mut Vm, a: &[i64]) -> Out {
    let units = vm.chars(a[0])?;
    let bytes: Vec<u8> = match a[1] {
        // Half a letter cannot be written, and Java puts a question mark there.
        0 => char::decode_utf16(units.iter().copied())
            .map(|c| c.unwrap_or('?'))
            .collect::<String>()
            .into_bytes(),
        kind @ (1 | 2) => {
            let most = if kind == 1 { 255 } else { 127 };
            let one = |&u: &u16| if u <= most { u as u8 } else { b'?' };
            units.iter().map(one).collect()
        }
        4 => units.iter().flat_map(|u| u.to_le_bytes()).collect(),
        kind if kind > 5 => {
            let charset = old(kind)?;
            old_bytes(&String::from_utf16_lossy(units), charset)
        }
        kind => {
            let mark: &[u8] = if kind == 5 { &[0xfe, 0xff] } else { &[] };
            let units = units.iter().flat_map(|u| u.to_be_bytes());
            mark.iter().copied().chain(units).collect()
        }
    };
    let class = vm.class("[B")?;
    let bytes = bytes.into_iter().map(|b| b as i8).collect();
    vm.add(class, Body::Bytes(bytes)).map(i64::from)
}
