// SPDX-License-Identifier: GPL-3.0-or-later
//! Calls between Java and an app's own libraries. `petrel.Jni` runs a method of a library and does what
//! that asks for meanwhile; what needs no Java code is answered here.
use super::*;
use crate::bridge::{Answer, Ask, Bridge, Handle, Reply, Start, kinds};
use std::time::Duration;

/// How long the machine waits for a partner before other threads get their turn.
const PATIENCE: Duration = Duration::from_millis(2);
/// More references than this at once are a leak.
const MOST: usize = 1 << 16;

/// The kinds of references, in the lowest bits of a handle.
const LOCAL: u64 = 1;
const GLOBAL: u64 = 2;
const WEAK: u64 = 3;

#[derive(Default)]
pub(super) struct Jni {
    pub bridge: Option<Box<dyn Bridge>>,
    partners: HashMap<usize, Partner>,
    /// How many threads had a partner so far. Their numbers are never used again.
    count: u64,
    /// What libraries keep, and how often.
    kept: HashMap<u32, u32>,
    weak: Vec<u32>,
    /// The functions that were registered for native methods.
    known: HashMap<u32, u64>,
}

struct Partner {
    number: u64,
    /// The references of each call that is under way, the last one last.
    levels: Vec<Vec<u32>>,
    /// What was asked and not answered yet.
    ask: Option<Ask>,
    /// The Java code that it has called and that runs now: what comes back, and the object that is
    /// made by it if it is a constructor.
    calls: Vec<(u8, Handle)>,
    /// What the last function gave back.
    done: u64,
    thrown: i64,
}

/// What is to be done for an ask.
enum Work {
    Reply(Answer),
    Over,
    /// Java code has to run.
    Java,
}

fn text(vm: &Vm, class: Id) -> String {
    vm.classes[class as usize].name.to_string()
}

/// A name in the way of JNI: what letters cannot say in the name of a function is written out.
fn mangled(name: &str) -> String {
    let mut out = String::new();
    for unit in name.encode_utf16() {
        match u8::try_from(unit).map(char::from) {
            Ok('/' | '.') => out.push('_'),
            Ok('_') => out += "_1",
            Ok(';') => out += "_2",
            Ok('[') => out += "_3",
            Ok(c) if c.is_ascii_alphanumeric() => out.push(c),
            _ => out += &format!("_0{unit:04x}"),
        }
    }
    out
}

/// A number as Java keeps it, from a word of a library.
fn narrow(kind: u8, word: u64) -> i64 {
    match kind {
        b'Z' => i64::from(word as u8 != 0),
        b'B' => i64::from(word as i8),
        b'C' => i64::from(word as u16),
        b'S' => i64::from(word as i16),
        b'I' | b'F' => i64::from(word as i32),
        b'V' => 0,
        _ => word as i64,
    }
}

impl Jni {
    pub fn roots(&self, out: &mut Vec<i64>) {
        out.extend(self.kept.keys().map(|&id| i64::from(id)));
        for partner in self.partners.values() {
            out.extend(partner.levels.iter().flatten().map(|&id| i64::from(id)));
            out.push(partner.thrown);
        }
    }

    /// Forgets what is gone.
    pub fn sweep(&mut self, marked: &[bool]) {
        for id in &mut self.weak {
            if marked.get(*id as usize) != Some(&true) {
                *id = 0;
            }
        }
    }

    /// Whether the partner of a thread has said something.
    pub fn ready(&self, thread: usize) -> bool {
        let partner = self.partners.get(&thread);
        let ready = partner.zip(self.bridge.as_ref());
        ready.is_some_and(|(partner, bridge)| bridge.ready(partner.number))
    }

    pub fn wakes(&self) -> bool {
        self.bridge.as_ref().is_none_or(|bridge| bridge.wakes())
    }

    pub fn end(&mut self, thread: usize) {
        if let Some(partner) = self.partners.remove(&thread)
            && let Some(bridge) = &mut self.bridge
        {
            bridge.end(partner.number);
        }
    }

    fn partner(&mut self, thread: usize) -> &mut Partner {
        let count = &mut self.count;
        self.partners.entry(thread).or_insert_with(|| {
            *count += 1;
            Partner {
                number: *count,
                levels: vec![vec![]],
                ask: None,
                calls: vec![],
                done: 0,
                thrown: 0,
            }
        })
    }
}

