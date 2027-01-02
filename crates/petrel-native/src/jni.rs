// SPDX-License-Identifier: GPL-3.0-or-later
//! The functions of JNI, as libraries call them. Each one asks the machine, except for what is only
//! about memory: numbers of arrays are used where they are.

use std::collections::HashMap;
use std::ffi::{CStr, c_char, c_void};
use std::sync::{Arc, Mutex, OnceLock};

use petrel_dex::{Answer, Ask, Handle, kinds};

use crate::call::{List, any};
use crate::talk::{ask, attach, attached, detach, give_up, lock, value};

/// What functions get first. It says nothing that they would not find out themselves.
type Env = *const c_void;
type Id = u64;

/// Something that a field, an array or an argument can hold, as a word and back.
trait Value: Copy {
    fn of(word: u64) -> Self;
    fn word(self) -> u64;
}
macro_rules! whole {
    ($($name:ty)*) => {$(
        impl Value for $name {
            fn of(word: u64) -> Self { word as Self }
            fn word(self) -> u64 { self as i64 as u64 }
        }
    )*};
}
whole!(u64 u8 i8 u16 i16 i32 i64);
impl Value for f32 {
    fn of(word: u64) -> Self {
        Self::from_bits(word as u32)
    }
    fn word(self) -> u64 {
        self.to_bits().into()
    }
}
impl Value for f64 {
    fn of(word: u64) -> Self {
        Self::from_bits(word)
    }
    fn word(self) -> u64 {
        self.to_bits()
    }
}
impl Value for () {
    fn of(_: u64) -> Self {}
    fn word(self) -> u64 {
        0
    }
}

/// A text of C. Nothing is an empty one.
///
/// # Safety
/// The pointer is null or that of a text with a zero at its end.
pub unsafe fn text(at: *const c_char) -> String {
    if at.is_null() {
        return String::new();
    }
    // SAFETY: as above.
    String::from_utf8_lossy(unsafe { CStr::from_ptr(at) }.to_bytes()).into_owned()
}

/// Puts something where a caller wants it, if it wants it at all.
///
/// # Safety
/// The pointer is null or there is room for the thing.
unsafe fn put<T>(to: *mut T, thing: T) {
    if !to.is_null() {
        // SAFETY: as above.
        unsafe { to.write(thing) };
    }
}

/// The kinds of what a method takes, and behind them that of what it gives.
fn shape(method: Id) -> Arc<[u8]> {
    static KNOWN: Mutex<Option<HashMap<Id, Arc<[u8]>>>> = Mutex::new(None);
    if let Some(found) = lock(&KNOWN).as_ref().and_then(|known| known.get(&method)) {
        return found.clone();
    }
    let Answer::Text(shape) = ask(Ask::ShapeOf(method)).answer else {
        give_up("a library called a method that is none");
    };
    let found: Arc<[u8]> = kinds(&shape).into();
    let mut known = lock(&KNOWN);
    known
        .get_or_insert_with(HashMap::new)
        .insert(method, found.clone());
    found
}

/// The arguments behind a method: a list of C, or an array of words.
#[derive(Clone, Copy)]
enum Given {
    List(*mut List),
    Words(*const u64),
}

/// # Safety
/// There have to be as many arguments as the method takes, and of these kinds.
unsafe fn words(method: Id, given: Given) -> Vec<u64> {
    let kinds = shape(method);
    let (_, kinds) = kinds.split_last().unwrap_or((&b'V', &[]));
    let each = kinds.iter().enumerate().map(|(i, &kind)| {
        // SAFETY: as above.
        unsafe {
            match given {
                // C makes larger ones out of small ones on the way.
                Given::List(list) => match (kind, (*list).next(matches!(kind, b'F' | b'D'))) {
                    (b'F', word) => (f64::from_bits(word) as f32).to_bits().into(),
                    (_, word) => word,
                },
                Given::Words(words) => words.add(i).read(),
            }
        }
    });
    each.collect()
}

unsafe fn call<T: Value>(object: Handle, method: Id, chosen: bool, given: Given) -> T {
    // SAFETY: the caller of each function below vouches for its arguments.
    let args = unsafe { words(method, given) };
    T::of(value(&ask(Ask::Call {
        object,
        method,
        chosen,
        args,
    })))
}

