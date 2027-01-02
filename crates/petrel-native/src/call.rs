// SPDX-License-Identifier: GPL-3.0-or-later
//! How functions are called on this processor when only their kinds are known at run time, and how
//! functions that take any number of things find them.

/// What goes into the registers and onto the stack.
#[derive(Default)]
struct Places {
    whole: Vec<u64>,
    broken: Vec<u64>,
    stack: Vec<u64>,
}

/// Registers for whole numbers, besides the one for the environment.
#[cfg(target_arch = "aarch64")]
const WHOLE: usize = 8;
#[cfg(target_arch = "x86_64")]
const WHOLE: usize = 6;

/// Calls a function with arguments of these kinds, as letters of a shape.
///
/// # Safety
/// The code has to be a function that takes exactly this.
pub unsafe fn call(code: u64, args: &[u64], kinds: &[u8]) -> u64 {
    let mut places = Places::default();
    for (&arg, &kind) in args.iter().zip(kinds) {
        let broken = matches!(kind, b'F' | b'D');
        let (registers, most) = if broken {
            (&mut places.broken, 8)
        } else {
            (&mut places.whole, WHOLE)
        };
        if registers.len() < most {
            registers.push(arg);
        } else {
            places.stack.push(arg);
        }
    }
    places.whole.resize(WHOLE, 0);
    places.broken.resize(8, 0);
    let mut out = [0_u64; 2];
    // SAFETY: the lists have as many numbers as `enter` reads, and the caller vouches for the code.
    unsafe {
        enter(
            code,
            places.whole.as_ptr(),
            places.broken.as_ptr(),
            places.stack.as_ptr(),
            places.stack.len(),
            out.as_mut_ptr(),
        );
    }
    out[usize::from(matches!(kinds.last(), Some(b'F' | b'D')))]
}

#[cfg(target_arch = "aarch64")]
#[unsafe(naked)]
unsafe extern "C" fn enter(
    code: u64,
    whole: *const u64,
    broken: *const u64,
    stack: *const u64,
    count: usize,
    out: *mut u64,
) {
    std::arch::naked_asm!(
        "stp x29, x30, [sp, #-32]!",
        "mov x29, sp",
        "str x19, [sp, #16]",
        "mov x19, x5",
        "mov x16, x0",
        "mov x9, x1",
        "mov x10, x2",
        "add x12, x4, #1",
        "and x12, x12, #~1",
        "sub sp, sp, x12, lsl #3",
        "mov x13, #0",
        "1: cmp x13, x4",
        "b.eq 2f",
        "ldr x14, [x3, x13, lsl #3]",
        "str x14, [sp, x13, lsl #3]",
        "add x13, x13, #1",
        "b 1b",
        "2: ldp d0, d1, [x10]",
        "ldp d2, d3, [x10, #16]",
        "ldp d4, d5, [x10, #32]",
        "ldp d6, d7, [x10, #48]",
        "ldp x0, x1, [x9]",
        "ldp x2, x3, [x9, #16]",
        "ldp x4, x5, [x9, #32]",
        "ldp x6, x7, [x9, #48]",
        "blr x16",
        "str x0, [x19]",
        "str d0, [x19, #8]",
        "mov sp, x29",
        "ldr x19, [sp, #16]",
        "ldp x29, x30, [sp], #32",
        "ret",
    );
}

#[cfg(target_arch = "x86_64")]
#[unsafe(naked)]
unsafe extern "C" fn enter(
    code: u64,
    whole: *const u64,
    broken: *const u64,
    stack: *const u64,
    count: usize,
    out: *mut u64,
) {
    std::arch::naked_asm!(
        "push rbp",
        "mov rbp, rsp",
        "push rbx",
        "sub rsp, 8",
        "mov rbx, r9",
        "mov r11, rdi",
        "mov r10, rsi",
        "lea rax, [r8 + 1]",
        "and rax, -2",
        "shl rax, 3",
        "sub rsp, rax",
        "xor eax, eax",
        "2: cmp rax, r8",
        "je 3f",
        "mov r9, [rcx + rax*8]",
        "mov [rsp + rax*8], r9",
        "inc rax",
        "jmp 2b",
        "3: movsd xmm0, [rdx]",
        "movsd xmm1, [rdx + 8]",
        "movsd xmm2, [rdx + 16]",
        "movsd xmm3, [rdx + 24]",
        "movsd xmm4, [rdx + 32]",
        "movsd xmm5, [rdx + 40]",
        "movsd xmm6, [rdx + 48]",
        "movsd xmm7, [rdx + 56]",
        "mov rdi, [r10]",
        "mov rsi, [r10 + 8]",
        "mov rdx, [r10 + 16]",
        "mov rcx, [r10 + 24]",
        "mov r8, [r10 + 32]",
        "mov r9, [r10 + 40]",
        "mov eax, 8",
        "call r11",
        "mov [rbx], rax",
        "movsd [rbx + 8], xmm0",
        "lea rsp, [rbp - 8]",
        "pop rbx",
        "pop rbp",
        "ret",
    );
}

