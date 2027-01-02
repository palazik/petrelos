// SPDX-License-Identifier: GPL-3.0-or-later
//! What is in a file: a text that can be changed, a picture, or bytes.

use std::path::PathBuf;
use std::sync::Arc;

use petrel_motion::{Spring, project, rubber_band};
use petrel_render::{Align, Photo, Rect};

use super::files::TITLE;
use super::sheet::Sheet;
use crate::apps::FILES;
use crate::files::{Contents, FileCommand, Opened, View, Zone, label, last};
use crate::marking::tidy;
use crate::ui::{Feel, Id, Key, Kind, Style, Ui, id, nth};
use crate::wifi::fit;
use crate::{HEAVY, HEIGHT, MARGIN, MEDIUM, Phase, REGULAR, WIDTH, faded, icons, lerp, part};

/// A text does not get longer than this, because it could not be opened again.
const LONGEST: usize = 128 << 10;
const FIELD: Id = id("file text");
const HEAD: f32 = 96.0;
const TOP: f32 = 156.0;
const BYTES: usize = 8;

/// The part of the screen for a picture. The left edge belongs to the way back.
const FRAME: Rect = Rect::new(0.0, HEAD, WIDTH, HEIGHT - HEAD - 108.0);

enum Inside {
    /// It is still being read.
    Nothing,
    Text {
        sheet: Sheet,
        whole: bool,
    },
    Picture {
        photo: Arc<Photo>,
        size: (u32, u32),
        zoom: Zoom,
    },
    Bytes(Vec<u8>),
    Closed(String),
}

pub(super) struct Viewer {
    pub key: u64,
    pub path: PathBuf,
    zone: Zone,
    inside: Inside,
    /// Somebody writes in it.
    writes: bool,
    /// There is something that is not saved.
    pub changed: bool,
    /// Somebody wants to know more about it, or to open it with an app.
    pub asks: bool,
    /// The question whose answer it waits for.
    pub waits: Option<u64>,
    saves: Option<u64>,
}

impl Viewer {
    pub fn new(ui: &mut Ui, key: u64, path: PathBuf) -> Self {
        let waits = ui.system.ask_files(FILES, FileCommand::Open(path.clone()));
        Self {
            key,
            path,
            zone: Zone::System,
            inside: Inside::Nothing,
            writes: false,
            changed: false,
            asks: false,
            waits: Some(waits),
            saves: None,
        }
    }

    pub fn is_picture(&self) -> bool {
        matches!(self.inside, Inside::Picture { .. })
    }

    pub fn fill(&mut self, opened: Result<Box<Opened>, String>) {
        self.waits = None;
        let opened = match opened {
            Ok(opened) => *opened,
            Err(why) => {
                self.inside = Inside::Closed(why);
                return;
            }
        };
        self.path = opened.path;
        self.zone = opened.zone;
        self.inside = match opened.view {
            View::Text { text, whole } => Inside::Text {
                sheet: Sheet::new(&text),
                whole,
            },
            View::Picture { photo, size } => Inside::Picture {
                photo,
                size,
                zoom: Zoom::new(),
            },
            View::Bytes(bytes) => Inside::Bytes(bytes),
            View::Closed(why) => Inside::Closed(why),
            View::Package => Inside::Closed("An app for Android".to_owned()),
        };
    }

    /// Whether it is being saved.
    pub fn saves(&self) -> bool {
        self.saves.is_some()
    }

    /// Whether this answer was for saving it. What went wrong, if anything.
    pub fn saved(&mut self, number: u64, result: &Result<PathBuf, String>) -> Option<String> {
        if self.saves != Some(number) {
            return None;
        }
        self.saves = None;
        self.changed |= result.is_err();
        result.as_ref().err().cloned()
    }

    pub fn save(&mut self, ui: &mut Ui) {
        if let Inside::Text { sheet, .. } = &self.inside
            && self.changed
        {
            let write = FileCommand::Write {
                path: self.path.clone(),
                contents: Contents::Text(sheet.text()),
            };
            self.saves = Some(ui.system.ask_files(FILES, write));
            self.changed = false;
        }
        self.writes = false;
        ui.unfocus();
    }