/// Everything that is there once for each kind of values.
macro_rules! values {
    ($($kind:ident $type:ty;)*) => {$(
        mod $kind {
            use super::*;

            any!(call, 3, call_list);
            pub unsafe extern "C" fn call_list(_: Env, object: Handle, method: Id, list: *mut List) -> $type {
                // SAFETY: this is what the library promises.
                unsafe { super::call(object, method, true, Given::List(list)) }
            }
            pub unsafe extern "C" fn call_words(_: Env, object: Handle, method: Id, words: *const u64) -> $type {
                // SAFETY: as above.
                unsafe { super::call(object, method, true, Given::Words(words)) }
            }
            any!(exact, 4, exact_list);
            pub unsafe extern "C" fn exact_list(_: Env, object: Handle, _: Handle, method: Id, list: *mut List) -> $type {
                // SAFETY: as above.
                unsafe { super::call(object, method, false, Given::List(list)) }
            }
            pub unsafe extern "C" fn exact_words(_: Env, object: Handle, _: Handle, method: Id, words: *const u64) -> $type {
                // SAFETY: as above.
                unsafe { super::call(object, method, false, Given::Words(words)) }
            }
            any!(fixed, 3, fixed_list);
            pub unsafe extern "C" fn fixed_list(_: Env, _: Handle, method: Id, list: *mut List) -> $type {
                // SAFETY: as above.
                unsafe { super::call(0, method, false, Given::List(list)) }
            }
            pub unsafe extern "C" fn fixed_words(_: Env, _: Handle, method: Id, words: *const u64) -> $type {
                // SAFETY: as above.
                unsafe { super::call(0, method, false, Given::Words(words)) }
            }
        }
    )*};
}
values! {
    object u64; boolean u8; byte i8; character u16; short i16; int i32; long i64; float f32; double f64; void ();
}

/// Fields hold all of these, and a field that belongs to its class needs no object.
extern "C" fn get<T: Value>(_: Env, object: Handle, field: Id) -> T {
    T::of(value(&ask(Ask::Get { object, field })))
}
extern "C" fn set<T: Value>(_: Env, object: Handle, field: Id, value: T) {
    let value = value.word();
    ask(Ask::Set {
        object,
        field,
        value,
    });
}

/// The letter of a kind, for arrays.
trait Number: Value {
    const KIND: u8;
}
macro_rules! number {
    ($($type:ty, $kind:literal;)*) => {$(impl Number for $type { const KIND: u8 = $kind; })*};
}
number! { u8, b'Z'; i8, b'B'; u16, b'C'; i16, b'S'; i32, b'I'; i64, b'J'; f32, b'F'; f64, b'D'; }

extern "C" fn new_array<T: Number>(_: Env, length: i32) -> Handle {
    match usize::try_from(length) {
        Ok(length) => value(&ask(Ask::Array(T::KIND, length))),
        Err(_) => raise("java/lang/NegativeArraySizeException", &length.to_string()),
    }
}

fn raise(class: &str, why: &str) -> Handle {
    let class = value(&ask(Ask::Class(class.to_owned())));
    ask(Ask::ThrowNew(class, why.to_owned()));
    ask(Ask::Forget(class));
    0
}

fn place(array: Handle) -> (*mut c_void, usize) {
    match ask(Ask::Place(array)).answer {
        Answer::Place(at, count) => (std::ptr::with_exposed_provenance_mut(at as usize), count),
        _ => (std::ptr::null_mut(), 0),
    }
}

/// Numbers of an array are given out as they are. So nothing has to be written back later.
unsafe extern "C" fn elements(_: Env, array: Handle, copied: *mut u8) -> *mut c_void {
    // SAFETY: the library gives a place for the answer, or none.
    unsafe { put(copied, 0) };
    place(array).0
}
extern "C" fn release(_: Env, _: Handle, _: *mut c_void, _: i32) {}

