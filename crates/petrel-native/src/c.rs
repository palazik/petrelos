// SPDX-License-Identifier: GPL-3.0-or-later
//! What Android's C library has and the one of this program has not, or not in the same way. Apps that
//! print something are heard in the log, and where Android would end a process, the app ends with a
//! reason.

use std::cell::RefCell;
use std::ffi::{c_char, c_int, c_long, c_void};
use std::sync::atomic::{AtomicI32, AtomicU64, Ordering};
use std::sync::{Mutex, OnceLock};

use libc::{pthread_cond_t, pthread_mutex_t, pthread_rwlock_t, size_t, timespec};
use petrel_dex::{Answer, Ask};

use crate::call::{List, any};
use crate::files;
use crate::jni::text;
use crate::talk::{ask, attached, give_up, lock, say, value};

type File = c_void;
type Text = *const c_char;

/// What C has but the `libc` crate does not, or only for some systems.
mod there {
    use super::*;
    /// What a file of C does when it is read or written.
    #[repr(C)]
    pub struct Cookie {
        pub read: Option<unsafe extern "C" fn(*mut c_void, *mut c_char, size_t) -> isize>,
        pub write: Option<unsafe extern "C" fn(*mut c_void, Text, size_t) -> isize>,
        pub seek: Option<unsafe extern "C" fn(*mut c_void, *mut i64, c_int) -> c_int>,
        pub close: Option<unsafe extern "C" fn(*mut c_void) -> c_int>,
    }
    unsafe extern "C" {
        pub fn fopencookie(cookie: *mut c_void, mode: Text, how: Cookie) -> *mut File;
        pub fn vsnprintf(to: *mut c_char, size: size_t, format: Text, list: *mut List) -> c_int;
        pub fn vsprintf(to: *mut c_char, format: Text, list: *mut List) -> c_int;
        pub fn vfprintf(file: *mut File, format: Text, list: *mut List) -> c_int;
        pub fn strlcpy(to: *mut c_char, from: Text, size: size_t) -> size_t;
        pub fn strlcat(to: *mut c_char, from: Text, size: size_t) -> size_t;
        pub fn memrchr(at: *const c_void, what: c_int, size: size_t) -> *mut c_void;
        pub fn mempcpy(to: *mut c_void, from: *const c_void, size: size_t) -> *mut c_void;
        pub fn stpcpy(to: *mut c_char, from: Text) -> *mut c_char;
        pub fn stpncpy(to: *mut c_char, from: Text, size: size_t) -> *mut c_char;
        pub fn _setjmp(to: *mut c_void) -> c_int;
        pub fn _longjmp(to: *mut c_void, value: c_int) -> !;
        pub fn pthread_mutex_timedlock(m: *mut pthread_mutex_t, t: *const timespec) -> c_int;
        pub fn pthread_rwlock_timedrdlock(m: *mut pthread_rwlock_t, t: *const timespec) -> c_int;
        pub fn pthread_rwlock_timedwrlock(m: *mut pthread_rwlock_t, t: *const timespec) -> c_int;
        pub static environ: *const Text;
        pub static mut optarg: Text;
        pub static mut optind: c_int;
        pub static mut opterr: c_int;
        pub static mut optopt: c_int;
        pub static timezone: c_long;
        pub static daylight: c_int;
        pub static tzname: [Text; 2];
        pub static in6addr_any: [u8; 16];
        pub static in6addr_loopback: [u8; 16];
        pub static mut signgam: c_int;
    }
}

pub use there::{Cookie, fopencookie};

pub fn fail(error: c_int) -> c_int {
    // SAFETY: this is the calling thread's own place for errors.
    unsafe { *libc::__errno_location() = error };
    -1
}

// ---- What is printed ----

/// What C does with a format, as a text.
///
/// # Safety
/// The list has to have what the format asks for.
unsafe fn formatted(format: Text, list: *mut List) -> String {
    // SAFETY: as above. Each call gets a list of its own, as it uses it up.
    unsafe {
        let mut first = (*list).clone();
        let size = there::vsnprintf(std::ptr::null_mut(), 0, format, &raw mut first);
        let mut out = vec![0_u8; usize::try_from(size).unwrap_or_default() + 1];
        let mut second = (*list).clone();
        there::vsnprintf(out.as_mut_ptr().cast(), out.len(), format, &raw mut second);
        out.pop();
        String::from_utf8_lossy(&out).into_owned()
    }
}

unsafe extern "C" fn log_write(level: c_int, tag: Text, what: Text) -> c_int {
    // SAFETY: both are texts of C, or nothing.
    let (tag, what) = unsafe { (text(tag), text(what)) };
    say(level.clamp(0, 7) as u8, &tag, &what);
    1
}
unsafe extern "C" fn log_list(level: c_int, tag: Text, format: Text, list: *mut List) -> c_int {
    // SAFETY: this is what the library promises.
    let (tag, what) = unsafe { (text(tag), formatted(format, list)) };
    say(level.clamp(0, 7) as u8, &tag, &what);
    1
}
any!(log_print, 3, log_list);
unsafe extern "C" fn log_buffer_write(_: c_int, level: c_int, tag: Text, what: Text) -> c_int {
    // SAFETY: as above.
    unsafe { log_write(level, tag, what) }
}
unsafe extern "C" fn log_buffer_list(
    _: c_int,
    level: c_int,
    tag: Text,
    format: Text,
    list: *mut List,
) -> c_int {
    // SAFETY: as above.
    unsafe { log_list(level, tag, format, list) }
}
any!(log_buffer_print, 4, log_buffer_list);
unsafe extern "C" fn log_assert_list(condition: Text, tag: Text, format: Text, list: *mut List) {
    // SAFETY: as above.
    let (condition, tag) = unsafe { (text(condition), text(tag)) };
    let why = if format.is_null() {
        format!("Assertion failed: {condition}")
    } else {
        // SAFETY: as above.
        unsafe { formatted(format, list) }
    };
    say(7, &tag, &why);
    give_up(&why)
}
any!(log_assert, 3, log_assert_list);
extern "C" fn loggable(level: c_int, _: Text, default: c_int) -> c_int {
    i32::from(level >= default.min(4))
}
extern "C" fn loggable_sized(level: c_int, _: Text, _: size_t, default: c_int) -> c_int {
    i32::from(level >= default.min(4))
}
static LEAST: AtomicI32 = AtomicI32::new(-1);
extern "C" fn log_least() -> c_int {
    LEAST.load(Ordering::Relaxed)
}
extern "C" fn log_set_least(level: c_int) -> c_int {
    LEAST.swap(level, Ordering::Relaxed)
}
#[repr(C)]
struct LogMessage {
    size: size_t,
    buffer: i32,
    level: i32,
    tag: Text,
    file: Text,
    line: u32,
    what: Text,
}
unsafe extern "C" fn log_message(message: *const LogMessage) {
    // SAFETY: as above.
    unsafe { log_write((*message).level, (*message).tag, (*message).what) };
}

