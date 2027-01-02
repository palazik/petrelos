// SPDX-License-Identifier: GPL-3.0-or-later
//! Files for libraries. An app's process has none: what an app keeps is with the machine. So a file
//! that a library opens is fetched into memory that the kernel treats as a file, and given back when
//! it is closed or when the library wants it to be safe. Reading, writing and mapping then work as
//! always. Each opening has a place of its own in the file, as it should.

use std::collections::HashMap;
use std::ffi::{CString, c_char, c_int, c_void};
use std::os::fd::{AsRawFd, FromRawFd, OwnedFd};
use std::sync::atomic::{AtomicBool, AtomicI64, AtomicU64, Ordering};
use std::sync::{Arc, Mutex};

use libc::size_t;
use petrel_dex::{Answer, Ask};

use crate::c::{chance, fail, heard};
use crate::jni::text;
use crate::talk::{ask, lock, value};

type Text = *const c_char;

/// One file, as long as somebody has it open.
struct Node {
    /// Where it is, as long as it is there. A file can be removed and still be open.
    path: Mutex<Option<String>>,
    number: u64,
    memory: OwnedFd,
    folder: bool,
    /// Something was written and not given back yet.
    changed: AtomicBool,
    /// Somebody can write without telling.
    mapped: AtomicBool,
}

/// One opening of it.
struct Open {
    node: Arc<Node>,
    at: AtomicI64,
    append: bool,
    reads: bool,
    writes: bool,
}

#[derive(Default)]
struct All {
    nodes: HashMap<String, std::sync::Weak<Node>>,
    opens: HashMap<c_int, Arc<Open>>,
    /// Numbers that give chance instead of a file.
    chance: Vec<c_int>,
    /// Files of C, and the numbers that they read.
    streams: HashMap<usize, c_int>,
}

static ALL: Mutex<Option<All>> = Mutex::new(None);

fn all<T>(what: impl FnOnce(&mut All) -> T) -> T {
    what(lock(&ALL).get_or_insert_with(All::default))
}

fn opened(number: c_int) -> Option<Arc<Open>> {
    if number <= 2 {
        return None;
    }
    all(|all| all.opens.get(&number).cloned())
}

// ---- What the machine keeps ----

/// Asks a method of `petrel.Jni` something about paths, and looks at the answer.
fn about<T>(
    what: &'static str,
    words: &[&str],
    bytes: Option<&[u8]>,
    look: fn(u64) -> T,
) -> Option<T> {
    ask(Ask::Push);
    let mut args: Vec<u64> = words
        .iter()
        .map(|word| value(&ask(Ask::Text(word.encode_utf16().collect()))))
        .collect();
    if let Some(bytes) = bytes {
        let array = value(&ask(Ask::Array(b'B', bytes.len())));
        if let Answer::Place(at, count) = ask(Ask::Place(array)).answer
            && count == bytes.len()
        {
            let to = std::ptr::with_exposed_provenance_mut::<u8>(at as usize);
            // SAFETY: the machine says that there is room for so many.
            unsafe { std::ptr::copy_nonoverlapping(bytes.as_ptr(), to, count) };
        }
        args.push(array);
    }
    let found = value(&ask(Ask::Ours(what, args)));
    let out = (found != 0).then(|| look(found));
    ask(Ask::Pop(0));
    out
}

fn bytes_of(array: u64) -> Vec<u8> {
    let Answer::Place(at, count) = ask(Ask::Place(array)).answer else {
        return vec![];
    };
    let from = std::ptr::with_exposed_provenance::<u8>(at as usize);
    // SAFETY: the machine says that so many are there.
    unsafe { std::slice::from_raw_parts(from, count) }.to_vec()
}

fn text_of(string: u64) -> String {
    match ask(Ask::Units(string)).answer {
        Answer::Units(units) => String::from_utf16_lossy(&units),
        _ => String::new(),
    }
}

/// What is at a path: whether it is a folder, its size, and when it was written, in milliseconds.
fn look(path: &str) -> Option<(bool, i64, i64)> {
    let open = all(|all| all.nodes.get(path)?.upgrade());
    let all = about("fileLook", &[path], None, text_of)?;
    let mut numbers = all.split(' ').map(|n| n.parse::<i64>().unwrap_or(0));
    let mut next = || numbers.next().unwrap_or(0);
    let (folder, size, time) = (next() == 1, next(), next());
    let size = open.filter(|_| !folder).map_or(size, |node| length(&node));
    Some((folder, size, time))
}

/// A path without `.` and `..` in it. The app itself is at the root.
fn whole(folder: c_int, path: &str) -> String {
    let start = match opened(folder) {
        Some(open) if !path.starts_with('/') => lock(&open.node.path).clone().unwrap_or_default(),
        _ => String::new(),
    };
    let mut parts: Vec<&str> = vec![];
    for part in start.split('/').chain(path.split('/')) {
        match part {
            "" | "." => {}
            ".." => drop(parts.pop()),
            part => parts.push(part),
        }
    }
    format!("/{}", parts.join("/"))
}

