// SPDX-License-Identifier: GPL-3.0-or-later
//! The card of an Android app. The app itself runs somewhere else and sends what is to be drawn.

use std::sync::Arc;

use petrel_render::{Align, Look, Rect};

use super::{APPS, App, FILES, WEB, face, skin, tile};
use crate::android::{
    ANDROID_SIZE, AndroidCommand, AndroidDraw, AndroidFrame, AndroidLooks, AndroidNews, HEAD,
};
use crate::marking::tidy;
use crate::system::System;
use crate::ui::{Feel, Id, Key, Kind, Style, Ui, id};
use crate::wifi::{fit, readable};
use crate::{BOLD, HEIGHT, MEDIUM, Phase, WIDTH, faded, icons};

const PAGE: Id = id("android");
const FIELD: Id = id("android text");
/// How long a short message stays, in seconds.
const SAID: f64 = 3.0;
/// Said whenever an app reads the clipboard.
const PASTED: &str = "It has read the clipboard";

/// What a new file is called, if an app wants it to be called like this.
fn file_name(wanted: &str) -> String {
    let name = readable(&wanted.replace(['/', '\\'], " "), 100);
    match name.trim_start_matches(['.', ' ']) {
        "" => "Untitled".to_owned(),
        name => name.to_owned(),
    }
}

enum State {
    /// It does not run.
    Off,
    /// It was asked to run.
    Starts,
    Runs,
    /// It stopped, and not by itself.
    Broke(String),
}

pub(super) struct Android {
    slot: usize,
    state: State,
    /// It was opened, and has to run.
    wanted: bool,
    /// Its card was thrown away.
    thrown: bool,
    frame: Option<Arc<AndroidFrame>>,
    /// Whether it was drawn since the last look, and whether it knows that somebody sees it.
    drawn: bool,
    seen: bool,
    /// The finger that it follows, and where it was last.
    finger: Option<usize>,
    touched: f32,
    /// Whether the keyboard was asked for.
    types: bool,
    says: Option<(String, f64)>,
    /// The notification that led here.
    notice: Option<String>,
    /// Whether there is something in the clipboard.
    clip: bool,
    /// Somebody has come back to it.
    returned: bool,
}

impl Android {
    pub fn new(slot: usize) -> Self {
        Self {
            slot,
            state: State::Off,
            wanted: false,
            thrown: false,
            frame: None,
            drawn: false,
            seen: false,
            finger: None,
            touched: 0.0,
            types: false,
            says: None,
            notice: None,
            clip: false,
            returned: false,
        }
    }

    fn hear(&mut self, ui: &mut Ui) {
        for news in ui.system.android.news(self.slot) {
            // It may tell about something that has been stopped meanwhile.
            if matches!(self.state, State::Off) {
                continue;
            }
            match news {
                AndroidNews::Frame { frame, .. } => {
                    self.state = State::Runs;
                    self.frame = Some(frame);
                }
                AndroidNews::Says { text, .. } => {
                    self.says = Some((readable(&text, 200), ui.now() + SAID));
                }
                AndroidNews::Vibrates { long, .. } => {
                    ui.feel(if long { Feel::Heavy } else { Feel::Tick });
                }
                AndroidNews::Over { why: Some(why), .. } => self.state = State::Broke(why),
                AndroidNews::Over { why: None, .. } => {
                    self.forget();
                    ui.system.android.over.push(APPS.len() + self.slot);
                }
                AndroidNews::Copies { text, .. } => ui.memory.marking.clip = text,
                AndroidNews::Pastes { slot } => {
                    let text = ui.memory.marking.clip.clone();
                    self.says = Some((PASTED.to_owned(), ui.now() + SAID));
                    let text = Some(text);
                    let commands = &mut ui.system.android.commands;
                    commands.push(AndroidCommand::Clip { slot, text });
                }
                AndroidNews::Browses { url, .. } if crate::apps::is_web(&url) => {
                    ui.system.visit = Some((WEB, Some(url)));
                }
                AndroidNews::Picks { slot, types, saves } => {
                    let app = ui.system.guest(slot).map(|guest| guest.info.name.clone());
                    let saves = saves.as_deref().map(file_name);
                    ui.system
                        .android
                        .ask_for_file(slot, app.unwrap_or_default(), types, saves);
                    ui.system.visit = Some((FILES, None));
                }
                AndroidNews::Browses { .. }
                | AndroidNews::Notice { .. }
                | AndroidNews::Withdrawn { .. }
                | AndroidNews::Installed(_)
                | AndroidNews::Looked { .. } => {}
            }
        }
    }