/// The part of an array that somebody wants, if it is there.
fn part<T: Number>(array: Handle, from: i32, count: i32) -> Option<(*mut T, usize)> {
    let (at, length) = place(array);
    let (start, size) = (usize::try_from(from), usize::try_from(count));
    if let (Ok(start), Ok(size)) = (start, size)
        && start + size <= length
    {
        return Some((at.cast::<T>().wrapping_add(start), size));
    }
    let why = format!("offset={from} length={count} src.length={length}");
    raise("java/lang/ArrayIndexOutOfBoundsException", &why);
    None
}
unsafe extern "C" fn region<T: Number>(_: Env, array: Handle, from: i32, count: i32, out: *mut T) {
    if let Some((at, count)) = part::<T>(array, from, count) {
        // SAFETY: the machine says that the numbers are there, and the library that it has room.
        unsafe { std::ptr::copy(at, out, count) };
    }
}
unsafe extern "C" fn set_region<T: Number>(
    _: Env,
    array: Handle,
    from: i32,
    count: i32,
    given: *const T,
) {
    if let Some((at, count)) = part::<T>(array, from, count) {
        // SAFETY: the other way round.
        unsafe { std::ptr::copy(given, at, count) };
    }
}

extern "C" fn version(_: Env) -> i32 {
    0x10006
}
extern "C" fn define_class(_: Env, _: *const c_char, _: Handle, _: *const u8, _: i32) -> Handle {
    raise(
        "java/lang/UnsupportedOperationException",
        "classes cannot be made from bytes",
    )
}
unsafe extern "C" fn find_class(_: Env, name: *const c_char) -> Handle {
    // SAFETY: names are texts of C.
    value(&ask(Ask::Class(unsafe { text(name) })))
}
extern "C" fn from_reflected(_: Env, object: Handle) -> Id {
    value(&ask(Ask::FromReflected(object)))
}
extern "C" fn reflected_method(_: Env, class: Handle, id: Id, fixed: u8) -> Handle {
    value(&ask(Ask::Reflected {
        class,
        id,
        field: false,
        fixed: fixed != 0,
    }))
}
extern "C" fn reflected_field(_: Env, class: Handle, id: Id, fixed: u8) -> Handle {
    value(&ask(Ask::Reflected {
        class,
        id,
        field: true,
        fixed: fixed != 0,
    }))
}
extern "C" fn superclass(_: Env, class: Handle) -> Handle {
    value(&ask(Ask::Above(class)))
}
extern "C" fn assignable(_: Env, from: Handle, to: Handle) -> u8 {
    value(&ask(Ask::Assignable(from, to))) as u8
}
extern "C" fn throw(_: Env, error: Handle) -> i32 {
    ask(Ask::Throw(error));
    0
}
unsafe extern "C" fn throw_new(_: Env, class: Handle, why: *const c_char) -> i32 {
    // SAFETY: as for names.
    ask(Ask::ThrowNew(class, unsafe { text(why) }));
    0
}
extern "C" fn occurred(_: Env) -> Handle {
    value(&ask(Ask::Thrown))
}
extern "C" fn describe(_: Env) {
    ask(Ask::Describe);
}
extern "C" fn clear(_: Env) {
    ask(Ask::Clear);
}
extern "C" fn check(_: Env) -> u8 {
    let thrown = value(&ask(Ask::Thrown));
    if thrown != 0 {
        ask(Ask::Forget(thrown));
    }
    u8::from(thrown != 0)
}
unsafe extern "C" fn fatal(_: Env, why: *const c_char) {
    // SAFETY: as for names.
    give_up(&unsafe { text(why) })
}
extern "C" fn push(_: Env, _: i32) -> i32 {
    ask(Ask::Push);
    0
}
extern "C" fn pop(_: Env, result: Handle) -> Handle {
    value(&ask(Ask::Pop(result)))
}
extern "C" fn keep(_: Env, object: Handle) -> Handle {
    value(&ask(Ask::Keep(object)))
}
extern "C" fn keep_weak(_: Env, object: Handle) -> Handle {
    value(&ask(Ask::KeepWeak(object)))
}
extern "C" fn forget(_: Env, object: Handle) {
    if object != 0 {
        ask(Ask::Forget(object));
    }
}
extern "C" fn same(_: Env, a: Handle, b: Handle) -> u8 {
    value(&ask(Ask::Same(a, b))) as u8
}
extern "C" fn again(_: Env, object: Handle) -> Handle {
    value(&ask(Ask::Local(object)))
}
extern "C" fn room(_: Env, _: i32) -> i32 {
    0
}
extern "C" fn alloc(_: Env, class: Handle) -> Handle {
    value(&ask(Ask::New {
        class,
        method: None,
        args: vec![],
    }))
}
any!(new, 3, new_list);
unsafe extern "C" fn new_list(_: Env, class: Handle, method: Id, list: *mut List) -> Handle {
    // SAFETY: this is what the library promises.
    unsafe { make(class, method, Given::List(list)) }
}
unsafe extern "C" fn new_words(_: Env, class: Handle, method: Id, words: *const u64) -> Handle {
    // SAFETY: as above.
    unsafe { make(class, method, Given::Words(words)) }
}
unsafe fn make(class: Handle, method: Id, given: Given) -> Handle {
    // SAFETY: as above.
    let args = unsafe { words(method, given) };
    let reply = ask(Ask::New {
        class,
        method: Some(method),
        args,
    });
    if reply.thrown { 0 } else { value(&reply) }
}
extern "C" fn class_of(_: Env, object: Handle) -> Handle {
    value(&ask(Ask::ClassOf(object)))
}
extern "C" fn instance(_: Env, object: Handle, class: Handle) -> u8 {
    value(&ask(Ask::IsInstance(object, class))) as u8
}