/// A native method of an app, which one of its libraries has to bring.
pub(super) fn foreign(vm: &mut Vm, a: &[i64]) -> Out {
    let class = vm.class("Lpetrel/Jni;")?;
    vm.prepare(class)?;
    let run = vm.named_method(class, "run", "(I[J)J").ok_or(BAD)?;
    let longs = vm.class("[J")?;
    let method = i64::from(vm.called);
    let args = vm.add(longs, Body::Longs(a.to_vec()))?;
    Err(Stop::Call(run, vec![method, args.into()]))
}

pub(super) fn find(name: &str) -> Option<Native> {
    Some(match name {
        "open" => |vm, a| {
            let name = vm.text(a[0])?;
            let Some(bridge) = &mut vm.jni.bridge else {
                return raise(
                    "java/lang/UnsatisfiedLinkError",
                    format!("Native code ({name}) is not supported"),
                );
            };
            match bridge.load(&name) {
                Ok(None) => vm.longs(vec![]),
                Ok(Some(entry)) => {
                    let mut all: Vec<i64> = bridge.first(&name).iter().map(|&f| f as i64).collect();
                    all.push(entry as i64);
                    vm.longs(all)
                }
                Err(why) => raise("java/lang/UnsatisfiedLinkError", why),
            }
        },
        // A function that no method stands for: what a library does first, and JNI_OnLoad.
        "startPlain" => |vm, a| {
            let code = a[0] as u64;
            let me = vm.current;
            vm.jni.partner(me).levels.push(vec![]);
            vm.start_partner(if a[2] != 0 {
                Start::Load(code)
            } else {
                Start::Plain(code)
            })
        },
        // The object that a method holds while it runs, if it says so.
        "lock" => |vm, a| {
            let m = vm.methods.get(a[0] as usize).ok_or(BAD)?;
            let (class, flags) = (m.class, m.flags);
            if flags & 0x20 == 0 {
                return Ok(0);
            }
            if flags & flag::STATIC != 0 {
                return vm.mirror(class).map(i64::from);
            }
            Ok(vm.obj(a[1])?.body.item(0).unwrap_or(0))
        },
        "start" => |vm, a| vm.start_method(a[0] as u32, a[1]),
        "next" => |vm, _| vm.serve().map(i64::from),
        "invoke" => |vm, _| vm.invoke(),
        "answer" => |vm, a| {
            let value = vm.given_back(a[0])?;
            vm.reply(Answer::Value(value));
            Ok(0)
        },
        "fail" => |vm, a| {
            let me = vm.current;
            let partner = vm.jni.partner(me);
            partner.calls.pop();
            partner.thrown = a[0];
            vm.reply(Answer::Nothing);
            Ok(0)
        },
        "result" => |vm, a| vm.finish(a[0] as u32),
        "guest" => |vm, a| {
            let me = vm.current;
            vm.jni.partner(me).number = a[0] as u64;
            Ok(0)
        },
        "peek" => |vm, a| {
            let (from, count) = (a[3], a[4]);
            let mut out = vec![0; usize::try_from(count).map_err(|_| BAD)?];
            if let Some(bridge) = &mut vm.jni.bridge {
                bridge.peek(a[0] as u64, &mut out);
            }
            let Body::Bytes(to) = vm.body(a[2])? else {
                return Err(BAD.into());
            };
            let Some(to) = to.get_mut(from as usize..(from + count) as usize) else {
                return raise("java/lang/ArrayIndexOutOfBoundsException", "");
            };
            to.iter_mut().zip(out).for_each(|(to, v)| *to = v as i8);
            Ok(0)
        },
        "poke" => |vm, a| {
            let range = a[3] as usize..(a[3] + a[4]) as usize;
            let Some(part) = vm.bytes(a[2])?.get(range) else {
                return raise("java/lang/ArrayIndexOutOfBoundsException", "");
            };
            let part: Vec<u8> = part.iter().map(|&v| v as u8).collect();
            if let Some(bridge) = &mut vm.jni.bridge {
                bridge.poke(a[0] as u64, &part);
            }
            Ok(0)
        },
        _ => return None,
    })
}

impl Vm {
    fn longs(&mut self, values: Vec<i64>) -> Out {
        let class = self.class("[J")?;
        self.add(class, Body::Longs(values)).map(i64::from)
    }

    /// A reference to an object that lasts until the call is over.
    fn local(&mut self, id: i64) -> Out<Handle> {
        if id == 0 {
            return Ok(0);
        }
        let me = self.current;
        let partner = self.jni.partner(me);
        let level = partner.levels.last_mut().ok_or(BAD)?;
        if level.len() >= MOST {
            return Err("local reference table overflow".into());
        }
        level.push(id as u32);
        Ok((id as u64) << 3 | LOCAL)
    }

