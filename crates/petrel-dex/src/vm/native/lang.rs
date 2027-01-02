// SPDX-License-Identifier: GPL-3.0-or-later
//! Objects, threads, numbers and mathematics.
use super::*;

pub(super) fn find(class: &str, name: &str, shape: &str) -> Option<Native> {
    Some(match (class, name) {
        ("java/lang/Object", "getClass") => |vm, a| {
            let class = vm.obj(a[0])?.class;
            vm.mirror(class).map(i64::from)
        },
        ("java/lang/Object", "hashCode") | ("java/lang/System", "identityHashCode") => {
            |_, a| Ok(a[0])
        }
        ("java/lang/Object", "clone") => copy,
        ("java/lang/Object", "notify") => |vm, a| vm.notify(a[0], false),
        ("java/lang/Object", "notifyAll") => |vm, a| vm.notify(a[0], true),
        ("java/lang/Object", "hold") => |vm, a| vm.wait(a[0], a[1]),
        ("java/lang/System", "arraycopy") => array_copy,
        ("java/lang/Throwable", "trail") => |vm, _| vm.trace(),
        ("java/lang/Throwable", "place") => place,
        ("java/lang/Thread", _) => return thread(name),
        ("java/lang/Math", _) => return math(name),
        ("java/lang/Double", "toString") => |vm, a| vm.string(&decimal(double(a[0]), false)),
        ("java/lang/Float", "toString") => |vm, a| vm.string(&decimal(float(a[0]).into(), true)),
        ("java/lang/Double", "parseDouble") => |vm, a| parse(vm, a[0]).map(wide),
        ("java/lang/Float", "parseFloat") => parse_float,
        ("java/lang/Double", "doubleToRawLongBits" | "longBitsToDouble") => |_, a| Ok(a[0]),
        ("java/lang/Float", "floatToRawIntBits" | "intBitsToFloat") => |_, a| Ok(a[0]),
        ("java/lang/Integer", "toString") => |vm, a| vm.string(&(a[0] as i32).to_string()),
        ("java/lang/Long", "toString") => |vm, a| vm.string(&a[0].to_string()),
        ("java/lang/Character", "kind") => |_, a| Ok(letter_kind(a[0] as u32)),
        ("java/lang/Character", "upper") => |_, a| Ok(other_case(a[0] as u32, true)),
        ("java/lang/Character", "lower") => |_, a| Ok(other_case(a[0] as u32, false)),
        ("java/lang/Character", "more") => |_, a| Ok(letters::more(a[0] as u32)),
        ("java/lang/Character", "direction") => |_, a| Ok(letters::direction(a[0] as u32)),
        ("java/lang/Character", "worth") => |_, a| Ok(letters::digit(a[0] as u32)),
        ("java/lang/Character", "script") => |vm, a| vm.string(&letters::script(a[0] as u32)),
        ("java/lang/Character", "block") => |vm, a| match letters::block(a[0] as u32) {
            Some(name) => vm.string(name),
            None => Ok(0),
        },
        ("java/text/Normalizer", "change") => |vm, a| {
            let made = letters::normal(vm.chars(a[0])?, a[1]);
            vm.units(made)
        },
        ("petrel/Sort", "sort") => sort,
        ("petrel/Digits", "fixed") => fixed,
        ("petrel/Digits", "power") => power,
        ("petrel/Pattern", "compile") => |vm, a| {
            let text = vm.chars(a[0])?.to_vec();
            match regex::Pattern::new(&text, a[1] as u32) {
                Ok(pattern) => vm.peer(Own::Pattern(Arc::new(pattern))),
                Err(text) => raise("java/lang/IllegalArgumentException", text),
            }
        },
        ("petrel/Pattern", "groups") => |vm, a| Ok(pattern(vm, a[0])?.groups() as i64),
        ("petrel/Pattern", "group") => |vm, a| {
            let name = vm.text(a[1])?;
            Ok(pattern(vm, a[0])?.named(&name).map_or(-1, |i| i as i64))
        },
        // One line for each name, with the number of its group behind it.
        ("petrel/Pattern", "names") => |vm, a| {
            let pattern = pattern(vm, a[0])?;
            let names = pattern.names().iter();
            vm.string(
                &names
                    .map(|n| format!("{}={}\n", n.0, n.1))
                    .collect::<String>(),
            )
        },
        ("petrel/Pattern", "search") => search,
        ("java/lang/Runtime", "collect") => |vm, _| {
            // It happens at the next place where it can.
            vm.heap.due = 0;
            Ok(0)
        },
        ("java/lang/Runtime", "used") => |vm, _| Ok(vm.heap.used as i64),
        ("java/lang/Runtime", "most") => |_, _| Ok(heap::LIMIT as i64),
        _ => {
            let _ = shape;
            return None;
        }
    })
}

