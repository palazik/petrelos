// SPDX-License-Identifier: GPL-3.0-or-later
//! Classes, as they are linked when they are first used.
use super::*;
use crate::dex::{ClassDef, Constant};
use std::collections::HashMap;

pub(super) type Id = u32;
/// A method that no table lists, because nothing can take its place.
pub(super) const ALONE: u32 = u32::MAX;

pub(super) mod flag {
    pub const PRIVATE: u32 = 2;
    pub const STATIC: u32 = 8;
    pub const INTERFACE: u32 = 0x200;
    pub const ABSTRACT: u32 = 0x400;
}

#[derive(Clone, Copy, PartialEq, Debug)]
pub(super) enum Ready {
    No,
    /// A thread is at it.
    Soon(u32),
    Yes,
}

/// What an object of a class is made of.
#[derive(Clone, Copy, PartialEq, Debug)]
pub(super) enum Shape {
    Fields,
    Nothing,
    Bytes,
    Chars,
    Shorts,
    Ints,
    Longs,
    Refs,
}

pub(super) struct Field {
    pub name: Name,
    pub ty: Name,
    pub flags: u32,
    /// Its place in an object, or among the static values of its class.
    pub slot: u32,
    pub index: u32,
}

pub(super) struct Method {
    pub class: Id,
    pub name: Name,
    pub shape: Name,
    pub key: u64,
    pub flags: u32,
    /// Its place in the tables of its class and those below.
    pub index: u32,
    /// How many registers its arguments take, with the object itself.
    pub ins: u32,
    /// Its number among all methods of all files.
    pub body: u32,
    pub member: u32,
    pub code_at: usize,
    pub native: Option<Native>,
}

pub(super) struct Class {
    pub name: Name,
    /// The class above it, 0 if there is none.
    pub sup: Id,
    /// Itself, and all classes and interfaces that it is, in order.
    pub all: Vec<Id>,
    pub interfaces: Vec<Id>,
    pub flags: u32,
    pub ready: Ready,
    pub shape: Shape,
    pub slots: u32,
    /// The places of fields that hold objects.
    pub refs: Vec<u32>,
    pub fields: Vec<Field>,
    pub statics: Vec<i64>,
    pub own: HashMap<u64, u32>,
    pub methods: Vec<u32>,
    pub table: Vec<u32>,
    /// What an array is made of, 0 for everything else.
    pub part: Id,
    pub dex: usize,
    pub def: usize,
    /// Its `java.lang.Class`, 0 before somebody asks for it.
    pub mirror: u32,
    /// The field that does not keep an object alive, if it is a weak reference.
    pub weak: Option<u32>,
}

/// How many registers the arguments of a method take.
fn taken(shape: &str) -> u32 {
    let mut count = 0;
    let mut bytes = shape.bytes().skip(1);
    while let Some(mut b) = bytes.next() {
        if b == b')' {
            break;
        }
        count += if matches!(b, b'J' | b'D') { 2 } else { 1 };
        while b == b'[' {
            b = bytes.next().unwrap_or(b')');
        }
        if b == b'L' {
            let _ = bytes.find(|&b| b == b';');
        }
    }
    count
}

/// The name of a class as people write it.
pub(super) fn plain(name: &str) -> String {
    name.trim_start_matches('L')
        .trim_end_matches(';')
        .replace('/', ".")
}

impl Vm {
    fn symbol(&mut self, name: &Name) -> u32 {
        if let Some(&i) = self.symbols.get(name) {
            return i;
        }
        let i = self.symbols.len() as u32;
        self.symbols.insert(name.clone(), i);
        i
    }

    pub(super) fn key(&mut self, name: &Name, shape: &Name) -> u64 {
        u64::from(self.symbol(name)) << 32 | u64::from(self.symbol(shape))
    }

    /// A class by its descriptor. It is linked if that did not happen yet.
    pub(super) fn class(&mut self, name: &str) -> Out<Id> {
        if let Some(&id) = self.by_name.get(name) {
            return Ok(id);
        }
        self.link(name, 0)
    }

    pub(super) fn has_class(&self, name: &str) -> bool {
        self.by_name.contains_key(name) || self.program.defs.contains_key(name)
    }

