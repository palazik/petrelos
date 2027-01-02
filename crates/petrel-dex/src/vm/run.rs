// SPDX-License-Identifier: GPL-3.0-or-later
//! Runs instructions. Calls only push frames, so this is one loop for all of an app.
use super::*;
use crate::dex::NONE;

/// A thread may not have more registers than this, nor more calls in each other.
const DEEPEST: usize = 1 << 18;
const CALLS: usize = 4096;

/// How a turn of a thread ended.
pub(super) enum Ended {
    Rests(State),
    Turn,
    Over,
}

fn null<T>() -> Out<T> {
    raise("java/lang/NullPointerException", String::new())
}

#[inline(always)]
fn pair(words: &[u16], p: usize) -> i32 {
    (u32::from(words[p]) | u32::from(words[p + 1]) << 16) as i32
}

#[inline(always)]
fn jump(pc: usize, by: i32) -> usize {
    pc.wrapping_add_signed(by as isize)
}

/// Whether a comparison of two numbers holds, by the last part of its number.
#[inline(always)]
fn holds(kind: usize, a: i32, b: i32) -> bool {
    match kind {
        0 => a == b,
        1 => a != b,
        2 => a < b,
        3 => a >= b,
        4 => a > b,
        _ => a <= b,
    }
}

pub(super) const SLOT: u64 = 1 << 62;
pub(super) const FIXED: u64 = 2 << 62;

impl Vm {
    /// Lets the current thread run for a number of instructions.
    pub(super) fn run(&mut self, fuel: i64) -> Out<Ended> {
        let bodies = self.bodies.clone();
        let links = self.links.clone();
        let thread = self.threads[self.current].as_mut().ok_or(BAD)?;
        let mut stack = std::mem::take(&mut thread.stack);
        let mut result = thread.result;
        self.frames = std::mem::take(&mut thread.frames);
        let mut left = fuel;
        let ended = self.turn(&bodies, &links, &mut stack, &mut result, &mut left);
        let ran = (fuel - left) as u64;
        self.instructions += ran;
        self.spent += ran;
        let top = self.frames.last().map_or(0, |f| {
            f.base as usize + bodies[f.body as usize].get().map_or(0, |c| c.regs)
        });
        let thread = self.threads[self.current].as_mut().ok_or(BAD)?;
        thread.stack = stack;
        thread.top = top;
        thread.result = result;
        thread.frames = std::mem::take(&mut self.frames);
        ended
    }

