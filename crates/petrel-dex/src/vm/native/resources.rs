// SPDX-License-Identifier: GPL-3.0-or-later
//! Resources, styles and XML files, as arrays that the Java side reads.
use super::*;
use crate::res::{Bag, Name, Node, Value, kind, xml};
use crate::system;

/// What one theme says, by the numbers of attributes.
pub(crate) type Theme = HashMap<u32, Value>;

/// How many numbers there are for each attribute of a view: kind, data, resource and density.
const STRIDE: usize = 4;

pub(super) fn find(name: &str) -> Option<Native> {
    Some(match name {
        "resourceId" => |vm, a| Ok(i64::from(vm.host.resources.id(&vm.text(a[0])?) as i32)),
        "resourceName" => |vm, a| {
            let name = vm.host.resources.name(a[0] as u32).map(str::to_owned);
            match name {
                Some(name) => vm.string(&name),
                None => Ok(0),
            }
        },
        // Looks up a value and returns its text. The array gets its kind, data, resource and density, and
        // a kind of -1 if there is none.
        "resource" => |vm, a| {
            let id = a[0] as u32;
            let known = vm.host.resources.entry(id).is_some() || system::entry(id).is_some();
            let value = Value::new(kind::REFERENCE, id);
            let found = vm.host.resources.resolve(&value).filter(|_| known);
            answer(vm, found, a[1])
        },
        // A list or a style: kind, data and key of each item, and its texts.
        "bag" => |vm, a| {
            let id = a[0] as u32;
            let Some(bag) = bag(vm, id) else { return Ok(0) };
            let mut numbers = vec![bag.parent as i32];
            let mut texts = vec![];
            for (key, value) in &bag.items {
                let (value, resource, _) =
                    vm.host
                        .resources
                        .resolve(value)
                        .unwrap_or((value.clone(), 0, 0));
                let fields = [*key, value.kind.into(), value.data, resource];
                numbers.extend(fields.map(|v| v as i32));
                texts.push(value.text);
            }
            let numbers = vm.ints(numbers)?;
            let texts = text_array(vm, &texts)?;
            couple(vm, numbers, texts)
        },
        "newTheme" => |vm, _| vm.peer(Own::Theme(Box::default())),
        "applyStyle" => |vm, a| {
            let mut theme = theme(vm, a[0])?.clone();
            let own = merged(vm, a[1] as u32);
            if a[2] != 0 {
                theme.extend(own);
            } else {
                for (key, value) in own {
                    theme.entry(key).or_insert(value);
                }
            }
            vm.charge(theme.len() * size_of::<(u32, Value)>())?;
            set_theme(vm, a[0], theme)
        },
        "copyTheme" => |vm, a| {
            let theme = theme(vm, a[1])?.clone();
            set_theme(vm, a[0], theme)
        },
        "themeValue" => |vm, a| {
            let theme = theme(vm, a[0])?;
            let found = theme.get(&(a[1] as u32)).cloned();
            let found = found.and_then(|value| through(vm, theme, &value, a[2] != 0));
            answer(vm, found, a[3])
        },
        "styled" => styled,
        "xml" => |vm, a| {
            let data = vm.apk.files.file(&vm.text(a[0])?);
            match data.and_then(|data| xml(&data)) {
                Ok(nodes) => nodes_as_arrays(vm, &nodes),
                Err(text) => raise("android/content/res/Resources$NotFoundException", text),
            }
        },
        _ => return None,
    })
}

fn theme(vm: &Vm, id: i64) -> Out<&Theme> {
    match vm.own(id)? {
        Own::Theme(theme) => Ok(theme),
        _ => Err(BAD.into()),
    }
}

fn set_theme(vm: &mut Vm, id: i64, new: Theme) -> Out {
    match vm.own_mut(id)? {
        Own::Theme(theme) => **theme = new,
        _ => return Err(BAD.into()),
    }
    Ok(0)
}

fn bag(vm: &Vm, id: u32) -> Option<&Bag> {
    vm.host.resources.bag(id).or_else(|| system::bag(id))
}

/// A style and all those above it.
fn line(vm: &Vm, id: u32) -> Vec<&Bag> {
    let mut out = vec![];
    let mut next = id;
    while let Some(bag) = bag(vm, next).filter(|_| out.len() < 40) {
        out.push(bag);
        next = bag.parent;
    }
    out
}

/// All that a style says, together with those above it.
fn merged(vm: &Vm, id: u32) -> Theme {
    let mut out = Theme::new();
    for bag in line(vm, id) {
        for (&key, value) in &bag.items {
            out.entry(key).or_insert_with(|| value.clone());
        }
    }
    out
}

/// What a value leads to, by way of a theme.
fn through(vm: &Vm, theme: &Theme, value: &Value, resolve: bool) -> Option<(Value, u32, u32)> {
    let mut value = value.clone();
    for _ in 0..20 {
        match value.kind {
            kind::ATTRIBUTE => value = theme.get(&value.data)?.clone(),
            kind::REFERENCE if resolve && value.data != 0 => {
                let (next, last, density) = vm.host.resources.resolve(&value)?;
                if next.kind != kind::ATTRIBUTE {
                    return Some((next, last, density));
                }
                value = next;
            }
            kind::REFERENCE => {
                let id = value.data;
                return Some((value, id, 0));
            }
            _ => return Some((value, 0, 0)),
        }
    }
    None
}

fn write(out: &mut [i32], found: Option<&(Value, u32, u32)>) {
    let values = match found {
        Some((value, id, density)) => [
            i32::from(value.kind),
            value.data as i32,
            *id as i32,
            *density as i32,
        ],
        None => [-1, 0, 0, 0],
    };
    for (out, value) in out.iter_mut().zip(values) {
        *out = value;
    }
}

