// SPDX-License-Identifier: GPL-3.0-or-later
//! Events, time, and what an app keeps.
use super::*;
use crate::store::Stored;
use crate::vm::host::Event;
use crate::wish::{LONGEST_WISH, Wish};
use app::Touch;

/// How long an app waits for the clipboard, in milliseconds.
const PASTE_TIME: i64 = 500;

impl Vm {
    /// A text for somebody to read, or something that stands for it.
    fn short(&self, id: i64) -> Out<String> {
        Ok(self.text(id)?.chars().take(2000).collect())
    }
}

pub(super) fn find(name: &str) -> Option<Native> {
    world(name)
        .or_else(|| settings(name))
        .or_else(|| files(name))
        .or_else(|| resources::find(name))
}

fn world(name: &str) -> Option<Native> {
    Some(match name {
        // The next thing that happened, as a number, and where.
        "event" => |vm, a| {
            let Some(event) = vm.host.inbox.pop_front() else {
                return Ok(0);
            };
            let density = vm.host.screen.density;
            let (kind, x, y) = match event {
                Event::Touch(Touch::Down, x, y) => (1, x, y),
                Event::Touch(Touch::Up, x, y) => (2, x, y),
                Event::Touch(Touch::Move, x, y) => (3, x, y),
                Event::Touch(Touch::Cancel, x, y) => (4, x, y),
                Event::Text(text) => {
                    vm.host.typed = text;
                    (5, 0., 0.)
                }
                Event::Backspace => (6, 0., 0.),
                Event::Back => (7, 0., 0.),
                Event::Pause => (8, 0., 0.),
                Event::Resume => (9, 0., 0.),
                Event::Online => (10, 0., 0.),
                Event::Notice(key) => {
                    vm.host.typed = key;
                    (11, 0., 0.)
                }
            };
            let Body::Ints(out) = vm.body(a[0])? else {
                return Err(BAD.into());
            };
            for (out, v) in out.iter_mut().zip([x * density, y * density]) {
                *out = v.to_bits() as i32;
            }
            Ok(kind)
        },
        "typed" => |vm, _| {
            let text = std::mem::take(&mut vm.host.typed);
            vm.string(&text)
        },
        // Rests until a time or an event.
        "park" => |vm, a| {
            if vm.host.inbox.is_empty() {
                // Less than zero is a time that never comes.
                let at = if a[0] < 0 { i64::MAX } else { a[0] };
                return Err(Stop::Wait(State::Park(at)));
            }
            Ok(0)
        },
        "wake" => |vm, _| {
            vm.unpark(0);
            Ok(0)
        },
        // Where a line ends in some letters, or the end of them.
        "line" => |vm, a| {
            let (from, to) = (a[1].max(0) as usize, a[2].max(0) as usize);
            let Body::Chars(all) = vm.body(a[0])? else {
                return Err(BAD.into());
            };
            let part = all.get(from..to).ok_or(BAD)?;
            let long = part.iter().position(|c| matches!(c, 10 | 13));
            let long = long.unwrap_or(part.len());
            vm.spent += long as u64 / 8;
            Ok((from + long) as i64)
        },
        "ticking" => |vm, _| Ok(vm.ticking.into()),
        "now" => |vm, _| Ok(vm.clock()),
        "epoch" => |vm, _| Ok(vm.host.clock.epoch_ms.saturating_add(vm.clock())),
        "ahead" => |vm, _| Ok(vm.host.clock.ahead.into()),
        "nanos" => |vm, _| {
            let now = vm.clock().saturating_mul(1_000_000);
            vm.host.nanos = now.max(vm.host.nanos + 100);
            Ok(vm.host.nanos)
        },
        "width" => |vm, _| Ok((vm.host.screen.width * vm.host.screen.density) as i64),
        "height" => |vm, _| Ok((vm.host.screen.height * vm.host.screen.density) as i64),
        "turn" => |vm, a| vm.turn_screen(a[0] != 0).map(i64::from),
        "density" => |vm, _| Ok(bits(vm.host.screen.density)),
        "dark" => |vm, _| Ok(vm.host.screen.dark.into()),
        "title" => |vm, a| {
            vm.host.title = vm.text(a[0])?.chars().take(200).collect();
            Ok(0)
        },
        "toast" => |vm, a| {
            vm.host.toast = Some(vm.text(a[0])?.chars().take(1000).collect());
            Ok(0)
        },
        "vibrate" => |vm, a| {
            if let Some(vibrate) = &mut vm.host.vibrator {
                vibrate(a[0].clamp(0, 10_000) as u64);
            }
            Ok(0)
        },
        "keyboard" => |vm, a| {
            vm.host.keyboard = a[0] != 0;
            Ok(0)
        },
        "finish" => |vm, _| {
            vm.host.finished = true;
            Err(Stop::Wait(State::Until(i64::MAX)))
        },
        "notice" => |vm, a| {
            let (key, title, text) = (vm.short(a[0])?, vm.short(a[1])?, vm.short(a[2])?);
            let quiet = a[3] != 0;
            vm.host.wish(Wish::Notice {
                key,
                title,
                text,
                quiet,
            });
            Ok(0)
        },
        "withdraw" => |vm, a| {
            let key = vm.short(a[0])?;
            vm.host.wish(Wish::Withdraw { key });
            Ok(0)
        },
        "copy" => |vm, a| {
            let text = vm.text(a[0])?.chars().take(LONGEST_WISH).collect();
            vm.host.has_clip = true;
            vm.host.wish(Wish::Copy { text });
            Ok(0)
        },
        // Rests until somebody says what is in the clipboard.
        "paste" => |vm, _| {
            if !vm.host.has_clip {
                return Ok(0);
            }
            if let Some(text) = vm.host.clip.take() {
                vm.host.clip_until = None;
                return match text {
                    Some(text) => vm.string(&text),
                    None => Ok(0),
                };
            }
            let now = vm.clock();
            let until = match vm.host.clip_until {
                Some(until) => until,
                None => {
                    vm.host.wish(Wish::Paste);
                    now + PASTE_TIME
                }
            };
            if now >= until {
                vm.host.clip_until = None;
                return Ok(0);
            }
            vm.host.clip_until = Some(until);
            vm.host.clip_for = vm.current;
            Err(Stop::Again(State::Park(until)))
        },
        "browse" => |vm, a| {
            let url = vm.short(a[0])?;
            vm.host.wish(Wish::Browse { url });
            Ok(0)
        },
        "busy" => |vm, a| {
            vm.host.busy = a[0] != 0;
            Ok(0)
        },
        // Something did not work, and the app goes on.
        "problem" => |vm, a| {
            let text = vm.text(a[0])?.chars().take(4000).collect();
            vm.problem(text);
            Ok(0)
        },
        // What an exception says, in the words that the host knows.
        "describe" => |vm, a| {
            let text = vm.described(a[0]);
            vm.string(&text)
        },
        "info" => |vm, a| {
            let info = &vm.apk.info;
            let text = match a[0] {
                0 => info.package.clone(),
                1 => info.label.clone(),
                // Whether there is a way to the internet.
                3 => u8::from(vm.host.online).to_string(),
                4 => u8::from(vm.host.has_clip).to_string(),
                _ => info.main_activity.clone(),
            };
            vm.string(&text)
        },
        _ => return None,
    })
}