    fn link(&mut self, name: &str, depth: usize) -> Out<Id> {
        if let Some(&id) = self.by_name.get(name) {
            return Ok(id);
        }
        if depth > 80 {
            return raise("java/lang/ClassCircularityError", plain(name));
        }
        if let Some(part) = name.strip_prefix('[') {
            let part = self.link(part, depth + 1)?;
            return self.array_class(name, part);
        }
        let Some((name, &(dex, at))) = self.program.defs.get_key_value(name) else {
            let text = format!("{} is not supported", plain(name));
            return raise("java/lang/NoClassDefFoundError", text);
        };
        let name = name.clone();
        let def = self.program.files[dex].class(at)?;
        self.charge(400 + 24 * def.members.iter().map(Vec::len).sum::<usize>())?;
        let sup = match &def.parent {
            Some(parent) => self.link(parent, depth + 1)?,
            None => 0,
        };
        let mut all = self.classes[sup as usize].all.clone();
        let mut interfaces = vec![];
        for name in &def.interfaces {
            // An interface that is not there only matters to those who ask for it.
            if !self.has_class(name) {
                continue;
            }
            let id = self.link(name, depth + 1)?;
            interfaces.push(id);
            all.extend(&self.classes[id as usize].all);
        }
        let id = self.classes.len() as Id;
        all.push(id);
        all.sort_unstable();
        all.dedup();
        let above = &self.classes[sup as usize];
        let shape = match &*name {
            "Ljava/lang/String;" | "Ljava/lang/StringBuilder;" | "Ljava/lang/StringBuffer;" => {
                Shape::Chars
            }
            "Ljava/lang/Class;" | "Lpetrel/Peer;" => Shape::Nothing,
            _ => Shape::Fields,
        };
        // Fields come sorted by name, so the place alone says nothing.
        let weak = above.weak.or_else(|| {
            let referent = above.fields.iter().find(|field| &*field.name == "referent");
            referent
                .filter(|_| &*name == "Ljava/lang/ref/WeakReference;")
                .map(|field| field.slot)
        });
        let class = Class {
            sup,
            all,
            interfaces,
            flags: def.flags,
            ready: Ready::No,
            shape,
            slots: above.slots,
            refs: above.refs.clone(),
            fields: vec![],
            statics: vec![],
            own: HashMap::new(),
            methods: vec![],
            table: above.table.clone(),
            part: 0,
            dex,
            def: at,
            mirror: 0,
            weak,
            name: name.clone(),
        };
        self.charge(4 * class.table.len())?;
        self.classes.push(class);
        self.by_name.insert(name, id);
        self.add_fields(id, &def)?;
        self.add_methods(id, &def)?;
        Ok(id)
    }

    fn add_fields(&mut self, id: Id, def: &ClassDef) -> Out<()> {
        let dex = self.classes[id as usize].dex;
        for (kind, members) in def.members[..2].iter().enumerate() {
            for member in members {
                let (_, name, ty) = self.program.files[dex].field(member.index)?;
                let class = &mut self.classes[id as usize];
                let count = if kind == 0 {
                    class.statics.push(0);
                    class.statics.len() as u32
                } else {
                    class.slots += 1;
                    class.slots
                };
                if kind == 1 && ty.starts_with(['L', '[']) {
                    class.refs.push(count - 1);
                }
                class.fields.push(Field {
                    name,
                    ty,
                    flags: member.flags,
                    slot: count - 1,
                    index: member.index as u32,
                });
            }
        }
        for (i, value) in self.program.files[dex].values(def)?.into_iter().enumerate() {
            let value = match value {
                Constant::Number(n) => n,
                Constant::Text(text) => self.literal(dex, text)?,
                Constant::Type(ty) => {
                    let name = self.program.files[dex].ty(ty)?;
                    let class = self.class(&name)?;
                    i64::from(self.mirror(class)?)
                }
            };
            self.classes[id as usize].statics[i] = value;
        }
        Ok(())
    }

    fn add_methods(&mut self, id: Id, def: &ClassDef) -> Out<()> {
        let (dex, sup) = {
            let class = &self.classes[id as usize];
            (class.dex, class.sup)
        };
        let interface = def.flags & flag::INTERFACE != 0;
        for (kind, members) in def.members[2..].iter().enumerate() {
            for member in members {
                let (_, name, shape) = self.program.files[dex].method(member.index)?;
                let key = self.key(&name, &shape);
                let number = self.methods.len() as u32;
                let mut index = ALONE;
                if kind == 1 && !interface {
                    index = self
                        .own_or_above(sup, key)
                        .map_or(ALONE, |m| self.methods[m as usize].index);
                    let table = &mut self.classes[id as usize].table;
                    if let Some(slot) = table.get_mut(index as usize) {
                        *slot = number;
                    } else {
                        index = table.len() as u32;
                        table.push(number);
                    }
                }
                let object = u32::from(member.flags & flag::STATIC == 0);
                self.methods.push(Method {
                    class: id,
                    ins: taken(&shape) + object,
                    name,
                    shape,
                    key,
                    flags: member.flags,
                    index,
                    body: (self.bases[dex] + member.index) as u32,
                    member: member.index as u32,
                    code_at: member.code,
                    native: None,
                });
                let class = &mut self.classes[id as usize];
                class.own.insert(key, number);
                class.methods.push(number);
            }
        }
        Ok(())
    }