fn stat_of(number: c_int) -> libc::stat {
    // SAFETY: zeros are right for it, and there is room for the answer.
    unsafe {
        let mut out: libc::stat = std::mem::zeroed();
        libc::fstat(number, &raw mut out);
        out
    }
}

fn length(node: &Node) -> i64 {
    stat_of(node.memory.as_raw_fd()).st_size
}

impl Node {
    fn new(path: Option<String>, folder: bool, bytes: &[u8]) -> Option<Self> {
        static COUNT: AtomicU64 = AtomicU64::new(1);
        // SAFETY: the name is a text, and what comes back is a new file or nothing.
        let memory = unsafe {
            let number = libc::memfd_create(c"file".as_ptr(), libc::MFD_CLOEXEC);
            (number >= 0).then(|| OwnedFd::from_raw_fd(number))?
        };
        let mut done = 0;
        while done < bytes.len() {
            let rest = &bytes[done..];
            // SAFETY: the bytes are there.
            let more = unsafe { libc::write(memory.as_raw_fd(), rest.as_ptr().cast(), rest.len()) };
            done += usize::try_from(more).ok().filter(|&more| more > 0)?;
        }
        Some(Self {
            path: Mutex::new(path),
            number: COUNT.fetch_add(1, Ordering::Relaxed),
            memory,
            folder,
            changed: AtomicBool::new(false),
            mapped: AtomicBool::new(false),
        })
    }

    fn content(&self) -> Vec<u8> {
        let mut out = vec![0; length(self) as usize];
        let mut done = 0;
        while done < out.len() {
            let rest = &mut out[done..];
            // SAFETY: there is room for so much.
            let more = unsafe {
                let (at, size) = (rest.as_mut_ptr().cast(), rest.len());
                libc::pread(self.memory.as_raw_fd(), at, size, done as i64)
            };
            if more <= 0 {
                break;
            }
            done += more as usize;
        }
        out.truncate(done);
        out
    }

    /// Gives the machine what was written. False if it has no room for it.
    fn keep(&self) -> bool {
        let changed = self.changed.swap(false, Ordering::AcqRel);
        if !(changed || self.mapped.load(Ordering::Acquire)) || self.folder {
            return true;
        }
        let Some(path) = lock(&self.path).clone() else {
            return true;
        };
        about("fileWrite", &[&path], Some(&self.content()), |_| ()).is_some()
    }
}

// ---- Opening and closing ----

/// Opens a file as `open` does, or says what is wrong.
fn open_path(path: &str, flags: c_int) -> Result<c_int, c_int> {
    let has = |flag| flags & flag != 0;
    let access = flags & libc::O_ACCMODE;
    let (reads, writes) = (access != libc::O_WRONLY, access != libc::O_RDONLY);
    if matches!(path, "/dev/urandom" | "/dev/random") {
        let node = Node::new(None, false, &[]).ok_or(libc::EMFILE)?;
        let number = number_for(&node)?;
        all(|all| all.chance.push(number));
        return Ok(number);
    }
    if path == "/dev/null" {
        let node = Node::new(None, false, &[]).ok_or(libc::EMFILE)?;
        return give(Arc::new(node), reads, writes, false);
    }
    let known = all(|all| all.nodes.get(path)?.upgrade());
    let there = look(path);
    let node = match (known, there) {
        (_, Some(_)) if has(libc::O_CREAT) && has(libc::O_EXCL) => return Err(libc::EEXIST),
        (_, Some((true, ..))) if writes => return Err(libc::EISDIR),
        (_, Some((false, ..))) if has(libc::O_DIRECTORY) => return Err(libc::ENOTDIR),
        (Some(node), Some(_)) => node,
        (_, None) if !has(libc::O_CREAT) => return Err(libc::ENOENT),
        (_, there) => {
            let folder = matches!(there, Some((true, ..)));
            let bytes = match there {
                Some((false, size, _)) if size > 0 && !has(libc::O_TRUNC) => {
                    about("fileRead", &[path], None, bytes_of).ok_or(libc::EIO)?
                }
                Some(_) => vec![],
                // It is there from now on, or there is no folder for it.
                None => about("fileWrite", &[path], Some(&[]), |_| vec![]).ok_or(libc::ENOENT)?,
            };
            let node = Node::new(Some(path.to_owned()), folder, &bytes);
            let node = Arc::new(node.ok_or(libc::EMFILE)?);
            all(|all| all.nodes.insert(path.to_owned(), Arc::downgrade(&node)));
            node
        }
    };
    if has(libc::O_TRUNC) && writes {
        // SAFETY: this is a file of ours.
        unsafe { libc::ftruncate(node.memory.as_raw_fd(), 0) };
        node.changed.store(true, Ordering::Release);
    }
    give(node, reads, writes, has(libc::O_APPEND))
}

