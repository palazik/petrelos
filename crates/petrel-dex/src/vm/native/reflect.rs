// SPDX-License-Identifier: GPL-3.0-or-later
//! What classes say about themselves, and calls by name.
use super::*;

pub(super) fn find(name: &str) -> Option<Native> {
    Some(match name {
        "getName" => |vm, a| {
            let name = &vm.classes[of(vm, a[0])? as usize].name;
            let text = match &**name {
                "Z" => "boolean".into(),
                "B" => "byte".into(),
                "C" => "char".into(),
                "S" => "short".into(),
                "I" => "int".into(),
                "J" => "long".into(),
                "F" => "float".into(),
                "D" => "double".into(),
                "V" => "void".into(),
                name if name.starts_with('[') => name.replace('/', "."),
                name => class::plain(name),
            };
            vm.string(&text)
        },
        "descriptor" => |vm, a| {
            let name = vm.classes[of(vm, a[0])? as usize].name.clone();
            vm.string(&name)
        },
        "isInstance" => |vm, a| {
            if a[1] == 0 {
                return Ok(0);
            }
            let class = vm.obj(a[1])?.class;
            Ok(vm.is_a(class, of(vm, a[0])?).into())
        },
        "isAssignableFrom" => |vm, a| Ok(vm.is_a(of(vm, a[1])?, of(vm, a[0])?).into()),
        "flags" => |vm, a| Ok(vm.classes[of(vm, a[0])? as usize].flags.into()),
        "part" => |vm, a| match vm.classes[of(vm, a[0])? as usize].part {
            0 => Ok(0),
            part => vm.mirror(part).map(i64::from),
        },
        "above" => |vm, a| match vm.classes[of(vm, a[0])? as usize].sup {
            0 => Ok(0),
            sup => vm.mirror(sup).map(i64::from),
        },
        "interfaces" => |vm, a| {
            let ids = vm.classes[of(vm, a[0])? as usize].interfaces.clone();
            mirrors(vm, ids)
        },
        // By its descriptor.
        "byName" => |vm, a| {
            let name = vm.text(a[0])?;
            if name.len() > 1024 || name.is_empty() {
                return raise("java/lang/ClassNotFoundException", String::new());
            }
            let base = name.trim_start_matches('[');
            if base.starts_with('L') && !vm.has_class(base)
                || base.len() > 1 && !base.ends_with(';')
            {
                return raise("java/lang/ClassNotFoundException", class::plain(&name));
            }
            let class = vm.class(&name)?;
            vm.mirror(class).map(i64::from)
        },
        // Runs the initialiser of a class if that did not happen yet.
        "ready" => |vm, a| {
            let class = of(vm, a[0])?;
            vm.prepare(class).map(|()| 0)
        },
        "allocate" => |vm, a| {
            let class = of(vm, a[0])?;
            vm.prepare(class)?;
            if vm.classes[class as usize].flags & (flag::ABSTRACT | flag::INTERFACE) != 0 {
                return raise("java/lang/InstantiationException", String::new());
            }
            vm.new_object(class)
        },
        "newArray" => |vm, a| {
            let part = vm.classes[of(vm, a[0])? as usize].name.clone();
            if a[1] < 0 {
                return raise("java/lang/NegativeArraySizeException", a[1].to_string());
            }
            let class = vm.class(&format!("[{part}"))?;
            vm.new_array(class, a[1] as usize)
        },
        "methods" => |vm, a| {
            let class = of(vm, a[0])?;
            let methods = &vm.classes[class as usize].methods;
            let methods = methods.iter().map(|&m| m as i32).collect();
            vm.ints(methods)
        },
        "fieldCount" => |vm, a| Ok(vm.classes[of(vm, a[0])? as usize].fields.len() as i64),
        "methodName" => |vm, a| {
            let name = method(vm, a[0])?.name.clone();
            vm.string(&name)
        },
        "methodFlags" => |vm, a| Ok(method(vm, a[0])?.flags.into()),
        "methodOwner" => |vm, a| {
            let class = method(vm, a[0])?.class;
            vm.mirror(class).map(i64::from)
        },
        "methodShape" => |vm, a| {
            let shape = method(vm, a[0])?.shape.clone();
            vm.string(&shape)
        },
        "fieldName" => |vm, a| {
            let name = field(vm, a[0], a[1])?.name.clone();
            vm.string(&name)
        },
        "fieldType" => |vm, a| {
            let ty = field(vm, a[0], a[1])?.ty.clone();
            vm.string(&ty)
        },
        "fieldFlags" => |vm, a| Ok(field(vm, a[0], a[1])?.flags.into()),
        "getRaw" | "getObject" => |vm, a| {
            let (slot, fixed) = place(vm, a)?;
            if fixed {
                let class = of(vm, a[0])?;
                Ok(vm.classes[class as usize].statics[slot])
            } else {
                vm.field(a[2], slot)
            }
        },
        "setRaw" | "setObject" => |vm, a| {
            let (slot, fixed) = place(vm, a)?;
            if fixed {
                let class = of(vm, a[0])?;
                vm.classes[class as usize].statics[slot] = a[3];
            } else {
                vm.set_field(a[2], slot, a[3])?;
            }
            Ok(0)
        },
        "signature" => signature,
        "call" | "callObject" => call,
        _ => return None,
    })
}

