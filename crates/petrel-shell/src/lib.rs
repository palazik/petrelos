// SPDX-License-Identifier: GPL-3.0-or-later
//! The lock screen, the home screen, the apps, moving between them, and the controls.
//!
//! The state is a set of springs. A finger moves them directly, and when it lifts they go on at its
//! speed. Drawing only reads them, so every movement can be caught and turned around at any point, and
//! any number of them can run at the same time.

mod alarm;
mod android;
mod apps;
mod battery;
mod bluetooth;
mod controls;
mod events;
mod files;
mod film;
mod find;
mod flow;
mod folder;
mod home;
mod icons;
mod keep;
mod keyboard;
mod marking;
mod meter;
mod net;
mod notices;
mod reading;
mod shortcuts;
mod shot;
mod stage;
mod system;
mod taste;
mod time;
mod ui;
mod wifi;
mod writing;

use std::collections::HashMap;
use std::path::PathBuf;

use petrel_motion::Spring;
use petrel_render::{Color, Face, Look, Painter, Paper, Rect, Scene, Text, rgb};

use film::Sign;
use notices::{Notice, Notices};
use shot::{Shot, Tap};
use stage::Stage;
use system::{Bell, LANDS, System, Timer};
use ui::{Memory, Ui, id};

pub use android::{
    ANDROID_SIZE, AndroidCommand, AndroidDraw, AndroidFile, AndroidFrame, AndroidInfo,
    AndroidLooks, AndroidNews, android_face,
};
pub use battery::Cell;
pub use bluetooth::{
    Bluetooth, BluetoothCommand, BluetoothPower, Gadget, GadgetKind, GadgetLink, PairingAsk,
};
pub use files::{
    Asker, Contents, DOCUMENTS, DOWNLOADS, Details, Drawing, DrawnLine, FileAnswer, FileCommand,
    FileEntry, FileKind, HOME, Listing, Opened, PICTURES, Sort, Space, VIDEOS, Verb, View, Work,
    Zone, bytes, label,
};
pub use film::Filming;
pub use meter::Meter;
pub use net::{Day, Hour, NetAnswer, NetCommand, Now, Spot, Weather};
pub use petrel_render::{Photo, Stamp};
pub use reading::{Block, BlockKind, Found, Offer, Picture, Run, WebPage, WebPicture};
pub use system::{Charge, Health, Link, Network, Problem, Request, Security, Wifi, WifiCommand};
pub use ui::{Feel, Key};

/// Who asks for the picture of the wallpaper.
const WALLPAPER: usize = usize::MAX;

/// The screen in points. The phone has 1440 x 3168 pixels.
pub const WIDTH: f32 = 396.0;
pub const HEIGHT: f32 = 871.2;
const MARGIN: f32 = 20.0;

const FOAM: Color = rgb(0xF3F8F7, 1.0);
const INK: Color = rgb(0x0A222C, 1.0);
const ALERT: Color = rgb(0xFF7A4D, 1.0);

const REGULAR: Face = Face::new(450, 100);
const MEDIUM: Face = Face::new(560, 100);
const BOLD: Face = Face::new(660, 102);
const HEAVY: Face = Face::new(640, 106);

#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub enum Phase {
    Down,
    Move,
    Up,
    /// The touch was taken away, so it must not count as a tap or a flick.
    Cancel,
}

fn part(t: f32, from: f32, to: f32) -> f32 {
    ((t - from) / (to - from)).clamp(0.0, 1.0)
}

fn ease(t: f32) -> f32 {
    t * t * (3.0 - 2.0 * t)
}

fn lerp(a: f32, b: f32, t: f32) -> f32 {
    a + (b - a) * t
}

fn faded(color: Color, opacity: f32) -> Color {
    [color[0], color[1], color[2], color[3] * opacity]
}

/// So many notices one app for Android can have.
const MOST_NOTICES: usize = 8;

pub struct Shell {
    memory: Memory,
    system: System,
    stage: Stage,
    /// 0 light, 1 dark.
    dark: Spring,
    accent: Color,
    /// How warm the light of the screen is.
    warm: Spring,
    /// How bright the screen is, as a part of what the slider says.
    bright: Spring,
    /// The photo on the wallpaper, and for how many frames it is still on its way to the GPU.
    backdrop: (u64, u8),
    /// Where each finger is, to show it.
    fingers: HashMap<usize, (f32, f32)>,
    /// Where the arrow of a mouse is.
    pointer: Option<(f32, f32)>,
    shot: Shot,
    sign: Sign,
    notices: Notices,
}

impl Default for Shell {
    fn default() -> Self {
        Self::new()
    }
}

impl Shell {
    pub fn new() -> Self {
        let system = System::new();
        Self {
            memory: Memory::new(),
            stage: Stage::new(),
            dark: Spring::new(0.0, 0.4, 1.0),
            accent: system.accent(),
            warm: Spring::new(0.0, 0.9, 1.0),
            bright: Spring::new(1.0, 0.6, 1.0),
            backdrop: (0, 0),
            system,
            fingers: HashMap::new(),
            pointer: None,
            shot: Shot::default(),
            sign: Sign::new(),
            notices: Notices::new(),
        }
    }