/// A file of C that writes to the log.
fn printer(number: usize) -> *mut File {
    unsafe extern "C" fn write(number: *mut c_void, at: Text, size: size_t) -> isize {
        // SAFETY: C gives what it has collected.
        let bytes = unsafe { std::slice::from_raw_parts(at.cast::<u8>(), size) };
        heard(number.addr() as c_int, bytes);
        size as isize
    }
    unsafe extern "C" fn read(_: *mut c_void, _: *mut c_char, _: size_t) -> isize {
        0
    }
    static FILES: OnceLock<[usize; 3]> = OnceLock::new();
    let files = FILES.get_or_init(|| {
        [0, 1, 2].map(|i| {
            let how = there::Cookie {
                read: Some(read),
                write: Some(write),
                seek: None,
                close: None,
            };
            // SAFETY: the number is not used as a pointer, and the file is never closed.
            unsafe {
                let file =
                    there::fopencookie(std::ptr::without_provenance_mut(i), c"r+".as_ptr(), how);
                libc::setvbuf(file.cast(), std::ptr::null_mut(), libc::_IOLBF, 1024);
                file.expose_provenance()
            }
        })
    });
    std::ptr::with_exposed_provenance_mut(files[number])
}

/// Which of the first three files this is, if it is one.
pub fn printer_number(file: *mut File) -> Option<c_int> {
    let file = self::file(file);
    (0..3).find(|&i| printer(i) == file).map(|i| i as c_int)
}

pub fn heard(number: c_int, bytes: &[u8]) {
    let (level, tag) = if number == 2 {
        (5, "stderr")
    } else {
        (4, "stdout")
    };
    for line in String::from_utf8_lossy(bytes).lines() {
        say(level, tag, line);
    }
}

/// Old libraries know their first three files by a place in a table.
const OLD_SIZE: usize = 152;
static OLD: [u64; 3 * OLD_SIZE / 8] = [0; 3 * OLD_SIZE / 8];
fn file(file: *mut File) -> *mut File {
    let from = file.addr().wrapping_sub(OLD.as_ptr().addr());
    if from < 3 * OLD_SIZE {
        printer(from / OLD_SIZE)
    } else {
        file
    }
}
unsafe extern "C" fn print_list(format: Text, list: *mut List) -> c_int {
    // SAFETY: this and all below is what the library promises.
    unsafe { there::vfprintf(printer(1), format, list) }
}
any!(print, 1, print_list);
unsafe extern "C" fn file_print_list(to: *mut File, format: Text, list: *mut List) -> c_int {
    // SAFETY: as above.
    unsafe { there::vfprintf(file(to), format, list) }
}
any!(file_print, 2, file_print_list);
unsafe extern "C" fn puts(what: Text) -> c_int {
    // SAFETY: as above.
    unsafe { libc::fputs(what, printer(1).cast()) + libc::fputc(10, printer(1).cast()) }
}
unsafe extern "C" fn put_letter(what: c_int) -> c_int {
    // SAFETY: as above.
    unsafe { libc::fputc(what, printer(1).cast()) }
}
unsafe extern "C" fn perror(what: Text) {
    // SAFETY: as above.
    unsafe {
        let why = text(libc::strerror(*libc::__errno_location()));
        heard(2, format!("{}: {why}", text(what)).as_bytes());
    }
}
unsafe extern "C" fn fputs(what: Text, to: *mut File) -> c_int {
    // SAFETY: as above.
    unsafe { libc::fputs(what, file(to).cast()) }
}
unsafe extern "C" fn fputc(what: c_int, to: *mut File) -> c_int {
    // SAFETY: as above.
    unsafe { libc::fputc(what, file(to).cast()) }
}
unsafe extern "C" fn fwrite(
    at: *const c_void,
    size: size_t,
    count: size_t,
    to: *mut File,
) -> size_t {
    // SAFETY: as above.
    unsafe { libc::fwrite(at, size, count, file(to).cast()) }
}
unsafe extern "C" fn fflush(to: *mut File) -> c_int {
    // SAFETY: as above. Nothing means all files.
    unsafe { libc::fflush(if to.is_null() { to } else { file(to) }.cast()) }
}
unsafe extern "C" fn setvbuf(to: *mut File, at: *mut c_char, how: c_int, size: size_t) -> c_int {
    // SAFETY: as above.
    unsafe { libc::setvbuf(file(to).cast(), at, how, size) }
}
unsafe extern "C" fn setbuf(to: *mut File, at: *mut c_char) {
    // SAFETY: as above.
    unsafe { libc::setbuf(file(to).cast(), at) };
}
// ---- Ends ----

static LAST: Mutex<String> = Mutex::new(String::new());
unsafe extern "C" fn set_last(why: Text) {
    // SAFETY: as above.
    *lock(&LAST) = unsafe { text(why) };
}
extern "C" fn abort() -> ! {
    let why = std::mem::take(&mut *lock(&LAST));
    give_up(if why.is_empty() {
        "a native library called abort()"
    } else {
        &why
    })
}
extern "C" fn exit(_: c_int) -> ! {
    if attached() {
        ask(Ask::Ours("exit", vec![]));
    }
    give_up("a native library ended the app")
}
unsafe extern "C" fn assertion(file: Text, line: c_int, what: Text) -> ! {
    // SAFETY: as above.
    let (file, what) = unsafe { (text(file), text(what)) };
    give_up(&format!("{file}:{line}: assertion \"{what}\" failed"))
}
unsafe extern "C" fn assertion_in(file: Text, line: c_int, function: Text, what: Text) -> ! {
    // SAFETY: as above.
    let (file, function, what) = unsafe { (text(file), text(function), text(what)) };
    give_up(&format!(
        "{file}:{line}: {function}: assertion \"{what}\" failed"
    ))
}
extern "C" fn smashed() -> ! {
    give_up("stack corruption detected")
}
/// The process of an app is over at once, so nothing is done before.
extern "C" fn at_exit(_: *const c_void, _: *mut c_void, _: *mut c_void) -> c_int {
    0
}
extern "C" fn finalize(_: *mut c_void) {}

type Destroy = unsafe extern "C" fn(*mut c_void);
struct Ends(Vec<(Destroy, *mut c_void)>);
impl Drop for Ends {
    fn drop(&mut self) {
        while let Some((destroy, what)) = self.0.pop() {
            // SAFETY: the library asked for this when the thread ends, which is now.
            unsafe { destroy(what) };
        }
    }
}
thread_local! {
    static ENDS: RefCell<Ends> = const { RefCell::new(Ends(Vec::new())) };
}
extern "C" fn at_thread_exit(destroy: Destroy, what: *mut c_void, _: *mut c_void) -> c_int {
    ENDS.with_borrow_mut(|ends| ends.0.push((destroy, what)));
    0
}
extern "C" fn nothing() -> c_int {
    0
}

