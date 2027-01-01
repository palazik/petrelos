// SPDX-License-Identifier: GPL-3.0-or-later
//! Keyboards and mice that come and go, over Bluetooth or a cable.

use std::collections::HashSet;
use std::ffi::OsString;
use std::io;
use std::os::fd::{AsFd, BorrowedFd};
use std::os::unix::fs::DirEntryExt;
use std::path::Path;

use evdev::{BusType, Device, EventSummary, KeyCode, LedCode, RelativeAxisCode};

/// Whether it came from outside. The phone's own keys and its panel say that they are on the bus 0 or
/// `BUS_HOST`.
pub(crate) fn is_outside(device: &Device) -> bool {
    matches!(
        device.input_id().bus_type(),
        BusType::BUS_BLUETOOTH | BusType::BUS_USB
    )
}

/// What a key writes or does in a text.
#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum Stroke {
    Char(char),
    Enter,
    Delete,
    Left,
    Right,
    /// A letter with Ctrl, as it is without shift.
    Command(char),
}

#[derive(Debug, Clone, Copy, PartialEq)]
pub enum DeskEvent {
    Key(Stroke),
    /// The mouse moved by this much: right and down, in its own steps.
    Moved(f32, f32),
    /// Its left button.
    Button(bool),
    /// Its wheel turned by so many notches, away from the user if positive.
    Wheel(f32),
}

/// All keyboards and mice from outside.
#[derive(Default)]
pub struct Desk {
    tools: Vec<Tool>,
    /// What was there at the last look and could be opened, also what is neither.
    seen: HashSet<Node>,
}

/// A file in /dev/input. Names are used again for other devices, but then the file is a new one, and
/// so is its number.
type Node = (OsString, u64);

struct Tool {
    node: Node,
    device: Device,
    writer: Writer,
    /// Its left button is down.
    button: bool,
}

impl Desk {
    /// Looks for new ones. Cheap, as long as there are none: call it about once a second.
    pub fn look(&mut self) {
        const FOLDER: &str = "/dev/input";
        for node in self.new_nodes(Path::new(FOLDER)) {
            // Without an answer it is not seen yet, and is tried again at the next look.
            let Ok(device) = Device::open(Path::new(FOLDER).join(&node.0)) else {
                continue;
            };
            self.seen.insert(node.clone());
            let writes = device.supported_keys().is_some_and(|keys| {
                keys.contains(KeyCode::KEY_A) && keys.contains(KeyCode::KEY_ENTER)
            });
            let points = device
                .supported_relative_axes()
                .is_some_and(|axes| axes.contains(RelativeAxisCode::REL_X));
            if is_outside(&device) && (writes || points) && device.set_nonblocking(true).is_ok() {
                println!(
                    "input: a {} from outside",
                    if writes { "keyboard" } else { "mouse" }
                );
                self.tools.push(Tool {
                    node,
                    device,
                    writer: Writer::default(),
                    button: false,
                });
            }
        }
    }

    /// Forgets what is gone, and returns what was not seen before. Tools that are gone end in
    /// `events`, which also lets go of their buttons.
    fn new_nodes(&mut self, folder: &Path) -> Vec<Node> {
        let Ok(folder) = std::fs::read_dir(folder) else {
            return Vec::new();
        };
        let nodes = folder
            .flatten()
            .map(|entry| (entry.file_name(), entry.ino()));
        let now: HashSet<Node> = nodes
            .filter(|(name, _)| name.as_encoded_bytes().starts_with(b"event"))
            .collect();
        self.seen.retain(|node| now.contains(node));
        now.difference(&self.seen).cloned().collect()
    }

    /// What happened since the last call. Does not wait.
    pub fn events(&mut self) -> Vec<DeskEvent> {
        let mut found = Vec::new();
        self.tools.retain_mut(|tool| {
            loop {
                match tool.device.fetch_events() {
                    Ok(events) => {
                        for event in events {
                            let event = event.destructure();
                            if let EventSummary::Key(_, KeyCode::BTN_LEFT, value) = event {
                                tool.button = value != 0;
                            }
                            found.extend(tool.writer.take(event));
                        }
                    }
                    Err(error) if error.kind() == io::ErrorKind::WouldBlock => return true,
                    Err(_) => {
                        // It is gone. The next one can have its name, so that is new again.
                        self.seen.remove(&tool.node);
                        // And its button must not stay down.
                        found.extend(tool.button.then_some(DeskEvent::Button(false)));
                        return false;
                    }
                }
            }
        });
        found
    }

    pub fn fds(&self) -> impl Iterator<Item = BorrowedFd<'_>> {
        self.tools.iter().map(|tool| tool.device.as_fd())
    }
}