unsafe fn member(
    class: Handle,
    name: *const c_char,
    shape: *const c_char,
    fixed: bool,
    field: bool,
) -> Id {
    // SAFETY: both are texts of C.
    let (name, shape) = unsafe { (text(name), text(shape)) };
    value(&ask(if field {
        Ask::Field {
            class,
            name,
            shape,
            fixed,
        }
    } else {
        Ask::Method {
            class,
            name,
            shape,
            fixed,
        }
    }))
}
unsafe extern "C" fn method(
    _: Env,
    class: Handle,
    name: *const c_char,
    shape: *const c_char,
) -> Id {
    // SAFETY: this is what the library promises.
    unsafe { member(class, name, shape, false, false) }
}
unsafe extern "C" fn fixed_method(
    _: Env,
    class: Handle,
    name: *const c_char,
    shape: *const c_char,
) -> Id {
    // SAFETY: as above.
    unsafe { member(class, name, shape, true, false) }
}
unsafe extern "C" fn field(_: Env, class: Handle, name: *const c_char, shape: *const c_char) -> Id {
    // SAFETY: as above.
    unsafe { member(class, name, shape, false, true) }
}
unsafe extern "C" fn fixed_field(
    _: Env,
    class: Handle,
    name: *const c_char,
    shape: *const c_char,
) -> Id {
    // SAFETY: as above.
    unsafe { member(class, name, shape, true, true) }
}

/// Java's own way to write texts in bytes: zero is two of them, and letters outside of the first
/// 65536 are written as their two halves.
fn bytes_of(units: &[u16]) -> Vec<u8> {
    let mut out = Vec::with_capacity(units.len());
    for &unit in units {
        match unit {
            1..0x80 => out.push(unit as u8),
            0 | 0x80..0x800 => out.extend([0xc0 | (unit >> 6) as u8, 0x80 | (unit & 63) as u8]),
            _ => out.extend([
                0xe0 | (unit >> 12) as u8,
                0x80 | (unit >> 6 & 63) as u8,
                0x80 | (unit & 63) as u8,
            ]),
        }
    }
    out
}

/// The other way. Android takes the usual four bytes for letters far outside as well.
fn units_of(bytes: &[u8]) -> Vec<u16> {
    let mut out = Vec::with_capacity(bytes.len());
    let mut rest = bytes.iter().map(|&b| u32::from(b)).peekable();
    while let Some(first) = rest.next() {
        let more = match first {
            0..0xc0 => 0,
            0xc0..0xe0 => 1,
            0xe0..0xf0 => 2,
            _ => 3,
        };
        let mut letter = if more == 0 {
            first
        } else {
            first & (0x3f >> more)
        };
        for _ in 0..more {
            let Some(next) = rest.next_if(|b| b & 0xc0 == 0x80) else {
                break;
            };
            letter = letter << 6 | next & 63;
        }
        match u16::try_from(letter) {
            Ok(unit) => out.push(unit),
            Err(_) => {
                let far = letter - 0x10000;
                out.extend([
                    0xd800 | (far >> 10 & 0x3ff) as u16,
                    0xdc00 | (far & 0x3ff) as u16,
                ]);
            }
        }
    }
    out
}

