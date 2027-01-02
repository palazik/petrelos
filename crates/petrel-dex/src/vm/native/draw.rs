// SPDX-License-Identifier: GPL-3.0-or-later
//! Canvases, paths and pictures.
use super::*;
use crate::picture_id;
use canvas::{Canvas, Paint, Target};
use path::{Matrix, Part, Path};
use tape::{Cast, Effect, Op, Room, Shared, Thing, What, look};

/// The largest picture that an app may make, in pixels.
const MOST: i64 = 32 << 20;

pub(super) fn find(name: &str) -> Option<Native> {
    path_native(name)
        .or_else(|| picture_native(name))
        .or_else(|| canvas_native(name))
}

fn f(a: &[i64], i: usize) -> f32 {
    let v = float(a[i]);
    if v.is_finite() { v } else { 0. }
}

fn four(a: &[i64], i: usize) -> [f32; 4] {
    [f(a, i), f(a, i + 1), f(a, i + 2), f(a, i + 3)]
}

/// The nine numbers of an `android.graphics.Matrix`. The last row only matters for perspective, which
/// nothing here can draw.
fn matrix(vm: &Vm, id: i64) -> Out<Matrix> {
    let v = vm.numbers(id)?;
    if v.len() < 6 {
        return Err(BAD.into());
    }
    Ok(Matrix(std::array::from_fn(|i| f32::from_bits(v[i] as u32))))
}

fn floats(vm: &mut Vm, id: i64, values: &[f32]) -> Out {
    let Body::Ints(out) = vm.body(id)? else {
        return Err(BAD.into());
    };
    for (out, v) in out.iter_mut().zip(values) {
        *out = v.to_bits() as i32;
    }
    Ok(0)
}