/// Makes letters of keys, as on an English (US) keyboard.
#[derive(Default)]
struct Writer {
    /// The shift keys that are down.
    shift: [bool; 2],
    /// Keys that make a command of a letter: control, alt and the one with the sign.
    command: [bool; 5],
    capitals: bool,
}

const COMMANDS: [KeyCode; 5] = [
    KeyCode::KEY_LEFTCTRL,
    KeyCode::KEY_RIGHTCTRL,
    KeyCode::KEY_LEFTALT,
    KeyCode::KEY_LEFTMETA,
    KeyCode::KEY_RIGHTMETA,
];

impl Writer {
    fn take(&mut self, event: EventSummary) -> Option<DeskEvent> {
        match event {
            EventSummary::Key(_, KeyCode::BTN_LEFT, value) => Some(DeskEvent::Button(value != 0)),
            EventSummary::Key(_, key, value) => {
                // 2 is the kernel repeating a key that is held.
                let (down, first) = (value != 0, value == 1);
                if let Some(i) = COMMANDS.iter().position(|&command| command == key) {
                    self.command[i] = down;
                    return None;
                }
                match key {
                    KeyCode::KEY_LEFTSHIFT => self.shift[0] = down,
                    KeyCode::KEY_RIGHTSHIFT => self.shift[1] = down,
                    KeyCode::KEY_CAPSLOCK if first => self.capitals ^= true,
                    _ if down && !self.command.contains(&true) => {
                        return self.stroke(key).map(DeskEvent::Key);
                    }
                    _ if down && self.controls() => {
                        let plain = Self::default();
                        if let Some(Stroke::Char(c)) = plain.stroke(key) {
                            return Some(DeskEvent::Key(Stroke::Command(c)));
                        }
                    }
                    _ => {}
                }
                None
            }
            EventSummary::RelativeAxis(_, axis, value) => match axis {
                RelativeAxisCode::REL_X => Some(DeskEvent::Moved(value as f32, 0.0)),
                RelativeAxisCode::REL_Y => Some(DeskEvent::Moved(0.0, value as f32)),
                RelativeAxisCode::REL_WHEEL => Some(DeskEvent::Wheel(value as f32)),
                _ => None,
            },
            // The kernel tells it when something else switched the light.
            EventSummary::Led(_, LedCode::LED_CAPSL, value) => {
                self.capitals = value != 0;
                None
            }
            _ => None,
        }
    }

    /// Whether Ctrl is down, and nothing else that makes commands.
    fn controls(&self) -> bool {
        let [left, right, others @ ..] = self.command;
        (left || right) && !others.contains(&true)
    }