    fn forget(&mut self) {
        self.state = State::Off;
        self.frame = None;
        self.says = None;
        self.finger = None;
        self.types = false;
        self.seen = false;
    }

    fn start(&mut self, ui: &mut Ui) {
        self.wanted = false;
        self.forget();
        let Some(path) = ui.system.guest(self.slot).map(|guest| guest.path.clone()) else {
            return;
        };
        self.state = State::Starts;
        self.seen = true;
        ui.system.android.commands.push(AndroidCommand::Start {
            slot: self.slot,
            path,
            looks: AndroidLooks {
                dark: ui.system.dark,
                bold: ui.system.bold,
                zone: ui.system.zone,
            },
            online: false, // it is filled in when this leaves the shell
        });
        let clip = !ui.memory.marking.clip.is_empty();
        let slot = self.slot;
        let show = AndroidCommand::Show {
            slot,
            seen: true,
            clip,
        };
        ui.system.android.commands.push(show);
        if let Some(key) = self.notice.take() {
            let open = AndroidCommand::OpenNotice { slot, key };
            ui.system.android.commands.push(open);
        }
    }

    /// Fingers and letters go to the app.
    fn send(&mut self, ui: &mut Ui, area: Rect, up: f32) {
        let slot = self.slot;
        let mut commands = Vec::new();
        for s in ui.drag(PAGE, area) {
            if s.phase == Phase::Down && self.finger.is_none() {
                self.finger = Some(s.finger);
            }
            // Android apps get one finger, the first one.
            if self.finger != Some(s.finger) {
                continue;
            }
            let turned = self.frame.as_ref().is_some_and(|frame| frame.turned);
            let (x, y) = if turned {
                (s.y - area.y, area.x + area.w - s.x)
            } else {
                (s.x, s.y - HEAD + up)
            };
            commands.push(AndroidCommand::Touch {
                slot,
                phase: s.phase,
                x,
                y,
            });
            self.touched = if turned { 0.0 } else { y };
            if matches!(s.phase, Phase::Up | Phase::Cancel) {
                self.finger = None;
                // Another tap on a text field brings the keyboard back.
                self.types = false;
            }
        }
        let types = self.frame.as_ref().is_some_and(|frame| frame.types);
        if types && !self.types && self.finger.is_none() {
            ui.focus(FIELD);
        } else if !types && ui.focused(FIELD) {
            ui.unfocus();
        }
        self.types = types;
        for key in ui.typed(FIELD) {
            commands.push(match key {
                Key::Char(c) => AndroidCommand::Type {
                    slot,
                    text: c.to_string(),
                },
                Key::Enter => AndroidCommand::Type {
                    slot,
                    text: "\n".to_owned(),
                },
                Key::Delete => AndroidCommand::Delete(slot),
                Key::Paste if !ui.memory.marking.clip.is_empty() => AndroidCommand::Type {
                    slot,
                    text: tidy(&ui.memory.marking.clip, true),
                },
                _ => continue,
            });
        }
        ui.system.android.commands.append(&mut commands);
    }

    /// The name, and the way back.
    fn head(&mut self, ui: &mut Ui, name: &str) {
        let ink = ui.theme.ink;
        let back = id("android back");
        if ui.tap(back, Rect::new(4.0, 48.0, 60.0, 44.0)) {
            let command = AndroidCommand::Back(self.slot);
            match self.state {
                State::Runs => ui.system.android.commands.push(command),
                _ => ui.system.android.over.push(APPS.len() + self.slot),
            }
        }
        let down = ui.pressed(back);
        ui.p.icon(34.0 - down * 4.0, 70.0, icons::BACK, 24.0, ink);
        let name = fit(ui.p, name, 17.0, BOLD, WIDTH - 128.0);
        ui.p.text(
            WIDTH / 2.0,
            76.0,
            &name,
            17.0,
            BOLD,
            faded(ink, 0.8),
            Align::Center,
        );
    }

    fn broke(&mut self, ui: &mut Ui, name: &str, why: &str) {
        let soft = faded(ui.theme.ink, 0.62);
        ui.y = 250.0;
        let title = fit(ui.p, &format!("{name} stopped"), 24.0, BOLD, WIDTH - 56.0);
        let ink = ui.theme.ink;
        ui.p.text(28.0, ui.y, &title, 24.0, BOLD, ink, Align::Left);
        ui.y += 34.0;
        let tall = ui.paragraph(28.0, ui.y, WIDTH - 56.0, why, 16.0, MEDIUM, soft);
        ui.y += tall + 14.0;
        let r = Rect::new(28.0, ui.y, WIDTH - 56.0, 52.0);
        if ui.button(id("android again"), r, "Start again", Style::Accent) {
            self.wanted = true;
        }
    }