fn number_for(node: &Node) -> Result<c_int, c_int> {
    // SAFETY: this only asks for another number for the same file.
    match unsafe { libc::fcntl(node.memory.as_raw_fd(), libc::F_DUPFD_CLOEXEC, 3) } {
        number if number < 0 => Err(libc::EMFILE),
        number => Ok(number),
    }
}

fn give(node: Arc<Node>, reads: bool, writes: bool, append: bool) -> Result<c_int, c_int> {
    let number = number_for(&node)?;
    let open = Open {
        node,
        at: AtomicI64::new(0),
        append,
        reads,
        writes,
    };
    all(|all| all.opens.insert(number, Arc::new(open)));
    Ok(number)
}

fn done(result: Result<c_int, c_int>) -> c_int {
    result.unwrap_or_else(fail)
}

pub unsafe extern "C" fn open(path: Text, flags: c_int) -> c_int {
    // SAFETY: this and all below is what the library promises.
    done(open_path(&whole(-1, &unsafe { text(path) }), flags))
}
pub unsafe extern "C" fn open_at(folder: c_int, path: Text, flags: c_int) -> c_int {
    // SAFETY: as above.
    done(open_path(&whole(folder, &unsafe { text(path) }), flags))
}
pub unsafe extern "C" fn create(path: Text, _: u32) -> c_int {
    // SAFETY: as above.
    unsafe { open(path, libc::O_CREAT | libc::O_WRONLY | libc::O_TRUNC) }
}
pub extern "C" fn close(number: c_int) -> c_int {
    // The first three are how the app's process talks.
    if (0..=2).contains(&number) {
        return 0;
    }
    let open = all(|all| {
        all.chance.retain(|&one| one != number);
        all.opens.remove(&number)
    });
    // SAFETY: the library is done with it.
    let closed = unsafe { libc::close(number) };
    if let Some(open) = open
        && open.writes
        && !open.node.keep()
    {
        return fail(libc::ENOSPC);
    }
    closed
}
pub extern "C" fn sync(number: c_int) -> c_int {
    match opened(number) {
        Some(open) if !open.node.keep() => fail(libc::ENOSPC),
        Some(_) => 0,
        // SAFETY: this changes nothing of ours.
        None => unsafe { libc::fsync(number) },
    }
}
pub unsafe extern "C" fn sync_memory(at: *mut c_void, size: size_t, flags: c_int) -> c_int {
    let mapped = |node: &Arc<Node>| node.mapped.load(Ordering::Acquire);
    let nodes: Vec<_> = all(|all| {
        all.nodes
            .values()
            .filter_map(std::sync::Weak::upgrade)
            .collect()
    });
    let kept = nodes
        .iter()
        .filter(|node| mapped(node))
        .all(|node| node.keep());
    if !kept {
        return fail(libc::ENOSPC);
    }
    // SAFETY: as above.
    unsafe { libc::msync(at, size, flags) }
}
fn another(number: c_int, new: c_int) -> c_int {
    if new >= 0 {
        all(|all| {
            if let Some(open) = all.opens.get(&number).cloned() {
                all.opens.insert(new, open);
            }
        });
    }
    new
}
pub extern "C" fn dup(number: c_int) -> c_int {
    // SAFETY: this only asks for another number.
    another(number, unsafe { libc::fcntl(number, libc::F_DUPFD, 3) })
}
pub extern "C" fn dup_to(number: c_int, to: c_int) -> c_int {
    if (0..=2).contains(&to) {
        // What a library prints is heard anyway.
        return to;
    }
    if number != to {
        close(to);
    }
    // SAFETY: the library wants this number for it.
    another(number, unsafe { libc::dup2(number, to) })
}
pub unsafe extern "C" fn control(number: c_int, what: c_int, with: usize) -> c_int {
    if let Some(open) = opened(number)
        && what == libc::F_GETFL
    {
        let access = match (open.reads, open.writes) {
            (true, true) => libc::O_RDWR,
            (false, true) => libc::O_WRONLY,
            _ => libc::O_RDONLY,
        };
        return access | if open.append { libc::O_APPEND } else { 0 };
    }
    // SAFETY: as above.
    let out = unsafe { libc::fcntl(number, what, with) };
    if matches!(what, libc::F_DUPFD | libc::F_DUPFD_CLOEXEC) {
        return another(number, out);
    }
    out
}

// ---- Reading and writing ----