    /// Tells the time: seconds on a clock that never jumps, and since 1970 in UTC if that is known.
    /// True if the picture changes with it.
    pub fn set_time(&mut self, now: f64, utc: Option<i64>) -> bool {
        let wall = utc.map(|utc| utc + self.system.zone * 60);
        let before = std::mem::replace(&mut self.system.wall, wall);
        self.memory.now = now;
        self.system.now = now;
        self.system.battery.tick(now, utc);
        let answered = self.system.check_wifi() | self.system.blue.check(now);
        let leaves = self.shot.check(now) | self.notices.check(now);
        let minute = |time: Option<i64>| time.map(|time| time.div_euclid(60));
        let alarms = self.system.alarms.check(before, wall, now);
        if let alarm::News::Missed(minute) = alarms {
            let at = time::minute(i64::from(minute) * 60, self.system.long_hours);
            let notice = Notice {
                about: "alarm".into(),
                icon: icons::BELL,
                color: 0xC8503A,
                title: "Missed alarm".to_owned(),
                text: format!("It rang at {at}"),
                goal: Some((apps::CLOCK, Some("alarm".to_owned()))),
            };
            self.notices.post(notice, &self.system, false);
        }
        for (event, day) in self.system.events.check(before, wall) {
            let long = self.system.long_hours;
            let today = wall.map_or(day, |wall| wall.div_euclid(86_400));
            let when = match event.minute {
                Some(minute) => format!("at {}", time::minute(i64::from(minute) * 60, long)),
                None => "all day".to_owned(),
            };
            let day_name = if day == today { "Today" } else { "Tomorrow" };
            let notice = Notice {
                about: format!("event {} {day}", event.title).into(),
                icon: icons::CALENDAR,
                color: 0x9C4560,
                title: event.title,
                text: format!("{day_name}, {when}"),
                goal: Some((apps::CALENDAR, Some(day.to_string()))),
            };
            self.notices.post(notice, &self.system, false);
            self.memory.feels.push(Feel::Heavy);
            self.system.lights_up = true;
        }
        let rings = self.system.check_timer(now) | (alarms != alarm::News::Nothing);
        let (was, is) = (taste::is_night(before), taste::is_night(wall));
        if self.system.taste.follows_night && was != is {
            self.system.dark = is;
        }
        rings
            || answered
            || self.system.lights_up
            || leaves
            || self.sign.check(&self.system.film, now)
            || before != wall && (minute(before) != minute(wall) || self.memory.seconds)
    }

    /// Something is over and says so, also if the screen is off.
    pub fn rings(&self) -> bool {
        self.system.bell().is_some()
    }

    /// Something happened for which the screen shall come on. True once.
    pub fn lights_up(&mut self) -> bool {
        std::mem::take(&mut self.system.lights_up)
    }

    /// Names and values for the page about this phone. True if the picture changes with them.
    pub fn set_readings(&mut self, readings: Vec<(String, String)>) -> bool {
        let changed = self.system.wants_readings && self.system.readings != readings;
        self.system.readings = readings;
        changed
    }

    /// Whether anybody would see new readings.
    pub fn wants_readings(&self) -> bool {
        self.system.wants_readings
    }

    pub fn set_health(&mut self, health: Health) -> bool {
        self.system.health = health;
        self.system.measured += 1;
        self.system.wants_health
    }

    /// True if the picture changes with it.
    pub fn set_charge(&mut self, charge: Option<Charge>) -> bool {
        let system = &mut self.system;
        system.battery.hear(system.now, charge);
        let begins = system.saver.watch(charge);
        self.notices.watch(charge, begins, &self.system);
        std::mem::replace(&mut self.system.charge, charge) != charge
    }

    /// What else the gauge says. True if somebody looks at it.
    pub fn set_cell(&mut self, cell: Cell) -> bool {
        let changed = std::mem::replace(&mut self.system.cell, cell) != cell;
        changed && self.system.watches_battery
    }

    /// Tells that the screen goes on or off.
    pub fn set_lit(&mut self, lit: bool) {
        self.system.battery.light(self.system.now, lit);
    }

    /// Whether everything shall need less, as far as it can.
    pub fn saves(&self) -> bool {
        self.system.saver.on
    }

    /// How many times longer than usual questions in the background can wait.
    pub fn patience(&self) -> f64 {
        self.system.patience()
    }

    pub fn wants_health(&self) -> bool {
        self.system.wants_health
    }

    pub fn zone(&self) -> i64 {
        self.system.zone
    }

    /// Local time, in minutes from UTC.
    pub fn set_zone(&mut self, minutes: i64) {
        self.system.zone = minutes;
    }

    /// How many pictures a second the screen shall show.
    pub fn refresh_rate(&self) -> u32 {
        self.system.rate()
    }

