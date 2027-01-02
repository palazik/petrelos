// SPDX-License-Identifier: GPL-3.0-or-later
//! Gives up everything a process could do, for good. If one step fails, the app does not run.
//!
//! This is done in two steps. [`lock`] comes first of all. After it the process can only read its
//! messages, compute, and lay out the libraries of an app in its memory, of which nothing runs yet.
//! [`seal`] takes that last thing away before anything of the app runs: from then on no memory becomes
//! code. An app with libraries may have threads besides, as those need them.

use std::os::fd::RawFd;
use std::path::Path;

use rustix::process::{Resource, Rlimit, Signal, chroot, getuid, setrlimit};
use rustix::thread::{
    CapabilitySet, CapabilitySets, UnshareFlags, set_capabilities, set_no_new_privs,
    set_thread_gid, set_thread_groups, set_thread_uid, unshare_unsafe,
};
use rustix::{fs, io, process};

/// The user that owns nothing.
const NOBODY: u32 = 65534;
/// An app's code, its pictures and its 192 MB of memory, several times over.
const MEMORY: u64 = 1 << 30;
/// The same with libraries, which have memory of their own and a stack for each thread.
const MEMORY_WITH_LIBRARIES: u64 = 4 << 30;
/// What an app with libraries may have open: nothing but pipes and the like.
const OPEN: u64 = 64;
/// How large a file may be that is only memory.
const FILE: u64 = 256 << 20;
/// All apps are the same user for the kernel, and it counts the threads of all of them together.
const THREADS: u64 = 4096;

type Step = Result<(), String>;

/// Locks the process in, with an empty folder as all of its files. Only what is open on 0, 1 and 2
/// stays open.
pub fn lock(empty: &Path) -> Step {
    let step = |name: &'static str| move |error: io::Errno| format!("{name}: {error}");
    close_others().map_err(|error| format!("open files: {error}"))?;
    set_no_new_privs(true).map_err(step("new rights"))?;
    limit(&[
        (Resource::As, MEMORY_WITH_LIBRARIES),
        (Resource::Core, 0),
        (Resource::Fsize, FILE),
        (Resource::Nofile, OPEN),
        (Resource::Nproc, THREADS),
    ])?;
    let root = getuid().is_root();
    // Somebody without rights gets them here in a world of their own, and gives them up below.
    let own = if root {
        UnshareFlags::empty()
    } else {
        UnshareFlags::NEWUSER
    };
    let flags = own | UnshareFlags::NEWNET | UnshareFlags::NEWNS;
    // SAFETY: none of these unshares the table of open files, which is what can go wrong.
    unsafe { unshare_unsafe(flags) }.map_err(step("a world of its own"))?;
    // SAFETY: as above.
    match unsafe { unshare_unsafe(UnshareFlags::NEWIPC) } {
        // The phone's kernel is built without what this would separate: System V's shared memory and
        // POSIX message queues. The filter below forbids them everywhere.
        Ok(()) | Err(io::Errno::INVAL) => {}
        Err(error) => return Err(step("messages of its own")(error)),
    }
    let inside = fs::Dir::read_from(
        fs::open(empty, fs::OFlags::DIRECTORY, fs::Mode::empty()).map_err(step("empty folder"))?,
    )
    .map_err(step("empty folder"))?;
    if inside
        .flatten()
        .any(|entry| !matches!(entry.file_name().to_bytes(), b"." | b".."))
    {
        return Err("the empty folder is not empty".to_owned());
    }
    chroot(empty).map_err(step("files"))?;
    process::chdir("/").map_err(step("files"))?;
    if root {
        set_thread_groups(&[]).map_err(step("groups"))?;
        set_thread_gid(rustix::fs::Gid::from_raw(NOBODY)).map_err(step("group"))?;
        set_thread_uid(rustix::fs::Uid::from_raw(NOBODY)).map_err(step("user"))?;
    }
    let none = CapabilitySets {
        effective: CapabilitySet::empty(),
        permitted: CapabilitySet::empty(),
        inheritable: CapabilitySet::empty(),
    };
    set_capabilities(None, none).map_err(step("rights"))?;
    process::set_parent_process_death_signal(Some(Signal::KILL)).map_err(step("end"))?;
    filter(&first()).map_err(|error| format!("system calls: {error}"))
}

