// SPDX-License-Identifier: GPL-3.0-or-later
//! The controls that come down from the top.
//!
//! One idea throughout: light is what is on. A tile lights up from the point that was touched, and a
//! level is light up to the finger. Only what works is here.

use petrel_motion::{Spring, rubber_band};
use petrel_render::{Align, Color, Glass, Icon, Light, Look, Painter, Rect, rgb};

use crate::bluetooth::{self, BluetoothCommand};
use crate::system::{Link, System, WifiCommand};
use crate::taste::{TONES, When};
use crate::ui::{Feel, Id, Kind, Ui, id, nth};
use crate::{
    ALERT, BOLD, FOAM, HEIGHT, INK, MARGIN, MEDIUM, Request, WIDTH, ease, faded, icons, lerp, part,
    wifi,
};

const LIT: Color = rgb(0xF4F8F6, 0.93);
const DARK: Color = rgb(0x123A47, 0.62);

const GAP: f32 = 8.0;
const TILE_W: f32 = (WIDTH - MARGIN * 2.0 - GAP * 3.0) / 4.0;
const TILE_H: f32 = 96.0;
const TILES_Y: f32 = 576.0;
const SLIDER_Y: f32 = 492.0;
const SLIDER_H: f32 = 66.0;
const WIFI_H: f32 = 74.0;
const WIFI_Y: f32 = SLIDER_Y - 18.0 - WIFI_H;
const RADIUS: f32 = 26.0;

pub(crate) const DARK_APPS: usize = 0;
pub(crate) const STAY_ON: usize = 1;
const FAST: usize = 2;
const FRAMES: usize = 3;
pub(crate) const LOCK: usize = 4;
pub(crate) const SCREEN_OFF: usize = 5;
pub(crate) const RESTART: usize = 6;
pub(crate) const POWER_OFF: usize = 7;
/// Has a row of its own above the others, so that they look the same without it.
pub(crate) const WIFI: usize = 8;
/// Shares that row, if there are both.
pub(crate) const BLUETOOTH: usize = 9;
/// The torch's place has the frame rate if there is no light.
const COUNTED: usize = 10;
const QUIET: usize = 11;
const WARM: usize = 12;
const GREY: usize = 13;
pub(crate) const SAVER: usize = 14;
/// Films the screen.
pub(crate) const RECORD: usize = 15;
/// How many tiles are on the screen, in two rows.
pub(crate) const SLOTS: usize = 8;
/// What a tile can be. The ones of the radios are not among them.
pub(crate) const KINDS: [usize; 14] = [
    DARK_APPS, STAY_ON, FAST, FRAMES, LOCK, SCREEN_OFF, RESTART, POWER_OFF, COUNTED, QUIET, WARM,
    GREY, SAVER, RECORD,
];
const TILES: [(&str, Icon); 16] = [
    ("Dark apps", icons::MOON),
    ("Stay on", icons::EYE),
    ("120 Hz", icons::WAVE),
    ("Frame rate", icons::PULSE),
    ("Lock", icons::LOCK),
    ("Screen off", icons::SCREEN),
    ("Restart", icons::RESTART),
    ("Power off", icons::POWER),
    ("Wi-Fi", icons::WIFI),
    ("Bluetooth", icons::BLUETOOTH),
    ("Frame rate", icons::PULSE),
    ("Silence", icons::SILENCE),
    ("Warm light", icons::SUN),
    ("Grey", icons::EYE),
    ("Saver", icons::BATTERY),
    ("Record", icons::RECORD),
];

/// The name and the sign of a tile.
pub(crate) fn face(i: usize, lights: bool) -> (&'static str, Icon) {
    if i == FRAMES && lights {
        ("Torch", icons::TORCH)
    } else {
        TILES[i]
    }
}

/// Whether there is use for it on this phone: without a light, two would be the same.
pub(crate) fn is_useful(i: usize, lights: bool, films: bool) -> bool {
    (lights || i != COUNTED) && (films || i != RECORD)
}

/// Whether it does something once, and does not stay on.
fn is_once(i: usize) -> bool {
    matches!(i, LOCK | SCREEN_OFF | RESTART | POWER_OFF)
}