// ---- Checked forms of common functions ----

fn fits(name: &str, wanted: usize, there: usize) {
    if wanted > there {
        give_up(&format!(
            "FORTIFY: {name}: prevented {wanted}-byte write into {there}-byte buffer"
        ));
    }
}
macro_rules! checked {
    ($($name:ident($($arg:ident: $type:ty),*; $more:ident) -> $out:ty = $call:expr, $wanted:expr;)*) => {$(
        unsafe extern "C" fn $name($($arg: $type),*, $more: size_t) -> $out {
            // SAFETY: the library promises what the plain function asks for.
            unsafe {
                fits(stringify!($name), $wanted, $more);
                $call
            }
        }
    )*};
}
checked! {
    memcpy_chk(to: *mut c_void, from: *const c_void, n: size_t; most) -> *mut c_void = libc::memcpy(to, from, n), n;
    memmove_chk(to: *mut c_void, from: *const c_void, n: size_t; most) -> *mut c_void = libc::memmove(to, from, n), n;
    mempcpy_chk(to: *mut c_void, from: *const c_void, n: size_t; most) -> *mut c_void = there::mempcpy(to, from, n), n;
    memset_chk(to: *mut c_void, what: c_int, n: size_t; most) -> *mut c_void = libc::memset(to, what, n), n;
    memchr_chk(at: *const c_void, what: c_int, n: size_t; most) -> *mut c_void = libc::memchr(at, what, n), n;
    memrchr_chk(at: *const c_void, what: c_int, n: size_t; most) -> *mut c_void = there::memrchr(at, what, n), n;
    strcpy_chk(to: *mut c_char, from: Text; most) -> *mut c_char = libc::strcpy(to, from), libc::strlen(from) + 1;
    stpcpy_chk(to: *mut c_char, from: Text; most) -> *mut c_char = there::stpcpy(to, from), libc::strlen(from) + 1;
    strcat_chk(to: *mut c_char, from: Text; most) -> *mut c_char = libc::strcat(to, from), libc::strlen(to) + libc::strlen(from) + 1;
    strncat_chk(to: *mut c_char, from: Text, n: size_t; most) -> *mut c_char = libc::strncat(to, from, n), libc::strlen(to) + libc::strnlen(from, n) + 1;
    strncpy_chk(to: *mut c_char, from: Text, n: size_t; most) -> *mut c_char = libc::strncpy(to, from, n), n;
    stpncpy_chk(to: *mut c_char, from: Text, n: size_t; most) -> *mut c_char = there::stpncpy(to, from, n), n;
    strlcpy_chk(to: *mut c_char, from: Text, n: size_t; most) -> size_t = there::strlcpy(to, from, n), n;
    strlcat_chk(to: *mut c_char, from: Text, n: size_t; most) -> size_t = there::strlcat(to, from, n), n;
    strlen_chk(at: Text; most) -> size_t = libc::strlen(at), 0;
    strchr_chk(at: Text, what: c_int; _most) -> *mut c_char = libc::strchr(at, what), 0;
    strrchr_chk(at: Text, what: c_int; _most) -> *mut c_char = libc::strrchr(at, what), 0;
    read_chk(number: c_int, to: *mut c_void, n: size_t; most) -> isize = files::read(number, to, n), n;
    write_chk(number: c_int, from: *const c_void, n: size_t; most) -> isize = files::write(number, from, n), n;
}
unsafe extern "C" fn strncpy_chk2(
    to: *mut c_char,
    from: Text,
    n: size_t,
    most: size_t,
    _: size_t,
) -> *mut c_char {
    // SAFETY: as above.
    unsafe { strncpy_chk(to, from, n, most) }
}
unsafe extern "C" fn vsnprintf_chk(
    to: *mut c_char,
    n: size_t,
    _: c_int,
    most: size_t,
    format: Text,
    list: *mut List,
) -> c_int {
    fits("vsnprintf", n, most);
    // SAFETY: as above.
    unsafe { there::vsnprintf(to, n, format, list) }
}
unsafe extern "C" fn vsprintf_chk(
    to: *mut c_char,
    _: c_int,
    most: size_t,
    format: Text,
    list: *mut List,
) -> c_int {
    if most == usize::MAX {
        // SAFETY: as above.
        return unsafe { there::vsprintf(to, format, list) };
    }
    // SAFETY: as above.
    let size = unsafe { there::vsnprintf(to, most, format, list) };
    fits(
        "vsprintf",
        usize::try_from(size).unwrap_or_default() + 1,
        most,
    );
    size
}
any!(snprintf_chk, 5, vsnprintf_chk);
any!(sprintf_chk, 4, vsprintf_chk);
unsafe extern "C" fn fgets_chk(
    to: *mut c_char,
    n: c_int,
    from: *mut File,
    most: size_t,
) -> *mut c_char {
    fits("fgets", usize::try_from(n).unwrap_or_default(), most);
    // SAFETY: as above.
    unsafe { libc::fgets(to, n, from.cast()) }
}
unsafe extern "C" fn fread_chk(
    to: *mut c_void,
    size: size_t,
    n: size_t,
    from: *mut File,
    most: size_t,
) -> size_t {
    fits("fread", size.saturating_mul(n), most);
    // SAFETY: as above.
    unsafe { libc::fread(to, size, n, from.cast()) }
}
unsafe extern "C" fn fwrite_chk(
    from: *const c_void,
    size: size_t,
    n: size_t,
    to: *mut File,
    most: size_t,
) -> size_t {
    fits("fwrite", size.saturating_mul(n), most);
    // SAFETY: as above.
    unsafe { fwrite(from, size, n, to) }
}
unsafe fn bit<'a>(number: c_int, set: *mut c_void, size: size_t) -> (&'a mut u64, u64) {
    let number = usize::try_from(number).unwrap_or(usize::MAX);
    fits("FD_SET", number.min(1 << 20) / 8 + 1, size.min(128));
    // SAFETY: the set has 1024 bits, and this one is among them.
    (
        unsafe { &mut *set.cast::<u64>().add(number / 64) },
        1 << (number % 64),
    )
}
unsafe extern "C" fn fd_set(number: c_int, set: *mut c_void, size: size_t) {
    // SAFETY: as above.
    let (word, bit) = unsafe { bit(number, set, size) };
    *word |= bit;
}
unsafe extern "C" fn fd_clear(number: c_int, set: *mut c_void, size: size_t) {
    // SAFETY: as above.
    let (word, bit) = unsafe { bit(number, set, size) };
    *word &= !bit;
}
unsafe extern "C" fn fd_has(number: c_int, set: *mut c_void, size: size_t) -> c_int {
    // SAFETY: as above.
    let (word, bit) = unsafe { bit(number, set, size) };
    i32::from(*word & bit != 0)
}

