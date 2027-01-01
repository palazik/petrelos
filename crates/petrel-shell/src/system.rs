// SPDX-License-Identifier: GPL-3.0-or-later
//! What all of the interface shares: the settings, and what goes on in the background.

use std::sync::Arc;

use petrel_render::{Color, Land, Photo, rgb};

use crate::WALLPAPER;
use crate::alarm::Alarms;
use crate::android::Guests;
use crate::apps::{APPS, SETTINGS};
use crate::battery::{Cell, DIM, Log, REST, Saver};
use crate::bluetooth::Blue;
use crate::events::Events;
use crate::files::{Asker, FileAnswer, FileCommand, View, Work};
use crate::film::Film;
use crate::net::{Net, Sky};
use crate::shortcuts::Shortcuts;
use crate::taste::{Taste, hued};

/// The colours to choose from for what stands out.
pub(crate) const ACCENTS: [(&str, u32); 6] = [
    ("Sea", 0x2C7F86),
    ("Ember", 0xC8593A),
    ("Moss", 0x55803C),
    ("Dusk", 0x6460B4),
    ("Sand", 0xA87A28),
    ("Berry", 0xB04A72),
];
pub(crate) const LANDS: [(&str, Land); 3] = [
    ("Swells", Land::Swells),
    ("Mountains", Land::Mountains),
    ("Air", Land::Air),
];
/// Hours that show each light best, for wallpapers that do not follow the day.
pub(crate) const LIGHTS: [(&str, f32); 5] = [
    ("Dawn", 6.3),
    ("Morning", 8.7),
    ("Noon", 13.0),
    ("Sunset", 19.0),
    ("Night", 0.6),
];
pub(crate) const RATES: [(&str, u32); 2] = [("60 Hz", 60), ("120 Hz", 120)];
pub(crate) const TIMES: [(&str, u64); 4] = [
    ("30 s", 30),
    ("1 min", 60),
    ("5 min", 300),
    ("30 min", 1800),
];
pub(crate) const PACES: [(&str, f64); 3] = [("Calm", 0.72), ("Normal", 1.0), ("Quick", 1.45)];

/// What the shell asks the phone to do.
#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub enum Request {
    Lock,
    ScreenOff,
    Restart,
    PowerOff,
    /// Measure how smoothly everything moves.
    Measure,
    /// The same, while apps open and close as fast as hands can.
    Rush,
}

/// Sizes for what is read and written.
pub(crate) const TEXT_SIZES: [(&str, f32); 4] = [
    ("Small", 0.88),
    ("Normal", 1.0),
    ("Large", 1.2),
    ("Largest", 1.45),
];

/// What the battery's own gauge says.
#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub struct Charge {
    pub percent: u8,
    pub charging: bool,
}

/// Measured on the phone. What it cannot tell is empty.
#[derive(Clone, Debug, Default, PartialEq)]
pub struct Health {
    /// How busy each processor core is, from 0 to 1.
    pub cores: Vec<f32>,
    pub graphics: Option<f32>,
    /// Megahertz.
    pub graphics_speed: Option<f32>,
    /// Degrees Celsius.
    pub processor_heat: Option<f32>,
    pub graphics_heat: Option<f32>,
    /// Gigabytes: used, and all there are.
    pub memory: Option<(f32, f32)>,
}

/// Whether a network can be joined, and what it needs.
#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub enum Security {
    Open,
    /// One password for everybody.
    Personal,
    Unsupported,
}

#[derive(Clone, Debug, PartialEq, Eq)]
pub struct Network {
    pub name: String,
    /// From 0 to 4.
    pub bars: u8,
    pub security: Security,
}

/// Why a network could not be joined.
#[derive(Clone, Debug, PartialEq, Eq)]
pub enum Problem {
    WrongPassword,
    NoAnswer,
    NoAddress,
    Failed(String),
}

#[derive(Clone, Debug, Default, PartialEq, Eq)]
pub enum Link {
    #[default]
    None,
    Joining(String),
    Joined {
        name: String,
        bars: u8,
        address: String,
    },
    Problem {
        name: String,
        problem: Problem,
    },
}

impl Link {
    /// The network it is about.
    pub fn name(&self) -> Option<&str> {
        match self {
            Self::None => None,
            Self::Joining(name) | Self::Joined { name, .. } | Self::Problem { name, .. } => {
                Some(name)
            }
        }
    }
}