fn canvas_native(name: &str) -> Option<Native> {
    Some(match name {
        "onScreen" => |vm, a| {
            let density = vm.host.screen.density;
            let size = (a[0] as i32, a[1] as i32);
            let canvas = Canvas::new(Target::List, size, density);
            vm.peer(Own::Canvas(Box::new(canvas)))
        },
        "onPicture" => |vm, a| {
            let picture = vm.picture(a[0])?;
            let size = (picture.width as i32, picture.height as i32);
            let density = vm.host.screen.density;
            let canvas = Canvas::new(Target::Bitmap(a[0]), size, density);
            vm.peer(Own::Canvas(Box::new(canvas)))
        },
        "save" => |vm, a| Ok(vm.canvas(a[0])?.save()),
        "restore" => |vm, a| Ok(vm.restore(a[0], &mut Room::new())?.into()),
        "layer" => |vm, a| {
            let paint = paint(vm, a[2], a[3])?;
            let area = if a[1] == 0 {
                None
            } else {
                Some(numbers::<4>(vm, a[1])?)
            };
            vm.canvas(a[0])?.save_layer(area, &Arc::new(paint));
            Ok(0)
        },
        // A canvas on which nothing was saved has one already.
        "depth" => |vm, a| Ok(vm.canvas(a[0])?.depth() as i64 + 1),
        "fade" => |vm, a| {
            vm.canvas(a[0])?.fade(f(a, 1));
            Ok(0)
        },
        "translate" => |vm, a| {
            let m = Matrix([1., 0., f(a, 1), 0., 1., f(a, 2)]);
            vm.canvas(a[0])?.concat(&m);
            Ok(0)
        },
        "concat" => |vm, a| {
            let m = matrix(vm, a[1])?;
            vm.canvas(a[0])?.concat(&m);
            Ok(0)
        },
        "setMatrix" => |vm, a| {
            let m = matrix(vm, a[1])?;
            vm.canvas(a[0])?.set_matrix(m);
            Ok(0)
        },
        "getMatrix" => |vm, a| {
            let m = vm.canvas(a[0])?.matrix();
            floats(vm, a[1], &m.0)
        },
        "clip" => |vm, a| Ok(vm.canvas(a[0])?.clip(four(a, 1)).into()),
        "clipPath" => |vm, a| {
            let path = vm.path(a[1])?.clone();
            Ok(vm.canvas(a[0])?.clip_path(&path, a[2] != 0).into())
        },
        "bounds" => |vm, a| {
            let bounds = vm.canvas(a[0])?.bounds();
            floats(vm, a[1], &bounds)
        },
        "box" => |vm, a| {
            let what = What::Box(four(a, 1), (f(a, 5), f(a, 6)));
            put(vm, a[0], what, a[7], a[8])
        },
        "line" => |vm, a| put(vm, a[0], What::Line(four(a, 1)), a[5], a[6]),
        "path" => |vm, a| {
            let path = vm.path(a[1])?.clone();
            put(vm, a[0], What::Path(path), a[2], a[3])
        },
        "color" => |vm, a| {
            let paint = Paint {
                color: a[1] as u32,
                mode: a[2] as i32,
                ..Paint::default()
            };
            let what = What::Color;
            vm.put(a[0], Thing { what, paint }).map(|()| 0)
        },
        "picture" => |vm, a| {
            let picture = vm.picture(a[1])?.clone();
            let what = What::Picture(picture, four(a, 2), four(a, 6));
            put(vm, a[0], what, a[10], a[11])
        },
        "text" => |vm, a| {
            let text = part(vm, a[1], a[2], a[3])?;
            put(vm, a[0], What::Text(text, (f(a, 4), f(a, 5))), a[6], a[7])
        },
        "soften" => |vm, a| {
            vm.canvas(a[0])?.soft = f(a, 1).clamp(0., 1000.);
            Ok(0)
        },
        "cast" => |vm, a| {
            let path = match a[1] {
                0 => None,
                path => Some(vm.path(path)?.clone()),
            };
            let area = path.as_ref().map_or_else(|| four(a, 2), Path::bounds);
            let cast = Cast {
                path,
                area,
                radius: f(a, 6),
                high: f(a, 7),
                colors: [a[8] as u32, a[9] as u32],
            };
            let (what, paint) = (What::Cast(Box::new(cast)), Paint::default());
            vm.put(a[0], Thing { what, paint }).map(|()| 0)
        },
        "textWidth" => |vm, a| {
            let text = part(vm, a[0], a[1], a[2])?;
            vm.text_width(&text, a[3]).map(bits)
        },
        "textPath" => |vm, a| {
            let text = part(vm, a[0], a[1], a[2])?;
            let path = vm.outline_of(&text, (f(a, 3), f(a, 4)), a[5])?;
            vm.peer(Own::Path(path))
        },
        "tape" => |vm, a| {
            let density = vm.host.screen.density;
            let canvas = Canvas::new(Target::Tape, (a[0] as i32, a[1] as i32), density);
            vm.peer(Own::Canvas(Box::new(canvas)))
        },
        // Draws what a tape has collected on another canvas.
        "play" => |vm, a| {
            let ops = tape(vm, a[1])?;
            vm.play(a[0], &ops, &mut Room::new()).map(|()| 0)
        },
        "levels" => |vm, a| Ok(tape::levels(&vm.canvas(a[0])?.ops, 32) as i64),
        "newNode" => |vm, _| vm.peer(Own::Node(Shared::default())),
        "fillNode" => |vm, a| {
            let ops = match a[1] {
                0 => Arc::default(),
                tape => self::tape(vm, tape)?,
            };
            let node = node(vm, a[0])?;
            let mut node = look(&node);
            node.ops = ops;
            node.stamp = picture_id();
            Ok(0)
        },
        "shadeNode" => |vm, a| {
            let shade = match a[1] {
                0 => Arc::default(),
                tape => self::tape(vm, tape)?,
            };
            look(&node(vm, a[0])?).shade = shade;
            Ok(0)
        },
        // How a node is put down: its matrix, size, opacity, and the box it is cut to.
        "placeNode" => |vm, a| {
            let m = matrix(vm, a[1])?;
            let [w, h, alpha, clip, l, t, r, b] = numbers::<8>(vm, a[2])?;
            let shape = match a[3] {
                0 => None,
                path => Some(Arc::new(vm.path(path)?.clone())),
            };
            let node = node(vm, a[0])?;
            let mut node = look(&node);
            node.m = m;
            node.size = [w, h];
            node.alpha = alpha.clamp(0., 1.);
            node.clip = (clip != 0.).then_some([l, t, r, b]);
            node.shape = shape;
            node.stamp = picture_id();
            Ok(0)
        },
        // The paint of a node's layer, and its effects: three numbers for each, and colour filters.
        "mixNode" => |vm, a| {
            let layer = match a[1] {
                0 => None,
                spec => Some(Arc::new(paint(vm, spec, a[2])?)),
            };
            let mut effects = vec![];
            if a[3] != 0 {
                let steps = vm.numbers(a[3])?.to_vec();
                let Body::Refs(filters) = &vm.obj(a[4])?.body else {
                    return Err(BAD.into());
                };
                let filters = filters.clone();
                for step in steps.chunks_exact(3) {
                    let [x, y] = [step[1], step[2]].map(|v| f32::from_bits(v as u32));
                    effects.push(match step[0] {
                        0 => Effect::Blur(x.clamp(0., 1000.), y.clamp(0., 1000.)),
                        1 => Effect::Move(x, y),
                        _ => {
                            let pair = filters.get(step[1] as usize..step[1] as usize + 2);
                            let Some(&[spec, more]) = pair else {
                                return Err(BAD.into());
                            };
                            match paint(vm, spec.into(), more.into())?.filter {
                                Some(filter) => Effect::Colors(filter),
                                None => continue,
                            }
                        }
                    });
                }
            }
            let node = node(vm, a[0])?;
            let mut node = look(&node);
            node.layer = layer;
            node.effects = effects.into();
            node.stamp = picture_id();
            Ok(0)
        },
        "playNode" => |vm, a| {
            let node = node(vm, a[1])?;
            vm.play_node(a[0], &node, &mut Room::new()).map(|()| 0)
        },
        "blur" => |vm, a| {
            let Own::Picture(picture) = vm.own_mut(a[0])? else {
                return Err(BAD.into());
            };
            let side = picture.width as usize;
            tape::blur(Arc::make_mut(&mut picture.rgba), side, [f(a, 1), f(a, 2)]);
            picture.identity = picture_id();
            vm.spent += a[3] as u64;
            Ok(0)
        },
        // Shows what a canvas has collected.
        "show" => |vm, a| {
            let canvas = vm.canvas(a[0])?;
            canvas.end_cut();
            let list = std::mem::take(&mut canvas.list);
            vm.host.show(list);
            Ok(0)
        },
        _ => return None,
    })
}