fn units(string: Handle) -> Vec<u16> {
    match ask(Ask::Units(string)).answer {
        Answer::Units(units) => units,
        _ => vec![],
    }
}

/// Memory with these things and one zero behind them, which `letters_back` takes back.
fn given<T: Copy + Default>(things: &[T]) -> *const T {
    // SAFETY: the memory has room for one more than there are, and is only used if it is there.
    unsafe {
        let size = (things.len() + 1) * size_of::<T>();
        let to = libc::malloc(size).cast::<T>();
        if !to.is_null() {
            std::ptr::copy_nonoverlapping(things.as_ptr(), to, things.len());
            to.add(things.len()).write(T::default());
        }
        to
    }
}
unsafe extern "C" fn letters_back(_: Env, _: Handle, at: *mut c_void) {
    // SAFETY: the library gives back what it got from `given`.
    unsafe { libc::free(at) };
}

unsafe extern "C" fn new_string(_: Env, at: *const u16, length: i32) -> Handle {
    let length = usize::try_from(length).unwrap_or_default();
    if at.is_null() && length > 0 {
        return 0;
    }
    let units = if length == 0 {
        vec![]
    } else {
        // SAFETY: the library says that so many letters are there.
        unsafe { std::slice::from_raw_parts(at, length) }.to_vec()
    };
    value(&ask(Ask::Text(units)))
}
extern "C" fn string_length(_: Env, string: Handle) -> i32 {
    units(string).len() as i32
}
unsafe extern "C" fn string_units(_: Env, string: Handle, copied: *mut u8) -> *const u16 {
    // SAFETY: the library gives a place for the answer, or none.
    unsafe { put(copied, 1) };
    given(&units(string))
}
unsafe extern "C" fn new_string_bytes(_: Env, at: *const c_char) -> Handle {
    if at.is_null() {
        return 0;
    }
    // SAFETY: it is a text of C.
    let bytes = unsafe { CStr::from_ptr(at) }.to_bytes();
    value(&ask(Ask::Text(units_of(bytes))))
}
extern "C" fn string_bytes_length(_: Env, string: Handle) -> i32 {
    bytes_of(&units(string)).len() as i32
}
unsafe extern "C" fn string_bytes(_: Env, string: Handle, copied: *mut u8) -> *const u8 {
    if string == 0 {
        return std::ptr::null();
    }
    // SAFETY: as above.
    unsafe { put(copied, 1) };
    given(&bytes_of(&units(string)))
}
fn string_part(string: Handle, from: i32, count: i32) -> Option<Vec<u16>> {
    let units = units(string);
    let range = usize::try_from(from).ok()..usize::try_from(from.checked_add(count)?).ok();
    let part = match (range.start, range.end) {
        (Some(start), Some(end)) => units.get(start..end),
        _ => None,
    };
    if part.is_none() {
        let why = format!("offset={from} length={count} string.length={}", units.len());
        raise("java/lang/StringIndexOutOfBoundsException", &why);
    }
    part.map(<[u16]>::to_vec)
}
unsafe extern "C" fn string_region(_: Env, string: Handle, from: i32, count: i32, out: *mut u16) {
    if let Some(part) = string_part(string, from, count) {
        // SAFETY: the library says that it has room for so many.
        unsafe { std::ptr::copy_nonoverlapping(part.as_ptr(), out, part.len()) };
    }
}
unsafe extern "C" fn string_bytes_region(
    _: Env,
    string: Handle,
    from: i32,
    count: i32,
    out: *mut u8,
) {
    if let Some(part) = string_part(string, from, count) {
        let mut bytes = bytes_of(&part);
        bytes.push(0);
        // SAFETY: as above, and for the zero at the end.
        unsafe { std::ptr::copy_nonoverlapping(bytes.as_ptr(), out, bytes.len()) };
    }
}

extern "C" fn array_length(_: Env, array: Handle) -> i32 {
    value(&ask(Ask::Length(array))) as i32
}
extern "C" fn new_objects(_: Env, length: i32, class: Handle, first: Handle) -> Handle {
    match usize::try_from(length) {
        Ok(length) => value(&ask(Ask::Objects {
            class,
            length,
            first,
        })),
        Err(_) => raise("java/lang/NegativeArraySizeException", &length.to_string()),
    }
}
extern "C" fn item(_: Env, array: Handle, i: i32) -> Handle {
    value(&ask(Ask::Item(array, i as u32 as usize)))
}
extern "C" fn set_item(_: Env, array: Handle, i: i32, item: Handle) {
    ask(Ask::SetItem(array, i as u32 as usize, item));
}