    fn turn(
        &mut self,
        bodies: &[OnceLock<Code>],
        links: &[Links],
        stack: &mut Vec<i64>,
        result: &mut i64,
        left: &mut i64,
    ) -> Out<Ended> {
        // Where there was no memory. If that is still so after a collection, there is none.
        let mut full_at = i64::MAX;
        'frame: loop {
            let Some(&frame) = self.frames.last() else {
                return Ok(Ended::Over);
            };
            let code = bodies[frame.body as usize].get().ok_or(BAD)?;
            let base = frame.base as usize;
            let top = base + code.regs;
            if self.heap.used > self.heap.due {
                self.collect(&stack[..top], *result);
            }
            let words = &code.words[..];
            let link = &links[code.dex];
            let r = &mut stack[base..top];
            let mut pc = frame.pc as usize;
            macro_rules! attempt {
                ($e:expr) => {
                    match $e {
                        Ok(v) => v,
                        Err(stop) => break stop,
                    }
                };
            }
            let stop = loop {
                let Some(&head) = words.get(pc) else {
                    break Stop::Fatal(BAD.into());
                };
                *left -= 1;
                if *left < 0 {
                    break Stop::Turn;
                }
                let head = usize::from(head);
                let op = head & 255;
                let a = head >> 8;
                let x = a & 15;
                let y = a >> 4;
                macro_rules! next {
                    () => {
                        usize::from(words[pc + 1])
                    };
                }
                // Two numbers and a place for the result, in the three ways that there are.
                macro_rules! binary {
                    (3, $f:expr) => {{
                        let b = next!();
                        r[a] = ($f)(r[b & 255], r[b >> 8]);
                        pc += 2;
                    }};
                    (2, $f:expr) => {{
                        r[x] = ($f)(r[x], r[y]);
                        pc += 1;
                    }};
                }
                macro_rules! int {
                    ($f:ident) => {
                        |u: i64, v: i64| i64::from((u as i32).$f(v as i32))
                    };
                    ($f:ident, shift) => {
                        |u: i64, v: i64| i64::from((u as i32).$f(v as u32))
                    };
                }
                match op {
                    0 => pc += 1,
                    1 | 4 | 7 => {
                        r[x] = r[y];
                        pc += 1;
                    }
                    2 | 5 | 8 => {
                        r[a] = r[next!()];
                        pc += 2;
                    }
                    3 | 6 | 9 => {
                        r[next!()] = r[usize::from(words[pc + 2])];
                        pc += 3;
                    }
                    10..=13 => {
                        r[a] = *result;
                        pc += 1;
                    }
                    14..=17 => {
                        *result = if op == 14 { 0 } else { r[a] };
                        self.frames.pop();
                        if frame.init != 0 {
                            self.classes[frame.init as usize].ready = Ready::Yes;
                        }
                        continue 'frame;
                    }
                    18 => {
                        r[x] = i64::from(head as i16 >> 12);
                        pc += 1;
                    }
                    19 | 22 => {
                        r[a] = next!() as i16 as i64;
                        pc += 2;
                    }
                    20 | 23 => {
                        r[a] = i64::from(pair(words, pc + 1));
                        pc += 3;
                    }
                    21 => {
                        r[a] = (next!() as i16 as i64) << 16;
                        pc += 2;
                    }
                    25 => {
                        r[a] = (next!() as i64) << 48;
                        pc += 2;
                    }
                    24 => {
                        let low = pair(words, pc + 1) as u32;
                        r[a] = i64::from(low) | i64::from(pair(words, pc + 3)) << 32;
                        pc += 5;
                    }
                    26 | 27 => {
                        let i = if op == 26 {
                            next!()
                        } else {
                            pair(words, pc + 1) as u32 as usize
                        };
                        r[a] = match link.texts[i].load(EASY) {
                            0 => attempt!(self.literal(code.dex, i)),
                            id => i64::from(id),
                        };
                        pc += op - 24;
                    }
                    28 => {
                        let class = attempt!(self.type_of(code.dex, next!()));
                        r[a] = i64::from(attempt!(self.mirror(class)));
                        pc += 2;
                    }
                    29 | 30 => {
                        attempt!(if op == 29 {
                            self.enter(r[a])
                        } else {
                            self.leave(r[a])
                        });
                        pc += 1;
                    }
                    31 => {
                        if r[a] != 0 {
                            let class = attempt!(self.type_of(code.dex, next!()));
                            let own = attempt!(self.obj(r[a])).class;
                            if own != class && !self.is_a(own, class) {
                                break self.wrong_class(own, class);
                            }
                        }
                        pc += 2;
                    }
                    32 => {
                        r[x] = if r[y] == 0 {
                            0
                        } else {
                            match self.type_of(code.dex, next!()) {
                                Ok(class) => {
                                    let own = attempt!(self.obj(r[y])).class;
                                    i64::from(self.is_a(own, class))
                                }
                                // Nothing can be of a class that does not exist.
                                Err(Stop::Raise("java/lang/NoClassDefFoundError", _)) => 0,
                                Err(stop) => break stop,
                            }
                        };
                        pc += 2;
                    }
                    33 => {
                        let Some(len) = attempt!(self.obj(r[y])).body.len() else {
                            break Stop::Fatal(BAD.into());
                        };
                        r[x] = len as i64;
                        pc += 1;
                    }
                    34 => {
                        let class = attempt!(self.type_of(code.dex, next!()));
                        let c = &self.classes[class as usize];
                        if c.ready != Ready::Yes {
                            attempt!(self.prepare(class));
                        }
                        if c_is_abstract(self.classes[class as usize].flags) {
                            let name = class::plain(&self.classes[class as usize].name);
                            break Stop::Raise("java/lang/InstantiationError", name);
                        }
                        r[a] = attempt!(self.new_object(class));
                        pc += 2;
                        if self.heap.used > self.heap.due {
                            self.save(pc);
                            continue 'frame;
                        }
                    }
                    35 => {
                        let len = r[y] as i32;
                        if len < 0 {
                            let text = len.to_string();
                            break Stop::Raise("java/lang/NegativeArraySizeException", text);
                        }
                        let class = attempt!(self.type_of(code.dex, next!()));
                        r[x] = attempt!(self.new_array(class, len as usize));
                        pc += 2;
                        if self.heap.used > self.heap.due {
                            self.save(pc);
                            continue 'frame;
                        }
                    }
                    36 | 37 => {
                        let class = attempt!(self.type_of(code.dex, next!()));
                        let list = usize::from(words[pc + 2]);
                        let count = if op == 37 { a } else { y };
                        let id = attempt!(self.new_array(class, count));
                        let body = attempt!(self.body(id));
                        for i in 0..count {
                            let from = if op == 37 {
                                list + i
                            } else if i == 4 {
                                x
                            } else {
                                list >> (4 * i) & 15
                            };
                            body.set_item(i, r[from]);
                        }
                        *result = id;
                        pc += 3;
                    }
                    38 => {
                        let q = jump(pc, pair(words, pc + 1));
                        attempt!(self.fill(r[a], &words[q..]));
                        pc += 3;
                    }
                    39 => {
                        if r[a] == 0 {
                            break Stop::Raise("java/lang/NullPointerException", String::new());
                        }
                        break Stop::Throw(r[a]);
                    }
                    40 => pc = jump(pc, i32::from(a as i8)),
                    41 => pc = jump(pc, i32::from(next!() as i16)),
                    42 => pc = jump(pc, pair(words, pc + 1)),
                    43 | 44 => {
                        let q = jump(pc, pair(words, pc + 1));
                        let by = choose(&words[q..], r[a] as i32, op == 43);
                        *left -= 4;
                        pc = by.map_or(pc + 3, |by| jump(pc, by));
                    }
                    45..=49 => {
                        let b = next!();
                        let (u, v) = (r[b & 255], r[b >> 8]);
                        let order = match op {
                            45 | 46 => float(u).partial_cmp(&float(v)),
                            47 | 48 => double(u).partial_cmp(&double(v)),
                            _ => Some(u.cmp(&v)),
                        };
                        let unclear = if op % 2 == 1 { -1 } else { 1 };
                        r[a] = order.map_or(unclear, |o| o as i64);
                        pc += 2;
                    }
                    50..=55 => {
                        pc = if holds(op - 50, r[x] as i32, r[y] as i32) {
                            jump(pc, i32::from(next!() as i16))
                        } else {
                            pc + 2
                        }
                    }
                    56..=61 => {
                        pc = if holds(op - 56, r[a] as i32, 0) {
                            jump(pc, i32::from(next!() as i16))
                        } else {
                            pc + 2
                        }
                    }
                    68..=74 => {
                        let b = next!();
                        let (id, i) = (r[b & 255], r[b >> 8]);
                        let item = self
                            .heap
                            .objects
                            .get(id as usize)
                            .and_then(|o| o.body.item(i as i32 as u32 as usize));
                        match item {
                            Some(v) => r[a] = v,
                            None => break self.bad_index(id, i),
                        }
                        pc += 2;
                    }
                    75..=81 => {
                        let b = next!();
                        let (id, i) = (r[b & 255], r[b >> 8]);
                        let item = self
                            .heap
                            .objects
                            .get_mut(id as usize)
                            .and_then(|o| o.body.set_item(i as i32 as u32 as usize, r[a]));
                        if item.is_none() {
                            break self.bad_index(id, i);
                        }
                        pc += 2;
                    }
                    82..=95 => {
                        let i = next!();
                        let mut place = link.fields[i].load(EASY);
                        if place & SLOT == 0 {
                            place = attempt!(self.place_of(code.dex, i, false));
                        }
                        let slot = (place & !SLOT) as usize;
                        let o = self.heap.objects.get_mut(r[y] as usize);
                        let Some(Body::Fields(fields)) = o.map(|o| &mut o.body) else {
                            break self.no_fields(r[y], code.dex, i);
                        };
                        let Some(field) = fields.get_mut(slot) else {
                            break Stop::Fatal(BAD.into());
                        };
                        if op < 89 {
                            r[x] = *field;
                        } else {
                            *field = r[x];
                        }
                        pc += 2;
                    }
                    96..=109 => {
                        let i = next!();
                        let mut place = link.fields[i].load(EASY);
                        if place & FIXED == 0 {
                            place = attempt!(self.place_of(code.dex, i, true));
                            let class = (place & !FIXED) >> 32;
                            if self.classes[class as usize].ready != Ready::Yes {
                                attempt!(self.prepare(class as Id));
                            }
                        }
                        let class = (place & !FIXED) >> 32;
                        let value =
                            &mut self.classes[class as usize].statics[place as u32 as usize];
                        if op < 103 {
                            r[a] = *value;
                        } else {
                            *value = r[a];
                        }
                        pc += 2;
                    }
                    110..=114 | 116..=120 => {
                        let range = op >= 116;
                        let kind = if range { op - 116 } else { op - 110 };
                        let (i, list) = (next!(), usize::from(words[pc + 2]));
                        let count = if range { a } else { y };
                        let first = if range { list } else { list & 15 };
                        let mut method = match link.methods[i].load(EASY) {
                            0 => attempt!(self.method_of(code.dex, i)),
                            known => known - 1,
                        };
                        if kind == 3 {
                            let class = self.methods[method as usize].class;
                            if self.classes[class as usize].ready != Ready::Yes {
                                attempt!(self.prepare(class));
                            }
                        } else {
                            let object = if count == 0 { 0 } else { r[first] };
                            if object == 0 {
                                break self.null_call(method);
                            }
                            if kind != 2 {
                                method = attempt!(if kind == 1 {
                                    self.above(frame.method, method)
                                } else {
                                    self.chosen(object, method)
                                });
                            }
                        }
                        let m = &self.methods[method as usize];
                        if count != m.ins as usize {
                            break Stop::Fatal("argument count".into());
                        }
                        let mut args = [0; 5];
                        if !range {
                            for (k, arg) in args.iter_mut().enumerate().take(count) {
                                *arg = r[if k == 4 { x } else { list >> (4 * k) & 15 }];
                            }
                        }
                        if let Some(native) = m.native {
                            let args = if range {
                                &r[list..list + count]
                            } else {
                                &args[..count]
                            };
                            self.called = method;
                            *result = attempt!(native(self, args));
                            pc += 3;
                            continue;
                        }
                        let (number, body) = (method, m.body);
                        let Some(target) = bodies[body as usize].get() else {
                            attempt!(self.load(method));
                            continue;
                        };
                        let free = top + target.regs;
                        if free > stack.len() || self.frames.len() >= CALLS {
                            attempt!(self.grow(stack, free));
                        }
                        self.save(pc + 3);
                        let start = free - count;
                        stack[top..start].fill(0);
                        if range {
                            stack.copy_within(base + list..base + list + count, start);
                        } else {
                            stack[start..free].copy_from_slice(&args[..count]);
                        }
                        self.frames.push(Frame {
                            body,
                            method: number,
                            pc: 0,
                            base: top as u32,
                            init: 0,
                        });
                        continue 'frame;
                    }
                    123..=143 => {
                        r[x] = math::unary(op, r[y]);
                        pc += 1;
                    }
                    144 => binary!(3, int!(wrapping_add)),
                    145 => binary!(3, int!(wrapping_sub)),
                    146 => binary!(3, int!(wrapping_mul)),
                    149 => binary!(3, |u, v| u & v),
                    150 => binary!(3, |u, v| u | v),
                    151 => binary!(3, |u, v| u ^ v),
                    152 => binary!(3, int!(wrapping_shl, shift)),
                    153 => binary!(3, int!(wrapping_shr, shift)),
                    166 => binary!(3, |u, v| bits(float(u) + float(v))),
                    167 => binary!(3, |u, v| bits(float(u) - float(v))),
                    168 => binary!(3, |u, v| bits(float(u) * float(v))),
                    169 => binary!(3, |u, v| bits(float(u) / float(v))),
                    171 => binary!(3, |u, v| wide(double(u) + double(v))),
                    172 => binary!(3, |u, v| wide(double(u) - double(v))),
                    173 => binary!(3, |u, v| wide(double(u) * double(v))),
                    174 => binary!(3, |u, v| wide(double(u) / double(v))),
                    176 => binary!(2, int!(wrapping_add)),
                    177 => binary!(2, int!(wrapping_sub)),
                    178 => binary!(2, int!(wrapping_mul)),
                    181 => binary!(2, |u, v| u & v),
                    182 => binary!(2, |u, v| u | v),
                    183 => binary!(2, |u, v| u ^ v),
                    198 => binary!(2, |u, v| bits(float(u) + float(v))),
                    199 => binary!(2, |u, v| bits(float(u) - float(v))),
                    200 => binary!(2, |u, v| bits(float(u) * float(v))),
                    203 => binary!(2, |u, v| wide(double(u) + double(v))),
                    204 => binary!(2, |u, v| wide(double(u) - double(v))),
                    205 => binary!(2, |u, v| wide(double(u) * double(v))),
                    147 | 148 | 154..=165 | 170 | 175 => {
                        let b = next!();
                        r[a] = attempt!(divide(op, r[b & 255], r[b >> 8]));
                        pc += 2;
                    }
                    179 | 180 | 184..=197 | 201 | 202 | 206 | 207 => {
                        r[x] = attempt!(divide(op - 32, r[x], r[y]));
                        pc += 1;
                    }
                    208 => {
                        r[x] = i64::from((r[y] as i32).wrapping_add(i32::from(next!() as i16)));
                        pc += 2;
                    }
                    209..=215 => {
                        let v = next!() as i16 as i64;
                        r[x] = attempt!(if op == 209 {
                            divide(145, v, r[y])
                        } else {
                            divide(op - 64, r[y], v)
                        });
                        pc += 2;
                    }
                    216 => {
                        let b = next!();
                        let v = i32::from((b >> 8) as i8);
                        r[a] = i64::from((r[b & 255] as i32).wrapping_add(v));
                        pc += 2;
                    }
                    217..=226 => {
                        let b = next!();
                        let v = i64::from((b >> 8) as i8);
                        let u = r[b & 255];
                        r[a] = attempt!(if op == 217 {
                            divide(145, v, u)
                        } else {
                            divide(op - 72, u, v)
                        });
                        pc += 2;
                    }
                    _ => break Stop::Fatal(format!("DEX opcode {op:#x} is not supported")),
                }
            };
            // Something else than the next instruction is to be done.
            let thrown = match stop {
                Stop::Turn => {
                    self.save(pc);
                    return Ok(Ended::Turn);
                }
                Stop::Wait(state) => {
                    self.save(pc + 3);
                    *result = 0;
                    return Ok(Ended::Rests(state));
                }
                Stop::Again(state) => {
                    self.save(pc);
                    return Ok(Ended::Rests(state));
                }
                Stop::Init(class) => {
                    self.save(pc);
                    attempt_init(self, class, stack, top)?;
                    continue;
                }
                Stop::Call(mut method, mut args) => {
                    // A native may ask for another method, which may be a native as well.
                    let ended = loop {
                        let m = &self.methods[method as usize];
                        if args.len() != m.ins as usize {
                            return Err("argument count".into());
                        }
                        if m.native.is_none()
                            && m.code_at == 0
                            && let Err(other) = self.load(method)
                        {
                            break Err(other);
                        }
                        let Some(native) = self.methods[method as usize].native else {
                            self.save(pc + 3);
                            break self.enter_method(method, &args, stack, top, 0);
                        };
                        self.called = method;
                        match native(self, &args) {
                            Err(Stop::Call(other, more)) => (method, args) = (other, more),
                            Ok(value) => {
                                *result = value;
                                self.save(pc + 3);
                                break Ok(());
                            }
                            Err(other) => break Err(other),
                        }
                    };
                    match ended {
                        Ok(()) => continue,
                        Err(Stop::Wait(state)) => {
                            self.save(pc + 3);
                            *result = 0;
                            return Ok(Ended::Rests(state));
                        }
                        Err(Stop::Again(state)) => {
                            self.save(pc);
                            return Ok(Ended::Rests(state));
                        }
                        Err(Stop::Init(class)) => {
                            self.save(pc);
                            attempt_init(self, class, stack, top)?;
                            continue;
                        }
                        Err(other) => Some(other),
                    }
                }
                other => Some(other),
            };
            self.save(pc);
            let id = match thrown {
                Some(Stop::Full) if full_at != *left => {
                    full_at = *left - 1;
                    self.collect(&stack[..top], *result);
                    continue;
                }
                Some(Stop::Full) => {
                    self.heap.used = self.heap.used.min(heap::LIMIT - 4096);
                    self.exception("java/lang/OutOfMemoryError", "")?
                }
                Some(Stop::Throw(id)) => id,
                Some(Stop::Raise(class, text)) => self.exception(class, &text)?,
                Some(other) => return Err(other),
                None => return Err(BAD.into()),
            };
            if !self.unwind(bodies, id)? {
                return Err(Stop::Throw(id));
            }
            *result = id;
        }
    }

    fn save(&mut self, pc: usize) {
        if let Some(frame) = self.frames.last_mut() {
            frame.pc = pc as u32;
        }
    }

    /// Ends methods until one of them catches an exception. False if none does.
    fn unwind(&mut self, bodies: &[OnceLock<Code>], id: i64) -> Out<bool> {
        let thrown = self.obj(id)?.class;
        let mut inner = true;
        while let Some(&frame) = self.frames.last() {
            let code = bodies[frame.body as usize].get().ok_or(BAD)?;
            // A method that called another one already points behind the call.
            let at = (frame.pc as usize).saturating_sub(usize::from(!inner));
            for part in &code.catches {
                if !(part.start..part.end).contains(&at) {
                    continue;
                }
                for &(ty, to) in &part.handlers {
                    let fits = ty == NONE
                        || match self.type_of(code.dex, ty) {
                            Ok(class) => self.is_a(thrown, class),
                            Err(Stop::Raise(..)) => false,
                            Err(stop) => return Err(stop),
                        };
                    if fits {
                        self.save(to);
                        return Ok(true);
                    }
                }
            }
            self.frames.pop();
            if frame.init != 0 {
                // It stays as it is. Whoever asks for the class sees what there is of it.
                self.classes[frame.init as usize].ready = Ready::Yes;
            }
            inner = frame.init != 0;
        }
        Ok(false)
    }

    /// Makes sure that a method has code, or a native.
    fn load(&mut self, method: u32) -> Out<()> {
        let m = &self.methods[method as usize];
        if m.code_at == 0 {
            let owner = &self.classes[m.class as usize];
            let class = owner.name.trim_start_matches('L').trim_end_matches(';');
            if m.flags & 0x100 == 0 {
                let text = format!("{class}.{}", m.name);
                return raise("java/lang/AbstractMethodError", text);
            }
            if owner.dex == 0
                && let Some(native) = native::find(class, &m.name, &m.shape)
            {
                self.methods[method as usize].native = Some(native);
                return Ok(());
            }
            if owner.dex != 0 && self.jni.bridge.is_some() {
                self.methods[method as usize].native = Some(jni::foreign);
                return Ok(());
            }
            let text = if owner.dex == 0 {
                format!("{class}.{}{} is not supported", m.name, m.shape)
            } else {
                format!("Native code ({class}.{}) is not supported", m.name)
            };
            return raise("java/lang/UnsatisfiedLinkError", text);
        }
        let (dex, body) = (self.classes[m.class as usize].dex, m.body);
        let code = self.program.files[dex].code(dex, m.code_at)?;
        if code.ins != m.ins as usize {
            return Err("argument count".into());
        }
        self.charge(code.words.len() * 2 + 128)?;
        let _ = self.bodies[body as usize].set(code);
        Ok(())
    }

    fn grow(&mut self, stack: &mut Vec<i64>, need: usize) -> Out<()> {
        if need > DEEPEST || self.frames.len() >= CALLS {
            return raise("java/lang/StackOverflowError", String::new());
        }
        if need > stack.len() {
            stack.resize(need.next_power_of_two().max(1024), 0);
        }
        Ok(())
    }

    /// Starts a method with these arguments on top of the others.
    pub(super) fn enter_method(
        &mut self,
        method: u32,
        args: &[i64],
        stack: &mut Vec<i64>,
        top: usize,
        init: Id,
    ) -> Out<()> {
        let body = self.methods[method as usize].body;
        if self.bodies[body as usize].get().is_none() {
            self.load(method)?;
        }
        let bodies = self.bodies.clone();
        let code = bodies[body as usize].get().ok_or(BAD)?;
        if args.len() != code.ins {
            return Err("argument count".into());
        }
        let free = top + code.regs;
        self.grow(stack, free)?;
        stack[top..free].fill(0);
        stack[free - args.len()..free].copy_from_slice(args);
        self.frames.push(Frame {
            body,
            method,
            pc: 0,
            base: top as u32,
            init,
        });
        Ok(())
    }

    /// Says what is to be done before a class can be used.
    pub(super) fn prepare(&mut self, class: Id) -> Out<()> {
        match self.classes[class as usize].ready {
            Ready::Yes => Ok(()),
            Ready::Soon(thread) if thread as usize == self.current => Ok(()),
            Ready::Soon(_) => Err(Stop::Again(State::Until(0))),
            Ready::No => Err(Stop::Init(class)),
        }
    }

    /// The method that an object has in the place of another one.
    pub(super) fn chosen(&mut self, object: i64, method: u32) -> Out<u32> {
        let Some(o) = self.heap.objects.get(object as usize) else {
            return null();
        };
        let class = &self.classes[o.class as usize];
        let m = &self.methods[method as usize];
        if m.index != ALONE_INDEX {
            return Ok(*class.table.get(m.index as usize).unwrap_or(&method));
        }
        if m.flags & flag::PRIVATE != 0 {
            return Ok(method);
        }
        let spot = (o.class as usize)
            .wrapping_mul(31)
            .wrapping_add(method as usize)
            & 1023;
        let (known, known_method, target) = self.chosen[spot];
        if known == o.class && known_method == method {
            return Ok(target);
        }
        let (class, key) = (o.class, m.key);
        let target = self.find_method(class, key).unwrap_or(method);
        self.chosen[spot] = (class, method, target);
        Ok(target)
    }

    /// The method that `super` means.
    fn above(&self, caller: u32, method: u32) -> Out<u32> {
        let m = &self.methods[method as usize];
        if m.index == ALONE_INDEX {
            return Ok(method);
        }
        let class = self.methods[caller as usize].class;
        let sup = self.classes[class as usize].sup;
        let table = &self.classes[sup as usize].table;
        Ok(*table.get(m.index as usize).unwrap_or(&method))
    }

    fn null_call(&self, method: u32) -> Stop {
        let m = &self.methods[method as usize];
        let class = class::plain(&self.classes[m.class as usize].name);
        Stop::Raise(
            "java/lang/NullPointerException",
            format!("{}.{} was called on nothing", class, m.name),
        )
    }

    fn no_fields(&self, id: i64, dex: usize, i: usize) -> Stop {
        if id != 0 {
            return Stop::Fatal(BAD.into());
        }
        let name = self.program.files[dex].field(i).map(|f| f.1);
        let text = name.map(|name| format!("the field {name} of nothing"));
        Stop::Raise("java/lang/NullPointerException", text.unwrap_or_default())
    }

    fn bad_index(&self, id: i64, i: i64) -> Stop {
        if id == 0 {
            return Stop::Raise(
                "java/lang/NullPointerException",
                "an array that is nothing".into(),
            );
        }
        let len = self.obj(id).ok().and_then(|o| o.body.len());
        match len {
            Some(len) => Stop::Raise(
                "java/lang/ArrayIndexOutOfBoundsException",
                format!("length={len}; index={i}"),
            ),
            None => Stop::Fatal(BAD.into()),
        }
    }

    fn wrong_class(&self, own: Id, class: Id) -> Stop {
        let name = |id: Id| class::plain(&self.classes[id as usize].name);
        Stop::Raise(
            "java/lang/ClassCastException",
            format!("{} cannot be cast to {}", name(own), name(class)),
        )
    }

    /// Fills an array from a table in the code.
    fn fill(&mut self, id: i64, table: &[u16]) -> Out<()> {
        let width = usize::from(table[1]);
        let count = pair(table, 2) as u32 as usize;
        let body = self.body(id)?;
        if body.len().is_none_or(|len| len < count) {
            return raise(
                "java/lang/ArrayIndexOutOfBoundsException",
                count.to_string(),
            );
        }
        for i in 0..count {
            let mut value = 0i64;
            for j in 0..width {
                let k = i * width + j;
                let byte = table[4 + k / 2] >> (8 * (k % 2)) & 255;
                value |= i64::from(byte) << (8 * j);
            }
            let shift = 64 - width * 8;
            body.set_item(i, value << shift >> shift);
        }
        Ok(())
    }
}