pub unsafe extern "C" fn read(number: c_int, to: *mut c_void, size: size_t) -> isize {
    if (0..=2).contains(&number) {
        return 0;
    }
    if all(|all| all.chance.contains(&number)) {
        // SAFETY: as above.
        return match unsafe { crate::c::random_bytes(to, size) } {
            0 => size as isize,
            _ => -1,
        };
    }
    let Some(open) = opened(number) else {
        // SAFETY: as above.
        return unsafe { libc::read(number, to, size) };
    };
    if !open.reads {
        return fail(libc::EBADF) as isize;
    }
    let at = open.at.load(Ordering::Acquire);
    // SAFETY: as above.
    let count = unsafe { libc::pread(number, to, size, at) };
    open.at.fetch_add(count.max(0) as i64, Ordering::AcqRel);
    count
}
pub unsafe extern "C" fn write(number: c_int, from: *const c_void, size: size_t) -> isize {
    if number == 1 || number == 2 {
        // SAFETY: as above.
        heard(number, unsafe {
            std::slice::from_raw_parts(from.cast(), size)
        });
        return size as isize;
    }
    let Some(open) = opened(number) else {
        // SAFETY: as above.
        return unsafe { libc::write(number, from, size) };
    };
    if !open.writes {
        return fail(libc::EBADF) as isize;
    }
    let at = if open.append {
        length(&open.node)
    } else {
        open.at.load(Ordering::Acquire)
    };
    // SAFETY: as above.
    let count = unsafe { libc::pwrite(number, from, size, at) };
    open.at.store(at + count.max(0) as i64, Ordering::Release);
    open.node.changed.store(true, Ordering::Release);
    count
}
pub unsafe extern "C" fn write_at(
    number: c_int,
    from: *const c_void,
    size: size_t,
    at: i64,
) -> isize {
    if let Some(open) = opened(number) {
        open.node.changed.store(true, Ordering::Release);
    }
    // SAFETY: as above.
    unsafe { libc::pwrite(number, from, size, at) }
}
/// Several parts one after the other, until one does not fit.
unsafe fn parts(
    all: *const libc::iovec,
    count: c_int,
    mut each: impl FnMut(*mut c_void, size_t) -> isize,
) -> isize {
    let mut sum = 0;
    for i in 0..usize::try_from(count).unwrap_or_default() {
        // SAFETY: as above.
        let part = unsafe { *all.add(i) };
        let size = each(part.iov_base, part.iov_len);
        if size < 0 {
            return if sum == 0 { size } else { sum };
        }
        sum += size;
        if (size as usize) < part.iov_len {
            break;
        }
    }
    sum
}
pub unsafe extern "C" fn read_parts(number: c_int, all: *const libc::iovec, count: c_int) -> isize {
    // SAFETY: as above.
    unsafe { parts(all, count, |at, size| read(number, at, size)) }
}
pub unsafe extern "C" fn write_parts(
    number: c_int,
    all: *const libc::iovec,
    count: c_int,
) -> isize {
    // SAFETY: as above.
    unsafe { parts(all, count, |at, size| write(number, at, size)) }
}
pub extern "C" fn seek(number: c_int, by: i64, from: c_int) -> i64 {
    let Some(open) = opened(number) else {
        // SAFETY: this changes nothing of ours.
        return unsafe { libc::lseek(number, by, from) };
    };
    let start = match from {
        libc::SEEK_SET => 0,
        libc::SEEK_CUR => open.at.load(Ordering::Acquire),
        libc::SEEK_END => length(&open.node),
        _ => return fail(libc::EINVAL).into(),
    };
    match start.checked_add(by).filter(|&at| at >= 0) {
        Some(at) => {
            open.at.store(at, Ordering::Release);
            at
        }
        None => fail(libc::EINVAL).into(),
    }
}
pub extern "C" fn cut(number: c_int, size: i64) -> c_int {
    if let Some(open) = opened(number) {
        open.node.changed.store(true, Ordering::Release);
    }
    // SAFETY: as above.
    unsafe { libc::ftruncate(number, size) }
}
pub unsafe extern "C" fn map(
    at: *mut c_void,
    size: size_t,
    rights: c_int,
    flags: c_int,
    number: c_int,
    from: i64,
) -> *mut c_void {
    if flags & libc::MAP_ANONYMOUS == 0
        && flags & libc::MAP_TYPE != libc::MAP_PRIVATE
        && rights & libc::PROT_WRITE != 0
        && let Some(open) = opened(number)
    {
        open.node.mapped.store(true, Ordering::Release);
    }
    // SAFETY: as above.
    unsafe { libc::mmap(at, size, rights, flags, number, from) }
}

// ---- Questions about paths ----

