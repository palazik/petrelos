// SPDX-License-Identifier: GPL-3.0-or-later
//! Variables of libraries of which each thread has its own.

use std::alloc::{Layout, alloc_zeroed, dealloc};
use std::cell::RefCell;
use std::sync::Mutex;

use crate::elf::Tls;

static MODULES: Mutex<Vec<Tls>> = Mutex::new(Vec::new());

/// Android's compilers keep a number to protect the stack with at a fixed place, 40 bytes behind what
/// the processor knows a thread by. With the C library of PetrelOS that is where the variables of this
/// program begin, unless they want to be at a multiple of 64. Then nobody uses that place.
#[repr(align(64))]
struct Far(#[expect(dead_code)] u8);

thread_local! {
    static FAR: Far = const { Far(1) };
    static BLOCKS: RefCell<Blocks> = const { RefCell::new(Blocks(Vec::new())) };
}

struct Blocks(Vec<Option<(*mut u8, Layout)>>);

impl Drop for Blocks {
    fn drop(&mut self) {
        for (at, layout) in self.0.drain(..).flatten() {
            // SAFETY: it was made with this layout, and the thread that used it ends.
            unsafe { dealloc(at, layout) };
        }
    }
}

/// Keeps the place free that is written about above.
pub fn keep_apart() {
    FAR.with(|far| std::hint::black_box(&raw const *far));
}

pub fn add(tls: Tls) {
    let mut modules = MODULES.lock().unwrap_or_else(|broken| broken.into_inner());
    modules.push(tls);
}

/// Where a variable is for this thread.
fn place(number: usize, offset: usize) -> *mut u8 {
    BLOCKS.with_borrow_mut(|blocks| {
        if let Some(Some((at, _))) = blocks.0.get(number) {
            return at.wrapping_add(offset);
        }
        let modules = MODULES.lock().unwrap_or_else(|broken| broken.into_inner());
        let Some(tls) = modules.iter().find(|tls| tls.number == number) else {
            return std::ptr::null_mut();
        };
        let Ok(layout) = Layout::from_size_align(tls.size.max(1), tls.align) else {
            return std::ptr::null_mut();
        };
        // SAFETY: the size is not zero. What is copied is the library's own memory: both sizes were
        // checked when it was laid out.
        let at = unsafe {
            let at = alloc_zeroed(layout);
            if !at.is_null() {
                let image = std::ptr::with_exposed_provenance::<u8>(tls.image);
                std::ptr::copy_nonoverlapping(image, at, tls.filed);
            }
            at
        };
        if blocks.0.len() <= number {
            blocks.0.resize(number + 1, None);
        }
        blocks.0[number] = Some((at, layout));
        at.wrapping_add(offset)
    })
}

/// What libraries call to find such a variable.
pub extern "C" fn get(which: *const [usize; 2]) -> *mut u8 {
    // SAFETY: the code of a library gives the two numbers that were put there when it was connected.
    let [number, offset] = unsafe { *which };
    place(number, offset)
}

/// The same two numbers for the newer way, which the resolver gets.
pub fn descriptor(number: usize, offset: usize) -> u64 {
    std::ptr::from_ref(Box::leak(Box::new([number, offset]))).expose_provenance() as u64
}

#[cfg(target_arch = "x86_64")]
pub fn resolver() -> Option<u64> {
    None
}

#[cfg(target_arch = "aarch64")]
pub fn resolver() -> Option<u64> {
    Some(resolve as *const () as u64)
}

/// The newer way: everything but x0 stays as it was, and the result is counted from the thread.
#[cfg(target_arch = "aarch64")]
#[unsafe(naked)]
extern "C" fn resolve() {
    std::arch::naked_asm!(
        "sub sp, sp, #672",
        "stp x29, x30, [sp]",
        "mov x29, sp",
        "stp x1, x2, [sp, #16]",
        "stp x3, x4, [sp, #32]",
        "stp x5, x6, [sp, #48]",
        "stp x7, x8, [sp, #64]",
        "stp x9, x10, [sp, #80]",
        "stp x11, x12, [sp, #96]",
        "stp x13, x14, [sp, #112]",
        "stp x15, x16, [sp, #128]",
        "stp x17, x18, [sp, #144]",
        "stp q0, q1, [sp, #160]",
        "stp q2, q3, [sp, #192]",
        "stp q4, q5, [sp, #224]",
        "stp q6, q7, [sp, #256]",
        "stp q8, q9, [sp, #288]",
        "stp q10, q11, [sp, #320]",
        "stp q12, q13, [sp, #352]",
        "stp q14, q15, [sp, #384]",
        "stp q16, q17, [sp, #416]",
        "stp q18, q19, [sp, #448]",
        "stp q20, q21, [sp, #480]",
        "stp q22, q23, [sp, #512]",
        "stp q24, q25, [sp, #544]",
        "stp q26, q27, [sp, #576]",
        "stp q28, q29, [sp, #608]",
        "stp q30, q31, [sp, #640]",
        "ldr x0, [x0, #8]",
        "bl {get}",
        "mrs x1, tpidr_el0",
        "sub x0, x0, x1",
        "ldp q0, q1, [sp, #160]",
        "ldp q2, q3, [sp, #192]",
        "ldp q4, q5, [sp, #224]",
        "ldp q6, q7, [sp, #256]",
        "ldp q8, q9, [sp, #288]",
        "ldp q10, q11, [sp, #320]",
        "ldp q12, q13, [sp, #352]",
        "ldp q14, q15, [sp, #384]",
        "ldp q16, q17, [sp, #416]",
        "ldp q18, q19, [sp, #448]",
        "ldp q20, q21, [sp, #480]",
        "ldp q22, q23, [sp, #512]",
        "ldp q24, q25, [sp, #544]",
        "ldp q26, q27, [sp, #576]",
        "ldp q28, q29, [sp, #608]",
        "ldp q30, q31, [sp, #640]",
        "ldp x1, x2, [sp, #16]",
        "ldp x3, x4, [sp, #32]",
        "ldp x5, x6, [sp, #48]",
        "ldp x7, x8, [sp, #64]",
        "ldp x9, x10, [sp, #80]",
        "ldp x11, x12, [sp, #96]",
        "ldp x13, x14, [sp, #112]",
        "ldp x15, x16, [sp, #128]",
        "ldp x17, x18, [sp, #144]",
        "ldp x29, x30, [sp]",
        "add sp, sp, #672",
        "ret",
        get = sym get,
    );
}