/// Whether a tile that stays on is on.
fn is_on(system: &System, i: usize) -> bool {
    match i {
        DARK_APPS => system.dark,
        STAY_ON => system.stay_on,
        FAST => system.rate() > 60,
        WIFI => system.wifi.on,
        BLUETOOTH => system.blue.state.is_on(),
        COUNTED => system.frames,
        QUIET => system.taste.quiet,
        WARM => system.taste.warm.now(system.wall),
        GREY => system.taste.tone == TONES.len() - 1,
        SAVER => system.saver.on,
        RECORD => system.film.wanted,
        _ if system.can_light => system.torch,
        _ => system.frames,
    }
}
/// What is in each place at first.
pub(crate) const DEFAULT: [usize; SLOTS] = [0, 1, 2, 3, 4, 5, 6, 7];
/// How long a tile that needs a second tap waits for it, in seconds.
const PATIENCE: f64 = 3.0;

#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub(crate) enum Part {
    Toggle(usize),
    Brightness,
    /// The sign of the battery at the top.
    Battery,
}

/// Where a place for a tile is, and where those of the radios are.
pub(crate) fn tile(i: usize) -> Rect {
    if i == WIFI || i == BLUETOOTH {
        return Rect::new(MARGIN, WIFI_Y, WIDTH - MARGIN * 2.0, WIFI_H);
    }
    let (column, row) = ((i % 4) as f32, (i / 4) as f32);
    Rect::new(
        MARGIN + column * (TILE_W + GAP),
        TILES_Y + row * (TILE_H + GAP),
        TILE_W,
        TILE_H,
    )
}

pub(crate) const TRACK: Rect = Rect::new(MARGIN, SLIDER_Y, WIDTH - MARGIN * 2.0, SLIDER_H);

/// Around the sign of the battery.
const BATTERY: Rect = Rect::new(WIDTH - 112.0, 6.0, 112.0, 48.0);

struct Toggle {
    light: Spring,
    press: Spring,
    /// Where the light comes from, if not from the middle.
    from: Option<(f32, f32)>,
}

struct Slider {
    level: Spring,
    held: Spring,
    /// How far the finger pulls past an end.
    pull: Spring,
}

pub(crate) struct Controls {
    toggles: Vec<Toggle>,
    /// What is in each place.
    slots: [usize; SLOTS],
    brightness: Slider,
    /// The tile that waits for a second tap, and for how long.
    asking: Option<(usize, f64)>,
    /// The torch takes the place of the frame rate, which the settings have too.
    lights: bool,
    /// What goes on with Wi-Fi, and the bars of the network that is joined. None without a radio.
    wifi: Option<(String, Option<u8>)>,
    /// The same for Bluetooth.
    bluetooth: Option<String>,
    /// The level of the battery is known.
    battery: bool,
}

impl Controls {
    pub fn new() -> Self {
        let toggles = TILES.iter().map(|_| Toggle {
            light: Spring::new(0.0, 0.34, 0.9),
            press: Spring::new(0.0, 0.16, 1.0),
            from: None,
        });
        Self {
            toggles: toggles.collect(),
            slots: DEFAULT,
            brightness: Slider {
                level: Spring::new(0.6, 0.2, 1.0),
                held: Spring::new(0.0, 0.24, 0.9),
                pull: Spring::new(0.0, 0.3, 0.62),
            },
            asking: None,
            lights: false,
            wifi: None,
            bluetooth: None,
            battery: false,
        }
    }