/// What the radio says. Without one there is no sign of Wi-Fi anywhere.
#[derive(Clone, Debug, Default, PartialEq, Eq)]
pub struct Wifi {
    pub present: bool,
    pub on: bool,
    pub scanning: bool,
    pub networks: Vec<Network>,
    pub link: Link,
    /// The clock was set by the internet since the start.
    pub timed: bool,
}

/// What the shell asks the radio to do.
#[derive(Clone, PartialEq, Eq)]
pub enum WifiCommand {
    On(bool),
    Scan,
    Join {
        name: String,
        password: Option<String>,
    },
    Leave,
}

/// Written by hand, so that no password ever gets into a log.
impl std::fmt::Debug for WifiCommand {
    fn fmt(&self, f: &mut std::fmt::Formatter<'_>) -> std::fmt::Result {
        match self {
            Self::On(on) => f.debug_tuple("On").field(on).finish(),
            Self::Scan => f.write_str("Scan"),
            Self::Join { name, password } => f
                .debug_struct("Join")
                .field("name", name)
                .field("password", &password.as_ref().map(|_| "(secret)"))
                .finish(),
            Self::Leave => f.write_str("Leave"),
        }
    }
}

/// How often it looks for networks while the page with them is open, in seconds.
const SCANS: f64 = 10.0;
/// How long what was asked for is shown before the radio has confirmed it.
const TRUST: f64 = 4.0;

/// Counts down in the background, also while the screen is off.
#[derive(Clone, Copy, Debug, PartialEq)]
pub(crate) enum Timer {
    Off,
    /// Until this time on the clock that never jumps, of this many seconds.
    Runs {
        until: f64,
        whole: f64,
    },
    Paused {
        left: f64,
        whole: f64,
    },
    /// It is over, since this time, and says so until somebody stops it.
    Rings {
        since: f64,
    },
}

/// What can ring.
#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub(crate) enum Bell {
    Timer,
    /// Set to this many minutes after midnight.
    Alarm(u32),
}

#[derive(Clone, Debug, Default)]
pub(crate) struct Stopwatch {
    pub since: Option<f64>,
    pub before: f64,
    /// The time at the end of each lap.
    pub laps: Vec<f64>,
}

impl Stopwatch {
    pub fn elapsed(&self, now: f64) -> f64 {
        self.before + self.since.map_or(0.0, |since| (now - since).max(0.0))
    }

    pub fn toggle(&mut self, now: f64) {
        match self.since {
            Some(_) => {
                self.before = self.elapsed(now);
                self.since = None;
            }
            None => self.since = Some(now),
        }
    }
}