    /// Forgets what was written.
    pub fn drop_changes(&mut self) {
        self.changed = false;
        self.writes = false;
    }

    #[cfg(test)]
    pub fn text(&self) -> String {
        match &self.inside {
            Inside::Nothing => "nothing".to_owned(),
            Inside::Text { sheet, .. } => sheet.text(),
            Inside::Picture { size, zoom, .. } => {
                format!("picture {size:?} at {:.1}", zoom.scale.target())
            }
            Inside::Bytes(bytes) => format!("{} bytes", bytes.len()),
            Inside::Closed(why) => why.clone(),
        }
    }

    /// True if the way back was tapped.
    pub fn show(&mut self, ui: &mut Ui) -> bool {
        let title = label(self.path.file_name().unwrap_or_default());
        let title = match self.path.file_name() {
            Some(_) => title,
            None => last(&self.path),
        };
        if self.is_picture() {
            return self.picture(ui, &title);
        }
        let page = nth(id("file"), self.key as usize);
        let title = fit(ui.p, &title, TITLE, HEAVY, WIDTH - 124.0);
        let mut moved = false;
        let may_change =
            self.zone == Zone::Home && matches!(self.inside, Inside::Text { whole: true, .. });
        if let Inside::Text { sheet, .. } = &mut self.inside
            && self.writes
        {
            for key in ui.typed(FIELD) {
                let long = sheet.long() - sheet.selected().len();
                let marking = &mut ui.memory.marking;
                let new = match key {
                    Key::Paste => tidy(&marking.clip, true),
                    Key::Char(_) | Key::Enter => " ".to_owned(),
                    _ => String::new(),
                };
                if !new.is_empty() && long + new.len() > LONGEST {
                    ui.feel(Feel::Heavy);
                    continue;
                }
                let selected = sheet.selected();
                if matches!(key, Key::Copy | Key::Cut) && !selected.is_empty() {
                    marking.clip.clone_from(&selected);
                }
                self.changed |= match key {
                    Key::Cut => !selected.is_empty() && sheet.press(Key::Delete),
                    Key::Paste if !new.is_empty() => {
                        sheet.put(&new);
                        true
                    }
                    key => sheet.press(key),
                };
                moved |= !matches!(key, Key::Copy | Key::All);
            }
        }
        // Reading a file takes no time that anybody would notice, so nothing is said about it.
        let come = f32::from(u8::from(!matches!(self.inside, Inside::Nothing)));
        let come = ui.to(nth(page, 1), come, 0.18, 1.0).clamp(0.0, 1.0);
        let went = ui.page(page, &title, true, |ui| {
            let mut end = TOP;
            ui.group((0.0, 0.0), 1.0, (0.0, 0.0), come, |ui| {
                end = self.inside(ui, page, moved);
            });
            end + 90.0
        });
        if !self.writes {
            let offset = ui.scrolled(page);
            let y = lerp(109.0, 68.0, part(offset, 0.0, 47.0)) + (-offset).max(0.0) * 0.6;
            self.asks |= details(ui, nth(page, 3), y);
        }
        if may_change {
            let at = (WIDTH - 62.0, ui.bottom() - 56.0);
            let icon = if self.writes {
                icons::CHECK
            } else {
                icons::DRAW
            };
            super::files::float(ui, at);
            if ui.round(nth(page, 2), at, 64.0, icon, Style::Accent) {
                if self.writes {
                    self.save(ui);
                } else {
                    self.writes = true;
                    ui.focus(FIELD);
                }
            }
        }
        went
    }