    fn stroke(&self, key: KeyCode) -> Option<Stroke> {
        let code = usize::from(key.code());
        let shift = self.shift.contains(&true);
        // The rows of the keyboard, by the kernel's numbers.
        let rows: [(usize, &str, &str); 4] = [
            (2, "1234567890-=", "!@#$%^&*()_+"),
            (16, "qwertyuiop[]", "QWERTYUIOP{}"),
            (30, "asdfghjkl;'`", "ASDFGHJKL:\"~"),
            (43, "\\zxcvbnm,./", "|ZXCVBNM<>?"),
        ];
        for (start, plain, shifted) in rows {
            let at = code.wrapping_sub(start);
            let Some(c) = plain.chars().nth(at) else {
                continue;
            };
            let large = shift ^ (self.capitals && c.is_ascii_alphabetic());
            let row = if large { shifted } else { plain };
            return row.chars().nth(at).map(Stroke::Char);
        }
        let number = |c| Some(Stroke::Char(c));
        match key {
            KeyCode::KEY_SPACE => number(' '),
            KeyCode::KEY_ENTER | KeyCode::KEY_KPENTER => Some(Stroke::Enter),
            KeyCode::KEY_BACKSPACE => Some(Stroke::Delete),
            KeyCode::KEY_LEFT => Some(Stroke::Left),
            KeyCode::KEY_RIGHT => Some(Stroke::Right),
            KeyCode::KEY_KP0 => number('0'),
            KeyCode::KEY_KP1 => number('1'),
            KeyCode::KEY_KP2 => number('2'),
            KeyCode::KEY_KP3 => number('3'),
            KeyCode::KEY_KP4 => number('4'),
            KeyCode::KEY_KP5 => number('5'),
            KeyCode::KEY_KP6 => number('6'),
            KeyCode::KEY_KP7 => number('7'),
            KeyCode::KEY_KP8 => number('8'),
            KeyCode::KEY_KP9 => number('9'),
            KeyCode::KEY_KPDOT => number('.'),
            KeyCode::KEY_KPPLUS => number('+'),
            KeyCode::KEY_KPMINUS => number('-'),
            KeyCode::KEY_KPASTERISK => number('*'),
            KeyCode::KEY_KPSLASH => number('/'),
            _ => None,
        }
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn a_name_that_is_used_again_is_new() {
        let folder = std::env::temp_dir().join(format!("petrel-desk-{}", std::process::id()));
        std::fs::create_dir_all(&folder).unwrap();
        let (place, other) = (folder.join("event5"), folder.join("other"));
        std::fs::write(&place, "").unwrap();
        std::fs::write(folder.join("mouse0"), "").unwrap();
        let mut desk = Desk::default();
        let names = |nodes: &[Node]| nodes.iter().map(|node| node.0.clone()).collect::<Vec<_>>();
        let first = desk.new_nodes(&folder);
        assert_eq!(names(&first), ["event5"]);
        assert_eq!(desk.new_nodes(&folder), first, "it could not be opened yet");
        desk.seen.extend(first.clone());
        assert_eq!(desk.new_nodes(&folder), []);
        // Another device comes between two looks. Both files are there at once, so that the second
        // cannot get the number of the first.
        std::fs::write(&other, "").unwrap();
        std::fs::rename(&other, &place).unwrap();
        let second = desk.new_nodes(&folder);
        assert_eq!(names(&second), ["event5"]);
        assert_ne!(second, first);
        desk.seen.extend(second);
        std::fs::remove_file(&place).unwrap();
        assert_eq!(desk.new_nodes(&folder), []);
        assert!(desk.seen.is_empty());
        std::fs::remove_dir_all(&folder).unwrap();
    }

    fn press(writer: &mut Writer, key: KeyCode, value: i32) -> Option<DeskEvent> {
        writer.take(EventSummary::Key(
            evdev::KeyEvent::new(key, value),
            key,
            value,
        ))
    }

    fn written(writer: &mut Writer, keys: &[KeyCode]) -> String {
        let mut text = String::new();
        for &key in keys {
            if let Some(DeskEvent::Key(Stroke::Char(c))) = press(writer, key, 1) {
                text.push(c);
            }
            press(writer, key, 0);
        }
        text
    }

    #[test]
    fn writes_what_is_on_the_keys() {
        use KeyCode as K;
        let mut writer = Writer::default();
        let keys = [
            K::KEY_A,
            K::KEY_Z,
            K::KEY_M,
            K::KEY_P,
            K::KEY_L,
            K::KEY_1,
            K::KEY_0,
            K::KEY_MINUS,
            K::KEY_EQUAL,
            K::KEY_SEMICOLON,
            K::KEY_APOSTROPHE,
            K::KEY_GRAVE,
            K::KEY_BACKSLASH,
            K::KEY_COMMA,
            K::KEY_DOT,
            K::KEY_SLASH,
            K::KEY_LEFTBRACE,
            K::KEY_RIGHTBRACE,
            K::KEY_SPACE,
        ];
        assert_eq!(written(&mut writer, &keys), "azmpl10-=;'`\\,./[] ");
        press(&mut writer, K::KEY_RIGHTSHIFT, 1);
        assert_eq!(written(&mut writer, &keys), "AZMPL!)_+:\"~|<>?{} ");
        press(&mut writer, K::KEY_CAPSLOCK, 1);
        assert_eq!(written(&mut writer, &keys[..6]), "azmpl!");
        press(&mut writer, K::KEY_RIGHTSHIFT, 0);
        assert_eq!(written(&mut writer, &keys[..6]), "AZMPL1");
    }

    #[test]
    fn a_command_is_no_letter_and_a_held_key_repeats() {
        let mut writer = Writer::default();
        press(&mut writer, KeyCode::KEY_LEFTCTRL, 1);
        let copy = Some(DeskEvent::Key(Stroke::Command('c')));
        assert_eq!(press(&mut writer, KeyCode::KEY_C, 1), copy);
        assert_eq!(press(&mut writer, KeyCode::KEY_BACKSPACE, 1), None);
        press(&mut writer, KeyCode::KEY_LEFTALT, 1);
        assert_eq!(press(&mut writer, KeyCode::KEY_C, 1), None);
        press(&mut writer, KeyCode::KEY_LEFTALT, 0);
        press(&mut writer, KeyCode::KEY_LEFTCTRL, 0);
        let c = Some(DeskEvent::Key(Stroke::Char('c')));
        assert_eq!(press(&mut writer, KeyCode::KEY_C, 1), c);
        assert_eq!(press(&mut writer, KeyCode::KEY_C, 2), c);
        assert_eq!(press(&mut writer, KeyCode::KEY_C, 0), None);
        assert_eq!(press(&mut writer, KeyCode::KEY_POWER, 1), None);
        let delete = Some(DeskEvent::Key(Stroke::Delete));
        assert_eq!(press(&mut writer, KeyCode::KEY_BACKSPACE, 1), delete);
    }
}