fn pattern(vm: &Vm, id: i64) -> Out<Arc<regex::Pattern>> {
    match vm.own(id)? {
        Own::Pattern(pattern) => Ok(pattern.clone()),
        _ => Err(BAD.into()),
    }
}

/// Looks for a pattern and writes where its groups are into an array. Returns 1 if it was found, plus 2 if
/// more text could change that, plus 4 if it only fits at the end.
fn search(vm: &mut Vm, a: &[i64]) -> Out {
    let pattern = pattern(vm, a[0])?;
    let text = vm.chars(a[1])?;
    let area = range(a[3], a[4], text.len(), BOUNDS)?;
    let mut steps = 0;
    let found = pattern.search(text, a[2] as usize, area, a[5] as u32, &mut steps);
    vm.spent += steps / 2;
    let found = found.map_err(|_| Stop::Raise("java/lang/StackOverflowError", String::new()))?;
    let more = i64::from(found.hit) * 2 + i64::from(found.need) * 4;
    let Some(groups) = found.groups else {
        return Ok(more);
    };
    let Body::Ints(out) = vm.body(a[6])? else {
        return Err(BAD.into());
    };
    for (out, group) in out.iter_mut().zip(groups) {
        *out = group.map_or(-1, |at| at as i32);
    }
    Ok(more + 1)
}

fn copy(vm: &mut Vm, a: &[i64]) -> Out {
    let o = vm.obj(a[0])?;
    let class = o.class;
    let body = match &o.body {
        Body::Fields(v) => Body::Fields(v.clone()),
        Body::Bytes(v) => Body::Bytes(v.clone()),
        Body::Chars(v) => Body::Chars(v.clone()),
        Body::Shorts(v) => Body::Shorts(v.clone()),
        Body::Ints(v) => Body::Ints(v.clone()),
        Body::Longs(v) => Body::Longs(v.clone()),
        Body::Refs(v) => Body::Refs(v.clone()),
        _ => return raise("java/lang/CloneNotSupportedException", String::new()),
    };
    if matches!(body, Body::Fields(_)) {
        let wanted = vm.class("Ljava/lang/Cloneable;")?;
        if !vm.is_a(class, wanted) {
            let name = class::plain(&vm.classes[class as usize].name);
            return raise("java/lang/CloneNotSupportedException", name);
        }
    }
    vm.add(class, body).map(i64::from)
}

fn array_copy(vm: &mut Vm, a: &[i64]) -> Out {
    let (from, to) = (a[0], a[2]);
    let length = |vm: &Vm, id| -> Out<usize> { Ok(vm.obj(id)?.body.len().ok_or(BAD)?) };
    let count = index(a[4], usize::MAX, ARRAY)?;
    let source = range(a[1], a[1].saturating_add(a[4]), length(vm, from)?, ARRAY)?;
    let start = range(a[3], a[3].saturating_add(a[4]), length(vm, to)?, ARRAY)?.start;
    vm.spent += count as u64 / 16;
    macro_rules! go {
        ($($kind:ident)*) => {
            if from == to {
                match vm.body(from)? {
                    $(Body::$kind(v) => v.copy_within(source, start),)*
                    _ => return Err(BAD.into()),
                }
            } else {
                // Taken out for a moment, so that there are two of them to work with.
                let target = std::mem::replace(vm.body(to)?, Body::Nothing);
                let (target, fits) = match (&vm.obj(from)?.body, target) {
                    $((Body::$kind(v), Body::$kind(mut t)) => {
                        t[start..start + count].copy_from_slice(&v[source]);
                        (Body::$kind(t), true)
                    })*
                    (_, target) => (target, false),
                };
                *vm.body(to)? = target;
                if !fits {
                    return raise("java/lang/ArrayStoreException", String::new());
                }
            }
        };
    }
    go!(Bytes Chars Shorts Ints Longs Refs);
    Ok(0)
}

