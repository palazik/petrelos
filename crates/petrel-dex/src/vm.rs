// SPDX-License-Identifier: GPL-3.0-or-later
//! The machine that runs an app's code.
//!
//! All of Java and Android that an app sees is Java code as well, from `runtime/`. What it cannot do by
//! itself it asks natives for (`native/`). They are short functions that never run app code, so an app
//! never goes deeper into this program's own stack, whatever it does.
use crate::dex::{Code, Name, Program};
use crate::{Apk, BAD, Error, Picture};
use std::collections::HashMap;
use std::sync::{Arc, OnceLock, atomic};

pub(crate) mod app;
mod canvas;
mod class;
mod heap;
mod host;
mod jni;
mod letters;
mod math;
mod native;
mod path;
mod pdf;
mod raster;
mod regex;
mod run;
mod tape;
mod threads;

use class::{Class, Id, Method, Ready, Shape, flag};
use heap::{Body, Obj, Own};
use host::Host;
use math::{bits, double, float, wide};
use threads::{State, Thread};

/// Why an instruction or a native did not just end.
#[derive(Debug)]
enum Stop {
    /// Something was thrown.
    Throw(i64),
    /// This is to be thrown, with a message.
    Raise(&'static str, String),
    /// There is not enough memory.
    Full,
    /// It is done, and the thread rests.
    Wait(State),
    /// The thread rests, and then it is done once more.
    Again(State),
    /// A method is to run in its place.
    Call(u32, Vec<i64>),
    /// The initialiser of a class has to run first.
    Init(Id),
    /// This thread had its turn.
    Turn,
    /// The app cannot go on.
    Fatal(String),
}

type Out<T = i64> = std::result::Result<T, Stop>;
type Native = fn(&mut Vm, &[i64]) -> Out;

impl From<Error> for Stop {
    fn from(text: Error) -> Self {
        Self::Fatal(text)
    }
}

impl From<&str> for Stop {
    fn from(text: &str) -> Self {
        Self::Fatal(text.into())
    }
}

fn raise<T>(class: &'static str, text: impl Into<String>) -> Out<T> {
    Err(Stop::Raise(class, text.into()))
}

/// Something the app asked for with numbers that make no sense.
fn refuse<T>(text: impl Into<String>) -> Out<T> {
    raise("java/lang/IllegalArgumentException", text)
}

#[derive(Clone, Copy)]
struct Frame {
    /// The number of its code among all bodies.
    body: u32,
    method: u32,
    /// Where it goes on.
    pc: u32,
    /// Where its registers start.
    base: u32,
    /// The class that is ready when this frame ends, or 0.
    init: Id,
}

/// What the numbers in one DEX file stand for, once they were used. 0 is not known yet. Nothing here
/// is shared between real threads: the atoms only let it change while the code is being read.
struct Links {
    types: Vec<atomic::AtomicU32>,
    texts: Vec<atomic::AtomicU32>,
    fields: Vec<atomic::AtomicU64>,
    methods: Vec<atomic::AtomicU32>,
}

const EASY: atomic::Ordering = atomic::Ordering::Relaxed;

pub struct Vm {
    /// Where the first thread was found at the end of its turns, if somebody counts.
    places: Option<HashMap<Vec<u32>, u64>>,
    apk: Apk,
    program: Program,
    /// The number of the first method of each file.
    bases: Vec<usize>,
    links: Arc<Vec<Links>>,
    bodies: Arc<Vec<OnceLock<Code>>>,
    classes: Vec<Class>,
    by_name: HashMap<Name, Id>,
    methods: Vec<Method>,
    symbols: HashMap<Name, u32>,
    interned: HashMap<Box<[u16]>, u32>,
    heap: heap::Heap,
    /// Who holds an object, and how often.
    locks: HashMap<u32, (u32, u32)>,
    threads: Vec<Option<Thread>>,
    /// The thread that runs, and its frames.
    current: usize,
    frames: Vec<Frame>,
    /// Instructions: all of them, and those since the host last asked for something.
    instructions: u64,
    spent: u64,
    budget: u64,
    now: i64,
    /// Whether it is time for what was to be done later.
    ticking: bool,
    host: Host,
    jni: jni::Jni,
    /// Methods that were looked up by the class of an object: class, method, and what it has instead.
    chosen: Vec<(Id, u32, u32)>,
    /// The method whose native was called last.
    called: u32,
    /// Classes that the natives need often.
    known: Known,
}

#[derive(Default)]
struct Known {
    string: Id,
    /// Where a throwable keeps its message and the way that led to it.
    message: usize,
    cause: usize,
    trace: usize,
}

static RUNTIME: &[u8] = include_bytes!("../runtime/runtime.dex");

impl Vm {
    fn new(apk: Apk, host: Host) -> Result<Self, Error> {
        let mut program = Program::default();
        program.add(RUNTIME.to_vec())?;
        let mut names: Vec<String> = apk
            .files
            .names()
            .filter(|name| {
                name.strip_prefix("classes")
                    .and_then(|s| s.strip_suffix(".dex"))
                    .is_some_and(|s| s.bytes().all(|c| c.is_ascii_digit()))
            })
            .map(str::to_owned)
            .collect();
        names.sort_by_key(|name| (name.len(), name.clone()));
        for name in names {
            let data = apk.files.file(&name)?;
            program.add(data).map_err(|e| format!("{name}: {e}"))?;
        }
        let mut bases = vec![];
        let mut count = 0;
        let mut links = vec![];
        for file in &program.files {
            let [texts, fields, methods] = file.counts();
            bases.push(count);
            count += methods;
            links.push(Links {
                types: file.types.iter().map(|_| Default::default()).collect(),
                texts: (0..texts).map(|_| Default::default()).collect(),
                fields: (0..fields).map(|_| Default::default()).collect(),
                methods: (0..methods).map(|_| Default::default()).collect(),
            });
        }
        let mut vm = Self {
            apk,
            program,
            bases,
            links: Arc::new(links),
            bodies: Arc::new((0..count).map(|_| OnceLock::new()).collect()),
            classes: vec![],
            by_name: HashMap::new(),
            methods: vec![],
            symbols: HashMap::new(),
            interned: HashMap::new(),
            heap: heap::Heap::default(),
            locks: HashMap::new(),
            threads: vec![],
            current: 0,
            frames: vec![],
            instructions: 0,
            spent: 0,
            places: None,
            budget: 400_000_000,
            now: 0,
            ticking: false,
            host,
            jni: jni::Jni::default(),
            chosen: vec![(0, 0, 0); 1024],
            called: 0,
            known: Known::default(),
        };
        vm.heap.due = 12 << 20;
        vm.heap.objects.push(Obj {
            class: 0,
            body: Body::Nothing,
        });
        vm.first_classes();
        vm.know().map_err(|stop| vm.describe(stop))?;
        Ok(vm)
    }