// ---- Locks ----

/// Locks that are made without a function say their kind in Android's way.
///
/// # Safety
/// It has to be a lock.
unsafe fn known(lock: *mut pthread_mutex_t) -> *mut pthread_mutex_t {
    let kinds = [(0x4000, 1), (0x8000, 2)];
    // SAFETY: a lock is larger than five numbers, and the first one is only changed together.
    unsafe {
        let words = lock.cast::<AtomicI32>();
        let first = (*words).load(Ordering::Relaxed);
        if let Some((_, kind)) = kinds.iter().find(|(old, _)| *old == first) {
            if cfg!(target_env = "musl") {
                let _ =
                    (*words).compare_exchange(first, *kind, Ordering::AcqRel, Ordering::Relaxed);
            } else {
                (*words.add(4)).store(*kind, Ordering::Release);
                let _ = (*words).compare_exchange(first, 0, Ordering::AcqRel, Ordering::Relaxed);
            }
        }
    }
    lock
}
macro_rules! locks {
    ($($name:ident = $there:path;)*) => {$(
        unsafe extern "C" fn $name(lock: *mut pthread_mutex_t) -> c_int {
            // SAFETY: this and all below is what the library promises.
            unsafe { $there(known(lock)) }
        }
    )*};
}
locks! {
    mutex_lock = libc::pthread_mutex_lock;
    mutex_try = libc::pthread_mutex_trylock;
    mutex_unlock = libc::pthread_mutex_unlock;
}
unsafe extern "C" fn mutex_timed(lock: *mut pthread_mutex_t, end: *const timespec) -> c_int {
    // SAFETY: as above.
    unsafe { there::pthread_mutex_timedlock(known(lock), end) }
}
unsafe extern "C" fn wait(news: *mut pthread_cond_t, lock: *mut pthread_mutex_t) -> c_int {
    // SAFETY: as above.
    unsafe { libc::pthread_cond_wait(news, known(lock)) }
}
unsafe extern "C" fn wait_timed(
    news: *mut pthread_cond_t,
    lock: *mut pthread_mutex_t,
    end: *const timespec,
) -> c_int {
    // SAFETY: as above.
    unsafe { libc::pthread_cond_timedwait(news, known(lock), end) }
}

fn nanos(time: timespec) -> i128 {
    i128::from(time.tv_sec) * 1_000_000_000 + i128::from(time.tv_nsec)
}
fn now(clock: c_int) -> i128 {
    let mut out = timespec {
        tv_sec: 0,
        tv_nsec: 0,
    };
    // SAFETY: there is room for the time.
    unsafe { libc::clock_gettime(clock, &raw mut out) };
    nanos(out)
}
/// A time of one clock, as the one that locks use has it.
unsafe fn translated(clock: c_int, end: *const timespec) -> timespec {
    // SAFETY: the library gives a time.
    let left = nanos(unsafe { *end }) - now(clock);
    let end = (now(libc::CLOCK_REALTIME) + left).max(0);
    timespec {
        tv_sec: (end / 1_000_000_000) as _,
        tv_nsec: (end % 1_000_000_000) as _,
    }
}
macro_rules! other_clocks {
    ($($clock:ident $steady:ident ($($arg:ident: $type:ty),*) = $there:path;)*) => {$(
        unsafe extern "C" fn $clock($($arg: $type,)* clock: c_int, end: *const timespec) -> c_int {
            // SAFETY: as above.
            unsafe { $there($($arg,)* &translated(clock, end)) }
        }
        unsafe extern "C" fn $steady($($arg: $type,)* end: *const timespec) -> c_int {
            // SAFETY: as above.
            unsafe { $there($($arg,)* &translated(libc::CLOCK_MONOTONIC, end)) }
        }
    )*};
}
other_clocks! {
    wait_clock wait_steady(news: *mut pthread_cond_t, lock: *mut pthread_mutex_t) = wait_timed;
    mutex_clock mutex_steady(lock: *mut pthread_mutex_t) = mutex_timed;
    read_clock read_steady(lock: *mut pthread_rwlock_t) = there::pthread_rwlock_timedrdlock;
    change_clock change_steady(lock: *mut pthread_rwlock_t) = there::pthread_rwlock_timedwrlock;
    semaphore_clock semaphore_steady(at: *const AtomicI32) = semaphore_timed;
}

/// Android's semaphores are smaller than those of other systems: these are one number.
unsafe extern "C" fn semaphore_init(at: *const AtomicI32, _: c_int, value: u32) -> c_int {
    // SAFETY: as above.
    unsafe { (*at).store(value as i32, Ordering::Release) };
    0
}
unsafe extern "C" fn semaphore_value(at: *const AtomicI32, out: *mut c_int) -> c_int {
    // SAFETY: as above.
    unsafe { *out = (*at).load(Ordering::Acquire) };
    0
}
unsafe extern "C" fn semaphore_try(at: *const AtomicI32) -> c_int {
    // SAFETY: as above.
    let less = unsafe {
        (*at).fetch_update(Ordering::AcqRel, Ordering::Acquire, |v| {
            (v > 0).then(|| v - 1)
        })
    };
    less.map_or_else(|_| fail(libc::EAGAIN), |_| 0)
}
unsafe extern "C" fn semaphore_post(at: *const AtomicI32) -> c_int {
    // SAFETY: as above. The kernel only looks at the address.
    unsafe {
        (*at).fetch_add(1, Ordering::AcqRel);
        libc::syscall(
            libc::SYS_futex,
            at,
            libc::FUTEX_WAKE | libc::FUTEX_PRIVATE_FLAG,
            1,
        );
    }
    0
}
unsafe fn semaphore_until(at: *const AtomicI32, end: Option<i128>) -> c_int {
    loop {
        // SAFETY: as above, and the time lives until the call is over.
        unsafe {
            if semaphore_try(at) == 0 {
                return 0;
            }
            let left = end.map(|end| end - now(libc::CLOCK_REALTIME));
            if left.is_some_and(|left| left <= 0) {
                return fail(libc::ETIMEDOUT);
            }
            let left = left.map(|left| timespec {
                tv_sec: (left / 1_000_000_000) as _,
                tv_nsec: (left % 1_000_000_000) as _,
            });
            let time = left.as_ref().map_or(std::ptr::null(), std::ptr::from_ref);
            libc::syscall(
                libc::SYS_futex,
                at,
                libc::FUTEX_WAIT | libc::FUTEX_PRIVATE_FLAG,
                0,
                time,
            );
        }
    }
}
unsafe extern "C" fn semaphore_wait(at: *const AtomicI32) -> c_int {
    // SAFETY: as above.
    unsafe { semaphore_until(at, None) }
}
unsafe extern "C" fn semaphore_timed(at: *const AtomicI32, end: *const timespec) -> c_int {
    // SAFETY: as above.
    unsafe { semaphore_until(at, Some(nanos(*end))) }
}