    pub fn set_refresh_rate(&mut self, hertz: u32) {
        self.system.hertz = hertz;
    }

    /// The frame rate for the corner, if it is switched on. True if the picture changes with it.
    pub fn set_frames(&mut self, text: &str) -> bool {
        let text = if self.system.frames { text } else { "" };
        let changed = self.stage.frames != text;
        text.clone_into(&mut self.stage.frames);
        changed
    }

    /// From 0 to 1, as the slider shows it. The battery saver makes it darker than that.
    pub fn brightness(&self) -> f64 {
        self.system.brightness * self.bright.value()
    }

    /// Tells how bright the screen is now.
    pub fn set_brightness(&mut self, level: f64) {
        self.bright.jump(self.system.dimmed());
        self.system.brightness = (level / self.bright.value()).clamp(0.0, 1.0);
        self.stage.controls.set_brightness(self.system.brightness);
    }

    /// After how many seconds without a touch the screen shall go off, if at all.
    pub fn timeout(&self) -> Option<u64> {
        let pairs = self.system.blue.state.pairing.is_some();
        let stays_on = self.system.stay_on || self.rings() || pairs;
        (!stays_on).then_some(self.system.rests_after())
    }

    /// What the radio says about Wi-Fi. True if the picture changes with it.
    pub fn set_wifi(&mut self, wifi: Wifi) -> bool {
        let joined = |wifi: &Wifi| match &wifi.link {
            Link::Joined { name, .. } if wifi.present && wifi.on => Some(name.clone()),
            _ => None,
        };
        let before = joined(&self.system.wifi);
        let changed = self.system.tell_wifi(wifi);
        let (after, wifi) = (joined(&self.system.wifi), &self.system.wifi);
        if after.is_some() && before.is_none() {
            self.notices.withdraw("wifi");
        }
        if let (Some(name), None, true) = (
            before,
            after,
            wifi.present && wifi.on && !self.system.watches_wifi,
        ) {
            let notice = Notice {
                about: "wifi".into(),
                icon: icons::WIFI,
                color: apps::WIFI_COLOR,
                title: crate::wifi::name(&name),
                text: "The Wi-Fi connection is lost".to_owned(),
                goal: Some((apps::SETTINGS, Some("wifi".to_owned()))),
            };
            self.notices.post(notice, &self.system, false);
        }
        changed
    }

    /// What the radio shall do since the last call. While the page with the networks is open it also
    /// asks for a new look at them now and then, so this wants to be called about every second.
    pub fn wifi_commands(&mut self) -> Vec<WifiCommand> {
        self.system.take_wifi_commands()
    }

    /// The same for Bluetooth. Before the first call there is no sign of it.
    pub fn set_bluetooth(&mut self, state: Bluetooth) -> bool {
        let linked = |state: &Bluetooth| -> Vec<(usize, String)> {
            let on = state.present && state.is_on();
            let gadgets = state.gadgets.iter();
            gadgets
                .filter(|gadget| on && gadget.link == GadgetLink::Connected)
                .map(|gadget| (gadget.id, bluetooth::name(gadget)))
                .collect()
        };
        let before = linked(&self.system.blue.state);
        let began = self.system.blue.state.present;
        let changed = self.system.blue.tell(self.system.now, state);
        if self.system.blue.watched || !began {
            return changed;
        }
        let blue = &self.system.blue.state;
        let after = linked(blue);
        let on = blue.present && blue.is_on();
        let differs = |a: &[(usize, String)], b: &[(usize, String)]| {
            let new = a.iter().find(|one| b.iter().all(|other| other.0 != one.0));
            new.map(|one| one.1.clone())
        };
        let news = (differs(&after, &before).map(|name| (name, "Connected")))
            .or_else(|| Some((differs(&before, &after).filter(|_| on)?, "Disconnected")));
        if let Some((title, text)) = news {
            let notice = Notice {
                about: "bluetooth".into(),
                icon: icons::BLUETOOTH,
                color: apps::BLUETOOTH_COLOR,
                title,
                text: text.to_owned(),
                goal: Some((apps::SETTINGS, Some("bluetooth".to_owned()))),
            };
            self.notices.post(notice, &self.system, false);
        }
        changed
    }

    pub fn bluetooth_commands(&mut self) -> Vec<BluetoothCommand> {
        self.system.blue.take(self.system.now)
    }

    /// A picture of the screen was just taken. Returns a name for its file.
    pub fn begin_shot(&mut self) -> String {
        self.shot.begin(self.memory.now);
        self.memory.feels.push(Feel::Click);
        shot::name(self.system.wall)
    }

    /// The picture, made small.
    pub fn show_shot(&mut self, small: Stamp) {
        self.shot.show(small);
    }

    /// Where its file is, or why there is none.
    pub fn shot_saved(&mut self, result: Result<PathBuf, String>) {
        if let Ok(path) = &result {
            let notice = Notice {
                about: "shot".into(),
                icon: icons::PICTURE,
                color: 0x2C7F86,
                title: "Screenshot saved".to_owned(),
                text: files::label(path.file_name().unwrap_or_default()),
                goal: Some((apps::FILES, Some(path.to_string_lossy().into_owned()))),
            };
            // The print in the corner says it already.
            self.notices.post(notice, &self.system, true);
        }
        self.shot.saved(result);
    }

