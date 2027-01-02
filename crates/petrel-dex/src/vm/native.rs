// SPDX-License-Identifier: GPL-3.0-or-later
//! What the Java code in `runtime/` cannot do by itself. Each native gets exactly the arguments that its
//! declaration there says: the machine has counted them.
use super::*;

mod draw;
mod host;
mod lang;
pub(super) mod net;
mod reflect;
pub(super) mod resources;
mod secret;
mod text;
pub(super) mod zip;

/// The native for a method of ours that has no code.
pub(super) fn find(class: &str, name: &str, shape: &str) -> Option<Native> {
    match class {
        "java/lang/String" | "java/lang/StringBuilder" | "java/lang/StringBuffer" => {
            text::find(name, shape)
        }
        "java/lang/Class" | "petrel/Members" => reflect::find(name),
        "petrel/Host" => host::find(name),
        "petrel/Draw" => draw::find(name),
        "petrel/Jni" => jni::find(name),
        "petrel/Pdf" => pdf(name),
        "petrel/Net" => net::find(name),
        "petrel/Secret" => secret::find(name),
        "petrel/Zip" => zip::find(name),
        _ => lang::find(class, name, shape),
    }
}

/// Pages as a file: what their canvases remember, and how wide and high each of them is.
fn pdf(name: &str) -> Option<Native> {
    (name == "write").then_some(|vm, a| {
        let Body::Refs(tapes) = vm.body(a[0])? else {
            return Err(BAD.into());
        };
        let tapes = tapes.clone();
        let sizes = vm.numbers(a[1])?.to_vec();
        let mut pages = vec![];
        for (tape, size) in tapes.into_iter().zip(sizes.chunks_exact(2)) {
            let ops = vm.canvas(tape.into())?.ops.clone();
            pages.push((ops, [size[0] as f32, size[1] as f32]));
        }
        let data = vm.pdf(&pages)?;
        secret::give(vm, data)
    })
}

/// A place in a list, from a number that an app gave.
fn index(i: i64, most: usize, kind: &'static str) -> Out<usize> {
    match usize::try_from(i) {
        Ok(i) if i <= most => Ok(i),
        _ => raise(kind, format!("length={most}; index={i}")),
    }
}

const BOUNDS: &str = "java/lang/StringIndexOutOfBoundsException";
const ARRAY: &str = "java/lang/ArrayIndexOutOfBoundsException";

/// A part of a list, from two numbers that an app gave.
fn range(from: i64, to: i64, most: usize, kind: &'static str) -> Out<std::ops::Range<usize>> {
    let end = index(to, most, kind)?;
    Ok(index(from, end, kind)?..end)
}

/// The Java side and this one are written by hand, so somebody has to compare them.
#[test]
fn every_native_method_is_there() {
    let mut program = Program::default();
    program.add(RUNTIME.to_vec()).unwrap();
    let file = &program.files[0];
    let mut count = 0;
    for class in file.defined() {
        let (owner, at) = class.unwrap();
        let def = file.class(at).unwrap();
        for member in def.members[2..]
            .iter()
            .flatten()
            .filter(|m| m.flags & 0x100 != 0)
        {
            let (_, name, shape) = file.method(member.index).unwrap();
            let class = owner.trim_start_matches('L').trim_end_matches(';');
            assert!(
                find(class, &name, &shape).is_some(),
                "{class}.{name}{shape}"
            );
            count += 1;
        }
    }
    assert!(count > 200);
}