    fn inside(&mut self, ui: &mut Ui, page: Id, moved: bool) -> f32 {
        let t = ui.theme;
        let left = MARGIN + 6.0;
        let wide = WIDTH - left * 2.0;
        let say = |ui: &mut Ui, text: &str| {
            let tall = ui.paragraph(left, TOP + 8.0, wide, text, 15.0, REGULAR, t.soft);
            TOP + tall + 8.0
        };
        match &mut self.inside {
            Inside::Nothing => TOP,
            Inside::Closed(why) => say(ui, why),
            Inside::Text { sheet, whole } => {
                let mut top = TOP - 6.0;
                if !*whole {
                    top = say(
                        ui,
                        "This text is too long to change here. This is its beginning.",
                    );
                } else if sheet.long() == 0 && !self.writes {
                    let color = faded(t.ink, 0.35);
                    let y = TOP + 11.5;
                    ui.p.text(24.0, y, "Nothing in it", 16.0, REGULAR, color, Align::Left);
                }
                let field = self.writes.then_some(FIELD);
                top + sheet.show(ui, page, top, field, moved)
            }
            Inside::Bytes(bytes) => {
                let top = say(
                    ui,
                    "This is neither a text nor a PNG picture. These are its first bytes.",
                );
                table(ui, page, top + 6.0, bytes)
            }
            Inside::Picture { .. } => TOP,
        }
    }

    fn picture(&mut self, ui: &mut Ui, title: &str) -> bool {
        let path = &self.path;
        let Inside::Picture { photo, size, zoom } = &mut self.inside else {
            return false;
        };
        let t = ui.theme;
        let all = Rect::new(0.0, 0.0, WIDTH, HEIGHT);
        ui.p.shape(all, petrel_render::Look::paint(t.paper, 0.0));
        let page = nth(id("picture"), self.key as usize);
        let area = Rect::new(FRAME.x + 26.0, FRAME.y, FRAME.w - 26.0, FRAME.h);
        for s in ui.drag(page, area) {
            zoom.finger(s.finger, s.phase, (s.x, s.y), (s.vx, s.vy), ui.now(), photo);
        }
        let r = zoom.place(ui, photo);
        // It is on its way to the GPU for a few frames.
        let come = ui.from(nth(page, 1), 0.0, 1.0, 0.24, 1.0);
        ui.system.photo = Some(Arc::clone(photo));
        ui.clipped(FRAME, |ui| {
            ui.group((0.0, 0.0), 1.0, (0.0, 0.0), part(come, 0.1, 1.0), |ui| {
                ui.p.photo(r, photo);
            });
        });
        let title = fit(ui.p, title, 21.0, HEAVY, WIDTH - 124.0);
        ui.p.text(56.0, 68.0, &title, 21.0, HEAVY, t.ink, Align::Left);
        let text = format!("{} × {}", size.0, size.1);
        ui.p.text(56.5, 86.0, &text, 13.0, MEDIUM, t.soft, Align::Left);
        let key = nth(page, 2);
        ui.hot(key, Rect::new(0.0, 40.0, 56.0, 56.0), Kind::Tap);
        let went = ui.tapped(key).is_some();
        let down = ui.pressed(key);
        ui.p.icon(34.0 - down * 4.0, 66.0, icons::BACK, 28.0, t.ink);
        self.asks |= details(ui, nth(page, 4), 66.0);
        let taste = &mut ui.system.taste;
        let is_wall = (taste.picture.as_ref()).is_some_and(|there| there.id() == photo.id());
        let label = if is_wall {
            "This is your wallpaper"
        } else {
            "Use as wallpaper"
        };
        let r = Rect::new(WIDTH / 2.0 - 112.0, HEIGHT - 92.0, 224.0, 50.0);
        let style = if is_wall { Style::Quiet } else { Style::Accent };
        if ui.button(nth(page, 3), r, label, style) && !is_wall {
            ui.system.taste.picture = Some(Arc::clone(photo));
            ui.system.taste.picture_path = Some(path.clone());
            ui.feel(Feel::Click);
        }
        went
    }
}