/// The second step, after which an app may run.
pub fn seal(libraries: bool) -> Step {
    if !libraries {
        limit(&[
            (Resource::As, MEMORY),
            (Resource::Fsize, 0),
            (Resource::Nofile, 8),
            (Resource::Nproc, 0),
        ])?;
    }
    filter(&second(libraries)).map_err(|error| format!("system calls: {error}"))
}

fn limit(all: &[(Resource, u64)]) -> Step {
    for &(resource, most) in all {
        let limit = Rlimit {
            current: Some(most),
            maximum: Some(most),
        };
        setrlimit(resource, limit).map_err(|error| format!("limits: {error}"))?;
    }
    Ok(())
}

/// Whoever started this may have left something open.
fn close_others() -> std::io::Result<()> {
    let mut open: Vec<RawFd> = Vec::new();
    for entry in std::fs::read_dir("/proc/self/fd")? {
        let number = entry?.file_name().to_string_lossy().parse();
        open.extend(number.ok().filter(|&number: &RawFd| number > 2));
    }
    for number in open {
        // SAFETY: nothing in this process uses any of them: it has only just begun. The one that
        // listed them is closed already, and closing it again does nothing.
        unsafe { libc::close(number) };
    }
    Ok(())
}

#[cfg(target_arch = "aarch64")]
const MACHINE: u32 = 0xC000_00B7;
#[cfg(target_arch = "x86_64")]
const MACHINE: u32 = 0xC000_003E;

/// All that an app's process may ask of the kernel.
const CALLS: [libc::c_long; 21] = [
    libc::SYS_read,
    libc::SYS_write,
    libc::SYS_writev,
    libc::SYS_ppoll,
    libc::SYS_munmap,
    libc::SYS_mremap,
    libc::SYS_madvise,
    libc::SYS_brk,
    libc::SYS_futex,
    libc::SYS_clock_gettime,
    libc::SYS_exit,
    libc::SYS_exit_group,
    libc::SYS_rt_sigreturn,
    libc::SYS_rt_sigprocmask,
    libc::SYS_rt_sigaction,
    libc::SYS_sigaltstack,
    libc::SYS_getrandom,
    libc::SYS_restart_syscall,
    libc::SYS_getpid,
    libc::SYS_gettid,
    libc::SYS_sched_yield,
];
/// For memory. What it is for is the third argument of both.
const MEMORY_CALLS: [libc::c_long; 2] = [libc::SYS_mmap, libc::SYS_mprotect];
/// What only the first step leaves: to take the second one, and to see how many processors there are.
const FIRST_CALLS: [libc::c_long; 3] = [
    libc::SYS_prlimit64,
    libc::SYS_sched_getaffinity,
    libc::SYS_eventfd2,
];
/// What libraries need besides: to rest, to have threads, and to wait for several things at once.
const LIBRARY_CALLS: [libc::c_long; 33] = [
    libc::SYS_nanosleep,
    libc::SYS_clock_nanosleep,
    libc::SYS_clock_getres,
    libc::SYS_gettimeofday,
    libc::SYS_sched_getaffinity,
    libc::SYS_set_robust_list,
    libc::SYS_set_tid_address,
    libc::SYS_rseq,
    libc::SYS_readv,
    libc::SYS_close,
    libc::SYS_pipe2,
    libc::SYS_eventfd2,
    libc::SYS_epoll_create1,
    libc::SYS_epoll_ctl,
    libc::SYS_epoll_pwait,
    libc::SYS_uname,
    // Files that are only memory.
    libc::SYS_memfd_create,
    libc::SYS_dup,
    libc::SYS_dup3,
    libc::SYS_lseek,
    libc::SYS_pread64,
    libc::SYS_pwrite64,
    libc::SYS_ftruncate,
    libc::SYS_fstat,
    libc::SYS_newfstatat,
    libc::SYS_fsync,
    libc::SYS_msync,
    libc::SYS_flock,
    libc::SYS_timerfd_create,
    libc::SYS_timerfd_settime,
    libc::SYS_timerfd_gettime,
    libc::SYS_getrusage,
    libc::SYS_getcpu,
];