    pub fn advance(&mut self, dt: f64, system: &System) -> bool {
        self.lights = system.can_light;
        self.slots = system.taste.tiles;
        self.wifi = system.wifi.present.then(|| {
            let bars = match system.wifi.link {
                Link::Joined { bars, .. } if system.wifi.on => Some(bars),
                _ => None,
            };
            (wifi::state(&system.wifi), bars)
        });
        self.battery = system.charge.is_some();
        let blue = &system.blue.state;
        self.bluetooth = blue.present.then(|| bluetooth::state(blue));
        for (i, toggle) in self.toggles.iter_mut().enumerate() {
            if is_once(i) {
                continue;
            }
            toggle
                .light
                .set_target(f64::from(u8::from(is_on(system, i))));
        }
        if self.brightness.held.target() == 0.0
            && self.brightness.level.target() != system.brightness
        {
            self.brightness.level.set_target(system.brightness);
        }
        let mut moving = false;
        if let Some((i, left)) = &mut self.asking {
            *left -= dt;
            moving = true;
            if *left <= 0.0 {
                self.toggles[*i].light.set_target(0.0);
                self.asking = None;
            }
        }
        let toggles = self
            .toggles
            .iter_mut()
            .flat_map(|t| [&mut t.light, &mut t.press]);
        let bright = &mut self.brightness;
        for spring in toggles.chain([&mut bright.level, &mut bright.held, &mut bright.pull]) {
            spring.advance(dt);
            spring.settled(0.001);
            moving |= spring.value() != spring.target() || spring.velocity() != 0.0;
        }
        moving
    }

    pub fn pose(&mut self, name: &str) {
        match name {
            "lighting" => {
                self.toggles[STAY_ON].light.jump(0.62);
                self.toggles[STAY_ON].from = Some((tile(1).x + 20.0, tile(1).y + 60.0));
                self.asking = Some((RESTART, PATIENCE));
                self.toggles[RESTART].light.jump(1.0);
            }
            "sliding" => {
                self.brightness.held.jump(1.0);
                self.brightness.level.jump(0.81);
            }
            _ => {}
        }
    }

    /// Where the tile of a radio is. Both share a row.
    pub fn radio(&self, i: usize) -> Option<Rect> {
        let (here, other) = match i {
            WIFI => (self.wifi.is_some(), self.bluetooth.is_some()),
            _ => (self.bluetooth.is_some(), self.wifi.is_some()),
        };
        let row = tile(i);
        let half = Rect::new(row.x, row.y, (row.w - GAP) / 2.0, row.h);
        here.then(|| match (other, i) {
            (false, _) => row,
            (true, WIFI) => half,
            _ => Rect::new(half.x + half.w + GAP, half.y, half.w, half.h),
        })
    }

    pub fn hit(&self, x: f32, y: f32) -> Option<Part> {
        if TRACK.grow(5.0).contains(x, y) {
            return Some(Part::Brightness);
        }
        if self.battery && BATTERY.contains(x, y) {
            return Some(Part::Battery);
        }
        for i in [WIFI, BLUETOOTH] {
            if self.radio(i).is_some_and(|r| r.grow(4.0).contains(x, y)) {
                return Some(Part::Toggle(i));
            }
        }
        (0..SLOTS)
            .find(|&slot| tile(slot).grow(GAP / 2.0).contains(x, y))
            .map(|slot| Part::Toggle(self.slots[slot]))
    }

    pub fn set_brightness(&mut self, level: f64) {
        self.brightness.level.jump(level.clamp(0.0, 1.0));
    }

    pub fn brightness(&self) -> f64 {
        self.brightness.level.value().clamp(0.0, 1.0)
    }

    pub fn press(&mut self, i: usize, down: bool) {
        self.toggles[i].press.set_target(f64::from(down));
    }