fn answer(vm: &mut Vm, found: Option<(Value, u32, u32)>, out: i64) -> Out {
    if let Body::Ints(out) = vm.body(out)? {
        write(out, found.as_ref());
    }
    match found.and_then(|f| f.0.text) {
        Some(text) => vm.string(&text),
        None => Ok(0),
    }
}

/// The values for a list of attributes: from a view's own XML, its style, the style that its theme has
/// for such views, and the theme itself, in this order.
///
/// Arguments: theme, attributes of the XML (number, kind, data) and their texts, attribute with the
/// style, style, wanted attributes, and where the numbers go. Returns the texts.
fn styled(vm: &mut Vm, a: &[i64]) -> Out {
    let empty = Theme::new();
    let theme = if a[0] == 0 { &empty } else { theme(vm, a[0])? };
    let own = if a[1] == 0 { &[] } else { vm.numbers(a[1])? };
    let own_texts: &[u32] = match a[2] {
        0 => &[],
        id => match &vm.obj(id)?.body {
            Body::Refs(items) => items,
            _ => return Err(BAD.into()),
        },
    };
    let wanted = vm.numbers(a[6])?;
    let mut set = Theme::new();
    // The style that the XML names, or that the caller gives.
    let mut styles = vec![a[3] as u32];
    if let Some(value) = theme.get(&(a[4] as u32)).filter(|_| a[4] != 0)
        && let Some((found, id, _)) = through(vm, theme, value, false)
        && found.kind == kind::REFERENCE
    {
        styles.push(id);
    } else {
        styles.push(a[5] as u32);
    }
    for id in styles.into_iter().filter(|&id| id != 0) {
        // A style may also come by way of an attribute.
        let id = match vm.host.resources.entry(id) {
            Some((value, _)) => through(vm, theme, value, false).map_or(id, |f| f.1),
            None => id,
        };
        for bag in line(vm, id) {
            for (&key, value) in &bag.items {
                set.entry(key).or_insert_with(|| value.clone());
            }
        }
    }
    let mut numbers = vec![0; wanted.len() * STRIDE];
    let mut texts: Vec<Option<Name>> = vec![None; wanted.len()];
    for (i, &id) in wanted.iter().enumerate() {
        let id = id as u32;
        let place = own.chunks_exact(3).position(|o| o[0] as u32 == id);
        let value = match place.filter(|_| id != 0) {
            Some(k) => {
                let mut value = Value::new(own[3 * k + 1] as u8, own[3 * k + 2] as u32);
                if value.kind == kind::STRING {
                    let text = own_texts.get(k).copied().unwrap_or(0);
                    value.text = Some(vm.text(text.into())?.into());
                }
                Some(value)
            }
            None => set.get(&id).or_else(|| theme.get(&id)).cloned(),
        };
        let found = value.and_then(|value| through(vm, theme, &value, true));
        // `@null` says that there is none, which is something else than saying nothing.
        let found = found.map(|f| match f.0 {
            Value {
                kind: kind::REFERENCE,
                data: 0,
                ..
            } => (Value::default(), 0, 0),
            _ => f,
        });
        write(&mut numbers[i * STRIDE..], found.as_ref());
        texts[i] = found.and_then(|f| f.0.text);
    }
    vm.spent += wanted.len() as u64 * 8;
    let Body::Ints(out) = vm.body(a[7])? else {
        return Err(BAD.into());
    };
    if out.len() != numbers.len() {
        return Err(BAD.into());
    }
    out.copy_from_slice(&numbers);
    text_array(vm, &texts)
}

fn text_array(vm: &mut Vm, texts: &[Option<Name>]) -> Out {
    let mut ids = vec![];
    for text in texts {
        ids.push(match text {
            Some(text) => vm.string(text)? as u32,
            None => 0,
        });
    }
    let class = vm.class("[Ljava/lang/String;")?;
    vm.add(class, Body::Refs(ids)).map(i64::from)
}

/// Numbers and their texts as one thing.
fn couple(vm: &mut Vm, numbers: i64, texts: i64) -> Out {
    let class = vm.class("[Ljava/lang/Object;")?;
    let items = vec![numbers as u32, texts as u32];
    vm.add(class, Body::Refs(items)).map(i64::from)
}

/// An XML file as numbers and texts. A start is 2, its name, its line, how many attributes it has, and
/// for each of them its name, number, whether it is of a name space, its text, kind, data, and the text
/// of its value. An end is 3 and its name, and text is 4 and the text. Texts are numbers in the list,
/// and -1 is none.
fn nodes_as_arrays(vm: &mut Vm, nodes: &[Node]) -> Out {
    let mut known: HashMap<Name, i32> = HashMap::new();
    let mut list: Vec<Option<Name>> = vec![];
    let mut number = |text: &Name| {
        *known.entry(text.clone()).or_insert_with(|| {
            list.push(Some(text.clone()));
            list.len() as i32 - 1
        })
    };
    let mut out = vec![];
    for node in nodes {
        match node {
            Node::Open { name, line, attrs } => {
                out.extend([2, number(name), *line as i32, attrs.len() as i32]);
                for a in attrs {
                    out.extend([
                        number(&a.name),
                        a.id as i32,
                        a.spaced.into(),
                        a.raw.as_ref().map_or(-1, &mut number),
                        a.value.kind.into(),
                        a.value.data as i32,
                        a.value.text.as_ref().map_or(-1, &mut number),
                    ]);
                }
            }
            Node::Close(name) => out.extend([3, number(name)]),
            Node::Text(text) => out.extend([4, number(text)]),
        }
    }
    vm.spent += out.len() as u64;
    let numbers = vm.ints(out)?;
    let texts = text_array(vm, &list)?;
    couple(vm, numbers, texts)
}