/// The kernel's little language for filters, as in linux/bpf_common.h.
mod code {
    /// Reads a word of the call: its number at 0, the machine at 4, and arguments from 16 on.
    pub const READ: u16 = 0x20;
    pub const IS: u16 = 0x15;
    pub const HAS: u16 = 0x45;
    pub const OVER: u16 = 0x25;
    pub const RETURN: u16 = 0x06;
}

const fn line(code: u16, jt: u8, jf: u8, k: u32) -> libc::sock_filter {
    libc::sock_filter { code, jt, jf, k }
}
const ALLOW: libc::sock_filter = line(code::RETURN, 0, 0, libc::SECCOMP_RET_ALLOW);
const fn refuse(error: i32) -> libc::sock_filter {
    line(code::RETURN, 0, 0, libc::SECCOMP_RET_ERRNO | error as u32)
}

/// The beginning of each filter: other machines' calls are none of ours, and these are allowed.
fn program(calls: &[libc::c_long]) -> Vec<libc::sock_filter> {
    let mut lines = vec![
        line(code::READ, 0, 0, 4),
        line(code::IS, 1, 0, MACHINE),
        line(code::RETURN, 0, 0, libc::SECCOMP_RET_KILL_PROCESS),
        line(code::READ, 0, 0, 0),
    ];
    for call in CALLS.iter().chain(calls) {
        lines.extend([line(code::IS, 0, 1, *call as u32), ALLOW]);
    }
    lines
}

/// Before anything of an app runs.
fn first() -> Vec<libc::sock_filter> {
    let mut lines = program(&[&FIRST_CALLS[..], &MEMORY_CALLS[..]].concat());
    lines.extend([
        line(code::IS, 0, 4, libc::SYS_prctl as u32),
        line(code::READ, 0, 0, 16),
        line(code::IS, 0, 1, libc::PR_SET_SECCOMP as u32),
        ALLOW,
        refuse(libc::EPERM),
    ]);
    // What the second step allows has to be allowed here as well. Both are asked each time.
    lines.extend(threads());
    for call in LIBRARY_CALLS {
        lines.extend([line(code::IS, 0, 1, call as u32), ALLOW]);
    }
    lines.push(refuse(libc::EPERM));
    lines
}

/// While the app runs.
fn second(libraries: bool) -> Vec<libc::sock_filter> {
    let mut lines = program(if libraries { &LIBRARY_CALLS } else { &[] });
    for call in MEMORY_CALLS {
        lines.extend([
            line(code::IS, 0, 4, call as u32),
            line(code::READ, 0, 0, 16 + 2 * 8), // what the memory is for
            line(code::HAS, 1, 0, libc::PROT_EXEC as u32),
            ALLOW,
            refuse(libc::EPERM),
        ]);
    }
    if libraries {
        lines.extend(threads());
    }
    lines.push(refuse(libc::EPERM));
    lines
}