    fn held(&self, handle: Handle) -> Out<i64> {
        Ok(match handle & 7 {
            _ if handle == 0 => 0,
            LOCAL | GLOBAL => (handle >> 3) as i64,
            WEAK => self
                .jni
                .weak
                .get((handle >> 3) as usize)
                .map_or(0, |&id| id.into()),
            _ => return Err("a library used a reference that is none".into()),
        })
    }

    fn held_class(&self, handle: Handle) -> Out<Id> {
        match &self.obj(self.held(handle)?)?.body {
            Body::Class(id) => Ok(*id),
            _ => Err("a library used something as a class that is none".into()),
        }
    }

    /// Words of a library as the registers of a method.
    fn registers(&self, kinds: &[u8], words: &[u64], out: &mut Vec<i64>) -> Out<()> {
        if kinds.len() != words.len() {
            return Err("argument count".into());
        }
        for (&kind, &word) in kinds.iter().zip(words) {
            match kind {
                b'L' => out.push(self.held(word)?),
                b'J' | b'D' => out.extend([word as i64, 0]),
                _ => out.push(narrow(kind, word)),
            }
        }
        Ok(())
    }

    fn start_method(&mut self, method: u32, args: i64) -> Out {
        let m = self.methods.get(method as usize).ok_or(BAD)?;
        let (class, name, shape) = (m.class, m.name.clone(), m.shape.clone());
        let fixed = m.flags & flag::STATIC != 0;
        let code = match self.jni.known.get(&method) {
            Some(&code) => code,
            None => {
                let owner = text(self, class);
                let owner = owner.trim_start_matches('L').trim_end_matches(';');
                let short = format!("Java_{}_{}", mangled(owner), mangled(&name));
                let of = shape.split([')', '(']).nth(1).unwrap_or_default();
                let long = format!("{short}__{}", mangled(of));
                let bridge = self.jni.bridge.as_mut();
                let code = bridge.and_then(|b| b.find(&short).or_else(|| b.find(&long)));
                let Some(code) = code else {
                    let class = class::plain(owner);
                    return raise(
                        "java/lang/UnsatisfiedLinkError",
                        format!("No implementation found for {class}.{name}{shape}"),
                    );
                };
                self.jni.known.insert(method, code);
                code
            }
        };
        let Body::Longs(given) = &self.obj(args)?.body else {
            return Err(BAD.into());
        };
        let mut given = given.clone().into_iter();
        let me = self.current;
        self.jni.partner(me).levels.push(vec![]);
        let object = if fixed {
            self.mirror(class)?.into()
        } else {
            given.next().ok_or(BAD)?
        };
        let mut kinds = kinds(&shape);
        let mut args = vec![self.local(object)?];
        for &kind in &kinds[..kinds.len() - 1] {
            let word = given.next().ok_or(BAD)?;
            args.push(match kind {
                b'L' => self.local(word)?,
                b'J' | b'D' => {
                    given.next();
                    word as u64
                }
                _ => word as u64,
            });
        }
        kinds.insert(0, b'L');
        self.start_partner(Start::Method { code, args, kinds })
    }

    fn start_partner(&mut self, start: Start) -> Out {
        let me = self.current;
        let number = self.jni.partner(me).number;
        let bridge = self.jni.bridge.as_mut().ok_or(BAD)?;
        bridge.start(number, start);
        Ok(0)
    }

    /// The function is over: what it gave back, or what it threw.
    fn finish(&mut self, method: u32) -> Out {
        let me = self.current;
        let partner = self.jni.partner(me);
        let (done, thrown) = (partner.done, std::mem::take(&mut partner.thrown));
        let kind = match self.methods.get(method as usize) {
            Some(m) => kinds(&m.shape).pop().unwrap_or(b'V'),
            None => b'I',
        };
        let value = match kind {
            b'L' if thrown == 0 => self.held(done)?,
            kind => narrow(kind, done),
        };
        self.jni.partner(me).levels.pop();
        if thrown != 0 {
            return Err(Stop::Throw(thrown));
        }
        Ok(value)
    }

    fn reply(&mut self, answer: Answer) {
        let me = self.current;
        let partner = self.jni.partner(me);
        partner.ask = None;
        let (number, thrown) = (partner.number, partner.thrown != 0);
        if let Some(bridge) = &mut self.jni.bridge {
            bridge.reply(number, Reply { answer, thrown });
        }
    }