/// Sorts a part of an array of numbers, which have a point if the last argument says so.
fn sort(vm: &mut Vm, a: &[i64]) -> Out {
    let len = vm.obj(a[0])?.body.len().ok_or(BAD)?;
    let part = range(a[1], a[2], len, ARRAY)?;
    vm.spent += part.len() as u64;
    let points = a[3] != 0;
    match vm.body(a[0])? {
        Body::Ints(v) if points => {
            v[part].sort_unstable_by(|a, b| float((*a).into()).total_cmp(&float((*b).into())))
        }
        Body::Longs(v) if points => {
            v[part].sort_unstable_by(|a, b| double(*a).total_cmp(&double(*b)))
        }
        Body::Ints(v) => v[part].sort_unstable(),
        Body::Longs(v) => v[part].sort_unstable(),
        Body::Bytes(v) => v[part].sort_unstable(),
        Body::Chars(v) => v[part].sort_unstable(),
        Body::Shorts(v) => v[part].sort_unstable(),
        _ => return Err(BAD.into()),
    }
    Ok(0)
}

/// The class and the name of a method in a trace.
fn place(vm: &mut Vm, a: &[i64]) -> Out {
    let Some(method) = vm.methods.get(a[0] as usize) else {
        return Ok(0);
    };
    let class = class::plain(&vm.classes[method.class as usize].name);
    let text = format!("{class}.{}", method.name);
    vm.string(&text)
}

fn thread(name: &str) -> Option<Native> {
    Some(match name {
        "currentThread" => |vm, _| Ok(vm.threads[vm.current].as_ref().ok_or(BAD)?.object),
        "self" => |vm, _| Ok(vm.current as i64),
        "begin" => |vm, a| {
            // An app's own class may have a method of this name too, and it is not the one.
            let class = vm.class("Ljava/lang/Thread;")?;
            let main = vm.named_method(class, "main", "()V").ok_or(BAD)?;
            vm.spawn(a[0], main, &[a[0]]).map(|i| i as i64)
        },
        "first" => |vm, _| Ok(vm.threads[0].as_ref().ok_or(BAD)?.object),
        "trail" => |vm, a| {
            let Some(Some(thread)) = vm.threads.get_mut(a[0] as usize) else {
                return vm.trace_of(&[]);
            };
            let frames = std::mem::take(&mut thread.frames);
            let out = vm.trace_of(&frames);
            if let Some(Some(thread)) = vm.threads.get_mut(a[0] as usize) {
                thread.frames = frames;
            }
            out
        },
        "pause" => |vm, a| {
            let thread = vm.threads.get(a[0] as usize).and_then(Option::as_ref);
            Ok(match thread.map(|t| t.state) {
                Some(State::Until(at) | State::Park(at) | State::Wait(_, at, _)) => {
                    if at == i64::MAX { 2 } else { 3 }
                }
                Some(State::Regain(..) | State::Free(_)) => 1,
                _ => 0,
            })
        },
        "rest" => |vm, a| {
            Err(Stop::Wait(State::Until(
                vm.clock().saturating_add(a[0].max(0)),
            )))
        },
        "park" => |vm, a| {
            let until = if a[0] < 0 {
                i64::MAX
            } else {
                vm.clock().saturating_add(a[0])
            };
            Err(Stop::Wait(State::Park(until)))
        },
        "unpark" => |vm, a| {
            vm.unpark(a[0] as usize);
            Ok(0)
        },
        "wake" => |vm, a| {
            vm.interrupt(a[0] as usize);
            Ok(0)
        },
        // Whether a thread was interrupted, and maybe forgets it.
        "asked" => |vm, a| {
            let Some(Some(thread)) = vm.threads.get_mut(a[0] as usize) else {
                return Ok(0);
            };
            let was = thread.interrupted;
            thread.interrupted &= a[1] == 0;
            Ok(was.into())
        },
        "holdsLock" => |vm, a| {
            let lock = vm.locks.get(&(a[0] as u32));
            Ok(lock.is_some_and(|l| l.0 as usize == vm.current).into())
        },
        _ => return None,
    })
}