/// The way to everything else about a file, in the corner at the top. True if it was tapped.
fn details(ui: &mut Ui, key: Id, y: f32) -> bool {
    let went = ui.tap(key, Rect::new(WIDTH - 60.0, y - 30.0, 56.0, 60.0));
    let down = ui.pressed(key);
    let ink = faded(ui.theme.ink, 1.0 - 0.4 * down);
    ui.p.icon(WIDTH - 36.0, y, icons::INFO, 26.0, ink);
    went
}

/// Bytes as numbers and as the letters they would be.
fn table(ui: &mut Ui, page: Id, top: f32, bytes: &[u8]) -> f32 {
    const ROW: f32 = 22.0;
    let t = ui.theme;
    let offset = ui.scrolled(page);
    let rows = bytes.len().div_ceil(BYTES);
    let first = ((offset - top) / ROW).max(0.0) as usize;
    let seen = (HEIGHT / ROW) as usize + 2;
    for (i, row) in bytes.chunks(BYTES).enumerate().skip(first).take(seen) {
        let y = top + i as f32 * ROW + 15.0;
        let at = format!("{:X}", i * BYTES);
        ui.p.text(52.0, y, &at, 12.0, REGULAR, t.soft, Align::Right);
        for (n, byte) in row.iter().enumerate() {
            let x = 74.0 + n as f32 * 23.5;
            let number = format!("{byte:02X}");
            ui.p.text(x, y, &number, 13.0, MEDIUM, t.ink, Align::Center);
            let letter = char::from(*byte);
            let (letter, color) = if letter.is_ascii_graphic() {
                (letter, t.ink)
            } else {
                ('·', faded(t.ink, 0.3))
            };
            let x = 270.0 + n as f32 * 13.4;
            let letter = letter.to_string();
            ui.p.text(x, y, &letter, 13.0, REGULAR, color, Align::Center);
        }
    }
    top + rows as f32 * ROW
}

/// Where a picture is, and how large. One finger moves it, and two make it larger.
struct Zoom {
    /// 1 shows all of it.
    scale: Spring,
    /// How far its middle is from the middle of the frame.
    x: Spring,
    y: Spring,
    fingers: Vec<(usize, f32, f32)>,
    /// The last short touch: when it began, whether it moved, and when the one before ended.
    since: f64,
    moved: bool,
    tapped: f64,
}

const MOST: f64 = 8.0;

impl Zoom {
    fn new() -> Self {
        Self {
            scale: Spring::new(1.0, 0.34, 1.0),
            x: Spring::new(0.0, 0.34, 1.0),
            y: Spring::new(0.0, 0.34, 1.0),
            fingers: Vec::new(),
            since: 0.0,
            moved: false,
            tapped: -1.0,
        }
    }

    /// The size of a picture that just fits. Small ones are not blown up more than a little.
    fn fits(photo: &Photo) -> (f32, f32) {
        let (w, h) = (photo.size().0 as f32, photo.size().1 as f32);
        let scale = (FRAME.w / w).min(FRAME.h / h).min(2.0);
        (w * scale, h * scale)
    }

    /// The middle of all fingers, and how far they are from it.
    fn grip(&self) -> (f64, f64, f64) {
        let count = self.fingers.len().max(1) as f32;
        let x = self.fingers.iter().map(|f| f.1).sum::<f32>() / count;
        let y = self.fingers.iter().map(|f| f.2).sum::<f32>() / count;
        let away = self.fingers.iter().map(|f| (f.1 - x).hypot(f.2 - y));
        let away = away.sum::<f32>() / count;
        let (cx, cy) = FRAME.center();
        (f64::from(x - cx), f64::from(y - cy), f64::from(away))
    }