    fn know(&mut self) -> Out<()> {
        self.known.string = self.class("Ljava/lang/String;")?;
        let id = self.class("Ljava/lang/Throwable;")?;
        let slot = |vm: &mut Self, name: &str, ty: &str| {
            let (class, i) = vm.field_of(id, name, ty).ok_or(BAD)?;
            Ok::<_, Stop>(vm.classes[class as usize].fields[i].slot as usize)
        };
        self.known.message = slot(self, "message", "Ljava/lang/String;")?;
        self.known.cause = slot(self, "cause", "Ljava/lang/Throwable;")?;
        self.known.trace = slot(self, "trace", "[I")?;
        Ok(())
    }

    /// What went wrong, in words.
    fn describe(&self, stop: Stop) -> String {
        match stop {
            Stop::Fatal(text) => text,
            Stop::Raise(_, text) if text.ends_with("is not supported") => text,
            Stop::Raise(class, text) if text.is_empty() => {
                class.rsplit('/').next().unwrap_or(class).into()
            }
            Stop::Raise(class, text) => {
                format!("{}: {text}", class.rsplit('/').next().unwrap_or(class))
            }
            Stop::Full => "heap limit".into(),
            Stop::Throw(id) => self.described(id),
            _ => "it stopped at a place where it cannot".into(),
        }
    }

    /// What an exception says, and what it came from. If something was missing, only that counts.
    fn described(&self, id: i64) -> String {
        let (mut all, mut at) = (self.said(id), id);
        for _ in 0..8 {
            at = match self.field(at, self.known.cause) {
                Ok(next) if next != 0 && next != at => next,
                _ => break,
            };
            let text = self.said(at);
            if text.ends_with("is not supported") || text.starts_with("This needs") {
                return text;
            }
            if !all.contains(&text) {
                all = format!("{all}, because of {text}");
            }
        }
        all
    }

