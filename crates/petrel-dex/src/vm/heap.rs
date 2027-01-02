// SPDX-License-Identifier: GPL-3.0-or-later
//! The objects of an app, and the collector that frees those that nobody can reach.
use super::*;

/// All that an app may have in its memory, in bytes.
pub(super) const LIMIT: usize = 192 << 20;
/// What an object costs by itself.
const EACH: usize = 48;

pub(super) enum Body {
    Nothing,
    Fields(Box<[i64]>),
    Bytes(Vec<i8>),
    Chars(Vec<u16>),
    Shorts(Vec<i16>),
    /// Also numbers with a point, as their bits.
    Ints(Vec<i32>),
    Longs(Vec<i64>),
    Refs(Vec<u32>),
    Class(Id),
    /// Something that only this program works with.
    Own(Box<Own>),
}

pub(super) enum Own {
    Picture(Picture),
    Path(path::Path),
    Canvas(Box<canvas::Canvas>),
    Node(tape::Shared),
    Pattern(Arc<regex::Pattern>),
    Theme(Box<native::resources::Theme>),
    Zip(native::zip::Zip),
    Film(Box<dyn crate::film::Film>),
}

pub(super) struct Obj {
    pub class: Id,
    pub body: Body,
}

impl Body {
    fn size(&self) -> usize {
        match self {
            Self::Nothing | Self::Class(_) => 0,
            Self::Fields(v) => v.len() * 8,
            Self::Bytes(v) => v.capacity(),
            Self::Chars(v) => v.capacity() * 2,
            Self::Shorts(v) => v.capacity() * 2,
            Self::Ints(v) => v.capacity() * 4,
            Self::Longs(v) => v.capacity() * 8,
            Self::Refs(v) => v.capacity() * 4,
            Self::Own(own) => match &**own {
                Own::Picture(p) => p.rgba.len(),
                Own::Film(film) => film.weight(),
                Own::Path(path) => path.size(),
                Own::Canvas(canvas) => canvas.size(),
                Own::Node(node) => tape::look(node).weight(),
                Own::Pattern(pattern) => pattern.size(),
                Own::Theme(theme) => theme.len() * 48,
                Own::Zip(zip) => zip.size(),
            },
        }
    }

    pub fn len(&self) -> Option<usize> {
        Some(match self {
            Self::Bytes(v) => v.len(),
            Self::Chars(v) => v.len(),
            Self::Shorts(v) => v.len(),
            Self::Ints(v) => v.len(),
            Self::Longs(v) => v.len(),
            Self::Refs(v) => v.len(),
            _ => return None,
        })
    }

    #[inline(always)]
    pub fn item(&self, i: usize) -> Option<i64> {
        Some(match self {
            Self::Ints(v) => i64::from(*v.get(i)?),
            Self::Refs(v) => i64::from(*v.get(i)?),
            Self::Bytes(v) => i64::from(*v.get(i)?),
            Self::Chars(v) => i64::from(*v.get(i)?),
            Self::Longs(v) => *v.get(i)?,
            Self::Shorts(v) => i64::from(*v.get(i)?),
            _ => return None,
        })
    }

    #[inline(always)]
    pub fn set_item(&mut self, i: usize, x: i64) -> Option<()> {
        match self {
            Self::Ints(v) => *v.get_mut(i)? = x as i32,
            Self::Refs(v) => *v.get_mut(i)? = x as u32,
            Self::Bytes(v) => *v.get_mut(i)? = x as i8,
            Self::Chars(v) => *v.get_mut(i)? = x as u16,
            Self::Longs(v) => *v.get_mut(i)? = x,
            Self::Shorts(v) => *v.get_mut(i)? = x as i16,
            _ => return None,
        }
        Some(())
    }
}

#[derive(Default)]
pub(super) struct Heap {
    pub objects: Vec<Obj>,
    free: Vec<u32>,
    pub used: usize,
    /// How much may be in use before it is time to look for what can go.
    pub due: usize,
    /// How often that has happened.
    pub rounds: usize,
}

impl Vm {
    pub(super) fn charge(&mut self, n: usize) -> Out<()> {
        let used = self.heap.used.saturating_add(n);
        if used > LIMIT {
            return Err(Stop::Full);
        }
        self.heap.used = used;
        Ok(())
    }

    /// Puts an object into memory and returns its number.
    pub(super) fn add(&mut self, class: Id, body: Body) -> Out<u32> {
        self.charge(EACH + body.size())?;
        let object = Obj { class, body };
        if let Some(i) = self.heap.free.pop() {
            self.heap.objects[i as usize] = object;
            return Ok(i);
        }
        self.heap.objects.push(object);
        Ok((self.heap.objects.len() - 1) as u32)
    }

    pub(super) fn new_object(&mut self, class: Id) -> Out<i64> {
        let c = &self.classes[class as usize];
        let body = match c.shape {
            Shape::Fields => Body::Fields(vec![0; c.slots as usize].into()),
            Shape::Chars => Body::Chars(vec![]),
            _ => Body::Nothing,
        };
        self.add(class, body).map(i64::from)
    }