const ALONE_INDEX: u32 = class::ALONE;

fn c_is_abstract(flags: u32) -> bool {
    flags & (flag::ABSTRACT | flag::INTERFACE) != 0
}

/// Starts the initialisers of a class and of those above it that did not run yet.
fn attempt_init(vm: &mut Vm, class: Id, stack: &mut Vec<i64>, top: usize) -> Out<()> {
    let mut top = top;
    let mut next = class;
    while next != 0 && vm.classes[next as usize].ready == Ready::No {
        let c = &mut vm.classes[next as usize];
        let sup = c.sup;
        let own = c.methods.clone();
        let first = own
            .into_iter()
            .find(|&m| &*vm.methods[m as usize].name == "<clinit>");
        if let Some(method) = first {
            vm.classes[next as usize].ready = Ready::Soon(vm.current as u32);
            vm.enter_method(method, &[], stack, top, next)?;
            let bodies = vm.bodies.clone();
            let body = vm.methods[method as usize].body;
            top += bodies[body as usize].get().map_or(0, |c| c.regs);
        } else {
            vm.classes[next as usize].ready = Ready::Yes;
        }
        next = sup;
    }
    Ok(())
}

/// Where a switch goes, if anywhere but to the next instruction.
fn choose(table: &[u16], key: i32, packed: bool) -> Option<i32> {
    let count = usize::from(table[1]);
    if packed {
        let i = key.wrapping_sub(pair(table, 2)) as u32 as usize;
        return (i < count).then(|| pair(table, 4 + 2 * i));
    }
    // The keys are in order.
    let (mut low, mut high) = (0, count);
    while low < high {
        let middle = (low + high) / 2;
        match pair(table, 2 + 2 * middle).cmp(&key) {
            std::cmp::Ordering::Equal => return Some(pair(table, 2 + 2 * count + 2 * middle)),
            std::cmp::Ordering::Less => low = middle + 1,
            std::cmp::Ordering::Greater => high = middle,
        }
    }
    None
}

#[inline(always)]
fn divide(op: usize, u: i64, v: i64) -> Out {
    if matches!(op, 147 | 148) && v as i32 == 0 || matches!(op, 158 | 159) && v == 0 {
        return raise("java/lang/ArithmeticException", "divide by zero");
    }
    Ok(math::binary(op, u, v))
}