/// What C calls `va_list`: where the next argument of a function with any number of them is. Both
/// processors give functions a pointer to it.
#[cfg(target_arch = "aarch64")]
#[repr(C)]
#[derive(Clone)]
pub struct List {
    stack: *const u64,
    whole: *const u8,
    broken: *const u8,
    whole_left: i32,
    broken_left: i32,
}

#[cfg(target_arch = "aarch64")]
impl List {
    /// # Safety
    /// This has to be the list of a call that is under way, with another argument of this kind.
    pub unsafe fn next(&mut self, broken: bool) -> u64 {
        let (end, left, step) = if broken {
            (self.broken, &mut self.broken_left, 16)
        } else {
            (self.whole, &mut self.whole_left, 8)
        };
        // SAFETY: the processor's rules say where it is, and the caller that it is there.
        unsafe {
            if *left < 0 {
                let at = end.offset(*left as isize);
                *left += step;
                at.cast::<u64>().read()
            } else {
                let at = self.stack;
                self.stack = at.add(1);
                at.read()
            }
        }
    }
}

#[cfg(target_arch = "x86_64")]
#[repr(C)]
#[derive(Clone)]
pub struct List {
    whole_at: u32,
    broken_at: u32,
    stack: *const u64,
    registers: *const u8,
}

#[cfg(target_arch = "x86_64")]
impl List {
    /// # Safety
    /// This has to be the list of a call that is under way, with another argument of this kind.
    pub unsafe fn next(&mut self, broken: bool) -> u64 {
        let (at, step, end) = if broken {
            (&mut self.broken_at, 16, 176)
        } else {
            (&mut self.whole_at, 8, 48)
        };
        // SAFETY: the processor's rules say where it is, and the caller that it is there.
        unsafe {
            if *at < end {
                let place = self.registers.add(*at as usize);
                *at += step;
                place.cast::<u64>().read()
            } else {
                let place = self.stack;
                self.stack = place.add(1);
                place.read()
            }
        }
    }
}

