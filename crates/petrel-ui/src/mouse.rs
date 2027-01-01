// SPDX-License-Identifier: GPL-3.0-or-later
//! Keyboards and mice from outside: an arrow whose button is a finger, a wheel that scrolls, and keys
//! that write.

use petrel_input::{DeskEvent, Stroke};
use petrel_shell::{HEIGHT, Key, Phase, Shell, WIDTH};

/// The fingers that stand for the button and the wheel. No panel has so many.
const BUTTON: usize = 40;
const WHEEL: usize = 41;
/// Points for each step of the mouse, and for each notch of its wheel.
const SPEED: f32 = 0.35;
const NOTCH: f32 = 80.0;
/// The arrow goes after so many seconds.
const SHOWN: f64 = 6.0;
/// The wheel's finger begins between these, where no edge of the screen has a meaning of its own.
const INNER: (f32, f32) = (130.0, HEIGHT - 160.0);

pub struct Mouse {
    at: (f32, f32),
    down: bool,
    /// When it did something last. None while the arrow is hidden.
    last: Option<f64>,
    scroll: Option<Scroll>,
}

struct Scroll {
    y: f32,
    target: f32,
    turned: f64,
}

impl Default for Mouse {
    fn default() -> Self {
        Self {
            at: (WIDTH / 2.0, HEIGHT / 2.0),
            down: false,
            last: None,
            scroll: None,
        }
    }
}

impl Mouse {
    pub fn take(&mut self, event: DeskEvent, shell: &mut Shell, now: f64) {
        match event {
            DeskEvent::Key(stroke) => {
                shell.write(match stroke {
                    Stroke::Char(c) => Key::Char(c),
                    Stroke::Enter => Key::Enter,
                    Stroke::Delete => Key::Delete,
                    Stroke::Left => Key::Left,
                    Stroke::Right => Key::Right,
                    Stroke::Command(c) => match Key::command(c) {
                        Some(key) => key,
                        None => return,
                    },
                });
                return;
            }
            DeskEvent::Moved(x, y) => {
                self.at.0 = (self.at.0 + x * SPEED).clamp(0.0, WIDTH - 1.0);
                self.at.1 = (self.at.1 + y * SPEED).clamp(0.0, HEIGHT - 1.0);
                if self.down {
                    shell.touch(BUTTON, Phase::Move, self.at.0, self.at.1, now);
                }
            }
            DeskEvent::Button(down) if down != self.down => {
                self.stop(shell, now);
                self.down = down;
                let phase = if down { Phase::Down } else { Phase::Up };
                shell.touch(BUTTON, phase, self.at.0, self.at.1, now);
            }
            DeskEvent::Button(_) => return,
            // There a finger would paint or play.
            DeskEvent::Wheel(_) if self.down || matches!(shell.showing(), "Draw" | "Glide") => {}
            DeskEvent::Wheel(notches) => {
                let scroll = self.scroll.get_or_insert_with(|| {
                    let y = self.at.1.clamp(INNER.0, INNER.1);
                    shell.touch(WHEEL, Phase::Down, self.at.0, y, now);
                    Scroll {
                        y,
                        target: y,
                        turned: now,
                    }
                });
                scroll.target += notches * NOTCH;
                scroll.turned = now;
            }
        }
        self.last = Some(now);
    }

    /// Whether the wheel still moves something.
    pub fn scrolls(&self) -> bool {
        self.scroll.is_some()
    }

    fn stop(&mut self, shell: &mut Shell, now: f64) {
        if let Some(scroll) = self.scroll.take() {
            shell.touch(WHEEL, Phase::Cancel, self.at.0, scroll.y, now);
        }
    }

    /// Before each picture. `finger` is whether one is on the panel. True if the picture changes.
    pub fn guide(&mut self, shell: &mut Shell, finger: bool, now: f64) -> bool {
        let scrolls = self.scrolls();
        if let Some(scroll) = &mut self.scroll {
            let left = scroll.target - scroll.y;
            if left.abs() > 0.5 {
                scroll.y += left * 0.3;
                shell.touch(WHEEL, Phase::Move, self.at.0, scroll.y, now);
            } else if now - scroll.turned > 0.12 {
                self.stop(shell, now);
            }
        }
        let old = self.last.is_some_and(|last| now - last > SHOWN);
        if (finger || old) && !self.down {
            self.last = None;
        }
        shell.set_pointer(self.last.map(|_| self.at)) | scrolls
    }
}