    fn finger(
        &mut self,
        finger: usize,
        phase: Phase,
        (x, y): (f32, f32),
        (vx, vy): (f32, f32),
        now: f64,
        photo: &Photo,
    ) {
        match phase {
            Phase::Down => {
                self.fingers.retain(|other| other.0 != finger);
                if self.fingers.is_empty() {
                    (self.since, self.moved) = (now, false);
                }
                self.moved |= !self.fingers.is_empty();
                self.fingers.push((finger, x, y));
                for spring in [&mut self.scale, &mut self.x, &mut self.y] {
                    spring.hold(spring.value());
                }
            }
            Phase::Move => {
                let (x0, y0, away0) = self.grip();
                let Some(own) = self.fingers.iter_mut().find(|other| other.0 == finger) else {
                    return;
                };
                self.moved |= (own.1 - x).hypot(own.2 - y) > 6.0;
                (own.1, own.2) = (x, y);
                let (x1, y1, away1) = self.grip();
                let before = self.scale.value();
                let grows = if away0 > 4.0 { away1 / away0 } else { 1.0 };
                let scale = (before * grows).clamp(0.5, MOST * 1.3);
                let by = scale / before;
                // What is under the fingers stays there.
                self.x.hold(x1 + (self.x.value() - x0) * by);
                self.y.hold(y1 + (self.y.value() - y0) * by);
                self.scale.hold(scale);
            }
            Phase::Up | Phase::Cancel => {
                let at = self.grip();
                self.fingers.retain(|other| other.0 != finger);
                if !self.fingers.is_empty() {
                    return;
                }
                let tap = phase == Phase::Up && !self.moved && now - self.since < 0.3;
                let twice = tap && now - self.tapped < 0.4;
                self.tapped = if tap && !twice { now } else { -1.0 };
                self.settle(photo, (f64::from(vx), f64::from(vy)), twice.then_some(at));
            }
        }
    }

    /// Comes to rest within its bounds. A double tap goes near, or back to all of it.
    fn settle(&mut self, photo: &Photo, speed: (f64, f64), near: Option<(f64, f64, f64)>) {
        let now = self.scale.value();
        let mut scale = now.clamp(1.0, MOST);
        let (mut x, mut y) = (
            self.x.value() + project(speed.0, 0.994),
            self.y.value() + project(speed.1, 0.994),
        );
        if let Some((at_x, at_y, _)) = near {
            scale = if now > 1.05 { 1.0 } else { 3.0 };
            x = at_x + (self.x.value() - at_x) * scale / now;
            y = at_y + (self.y.value() - at_y) * scale / now;
        } else if scale != now {
            (x, y) = (x * scale / now, y * scale / now);
        }
        let (w, h) = Self::fits(photo);
        let room =
            |size: f32, frame: f32| ((f64::from(size) * scale - f64::from(frame)) / 2.0).max(0.0);
        let (rx, ry) = (room(w, FRAME.w), room(h, FRAME.h));
        for (spring, speed, to) in [
            (&mut self.x, speed.0, x.clamp(-rx, rx)),
            (&mut self.y, speed.1, y.clamp(-ry, ry)),
            (&mut self.scale, 0.0, scale),
        ] {
            spring.release(speed);
            spring.set_target(to);
        }
    }

    fn place(&mut self, ui: &mut Ui, photo: &Photo) -> Rect {
        // Fingers that a lock or a menu took away have let go.
        if !self.fingers.is_empty() && ui.deaf {
            self.fingers.clear();
            self.settle(photo, (0.0, 0.0), None);
        }
        let scale = ui.spring(&mut self.scale, 0.001);
        let (x, y) = (ui.spring(&mut self.x, 0.1), ui.spring(&mut self.y, 0.1));
        // Smaller than all of it, or past the largest, it gives way less and less.
        let soft = if scale < 1.0 {
            lerp(1.0, scale, 0.45)
        } else {
            scale
        };
        let (w, h) = Self::fits(photo);
        let (w, h) = (w * soft, h * soft);
        let pull = |at: f32, size: f32, frame: f32| {
            let room = ((size - frame) / 2.0).max(0.0);
            let within = at.clamp(-room, room);
            within + rubber_band(f64::from(at - within), f64::from(frame)) as f32
        };
        let (cx, cy) = FRAME.center();
        let (x, y) = (cx + pull(x, w, FRAME.w), cy + pull(y, h, FRAME.h));
        Rect::new(x - w / 2.0, y - h / 2.0, w, h)
    }
}