// ---- Threads ----

/// What Android gives a thread that does not say how much it needs. Other C libraries give less.
const STACK: size_t = 1 << 20;
unsafe extern "C" fn attributes(out: *mut libc::pthread_attr_t) -> c_int {
    // SAFETY: as above.
    unsafe {
        let done = libc::pthread_attr_init(out);
        libc::pthread_attr_setstacksize(out, STACK);
        done
    }
}
unsafe extern "C" fn create(
    out: *mut libc::pthread_t,
    how: *const libc::pthread_attr_t,
    main: extern "C" fn(*mut c_void) -> *mut c_void,
    with: *mut c_void,
) -> c_int {
    // SAFETY: as above.
    unsafe {
        if !how.is_null() {
            return libc::pthread_create(out, how, main, with);
        }
        let mut own = std::mem::zeroed();
        attributes(&raw mut own);
        let done = libc::pthread_create(out, &raw const own, main, with);
        libc::pthread_attr_destroy(&raw mut own);
        done
    }
}
extern "C" fn thread_number() -> c_int {
    // SAFETY: this only asks.
    unsafe { libc::syscall(libc::SYS_gettid) as c_int }
}
#[repr(C)]
struct Cleanup {
    before: *mut Cleanup,
    clean: Option<Destroy>,
    what: *mut c_void,
}
unsafe extern "C" fn cleanup_push(at: *mut Cleanup, clean: Option<Destroy>, what: *mut c_void) {
    // SAFETY: the library gives a place on its stack.
    unsafe {
        at.write(Cleanup {
            before: std::ptr::null_mut(),
            clean,
            what,
        });
    }
}
unsafe extern "C" fn cleanup_pop(at: *mut Cleanup, now: c_int) {
    // SAFETY: it is the place from above.
    unsafe {
        if let (true, Some(clean)) = (now != 0, (*at).clean) {
            clean((*at).what);
        }
    }
}

// ---- Jumps and signals ----

unsafe extern "C" fn jump(to: *mut c_void, value: c_int) -> ! {
    // SAFETY: as above.
    unsafe { there::_longjmp(to, value) }
}

/// Sets of signals have 64 bits on Android, and more elsewhere.
fn wide(set: u64) -> libc::sigset_t {
    // SAFETY: a set of signals is made of numbers, for which zero is right.
    unsafe {
        let mut out: libc::sigset_t = std::mem::zeroed();
        (&raw mut out).cast::<u64>().write(set);
        out
    }
}
fn narrow(set: &libc::sigset_t) -> u64 {
    // SAFETY: a set is at least as large as this.
    unsafe { std::ptr::from_ref(set).cast::<u64>().read() }
}
unsafe extern "C" fn set_empty(set: *mut u64) -> c_int {
    // SAFETY: as above.
    unsafe { *set = 0 };
    0
}
unsafe extern "C" fn set_fill(set: *mut u64) -> c_int {
    // SAFETY: as above.
    unsafe { *set = u64::MAX };
    0
}
unsafe extern "C" fn set_add(set: *mut u64, signal: c_int) -> c_int {
    if !(1..=64).contains(&signal) {
        return fail(libc::EINVAL);
    }
    // SAFETY: as above.
    unsafe { *set |= 1 << (signal - 1) };
    0
}
unsafe extern "C" fn set_remove(set: *mut u64, signal: c_int) -> c_int {
    if !(1..=64).contains(&signal) {
        return fail(libc::EINVAL);
    }
    // SAFETY: as above.
    unsafe { *set &= !(1 << (signal - 1)) };
    0
}
unsafe extern "C" fn set_has(set: *const u64, signal: c_int) -> c_int {
    if !(1..=64).contains(&signal) {
        return fail(libc::EINVAL);
    }
    // SAFETY: as above.
    unsafe { (*set >> (signal - 1) & 1) as c_int }
}
unsafe fn mask(how: c_int, set: *const u64, old: *mut u64) -> c_int {
    // SAFETY: as above.
    unsafe {
        let new = set.as_ref().map(|&set| wide(set));
        let mut before = wide(0);
        let new = new.as_ref().map_or(std::ptr::null(), std::ptr::from_ref);
        let error = libc::pthread_sigmask(how, new, &raw mut before);
        if let Some(old) = old.as_mut() {
            *old = narrow(&before);
        }
        error
    }
}
unsafe extern "C" fn mask_thread(how: c_int, set: *const u64, old: *mut u64) -> c_int {
    // SAFETY: as above.
    unsafe { mask(how, set, old) }
}
unsafe extern "C" fn mask_process(how: c_int, set: *const u64, old: *mut u64) -> c_int {
    // SAFETY: as above.
    match unsafe { mask(how, set, old) } {
        0 => 0,
        error => fail(error),
    }
}
#[repr(C)]
struct Action {
    flags: c_int,
    handler: usize,
    mask: u64,
    restorer: usize,
}
unsafe extern "C" fn action(signal: c_int, new: *const Action, old: *mut Action) -> c_int {
    // SAFETY: as above.
    unsafe {
        let new = new.as_ref().map(|new| {
            let mut out: libc::sigaction = std::mem::zeroed();
            out.sa_flags = new.flags;
            out.sa_sigaction = new.handler;
            out.sa_mask = wide(new.mask);
            out
        });
        let mut before: libc::sigaction = std::mem::zeroed();
        let new = new.as_ref().map_or(std::ptr::null(), std::ptr::from_ref);
        let done = libc::sigaction(signal, new, &raw mut before);
        if let (0, Some(old)) = (done, old.as_mut()) {
            old.flags = before.sa_flags;
            old.handler = before.sa_sigaction;
            old.mask = narrow(&before.sa_mask);
        }
        done
    }
}

// ---- What the device is ----

const PAGES: c_long = 4096;
pub static PROCESSORS: AtomicI32 = AtomicI32::new(1);
extern "C" fn sysconf(what: c_int) -> c_long {
    match what {
        0x00 => 131_072,
        0x06 => 100,
        0x09 => 2048,
        0x0b => 8,
        0x26 => 1024,
        0x27 | 0x28 => PAGES,
        0x47 | 0x48 => 1024,
        0x4b => 128,
        0x4c => 16384,
        0x60 | 0x61 => PROCESSORS.load(Ordering::Relaxed).into(),
        0x62 => (2 << 30) / PAGES,
        0x63 => (1 << 30) / PAGES,
        0x64 => 200_809,
        0x6f => 255,
        0x91 | 0x94 | 0x97 | 0x9a | 0x9d => 64,
        _ => {
            fail(libc::EINVAL);
            -1
        }
    }
}
extern "C" fn processors() -> c_int {
    PROCESSORS.load(Ordering::Relaxed)
}
extern "C" fn user() -> u32 {
    OWNER
}
/// As `android.os.Process.myUid` says it.
pub const OWNER: u32 = 10_000;