    fn message(&mut self, ui: &mut Ui) {
        let over = self.says.as_ref().is_some_and(|says| ui.now() >= says.1);
        let come = f32::from(u8::from(self.says.is_some() && !over));
        let come = ui.to(id("android says"), come, 0.3, 1.0).clamp(0.0, 1.0);
        if over && come < 0.01 {
            self.says = None;
        }
        let Some((text, _)) = &self.says else {
            return;
        };
        // Nothing else may wake it up when its time is over.
        if ui.system.wall.is_some() {
            ui.each_second();
        } else {
            ui.keep_moving();
        }
        let text = fit(ui.p, text, 15.0, MEDIUM, WIDTH - 88.0);
        let wide = ui.p.width(&text, 15.0, MEDIUM) + 44.0;
        let y = ui.bottom() - 66.0;
        let r = Rect::new((WIDTH - wide) / 2.0, y, wide, 44.0);
        ui.group((0.0, (1.0 - come) * 20.0), 1.0, r.center(), come, |ui| {
            let (paper, ink) = (ui.theme.ink, ui.theme.paper);
            ui.p.shape(r, Look::paint(paper, 22.0));
            let (x, y) = r.center();
            ui.p.text(x, y + 5.0, &text, 15.0, MEDIUM, ink, Align::Center);
        });
    }
}

/// Draws what an app sent.
fn draw(ui: &mut Ui, frame: &AndroidFrame) {
    let p = &mut *ui.p;
    let mut before = Vec::new();
    for thing in &frame.draws {
        match *thing {
            AndroidDraw::Shape {
                x,
                y,
                w,
                h,
                radius,
                color,
            } => p.shape(Rect::new(x, y, w, h), Look::paint(color, radius)),
            AndroidDraw::Outline {
                x,
                y,
                w,
                h,
                radius,
                width,
                color,
            } => outline(p, Rect::new(x, y, w, h), radius, width, color),
            AndroidDraw::Shadow {
                x,
                y,
                w,
                h,
                radius,
                soft,
                color,
            } => p.shadow(Rect::new(x, y, w, h), radius, soft, color),
            AndroidDraw::Text {
                x,
                baseline,
                size,
                bold,
                spacing,
                color,
                ref text,
            } => {
                let face = crate::android::android_face(bold);
                p.spaced_text(x, baseline, text, size, face, color, spacing);
            }
            AndroidDraw::Picture {
                x,
                y,
                w,
                h,
                alpha,
                ref picture,
            } => p.group((0.0, 0.0), 1.0, (0.0, 0.0), alpha, |p| {
                p.stamped(Rect::new(x, y, w, h), 0.0, picture);
            }),
            AndroidDraw::Clip { x, y, w, h } => {
                before.push(p.enter_clip(Rect::new(x, y, w, h)));
            }
            AndroidDraw::Pop => {
                if let Some(place) = before.pop() {
                    p.leave(place);
                }
            }
            AndroidDraw::Line {
                from,
                to,
                width,
                color,
            } => p.line(from, to, width, color),
        }
    }
    if let Some(&first) = before.first() {
        p.leave(first);
    }
}

/// The line around a shape, within it. Round corners are made of short lines.
fn outline(
    p: &mut petrel_render::Painter,
    r: Rect,
    radius: f32,
    width: f32,
    color: petrel_render::Color,
) {
    let r = r.grow(-width / 2.0);
    let radius = (radius - width / 2.0).clamp(0.0, r.w.min(r.h).max(0.0) / 2.0);
    let (right, low) = (r.x + r.w - radius, r.y + r.h - radius);
    let corners = [
        (right, r.y + radius, -90.0_f32),
        (right, low, 0.0),
        (r.x + radius, low, 90.0),
        (r.x + radius, r.y + radius, 180.0),
    ];
    let steps = if radius < 0.5 { 0 } else { 6 };
    let mut points = Vec::new();
    for (x, y, from) in corners {
        for step in 0..=steps {
            let turn = (from + 90.0 * step as f32 / steps.max(1) as f32).to_radians();
            points.push((x + turn.cos() * radius, y + turn.sin() * radius));
        }
    }
    for (i, &from) in points.iter().enumerate() {
        p.line(from, points[(i + 1) % points.len()], width, color);
    }
}

