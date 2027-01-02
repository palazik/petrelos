// SPDX-License-Identifier: GPL-3.0-or-later
//! Libraries that look for others, or for what they are made of themselves.

use std::cell::RefCell;
use std::ffi::{CString, c_char, c_int, c_void};
use std::sync::Arc;

use crate::elf::{Header, Library};
use crate::jni::text;
use crate::{Libraries, system};

type Text = *const c_char;

thread_local! {
    /// What went wrong and nobody has asked for yet, and what somebody has.
    static LAST: RefCell<(Option<CString>, CString)> = RefCell::default();
}

fn all() -> Option<&'static Arc<Libraries>> {
    crate::LIBRARIES.get()
}

fn wrong(why: String) -> *mut c_void {
    LAST.with_borrow_mut(|last| last.0 = CString::new(why).ok());
    std::ptr::null_mut()
}

/// The handle of everything that is not in the package.
const SYSTEM: usize = 0x1000;

pub unsafe extern "C" fn open(name: Text, _: c_int) -> *mut c_void {
    if name.is_null() {
        return std::ptr::null_mut::<c_void>().wrapping_byte_add(SYSTEM);
    }
    // SAFETY: a library gives a text of C.
    let path = unsafe { text(name) };
    let name = path.rsplit('/').next().unwrap_or_default();
    let Some(libraries) = all() else {
        return wrong(format!("dlopen failed: library \"{path}\" not found"));
    };
    if let Some(i) = libraries.number(name) {
        for code in libraries.first(name) {
            // SAFETY: this is the thread of a library, and the code belongs to one that is ready.
            unsafe { crate::call::call(code, &[], b"V") };
        }
        return std::ptr::null_mut::<c_void>().wrapping_byte_add(SYSTEM + i + 1);
    }
    if crate::SYSTEM.contains(&name) {
        return std::ptr::null_mut::<c_void>().wrapping_byte_add(SYSTEM);
    }
    wrong(format!("dlopen failed: library \"{path}\" not found"))
}
pub unsafe extern "C" fn open_with(name: Text, how: c_int, _: *const c_void) -> *mut c_void {
    // SAFETY: as above.
    unsafe { open(name, how) }
}

pub unsafe extern "C" fn symbol(handle: *mut c_void, name: Text) -> *mut c_void {
    // SAFETY: as above.
    let name = unsafe { text(name) };
    let found = all().and_then(|libraries| match handle.addr().checked_sub(SYSTEM + 1) {
        Some(i) => libraries.find_from(i, &name),
        None if handle.addr() == SYSTEM => system(&name),
        None => libraries.find_anywhere(&name),
    });
    match found {
        Some(at) => std::ptr::with_exposed_provenance_mut(at),
        None => wrong(format!("undefined symbol: {name}")),
    }
}

pub extern "C" fn error() -> Text {
    LAST.with_borrow_mut(|last| match last.0.take() {
        Some(why) => {
            last.1 = why;
            last.1.as_ptr()
        }
        None => std::ptr::null(),
    })
}

/// What `dladdr` tells.
#[repr(C)]
pub struct Info {
    file: Text,
    base: *mut c_void,
    name: Text,
    address: *mut c_void,
}

pub unsafe extern "C" fn address(at: *const c_void, out: *mut Info) -> c_int {
    let Some(libraries) = all() else { return 0 };
    let found = libraries.each(|library| {
        library.holds(at.addr()).then(|| {
            let near = library.nearest(at.addr());
            let near = near.map(|(name, at)| (leaked(name), at));
            (leaked(library.name.as_bytes()), library.base(), near)
        })
    });
    let Some((file, base, near)) = found else {
        return 0;
    };
    let (name, address) = near.unwrap_or((std::ptr::null(), 0));
    // SAFETY: the library has room for the answer.
    unsafe {
        out.write(Info {
            file,
            base: std::ptr::with_exposed_provenance_mut(base),
            name,
            address: std::ptr::with_exposed_provenance_mut(address),
        });
    }
    1
}

/// A name that stays, as nobody says when it is not needed any more. The same one is the same place.
fn leaked(name: &[u8]) -> Text {
    use std::collections::HashMap;
    static KNOWN: std::sync::Mutex<Option<HashMap<Vec<u8>, usize>>> = std::sync::Mutex::new(None);
    let mut known = crate::talk::lock(&KNOWN);
    let known = known.get_or_insert_with(HashMap::new);
    let at = known.entry(name.to_vec()).or_insert_with(|| {
        let text = CString::new(name).unwrap_or_default();
        text.into_raw().expose_provenance()
    });
    std::ptr::with_exposed_provenance(*at)
}

/// What `dl_iterate_phdr` tells about each library. Those who throw C++ exceptions find their way
/// back with it.
#[repr(C)]
pub struct Parts {
    base: u64,
    name: Text,
    headers: *const Header,
    count: u16,
    added: u64,
    removed: u64,
    tls: usize,
    tls_at: *mut c_void,
}

pub unsafe extern "C" fn each(
    tell: unsafe extern "C" fn(*mut Parts, usize, *mut c_void) -> c_int,
    with: *mut c_void,
) -> c_int {
    let Some(libraries) = all() else { return 0 };
    let mut list: Vec<Parts> = vec![];
    libraries.each(|library: &Library| {
        list.push(Parts {
            base: library.base() as u64,
            name: leaked(library.name.as_bytes()),
            headers: library.headers.as_ptr(),
            count: library.headers.len() as u16,
            added: 1,
            removed: 0,
            tls: library.tls().map_or(0, |tls| tls.number),
            tls_at: std::ptr::null_mut(),
        });
        None::<()>
    });
    for mut parts in list {
        // SAFETY: the function of the library gets what it expects. The headers stay where they are,
        // as libraries are never removed.
        let answer = unsafe { tell(&raw mut parts, size_of::<Parts>(), with) };
        if answer != 0 {
            return answer;
        }
    }
    0
}