/// Makes a function that takes any number of things behind a few, and gives them as a list to another
/// one. Rust cannot write such functions yet.
#[cfg(target_arch = "aarch64")]
macro_rules! any {
    ($(#[$note:meta])* $name:ident, $fixed:literal, $to:path) => {
        $(#[$note])*
        #[unsafe(naked)]
        pub extern "C" fn $name() {
            std::arch::naked_asm!(
                "sub sp, sp, #240",
                "stp x29, x30, [sp]",
                "mov x29, sp",
                "stp x0, x1, [sp, #48]",
                "stp x2, x3, [sp, #64]",
                "stp x4, x5, [sp, #80]",
                "stp x6, x7, [sp, #96]",
                "stp q0, q1, [sp, #112]",
                "stp q2, q3, [sp, #144]",
                "stp q4, q5, [sp, #176]",
                "stp q6, q7, [sp, #208]",
                "add x9, sp, #240",
                "add x10, sp, #112",
                "str x9, [sp, #16]",
                "stp x10, x9, [sp, #24]",
                concat!("mov w9, #-((8 - ", $fixed, ") * 8)"),
                "mov w10, #-128",
                "stp w9, w10, [sp, #40]",
                concat!("add x", $fixed, ", sp, #16"),
                "bl {to}",
                "ldp x29, x30, [sp]",
                "add sp, sp, #240",
                "ret",
                to = sym $to,
            );
        }
    };
}

#[cfg(target_arch = "x86_64")]
macro_rules! any {
    ($(#[$note:meta])* $name:ident, $fixed:tt, $to:path) => {
        $(#[$note])*
        #[unsafe(naked)]
        pub extern "C" fn $name() {
            std::arch::naked_asm!(
                "sub rsp, 216",
                "mov [rsp + 32], rdi",
                "mov [rsp + 40], rsi",
                "mov [rsp + 48], rdx",
                "mov [rsp + 56], rcx",
                "mov [rsp + 64], r8",
                "mov [rsp + 72], r9",
                "movaps [rsp + 80], xmm0",
                "movaps [rsp + 96], xmm1",
                "movaps [rsp + 112], xmm2",
                "movaps [rsp + 128], xmm3",
                "movaps [rsp + 144], xmm4",
                "movaps [rsp + 160], xmm5",
                "movaps [rsp + 176], xmm6",
                "movaps [rsp + 192], xmm7",
                concat!("mov dword ptr [rsp], ", $fixed, " * 8"),
                "mov dword ptr [rsp + 4], 48",
                "lea rax, [rsp + 224]",
                "mov [rsp + 8], rax",
                "lea rax, [rsp + 32]",
                "mov [rsp + 16], rax",
                $crate::call::register!($fixed),
                "call {to}",
                "add rsp, 216",
                "ret",
                to = sym $to,
            );
        }
    };
}

#[cfg(target_arch = "x86_64")]
macro_rules! register {
    (1) => {
        "mov rsi, rsp"
    };
    (2) => {
        "mov rdx, rsp"
    };
    (3) => {
        "mov rcx, rsp"
    };
    (4) => {
        "mov r8, rsp"
    };
    (5) => {
        "mov r9, rsp"
    };
}

pub(crate) use any;
#[cfg(target_arch = "x86_64")]
pub(crate) use register;

#[cfg(test)]
mod tests {
    use super::*;

    extern "C" fn many(
        a: i32,
        x: f32,
        b: i64,
        y: f64,
        c: u8,
        d: i32,
        e: i32,
        f: i32,
        g: i32,
        h: i32,
        i: i64,
        z: f32,
    ) -> f64 {
        f64::from(a)
            + f64::from(x)
            + b as f64
            + y
            + f64::from(c)
            + f64::from(d * 10 + e * 100 + f * 1000 + g * 10_000 + h * 100_000)
            + i as f64
            + f64::from(z)
    }

    #[test]
    fn functions_get_what_they_take() {
        let mut args: Vec<u64> = [1, 0, 2, 0, 3, 4, 5, 6, 7, 8, 1_000_000, 0].to_vec();
        args[1] = 0.5_f32.to_bits().into();
        args[3] = 0.25_f64.to_bits();
        args[11] = 0.125_f32.to_bits().into();
        // SAFETY: the kinds are those of the function.
        let out = unsafe { call(many as *const () as u64, &args, b"IFJDZIIIIIJFD") };
        assert_eq!(f64::from_bits(out), 1_876_546.875);
    }

    extern "C" fn sum(kinds: *const libc::c_char, list: &mut List) -> f64 {
        // SAFETY: the test gives a text, and as many arguments as it has letters.
        unsafe {
            let kinds = std::ffi::CStr::from_ptr(kinds).to_bytes();
            let next = kinds.iter().map(|&kind| match list.next(kind == b'D') {
                word if kind == b'D' => f64::from_bits(word),
                word => f64::from(word as i32),
            });
            next.enumerate().map(|(i, v)| (i + 1) as f64 * v).sum()
        }
    }
    any!(sums, 1, sum);

    #[test]
    fn any_number_of_things_is_found() {
        // SAFETY: this is how C sees the function.
        let sums: unsafe extern "C" fn(*const libc::c_char, ...) -> f64 =
            unsafe { std::mem::transmute(sums as *const ()) };
        let mut expected = 0.0;
        for i in 1..=24 {
            expected += f64::from(i * i);
        }
        // SAFETY: there are as many things as letters.
        let out = unsafe {
            sums(
                c"IDIDIDIDIDIDIDIDIDIDIDID".as_ptr(),
                1,
                2.0,
                3,
                4.0,
                5,
                6.0,
                7,
                8.0,
                9,
                10.0,
                11,
                12.0,
                13,
                14.0,
                15,
                16.0,
                17,
                18.0,
                19,
                20.0,
                21,
                22.0,
                23,
                24.0,
            )
        };
        assert_eq!(out, expected);
    }
}