impl App for Android {
    fn show(&mut self, ui: &mut Ui) {
        let paper = ui.theme.paper;
        let all = Rect::new(0.0, 0.0, WIDTH, HEIGHT);
        ui.p.shape(all, Look::paint(paper, 0.0));
        let Some(guest) = ui.system.guest(self.slot) else {
            return;
        };
        let name = guest.info.name.clone();
        self.drawn = true;
        self.clip = !ui.memory.marking.clip.is_empty();
        let picking = ui.system.android.picking.as_ref();
        if std::mem::take(&mut self.returned) && picking.is_some_and(|own| own.slot == self.slot) {
            // Without a file.
            ui.system.android.give(self.slot, None);
        }
        if self.wanted {
            self.start(ui);
        } else if matches!(self.state, State::Runs)
            && let Some(key) = self.notice.take()
        {
            let slot = self.slot;
            let open = AndroidCommand::OpenNotice { slot, key };
            ui.system.android.commands.push(open);
        }
        self.hear(ui);
        self.head(ui, &name);
        let area = Rect::new(0.0, HEAD, ANDROID_SIZE.0, ANDROID_SIZE.1);
        if let State::Broke(why) = &self.state {
            let why = why.clone();
            self.broke(ui, &name, &why);
            return;
        }
        let starts = matches!(self.state, State::Starts);
        // Its icon waits in the middle, and makes room for the first picture.
        let waits = ui.to(id("android waits"), f32::from(u8::from(starts)), 0.26, 1.0);
        let waits = waits.clamp(0.0, 1.0);
        // What is written in moves up, above the keyboard.
        let hidden = (HEAD + self.touched + 40.0 - ui.bottom()).max(0.0);
        let up = if ui.focused(FIELD) { hidden } else { 0.0 };
        let up = ui.to(id("android up"), up, 0.32, 1.0);
        if matches!(self.state, State::Runs) {
            self.send(ui, area, up);
        } else {
            ui.hot(PAGE, area, Kind::Drag);
        }
        if let Some(frame) = &self.frame {
            ui.clipped(area, |ui| {
                ui.group((0.0, 0.0), 1.0, (0.0, 0.0), 1.0 - waits, |ui| {
                    if frame.turned {
                        let before = ui.p.enter_turned((area.x + area.w, area.y));
                        draw(ui, frame);
                        ui.p.leave(before);
                        return;
                    }
                    ui.group((0.0, HEAD - up), 1.0, (0.0, 0.0), 1.0, |ui| draw(ui, frame));
                });
            });
        }
        if waits > 0.004
            && let Some(face) = face(ui.system, APPS.len() + self.slot)
        {
            let middle = (WIDTH / 2.0, HEIGHT / 2.0);
            let r = Rect::new(middle.0 - 48.0, middle.1 - 48.0, 96.0, 96.0);
            let skin = skin(ui.system, &face, r.w, false);
            let size = if starts {
                1.0
            } else {
                1.0 + 0.12 * (1.0 - waits)
            };
            ui.group((0.0, 0.0), size, middle, waits, |ui| {
                tile(ui.p, &face, r, skin, 1.0);
            });
        }
        self.message(ui);
    }

    fn visit(&mut self, page: &str) {
        self.notice = Some(page.to_owned());
    }

    fn opened(&mut self) {
        self.wanted |= matches!(self.state, State::Off);
        self.returned = true;
    }

    fn closed(&mut self) {
        self.thrown = true;
        self.forget();
    }

    fn after(&mut self, system: &mut System, lit: bool) {
        let drawn = std::mem::take(&mut self.drawn) && lit;
        let slot = self.slot;
        if std::mem::take(&mut self.thrown) {
            system.android.commands.push(AndroidCommand::Stop(slot));
        }
        let runs = matches!(self.state, State::Starts | State::Runs);
        if runs && self.seen != drawn {
            self.seen = drawn;
            let clip = self.clip;
            let command = AndroidCommand::Show {
                slot,
                seen: drawn,
                clip,
            };
            system.android.commands.push(command);
        }
    }

    #[cfg(test)]
    fn text(&self) -> String {
        let frame = self.frame.as_deref();
        let texts = frame.into_iter().flat_map(|frame| &frame.draws);
        let texts = texts.filter_map(|draw| match draw {
            AndroidDraw::Text { text, .. } => Some(text.as_str()),
            _ => None,
        });
        texts.collect::<Vec<_>>().join("\n")
    }
}