/// What a canvas has remembered.
fn tape(vm: &mut Vm, id: i64) -> Out<Arc<Vec<Op>>> {
    Ok(vm.canvas(id)?.ops.clone())
}

fn node(vm: &Vm, id: i64) -> Out<Shared> {
    match vm.own(id)? {
        Own::Node(node) => Ok(node.clone()),
        _ => Err(BAD.into()),
    }
}

fn paint(vm: &Vm, spec: i64, more: i64) -> Out<Paint> {
    match spec {
        0 => Ok(Paint::default()),
        _ => vm.paint(spec, more),
    }
}

fn put(vm: &mut Vm, id: i64, what: What, spec: i64, more: i64) -> Out {
    let paint = paint(vm, spec, more)?;
    let mut thing = Thing { what, paint };
    let soft = vm.canvas(id)?.soft;
    if soft > 0. {
        thing = Thing {
            what: What::Soft(Arc::new(thing), soft),
            paint: Paint::default(),
        };
    }
    vm.put(id, thing).map(|()| 0)
}

fn numbers<const N: usize>(vm: &Vm, id: i64) -> Out<[f32; N]> {
    let v = vm.numbers(id)?;
    if v.len() < N {
        return Err(BAD.into());
    }
    Ok(std::array::from_fn(|i| f32::from_bits(v[i] as u32)))
}

/// A part of a text, without what nobody can see.
fn part(vm: &Vm, id: i64, from: i64, to: i64) -> Out<String> {
    let units = vm.chars(id)?;
    let part = &units[range(from, to, units.len(), BOUNDS)?];
    let text = String::from_utf16_lossy(part);
    if text.contains(|c: char| c.is_control() || matches!(c, '\u{200b}'..='\u{200f}' | '\u{feff}'))
    {
        let seen = |c: char| match c {
            '\t' => Some(' '),
            c if c.is_control() || matches!(c, '\u{200b}'..='\u{200f}' | '\u{feff}') => None,
            c => Some(c),
        };
        return Ok(text.chars().filter_map(seen).collect());
    }
    Ok(text)
}