const FULL: &str = "No space left on device";

fn settings(name: &str) -> Option<Native> {
    Some(match name {
        "prefKeys" => |vm, a| {
            let keys = vm.host.store.keys(&vm.text(a[0])?);
            vm.strings(&keys)
        },
        // 0 is an old number, 1 text, 2 several texts, and the others are kinds of numbers.
        "prefKind" => |vm, a| {
            Ok(match vm.host.store.pref(&vm.text(a[0])?, &vm.text(a[1])?) {
                None => -1,
                Some(Stored::Num(_)) => 0,
                Some(Stored::Text(_)) => 1,
                Some(Stored::Many(_)) => 2,
                Some(Stored::Typed(kind, _)) => (*kind).into(),
            })
        },
        "prefNumber" => |vm, a| {
            let value = vm.host.store.pref(&vm.text(a[0])?, &vm.text(a[1])?);
            Ok(match value {
                Some(Stored::Num(number) | Stored::Typed(_, number)) => *number,
                _ => 0,
            })
        },
        "prefTexts" => |vm, a| {
            let value = vm
                .host
                .store
                .pref(&vm.text(a[0])?, &vm.text(a[1])?)
                .cloned();
            match value {
                Some(Stored::Text(text)) => vm.strings(&[text]),
                Some(Stored::Many(texts)) => vm.strings(&texts),
                _ => Ok(0),
            }
        },
        "setPref" => |vm, a| {
            let (group, key) = (vm.text(a[0])?, vm.text(a[1])?);
            let value = match a[2] {
                -1 => None,
                1 | 2 => {
                    let Body::Refs(items) = &vm.obj(a[5])?.body else {
                        return Err(BAD.into());
                    };
                    let texts = items.iter().map(|&id| vm.text(id.into()));
                    let mut texts = texts.collect::<Out<Vec<String>>>()?;
                    Some(match (a[2], texts.pop()) {
                        (1, last) => Stored::Text(last.unwrap_or_default()),
                        (_, last) => {
                            texts.extend(last);
                            Stored::Many(texts)
                        }
                    })
                }
                kind => Some(Stored::Typed(kind.clamp(3, 6) as u8, a[3])),
            };
            Ok(vm.host.store.set_pref(&group, &key, value).into())
        },
        _ => return None,
    })
}