    /// A tap on a tile. What cannot be undone needs a second one.
    pub fn toggle(&mut self, system: &mut System, i: usize, (x, y): (f32, f32)) -> Option<Request> {
        let request = match i {
            LOCK => return Some(Request::Lock),
            SCREEN_OFF => return Some(Request::ScreenOff),
            RESTART => Some(Request::Restart),
            POWER_OFF => Some(Request::PowerOff),
            _ => None,
        };
        if let Some((waiting, _)) = self.asking.take() {
            if waiting == i {
                return request;
            }
            self.toggles[waiting].light.set_target(0.0);
        }
        let toggle = &mut self.toggles[i];
        toggle.from = Some((x, y));
        if request.is_some() {
            self.asking = Some((i, PATIENCE));
            toggle.light.set_target(1.0);
        } else {
            match i {
                DARK_APPS => system.dark = !system.dark,
                STAY_ON => system.stay_on = !system.stay_on,
                WIFI => system.ask_wifi(WifiCommand::On(!system.wifi.on)),
                BLUETOOTH => {
                    let on = system.blue.state.is_on();
                    system.ask_bluetooth(BluetoothCommand::On(!on));
                }
                FAST => system.set_rate(if system.rate() > 60 { 60 } else { 120 }),
                SAVER => system.saver.switch(!system.saver.on),
                COUNTED => system.frames = !system.frames,
                QUIET => system.taste.quiet = !system.taste.quiet,
                WARM => {
                    let on = system.taste.warm.now(system.wall);
                    system.taste.warm = if on { When::Never } else { When::Always };
                }
                GREY => {
                    let grey = TONES.len() - 1;
                    system.taste.tone = if system.taste.tone == grey { 0 } else { grey };
                }
                RECORD => system.film.toggle(),
                _ if system.can_light => system.torch = !system.torch,
                _ => system.frames = !system.frames,
            }
        }
        None
    }

    pub fn grab(&mut self) -> f64 {
        let slider = &mut self.brightness;
        slider.held.set_target(1.0);
        slider.pull.hold(0.0);
        let level = slider.level.value();
        slider.level.hold(level);
        level
    }

    pub fn slide(&mut self, from: f64, dx: f64) {
        let level = from + dx / f64::from(TRACK.w);
        let slider = &mut self.brightness;
        let within = level.clamp(0.0, 1.0);
        slider.level.set_target(within);
        slider.level.hold(within);
        slider.pull.hold(rubber_band((level - within) * 2.0, 1.0));
    }

    pub fn let_go(&mut self) {
        let slider = &mut self.brightness;
        let level = slider.level.value();
        slider.level.jump(level);
        slider.held.set_target(0.0);
        slider.pull.release(0.0);
        slider.pull.set_target(0.0);
        for toggle in &mut self.toggles {
            toggle.press.set_target(0.0);
        }
    }

    /// `pull` is how far down the controls are: 0 away, 1 in place, more when pulled further.
    pub fn draw(&self, p: &mut Painter, pull: f32, day: &str) {
        // Everything hangs from the finger. Each row hangs a little lower than the one below it until
        // they all arrive together.
        let q = pull.clamp(0.0, 1.0);
        let more = (pull - 1.0).max(0.0);
        let row = |p: &mut Painter, i: f32, draw: &mut dyn FnMut(&mut Painter)| {
            let come = ease(part(q, 0.18 + i * 0.06, 0.86 + i * 0.045));
            let drop = (come - 1.0) * (190.0 + i * 46.0) + more * (110.0 + i * 60.0);
            let size = lerp(0.90, 1.0, come);
            p.group((0.0, drop), size, (WIDTH / 2.0, HEIGHT), come, draw);
        };
        // The time arrives in its place first.
        p.group((0.0, 0.0), 1.0, (0.0, 0.0), part(pull, 0.72, 1.0), |p| {
            p.text(28.0, 176.0, day, 19.0, MEDIUM, FOAM, Align::Left)
        });
        row(p, 3.0, &mut |p| {
            if let (Some(base), Some((state, bars))) = (self.radio(WIFI), &self.wifi) {
                self.wide(p, WIFI, base, ("Wi-Fi", icons::WIFI), state, *bars);
            }
            if let (Some(base), Some(state)) = (self.radio(BLUETOOTH), &self.bluetooth) {
                let name = ("Bluetooth", icons::BLUETOOTH);
                self.wide(p, BLUETOOTH, base, name, state, None);
            }
        });
        row(p, 2.0, &mut |p| self.level(p));
        row(p, 1.0, &mut |p| self.tiles(p, 0));
        row(p, 0.0, &mut |p| self.tiles(p, 1));
    }

