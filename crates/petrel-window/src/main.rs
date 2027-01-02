// SPDX-License-Identifier: GPL-3.0-or-later
//! Runs the PetrelOS shell in a window on a PC, or saves pictures of it.
//!
//!   petrel-window                       a window; the mouse is a finger, Escape the power key
//!   petrel-window shot <dir> [state]..  pictures at the phone's resolution. "opening@0.3" is a
//!                                       movement on its way, "dark-home" and "plain-home" are
//!                                       with dark apps and without blur
//!                                       "apk:FILE:open:200,300" opens an Android app and taps there,
//!                                       "50,200>300,200" is a swipe
//!                                       "net:weather:Riga" does it with the real internet, and
//!                                       "|200,300" after that taps there
//!   petrel-window record <file> [state] a film of a state, or of a short tour. After the state, "+"
//!                                       and a tap or a swipe, as above. `FULL=1` is the full size
//!
//! `PETREL_APPS` may name a folder with .apk files. They are then in Downloads.

mod folder;
mod live;
mod record;
mod shot;
mod vulkan;

use std::error::Error;
use std::sync::Arc;
use std::time::{Duration, Instant, SystemTime, UNIX_EPOCH};

use petrel_android::Android;
use petrel_files::Files;
use petrel_net::Net;
use petrel_shell::{HEIGHT, Key, Meter, Phase, Request, Shell, WIDTH};
use winit::application::ApplicationHandler;
use winit::dpi::LogicalSize;
use winit::event::{ElementState, KeyEvent, MouseButton, TouchPhase, WindowEvent};
use winit::event_loop::{ActiveEventLoop, ControlFlow, EventLoop};
use winit::keyboard::{Key as Pressed, NamedKey};
use winit::window::{Window, WindowId};

use folder::Folder;
use vulkan::Surface;

fn main() -> Result<(), Box<dyn Error>> {
    petrel_android::run_if_asked();
    let arguments: Vec<String> = std::env::args().skip(1).collect();
    if arguments.first().is_some_and(|a| a == "shot") {
        let folder = arguments.get(1).ok_or("shot needs a folder")?;
        return shot::save(folder.as_ref(), &arguments[2..]);
    }
    if arguments.first().is_some_and(|a| a == "record") {
        let file = arguments.get(1).ok_or("record needs a file")?;
        return record::save(file.as_ref(), arguments.get(2).map(String::as_str));
    }
    let events = EventLoop::new()?;
    // A folder of its own plays the phone's root, so that nothing of the PC can be reached.
    let folder = Folder::new()?;
    folder.bring_apps()?;
    let bell = events.create_proxy();
    let other = events.create_proxy();
    let third = events.create_proxy();
    let files = Files::start(folder.path().to_owned(), move || {
        let _ = bell.send_event(());
    });
    let mut android = folder.android(move || {
        let _ = other.send_event(());
    })?;
    let net = Net::start(folder.path().to_owned(), move || {
        let _ = third.send_event(());
    });
    if let Some(connect) = net.for_apps() {
        android.set_net(connect);
    }
    events.set_control_flow(ControlFlow::Wait);
    let mut app = App {
        shell: Shell::new(),
        files,
        android,
        net,
        meter: Meter::default(),
        view: None,
        began: Instant::now(),
        last: None,
        tick: None,
        cursor: (0.0, 0.0),
        down: false,
        commands: false,
        power: None,
        asleep: false,
        error: None,
    };
    app.shell.wake();
    app.shell.set_zone(zone());
    events.run_app(&mut app)?;
    app.error.map_or(Ok(()), Err)
}

fn utc() -> i64 {
    let now = SystemTime::now().duration_since(UNIX_EPOCH);
    now.map_or(0, |time| time.as_secs() as i64)
}

/// Local time, in minutes from UTC. Asks the system for it: "+0530".
fn zone() -> i64 {
    let answer = std::process::Command::new("date").arg("+%z").output();
    let text = answer.map_or(String::new(), |answer| {
        String::from_utf8_lossy(&answer.stdout).into_owned()
    });
    let number: i64 = text.trim().parse().unwrap_or(0);
    number / 100 * 60 + number % 100
}