fn property(name: &str) -> String {
    if !attached() {
        return String::new();
    }
    let units = name.encode_utf16().collect();
    let name = value(&ask(Ask::Text(units)));
    let found = value(&ask(Ask::Ours("property", vec![name])));
    let Answer::Units(units) = ask(Ask::Units(found)).answer else {
        return String::new();
    };
    String::from_utf16_lossy(&units)
}
unsafe fn give(text: &str, to: *mut c_char, most: usize) -> c_int {
    let size = text.len().min(most - 1);
    // SAFETY: the library has room for `most` letters.
    unsafe {
        std::ptr::copy_nonoverlapping(text.as_ptr(), to.cast::<u8>(), size);
        to.add(size).write(0);
    }
    size as c_int
}
unsafe extern "C" fn property_get(name: Text, out: *mut c_char) -> c_int {
    // SAFETY: as above.
    unsafe { give(&property(&text(name)), out, 92) }
}
/// Something found is its name and its value, which stay.
type Found = (std::ffi::CString, std::ffi::CString);
unsafe extern "C" fn property_find(name: Text) -> *const Found {
    // SAFETY: as above.
    let name = unsafe { text(name) };
    let found = property(&name);
    if found.is_empty() {
        return std::ptr::null();
    }
    let [name, found] = [name, found].map(|text| std::ffi::CString::new(text).unwrap_or_default());
    Box::leak(Box::new((name, found)))
}
unsafe extern "C" fn property_read(
    found: *const Found,
    name: *mut c_char,
    out: *mut c_char,
) -> c_int {
    // SAFETY: it was found above, and there is room for both.
    unsafe {
        if !name.is_null() {
            give(&(*found).0.to_string_lossy(), name, 32);
        }
        give(&(*found).1.to_string_lossy(), out, 92)
    }
}
unsafe extern "C" fn property_tell(
    found: *const Found,
    tell: unsafe extern "C" fn(*mut c_void, Text, Text, u32),
    with: *mut c_void,
) {
    // SAFETY: as above.
    unsafe { tell(with, (*found).0.as_ptr(), (*found).1.as_ptr(), 1) };
}
extern "C" fn api_level() -> c_int {
    static LEVEL: AtomicI32 = AtomicI32::new(0);
    if LEVEL.load(Ordering::Relaxed) == 0 {
        let level = property("ro.build.version.sdk").parse().unwrap_or(0);
        LEVEL.store(level, Ordering::Relaxed);
    }
    match LEVEL.load(Ordering::Relaxed) {
        0 => -1,
        level => level,
    }
}

// ---- Chance, texts and numbers ----

pub fn chance() -> u64 {
    let mut out = [0; 8];
    // SAFETY: there is room for so much.
    unsafe { libc::getrandom(out.as_mut_ptr().cast(), 8, 0) };
    u64::from_ne_bytes(out)
}
extern "C" fn random() -> u32 {
    chance() as u32
}
extern "C" fn random_below(most: u32) -> u32 {
    ((u128::from(chance()) * u128::from(most)) >> 64) as u32
}
pub unsafe extern "C" fn random_bytes(out: *mut c_void, size: size_t) -> c_int {
    let mut done = 0;
    while done < size {
        // SAFETY: there is room for so much.
        let more = unsafe { libc::getrandom(out.byte_add(done), (size - done).min(256), 0) };
        if more <= 0 {
            return -1;
        }
        done += more as usize;
    }
    0
}
unsafe extern "C" fn error_text(error: c_int, out: *mut c_char, size: size_t) -> c_int {
    // SAFETY: as above.
    unsafe {
        let all = text(libc::strerror(error));
        if size == 0 || all.len() >= size {
            return libc::ERANGE;
        }
        give(&all, out, size);
    }
    0
}
unsafe extern "C" fn error_text_gnu(error: c_int, out: *mut c_char, size: size_t) -> *mut c_char {
    if size > 0 {
        // SAFETY: as above.
        unsafe { give(&text(libc::strerror(error)), out, size) };
    }
    out
}
unsafe extern "C" fn last_part(path: Text) -> Text {
    // SAFETY: as above.
    unsafe {
        let slash = libc::strrchr(path, 47);
        if slash.is_null() { path } else { slash.add(1) }
    }
}
/// The last part of a path, which is kept until the thread asks for another one.
unsafe extern "C" fn base_name(path: Text) -> Text {
    thread_local! {
        static LAST: RefCell<std::ffi::CString> = RefCell::default();
    }
    // SAFETY: as above.
    let path = unsafe { text(path) };
    let part = match path.trim_end_matches('/') {
        "" if path.is_empty() => ".",
        "" => "/",
        rest => rest.rsplit('/').next().unwrap_or_default(),
    };
    LAST.with_borrow_mut(|last| {
        *last = std::ffi::CString::new(part).unwrap_or_default();
        last.as_ptr()
    })
}
extern "C" fn name_of_program() -> Text {
    c"app_process64".as_ptr()
}
macro_rules! numbers {
    ($($name:ident $type:ty = $test:ident;)*) => {$(
        extern "C" fn $name(v: $type) -> c_int { i32::from(v.$test()) }
    )*};
}
numbers! {
    finite f64 = is_finite; finite_f f32 = is_finite;
    infinite f64 = is_infinite; infinite_f f32 = is_infinite;
    nan f64 = is_nan; nan_f f32 = is_nan;
    normal f64 = is_normal; normal_f f32 = is_normal;
}
macro_rules! with_locale {
    ($($name:ident $there:ident $out:ty;)*) => {$(
        unsafe extern "C" fn $name(at: Text, end: *mut *mut c_char, base: c_int, _: *mut c_void) -> $out {
            // SAFETY: as above.
            unsafe { libc::$there(at, end, base) }
        }
    )*};
}
with_locale! { strtol_l strtol c_long; strtoll_l strtoll i64; strtoul_l strtoul u64; strtoull_l strtoull u64; }

/// What a letter is, in the table that old libraries look into: it begins with the one before zero.
static LETTERS: [u8; 257] = {
    let mut out = [0; 257];
    let mut i = 0;
    while i < 128 {
        let c = i as u8;
        out[i + 1] = match c {
            b' ' => 0x88,
            9..=13 => 0x28,
            b'0'..=b'9' => 4,
            b'A'..=b'F' => 0x41,
            b'a'..=b'f' => 0x42,
            b'G'..=b'Z' => 1,
            b'g'..=b'z' => 2,
            0..32 | 127 => 0x20,
            _ => 0x10,
        };
        i += 1;
    }
    out
};
/// A pointer that other threads may read.
#[repr(transparent)]
struct Pointer(*const c_void);
// SAFETY: what it points to never changes.
unsafe impl Sync for Pointer {}
static LETTERS_AT: Pointer = Pointer(LETTERS.as_ptr().cast());
static NAME_AT: Pointer = Pointer(c"app_process64".as_ptr().cast());
static GUARD: AtomicU64 = AtomicU64::new(0);