    fn level(&self, p: &mut Painter) {
        let (base, look, ink) = (TRACK, Look::glass(DARK, RADIUS, Glass::OfVeil), FOAM);
        let slider = &self.brightness;
        let (name, icon) = ("Brightness", icons::SUN);
        let held = slider.held.value() as f32;
        let pull = slider.pull.value() as f32;
        let level = slider.level.value() as f32;
        // It grows a little under the finger. Pulled past an end, it stretches that way and thins.
        let tall = base.h + held * 6.0 - pull.abs() * 8.0;
        let (left, right) = (pull.min(0.0) * 14.0, pull.max(0.0) * 14.0);
        let r = Rect::new(
            base.x + left,
            base.center().1 - tall / 2.0,
            base.w - left + right,
            tall,
        );
        let edge = r.x + r.w * level;
        let light = Light::UpTo {
            x: edge,
            color: LIT,
        };
        p.shape(r, look.lit(light));
        // The writing changes colour exactly at the edge of the light.
        let middle = base.center().1;
        let whole = r.grow(4.0);
        let lit = Rect::new(whole.x, whole.y, edge - whole.x, whole.h);
        let unlit = Rect::new(edge, whole.y, whole.x + whole.w - edge, whole.h);
        for (area, color) in [(lit, INK), (unlit, ink)] {
            if area.w <= 0.0 {
                continue;
            }
            p.clipped(area, |p| {
                p.icon(base.x + 34.0, middle, icon, 28.0, color);
                p.text(
                    base.x + 62.0,
                    middle + 5.6,
                    name,
                    16.0,
                    MEDIUM,
                    color,
                    Align::Left,
                );
                let percent = format!("{:.0}%", level * 100.0);
                let tone = faded(color, held.clamp(0.0, 1.0));
                let right = base.x + base.w - 22.0;
                p.text(
                    right,
                    middle + 5.6,
                    &percent,
                    16.0,
                    BOLD,
                    tone,
                    Align::Right,
                );
            });
        }
    }

    /// A tile with its state written in it.
    fn wide(
        &self,
        p: &mut Painter,
        i: usize,
        base: Rect,
        (name, icon): (&str, Icon),
        state: &str,
        bars: Option<u8>,
    ) {
        let toggle = &self.toggles[i];
        let size = 1.0 - toggle.press.value() as f32 * 0.03;
        let r = base.scaled(size, base.center());
        p.shape(r, Look::glass(DARK, RADIUS, Glass::OfVeil));
        let t = (toggle.light.value() as f32).clamp(0.0, 1.0);
        let lit = r.scaled(t, toggle.from.unwrap_or(base.center()));
        if t > 0.01 {
            let radius = lerp(36.0, RADIUS, t).min(lit.w.min(lit.h) / 2.0);
            p.shape(lit, Look::paint(LIT, radius));
        }
        let mut write = |area: Rect, color| {
            p.clipped(area, |p| {
                p.group((0.0, 0.0), size, base.center(), 1.0, |p| {
                    let (x, y) = (base.x + 58.0, base.center().1);
                    p.icon(base.x + 32.0, y, icon, 29.0, color);
                    p.text(x, y - 3.0, name, 16.0, BOLD, color, Align::Left);
                    let mut wide = base.w - 58.0 - 16.0;
                    if let Some(bars) = bars {
                        let at = (base.x + base.w - 18.0, y + 8.0);
                        wifi::bars(p, at, 17.0, f32::from(bars), color);
                        wide -= 30.0;
                    }
                    let state = wifi::fit(p, state, 14.0, MEDIUM, wide);
                    let soft = faded(color, 0.78);
                    p.text(x, y + 17.0, &state, 14.0, MEDIUM, soft, Align::Left);
                });
            });
        };
        if t < 0.97 {
            write(r, FOAM);
        }
        if t > 0.02 {
            write(if t < 0.97 { lit } else { r }, INK);
        }
    }