fn path_native(name: &str) -> Option<Native> {
    Some(match name {
        "newPath" => |vm, _| vm.peer(Own::Path(Path::default())),
        "parsePath" => |vm, a| match path::parse(&vm.text(a[0])?) {
            Ok(path) => vm.peer(Own::Path(path)),
            Err(text) => refuse(text),
        },
        "copyPath" => |vm, a| {
            let path = vm.path(a[0])?.clone();
            vm.peer(Own::Path(path))
        },
        "clearPath" => |vm, a| {
            vm.path(a[0])?.parts.clear();
            Ok(0)
        },
        "evenPath" => |vm, a| {
            vm.path(a[0])?.even = a[1] != 0;
            Ok(0)
        },
        "countPath" => |vm, a| Ok(vm.path(a[0])?.parts.len() as i64),
        "addPath" => |vm, a| {
            vm.charge(size_of::<Part>() * 2)?;
            let path = vm.path(a[0])?;
            let p = |i: usize| (f(a, i), f(a, i + 1));
            path.add(match a[1] {
                0 => Part::Move(p(2)),
                1 => Part::Line(p(2)),
                2 => Part::Quad(p(2), p(4)),
                3 => Part::Cubic(p(2), p(4), p(6)),
                _ => Part::Close,
            });
            Ok(0)
        },
        "addBox" => |vm, a| {
            let radii = vm.numbers(a[5])?;
            if radii.len() < 8 {
                return Err(BAD.into());
            }
            let radii: [f32; 8] = std::array::from_fn(|i| f32::from_bits(radii[i] as u32));
            vm.charge(size_of::<Part>() * 12)?;
            let path = vm.path(a[0])?;
            if radii.iter().all(|&r| r <= 0.) {
                path.rect(four(a, 1), a[6] != 0);
            } else {
                path.round_rect(four(a, 1), radii, a[6] != 0);
            }
            Ok(0)
        },
        "addArc" => |vm, a| {
            vm.charge(size_of::<Part>() * 6)?;
            vm.path(a[0])?.arc(four(a, 1), f(a, 5), f(a, 6), a[7] != 0);
            Ok(0)
        },
        "joinPath" => |vm, a| {
            let m = matrix(vm, a[2])?;
            let other = vm.path(a[1])?.moved(&m);
            vm.charge(other.size())?;
            vm.path(a[0])?.parts.extend(other.parts);
            Ok(0)
        },
        "movePath" => |vm, a| {
            let m = matrix(vm, a[1])?;
            let path = vm.path(a[0])?;
            *path = path.moved(&m);
            Ok(0)
        },
        "boundsPath" => |vm, a| {
            let bounds = vm.path(a[0])?.bounds();
            floats(vm, a[1], &bounds)
        },
        "lastPath" => |vm, a| {
            let (x, y) = vm.path(a[0])?.last();
            floats(vm, a[1], &[x, y])
        },
        // All lines of a path: how many points each has, whether it is closed, and then the points.
        "flatPath" => |vm, a| {
            let lines = vm.path(a[0])?.flat(&Matrix::ONE);
            let mut out = vec![];
            for (line, closed) in lines {
                out.extend([line.len() as i32, closed.into()]);
                out.extend(
                    line.iter()
                        .flat_map(|p| [p.0.to_bits() as i32, p.1.to_bits() as i32]),
                );
            }
            vm.ints(out)
        },
        _ => return None,
    })
}

fn picture_native(name: &str) -> Option<Native> {
    Some(match name {
        "newPicture" => |vm, a| {
            if a[0] <= 0 || a[1] <= 0 {
                return refuse("width and height must be > 0");
            }
            if a[0] * a[1] > MOST {
                let text = format!("a bitmap of {} x {} is too large", a[0], a[1]);
                return raise("java/lang/OutOfMemoryError", &text);
            }
            let size = (a[0] * a[1]) as usize * 4;
            vm.charge(size)?;
            vm.heap.used -= size;
            let mut pixels = vec![0u8; size];
            if a[2] != 0 {
                pixels.iter_mut().skip(3).step_by(4).for_each(|a| *a = 255);
            }
            vm.peer(Own::Picture(Picture {
                identity: picture_id(),
                width: a[0] as u32,
                height: a[1] as u32,
                rgba: pixels.into(),
            }))
        },
        "copyPicture" => |vm, a| {
            let mut picture = vm.picture(a[0])?.clone();
            picture.identity = picture_id();
            // It gets its own pixels when one of them changes.
            vm.peer(Own::Picture(picture))
        },
        // A picture from a file in the package, or nothing if it is of an unknown kind.
        "readPicture" => |vm, a| {
            let data = vm.apk.files.file(&vm.text(a[0])?);
            match data.and_then(|data| crate::picture(&data, 1)) {
                Ok(picture) => vm.peer(Own::Picture(picture)),
                Err(text) => {
                    let name = vm.text(a[0])?;
                    vm.problem(format!("{name}: {text}"));
                    Ok(0)
                }
            }
        },
        // What kind of file it is, or nothing. Width, height, and whether it moves go into the numbers.
        "aboutPicture" => |vm, a| {
            let data = file(vm, a)?;
            let Ok(about) = crate::about(&data) else {
                return Ok(0);
            };
            let found = [about.width as i32, about.height as i32, about.moving.into()];
            let Body::Ints(out) = vm.body(a[3])? else {
                return Err(BAD.into());
            };
            out.get_mut(..3).ok_or(BAD)?.copy_from_slice(&found);
            vm.string(about.kind)
        },
        "decodePicture" => |vm, a| {
            let data = file(vm, a)?;
            match crate::picture(&data, a[3].max(1) as u32) {
                Ok(picture) => vm.peer(Own::Picture(picture)),
                Err(text) => {
                    vm.problem(format!("A picture was not read: {text}"));
                    Ok(0)
                }
            }
        },
        "openFilm" => |vm, a| match crate::film::film(file(vm, a)?) {
            Ok(film) => vm.peer(Own::Film(film)),
            Err(_) => Ok(0),
        },
        // For how long each picture is shown, and how often it all runs again.
        "filmTimes" => |vm, a| {
            let Own::Film(film) = vm.own(a[0])? else {
                return Err(BAD.into());
            };
            let mut times = film.times().to_vec();
            times.push(film.again());
            let class = vm.class("[I")?;
            vm.add(class, Body::Ints(times)).map(i64::from)
        },
        "filmNext" => |vm, a| {
            let Own::Film(film) = vm.own_mut(a[0])? else {
                return Err(BAD.into());
            };
            let (width, height) = film.size();
            let Ok(pixels) = film.next() else {
                return Ok(0);
            };
            let picture = Picture {
                identity: picture_id(),
                width,
                height,
                rgba: pixels.into(),
            };
            vm.peer(Own::Picture(picture))
        },
        "pictureWidth" => |vm, a| Ok(vm.picture(a[0])?.width.into()),
        "pictureHeight" => |vm, a| Ok(vm.picture(a[0])?.height.into()),
        "identity" => |vm, a| Ok(vm.picture(a[0])?.identity as i64),
        "getPixels" => |vm, a| pixels(vm, a, false),
        "setPixels" => |vm, a| pixels(vm, a, true),
        "encodePicture" => |vm, a| {
            let png = crate::encode(vm.picture(a[0])?)?;
            let class = vm.class("[B")?;
            let bytes = png.into_iter().map(|b| b as i8).collect();
            vm.add(class, Body::Bytes(bytes)).map(i64::from)
        },
        _ => return None,
    })
}