    fn array_class(&mut self, name: &str, part: Id) -> Out<Id> {
        self.charge(400)?;
        let object = self.class("Ljava/lang/Object;")?;
        let id = self.classes.len() as Id;
        let mut all = vec![object, id];
        for name in ["Ljava/lang/Cloneable;", "Ljava/io/Serializable;"] {
            if self.has_class(name) {
                all.push(self.class(name)?);
            }
        }
        // Classes that were linked just now took the number.
        let id = self.classes.len() as Id;
        all[1] = id;
        all.sort_unstable();
        let shape = match name.as_bytes()[1] {
            b'Z' | b'B' => Shape::Bytes,
            b'C' => Shape::Chars,
            b'S' => Shape::Shorts,
            b'I' | b'F' => Shape::Ints,
            b'J' | b'D' => Shape::Longs,
            _ => Shape::Refs,
        };
        let name: Name = name.into();
        self.classes.push(Class {
            shape,
            part,
            sup: object,
            all,
            flags: 0x411,
            table: self.classes[object as usize].table.clone(),
            ready: Ready::Yes,
            ..Class::empty(name.clone())
        });
        self.by_name.insert(name, id);
        Ok(id)
    }

    /// The first class is nothing at all, and the next ones are numbers.
    pub(super) fn first_classes(&mut self) {
        for name in ["", "Z", "B", "C", "S", "I", "J", "F", "D", "V"] {
            let name: Name = name.into();
            let id = self.classes.len() as Id;
            let mut class = Class::empty(name.clone());
            class.flags = 0x411;
            class.all = if id == 0 { vec![] } else { vec![id] };
            self.classes.push(class);
            if id != 0 {
                self.by_name.insert(name, id);
            }
        }
    }

    /// A method of a class or of one above it, by name and shape.
    pub(super) fn own_or_above(&self, mut class: Id, key: u64) -> Option<u32> {
        while class != 0 {
            let c = &self.classes[class as usize];
            if let Some(&m) = c.own.get(&key) {
                return Some(m);
            }
            class = c.sup;
        }
        None
    }

    /// As above, and then the ones that interfaces bring.
    pub(super) fn find_method(&self, class: Id, key: u64) -> Option<u32> {
        if let Some(m) = self.own_or_above(class, key) {
            return Some(m);
        }
        let mut found = None;
        for &i in self.classes[class as usize].all.iter().rev() {
            let c = &self.classes[i as usize];
            if c.flags & flag::INTERFACE != 0
                && let Some(&m) = c.own.get(&key)
            {
                if self.methods[m as usize].flags & flag::ABSTRACT == 0 {
                    return Some(m);
                }
                found = Some(m);
            }
        }
        found
    }

    /// A method by names that are written in this program.
    pub(super) fn named_method(&mut self, class: Id, name: &str, shape: &str) -> Option<u32> {
        let key = self.key(&name.into(), &shape.into());
        self.find_method(class, key)
    }

    /// The method that a call means, before it is known for which object.
    pub(super) fn method_of(&mut self, dex: usize, i: usize) -> Out<u32> {
        let (class, name, shape) = self.program.files[dex].method(i)?;
        let id = self.class(&class)?;
        let key = self.key(&name, &shape);
        let Some(m) = self.find_method(id, key) else {
            let owner = self.missing_owner(id);
            let text = format!("{}.{name}{shape} is not supported", owner);
            return raise("java/lang/NoSuchMethodError", text);
        };
        self.links[dex].methods[i].store(m + 1, EASY);
        Ok(m)
    }

    /// The class of Android or Java that an app's class is built on.
    fn missing_owner(&self, mut class: Id) -> String {
        loop {
            let c = &self.classes[class as usize];
            if c.dex == 0 || c.sup == 0 {
                return c.name.trim_start_matches('L').trim_end_matches(';').into();
            }
            class = c.sup;
        }
    }