    pub(super) fn new_array(&mut self, class: Id, len: usize) -> Out<i64> {
        let shape = self.classes[class as usize].shape;
        let each = match shape {
            Shape::Bytes => 1,
            Shape::Chars | Shape::Shorts => 2,
            Shape::Longs => 8,
            _ => 4,
        };
        // Before the memory is really there.
        self.charge(len.saturating_mul(each))?;
        self.heap.used -= len * each;
        let body = match shape {
            Shape::Bytes => Body::Bytes(vec![0; len]),
            Shape::Chars => Body::Chars(vec![0; len]),
            Shape::Shorts => Body::Shorts(vec![0; len]),
            Shape::Ints => Body::Ints(vec![0; len]),
            Shape::Longs => Body::Longs(vec![0; len]),
            _ => Body::Refs(vec![0; len]),
        };
        self.add(class, body).map(i64::from)
    }

    pub(super) fn obj(&self, id: i64) -> Out<&Obj> {
        match self.heap.objects.get(id as usize) {
            Some(o) if id != 0 => Ok(o),
            _ => raise("java/lang/NullPointerException", String::new()),
        }
    }

    pub(super) fn body(&mut self, id: i64) -> Out<&mut Body> {
        match self.heap.objects.get_mut(id as usize) {
            Some(o) if id != 0 => Ok(&mut o.body),
            _ => raise("java/lang/NullPointerException", String::new()),
        }
    }

    /// Frees what nobody can reach. Words on the stack have no type, so a number that looks like an
    /// object keeps it.
    pub(super) fn collect(&mut self, stack: &[i64], result: i64) {
        self.heap.rounds += 1;
        let mut todo: Vec<u32> = Vec::with_capacity(1024);
        let mut marked = vec![false; self.heap.objects.len()];
        marked[0] = true;
        let mut add = |id: i64, todo: &mut Vec<u32>| {
            if let Some(flag) = marked.get_mut(id as usize)
                && !*flag
            {
                *flag = true;
                todo.push(id as u32);
            }
        };
        add(result, &mut todo);
        for &word in stack {
            add(word, &mut todo);
        }
        for id in self.roots() {
            add(id, &mut todo);
        }
        while let Some(id) = todo.pop() {
            let o = &self.heap.objects[id as usize];
            match &o.body {
                Body::Fields(fields) => {
                    let class = &self.classes[o.class as usize];
                    for &slot in class.refs.iter().filter(|&&slot| Some(slot) != class.weak) {
                        add(fields.get(slot as usize).copied().unwrap_or(0), &mut todo);
                    }
                }
                Body::Refs(items) => {
                    for &id in items {
                        add(i64::from(id), &mut todo);
                    }
                }
                Body::Own(own) => {
                    if let Own::Canvas(canvas) = &**own {
                        add(canvas.bitmap(), &mut todo);
                    }
                }
                _ => (),
            }
        }
        self.sweep(&marked);
    }

    fn sweep(&mut self, marked: &[bool]) {
        self.heap.free.clear();
        let mut used = self.fixed_costs();
        for i in 1..self.heap.objects.len() {
            if !marked[i] {
                let o = &mut self.heap.objects[i];
                o.class = 0;
                o.body = Body::Nothing;
                self.heap.free.push(i as u32);
                continue;
            }
            let class = &self.classes[self.heap.objects[i].class as usize];
            let weak = class.weak;
            let o = &mut self.heap.objects[i];
            if let Some(slot) = weak
                && let Body::Fields(fields) = &mut o.body
                && let Some(word) = fields.get_mut(slot as usize)
                && marked.get(*word as usize) != Some(&true)
            {
                *word = 0;
            }
            used += EACH + o.body.size();
        }
        self.jni.sweep(marked);
        self.locks
            .retain(|&id, _| marked.get(id as usize) == Some(&true));
        // Low numbers first, so that memory stays together.
        self.heap.free.reverse();
        self.heap.used = used;
        self.heap.due = (used + (6 << 20))
            .max(used * 2)
            .min(LIMIT - (LIMIT - used.min(LIMIT)) / 8);
    }

    /// What classes, constants and saved things cost. That memory is never given back.
    fn fixed_costs(&self) -> usize {
        let classes: usize = self
            .classes
            .iter()
            .map(|c| 400 + 4 * c.table.len() + 24 * (c.fields.len() + c.methods.len()))
            .sum();
        let texts: usize = self.interned.keys().map(|k| 64 + 2 * k.len()).sum();
        classes + texts + self.host.store.size()
    }

    fn roots(&self) -> Vec<i64> {
        let mut out = vec![];
        for class in &self.classes {
            out.push(i64::from(class.mirror));
            out.extend(&class.statics);
        }
        out.extend(self.interned.values().map(|&id| i64::from(id)));
        for thread in self.threads.iter().flatten() {
            out.push(thread.object);
            out.push(thread.result);
            out.extend(&thread.stack[..thread.top.min(thread.stack.len())]);
            out.extend(thread.state.waits_for());
        }
        self.jni.roots(&mut out);
        out
    }
}