    /// What Java gave back, for the library that called it.
    fn given_back(&mut self, raw: i64) -> Out<u64> {
        let me = self.current;
        match self.jni.partner(me).calls.pop().ok_or(BAD)? {
            (b'L', _) => self.local(raw),
            (b'V', object) => Ok(object),
            _ => Ok(raw as u64),
        }
    }

    /// Answers the partner of this thread until it is done (false) or wants Java code to run (true).
    fn serve(&mut self) -> Out<bool> {
        let me = self.current;
        loop {
            if self.heap.used > self.heap.due {
                // Before a turn begins is the time to collect.
                return Err(Stop::Again(State::Ready));
            }
            let partner = self.jni.partner(me);
            let ask = match partner.ask.take() {
                Some(ask) => ask,
                None => {
                    let number = partner.number;
                    let bridge = self.jni.bridge.as_mut().ok_or(BAD)?;
                    // Only the first thread may keep the others waiting.
                    let wait = if me == 0 { PATIENCE } else { PATIENCE / 20 };
                    match bridge.ask(number, wait) {
                        Some(ask) => ask,
                        None => return Err(Stop::Again(State::Native)),
                    }
                }
            };
            self.spent += 20;
            if let Ask::Said(level, tag, text) = &ask {
                self.say(*level, tag, text);
                continue;
            }
            match self.work(&ask) {
                Ok(Work::Reply(answer)) => self.reply(answer),
                Ok(Work::Over) => return Ok(false),
                Ok(Work::Java) => {
                    self.jni.partner(me).ask = Some(ask);
                    return Ok(true);
                }
                Err(Stop::Raise(class, text)) => {
                    let thrown = self.exception(class, &text);
                    let partner = self.jni.partner(me);
                    match thrown {
                        Ok(id) => partner.thrown = id,
                        Err(stop) => {
                            partner.ask = Some(ask);
                            return Err(stop);
                        }
                    }
                    self.reply(Answer::Nothing);
                }
                Err(Stop::Throw(id)) => {
                    self.jni.partner(me).thrown = id;
                    self.reply(Answer::Nothing);
                }
                // It is done once more when there is memory, or when a class is ready.
                Err(stop) => {
                    self.jni.partner(me).ask = Some(ask);
                    return Err(stop);
                }
            }
        }
    }

    /// Runs the Java code that the partner wants.
    fn invoke(&mut self) -> Out {
        let me = self.current;
        let Some(ask) = self.jni.partner(me).ask.take() else {
            return Err(BAD.into());
        };
        match self.java_for(&ask) {
            Ok((method, args, back)) => {
                self.jni.partner(me).calls.push(back);
                Err(Stop::Call(method, args))
            }
            // It is done once more when a class is ready, or when there is memory.
            Err(stop) => {
                self.jni.partner(me).ask = Some(ask);
                Err(stop)
            }
        }
    }

    fn java_for(&mut self, ask: &Ask) -> Out<(u32, Vec<i64>, (u8, Handle))> {
        match ask {
            Ask::Call {
                object,
                method,
                chosen,
                args,
            } => {
                let mut method = self.held_method(*method)?;
                let (class, shape, flags) = {
                    let m = &self.methods[method as usize];
                    (m.class, m.shape.clone(), m.flags)
                };
                let mut registers = vec![];
                if flags & flag::STATIC == 0 {
                    let object = self.held(*object)?;
                    let own = self.obj(object)?.class;
                    if !self.is_a(own, class) {
                        return Err("a library called a method on the wrong object".into());
                    }
                    registers.push(object);
                    if *chosen {
                        method = self.chosen(object, method)?;
                    }
                }
                self.prepare(class)?;
                let mut kinds = kinds(&shape);
                let back = kinds.pop().ok_or(BAD)?;
                self.registers(&kinds, args, &mut registers)?;
                Ok((method, registers, (back, 0)))
            }
            Ask::New {
                class,
                method: Some(method),
                args,
            } => {
                let class = self.held_class(*class)?;
                self.prepare(class)?;
                let method = self.held_method(*method)?;
                let mut kinds = kinds(&self.methods[method as usize].shape);
                kinds.pop();
                let object = self.fresh(class)?;
                let mut registers = vec![object];
                self.registers(&kinds, args, &mut registers)?;
                let handle = self.local(object)?;
                Ok((method, registers, (b'V', handle)))
            }
            Ask::Ours(name, args) => {
                let class = self.class("Lpetrel/Jni;")?;
                let object = "Ljava/lang/Object;".repeat(args.len());
                let shape = format!("({object})Ljava/lang/Object;");
                let method = self.named_method(class, name, &shape).ok_or(BAD)?;
                let args: Out<Vec<i64>> = args.iter().map(|&a| self.held(a)).collect();
                Ok((method, args?, (b'L', 0)))
            }
            _ => Err(BAD.into()),
        }
    }