fn files(name: &str) -> Option<Native> {
    Some(match name {
        "fileLength" => |vm, a| {
            let file = vm.host.store.file(&vm.text(a[0])?);
            Ok(file.map_or(-1, |bytes| bytes.len() as i64))
        },
        // Reads from a place into an array, and returns how much that was.
        "fileRead" => |vm, a| {
            let name = vm.text(a[0])?;
            let size = vm.bytes(a[3])?.len();
            let to = range(a[4], a[4].saturating_add(a[5]), size, ARRAY)?;
            let Some(file) = vm.host.store.file(&name) else {
                return raise("java/io/FileNotFoundException", name);
            };
            let rest = usize::try_from(a[1]).ok().and_then(|at| file.get(at..));
            let Some(rest) = rest.filter(|rest| !rest.is_empty()) else {
                return Ok(-1);
            };
            let count = rest.len().min(to.len());
            let part: Vec<i8> = rest[..count].iter().map(|&b| b as i8).collect();
            let Body::Bytes(out) = vm.body(a[3])? else {
                return Err(BAD.into());
            };
            out[to.start..to.start + count].copy_from_slice(&part);
            Ok(count as i64)
        },
        "fileWrite" => |vm, a| {
            let name = vm.text(a[0])?;
            let bytes = vm.bytes(a[3])?;
            let part = range(a[4], a[4].saturating_add(a[5]), bytes.len(), ARRAY)?;
            let bytes: Vec<u8> = bytes[part].iter().map(|&b| b as u8).collect();
            let at = index(a[1], usize::MAX, ARRAY)?;
            let time = vm.host.clock.epoch_ms.saturating_add(vm.clock());
            if !vm.host.store.write(&name, at, &bytes, time) {
                return raise("java/io/IOException", FULL);
            }
            Ok(0)
        },
        "fileCut" => |vm, a| {
            let (name, len) = (vm.text(a[0])?, index(a[1], usize::MAX, ARRAY)?);
            Ok(vm.host.store.cut(&name, len).into())
        },
        "fileDelete" => |vm, a| {
            let name = vm.text(a[0])?;
            Ok(vm.host.store.remove(&name).into())
        },
        "fileRename" => |vm, a| {
            let (from, to) = (vm.text(a[0])?, vm.text(a[1])?);
            Ok(vm.host.store.rename(&from, &to).into())
        },
        "fileTime" => |vm, a| Ok(vm.host.store.time(&vm.text(a[0])?)),
        "setFileTime" => |vm, a| {
            let name = vm.text(a[0])?;
            vm.host.store.set_time(&name, a[1]);
            Ok(0)
        },
        "fileNames" => |vm, a| {
            let start = vm.text(a[0])?;
            let names: Vec<String> = vm.host.store.names(&start).map(str::to_owned).collect();
            vm.spent += names.len() as u64 * 8;
            vm.strings(&names)
        },
        // Files of the package.
        "packed" => |vm, a| {
            let name = vm.text(a[0])?;
            let Ok(data) = vm.apk.files.file(&name) else {
                return Ok(0);
            };
            vm.charge(data.len())?;
            vm.heap.used -= data.len();
            let class = vm.class("[B")?;
            let data = data.into_iter().map(|b| b as i8).collect();
            vm.add(class, Body::Bytes(data)).map(i64::from)
        },
        "packedNames" => |vm, a| {
            let start = vm.text(a[0])?;
            let names = vm.apk.files.names().filter(|name| name.starts_with(&start));
            let names: Vec<String> = names.take(10_000).map(str::to_owned).collect();
            vm.strings(&names)
        },
        _ => return None,
    })
}