    /// Tells that somebody films the screen when `filming` says so.
    pub fn set_can_film(&mut self) {
        self.system.film.can = true;
    }

    /// Whether the screen shall be filmed now, and how.
    pub fn filming(&self) -> Option<Filming> {
        let film = &self.system.film;
        let begins = film.since.is_some() || self.stage.is_clear();
        (film.wanted && begins).then(|| film.is_asked())
    }

    /// A name for the film that begins now.
    pub fn film_name(&self) -> String {
        film::name(self.system.wall)
    }

    /// The first picture of it is there.
    pub fn film_runs(&mut self) {
        self.system.film.since = Some(self.system.now);
        self.memory.feels.push(Feel::Click);
    }

    /// The screen goes off: it is not asked for any more.
    pub fn end_film(&mut self) {
        self.system.film.wanted = false;
    }

    /// Where the film is, or why there is none. `why` tells if it ended by itself.
    pub fn film_over(&mut self, result: Result<PathBuf, String>, why: Option<&str>) {
        (self.system.film.wanted, self.system.film.since) = (false, None);
        self.memory.feels.push(Feel::Click);
        let notice = film::notice(result, why);
        self.notices.post(notice, &self.system, false);
    }

    /// Where the arrow of a mouse is, in points. True if the picture changes with it.
    pub fn set_pointer(&mut self, at: Option<(f32, f32)>) -> bool {
        std::mem::replace(&mut self.pointer, at) != at
    }

    /// What shall be done with files since the last call.
    pub fn file_commands(&mut self) -> Vec<(Asker, FileCommand)> {
        self.system.take_file_commands()
    }

    /// What came of it, and what is still going on. Before the first call there are no files, and
    /// nothing in the shell offers any. True if the picture changes with it.
    pub fn set_files(&mut self, answers: Vec<(Asker, FileAnswer)>, work: Option<Work>) -> bool {
        let verb = self.system.work.map(|work| work.verb);
        let over = answers.iter().find_map(|(_, answer)| match answer {
            FileAnswer::Over(result) => Some(result.clone()),
            _ => None,
        });
        if let (Some(result), Some(verb)) = (over, verb)
            && self.stage.showing() != "Files"
        {
            let (done, not) = match verb {
                Verb::Copy => ("Copied", "Not copied"),
                Verb::Move => ("Moved", "Not moved"),
                Verb::Delete => ("Deleted", "Not deleted"),
            };
            let (title, text) = match result {
                Ok(text) => (done, text.unwrap_or_else(|| "All of it is done".to_owned())),
                Err(why) => (not, why),
            };
            let notice = Notice {
                about: "files".into(),
                icon: icons::FOLDER,
                color: 0x3F6E9A,
                title: title.to_owned(),
                text,
                goal: Some((apps::FILES, None)),
            };
            self.notices.post(notice, &self.system, false);
        }
        self.system.tell_files(answers, work)
    }

    /// What shall be done with Android apps since the last call.
    pub fn android_commands(&mut self) -> Vec<AndroidCommand> {
        let internet = !self.system.is_offline();
        self.system.android.take_commands(internet)
    }

    /// Takes the notifications out of what apps said, and what only the one in front may do.
    fn post_from_apps(&mut self, mut news: Vec<AndroidNews>) -> Vec<AndroidNews> {
        let about = |slot: usize, key: &str| format!("android {slot} {key}");
        let front = self.stage.front_app();
        let post = |news: &mut AndroidNews| match news {
            AndroidNews::Notice {
                slot,
                key,
                title,
                text,
                quiet,
            } => {
                let (slot, app) = (*slot, apps::APPS.len() + *slot);
                let Some(guest) = self.system.guest(slot) else {
                    return true;
                };
                if self.system.android.muted[slot] {
                    return true;
                }
                // It always says whose it is.
                let name = &guest.info.name;
                let title = match title.trim() {
                    "" => name.clone(),
                    title if title == name => name.clone(),
                    title => format!("{name}: {title}"),
                };
                let notice = Notice {
                    about: about(slot, key).into(),
                    icon: icons::PACKAGE,
                    color: 0x3B7350,
                    title,
                    text: std::mem::take(text),
                    goal: Some((app, Some(std::mem::take(key)))),
                };
                let quiet = *quiet || front == Some(app);
                self.notices.make_room(app, &notice.about, MOST_NOTICES);
                self.notices.post(notice, &self.system, quiet);
                true
            }
            AndroidNews::Withdrawn { slot, key } => {
                self.notices.withdraw(&about(*slot, key));
                true
            }
            // It waits for an answer, so it gets one.
            AndroidNews::Picks { slot, .. } => {
                let behind = front != Some(apps::APPS.len() + *slot);
                if behind {
                    self.system.android.give(*slot, None);
                }
                behind
            }
            // Nobody may read the clipboard or open pages behind the user's back.
            AndroidNews::Pastes { slot }
            | AndroidNews::Copies { slot, .. }
            | AndroidNews::Browses { slot, .. } => front != Some(apps::APPS.len() + *slot),
            _ => false,
        };
        news.extract_if(.., post).for_each(drop);
        news
    }

