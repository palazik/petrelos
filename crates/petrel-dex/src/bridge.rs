// SPDX-License-Identifier: GPL-3.0-or-later
//! The line between this machine and an app's own libraries. Those are code for the processor, which
//! this crate cannot run: whoever can implements [`Bridge`]. Each Java thread has a partner there, and
//! the two never work at the same time. The partner asks for what the functions of JNI need. It knows
//! where the numbers of arrays are, and as on Android it is up to an app that no other thread of its
//! own uses them in the same moment.
use std::time::Duration;

/// A reference as libraries see it: 0 for nothing. The lowest three bits say of which kind it is.
pub type Handle = u64;

/// What a library may ask. Names and shapes are those of DEX files.
#[derive(Debug)]
pub enum Ask {
    /// The function that was started has come back, with this.
    Done(u64),
    Class(String),
    Above(Handle),
    Assignable(Handle, Handle),
    ClassOf(Handle),
    IsInstance(Handle, Handle),
    Same(Handle, Handle),
    Method {
        class: Handle,
        name: String,
        shape: String,
        fixed: bool,
    },
    Field {
        class: Handle,
        name: String,
        shape: String,
        fixed: bool,
    },
    /// The method or field of an object from `java.lang.reflect`, and back.
    FromReflected(Handle),
    Reflected {
        class: Handle,
        id: u64,
        field: bool,
        fixed: bool,
    },
    /// What a method takes and gives.
    ShapeOf(u64),
    /// Calls a method, of the class of the object if `chosen`. The object is nothing for static ones.
    Call {
        object: Handle,
        method: u64,
        chosen: bool,
        args: Vec<u64>,
    },
    /// Makes an object, and runs a constructor if there is one.
    New {
        class: Handle,
        method: Option<u64>,
        args: Vec<u64>,
    },
    Get {
        object: Handle,
        field: u64,
    },
    Set {
        object: Handle,
        field: u64,
        value: u64,
    },
    Text(Vec<u16>),
    Units(Handle),
    Length(Handle),
    /// An array of a primitive kind, by its letter.
    Array(u8, usize),
    Objects {
        class: Handle,
        length: usize,
        first: Handle,
    },
    Item(Handle, usize),
    SetItem(Handle, usize, Handle),
    /// Where the numbers of an array are in memory, and how many. They stay there as long as the array.
    Place(Handle),
    Throw(Handle),
    ThrowNew(Handle, String),
    Thrown,
    Clear,
    Describe,
    /// The library gives up.
    Fatal(String),
    /// Another reference to the same.
    Local(Handle),
    Keep(Handle),
    KeepWeak(Handle),
    Forget(Handle),
    Push,
    Pop(Handle),
    Enter(Handle),
    Leave(Handle),
    /// Which function a native method is.
    Register {
        class: Handle,
        name: String,
        shape: String,
        code: u64,
    },
    Unregister(Handle),
    Buffer {
        address: u64,
        length: u64,
    },
    /// The same for a buffer that is made for this.
    BufferPlace(Handle),
    /// Something that only a class of ours can do: a static method of `petrel.Jni`.
    Ours(&'static str, Vec<Handle>),
    /// A file of the package.
    File(String),
    Files(String),
    Log(u8, String, String),
    /// The same, when nobody waits for an answer.
    Said(u8, String, String),
    /// A thread of the library does not want to talk any more.
    Gone,
}

#[derive(Debug, Default)]
pub enum Answer {
    #[default]
    Nothing,
    Value(u64),
    Text(String),
    Units(Vec<u16>),
    Bytes(Vec<u8>),
    /// An address, and how many things are there.
    Place(u64, usize),
}

#[derive(Debug, Default)]
pub struct Reply {
    pub answer: Answer,
    /// Whether an exception is on its way.
    pub thrown: bool,
}

/// A function of a library that is to run now.
#[derive(Debug)]
pub enum Start {
    /// A native method.
    Method {
        code: u64,
        /// The object or class and then the arguments, each in one word.
        args: Vec<u64>,
        /// Their kinds as in a shape, the object first, and behind them that of the result.
        kinds: Vec<u8>,
    },
    /// One without arguments or result.
    Plain(u64),
    /// `JNI_OnLoad`.
    Load(u64),
}

/// The kinds of the arguments in a shape and of its result: one letter for each.
pub fn kinds(shape: &str) -> Vec<u8> {
    let mut out = vec![];
    let mut bytes = shape.bytes().skip(1);
    while let Some(b) = bytes.next() {
        match b {
            b')' => continue,
            b'[' => {
                let mut part = b'[';
                while part == b'[' {
                    part = bytes.next().unwrap_or(0);
                }
                if part == b'L' {
                    let _ = bytes.find(|&b| b == b';');
                }
                out.push(b'L');
            }
            b'L' => {
                let _ = bytes.find(|&b| b == b';');
                out.push(b'L');
            }
            b => out.push(b),
        }
    }
    out
}

pub trait Bridge: Send {
    /// Makes a library ready whose file has this name. Its first function, if it wants one to be called,
    /// is `JNI_OnLoad`. `Ok(None)` if that happened before.
    fn load(&mut self, name: &str) -> Result<Option<u64>, String>;
    /// Runs what a library does before anything else. It is a function without arguments.
    fn first(&mut self, name: &str) -> Vec<u64>;
    fn find(&mut self, symbol: &str) -> Option<u64>;
    /// Lets the partner of a thread run a function.
    fn start(&mut self, thread: u64, start: Start);
    /// What the partner wants, if it says so within this time.
    fn ask(&mut self, thread: u64, wait: Duration) -> Option<Ask>;
    /// Whether the partner has said something since then.
    fn ready(&self, thread: u64) -> bool;
    /// Whether whoever runs the app is woken when a partner says something, or a new guest comes. If
    /// not, the machine looks from time to time.
    fn wakes(&self) -> bool;
    fn reply(&mut self, thread: u64, reply: Reply);
    /// A thread ended, and with it its partner.
    fn end(&mut self, thread: u64);
    /// Threads that a library has made itself and that want to talk to Java: their numbers and names.
    fn guests(&mut self) -> Vec<(u64, String)>;
    /// Memory that a library has given to Java as a buffer. It has to know that it is its own.
    fn peek(&mut self, address: u64, out: &mut [u8]);
    fn poke(&mut self, address: u64, bytes: &[u8]);
}

#[test]
fn shapes_have_one_letter_for_each_thing() {
    assert_eq!(kinds("(I[[JLa/B;[La/C;D)Z"), b"ILLLDZ");
    assert_eq!(kinds("()V"), b"V");
}