fn told(folder: bool, size: i64, time: i64, number: u64, out: *mut libc::stat) -> c_int {
    // SAFETY: zeros are right for it.
    let mut all: libc::stat = unsafe { std::mem::zeroed() };
    all.st_mode = if folder {
        libc::S_IFDIR | 0o700
    } else {
        libc::S_IFREG | 0o600
    };
    all.st_nlink = 1;
    (all.st_uid, all.st_gid) = (crate::c::OWNER, crate::c::OWNER);
    (all.st_dev, all.st_ino) = (1, number);
    all.st_size = size;
    all.st_blksize = 4096;
    all.st_blocks = (size + 511) / 512;
    for (seconds, rest) in [
        (&raw mut all.st_mtime, &raw mut all.st_mtime_nsec),
        (&raw mut all.st_atime, &raw mut all.st_atime_nsec),
        (&raw mut all.st_ctime, &raw mut all.st_ctime_nsec),
    ] {
        // SAFETY: these are parts of the thing above.
        unsafe {
            *seconds = time.div_euclid(1000);
            *rest = time.rem_euclid(1000) * 1_000_000;
        }
    }
    // SAFETY: the library has room for it.
    unsafe { out.write(all) };
    0
}
/// A number that stays the same for a path. Files that are open have one of their own.
fn number_of(path: &str) -> u64 {
    use std::hash::{DefaultHasher, Hash, Hasher};
    let node = all(|all| all.nodes.get(path)?.upgrade());
    node.map_or_else(
        || {
            let mut hasher = DefaultHasher::new();
            path.hash(&mut hasher);
            hasher.finish() | 1 << 40
        },
        |node| node.number,
    )
}
fn stat_path(path: &str, out: *mut libc::stat) -> c_int {
    match look(path) {
        Some((folder, size, time)) => told(folder, size, time, number_of(path), out),
        None => fail(libc::ENOENT),
    }
}
pub unsafe extern "C" fn stat(path: Text, out: *mut libc::stat) -> c_int {
    // SAFETY: as above.
    stat_path(&whole(-1, &unsafe { text(path) }), out)
}
pub unsafe extern "C" fn stat_at(
    folder: c_int,
    path: Text,
    out: *mut libc::stat,
    _: c_int,
) -> c_int {
    // SAFETY: as above.
    let path = unsafe { text(path) };
    if path.is_empty() {
        // SAFETY: as above.
        return unsafe { stat_open(folder, out) };
    }
    stat_path(&whole(folder, &path), out)
}
pub unsafe extern "C" fn stat_open(number: c_int, out: *mut libc::stat) -> c_int {
    let Some(open) = opened(number) else {
        // SAFETY: as above.
        return unsafe { libc::fstat(number, out) };
    };
    let time = stat_of(number).st_mtime * 1000;
    told(
        open.node.folder,
        length(&open.node),
        time,
        open.node.number,
        out,
    )
}
pub unsafe extern "C" fn access(path: Text, _: c_int) -> c_int {
    // SAFETY: as above.
    there(&whole(-1, &unsafe { text(path) }))
}
pub unsafe extern "C" fn access_at(folder: c_int, path: Text, _: c_int, _: c_int) -> c_int {
    // SAFETY: as above.
    there(&whole(folder, &unsafe { text(path) }))
}
/// What only matters where there are several users: it is enough that the file is there.
fn there(path: &str) -> c_int {
    match look(path) {
        Some(_) => 0,
        None => fail(libc::ENOENT),
    }
}
pub unsafe extern "C" fn rights(path: Text, _: u32) -> c_int {
    // SAFETY: as above.
    unsafe { access(path, 0) }
}
pub unsafe extern "C" fn times(folder: c_int, path: Text, _: *const c_void, _: c_int) -> c_int {
    // SAFETY: as above.
    unsafe { access_at(folder, path, 0, 0) }
}
fn make_path(path: &str) -> c_int {
    if look(path).is_some() {
        return fail(libc::EEXIST);
    }
    about("fileMake", &[path], None, |_| 0).unwrap_or_else(|| fail(libc::ENOENT))
}
pub unsafe extern "C" fn make(path: Text, _: u32) -> c_int {
    // SAFETY: as above.
    make_path(&whole(-1, &unsafe { text(path) }))
}
pub unsafe extern "C" fn make_at(folder: c_int, path: Text, _: u32) -> c_int {
    // SAFETY: as above.
    make_path(&whole(folder, &unsafe { text(path) }))
}
fn remove_path(path: &str, folder: Option<bool>) -> c_int {
    match (look(path), folder) {
        (None, _) => return fail(libc::ENOENT),
        (Some((true, ..)), Some(false)) => return fail(libc::EISDIR),
        (Some((false, ..)), Some(true)) => return fail(libc::ENOTDIR),
        _ => {}
    }
    if about("fileRemove", &[path], None, |_| ()).is_none() {
        return fail(libc::ENOTEMPTY);
    }
    if let Some(node) = all(|all| all.nodes.remove(path)?.upgrade()) {
        *lock(&node.path) = None;
    }
    0
}
pub unsafe extern "C" fn unlink(path: Text) -> c_int {
    // SAFETY: as above.
    remove_path(&whole(-1, &unsafe { text(path) }), Some(false))
}
pub unsafe extern "C" fn unlink_at(folder: c_int, path: Text, flags: c_int) -> c_int {
    // SAFETY: as above.
    let path = whole(folder, &unsafe { text(path) });
    remove_path(&path, Some(flags & libc::AT_REMOVEDIR != 0))
}
pub unsafe extern "C" fn remove_folder(path: Text) -> c_int {
    // SAFETY: as above.
    remove_path(&whole(-1, &unsafe { text(path) }), Some(true))
}
pub unsafe extern "C" fn remove(path: Text) -> c_int {
    // SAFETY: as above.
    remove_path(&whole(-1, &unsafe { text(path) }), None)
}
fn move_path(from: &str, to: &str) -> c_int {
    if let Some(node) = all(|all| all.nodes.get(from)?.upgrade()) {
        node.keep();
    }
    if look(from).is_none() {
        return fail(libc::ENOENT);
    }
    if about("fileMove", &[from, to], None, |_| ()).is_none() {
        return fail(libc::EIO);
    }
    all(|all| {
        // What was there is gone, for everybody but those who have it open.
        if let Some(node) = all.nodes.remove(to).and_then(|node| node.upgrade()) {
            *lock(&node.path) = None;
        }
        if let Some(node) = all.nodes.remove(from) {
            if let Some(node) = node.upgrade() {
                *lock(&node.path) = Some(to.to_owned());
            }
            all.nodes.insert(to.to_owned(), node);
        }
    });
    0
}
pub unsafe extern "C" fn rename(from: Text, to: Text) -> c_int {
    // SAFETY: as above.
    let (from, to) = unsafe { (text(from), text(to)) };
    move_path(&whole(-1, &from), &whole(-1, &to))
}
pub unsafe extern "C" fn rename_at(a: c_int, from: Text, b: c_int, to: Text) -> c_int {
    // SAFETY: as above.
    let (from, to) = unsafe { (text(from), text(to)) };
    move_path(&whole(a, &from), &whole(b, &to))
}
pub unsafe extern "C" fn cut_path(path: Text, size: i64) -> c_int {
    // SAFETY: as above.
    let number = unsafe { open(path, libc::O_WRONLY) };
    if number < 0 {
        return number;
    }
    let out = cut(number, size);
    close(number);
    out
}
/// There are no links, so the path is what remains of it.
pub unsafe extern "C" fn real_path(path: Text, out: *mut c_char) -> *mut c_char {
    // SAFETY: as above. The library has room for 4096 letters, or wants them to be made.
    unsafe {
        let path = whole(-1, &text(path));
        if path.len() >= 4096 || look(&path).is_none() {
            fail(libc::ENOENT);
            return std::ptr::null_mut();
        }
        let Ok(path) = CString::new(path) else {
            return std::ptr::null_mut();
        };
        if out.is_null() {
            libc::strdup(path.as_ptr())
        } else {
            libc::strcpy(out, path.as_ptr())
        }
    }
}
pub extern "C" fn no_link() -> c_int {
    fail(libc::EINVAL)
}
/// What an app may keep, all in all, in blocks of 4 KB. Half of it is said to be free.
const BLOCKS: u64 = 4096;
/// Zeros are right for both forms.
fn zeros<T>() -> T {
    // SAFETY: this is only used for what consists of numbers.
    unsafe { std::mem::zeroed() }
}
pub extern "C" fn room_open(_: c_int, out: *mut libc::statvfs) -> c_int {
    let mut all: libc::statvfs = zeros();
    (all.f_bsize, all.f_frsize) = (4096, 4096);
    (all.f_blocks, all.f_bfree, all.f_bavail) = (BLOCKS, BLOCKS / 2, BLOCKS / 2);
    all.f_namemax = 255;
    // SAFETY: the library has room for it.
    unsafe { out.write(all) };
    0
}
pub unsafe extern "C" fn room(path: Text, out: *mut libc::statvfs) -> c_int {
    // SAFETY: as above.
    match unsafe { access(path, 0) } {
        0 => room_open(0, out),
        error => error,
    }
}
pub extern "C" fn old_room_open(_: c_int, out: *mut libc::statfs) -> c_int {
    let mut all: libc::statfs = zeros();
    (all.f_bsize, all.f_frsize, all.f_namelen) = (4096, 4096, 255);
    (all.f_blocks, all.f_bfree, all.f_bavail) = (BLOCKS, BLOCKS / 2, BLOCKS / 2);
    // SAFETY: as above.
    unsafe { out.write(all) };
    0
}
pub unsafe extern "C" fn old_room(path: Text, out: *mut libc::statfs) -> c_int {
    // SAFETY: as above.
    match unsafe { access(path, 0) } {
        0 => old_room_open(0, out),
        error => error,
    }
}
/// A new file whose name ends with six letters that nobody has had.
unsafe fn made(path: *mut c_char, after: c_int) -> Result<(), c_int> {
    // SAFETY: the library gives a text that may be changed.
    unsafe {
        let size = libc::strlen(path);
        let end = size.saturating_sub(usize::try_from(after).unwrap_or_default());
        if end < 6 {
            return Err(libc::EINVAL);
        }
        for _ in 0..100 {
            let mut chance = chance();
            for i in end - 6..end {
                path.add(i)
                    .write(b"abcdefghijklmnopqrstuvwxyz012345"[chance as usize % 32] as c_char);
                chance /= 32;
            }
            if look(&whole(-1, &text(path))).is_none() {
                return Ok(());
            }
        }
    }
    Err(libc::EEXIST)
}
pub unsafe extern "C" fn temporary_after(path: *mut c_char, after: c_int, flags: c_int) -> c_int {
    // SAFETY: as above.
    unsafe {
        match made(path, after) {
            Ok(()) => open(path, flags | libc::O_RDWR | libc::O_CREAT | libc::O_EXCL),
            Err(error) => fail(error),
        }
    }
}
pub unsafe extern "C" fn temporary(path: *mut c_char) -> c_int {
    // SAFETY: as above.
    unsafe { temporary_after(path, 0, 0) }
}
pub unsafe extern "C" fn temporary_with(path: *mut c_char, flags: c_int) -> c_int {
    // SAFETY: as above.
    unsafe { temporary_after(path, 0, flags) }
}
pub unsafe extern "C" fn temporary_ends(path: *mut c_char, after: c_int) -> c_int {
    // SAFETY: as above.
    unsafe { temporary_after(path, after, 0) }
}
pub unsafe extern "C" fn temporary_folder(path: *mut c_char) -> *mut c_char {
    // SAFETY: as above.
    unsafe {
        if made(path, 0).is_ok() && make(path, 0) == 0 {
            path
        } else {
            std::ptr::null_mut()
        }
    }
}
pub unsafe extern "C" fn current(out: *mut c_char, size: size_t) -> *mut c_char {
    // SAFETY: as above.
    unsafe {
        if out.is_null() {
            return libc::strdup(c"/".as_ptr());
        }
        if size < 2 {
            fail(libc::ERANGE);
            return std::ptr::null_mut();
        }
        libc::strcpy(out, c"/".as_ptr())
    }
}