    fn held_method(&self, id: u64) -> Out<u32> {
        match id.checked_sub(1) {
            Some(i) if i < self.methods.len() as u64 => Ok(i as u32),
            _ => Err("a library used a method that is none".into()),
        }
    }

    /// The class and place of a field, from its number: the class above 32 bits, and one more than its place.
    fn held_field(&self, id: u64) -> Out<(Id, usize)> {
        let (class, i) = ((id >> 32) as usize, (id as u32).wrapping_sub(1) as usize);
        let known = self.classes.get(class).and_then(|c| c.fields.get(i));
        known.ok_or("a library used a field that is none")?;
        Ok((class as Id, i))
    }

    fn fresh(&mut self, class: Id) -> Out {
        if self.classes[class as usize].flags & (flag::ABSTRACT | flag::INTERFACE) != 0 {
            return raise("java/lang/InstantiationException", text(self, class));
        }
        self.new_object(class)
    }

    fn named_class(&mut self, name: &str) -> Out<Id> {
        let name = match name {
            name if name.starts_with('[') => name.to_owned(),
            name => format!("L{};", name.replace('.', "/")),
        };
        let base = name.trim_start_matches('[');
        if base.starts_with('L') && !self.has_class(base) {
            return raise(
                "java/lang/ClassNotFoundException",
                format!("Didn't find class \"{}\"", class::plain(&name)),
            );
        }
        self.class(&name)
    }