struct App {
    shell: Shell,
    files: Files,
    android: Android,
    net: Net,
    meter: Meter,
    view: Option<(Surface, Arc<Window>)>,
    began: Instant,
    /// When the last frame was drawn, while things are moving.
    last: Option<Instant>,
    tick: Option<Instant>,
    cursor: (f32, f32),
    down: bool,
    /// Ctrl is down.
    commands: bool,
    /// Since when the power key is down.
    power: Option<Instant>,
    /// The phone's screen would be off.
    asleep: bool,
    error: Option<Box<dyn Error>>,
}

impl App {
    fn touch(&mut self, phase: Phase, x: f64, y: f64) {
        let Some((_, window)) = &self.view else {
            return;
        };
        let size = window.inner_size();
        let x = x as f32 / size.width as f32 * WIDTH;
        let y = y as f32 / size.height as f32 * HEIGHT;
        self.cursor = (x, y);
        self.shell
            .touch(0, phase, x, y, self.began.elapsed().as_secs_f64());
        window.request_redraw();
    }

    fn sleep(&mut self) {
        self.asleep = true;
        self.shell.set_lit(false);
        self.shell.fall_asleep();
    }

    fn key(&mut self, event: &KeyEvent) {
        let pressed = event.state == ElementState::Pressed;
        let write = |key: &Pressed| match key {
            Pressed::Named(NamedKey::Backspace) => vec![Key::Delete],
            Pressed::Named(NamedKey::Enter) => vec![Key::Enter],
            Pressed::Named(NamedKey::ArrowLeft) => vec![Key::Left],
            Pressed::Named(NamedKey::ArrowRight) => vec![Key::Right],
            Pressed::Named(NamedKey::Space) => vec![Key::Char(' ')],
            Pressed::Character(text) if self.commands => {
                text.chars().filter_map(Key::command).collect()
            }
            Pressed::Character(text) => text.chars().map(Key::Char).collect(),
            _ => Vec::new(),
        };
        if event.logical_key != Pressed::Named(NamedKey::Escape) {
            if pressed && !self.asleep {
                for key in write(&event.logical_key) {
                    self.shell.write(key);
                }
            }
        } else if event.repeat {
        } else if !pressed {
            if self.power.take().is_some() {
                self.sleep();
            }
        } else if self.asleep {
            self.asleep = false;
            self.shell.set_lit(true);
            if self.shell.is_dark() {
                self.shell.lock();
                self.shell.wake();
            } else {
                self.shell.rise();
            }
        } else {
            self.power = Some(Instant::now());
        }
        if let Some((_, window)) = &self.view {
            window.request_redraw();
        }
    }

    fn draw(&mut self) -> Result<(), Box<dyn Error>> {
        let Some((surface, window)) = &mut self.view else {
            return Ok(());
        };
        let now = Instant::now();
        // Held long enough, the key opens the menu.
        let long = Duration::from_millis(500);
        if self.power.is_some_and(|since| now - since > long) {
            self.power = None;
            self.shell.show_power_menu();
        }
        let dt = self.last.map_or(1.0 / 120.0, |t| (now - t).as_secs_f64());
        self.shell
            .set_time(self.began.elapsed().as_secs_f64(), Some(utc()));
        for request in self.shell.requests() {
            match request {
                Request::Lock => self.shell.lock(),
                Request::ScreenOff => {
                    self.asleep = true;
                    self.shell.set_lit(false);
                    self.shell.fall_asleep();
                }
                // A window has no phone to switch off.
                Request::Restart | Request::PowerOff | Request::Measure | Request::Rush => {}
            }
        }
        let size = window.inner_size();
        self.files.exchange(&mut self.shell);
        self.android.exchange(&mut self.shell);
        self.net.exchange(&mut self.shell);
        let moving = surface.draw((size.width, size.height), &mut self.shell, dt.min(0.05))?;
        self.last = moving.then_some(now);
        // What was asked for in this frame goes out at once, also if it was the last one for now.
        let news = self.files.exchange(&mut self.shell)
            | self.android.exchange(&mut self.shell)
            | self.net.exchange(&mut self.shell);
        if moving || news || self.power.is_some() {
            window.request_redraw();
        }
        Ok(())
    }
}