/// The class that a `java.lang.Class` stands for.
fn of(vm: &Vm, id: i64) -> Out<Id> {
    match vm.obj(id)?.body {
        Body::Class(class) => Ok(class),
        _ => Err(BAD.into()),
    }
}

fn mirrors(vm: &mut Vm, ids: Vec<Id>) -> Out {
    let mut items = vec![];
    for id in ids {
        items.push(vm.mirror(id)?);
    }
    let class = vm.class("[Ljava/lang/Class;")?;
    vm.add(class, Body::Refs(items)).map(i64::from)
}

fn method(vm: &Vm, number: i64) -> Out<&Method> {
    Ok(vm.methods.get(number as usize).ok_or(BAD)?)
}

fn field(vm: &Vm, class: i64, i: i64) -> Out<&class::Field> {
    let class = &vm.classes[of(vm, class)? as usize];
    Ok(class.fields.get(i as usize).ok_or(BAD)?)
}

/// Where the value of a field is, once its class is ready and its object fits.
fn place(vm: &mut Vm, a: &[i64]) -> Out<(usize, bool)> {
    let class = of(vm, a[0])?;
    vm.prepare(class)?;
    let field = field(vm, a[0], a[1])?;
    let found = (field.slot as usize, field.flags & flag::STATIC != 0);
    if !found.1 {
        let own = vm.obj(a[2])?.class;
        if !vm.is_a(own, class) {
            return refuse("the object does not have this field");
        }
    }
    Ok(found)
}

fn signature(vm: &mut Vm, a: &[i64]) -> Out {
    let class = &vm.classes[of(vm, a[0])? as usize];
    if class.def == 0 {
        return vm.string("");
    }
    let index = match a[1] {
        1 => class.fields.get(a[2] as usize).ok_or(BAD)?.index,
        2 => method(vm, a[2])?.member,
        _ => 0,
    };
    let file = &vm.program.files[class.dex];
    let text = file.signature(&file.class(class.def)?, a[1] as usize, index as usize)?;
    vm.string(&text)
}

/// Runs a method with arguments that are all objects.
fn call(vm: &mut Vm, a: &[i64]) -> Out {
    let mut number = a[0] as u32;
    let (shape, flags, class) = {
        let m = method(vm, a[0])?;
        (m.shape.clone(), m.flags, m.class)
    };
    vm.prepare(class)?;
    let mut args = vec![];
    if flags & flag::STATIC == 0 {
        let own = vm.obj(a[1])?.class;
        if !vm.is_a(own, class) {
            return refuse("the object does not have this method");
        }
        args.push(a[1]);
        if a[3] != 0 {
            number = vm.chosen(a[1], number)?;
        }
    }
    let given = match a[2] {
        0 => vec![],
        id => match &vm.obj(id)?.body {
            Body::Refs(items) => items.clone(),
            _ => return Err(BAD.into()),
        },
    };
    let kinds = shape[1..].bytes();
    let mut given = given.into_iter();
    let mut skip = false;
    let mut array = false;
    for kind in kinds {
        if skip {
            skip = kind != b';';
            continue;
        }
        if kind == b')' {
            break;
        }
        if kind == b'[' {
            if !array {
                args.push(given.next().ok_or("wrong number of arguments")?.into());
            }
            array = true;
            continue;
        }
        skip = kind == b'L';
        if std::mem::take(&mut array) {
            continue;
        }
        let Some(value) = given.next() else {
            return refuse("wrong number of arguments");
        };
        if kind == b'L' {
            args.push(value.into());
            continue;
        }
        args.push(unboxed(vm, value.into(), kind)?);
        if matches!(kind, b'J' | b'D') {
            args.push(0);
        }
    }
    if given.next().is_some() {
        return refuse("wrong number of arguments");
    }
    Err(Stop::Call(number, args))
}

/// The number in an object, as another kind of number if need be.
fn unboxed(vm: &Vm, id: i64, kind: u8) -> Out {
    let value = vm.field(id, 0)?;
    let class = &vm.classes[vm.obj(id)?.class as usize].name;
    let whole = matches!(
        &**class,
        "Ljava/lang/Integer;" | "Ljava/lang/Short;" | "Ljava/lang/Byte;" | "Ljava/lang/Character;"
    );
    Ok(match (kind, &**class) {
        (b'F', _) if whole => bits(value as f32),
        (b'D', _) if whole => wide(value as f64),
        (b'F', "Ljava/lang/Long;") => bits(value as f32),
        (b'D', "Ljava/lang/Long;") => wide(value as f64),
        (b'D', "Ljava/lang/Float;") => wide(float(value).into()),
        _ => value,
    })
}