pub(crate) struct System {
    pub brightness: f64,
    pub dark: bool,
    pub stay_on: bool,
    pub frames: bool,
    pub slow: bool,
    /// Shows where the fingers are.
    pub touches: bool,
    pub hertz: u32,
    /// Whether what is behind something goes out of focus. Otherwise it only gets darker.
    pub blur: bool,
    /// The screen goes off when nobody touched it for this many seconds.
    pub timeout: u64,
    /// Local time, in minutes from UTC.
    pub zone: i64,
    /// 18:05 instead of 6:05.
    pub long_hours: bool,
    pub accent: usize,
    pub taste: Taste,
    pub land: usize,
    /// One of `LIGHTS`, or `None` to follow the time of day.
    pub light: Option<usize>,
    pub pace: usize,
    pub vibrate: bool,
    /// Whether there is a motor that works.
    pub can_vibrate: bool,
    /// Whether the camera's light works, and whether it is on.
    pub can_light: bool,
    /// Whether smoothness can be measured, and what came out the last time.
    pub can_measure: bool,
    pub measurement: String,
    pub rush: String,
    pub torch: bool,
    pub shortcuts: Shortcuts,
    /// How large letters are in what is read and written: one of `TEXT_SIZES`.
    pub text_size: usize,
    pub bold: bool,
    /// Apps and pages fade instead of flying.
    pub calm: bool,
    /// Apps that ask for the passcode.
    pub private: [bool; APPS.len()],
    /// Apps whose notices are not shown.
    pub silent: [bool; APPS.len()],
    pub film: Film,
    pub passcode: Option<String>,
    pub timer: Timer,
    pub alarms: Alarms,
    pub events: Events,
    /// Something is worth a light screen.
    pub lights_up: bool,
    pub stopwatch: Stopwatch,
    /// Seconds since 1970 in local time, if that is known.
    pub wall: Option<i64>,
    /// Names and values for the page about this phone.
    pub readings: Vec<(String, String)>,
    pub health: Health,
    /// How many times it was measured.
    pub measured: u64,
    /// Something shows them.
    pub wants_readings: bool,
    pub wants_health: bool,
    /// Empty as long as nothing measures it. Then no battery is shown.
    pub charge: Option<Charge>,
    pub cell: Cell,
    pub battery: Log,
    pub saver: Saver,
    /// The page about it is on the screen.
    pub watches_battery: bool,
    pub requests: Vec<Request>,
    /// An app that shall be opened at one of its pages.
    pub visit: Option<(usize, Option<String>)>,
    /// Seconds on the clock that never jumps.
    pub now: f64,
    /// Wi-Fi as it is shown: what the radio told, and what was just asked of it.
    pub wifi: Wifi,
    told: Wifi,
    /// Until when what was asked for counts more.
    trusted: f64,
    wifi_commands: Vec<WifiCommand>,
    /// The page with the networks is on the screen.
    pub watches_wifi: bool,
    pub next_scan: f64,
    pub blue: Blue,
    /// Whether there is somebody who does what the shell asks for with files.
    pub has_files: bool,
    /// What copies, moves or deletes.
    pub work: Option<Work>,
    /// The picture from a file that is shown in this frame.
    pub photo: Option<Arc<Photo>>,
    pub android: Guests,
    pub net: Net,
    /// The weather at the first place, for the home screen.
    pub sky: Option<Sky>,
    file_commands: Vec<(Asker, FileCommand)>,
    file_answers: Vec<(Asker, FileAnswer)>,
    asked: u64,
}

impl System {
    pub fn new() -> Self {
        Self {
            brightness: 0.6,
            dark: false,
            stay_on: false,
            frames: false,
            slow: false,
            touches: false,
            hertz: 120,
            blur: true,
            timeout: 60,
            zone: 0,
            long_hours: true,
            accent: 0,
            taste: Taste::new(),
            land: 0,
            light: None,
            pace: 1,
            vibrate: true,
            can_vibrate: false,
            can_light: false,
            can_measure: false,
            measurement: String::new(),
            rush: String::new(),
            torch: false,
            shortcuts: Shortcuts::default(),
            text_size: 1,
            bold: false,
            calm: false,
            private: [false; APPS.len()],
            silent: [false; APPS.len()],
            film: Film::default(),
            passcode: None,
            timer: Timer::Off,
            alarms: Alarms::default(),
            events: Events::default(),
            lights_up: false,
            stopwatch: Stopwatch::default(),
            wall: None,
            readings: Vec::new(),
            health: Health::default(),
            measured: 0,
            wants_readings: false,
            wants_health: false,
            charge: None,
            cell: Cell::default(),
            battery: Log::default(),
            saver: Saver::default(),
            watches_battery: false,
            requests: Vec::new(),
            visit: None,
            now: 0.0,
            wifi: Wifi::default(),
            told: Wifi::default(),
            trusted: 0.0,
            wifi_commands: Vec::new(),
            watches_wifi: false,
            next_scan: 0.0,
            blue: Blue::default(),
            has_files: false,
            work: None,
            photo: None,
            android: Guests::default(),
            net: Net::default(),
            sky: None,
            file_commands: Vec::new(),
            file_answers: Vec::new(),
            asked: 0,
        }
    }

    pub fn accent(&self) -> Color {
        let chosen = || rgb(ACCENTS[self.accent].1, 1.0);
        self.taste.hue.map_or_else(chosen, hued)
    }

    // The battery saver lowers what was chosen, as long as nobody chooses anew.

    /// How many pictures a second.
    /// How much larger text is than it was designed.
    pub fn text_scale(&self) -> f32 {
        TEXT_SIZES[self.text_size].1
    }

    /// Whether an app asks for the passcode. The settings do as soon as another one does, or anybody
    /// could switch it off there.
    pub fn is_private(&self, app: usize) -> bool {
        let chosen = self.private.get(app).is_some_and(|&on| on);
        let any = app == SETTINGS && self.private.contains(&true);
        self.passcode.is_some() && (chosen || any)
    }