    /// Does what needs no Java code.
    fn work(&mut self, ask: &Ask) -> Out<Work> {
        let me = self.current;
        let value = |v: u64| Ok(Work::Reply(Answer::Value(v)));
        let nothing = || Ok(Work::Reply(Answer::Nothing));
        match ask {
            Ask::Done(result) => {
                self.jni.partner(me).done = *result;
                Ok(Work::Over)
            }
            Ask::Gone => Ok(Work::Over),
            Ask::Call { .. }
            | Ask::Ours(..)
            | Ask::New {
                method: Some(_), ..
            } => Ok(Work::Java),
            Ask::New { class, .. } => {
                let class = self.held_class(*class)?;
                self.prepare(class)?;
                let object = self.fresh(class)?;
                value(self.local(object)?)
            }
            Ask::Class(name) => {
                let class = self.named_class(name)?;
                let mirror = self.mirror(class)?;
                value(self.local(mirror.into())?)
            }
            Ask::Above(class) => {
                let class = self.held_class(*class)?;
                let class = &self.classes[class as usize];
                let sup = class.sup;
                if sup == 0 || class.flags & flag::INTERFACE != 0 {
                    return value(0);
                }
                let mirror = self.mirror(sup)?;
                value(self.local(mirror.into())?)
            }
            Ask::Assignable(a, b) => {
                value(self.is_a(self.held_class(*a)?, self.held_class(*b)?).into())
            }
            Ask::ClassOf(object) => {
                let class = self.obj(self.held(*object)?)?.class;
                let mirror = self.mirror(class)?;
                value(self.local(mirror.into())?)
            }
            Ask::IsInstance(object, class) => {
                let object = self.held(*object)?;
                if object == 0 {
                    return value(1);
                }
                let own = self.obj(object)?.class;
                value(self.is_a(own, self.held_class(*class)?).into())
            }
            Ask::Same(a, b) => value((self.held(*a)? == self.held(*b)?).into()),
            Ask::Method {
                class,
                name,
                shape,
                fixed,
            } => {
                let class = self.held_class(*class)?;
                self.prepare(class)?;
                let found = if name.starts_with('<') {
                    let key = self.key(&name.as_str().into(), &shape.as_str().into());
                    self.classes[class as usize].own.get(&key).copied()
                } else {
                    self.named_method(class, name, shape)
                };
                let fits =
                    |m: &u32| (self.methods[*m as usize].flags & flag::STATIC != 0) == *fixed;
                match found.filter(fits) {
                    Some(method) => value(u64::from(method) + 1),
                    None => raise(
                        "java/lang/NoSuchMethodError",
                        format!("no method \"{}.{name}{shape}\"", text(self, class)),
                    ),
                }
            }
            Ask::Field {
                class,
                name,
                shape,
                fixed,
            } => {
                let class = self.held_class(*class)?;
                self.prepare(class)?;
                let found = self.field_of(class, name, shape).filter(|&(owner, i)| {
                    let flags = self.classes[owner as usize].fields[i].flags;
                    (flags & flag::STATIC != 0) == *fixed
                });
                match found {
                    Some((owner, i)) => value(u64::from(owner) << 32 | (i as u64 + 1)),
                    None => raise(
                        "java/lang/NoSuchFieldError",
                        format!("no field \"{name}\" in class \"{}\"", text(self, class)),
                    ),
                }
            }
            Ask::ShapeOf(method) => {
                let method = self.held_method(*method)?;
                let shape = self.methods[method as usize].shape.to_string();
                Ok(Work::Reply(Answer::Text(shape)))
            }
            Ask::FromReflected(_) | Ask::Reflected { .. } => self.reflected(ask).map(Work::Reply),
            Ask::Get { object, field } => {
                let (class, i) = self.held_field(*field)?;
                let field = &self.classes[class as usize].fields[i];
                let (slot, kind) = (field.slot as usize, field.ty.as_bytes()[0]);
                let raw = if field.flags & flag::STATIC != 0 {
                    self.prepare(class)?;
                    self.classes[class as usize].statics[slot]
                } else {
                    self.field(self.held(*object)?, slot)?
                };
                value(match kind {
                    b'L' | b'[' => self.local(raw)?,
                    _ => raw as u64,
                })
            }
            Ask::Set {
                object,
                field,
                value,
            } => {
                let (class, i) = self.held_field(*field)?;
                let field = &self.classes[class as usize].fields[i];
                let (slot, kind) = (field.slot as usize, field.ty.as_bytes()[0]);
                let fixed = field.flags & flag::STATIC != 0;
                let raw = match kind {
                    b'L' | b'[' => self.held(*value)?,
                    kind => narrow(kind, *value),
                };
                if fixed {
                    self.prepare(class)?;
                    self.classes[class as usize].statics[slot] = raw;
                } else {
                    self.set_field(self.held(*object)?, slot, raw)?;
                }
                nothing()
            }
            Ask::Text(units) => {
                let id = self.units(units.clone())?;
                value(self.local(id)?)
            }
            Ask::Units(text) => {
                let units = self.chars(self.held(*text)?)?.to_vec();
                Ok(Work::Reply(Answer::Units(units)))
            }
            Ask::Length(array) => {
                let body = &self.obj(self.held(*array)?)?.body;
                value(body.len().ok_or(BAD)? as u64)
            }
            Ask::Array(kind, length) => {
                let class = self.class(&format!("[{}", char::from(*kind)))?;
                let id = self.new_array(class, *length)?;
                value(self.local(id)?)
            }
            Ask::Objects {
                class,
                length,
                first,
            } => {
                let part = text(self, self.held_class(*class)?);
                let first = self.held(*first)?;
                let class = self.class(&format!("[{part}"))?;
                let id = self.new_array(class, *length)?;
                if let (true, Body::Refs(items)) = (first != 0, self.body(id)?) {
                    items.fill(first as u32);
                }
                value(self.local(id)?)
            }
            Ask::Item(array, i) => {
                let id = self.held(*array)?;
                match self.obj(id)?.body.item(*i) {
                    Some(item) => value(self.local(item)?),
                    None => self.outside(id, *i),
                }
            }
            Ask::SetItem(array, i, item) => {
                let (id, item) = (self.held(*array)?, self.held(*item)?);
                if item != 0 {
                    let part = self.classes[self.obj(id)?.class as usize].part;
                    if !self.is_a(self.obj(item)?.class, part) {
                        return raise("java/lang/ArrayStoreException", String::new());
                    }
                }
                match self.body(id)?.set_item(*i, item) {
                    Some(()) => nothing(),
                    None => self.outside(id, *i),
                }
            }
            Ask::Place(array) => {
                let id = self.held(*array)?;
                place(self.body(id)?)
            }
            Ask::Throw(id) => {
                let id = self.held(*id)?;
                self.jni.partner(me).thrown = id;
                nothing()
            }
            Ask::ThrowNew(class, why) => {
                let class = text(self, self.held_class(*class)?);
                let class = class.trim_start_matches('L').trim_end_matches(';');
                let id = self.exception(class, why)?;
                self.jni.partner(me).thrown = id;
                nothing()
            }
            Ask::Thrown => {
                let id = self.jni.partner(me).thrown;
                value(self.local(id)?)
            }
            Ask::Clear => {
                self.jni.partner(me).thrown = 0;
                nothing()
            }
            Ask::Describe => {
                let id = self.jni.partner(me).thrown;
                if id != 0 {
                    let text = self.described(id);
                    self.say(5, "JNI", &text);
                }
                nothing()
            }
            Ask::Fatal(why) => Err(Stop::Fatal(why.clone())),
            Ask::Local(object) => value(self.local(self.held(*object)?)?),
            Ask::Keep(object) => {
                let id = self.held(*object)?;
                if id == 0 {
                    return value(0);
                }
                if self.jni.kept.len() >= MOST {
                    return Err("global reference table overflow".into());
                }
                *self.jni.kept.entry(id as u32).or_default() += 1;
                value((id as u64) << 3 | GLOBAL)
            }
            Ask::KeepWeak(object) => {
                let id = self.held(*object)? as u32;
                if id == 0 {
                    return value(0);
                }
                let weak = &mut self.jni.weak;
                let spot = weak.iter().position(|&one| one == id).unwrap_or_else(|| {
                    weak.push(id);
                    weak.len() - 1
                });
                value((spot as u64) << 3 | WEAK)
            }
            Ask::Forget(handle) => {
                let id = (handle >> 3) as u32;
                match handle & 7 {
                    GLOBAL => {
                        if let Some(count) = self.jni.kept.get_mut(&id) {
                            *count -= 1;
                            if *count == 0 {
                                self.jni.kept.remove(&id);
                            }
                        }
                    }
                    LOCAL => {
                        let levels = &mut self.jni.partner(me).levels;
                        if let Some(level) = levels.last_mut()
                            && let Some(i) = level.iter().rposition(|&one| one == id)
                        {
                            level.swap_remove(i);
                        }
                    }
                    _ => (),
                }
                nothing()
            }
            Ask::Push => {
                let levels = &mut self.jni.partner(me).levels;
                if levels.len() >= 4096 {
                    return Err("too many local frames".into());
                }
                levels.push(vec![]);
                nothing()
            }
            Ask::Pop(result) => {
                let id = self.held(*result)?;
                let levels = &mut self.jni.partner(me).levels;
                if levels.len() > 1 {
                    levels.pop();
                }
                value(self.local(id)?)
            }
            Ask::Enter(object) => {
                self.enter(self.held(*object)?)?;
                nothing()
            }
            Ask::Leave(object) => {
                self.leave(self.held(*object)?)?;
                nothing()
            }
            Ask::Register {
                class,
                name,
                shape,
                code,
            } => {
                let class = self.held_class(*class)?;
                let key = self.key(&name.as_str().into(), &shape.as_str().into());
                match self.classes[class as usize].own.get(&key).copied() {
                    Some(m) if self.methods[m as usize].flags & 0x100 != 0 => {
                        self.jni.known.insert(m, *code);
                        nothing()
                    }
                    _ => raise(
                        "java/lang/NoSuchMethodError",
                        format!("no native method \"{}.{name}{shape}\"", text(self, class)),
                    ),
                }
            }
            Ask::Unregister(class) => {
                let class = self.held_class(*class)?;
                for method in &self.classes[class as usize].methods {
                    self.jni.known.remove(method);
                }
                nothing()
            }
            Ask::Buffer { address, length } => {
                let class = self.class("Ljava/nio/ByteBuffer;")?;
                self.prepare(class)?;
                let id = self.new_object(class)?;
                for (name, ty, v) in [
                    ("address", "J", *address as i64),
                    ("capacity", "I", *length as i64),
                    ("limit", "I", *length as i64),
                    ("mark", "I", -1),
                    ("direct", "Z", 1),
                ] {
                    let (owner, i) = self.field_of(class, name, ty).ok_or(BAD)?;
                    let slot = self.classes[owner as usize].fields[i].slot as usize;
                    self.set_field(id, slot, v)?;
                }
                value(self.local(id)?)
            }
            Ask::BufferPlace(buffer) => self.buffer_place(self.held(*buffer)?),
            Ask::File(name) => Ok(Work::Reply(match self.apk.files.file(name) {
                Ok(bytes) => Answer::Bytes(bytes),
                Err(_) => Answer::Nothing,
            })),
            Ask::Files(folder) => {
                let start = match folder.trim_matches('/') {
                    "" => String::new(),
                    name => format!("{name}/"),
                };
                let names = self.apk.files.names();
                let here = names.filter_map(|name| name.strip_prefix(&start));
                let here: Vec<&str> = here.filter(|name| !name.contains('/')).collect();
                Ok(Work::Reply(Answer::Text(here.join("\n"))))
            }
            Ask::Log(level, tag, text) | Ask::Said(level, tag, text) => {
                self.say(*level, tag, text);
                nothing()
            }
        }
    }