#[repr(C)]
struct Registered {
    name: *const c_char,
    shape: *const c_char,
    code: *const c_void,
}
unsafe extern "C" fn register(_: Env, class: Handle, all: *const Registered, count: i32) -> i32 {
    for i in 0..usize::try_from(count).unwrap_or_default() {
        // SAFETY: the library says that so many are there, each with two texts.
        let (name, shape, code) = unsafe {
            let one = &*all.add(i);
            (text(one.name), text(one.shape), one.code)
        };
        let code = code.expose_provenance() as u64;
        // A sign from old times, which said that a function is fast.
        let shape = shape.trim_start_matches('!').to_owned();
        let reply = ask(Ask::Register {
            class,
            name,
            shape,
            code,
        });
        if reply.thrown {
            return -1;
        }
    }
    0
}
extern "C" fn unregister(_: Env, class: Handle) -> i32 {
    ask(Ask::Unregister(class));
    0
}
extern "C" fn enter(_: Env, object: Handle) -> i32 {
    ask(Ask::Enter(object));
    0
}
extern "C" fn leave(_: Env, object: Handle) -> i32 {
    -i32::from(ask(Ask::Leave(object)).thrown)
}

extern "C" fn new_buffer(_: Env, at: *mut c_void, length: i64) -> Handle {
    if !(0..=i64::from(i32::MAX)).contains(&length) {
        return raise(
            "java/lang/IllegalArgumentException",
            &format!("negative or too large capacity: {length}"),
        );
    }
    value(&ask(Ask::Buffer {
        address: at.expose_provenance() as u64,
        length: length as u64,
    }))
}
fn buffer(buffer: Handle) -> Option<(u64, usize)> {
    match ask(Ask::BufferPlace(buffer)).answer {
        Answer::Place(at, length) => Some((at, length)),
        _ => None,
    }
}
extern "C" fn buffer_address(_: Env, object: Handle) -> *mut c_void {
    let at = buffer(object).map_or(0, |(at, _)| at);
    std::ptr::with_exposed_provenance_mut(at as usize)
}
extern "C" fn buffer_length(_: Env, object: Handle) -> i64 {
    buffer(object).map_or(-1, |(_, length)| length as i64)
}
extern "C" fn kind_of_reference(_: Env, object: Handle) -> i32 {
    (object & 7) as i32
}

unsafe extern "C" fn get_machine(_: Env, out: *mut u64) -> i32 {
    // SAFETY: the library gives a place for it.
    unsafe { put(out, machine()) };
    0
}

/// What a thread says about itself when it wants to talk to Java.
#[repr(C)]
struct Attach {
    version: i32,
    name: *const c_char,
    group: Handle,
}
extern "C" fn destroy(_: Env) -> i32 {
    -1
}
unsafe extern "C" fn attach_thread(_: Env, out: *mut u64, how: *const Attach) -> i32 {
    // SAFETY: the library gives a place for the answer, and maybe a name.
    unsafe {
        let name = how.as_ref().map(|how| text(how.name));
        let name = name.filter(|name| !name.is_empty());
        attach(&name.unwrap_or_else(|| "Thread-native".to_owned()));
        put(out, env());
    }
    0
}
extern "C" fn detach_thread(_: Env) -> i32 {
    detach();
    0
}
unsafe extern "C" fn get_env(_: Env, out: *mut u64, version: i32) -> i32 {
    let (found, code) = match (version, attached()) {
        (0x10001..=0x10006, true) => (env(), 0),
        (0x10001..=0x10006, false) => (0, -2),
        _ => (0, -3),
    };
    // SAFETY: the library gives a place for the answer.
    unsafe { put(out, found) };
    code
}

/// A pointer to a pointer to a table: this is what C calls an object.
struct Table<const N: usize> {
    start: OnceLock<u64>,
    functions: [*const (); N],
}
// SAFETY: nothing changes the functions, and the start is set once.
unsafe impl<const N: usize> Sync for Table<N> {}