    pub fn rate(&self) -> u32 {
        match self.saver.on && !self.saver.freed[0] {
            true => self.hertz.min(60),
            false => self.hertz,
        }
    }

    pub fn set_rate(&mut self, hertz: u32) {
        self.hertz = hertz;
        self.saver.freed[0] = self.saver.on;
    }

    /// Whether what is behind something goes out of focus.
    pub fn blurs(&self) -> bool {
        self.blur && (!self.saver.on || self.saver.freed[1])
    }

    pub fn set_blur(&mut self, on: bool) {
        self.blur = on;
        self.saver.freed[1] = self.saver.on;
    }

    /// After how many seconds without a touch the screen goes off.
    pub fn rests_after(&self) -> u64 {
        match self.saver.on && !self.saver.freed[2] {
            true => self.timeout.min(REST),
            false => self.timeout,
        }
    }

    pub fn set_timeout(&mut self, seconds: u64) {
        self.timeout = seconds;
        self.saver.freed[2] = self.saver.on;
    }

    /// How bright the screen is, as a part of what the slider says.
    pub fn dimmed(&self) -> f64 {
        if self.saver.on { DIM } else { 1.0 }
    }

    /// How many times longer than usual questions in the background can wait.
    pub fn patience(&self) -> f64 {
        if self.saver.on { 3.0 } else { 1.0 }
    }

    /// UTC, if the time is known.
    pub fn utc(&self) -> Option<i64> {
        self.wall.map(|wall| wall - self.zone * 60)
    }

    /// Asks for something to be done with files. The answer comes later, with this number.
    pub fn ask_files(&mut self, app: usize, command: FileCommand) -> u64 {
        self.asked += 1;
        let number = self.asked;
        self.file_commands.push((Asker { app, number }, command));
        number
    }

    /// The next answer for an app, and the number of its question.
    pub fn file_answer(&mut self, app: usize) -> Option<(u64, FileAnswer)> {
        let answers = &mut self.file_answers;
        let at = answers.iter().position(|(asker, _)| asker.app == app)?;
        let (asker, answer) = answers.remove(at);
        Some((asker.number, answer))
    }

    pub fn take_file_commands(&mut self) -> Vec<(Asker, FileCommand)> {
        std::mem::take(&mut self.file_commands)
    }

    /// True if there is something new.
    pub fn tell_files(&mut self, answers: Vec<(Asker, FileAnswer)>, work: Option<Work>) -> bool {
        let new = !answers.is_empty() || self.work != work || !self.has_files;
        self.has_files = true;
        for (asker, answer) in answers {
            match answer {
                FileAnswer::Opened(Ok(opened)) if asker.app == WALLPAPER => {
                    if let View::Picture { photo, .. } = opened.view {
                        self.taste.picture = Some(photo);
                    }
                }
                _ => self.file_answers.push((asker, answer)),
            }
        }
        self.work = work;
        new
    }

    /// How fast animations go.
    pub fn pace(&self) -> f64 {
        PACES[self.pace].1 * if self.slow { 0.2 } else { 1.0 }
    }

    /// The hour whose light the wallpaper shows, in steps of a few minutes.
    pub fn hour(&self) -> f32 {
        match (self.light, self.wall) {
            (Some(light), _) => LIGHTS[light].1,
            (None, Some(wall)) => (wall.rem_euclid(86_400) / 240) as f32 / 15.0,
            (None, None) => 19.0,
        }
    }

    /// Asks the radio for something, and shows it at once.
    pub fn ask_wifi(&mut self, command: WifiCommand) {
        match &command {
            WifiCommand::On(on) => {
                self.wifi.on = *on;
                self.wifi.link = Link::None;
                self.next_scan = 0.0;
            }
            WifiCommand::Join { name, .. } => self.wifi.link = Link::Joining(name.clone()),
            WifiCommand::Leave => self.wifi.link = Link::None,
            WifiCommand::Scan => {}
        }
        self.trusted = self.now + TRUST;
        self.wifi_commands.push(command);
    }

    pub fn join_wifi(&mut self, name: String, password: Option<String>) {
        self.ask_wifi(WifiCommand::Join { name, password });
    }