    fn said(&self, id: i64) -> String {
        let Ok(o) = self.obj(id) else {
            return BAD.into();
        };
        let name = class::plain(&self.classes[o.class as usize].name);
        let text = self
            .field(id, self.known.message)
            .and_then(|id| self.text(id))
            .unwrap_or_default();
        if text.ends_with("is not supported") || text.starts_with("This needs") {
            text
        } else {
            let name = name.rsplit('.').next().unwrap_or_default().to_owned();
            if text.is_empty() {
                name
            } else {
                format!("{name}: {text}")
            }
        }
    }

    fn field(&self, id: i64, slot: usize) -> Out {
        match &self.obj(id)?.body {
            Body::Fields(fields) => Ok(*fields.get(slot).ok_or(BAD)?),
            _ => Err(BAD.into()),
        }
    }

    fn set_field(&mut self, id: i64, slot: usize, value: i64) -> Out<()> {
        match self.body(id)? {
            Body::Fields(fields) => *fields.get_mut(slot).ok_or(BAD)? = value,
            _ => return Err(BAD.into()),
        }
        Ok(())
    }

    /// The letters of a string or a builder.
    fn chars(&self, id: i64) -> Out<&[u16]> {
        match &self.obj(id)?.body {
            Body::Chars(units) => Ok(units),
            _ => Err(BAD.into()),
        }
    }

    fn text(&self, id: i64) -> Out<String> {
        if id == 0 {
            return Ok(String::new());
        }
        Ok(String::from_utf16_lossy(self.chars(id)?))
    }

    fn units(&mut self, units: Vec<u16>) -> Out {
        let class = self.known.string;
        self.add(class, Body::Chars(units)).map(i64::from)
    }

    fn string(&mut self, text: &str) -> Out {
        self.units(text.encode_utf16().collect())
    }

    fn ints(&mut self, values: Vec<i32>) -> Out {
        let class = self.class("[I")?;
        self.add(class, Body::Ints(values)).map(i64::from)
    }

    fn strings(&mut self, texts: &[impl AsRef<str>]) -> Out {
        let mut items = vec![];
        // They hang on nothing until the array is there, and nothing is collected until then.
        for text in texts {
            items.push(self.string(text.as_ref())? as u32);
        }
        let class = self.class("[Ljava/lang/String;")?;
        self.add(class, Body::Refs(items)).map(i64::from)
    }

    fn bytes(&self, id: i64) -> Out<&[i8]> {
        match &self.obj(id)?.body {
            Body::Bytes(bytes) => Ok(bytes),
            _ => Err(BAD.into()),
        }
    }

    fn numbers(&self, id: i64) -> Out<&[i32]> {
        match &self.obj(id)?.body {
            Body::Ints(values) => Ok(values),
            _ => Err(BAD.into()),
        }
    }

    /// An object that only natives look into.
    fn peer(&mut self, own: Own) -> Out {
        let class = self.class("Lpetrel/Peer;")?;
        self.add(class, Body::Own(Box::new(own))).map(i64::from)
    }

    fn own(&self, id: i64) -> Out<&Own> {
        match &self.obj(id)?.body {
            Body::Own(own) => Ok(own),
            _ => Err(BAD.into()),
        }
    }

    fn own_mut(&mut self, id: i64) -> Out<&mut Own> {
        match self.body(id)? {
            Body::Own(own) => Ok(own),
            _ => Err(BAD.into()),
        }
    }

    /// Makes an exception, without running its code.
    fn exception(&mut self, class: &str, text: &str) -> Out {
        let class = self.class(&format!("L{class};"))?;
        let id = self.new_object(class)?;
        if !text.is_empty() {
            let text = self.string(text)?;
            self.set_field(id, self.known.message, text)?;
        }
        let trace = self.trace()?;
        self.set_field(id, self.known.trace, trace)?;
        Ok(id)
    }

    /// The methods that are running, as pairs of a method and a place in it, the last one first.
    fn trace(&mut self) -> Out {
        let frames = std::mem::take(&mut self.frames);
        let out = self.trace_of(&frames);
        self.frames = frames;
        out
    }

    /// The methods in these frames, as pairs of a method and a place in it.
    fn trace_of(&mut self, frames: &[Frame]) -> Out {
        let places = frames
            .iter()
            .rev()
            .take(48)
            .flat_map(|f| [f.method as i32, f.pc as i32])
            .collect();
        self.ints(places)
    }
}