// ---- What does not exist here ----

/// Names of computers are not looked up for libraries: there is no network in an app's process.
extern "C" fn no_network() -> c_int {
    -4
}
extern "C" fn no_network_why(_: c_int) -> Text {
    c"No address associated with hostname".as_ptr()
}
extern "C" fn close_tagged(number: c_int, _: u64) -> c_int {
    crate::files::close(number)
}
extern "C" fn no_tag() -> u64 {
    0
}

/// The first three files, where a library reads their places from.
fn printers(number: usize) -> usize {
    static PLACES: OnceLock<[usize; 3]> = OnceLock::new();
    std::ptr::from_ref(
        &PLACES.get_or_init(|| [0, 1, 2].map(|i| printer(i).expose_provenance()))[number],
    )
    .expose_provenance()
}

/// Where something of Android's C library is.
pub fn find(name: &str) -> Option<usize> {
    macro_rules! table {
        ($($($name:literal)|+ => $what:expr,)*) => {
            match name { $($($name)|+ => $what as *const () as usize,)* _ => return data(name) }
        };
    }
    Some(table! {
        "__android_log_write" => log_write,
        "__android_log_print" => log_print,
        "__android_log_vprint" => log_list,
        "__android_log_buf_write" => log_buffer_write,
        "__android_log_buf_print" => log_buffer_print,
        "__android_log_assert" => log_assert,
        "__android_log_is_loggable" => loggable,
        "__android_log_is_loggable_len" => loggable_sized,
        "__android_log_get_minimum_priority" => log_least,
        "__android_log_set_minimum_priority" => log_set_least,
        "__android_log_write_log_message" | "__android_log_logd_logger" | "__android_log_stderr_logger" => log_message,
        "__android_log_set_default_tag" | "__android_log_set_logger" | "__android_log_set_aborter" => nothing,
        "__android_log_call_aborter" | "__android_log_default_aborter" | "abort" => abort,
        "printf" => print,
        "vprintf" => print_list,
        "fprintf" => file_print,
        "vfprintf" => file_print_list,
        "puts" => puts,
        "putchar" | "putchar_unlocked" => put_letter,
        "perror" => perror,
        "fputs" | "fputs_unlocked" => fputs,
        "fputc" | "putc" | "fputc_unlocked" | "putc_unlocked" => fputc,
        "fwrite" | "fwrite_unlocked" => fwrite,
        "fflush" | "fflush_unlocked" => fflush,
        "setvbuf" => setvbuf,
        "setbuf" => setbuf,
        "android_set_abort_message" => set_last,
        "exit" | "_exit" | "_Exit" | "quick_exit" => exit,
        "__assert" => assertion,
        "__assert2" => assertion_in,
        "__stack_chk_fail" => smashed,
        "__cxa_atexit" | "atexit" | "at_quick_exit" => at_exit,
        "__cxa_finalize" => finalize,
        "__cxa_thread_atexit_impl" => at_thread_exit,
        "__register_atfork" | "pthread_atfork" | "__system_property_set" | "mallopt"
            | "android_fdsan_get_error_level" | "android_fdsan_set_error_level"
            | "__libc_init" | "setprogname" => nothing,
        "__memcpy_chk" => memcpy_chk,
        "__memmove_chk" => memmove_chk,
        "__mempcpy_chk" => mempcpy_chk,
        "__memset_chk" => memset_chk,
        "__memchr_chk" => memchr_chk,
        "__memrchr_chk" => memrchr_chk,
        "__strcpy_chk" => strcpy_chk,
        "__stpcpy_chk" => stpcpy_chk,
        "__strcat_chk" => strcat_chk,
        "__strncat_chk" => strncat_chk,
        "__strncpy_chk" => strncpy_chk,
        "__strncpy_chk2" => strncpy_chk2,
        "__stpncpy_chk" => stpncpy_chk,
        "__strlcpy_chk" => strlcpy_chk,
        "__strlcat_chk" => strlcat_chk,
        "__strlen_chk" => strlen_chk,
        "__strchr_chk" => strchr_chk,
        "__strrchr_chk" => strrchr_chk,
        "__read_chk" => read_chk,
        "__write_chk" => write_chk,
        "__vsnprintf_chk" => vsnprintf_chk,
        "__vsprintf_chk" => vsprintf_chk,
        "__snprintf_chk" => snprintf_chk,
        "__sprintf_chk" => sprintf_chk,
        "__fgets_chk" => fgets_chk,
        "__fread_chk" => fread_chk,
        "__fwrite_chk" => fwrite_chk,
        "__FD_SET_chk" => fd_set,
        "__FD_CLR_chk" => fd_clear,
        "__FD_ISSET_chk" => fd_has,
        "pthread_mutex_lock" => mutex_lock,
        "pthread_mutex_trylock" => mutex_try,
        "pthread_mutex_unlock" => mutex_unlock,
        "pthread_mutex_timedlock" => mutex_timed,
        "pthread_mutex_clocklock" => mutex_clock,
        "pthread_mutex_timedlock_monotonic_np" => mutex_steady,
        "pthread_cond_wait" => wait,
        "pthread_cond_timedwait" => wait_timed,
        "pthread_cond_clockwait" => wait_clock,
        "pthread_cond_timedwait_monotonic_np" => wait_steady,
        "pthread_rwlock_clockrdlock" => read_clock,
        "pthread_rwlock_timedrdlock_monotonic_np" => read_steady,
        "pthread_rwlock_clockwrlock" => change_clock,
        "pthread_rwlock_timedwrlock_monotonic_np" => change_steady,
        "sem_init" => semaphore_init,
        "sem_destroy" => nothing,
        "sem_getvalue" => semaphore_value,
        "sem_trywait" => semaphore_try,
        "sem_post" => semaphore_post,
        "sem_wait" => semaphore_wait,
        "sem_timedwait" => semaphore_timed,
        "sem_clockwait" => semaphore_clock,
        "sem_timedwait_monotonic_np" => semaphore_steady,
        "pthread_attr_init" => attributes,
        "pthread_create" => create,
        "gettid" | "pthread_gettid_np" => thread_number,
        "__pthread_cleanup_push" => cleanup_push,
        "__pthread_cleanup_pop" => cleanup_pop,
        "setjmp" | "_setjmp" | "sigsetjmp" => there::_setjmp,
        "longjmp" | "_longjmp" | "siglongjmp" => jump,
        "sigemptyset" | "sigemptyset64" => set_empty,
        "sigfillset" | "sigfillset64" => set_fill,
        "sigaddset" | "sigaddset64" => set_add,
        "sigdelset" | "sigdelset64" => set_remove,
        "sigismember" | "sigismember64" => set_has,
        "sigprocmask" | "sigprocmask64" => mask_process,
        "pthread_sigmask" | "pthread_sigmask64" => mask_thread,
        "sigaction" | "sigaction64" => action,
        "sysconf" => sysconf,
        "get_nprocs" | "get_nprocs_conf" => processors,
        "getuid" | "geteuid" | "getgid" | "getegid" => user,
        "__system_property_get" => property_get,
        "__system_property_find" => property_find,
        "__system_property_read" => property_read,
        "__system_property_read_callback" => property_tell,
        "android_get_device_api_level" => api_level,
        "arc4random" => random,
        "arc4random_uniform" => random_below,
        "arc4random_buf" | "getentropy" => random_bytes,
        "strerror_r" => error_text,
        "__gnu_strerror_r" => error_text_gnu,
        "__gnu_basename" => last_part,
        "basename" => base_name,
        "getprogname" => name_of_program,
        "__isfinite" | "isfinite" => finite,
        "__isfinitef" | "isfinitef" => finite_f,
        "__isinf" | "isinf" => infinite,
        "__isinff" | "isinff" => infinite_f,
        "__isnan" | "isnan" => nan,
        "__isnanf" | "isnanf" => nan_f,
        "__isnormal" | "isnormal" => normal,
        "__isnormalf" | "isnormalf" => normal_f,
        "strtol_l" => strtol_l,
        "strtoll_l" => strtoll_l,
        "strtoul_l" => strtoul_l,
        "strtoull_l" => strtoull_l,
        "__errno" => libc::__errno_location,
        "__tls_get_addr" => crate::tls::get,
        "open" | "open64" | "__open_2" => files::open,
        "openat" | "openat64" | "__openat_2" => files::open_at,
        "creat" | "creat64" => files::create,
        "close" => files::close,
        "read" => files::read,
        "write" => files::write,
        "readv" => files::read_parts,
        "writev" => files::write_parts,
        "pwrite" | "pwrite64" => files::write_at,
        "lseek" | "lseek64" => files::seek,
        "ftruncate" | "ftruncate64" => files::cut,
        "truncate" | "truncate64" => files::cut_path,
        "fsync" | "fdatasync" => files::sync,
        "msync" => files::sync_memory,
        "mmap" | "mmap64" => files::map,
        "dup" => files::dup,
        "dup2" | "dup3" => files::dup_to,
        "fcntl" => files::control,
        "stat" | "stat64" | "lstat" | "lstat64" => files::stat,
        "fstatat" | "fstatat64" => files::stat_at,
        "fstat" | "fstat64" => files::stat_open,
        "access" => files::access,
        "faccessat" => files::access_at,
        "chmod" | "utime" | "utimes" | "lutimes" => files::rights,
        "utimensat" => files::times,
        "fchmod" | "futimens" | "futimes" | "fchown" | "chown" | "lchown" => nothing,
        "mkdir" => files::make,
        "mkdirat" => files::make_at,
        "rmdir" => files::remove_folder,
        "unlink" => files::unlink,
        "unlinkat" => files::unlink_at,
        "remove" => files::remove,
        "rename" => files::rename,
        "renameat" => files::rename_at,
        "realpath" => files::real_path,
        "readlink" | "readlinkat" | "__readlink_chk" | "__readlinkat_chk" | "symlink" | "link" => files::no_link,
        "statvfs" | "statvfs64" => files::room,
        "statfs" | "statfs64" => files::old_room,
        "fstatvfs" | "fstatvfs64" => files::room_open,
        "fstatfs" | "fstatfs64" => files::old_room_open,
        "mkstemp" | "mkstemp64" => files::temporary,
        "mkostemp" | "mkostemp64" => files::temporary_with,
        "mkstemps" | "mkstemps64" => files::temporary_ends,
        "mkostemps" | "mkostemps64" => files::temporary_after,
        "mkdtemp" => files::temporary_folder,
        "getcwd" | "__getcwd_chk" => files::current,
        "opendir" => files::open_folder,
        "fdopendir" => files::open_folder_number,
        "readdir" | "readdir64" => files::read_folder,
        "readdir_r" | "readdir64_r" => files::read_folder_into,
        "rewinddir" => files::rewind_folder,
        "dirfd" => files::number_of_folder,
        "closedir" => files::close_folder,
        "fopen" | "fopen64" => files::stream,
        "fdopen" => files::stream_for,
        "tmpfile" | "tmpfile64" => files::nameless,
        "fileno" | "fileno_unlocked" => files::number_of_stream,
        "getaddrinfo" | "getnameinfo" | "android_getaddrinfofornetwork" => no_network,
        "freeaddrinfo" => finalize,
        "gai_strerror" => no_network_why,
        "android_fdsan_close_with_tag" => close_tagged,
        "android_fdsan_exchange_owner_tag" => finalize,
        "android_fdsan_create_owner_tag" | "android_fdsan_get_owner_tag" | "android_fdsan_get_tag_value" => no_tag,
        "dlopen" => crate::dl::open,
        "android_dlopen_ext" => crate::dl::open_with,
        "dlsym" => crate::dl::symbol,
        "dlvsym" => crate::dl::symbol,
        "dlclose" => nothing,
        "dlerror" => crate::dl::error,
        "dladdr" => crate::dl::address,
        "dl_iterate_phdr" => crate::dl::each,
    })
}

/// Places that hold something.
fn data(name: &str) -> Option<usize> {
    macro_rules! at {
        ($what:expr) => {
            (&raw const $what).expose_provenance()
        };
    }
    Some(match name {
        "stdin" => printers(0),
        "stdout" => printers(1),
        "stderr" => printers(2),
        "__sF" => at!(OLD),
        "_ctype_" => at!(LETTERS_AT),
        "__progname" => at!(NAME_AT),
        "__stack_chk_guard" => {
            let _ =
                GUARD.compare_exchange(0, chance() & !0xff, Ordering::AcqRel, Ordering::Relaxed);
            at!(GUARD)
        }
        "environ" => at!(there::environ),
        "optarg" => at!(there::optarg),
        "optind" => at!(there::optind),
        "opterr" => at!(there::opterr),
        "optopt" => at!(there::optopt),
        "timezone" => at!(there::timezone),
        "daylight" => at!(there::daylight),
        "tzname" => at!(there::tzname),
        "in6addr_any" => at!(there::in6addr_any),
        "in6addr_loopback" => at!(there::in6addr_loopback),
        "signgam" => at!(there::signgam),
        _ => return None,
    })
}