    fn say(&mut self, level: u8, tag: &str, text: &str) {
        if let Some(log) = &mut self.host.log
            && log.len() < 1000
        {
            log.push(format!("{level} {tag}: {text}"));
        }
    }

    fn outside(&self, id: i64, i: usize) -> Out<Work> {
        let length = self.obj(id)?.body.len().unwrap_or_default();
        raise(
            "java/lang/ArrayIndexOutOfBoundsException",
            format!("length={length}; index={i}"),
        )
    }

    /// Where the bytes of a direct buffer are.
    fn buffer_place(&mut self, id: i64) -> Out<Work> {
        let class = self.obj(id)?.class;
        let of = |vm: &mut Self, name: &str, ty: &str| {
            let (owner, i) = vm.field_of(class, name, ty)?;
            let slot = vm.classes[owner as usize].fields[i].slot;
            vm.field(id, slot as usize).ok()
        };
        let length = of(self, "capacity", "I").unwrap_or(-1);
        if let Some(address) = of(self, "address", "J").filter(|&at| at != 0) {
            return Ok(Work::Reply(Answer::Place(address as u64, length as usize)));
        }
        let direct = of(self, "direct", "Z").is_some_and(|v| v != 0);
        let (bytes, start) = (of(self, "bytes", "[B"), of(self, "start", "I"));
        if let (true, Some(bytes), Some(start)) = (direct, bytes, start)
            && let Work::Reply(Answer::Place(at, _)) = place(self.body(bytes)?)?
        {
            let at = at + start as u64;
            return Ok(Work::Reply(Answer::Place(at, length as usize)));
        }
        Ok(Work::Reply(Answer::Nothing))
    }