    fn tiles(&self, p: &mut Painter, row: usize) {
        for slot in row * 4..row * 4 + 4 {
            let i = self.slots[slot];
            let toggle = &self.toggles[i];
            let (name, icon) = face(i, self.lights);
            let asking = self.asking.is_some_and(|(waiting, _)| waiting == i);
            let name = if asking { "Tap again" } else { name };
            let base = tile(slot);
            let size = 1.0 - toggle.press.value() as f32 * 0.05;
            let r = base.scaled(size, base.center());
            p.shape(r, Look::glass(DARK, RADIUS, Glass::OfVeil));
            // The light starts at the finger and fills the tile, never more than that.
            let t = (toggle.light.value() as f32).clamp(0.0, 1.0);
            let lit = r.scaled(t, toggle.from.unwrap_or(base.center()));
            if t > 0.01 {
                // Restarting and switching off glow in the colour of a warning, also while it fades.
                let color = if is_once(i) { ALERT } else { LIT };
                let radius = lerp(40.0, RADIUS, t).min(lit.w / 2.0);
                p.shape(lit, Look::paint(color, radius));
            }
            // Dark where the light has reached, bright where it has not.
            let mut write = |area: Rect, color| {
                p.clipped(area, |p| {
                    p.group((0.0, 0.0), size, base.center(), 1.0, |p| {
                        let x = base.center().0;
                        p.icon(x, base.y + 39.0, icon, 29.0, color);
                        p.text(x, base.y + 75.0, name, 13.0, MEDIUM, color, Align::Center);
                    });
                });
            };
            if t < 0.97 {
                write(r, FOAM);
            }
            if t > 0.02 {
                write(if t < 0.97 { lit } else { r }, INK);
            }
        }
    }
}

/// A dot for each digit of a passcode: how many are typed, and how many there are. They shake if `kick` pushes the spring called 99.
pub(crate) fn dots(
    ui: &mut Ui,
    key: Id,
    (x, y): (f32, f32),
    (count, all): (usize, usize),
    color: Color,
) {
    let shake = ui.to(nth(key, 99), 0.0, 0.14, 0.22);
    for i in 0..all {
        let on = f32::from(u8::from(i < count));
        let on = ui.to(nth(key, i), on, 0.22, 0.55);
        let x = x + (i as f32 - (all as f32 - 1.0) / 2.0) * 30.0 + shake;
        let half = 5.0 + on * 3.0;
        let r = Rect::new(x - half, y - half, half * 2.0, half * 2.0);
        ui.p.shape(r, Look::paint(faded(color, lerp(0.28, 1.0, on)), half));
    }
}

/// Keys for a passcode, from `top` on. '<' takes the last one back. Returns what was pressed, in order.
pub(crate) fn pad(ui: &mut Ui, key: Id, top: f32, fill: Color, ink: Color) -> Vec<char> {
    const SIZE: f32 = 82.0;
    // A film must not tell which ones are pressed.
    let hides = ui.system.film.since.is_some();
    ui.system.film.hides = hides;
    let mut keys = Vec::new();
    for (i, c) in "123456789 0<".chars().enumerate() {
        if c == ' ' {
            continue;
        }
        let x = WIDTH / 2.0 + ((i % 3) as f32 - 1.0) * 106.0;
        let y = top + (i / 3) as f32 * 98.0 + SIZE / 2.0;
        let r = Rect::new(x - SIZE / 2.0, y - SIZE / 2.0, SIZE, SIZE);
        let key = nth(key, i);
        ui.hot(key, r.grow(6.0), Kind::Key);
        keys.push((key, c));
        let down = if hides { 0.0 } else { ui.pressed(key) };
        ui.group((0.0, 0.0), 1.0 - down * 0.06, (x, y), 1.0, |ui| {
            if c == '<' {
                ui.p.icon(x, y, icons::DELETE, 31.0, ink);
                return;
            }
            let light = [ink[0], ink[1], ink[2], fill[3] + down * 0.30];
            let look = if down > 0.01 { light } else { fill };
            ui.p.shape(r, Look::paint(look, SIZE / 2.0));
            ui.p.text(
                x,
                y + 11.5,
                &c.to_string(),
                33.0,
                MEDIUM,
                ink,
                Align::Center,
            );
        });
    }
    let pressed = ui.pressed_keys(&keys);
    pressed.iter().for_each(|_| ui.feel(Feel::Tick));
    pressed
}

pub(crate) const PAD: Id = id("pad");