// ---- Folders ----

pub struct Folder {
    number: c_int,
    names: Vec<(String, bool)>,
    next: usize,
    entry: libc::dirent,
}
fn folder(number: c_int, path: &str) -> *mut Folder {
    let names = about("fileList", &[path], None, text_of).unwrap_or_default();
    let mut all = vec![(".".to_owned(), true), ("..".to_owned(), true)];
    all.extend(
        names
            .split('/')
            .filter(|name| !name.is_empty())
            .map(|name| {
                let (kind, name) = name.split_at(1);
                (name.to_owned(), kind == "d")
            }),
    );
    Box::into_raw(Box::new(Folder {
        number,
        names: all,
        next: 0,
        // SAFETY: zeros are right for it.
        entry: unsafe { std::mem::zeroed() },
    }))
}
pub unsafe extern "C" fn open_folder(path: Text) -> *mut Folder {
    // SAFETY: as above.
    let path = whole(-1, &unsafe { text(path) });
    match open_path(&path, libc::O_RDONLY | libc::O_DIRECTORY) {
        Ok(number) => folder(number, &path),
        Err(error) => {
            fail(error);
            std::ptr::null_mut()
        }
    }
}
pub extern "C" fn open_folder_number(number: c_int) -> *mut Folder {
    let path = opened(number).filter(|open| open.node.folder);
    let path = path.and_then(|open| lock(&open.node.path).clone());
    match path {
        Some(path) => folder(number, &path),
        None => {
            fail(libc::ENOTDIR);
            std::ptr::null_mut()
        }
    }
}
pub unsafe extern "C" fn read_folder(at: *mut Folder) -> *mut libc::dirent {
    // SAFETY: it comes from above and is not closed yet.
    let folder = unsafe { &mut *at };
    let Some((name, kind)) = folder.names.get(folder.next) else {
        return std::ptr::null_mut();
    };
    folder.next += 1;
    let entry = &mut folder.entry;
    entry.d_ino = folder.next as u64;
    entry.d_off = folder.next as i64;
    entry.d_reclen = size_of::<libc::dirent>() as u16;
    entry.d_type = if *kind { libc::DT_DIR } else { libc::DT_REG };
    entry.d_name = [0; 256];
    for (to, from) in entry.d_name.iter_mut().zip(name.bytes().take(255)) {
        *to = from as c_char;
    }
    &raw mut folder.entry
}
pub unsafe extern "C" fn read_folder_into(
    at: *mut Folder,
    entry: *mut libc::dirent,
    out: *mut *mut libc::dirent,
) -> c_int {
    // SAFETY: as above, and there is room for the answer.
    unsafe {
        let found = read_folder(at);
        if found.is_null() {
            out.write(found);
        } else {
            entry.write(*found);
            out.write(entry);
        }
    }
    0
}
pub unsafe extern "C" fn rewind_folder(at: *mut Folder) {
    // SAFETY: as above.
    unsafe { (*at).next = 0 };
}
pub unsafe extern "C" fn number_of_folder(at: *mut Folder) -> c_int {
    // SAFETY: as above.
    unsafe { (*at).number }
}
pub unsafe extern "C" fn close_folder(at: *mut Folder) -> c_int {
    // SAFETY: as above, and it is not used after this.
    close(unsafe { Box::from_raw(at) }.number)
}