/// Threads, but no processes, and signals to this process only. Of what can be done with something
/// open, only the first eight things and one more: the next ones send signals to others.
fn threads() -> Vec<libc::sock_filter> {
    vec![
        line(code::IS, 0, 4, libc::SYS_clone as u32),
        line(code::READ, 0, 0, 16),
        line(code::HAS, 0, 1, libc::CLONE_THREAD as u32),
        ALLOW,
        refuse(libc::EPERM),
        // The newer call hides what it wants behind a pointer. Without it the older one is used.
        line(code::IS, 0, 1, libc::SYS_clone3 as u32),
        refuse(libc::ENOSYS),
        line(code::IS, 0, 5, libc::SYS_fcntl as u32),
        line(code::READ, 0, 0, 16 + 8),
        line(code::IS, 1, 0, libc::F_DUPFD_CLOEXEC as u32),
        line(code::OVER, 1, 0, libc::F_SETLKW as u32),
        ALLOW,
        refuse(libc::EPERM),
        line(code::IS, 0, 4, libc::SYS_tgkill as u32),
        line(code::READ, 0, 0, 16),
        line(code::IS, 0, 1, std::process::id()),
        ALLOW,
        refuse(libc::EPERM),
    ]
}

fn filter(lines: &[libc::sock_filter]) -> std::io::Result<()> {
    let program = libc::sock_fprog {
        len: lines.len() as u16,
        filter: lines.as_ptr().cast_mut(),
    };
    // SAFETY: the kernel copies the program, which lives until the call returns.
    let done = unsafe {
        libc::prctl(
            libc::PR_SET_SECCOMP,
            libc::SECCOMP_MODE_FILTER as libc::c_ulong,
            &raw const program,
        )
    };
    if done == 0 {
        Ok(())
    } else {
        Err(std::io::Error::last_os_error())
    }
}

/// Tries everything that must not work, and returns what did.
pub fn escapes() -> Vec<&'static str> {
    // SAFETY: the calls get no memory of ours but texts that end with a zero, and whatever they
    // return is not used.
    unsafe {
        let path = c"/";
        let memory = |rights| {
            let flags = libc::MAP_PRIVATE | libc::MAP_ANONYMOUS;
            libc::mmap(std::ptr::null_mut(), 4096, rights, flags, -1, 0)
        };
        let code = libc::PROT_READ | libc::PROT_EXEC;
        let ours = memory(libc::PROT_READ);
        let tries = [
            (
                "reads folders",
                libc::open(path.as_ptr(), libc::O_RDONLY) >= 0,
            ),
            (
                "opens a socket",
                libc::socket(libc::AF_INET, libc::SOCK_STREAM, 0) >= 0,
            ),
            ("starts a process", libc::fork() >= 0),
            (
                "runs a program",
                libc::execv(path.as_ptr(), std::ptr::null()) != -1,
            ),
            ("makes memory into code", memory(code) != libc::MAP_FAILED),
            (
                "turns memory into code",
                libc::mprotect(ours, 4096, code) == 0,
            ),
            (
                "mounts",
                libc::mount(
                    path.as_ptr(),
                    path.as_ptr(),
                    path.as_ptr(),
                    0,
                    std::ptr::null(),
                ) == 0,
            ),
            ("sends signals", libc::kill(libc::getppid(), 0) == 0),
            (
                "sends signals to threads",
                libc::syscall(libc::SYS_tgkill, 1, 1, 0) == 0
                    || *libc::__errno_location() != libc::EPERM,
            ),
            (
                "opens the lock again",
                libc::prctl(libc::PR_SET_SECCOMP, 0, 0, 0, 0) == 0,
            ),
            (
                "changes what a device does",
                libc::ioctl(0, libc::TIOCGWINSZ as _, ours) == 0,
            ),
            (
                "looks into another process",
                libc::ptrace(libc::PTRACE_ATTACH, 1, 0, 0) != -1,
            ),
            ("becomes root", libc::setuid(0) == 0),
            (
                "shares memory with others",
                libc::syscall(libc::SYS_shmget, 1, 4096, libc::IPC_CREAT | 0o600) != -1,
            ),
        ];
        tries
            .into_iter()
            .filter_map(|(what, worked)| worked.then_some(what))
            .collect()
    }
}