#[cfg(test)]
mod tests {
    use petrel_render::{Scene, Text};

    use super::*;

    struct Desk {
        shell: Shell,
        mouse: Mouse,
        scene: Scene,
        text: Text,
        now: f64,
    }

    impl Desk {
        fn new(pose: &str) -> Self {
            let mut shell = Shell::new();
            shell.pose(pose);
            let mut desk = Self {
                shell,
                mouse: Mouse::default(),
                scene: Scene::default(),
                text: Text::new(),
                now: 0.0,
            };
            desk.frames(60);
            desk
        }

        fn frames(&mut self, count: usize) {
            for _ in 0..count {
                self.now += 1.0 / 120.0;
                self.shell.set_time(self.now, None);
                self.mouse.guide(&mut self.shell, false, self.now);
                let size = (1440, 3168);
                self.shell
                    .frame(1.0 / 120.0, &mut self.scene, &mut self.text, size);
            }
        }

        fn take(&mut self, event: DeskEvent) {
            self.mouse.take(event, &mut self.shell, self.now);
        }

        fn go(&mut self, (x, y): (f32, f32)) {
            let (x0, y0) = self.mouse.at;
            self.take(DeskEvent::Moved((x - x0) / SPEED, (y - y0) / SPEED));
        }

        fn click(&mut self) {
            self.take(DeskEvent::Button(true));
            self.frames(4);
            self.take(DeskEvent::Button(false));
            self.frames(90);
        }
    }

    #[test]
    fn a_click_opens_an_app() {
        let mut desk = Desk::new("home");
        desk.go((153.5, 656.0));
        desk.click();
        assert_eq!(desk.shell.showing(), "Calculator");
        // The button goes down and up between two pictures.
        desk.go((200.0, 870.0));
        desk.take(DeskEvent::Button(true));
        desk.frames(2);
        for _ in 0..10 {
            desk.take(DeskEvent::Moved(0.0, -60.0));
            desk.frames(1);
        }
        desk.take(DeskEvent::Button(false));
        desk.frames(120);
        assert_eq!(desk.shell.showing(), "home", "a drag from the bottom edge");
    }

    #[test]
    fn the_wheel_moves_a_page_and_presses_nothing() {
        let mut desk = Desk::new("settings");
        desk.take(DeskEvent::Moved(0.0, 0.0)); // the arrow is in all pictures
        let picture = |desk: &mut Desk| {
            desk.frames(120);
            desk.scene.len()
        };
        let before = picture(&mut desk);
        for _ in 0..3 {
            desk.take(DeskEvent::Wheel(-1.0));
            desk.frames(6);
        }
        // A page that moves has a bar at its side, and other rows.
        assert_ne!(desk.scene.len(), before);
        desk.frames(120);
        assert!(!desk.mouse.scrolls());
        assert_eq!(desk.shell.showing(), "Settings");
        for _ in 0..5 {
            desk.take(DeskEvent::Wheel(1.0));
            desk.frames(6);
        }
        desk.frames(60); // the bar fades
        assert_eq!(picture(&mut desk), before, "back where it was");
    }

    #[test]
    fn the_arrow_stays_on_the_screen_and_goes() {
        let mut desk = Desk::new("home");
        desk.take(DeskEvent::Moved(-9e5, 9e5));
        assert_eq!(desk.mouse.at, (0.0, HEIGHT - 1.0));
        desk.frames(1);
        assert!(desk.mouse.last.is_some());
        desk.frames(800);
        assert!(desk.mouse.last.is_none());
        desk.take(DeskEvent::Moved(1.0, 0.0));
        assert!(desk.mouse.guide(&mut desk.shell, false, desk.now));
        desk.mouse.guide(&mut desk.shell, true, desk.now);
        assert!(desk.mouse.last.is_none(), "a finger is enough");
    }
}