// ---- Files of C ----

unsafe extern "C" fn stream_read(number: *mut c_void, to: *mut c_char, size: size_t) -> isize {
    // SAFETY: as above.
    unsafe { read(number.addr() as c_int, to.cast(), size) }
}
unsafe extern "C" fn stream_write(number: *mut c_void, from: Text, size: size_t) -> isize {
    // SAFETY: as above.
    unsafe { write(number.addr() as c_int, from.cast(), size) }
}
unsafe extern "C" fn stream_seek(number: *mut c_void, at: *mut i64, from: c_int) -> c_int {
    // SAFETY: C gives a place for the answer.
    unsafe {
        let found = seek(number.addr() as c_int, *at, from);
        *at = found;
        if found < 0 { -1 } else { 0 }
    }
}
unsafe extern "C" fn stream_close(number: *mut c_void) -> c_int {
    let number = number.addr() as c_int;
    all(|all| all.streams.retain(|_, one| *one != number));
    close(number)
}
pub unsafe extern "C" fn stream_for(number: c_int, mode: Text) -> *mut c_void {
    let how = crate::c::Cookie {
        read: Some(stream_read),
        write: Some(stream_write),
        seek: Some(stream_seek),
        close: Some(stream_close),
    };
    // SAFETY: the number is not used as a pointer.
    let file = unsafe {
        let number = std::ptr::without_provenance_mut(number as usize);
        crate::c::fopencookie(number, mode, how)
    };
    if !file.is_null() {
        all(|all| all.streams.insert(file.addr(), number));
    }
    file
}
pub unsafe extern "C" fn stream(path: Text, mode: Text) -> *mut c_void {
    // SAFETY: as above.
    let words = unsafe { text(mode) };
    let both = words.contains('+');
    let flags = match (words.chars().next(), both) {
        (Some('r'), false) => libc::O_RDONLY,
        (Some('r'), true) => libc::O_RDWR,
        (Some('w'), false) => libc::O_WRONLY | libc::O_CREAT | libc::O_TRUNC,
        (Some('w'), true) => libc::O_RDWR | libc::O_CREAT | libc::O_TRUNC,
        (Some('a'), false) => libc::O_WRONLY | libc::O_CREAT | libc::O_APPEND,
        (Some('a'), true) => libc::O_RDWR | libc::O_CREAT | libc::O_APPEND,
        _ => {
            fail(libc::EINVAL);
            return std::ptr::null_mut();
        }
    };
    let only_new = if words.contains('x') { libc::O_EXCL } else { 0 };
    // SAFETY: as above.
    unsafe {
        let number = open(path, flags | only_new);
        if number < 0 {
            return std::ptr::null_mut();
        }
        let file = stream_for(number, mode);
        if file.is_null() {
            close(number);
        }
        file
    }
}
/// A file without a name, which is gone when it is closed.
pub extern "C" fn nameless() -> *mut c_void {
    let node = Node::new(None, false, &[]).ok_or(libc::EMFILE);
    match node.and_then(|node| give(Arc::new(node), true, true, false)) {
        // SAFETY: the mode is a text.
        Ok(number) => unsafe { stream_for(number, c"w+".as_ptr()) },
        Err(error) => {
            fail(error);
            std::ptr::null_mut()
        }
    }
}
pub unsafe extern "C" fn number_of_stream(file: *mut c_void) -> c_int {
    let known = all(|all| all.streams.get(&file.addr()).copied());
    match known.or_else(|| crate::c::printer_number(file)) {
        Some(number) => number,
        // SAFETY: as above.
        None => unsafe { libc::fileno(file.cast()) },
    }
}