fn math(name: &str) -> Option<Native> {
    macro_rules! one {
        ($f:expr) => {
            |_, a| Ok(wide(($f)(double(a[0]))))
        };
    }
    Some(match name {
        "sin" => one!(f64::sin),
        "cos" => one!(f64::cos),
        "tan" => one!(f64::tan),
        "asin" => one!(f64::asin),
        "acos" => one!(f64::acos),
        "atan" => one!(f64::atan),
        "sinh" => one!(f64::sinh),
        "cosh" => one!(f64::cosh),
        "tanh" => one!(f64::tanh),
        "exp" => one!(f64::exp),
        "expm1" => one!(f64::exp_m1),
        "log" => one!(f64::ln),
        "log10" => one!(f64::log10),
        "log1p" => one!(f64::ln_1p),
        "sqrt" => one!(f64::sqrt),
        "cbrt" => one!(f64::cbrt),
        "floor" => one!(f64::floor),
        "ceil" => one!(f64::ceil),
        "rint" => one!(f64::round_ties_even),
        "atan2" => |_, a| Ok(wide(double(a[0]).atan2(double(a[2])))),
        "pow" => |_, a| {
            let (x, y) = (double(a[0]), double(a[2]));
            // Java knows no answer here, where others say 1.
            let unclear = x.abs() == 1. && !y.is_finite();
            Ok(wide(if unclear { f64::NAN } else { x.powf(y) }))
        },
        "hypot" => |_, a| Ok(wide(double(a[0]).hypot(double(a[2])))),
        _ => return None,
    })
}

/// A number as Java writes it: with a point, and with an exponent if it is large or small.
pub(super) fn decimal(v: f64, single: bool) -> String {
    if v.is_nan() {
        return "NaN".into();
    }
    if v.is_infinite() {
        return if v > 0. { "Infinity" } else { "-Infinity" }.into();
    }
    if v == 0. {
        return if v.is_sign_negative() { "-0.0" } else { "0.0" }.into();
    }
    // The shortest digits that mean the same number.
    let short = if single {
        format!("{:e}", v as f32)
    } else {
        format!("{v:e}")
    };
    let (digits, exponent) = short.split_once('e').unwrap_or((&short, "0"));
    if (1e-3..1e7).contains(&v.abs()) {
        let text = if single {
            (v as f32).to_string()
        } else {
            v.to_string()
        };
        return if text.contains('.') {
            text
        } else {
            text + ".0"
        };
    }
    let point = if digits.contains('.') { "" } else { ".0" };
    format!("{digits}{point}E{exponent}")
}

fn parse(vm: &Vm, id: i64) -> Out<f64> {
    if id == 0 {
        return raise("java/lang/NullPointerException", String::new());
    }
    let text = vm.text(id)?;
    let trimmed = text.trim();
    let number = trimmed
        .strip_suffix(['f', 'F', 'd', 'D'])
        .unwrap_or(trimmed);
    let value = match number.trim_start_matches(['+', '-']) {
        "NaN" => Some(f64::NAN),
        "Infinity" => Some(if number.starts_with('-') {
            f64::NEG_INFINITY
        } else {
            f64::INFINITY
        }),
        // Rust also reads words for these.
        _ if number.contains(['n', 'N', 'i', 'I']) => None,
        _ => number.parse().ok(),
    };
    match value {
        Some(value) => Ok(value),
        None if trimmed.is_empty() => raise("java/lang/NumberFormatException", "empty String"),
        None => raise(
            "java/lang/NumberFormatException",
            format!("For input string: \"{text}\""),
        ),
    }
}

fn parse_float(vm: &mut Vm, a: &[i64]) -> Out {
    let value = parse(vm, a[0])?;
    // Read again, so that it is not rounded twice.
    let text = vm.text(a[0])?;
    let text = text.trim().trim_end_matches(['f', 'F', 'd', 'D']);
    Ok(bits(text.parse().unwrap_or(value as f32)))
}