    fn reflected(&mut self, ask: &Ask) -> Out<Answer> {
        // A `Method` and a `Constructor` keep their number, and a `Field` its class and place.
        match ask {
            Ask::FromReflected(object) => {
                let id = self.held(*object)?;
                let class = self.obj(id)?.class;
                let of = |vm: &mut Self, name: &str, ty: &str| {
                    let (owner, i) = vm.field_of(class, name, ty)?;
                    let slot = vm.classes[owner as usize].fields[i].slot;
                    vm.field(id, slot as usize).ok()
                };
                let number = of(self, "number", "I").ok_or(BAD)? as u64;
                let Some(owner) = of(self, "owner", "Ljava/lang/Class;") else {
                    return Ok(Answer::Value(number + 1));
                };
                let Body::Class(owner) = self.obj(owner)?.body else {
                    return Err(BAD.into());
                };
                Ok(Answer::Value(u64::from(owner) << 32 | (number + 1)))
            }
            _ => raise(
                "java/lang/UnsupportedOperationException",
                "ToReflectedMethod is not supported",
            ),
        }
    }

    /// Starts Java threads for those that libraries have made themselves. True if there were some.
    pub(super) fn welcome(&mut self) -> Out<bool> {
        let Some(bridge) = &mut self.jni.bridge else {
            return Ok(false);
        };
        let guests = bridge.guests();
        let some = !guests.is_empty();
        for (number, name) in guests {
            let class = self.class("Ljava/lang/Thread;")?;
            let thread = self.new_object(class)?;
            let name = self.string(&name)?;
            let class = self.class("Lpetrel/Jni;")?;
            let shape = "(Ljava/lang/Thread;Ljava/lang/String;J)V";
            let method = self.named_method(class, "guest", shape).ok_or(BAD)?;
            self.spawn(thread, method, &[thread, name, number as i64, 0])?;
        }
        Ok(some)
    }
}

/// Where the numbers of an array are. The memory is only touched while this machine waits.
fn place(body: &mut Body) -> Out<Work> {
    let (at, count) = match body {
        Body::Bytes(v) => (v.as_mut_ptr().expose_provenance(), v.len()),
        Body::Chars(v) => (v.as_mut_ptr().expose_provenance(), v.len()),
        Body::Shorts(v) => (v.as_mut_ptr().expose_provenance(), v.len()),
        Body::Ints(v) => (v.as_mut_ptr().expose_provenance(), v.len()),
        Body::Longs(v) => (v.as_mut_ptr().expose_provenance(), v.len()),
        _ => return Err("a library used something as an array that is none".into()),
    };
    Ok(Work::Reply(Answer::Place(at as u64, count)))
}

#[test]
fn names_are_written_as_jni_wants_them() {
    assert_eq!(mangled("a/b_c/D$e"), "a_b_1c_D_00024e");
    assert_eq!(mangled("[Ljava/lang/String;I"), "_3Ljava_lang_String_2I");
}