    /// What they did. Before the first call there is nobody who runs any, and nothing in the shell
    /// offers it. True if the picture changes with it.
    pub fn set_android(&mut self, news: Vec<AndroidNews>) -> bool {
        let all = news.len();
        let news = self.post_from_apps(news);
        let posted = news.len() < all;
        let android = &mut self.system.android;
        let installs =
            (android.installs.as_ref()).map(|(slot, guest)| (*slot, guest.info.name.clone()));
        let changed = android.tell(news) || posted;
        let there = |slot: usize| android.all.get(slot).is_some_and(Option::is_some);
        self.notices
            .forget_apps(|app| app < apps::APPS.len() || there(app - apps::APPS.len()));
        if let Some((slot, name)) = installs.filter(|_| android.installs.is_none())
            && self.stage.showing() != "Files"
        {
            let works = android.failed.is_none();
            let notice = Notice {
                about: "install".into(),
                icon: icons::PACKAGE,
                color: 0x3B7350,
                title: name,
                text: if works { "Installed" } else { "Not installed" }.to_owned(),
                goal: works.then_some((apps::APPS.len() + slot, None)),
            };
            self.notices.post(notice, &self.system, false);
        }
        changed
    }

    /// What shall be asked of the internet since the last call.
    pub fn net_commands(&mut self) -> Vec<(Asker, NetCommand)> {
        self.system.net.take()
    }

    /// What came back. Before the first call there is no internet for the shell. True if the picture
    /// changes with it.
    pub fn set_net(&mut self, answers: Vec<(Asker, NetAnswer)>) -> bool {
        if self.stage.showing() != apps::APPS[apps::WEB].name {
            for notice in answers.iter().filter_map(|(_, answer)| net::notice(answer)) {
                self.notices.post(notice, &self.system, false);
            }
        }
        self.system.net.tell(answers)
    }

    /// Whether the time can be relied on, or nobody is going to set it.
    pub fn is_time_good(&self) -> bool {
        self.system.is_time_good()
    }

    /// Tells that the phone has a motor that works.
    pub fn set_can_vibrate(&mut self) {
        self.system.can_vibrate = true;
    }

    /// Tells that the camera's light works.
    pub fn set_can_light(&mut self) {
        self.system.can_light = true;
    }

    /// Tells that `Request::Measure` is understood, or how it went.
    pub fn set_measurement(&mut self, result: &str) {
        self.system.can_measure = true;
        result.clone_into(&mut self.system.measurement);
    }

    /// How `Request::Rush` went.
    pub fn set_rush(&mut self, result: &str) {
        result.clone_into(&mut self.system.rush);
    }

    pub fn torch(&self) -> bool {
        self.system.torch
    }

    /// Tells what the light really does, if that is not what was asked for.
    pub fn set_torch(&mut self, on: bool) -> bool {
        let changed = self.system.torch != on;
        self.system.torch = on;
        changed
    }

    /// Ends the message that something is over. An alarm comes back later: a key is pressed half asleep.
    /// False if there is none.
    pub fn stop_ringing(&mut self) -> bool {
        let rings = self.rings();
        match self.system.bell() {
            Some((Bell::Timer, _)) => self.system.timer = Timer::Off,
            Some((Bell::Alarm(_), _)) => self.system.alarms.put_off(self.system.wall),
            None => {}
        }
        rings
    }

    /// A key of a real keyboard. Does nothing unless a text is being written.
    pub fn write(&mut self, key: Key) {
        if self.memory.focus.is_some() {
            self.memory.typed.push(key);
        }
    }

    /// Whether pressing the power key twice does something.
    pub fn has_double_press(&self) -> bool {
        let shortcut = self.system.shortcuts.of[shortcuts::POWER];
        shortcut.icon(&self.system).is_some()
    }

    /// The power key was pressed twice.
    pub fn press_twice(&mut self) {
        self.stage.run(shortcuts::POWER, &mut self.system);
        self.memory.wake();
    }

    /// Offers to switch off, restart or lock, for when the power key is held.
    pub fn show_power_menu(&mut self) {
        self.stage.show_menu(&mut self.memory);
    }

    /// What the motor shall do since the last call.
    pub fn feels(&mut self) -> Vec<Feel> {
        let feels = std::mem::take(&mut self.memory.feels);
        if self.system.vibrate {
            feels
        } else {
            Vec::new()
        }
    }

    /// What was asked for since the last call.
    pub fn requests(&mut self) -> Vec<Request> {
        std::mem::take(&mut self.system.requests)
    }