/// A number with a number of digits behind its point, rounded half up, as `Formatter` and
/// `DecimalFormat` want it.
fn fixed(vm: &mut Vm, a: &[i64]) -> Out {
    let (value, places) = (double(a[0]), a[2].clamp(0, 340) as usize);
    if !value.is_finite() {
        return vm.string(&decimal(value, false));
    }
    let even = a[3] != 0;
    // What a person would write down is rounded, and not what the number is exactly.
    let text = format!("{value}");
    let (whole, part) = text.split_once('.').unwrap_or((&text, ""));
    let mut digits: Vec<u8> = whole.trim_start_matches('-').bytes().collect();
    digits.extend(part.bytes().take(places));
    digits.resize(digits.len() + places.saturating_sub(part.len()), b'0');
    let rest = part.as_bytes().get(places..).unwrap_or_default();
    let last = digits.last().copied().unwrap_or(b'0');
    let up = match rest.first() {
        Some(b'5') if even && rest[1..].iter().all(|&d| d == b'0') => (last - b'0') % 2 == 1,
        Some(d) => *d >= b'5',
        None => false,
    };
    if up {
        let mut carry = true;
        for digit in digits.iter_mut().rev() {
            if *digit == b'9' {
                *digit = b'0';
            } else {
                *digit += 1;
                carry = false;
                break;
            }
        }
        if carry {
            digits.insert(0, b'1');
        }
    }
    let zero = digits.iter().all(|&d| d == b'0');
    let mut out = String::new();
    if value.is_sign_negative() && !zero {
        out.push('-');
    }
    let point = digits.len() - places;
    for (i, digit) in digits.iter().enumerate() {
        if i == point {
            out.push('.');
        }
        out.push(char::from(*digit));
    }
    vm.string(&out)
}

/// A number with an exponent, as `%e` writes it.
fn power(vm: &mut Vm, a: &[i64]) -> Out {
    let text = format!("{:.*e}", a[2].clamp(0, 340) as usize, double(a[0]));
    let (digits, exponent) = text.split_once('e').unwrap_or((&text, "0"));
    let (sign, exponent) = match exponent.strip_prefix('-') {
        Some(rest) => ('-', rest),
        None => ('+', exponent),
    };
    vm.string(&format!("{digits}e{sign}{exponent:0>2}"))
}

/// What a letter is, as bits: letter, digit, upper case, lower case, space, white space, control.
fn letter_kind(c: u32) -> i64 {
    let kind = letters::kind(c);
    let letter = |is: fn(char) -> bool| char::from_u32(c).is_some_and(is);
    let space = (12..=14).contains(&kind);
    let fixed = matches!(c, 0xa0 | 0x2007 | 0x202f);
    let flags: i64 = [
        (1..=5).contains(&kind),
        kind == 9,
        letter(char::is_uppercase),
        letter(char::is_lowercase),
        space,
        space && !fixed || matches!(c, 9..=13 | 0x1c..=0x1f),
        kind == 15,
        letter(char::is_alphabetic),
    ]
    .iter()
    .enumerate()
    .map(|(i, &is)| i64::from(is) << i)
    .sum();
    flags | i64::from(kind) << 8
}

fn other_case(c: u32, upper: bool) -> i64 {
    let Some(letter) = char::from_u32(c) else {
        return i64::from(c);
    };
    let one = |mut other: Box<dyn Iterator<Item = char>>| match (other.next(), other.next()) {
        (Some(other), None) => i64::from(other as u32),
        // It would become more than one letter.
        _ => i64::from(c),
    };
    if upper {
        one(Box::new(letter.to_uppercase()))
    } else {
        one(Box::new(letter.to_lowercase()))
    }
}

#[test]
fn numbers_look_as_in_java() {
    for (v, text) in [
        (1., "1.0"),
        (0.1, "0.1"),
        (1e7, "1.0E7"),
        (1.5e-5, "1.5E-5"),
        (-123456.789, "-123456.789"),
        (0.001, "0.001"),
    ] {
        assert_eq!(decimal(v, false), text);
    }
    assert_eq!(decimal(f64::from(0.1f32), true), "0.1");
}