    pub(super) fn field_of(&mut self, class: Id, name: &str, ty: &str) -> Option<(Id, usize)> {
        let all = self.classes[class as usize].all.clone();
        let mut above = class;
        let mut line = vec![];
        while above != 0 {
            line.push(above);
            above = self.classes[above as usize].sup;
        }
        // Classes come first, from below, and then the interfaces.
        line.extend(all.into_iter().rev());
        line.into_iter().find_map(|id| {
            let fields = &self.classes[id as usize].fields;
            let i = fields
                .iter()
                .position(|f| &*f.name == name && &*f.ty == ty)?;
            Some((id, i))
        })
    }

    /// Finds the field that an instruction means, and remembers it if that is safe to do.
    pub(super) fn place_of(&mut self, dex: usize, i: usize, fixed: bool) -> Out<u64> {
        let (owner, name, ty) = self.program.files[dex].field(i)?;
        let class = self.class(&owner)?;
        let Some((id, field)) = self.field_of(class, &name, &ty) else {
            let text = format!(
                "{}.{name} is not supported",
                plain(&owner).replace('.', "/")
            );
            return raise("java/lang/NoSuchFieldError", text);
        };
        let class = &self.classes[id as usize];
        let field = &class.fields[field];
        let place = if fixed {
            run::FIXED | u64::from(id) << 32 | u64::from(field.slot)
        } else {
            run::SLOT | u64::from(field.slot)
        };
        if fixed != (field.flags & flag::STATIC != 0) {
            let text = format!("{} {name}", plain(&owner));
            return raise("java/lang/IncompatibleClassChangeError", text);
        }
        if !fixed || class.ready == Ready::Yes {
            self.links[dex].fields[i].store(place, EASY);
        }
        Ok(place)
    }

    pub(super) fn type_of(&mut self, dex: usize, i: usize) -> Out<Id> {
        match self.links[dex].types[i].load(EASY) {
            0 => {
                let name = self.program.files[dex].ty(i)?;
                let id = self.class(&name)?;
                self.links[dex].types[i].store(id, EASY);
                Ok(id)
            }
            id => Ok(id),
        }
    }

    /// Whether everything of the class `a` is also a `b`.
    pub(super) fn is_a(&self, a: Id, b: Id) -> bool {
        if a == b {
            return true;
        }
        let (x, y) = (&self.classes[a as usize], &self.classes[b as usize]);
        if x.all.binary_search(&b).is_ok() {
            return true;
        }
        // An array of texts is an array of objects.
        x.part > 9 && y.part > 9 && self.is_a(x.part, y.part)
    }

    /// The `java.lang.Class` of a class.
    pub(super) fn mirror(&mut self, id: Id) -> Out<u32> {
        let known = self.classes[id as usize].mirror;
        if known != 0 {
            return Ok(known);
        }
        let class = self.class("Ljava/lang/Class;")?;
        let mirror = self.add(class, Body::Class(id))?;
        self.classes[id as usize].mirror = mirror;
        Ok(mirror)
    }

    /// The text that stands in a DEX file. The same one is always the same object.
    pub(super) fn literal(&mut self, dex: usize, i: usize) -> Out<i64> {
        let known = self.links[dex].texts[i].load(EASY);
        if known != 0 {
            return Ok(i64::from(known));
        }
        let units = self.program.files[dex].units(i)?;
        let id = self.intern(units)?;
        self.links[dex].texts[i].store(id, EASY);
        Ok(i64::from(id))
    }

    pub(super) fn intern(&mut self, units: Vec<u16>) -> Out<u32> {
        if let Some(&id) = self.interned.get(&units[..]) {
            return Ok(id);
        }
        self.charge(units.len() * 2 + 64)?;
        let id = self.units(units.clone())? as u32;
        self.interned.insert(units.into(), id);
        Ok(id)
    }
}

impl Class {
    pub(super) fn empty(name: Name) -> Self {
        Self {
            name,
            sup: 0,
            all: vec![],
            interfaces: vec![],
            flags: 0,
            ready: Ready::Yes,
            shape: Shape::Nothing,
            slots: 0,
            refs: vec![],
            fields: vec![],
            statics: vec![],
            own: HashMap::new(),
            methods: vec![],
            table: vec![],
            part: 0,
            dex: 0,
            def: 0,
            mirror: 0,
            weak: None,
        }
    }
}

#[test]
fn arguments_are_counted_in_registers() {
    for (shape, count) in [
        ("()V", 0),
        ("(IJ[D)V", 4),
        ("(Ljava/lang/String;[[Lx;D)I", 4),
        ("([J", 1),
        ("([", 1),
    ] {
        assert_eq!(taken(shape), count, "{shape}");
    }
}