    /// Locks at once, for when the screen goes off. Open apps stay open behind it.
    pub fn lock(&mut self) {
        self.fingers.clear();
        self.system.watches_wifi = false;
        (self.system.blue.watched, self.system.blue.looks) = (false, false);
        self.shot.forget();
        self.sign.forget();
        self.notices.rest();
        self.memory.let_go(self.memory.now);
        self.stage.lock(&self.system);
        // No frame comes after this one, so apps hear now that nobody sees them.
        self.stage.rest(&mut self.system);
    }

    /// What is in front, or on its way there.
    pub fn showing(&self) -> &'static str {
        self.stage.showing()
    }

    /// Draws every letter and sign that is likely to be needed, by going through all apps without
    /// showing it. Otherwise the first look at a page takes as long as a whole frame may.
    pub fn rehearse(text: &mut Text, size: (u32, u32)) {
        let mut scene = Scene::default();
        // Until it rests: letters have other sizes on the way than in the end.
        let mut go = |shell: &mut Self| {
            for _ in 0..150 {
                if !shell.frame(1.0 / 60.0, &mut scene, text, size) {
                    break;
                }
            }
        };
        let new = |pose: &str| {
            let mut shell = Self::new();
            shell.set_time(0.0, Some(1_798_744_500));
            shell.pose(pose);
            shell
        };
        for pose in [
            "lock",
            "asking",
            "power",
            "writing",
            "stopwatch",
            "timer",
            "wifi",
            "wifi-password",
            "controls-wifi",
            "bluetooth",
            "pairing",
            "pairing-code",
            "files",
        ] {
            go(&mut new(pose));
        }
        // All ten digits, from the large ones to the small.
        let mut shell = new("lock");
        for minute in [754, 414, 1086, 599] {
            shell.set_time(0.0, Some(1_798_675_200 + minute * 60));
            shell.pose("lock");
            shell.stage.unlock();
            go(&mut shell);
        }
        for i in 0..apps::APPS.len() {
            shell.stage.launch(i);
            go(&mut shell);
            shell.stage.leave(&mut shell.memory);
            go(&mut shell);
        }
        shell.stage.cards();
        go(&mut shell);
        shell.stage.pull_down();
        go(&mut shell);
    }

    /// The screen comes on: the picture rises out of the dark.
    pub fn wake(&mut self) {
        self.stage.wake.jump(0.0);
        self.stage.wake.set_target(1.0);
    }

    /// It does so from where it is, after it had begun to sink.
    pub fn rise(&mut self) {
        self.stage.wake.set_target(1.0);
    }

    /// The picture sinks into the dark, before the screen goes off.
    pub fn fall_asleep(&mut self) {
        self.stage.wake.set_target(0.0);
    }

    /// Whether nothing is left to see.
    pub fn is_dark(&self) -> bool {
        self.stage.wake.target() == 0.0 && self.stage.wake.value() < 0.02
    }

    /// Goes straight to a state, for pictures. "dark" in front of a name makes it dark, "plain" leaves
    /// out all blur, and a number behind it is how far a movement has come: "dark-pulling@0.3".
    pub fn pose(&mut self, name: &str) -> bool {
        let (name, blur) = match name.strip_prefix("plain-") {
            Some(name) => (name, false),
            None => (name, true),
        };
        self.system.blur = blur;
        // With the largest and boldest text.
        let name = match name.strip_prefix("large-") {
            Some(name) => {
                (self.system.text_size, self.system.bold) = (3, true);
                name
            }
            None => name,
        };
        // With a second keyboard, which has more keys.
        let name = match name.strip_prefix("turkish-") {
            Some(name) => {
                self.system.taste.switch_layout(9);
                name
            }
            None => name,
        };
        let (name, dark) = match name.strip_prefix("dark-") {
            Some(name) => (name, true),
            None => (name, false),
        };
        if let (true, Some(small)) = (name == "shot", shot::pose()) {
            self.shot.begin(0.0);
            self.shot.show(small);
            return self.pose("clock");
        }
        let name = match name.strip_prefix("styled-") {
            Some(name) => {
                let taste = &mut self.system.taste;
                (taste.shape, taste.size, taste.paint) = (1, 2, 2);
                (taste.clock, taste.message) = (2, "If found, please call home".to_owned());
                taste.hue = Some(0.86);
                name
            }
            None => name,
        };
        let name = match name.strip_prefix("recording-") {
            Some(name) => {
                let film = &mut self.system.film;
                (film.can, film.wanted, film.since) = (true, true, Some(-754.0));
                self.system.taste.tiles[1] = controls::RECORD;
                name
            }
            None => name,
        };
        let name = match name.strip_prefix("warm-") {
            Some(name) => {
                self.system.taste.warm = taste::When::Always;
                self.warm.jump(f64::from(self.system.taste.warmth));
                name
            }
            None => name,
        };
        let name = match name.strip_prefix("photo-") {
            Some(name) => {
                self.system.taste.picture = taste::example();
                self.system.taste.tone = 1;
                name
            }
            None => name,
        };
        self.system.dark = dark;
        self.dark.jump(f64::from(u8::from(dark)));
        if name == "battery" {
            self.system.battery.pose(self.system.now);
            let (millivolts, celsius) = (Some(3874), Some(27.4));
            self.set_cell(Cell {
                millivolts,
                celsius,
            });
        }
        if name == "alert" {
            self.system.timer = Timer::Rings { since: -0.6 };
        }
        if name.contains("alarm") {
            for (minute, days) in [(405, 0..5), (570, 5..7), (1290, 0..0)] {
                let mut alarm = alarm::Alarm::new(minute);
                alarm.days[days].fill(true);
                alarm.on = minute != 1290;
                self.system.alarms.list.push(alarm);
            }
        }
        if let Some(rest) = name.strip_prefix("told-") {
            let known = self.pose(rest);
            self.pose_notices();
            self.pose_events();
            self.stage.pose_sky();
            return known;
        }
        if name == "calendar" {
            self.pose_events();
        }
        if name == "alarm-rings" {
            let keys = self.system.alarms.list.iter().take(1);
            self.system.alarms.rings = Some(alarm::Ring {
                minute: 405,
                keys: keys.map(|alarm| alarm.key).collect(),
                since: -0.6,
            });
        }
        self.stage.pose(name, &mut self.memory, &mut self.system)
    }

    /// Made up, for pictures.
    fn pose_events(&mut self) {
        for (title, by, minute) in [
            ("Ferry to the island", 0, Some(1250)),
            ("Holidays", 0, None),
            ("Dentist", 5, Some(600)),
        ] {
            self.system.events.list.push(events::Event {
                title: title.to_owned(),
                day: 20_818 + by,
                minute,
                reminds: 1,
                repeat: events::Repeat::Once,
            });
        }
    }

    fn pose_notices(&mut self) {
        let example = |about: &'static str, icon, color, title: &str, text: &str| Notice {
            about: about.into(),
            icon,
            color,
            title: title.to_owned(),
            text: text.to_owned(),
            goal: Some((apps::CLOCK, None)),
        };
        for notice in [
            example(
                "wifi",
                icons::WIFI,
                apps::WIFI_COLOR,
                "Example",
                "The Wi-Fi connection is lost",
            ),
            example(
                "shot",
                icons::PICTURE,
                0x2C7F86,
                "Screenshot saved",
                "Screenshot 31 December 19.14.png",
            ),
            example(
                "alarm",
                icons::BELL,
                0xC8503A,
                "Missed alarm",
                "It rang at 06:45",
            ),
            example(
                "battery",
                icons::BATTERY,
                0x3B7350,
                "Battery full",
                "100%. It can come off the cable",
            ),
        ] {
            self.notices.post(notice, &self.system, false);
        }
        for _ in 0..200 {
            let scene = self.stage.notices(&self.system);
            self.notices.advance(0.01, scene);
        }
    }

    /// A finger, by its number, in points.
    pub fn touch(&mut self, finger: usize, phase: Phase, x: f32, y: f32, time: f64) {
        self.memory.now = self.memory.now.max(time);
        let (memory, system, stage) = (&mut self.memory, &mut self.system, &mut self.stage);
        let print = match phase {
            Phase::Down => self.shot.down(finger, (x, y)),
            Phase::Move => self.shot.moved(finger, x),
            Phase::Up => self.shot.up(finger, false, time),
            Phase::Cancel => self.shot.up(finger, true, time),
        };
        match print {
            Tap::Nothing => {}
            Tap::Taken => return memory.wake(),
            Tap::Open(path) => {
                stage.show_file(&path);
                return memory.wake();
            }
        }
        let notice = match phase {
            Phase::Down => self.notices.down(finger, (x, y), time),
            Phase::Move => self.notices.moved(finger, (x, y)),
            Phase::Up => self.notices.up(finger, false, time),
            Phase::Cancel => self.notices.up(finger, true, time),
        };
        match notice {
            notices::Tap::Nothing => {}
            notices::Tap::Taken => return memory.wake(),
            notices::Tap::Passed(from, since) => stage.down(memory, system, finger, from, since),
            notices::Tap::Open(goal) => {
                stage.follow(goal, system);
                return memory.wake();
            }
        }
        let sign = match phase {
            Phase::Down => self.sign.down(finger, (x, y), time),
            Phase::Move => self.sign.moved(finger, (x, y)),
            Phase::Up => self.sign.up(finger, false),
            Phase::Cancel => self.sign.up(finger, true),
        };
        match sign {
            film::Tap::Nothing => {}
            film::Tap::Taken => return memory.wake(),
            film::Tap::Passed(from, since) => stage.down(memory, system, finger, from, since),
            film::Tap::End => {
                system.film.wanted = false;
                return memory.wake();
            }
        }
        match phase {
            Phase::Down => {
                self.fingers.insert(finger, (x, y));
                stage.down(memory, system, finger, (x, y), time);
            }
            Phase::Move => {
                self.fingers.insert(finger, (x, y));
                stage.moved(memory, system, finger, (x, y), time);
            }
            Phase::Up | Phase::Cancel => {
                self.fingers.remove(&finger);
                stage.up(memory, system, finger, time, phase == Phase::Cancel);
            }
        }
    }

    /// Moves everything on by `dt` seconds and draws it. Returns false once nothing moves any more.
    pub fn frame(&mut self, dt: f64, scene: &mut Scene, text: &mut Text, size: (u32, u32)) -> bool {
        let dt = dt * self.system.pace();
        self.memory.begin(dt);
        self.system.wants_readings = false;
        self.system.film.hides = false;
        self.system.wants_health = false;
        self.system.watches_battery = false;
        self.system.photo = None;
        let watched = std::mem::take(&mut self.system.watches_wifi);
        let looked = std::mem::take(&mut self.system.blue.looks);
        self.system.blue.watched = false;
        self.dark.set_target(f64::from(u8::from(self.system.dark)));
        self.dark.advance(dt);
        let mut moving = !self.dark.settled(0.002);
        let wanted = self.system.accent();
        let near = 1.0 - (-dt * 13.0).exp() as f32;
        for (now, wanted) in self.accent.iter_mut().zip(wanted) {
            *now += (wanted - *now) * near;
            if (wanted - *now).abs() < 0.002 {
                *now = wanted;
            } else {
                moving = true;
            }
        }
        if std::mem::take(&mut self.system.film.clears) {
            self.stage.clear();
        }
        moving |= self.stage.advance(dt, &self.system);
        self.stage.end_closed(&mut self.memory);
        let scene_of_notices = self.stage.notices(&self.system);
        moving |= self.notices.advance(dt, scene_of_notices);

        let taste = &self.system.taste;
        let warm = taste.warm.now(self.system.wall);
        self.warm
            .set_target(if warm { f64::from(taste.warmth) } else { 0.0 });
        self.warm.advance(dt);
        moving |= !self.warm.settled(0.002);
        self.bright.set_target(self.system.dimmed());
        self.bright.advance(dt);
        moving |= !self.bright.settled(0.002);
        scene.set_tone(taste.tone(self.warm.value().clamp(0.0, 1.0) as f32));
        // A few rows of it go to the GPU with each frame.
        let photo = taste.picture.as_ref().map_or(0, |photo| photo.id());
        if self.backdrop.0 != photo {
            self.backdrop = (photo, 12);
        }
        self.backdrop.1 = self.backdrop.1.saturating_sub(1);
        moving |= self.backdrop.1 > 0;
        scene.set_backdrop(taste.picture.clone());

        scene.clear();
        text.begin();
        let land = LANDS[self.system.land].1;
        scene.set_paper(Paper::at(self.system.hour(), land, 0.0));
        let theme = ui::Theme::new(self.dark.value() as f32, self.accent);
        let density = size.0 as f32 / WIDTH;
        let blur = self.system.blurs();
        text.set_bold(self.system.bold);
        let mut p = Painter::new(scene, text, size, density, blur);
        let (memory, system) = (&mut self.memory, &mut self.system);
        self.stage.world(&mut p, memory, system, theme);
        if self.stage.has_front() {
            self.stage.front(&mut p, memory, system, theme);
        }
        self.stage.after(memory, system);
        let place = self.stage.film_place();
        let ui = &mut Ui::new(&mut p, memory, system, theme, id("film"), false);
        moving |= self.sign.draw(ui, place);
        self.notices.draw(&mut p, system.long_hours);
        self.notices.draw_banner(&mut p);
        if system.watches_wifi && !watched {
            system.next_scan = 0.0;
        }
        if system.blue.looks && !looked {
            system.blue.hurry();
        }
        if system.film.shows_fingers(system.touches) {
            for &(x, y) in self.fingers.values() {
                let r = Rect::new(x - 26.0, y - 26.0, 52.0, 52.0);
                p.shape(r, Look::paint(rgb(0xFF7A4D, 0.35), 26.0));
            }
        }
        moving |= self.shot.draw(&mut p, dt);
        if let Some((x, y)) = self.pointer {
            let (x, y) = (x + 7.0, y + 9.0);
            p.icon(x, y, icons::ARROW, 24.0, FOAM);
            p.icon(x, y, icons::ARROW_EDGE, 24.0, INK);
        }
        let dark = 1.0 - (self.stage.wake.value() as f32).clamp(0.0, 1.0);
        if dark > 0.001 {
            let all = Rect::new(0.0, 0.0, WIDTH, HEIGHT);
            p.shape(all, Look::paint(rgb(0x000000, dark), 0.0));
        }
        scene.set_photo(self.system.photo.clone());
        self.memory.end() || moving
    }
}

#[cfg(test)]
mod filing;
#[cfg(test)]
mod monkey;
#[cfg(test)]
mod online;
#[cfg(test)]
mod pairing;
#[cfg(test)]
mod tests;
#[cfg(test)]
mod visiting;