impl ApplicationHandler for App {
    /// Draws again for the clock's next second.
    fn about_to_wait(&mut self, events: &ActiveEventLoop) {
        let now = Instant::now();
        if self.tick.is_none_or(|tick| now >= tick) {
            let tick = now + Duration::from_secs(1);
            self.tick = Some(tick);
            if self.shell.wants_health() {
                self.shell.set_health(self.meter.measure());
            }
            events.set_control_flow(ControlFlow::WaitUntil(tick));
            if let Some((_, window)) = &self.view {
                window.request_redraw();
            }
        }
    }

    /// There is news about files, from Android apps or from the internet.
    fn user_event(&mut self, _: &ActiveEventLoop, (): ()) {
        if let Some((_, window)) = &self.view {
            window.request_redraw();
        }
    }

    fn resumed(&mut self, events: &ActiveEventLoop) {
        if self.view.is_some() {
            return;
        }
        // The phone's shape, at a size that fits most screens.
        let height = 860.0;
        let size = LogicalSize::new(height * WIDTH as f64 / HEIGHT as f64, height);
        let attributes = Window::default_attributes()
            .with_title("PetrelOS")
            .with_inner_size(size)
            .with_min_inner_size(size)
            .with_resizable(false);
        let made = events
            .create_window(attributes)
            .map_err(Box::<dyn Error>::from)
            .and_then(|window| {
                let window = Arc::new(window);
                Ok((Surface::new(window.clone())?, window))
            });
        match made {
            Ok(view) => {
                view.1.request_redraw();
                self.view = Some(view);
            }
            Err(error) => {
                self.error = Some(error);
                events.exit();
            }
        }
    }

    fn window_event(&mut self, events: &ActiveEventLoop, _: WindowId, event: WindowEvent) {
        match event {
            WindowEvent::CloseRequested => events.exit(),
            WindowEvent::KeyboardInput { event, .. } => self.key(&event),
            WindowEvent::ModifiersChanged(now) => self.commands = now.state().control_key(),
            WindowEvent::RedrawRequested => {
                if let Err(error) = self.draw() {
                    self.error = Some(error);
                    events.exit();
                }
            }
            WindowEvent::Resized(_) => {
                if let Some((_, window)) = &self.view {
                    window.request_redraw();
                }
            }
            WindowEvent::CursorMoved { position, .. } => {
                if self.down && !self.asleep {
                    self.touch(Phase::Move, position.x, position.y);
                } else if let Some((_, window)) = &self.view {
                    let size = window.inner_size();
                    self.cursor = (
                        position.x as f32 / size.width as f32 * WIDTH,
                        position.y as f32 / size.height as f32 * HEIGHT,
                    );
                }
            }
            WindowEvent::MouseInput {
                state,
                button: MouseButton::Left,
                ..
            } => {
                self.down = state == ElementState::Pressed;
                let phase = if self.down { Phase::Down } else { Phase::Up };
                if self.asleep && self.down {
                    return; // the screen is off
                }
                let (x, y) = self.cursor;
                self.shell
                    .touch(0, phase, x, y, self.began.elapsed().as_secs_f64());
                if let Some((_, window)) = &self.view {
                    window.request_redraw();
                }
            }
            WindowEvent::Touch(touch) => {
                let phase = match touch.phase {
                    TouchPhase::Started => Phase::Down,
                    TouchPhase::Moved => Phase::Move,
                    TouchPhase::Ended => Phase::Up,
                    TouchPhase::Cancelled => Phase::Cancel,
                };
                self.touch(phase, touch.location.x, touch.location.y);
            }
            _ => {}
        }
    }
}