impl<const N: usize> Table<N> {
    fn address(&'static self) -> u64 {
        *self.start.get_or_init(|| {
            let functions: *const *const () = self.functions.as_ptr();
            let place: &'static usize = Box::leak(Box::new(functions.expose_provenance()));
            std::ptr::from_ref(place).expose_provenance() as u64
        })
    }
}

/// What a library gets as its `JNIEnv`. It is the same for all threads.
pub fn env() -> u64 {
    ENV.address()
}

/// What it gets as its `JavaVM`.
pub fn machine() -> u64 {
    MACHINE.address()
}

static MACHINE: Table<8> = Table {
    start: OnceLock::new(),
    functions: [
        std::ptr::null(),
        std::ptr::null(),
        std::ptr::null(),
        destroy as *const (),
        attach_thread as *const (),
        detach_thread as *const (),
        get_env as *const (),
        attach_thread as *const (),
    ],
};

/// In the order of JNI, which never changes.
static ENV: Table<233> = Table {
    start: OnceLock::new(),
    functions: [
        std::ptr::null(),
        std::ptr::null(),
        std::ptr::null(),
        std::ptr::null(),
        version as *const (),
        define_class as *const (),
        find_class as *const (),
        from_reflected as *const (),
        from_reflected as *const (),
        reflected_method as *const (),
        superclass as *const (),
        assignable as *const (),
        reflected_field as *const (),
        throw as *const (),
        throw_new as *const (),
        occurred as *const (),
        describe as *const (),
        clear as *const (),
        fatal as *const (),
        push as *const (),
        pop as *const (),
        keep as *const (),
        forget as *const (),
        forget as *const (),
        same as *const (),
        again as *const (),
        room as *const (),
        alloc as *const (),
        new as *const (),
        new_list as *const (),
        new_words as *const (),
        class_of as *const (),
        instance as *const (),
        method as *const (),
        object::call as *const (),
        object::call_list as *const (),
        object::call_words as *const (),
        boolean::call as *const (),
        boolean::call_list as *const (),
        boolean::call_words as *const (),
        byte::call as *const (),
        byte::call_list as *const (),
        byte::call_words as *const (),
        character::call as *const (),
        character::call_list as *const (),
        character::call_words as *const (),
        short::call as *const (),
        short::call_list as *const (),
        short::call_words as *const (),
        int::call as *const (),
        int::call_list as *const (),
        int::call_words as *const (),
        long::call as *const (),
        long::call_list as *const (),
        long::call_words as *const (),
        float::call as *const (),
        float::call_list as *const (),
        float::call_words as *const (),
        double::call as *const (),
        double::call_list as *const (),
        double::call_words as *const (),
        void::call as *const (),
        void::call_list as *const (),
        void::call_words as *const (),
        object::exact as *const (),
        object::exact_list as *const (),
        object::exact_words as *const (),
        boolean::exact as *const (),
        boolean::exact_list as *const (),
        boolean::exact_words as *const (),
        byte::exact as *const (),
        byte::exact_list as *const (),
        byte::exact_words as *const (),
        character::exact as *const (),
        character::exact_list as *const (),
        character::exact_words as *const (),
        short::exact as *const (),
        short::exact_list as *const (),
        short::exact_words as *const (),
        int::exact as *const (),
        int::exact_list as *const (),
        int::exact_words as *const (),
        long::exact as *const (),
        long::exact_list as *const (),
        long::exact_words as *const (),
        float::exact as *const (),
        float::exact_list as *const (),
        float::exact_words as *const (),
        double::exact as *const (),
        double::exact_list as *const (),
        double::exact_words as *const (),
        void::exact as *const (),
        void::exact_list as *const (),
        void::exact_words as *const (),
        field as *const (),
        get::<u64> as *const (),
        get::<u8> as *const (),
        get::<i8> as *const (),
        get::<u16> as *const (),
        get::<i16> as *const (),
        get::<i32> as *const (),
        get::<i64> as *const (),
        get::<f32> as *const (),
        get::<f64> as *const (),
        set::<u64> as *const (),
        set::<u8> as *const (),
        set::<i8> as *const (),
        set::<u16> as *const (),
        set::<i16> as *const (),
        set::<i32> as *const (),
        set::<i64> as *const (),
        set::<f32> as *const (),
        set::<f64> as *const (),
        fixed_method as *const (),
        object::fixed as *const (),
        object::fixed_list as *const (),
        object::fixed_words as *const (),
        boolean::fixed as *const (),
        boolean::fixed_list as *const (),
        boolean::fixed_words as *const (),
        byte::fixed as *const (),
        byte::fixed_list as *const (),
        byte::fixed_words as *const (),
        character::fixed as *const (),
        character::fixed_list as *const (),
        character::fixed_words as *const (),
        short::fixed as *const (),
        short::fixed_list as *const (),
        short::fixed_words as *const (),
        int::fixed as *const (),
        int::fixed_list as *const (),
        int::fixed_words as *const (),
        long::fixed as *const (),
        long::fixed_list as *const (),
        long::fixed_words as *const (),
        float::fixed as *const (),
        float::fixed_list as *const (),
        float::fixed_words as *const (),
        double::fixed as *const (),
        double::fixed_list as *const (),
        double::fixed_words as *const (),
        void::fixed as *const (),
        void::fixed_list as *const (),
        void::fixed_words as *const (),
        fixed_field as *const (),
        get::<u64> as *const (),
        get::<u8> as *const (),
        get::<i8> as *const (),
        get::<u16> as *const (),
        get::<i16> as *const (),
        get::<i32> as *const (),
        get::<i64> as *const (),
        get::<f32> as *const (),
        get::<f64> as *const (),
        set::<u64> as *const (),
        set::<u8> as *const (),
        set::<i8> as *const (),
        set::<u16> as *const (),
        set::<i16> as *const (),
        set::<i32> as *const (),
        set::<i64> as *const (),
        set::<f32> as *const (),
        set::<f64> as *const (),
        new_string as *const (),
        string_length as *const (),
        string_units as *const (),
        letters_back as *const (),
        new_string_bytes as *const (),
        string_bytes_length as *const (),
        string_bytes as *const (),
        letters_back as *const (),
        array_length as *const (),
        new_objects as *const (),
        item as *const (),
        set_item as *const (),
        new_array::<u8> as *const (),
        new_array::<i8> as *const (),
        new_array::<u16> as *const (),
        new_array::<i16> as *const (),
        new_array::<i32> as *const (),
        new_array::<i64> as *const (),
        new_array::<f32> as *const (),
        new_array::<f64> as *const (),
        elements as *const (),
        elements as *const (),
        elements as *const (),
        elements as *const (),
        elements as *const (),
        elements as *const (),
        elements as *const (),
        elements as *const (),
        release as *const (),
        release as *const (),
        release as *const (),
        release as *const (),
        release as *const (),
        release as *const (),
        release as *const (),
        release as *const (),
        region::<u8> as *const (),
        region::<i8> as *const (),
        region::<u16> as *const (),
        region::<i16> as *const (),
        region::<i32> as *const (),
        region::<i64> as *const (),
        region::<f32> as *const (),
        region::<f64> as *const (),
        set_region::<u8> as *const (),
        set_region::<i8> as *const (),
        set_region::<u16> as *const (),
        set_region::<i16> as *const (),
        set_region::<i32> as *const (),
        set_region::<i64> as *const (),
        set_region::<f32> as *const (),
        set_region::<f64> as *const (),
        register as *const (),
        unregister as *const (),
        enter as *const (),
        leave as *const (),
        get_machine as *const (),
        string_region as *const (),
        string_bytes_region as *const (),
        elements as *const (),
        release as *const (),
        string_units as *const (),
        letters_back as *const (),
        keep_weak as *const (),
        forget as *const (),
        check as *const (),
        new_buffer as *const (),
        buffer_address as *const (),
        buffer_length as *const (),
        kind_of_reference as *const (),
    ],
};

#[test]
fn texts_are_written_as_java_does() {
    let units: Vec<u16> = "aß€😀\0z".encode_utf16().collect();
    let bytes = bytes_of(&units);
    assert_eq!(
        bytes,
        b"a\xc3\x9f\xe2\x82\xac\xed\xa0\xbd\xed\xb8\x80\xc0\x80z"
    );
    assert_eq!(units_of(&bytes), units);
    assert_eq!(
        units_of("😀".as_bytes()),
        "😀".encode_utf16().collect::<Vec<_>>()
    );
    assert_eq!(units_of(b"\xe2"), [2]);
}