    /// Takes over what the radio says. True if somebody can see the difference.
    pub fn tell_wifi(&mut self, told: Wifi) -> bool {
        let mut new = told.clone();
        // The radio may not know yet what was just asked of it.
        if self.now < self.trusted && told.present {
            if told.on == self.told.on {
                new.on = self.wifi.on;
            }
            if told.link == self.told.link {
                new.link = self.wifi.link.clone();
            }
        }
        self.told = told;
        self.show_wifi(new)
    }

    fn show_wifi(&mut self, new: Wifi) -> bool {
        let old = std::mem::replace(&mut self.wifi, new);
        let new = &self.wifi;
        let looks = |wifi: &Wifi| wifi.networks.is_empty() && wifi.scanning;
        let state = |wifi: &Wifi| (wifi.present, wifi.on, wifi.timed);
        state(&old) != state(new)
            || old.link != new.link
            || self.watches_wifi && (old.networks != new.networks || looks(&old) != looks(new))
    }

    /// Goes back to what the radio said, if it never confirmed what was asked. True if that is seen.
    pub fn check_wifi(&mut self) -> bool {
        if self.trusted == 0.0 || self.now < self.trusted {
            return false;
        }
        self.trusted = 0.0;
        self.show_wifi(self.told.clone())
    }

    pub fn take_wifi_commands(&mut self) -> Vec<WifiCommand> {
        let wifi = &self.wifi;
        let free = wifi.present && wifi.on && !wifi.scanning;
        let free = free && !matches!(wifi.link, Link::Joining(_));
        if self.watches_wifi && free && self.now >= self.next_scan {
            self.next_scan = self.now + SCANS * self.patience();
            self.wifi_commands.push(WifiCommand::Scan);
        }
        std::mem::take(&mut self.wifi_commands)
    }

    /// Made up, for pictures.
    pub fn pose_wifi(&mut self) {
        let network = |name: &str, bars, security| Network {
            name: name.to_owned(),
            bars,
            security,
        };
        self.wifi = Wifi {
            present: true,
            on: true,
            scanning: false,
            networks: vec![
                network("Example Harbour", 4, Security::Personal),
                network("Example Café", 3, Security::Open),
                network("Example Lighthouse with a long name", 3, Security::Personal),
                network("Example Office", 2, Security::Unsupported),
                network("Example Island", 1, Security::Personal),
            ],
            link: Link::Joined {
                name: "Example Home".to_owned(),
                bars: 3,
                address: "192.0.2.17".to_owned(),
            },
            timed: true,
        };
        self.told = self.wifi.clone();
    }

    /// True if the timer just ended.
    pub fn check_timer(&mut self, now: f64) -> bool {
        match self.timer {
            Timer::Runs { until, .. } if now >= until => {
                self.timer = Timer::Rings { since: now };
                true
            }
            _ => false,
        }
    }

    /// What rings, and since when.
    pub fn bell(&self) -> Option<(Bell, f64)> {
        let alarm = || {
            let ring = self.alarms.rings.as_ref()?;
            Some((Bell::Alarm(ring.minute), ring.since))
        };
        match self.timer {
            Timer::Rings { since } => Some((Bell::Timer, since)),
            _ => alarm(),
        }
    }

    /// What is left of the timer in seconds, if it is on.
    pub fn timer_left(&self, now: f64) -> Option<f64> {
        match self.timer {
            Timer::Runs { until, .. } => Some((until - now).max(0.0)),
            Timer::Paused { left, .. } => Some(left),
            _ => None,
        }
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn stopwatch() {
        let mut watch = Stopwatch::default();
        watch.toggle(10.0);
        assert_eq!(watch.elapsed(77.5), 67.5);
        watch.toggle(20.0);
        watch.toggle(100.0);
        assert_eq!(watch.elapsed(101.0), 11.0);
    }

    #[test]
    fn a_timer_ends_once() {
        let mut system = System::new();
        system.timer = Timer::Runs {
            until: 60.0,
            whole: 60.0,
        };
        assert_eq!(system.timer_left(45.0), Some(15.0));
        assert!(!system.check_timer(59.9));
        assert!(system.check_timer(60.0));
        assert!(!system.check_timer(61.0));
        assert_eq!(system.timer, Timer::Rings { since: 60.0 });
    }
}