/// A part of an array of bytes: the array, where it starts, and how long it is.
fn file(vm: &Vm, a: &[i64]) -> Out<Vec<u8>> {
    let bytes = vm.bytes(a[0])?;
    let part = range(a[1], a[1].saturating_add(a[2]), bytes.len(), ARRAY)?;
    Ok(bytes[part].iter().map(|&b| b as u8).collect())
}

/// Copies colours between a picture and an array: the array, where it starts, how far its rows are
/// apart, and the place and size in the picture.
fn pixels(vm: &mut Vm, a: &[i64], write: bool) -> Out {
    let (id, array) = (a[0], a[1]);
    let (offset, stride) = (a[2], a[3]);
    let [x, y, w, h] = [a[4], a[5], a[6], a[7]];
    let (wide, high) = {
        let picture = vm.picture(id)?;
        (i64::from(picture.width), i64::from(picture.height))
    };
    if w <= 0 || h <= 0 {
        return Ok(0);
    }
    let fits = x >= 0 && y >= 0 && x + w <= wide && y + h <= high;
    let len = vm.numbers(array)?.len() as i64;
    let ends = [offset, offset + stride * (h - 1)];
    if !fits || ends.iter().any(|&e| e < 0 || e + w > len) {
        return raise(ARRAY, "pixels outside of the bitmap or the array");
    }
    vm.spent += (w * h / 8) as u64;
    if write {
        let colors = vm.numbers(array)?.to_vec();
        let Own::Picture(picture) = vm.own_mut(id)? else {
            return Err(BAD.into());
        };
        picture.identity = picture_id();
        let out = Arc::make_mut(&mut picture.rgba);
        for j in 0..h {
            let from = (offset + j * stride) as usize;
            let to = ((y + j) * wide + x) as usize * 4;
            let row = out[to..to + w as usize * 4].chunks_exact_mut(4);
            for (pixel, color) in row.zip(&colors[from..]) {
                let [a, r, g, b] = color.to_be_bytes();
                pixel.copy_from_slice(&[r, g, b, a]);
            }
        }
        return Ok(0);
    }
    let rgba = vm.picture(id)?.rgba.clone();
    let Body::Ints(colors) = vm.body(array)? else {
        return Err(BAD.into());
    };
    for j in 0..h {
        let to = (offset + j * stride) as usize;
        let from = ((y + j) * wide + x) as usize * 4;
        let row = rgba[from..from + w as usize * 4].chunks_exact(4);
        for (color, pixel) in colors[to..].iter_mut().zip(row) {
            *color = i32::from_be_bytes([pixel[3], pixel[0], pixel[1], pixel[2]]);
        }
    }
    Ok(0)
}
