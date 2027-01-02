// SPDX-License-Identifier: GPL-3.0-or-later
//! The PetrelOS interface on the phone's screen, drawn by the GPU.
//!
//!   petrel-ui [seconds=N] [hertz=120] [driver=FILE] [clock=N] [zone=MINUTES] [sysmem] [wait]
//!             [virtual] [play] [measure]
//!
//! It runs until it is replaced by a new version of itself, or for `seconds`. `clock` sets the time,
//! in seconds since 1970, because the phone's own clock only counts from an unknown start. `zone` is
//! the local time's distance from UTC. `play` moves a finger by itself, to measure. `measure` does so
//! for half a minute, as the button in the settings does, and then hands over. `sysmem` turns off
//! tiled drawing in Turnip. `wait` lets the CPU wait for the GPU instead of the display. `virtual`
//! takes a virtual screen instead of the built-in one. It ends with the frame times it measured.

mod blue;
mod buttons;
mod feel;
mod files;
mod film;
mod frame;
mod hand;
mod kept;
mod mouse;
mod net;
mod phone;
mod radio;
mod shots;
mod times;

use std::error::Error;
use std::os::fd::AsFd;
use std::path::PathBuf;
use std::time::{Duration, Instant, SystemTime, UNIX_EPOCH};

use petrel_display::{Fences, Image, Screen, Which};
use petrel_gpu::{Format, Gpu, LINEAR, Options, SharedImage};
use petrel_input::{Desk, DeskEvent, Key, Keys, Report, Touch};
use petrel_shell::{Request, Shell};
use rustix::event::{PollFd, PollFlags, Timespec, poll};
use rustix::system::{RebootCommand, reboot};
use rustix::time::{ClockId, clock_settime};

use blue::Blue;
use buttons::{Buttons, Press};
use feel::{Found, Hardware};
use files::Files;
use film::Films;
use frame::Painter;
use hand::Hand;
use kept::Kept;
use mouse::Mouse;
use net::Net;
use phone::{Backlight, Phone, Speed};
use radio::Radio;
use shots::Shots;
use times::Times;

const PICTURES: usize = 3;
/// Clocks before this were never set.
const EARLIEST: i64 = 1_750_000_000;

struct Arguments {
    seconds: Option<u64>,
    hertz: u32,
    driver: Option<PathBuf>,
    clock: Option<i64>,
    zone: i64,
    which: Which,
    sysmem: bool,
    wait: bool,
    play: bool,
    measure: bool,
}

impl Arguments {
    fn parse(words: impl Iterator<Item = String>) -> Result<Self, Box<dyn Error>> {
        let mut found = Self {
            seconds: None,
            hertz: 120,
            driver: None,
            clock: None,
            zone: zone().unwrap_or(0),
            which: Which::BuiltIn,
            sysmem: false,
            wait: false,
            play: false,
            measure: false,
        };
        for word in words {
            match word.split_once('=') {
                Some(("seconds", value)) => found.seconds = Some(value.parse()?),
                Some(("hertz", value)) => found.hertz = value.parse()?,
                Some(("driver", value)) => found.driver = Some(value.into()),
                Some(("clock", value)) => found.clock = Some(value.parse()?),
                Some(("zone", value)) => found.zone = value.parse()?,
                _ => match word.as_str() {
                    "sysmem" => found.sysmem = true,
                    "wait" => found.wait = true,
                    "virtual" => found.which = Which::Virtual,
                    "play" => found.play = true,
                    "measure" => found.measure = true,
                    _ => return Err(format!("unknown argument: {word}").into()),
                },
            }
        }
        Ok(found)
    }
}

/// Why the screen went off.
enum End {
    /// It comes back at another refresh rate.
    Rate,
    Asleep,
    Finished,
    Restart,
    PowerOff,
}

struct Ui<'a> {
    // These three are dropped in this order, also after an error: the light goes off first, and the
    // painter waits for the GPU before the pictures go.
    hardware: Hardware,
    painter: Painter<'a>,
    pictures: Vec<SharedImage>,
    arguments: Arguments,
    gpu: &'a Gpu,
    shell: Shell,
    hand: Hand,
    touch: Option<Touch>,
    /// What the fingers did that the shell has not heard yet.
    reports: Vec<Report>,
    keys: Option<Keys>,
    phone: Phone,
    radio: Radio,
    blue: Blue,
    desk: Desk,
    mouse: Mouse,
    shots: Shots,
    films: Films,
    files: Files,
    net: Net,
    torch: bool,
    times: Times,
    began: Instant,
    kept: Kept,
    /// Something changed that is not on the screen yet.
    stale: bool,
    buttons: Buttons,
    /// A finger was there.
    used: bool,
    measuring: Option<Measuring>,
    /// Since when the picture sinks, because the screen shall go off.
    sinks: Option<Instant>,
    /// When the power key was pressed last.
    pressed: Option<Instant>,
    /// It was pressed twice, the second time in the dark.
    twice: bool,
}

/// While smoothness is measured, a fresh shell is on the screen and the user's own one waits here.
struct Measuring {
    shell: Shell,
    hand: Hand,
    times: Times,
    until: Instant,
    rush: bool,
}

/// Pictures that take the GPU longer than this part of the time there is are heavy: the display wants
/// them some time before it shows them.
const HEAVY: f64 = 0.6;

/// So many pictures after a new speed, their times tell about that speed.
const SETTLED: u32 = 6;

/// Two presses of the power key within this time belong together.
const TWICE: Duration = Duration::from_millis(500);

/// The screen goes off after this time, even if the picture is still sinking.
const SINK: Duration = Duration::from_millis(500);

/// How often in a minute the screen may fail before this program gives up.
const RETRIES: usize = 3;

/// Signs of life for PID 1, if it is PetrelOS's. It restarts the phone sooner without them.
fn tell_alive() {
    let _ = std::fs::write("/run/petrel/alive", "1");
}

/// The local time's distance from UTC, as the kernel's command line has it.
fn zone() -> Option<i64> {
    let text = std::fs::read_to_string("/proc/cmdline").ok()?;
    let zone = |word: &str| word.strip_prefix("petrel.zone=")?.parse().ok();
    text.split_whitespace().find_map(zone)
}

/// A key or a click does something, but not a mouse that somebody only bumped into.
fn wakes(event: &DeskEvent) -> bool {
    matches!(event, DeskEvent::Key(_) | DeskEvent::Button(true))
}

/// The keys at the side, once the one for power is there.
fn find_keys() -> Option<Keys> {
    Keys::open().ok().filter(|keys| keys.has(Key::Power))
}

fn main() -> Result<(), Box<dyn Error>> {
    // An Android app runs in this program too, in a process of its own.
    petrel_android::run_if_asked();
    let arguments = Arguments::parse(std::env::args().skip(1))?;
    if arguments.sysmem {
        // SAFETY: there is only this thread so far, and the driver reads it later.
        unsafe { std::env::set_var("TU_DEBUG", "sysmem") };
    }
    if let Some(seconds) = arguments.clock {
        let time = Timespec {
            tv_sec: seconds,
            tv_nsec: 0,
        };
        clock_settime(ClockId::Realtime, time)?;
    }
    let gpu = Gpu::open(Options {
        driver: arguments.driver.clone(),
        features13: petrel_render::features(),
        ..Options::default()
    })?;
    println!("drawing with {}", gpu.driver().0);

    let screen = Screen::open_for_images(arguments.which, arguments.hertz)?;
    let (width, height) = screen.size();
    let size = (u32::try_from(width)?, u32::try_from(height)?);
    let hertz = screen.refresh_rate();
    println!("screen: {width}x{height} at {hertz} Hz");
    // They are copied for screenshots and films.
    let usage = ash::vk::ImageUsageFlags::COLOR_ATTACHMENT | ash::vk::ImageUsageFlags::TRANSFER_SRC;
    let pictures = (0..PICTURES)
        .map(|_| gpu.shared_image(Format::Xrgb8888, size, usage, &[LINEAR]))
        .collect::<Result<Vec<_>, _>>()?;

    let mut shell = Shell::new();
    shell.wake();
    shell.set_measurement("");
    shell.set_can_film();
    shell.set_zone(arguments.zone);
    shell.set_refresh_rate(hertz);
    let now = SystemTime::now().duration_since(UNIX_EPOCH);
    let now = now.map_or(0, |time| time.as_secs() as i64);
    shell.set_time(0.0, (now > EARLIEST).then_some(now));
    let kept = Kept::restore("/run/petrel/kept".into(), &mut shell);
    if let Some(level) = Backlight::find().and_then(|light| light.get()) {
        shell.set_brightness(level);
    }
    let mut files = Files::new("/".into())?;
    let net = Net::new("/".into())?;
    files.set_net(net.for_apps());
    let mut ui = Ui {
        gpu: &gpu,
        pictures,
        painter: Painter::new(&gpu, size)?,
        shell,
        hand: Hand::new(arguments.play.then_some(hand::TOUR)),
        // The phone's touch driver starts only after the screen is on, so this is tried again.
        touch: Touch::open().ok(),
        reports: Vec::new(),
        keys: find_keys(),
        hardware: Hardware::new(),
        torch: false,
        phone: Phone::new(format!("{width} x {height}")),
        radio: Radio::new(),
        blue: Blue::default(),
        desk: Desk::default(),
        shots: Shots::new(),
        films: Films::new(),
        mouse: Mouse::default(),
        files,
        net,
        times: Times::new(hertz),
        began: Instant::now(),
        kept,
        stale: false,
        buttons: Buttons::default(),
        used: false,
        measuring: None,
        sinks: None,
        pressed: None,
        twice: false,
        arguments,
    };
    if ui.arguments.measure {
        ui.measure(false);
    }
    let mut screen = Some(screen);
    let mut failures: Vec<Instant> = Vec::new();
    let end = loop {
        let result = match screen.take() {
            Some(screen) => Ok(screen),
            None => Screen::open_for_images(ui.arguments.which, ui.shell.refresh_rate()),
        };
        let result = result.map_err(Into::into).and_then(|screen| {
            println!("screen on");
            ui.awake(screen)
        });
        // The screen is off now.
        ui.phone.set_speed(Speed::Rest);
        let sinks = ui.sinks.take().is_some();
        let end = match result {
            Ok(end) => end,
            // It was to go off anyway, and then the phone has to be locked.
            Err(error) if sinks => {
                println!("the screen failed on its way off: {error}");
                End::Asleep
            }
            // Starting this program again would lose everything that is open in it.
            Err(error) => {
                failures.retain(|at| at.elapsed() < Duration::from_secs(60));
                failures.push(Instant::now());
                if failures.len() > RETRIES {
                    return Err(error);
                }
                println!("the screen failed, trying again: {error}");
                std::thread::sleep(Duration::from_millis(200));
                continue;
            }
        };
        if !matches!(end, End::Rate) {
            ui.end_film();
        }
        match end {
            End::Asleep => {
                println!("screen off");
                println!("{}", ui.times.summary());
                ui.shell.lock();
                ui.shell.wake();
                ui.phone.set_lit(false);
                ui.own_shell().set_lit(false);
                let on = ui.asleep()?;
                ui.phone.set_lit(true);
                ui.own_shell().set_lit(true);
                if !on {
                    break End::Finished;
                }
            }
            End::Rate => {}
            end => break end,
        }
    };
    ui.stop_measuring();
    ui.kept.save(&ui.shell);
    println!("{}", ui.times.summary());
    if let Some(rest) = ui.times.rest() {
        println!("at rest for {:.1} s", rest.as_secs_f64());
    }
    // The light goes off, the painter waits for the GPU, and then the pictures can go.
    let Ui {
        hardware,
        painter,
        pictures,
        ..
    } = ui;
    drop(hardware);
    drop(painter);
    drop(pictures);
    match end {
        // Nothing is mounted from storage, so there is nothing to write first.
        End::Restart => reboot(RebootCommand::Restart)?,
        End::PowerOff => reboot(RebootCommand::PowerOff)?,
        _ => {}
    }
    Ok(())
}

impl Ui<'_> {
    /// Whether to stop: the time is up, or a new version took this program's place.
    fn over(&self) -> bool {
        let limit = self.arguments.seconds.map(Duration::from_secs);
        let replaced = std::fs::read_link("/proc/self/exe")
            .is_ok_and(|path| path.to_string_lossy().ends_with(" (deleted)"));
        replaced || limit.is_some_and(|limit| self.began.elapsed() >= limit)
    }

    /// Waits for the power key while the screen is off. False if the program shall end.
    fn asleep(&mut self) -> Result<bool, Box<dyn Error>> {
        // Opened anew when it wakes: if the kernel ever dropped the event of a finger that lifted, that
        // finger would stay down here and hold the whole interface.
        self.touch = None;
        loop {
            if self.over() {
                return Ok(false);
            }
            tell_alive();
            self.hear_battery();
            self.keep();
            self.desk.look();
            let second = Timespec {
                tv_sec: 1,
                tv_nsec: 0,
            };
            let Some(keys) = &self.keys else {
                return Ok(true); // nothing could switch it on again
            };
            let mut sources: Vec<_> = keys
                .fds()
                .chain(self.desk.fds())
                .map(|fd| PollFd::from_borrowed_fd(fd, PollFlags::IN))
                .collect();
            rustix::io::retry_on_intr(|| poll(&mut sources, Some(&second)))?;
            // It comes on when the key goes down, and that is all this press does.
            let pressed = !self.power().is_empty() | self.buttons.forget();
            if pressed {
                self.twice = self.pressed_twice(); // or it is the first of two
            }
            self.tell_time();
            let pressed = pressed | self.desk.events().iter().any(wakes);
            if pressed || self.shell.rings() || self.shell.lights_up() {
                self.fingers_changed(); // whatever happened in the dark
                self.reports.clear();
                self.hand.forget();
                self.mouse = Mouse::default();
                return Ok(true);
            }
        }
    }

    /// Takes in what the fingers did. A panel that is gone is looked for again.
    fn fingers_changed(&mut self) -> bool {
        let Some(panel) = &mut self.touch else {
            self.touch = Touch::open().ok();
            return false;
        };
        let new = panel.reports().unwrap_or_else(|_| {
            self.touch = None;
            // No finger is there any more.
            let (time, fingers) = (Instant::now(), Vec::new());
            vec![Report { time, fingers }]
        });
        if new.iter().any(|report| !report.fingers.is_empty()) {
            self.tell_used();
        }
        let changed = !new.is_empty();
        self.reports.extend(new);
        changed
    }

    /// Whether a finger is on the panel, or was since the shell heard of them last.
    fn touched(&self) -> bool {
        let mut reports = self.reports.iter();
        self.touch
            .as_ref()
            .is_some_and(|panel| panel.fingers().next().is_some())
            || reports.any(|report| !report.fingers.is_empty())
    }

    /// Somebody uses the interface: PID 1 need not restart the phone by itself.
    fn tell_used(&mut self) {
        if !std::mem::replace(&mut self.used, true) {
            let _ = std::fs::write("/run/petrel/used", "1");
        }
    }

    /// The power key was pressed. True if that was the second time in a row, and if that does something.
    fn pressed_twice(&mut self) -> bool {
        let now = Instant::now();
        let last = self.pressed.take();
        let twice = last.is_some_and(|last| now - last < TWICE) && self.shell.has_double_press();
        if !twice {
            self.pressed = Some(now);
        }
        twice
    }

    /// What the power key did since the last call, in order.
    fn power(&mut self) -> Vec<Press> {
        let Some(keys) = &mut self.keys else {
            return Vec::new();
        };
        let events = keys.events().unwrap_or_else(|_| {
            self.keys = None;
            Vec::new()
        });
        // While something rings, any key only stops that.
        let (shell, stale) = (&mut self.shell, &mut self.stale);
        self.buttons.take(events, Instant::now(), || {
            let stopped = shell.stop_ringing();
            *stale |= stopped;
            stopped
        })
    }

    /// Saves one of the pictures as a file.
    fn take_shot(&mut self, picture: usize) -> Result<(), Box<dyn Error>> {
        self.painter.finish()?;
        let picture = &self.pictures[picture];
        let size = picture.size();
        match self.gpu.read(picture) {
            Ok(pixels) => {
                let name = self.shell.begin_shot();
                self.shots.take(pixels, (size.width, size.height), name);
            }
            Err(error) => println!("no screenshot: {error}"),
        }
        Ok(())
    }

    fn measure(&mut self, rush: bool) {
        let round = if rush { hand::RUSH } else { hand::TOUR };
        let hertz = self.shell.refresh_rate();
        let mut fresh = Shell::new();
        fresh.set_refresh_rate(hertz);
        fresh.set_zone(self.shell.zone());
        self.measuring = Some(Measuring {
            shell: std::mem::replace(&mut self.shell, fresh),
            hand: std::mem::replace(&mut self.hand, Hand::new(Some(round))),
            times: std::mem::replace(&mut self.times, Times::new(hertz)),
            until: Instant::now()
                + Duration::from_secs_f64((30.0 / round.time).floor() * round.time),
            rush,
        });
    }

    /// Puts everything back as it was.
    fn stop_measuring(&mut self) {
        let Some(before) = self.measuring.take() else {
            return;
        };
        println!("measured: {}", self.times.summary());
        let done = Instant::now() >= before.until;
        self.shell = before.shell;
        let result = if done {
            self.times.result()
        } else {
            "Stopped".to_owned()
        };
        if before.rush {
            self.shell.set_rush(&result);
        } else {
            self.shell.set_measurement(&result);
        }
        self.hand = before.hand;
        self.hand.forget();
        self.times = before.times;
        self.stale = true;
    }

    fn keep(&mut self) {
        let shell = match &self.measuring {
            Some(measuring) => &measuring.shell,
            None => &self.shell,
        };
        self.kept.look(shell);
    }

    /// Films go on while smoothness is measured, but not while the screen is off.
    fn end_film(&mut self) {
        let shell = match &mut self.measuring {
            Some(measuring) => &mut measuring.shell,
            None => &mut self.shell,
        };
        self.films.end(shell);
    }

    /// The user's own shell, which waits elsewhere while smoothness is measured.
    fn own_shell(&mut self) -> &mut Shell {
        match &mut self.measuring {
            Some(measuring) => &mut measuring.shell,
            None => &mut self.shell,
        }
    }

    fn hear_battery(&mut self) -> bool {
        let Some((charge, cell)) = self.phone.charge() else {
            return false;
        };
        let shell = self.own_shell();
        shell.set_charge(charge) | shell.set_cell(cell)
    }

    /// How fast the GPU has to be while something moves.
    fn moving(&self) -> Speed {
        match self.shell.saves() && self.shell.refresh_rate() <= 60 {
            true => Speed::Calm,
            false => Speed::Smooth,
        }
    }

    fn tell_time(&mut self) -> bool {
        let now = SystemTime::now()
            .duration_since(UNIX_EPOCH)
            .map_or(0, |time| time.as_secs() as i64);
        let wall = (now > EARLIEST).then_some(now);
        let time = self.began.elapsed().as_secs_f64();
        if let Some(measuring) = &mut self.measuring {
            measuring.shell.set_time(time, wall); // a timer goes on in there
        }
        self.shell.set_time(time, wall)
    }

    /// Draws and answers until the screen shall go off.
    fn awake(&mut self, mut screen: Screen) -> Result<End, Box<dyn Error>> {
        for picture in &self.pictures {
            screen.import(&Image {
                memory: picture.as_fd(),
                fourcc: picture.format().fourcc(),
                modifier: picture.modifier(),
                stride: picture.stride(),
                offset: picture.offset(),
            })?;
        }
        let fences = !self.arguments.wait
            && screen.fences() != Fences::None
            && self.gpu.exports_sync_files();
        let mut free: Vec<usize> = (0..PICTURES).rev().collect();
        // What was asked for: a screen may only come close to it.
        let rate = self.shell.refresh_rate();
        let period = 1.0 / f64::from(screen.refresh_rate());
        self.times.set_rate(screen.refresh_rate());
        // A picture is queued for the next refresh, something has to be drawn, and the time since
        // the last picture.
        let (mut queued, mut stale, mut dt) = (false, true, period);
        let (mut started, mut speed, mut settled) = (false, self.moving(), 0);
        let mut last_turn: Option<Duration> = None;
        let mut touched = Instant::now();
        let mut second = Instant::now();
        let (mut asked, mut measured): (Option<Instant>, Option<Instant>) = (None, None);
        let mut brightness = self.shell.brightness();
        self.sinks = None;
        // The picture that was drawn last.
        let mut newest: Option<usize> = None;
        // It sinks because nobody touched it, not because of the key.
        let mut tired = false;
        self.phone.set_speed(speed);
        loop {
            let now = Instant::now();
            // Once a second: what needs no hurry.
            if now >= second {
                second = now + Duration::from_secs(1);
                tell_alive();
                self.keep();
                self.desk.look();
                if self.over() {
                    return Ok(End::Finished);
                }
                if self.keys.is_none() {
                    self.keys = find_keys();
                }
                let found: Vec<_> = self.hardware.found().collect();
                for found in found {
                    match found {
                        Found::Motor => self.own_shell().set_can_vibrate(),
                        Found::Light => self.own_shell().set_can_light(),
                        Found::Lit(on) => {
                            self.torch = on;
                            stale |= self.own_shell().set_torch(on);
                        }
                    }
                }
                let limit = self.shell.timeout().map(Duration::from_secs);
                if !self.arguments.play && limit.is_some_and(|limit| touched.elapsed() > limit) {
                    tired |= self.sinks.is_none();
                    self.sinks.get_or_insert(now);
                }
                if let Some(text) = self.times.second() {
                    stale |= self.shell.set_frames(&text);
                }
            }
            let pause = Duration::from_secs_f64(self.shell.patience());
            if self.shell.wants_readings() && asked.is_none_or(|at| at.elapsed() > pause) {
                asked = Some(now);
                self.phone.ask_readings();
            }
            if let Some(readings) = self.phone.readings() {
                stale |= self.shell.set_readings(readings);
            }
            if self.shell.wants_health() && measured.is_none_or(|at| at.elapsed() > pause) {
                measured = Some(now);
                self.phone.ask_health();
            }
            if let Some(health) = self.phone.health() {
                stale |= self.shell.set_health(health);
            }
            stale |= self.hear_battery();
            let own = match &mut self.measuring {
                Some(measuring) => &mut measuring.shell,
                None => &mut self.shell,
            };
            stale |= self.radio.exchange(own);
            stale |= self.net.exchange(own);
            stale |= self.blue.exchange(own);
            let size = self.pictures[0].size();
            let size = (size.width, size.height);
            let timeline = self.painter.timeline();
            stale |= self.films.exchange(own, self.gpu, timeline, size);
            // A shell that is only measured gets no files: its fingers are not real ones.
            stale |= self.files.exchange(&mut self.shell);
            if self.shell.lights_up() {
                touched = now;
            }
            if self.shell.rings() {
                touched = now; // it stays on until somebody stops it
            }
            if std::mem::take(&mut self.twice) {
                self.shell.press_twice();
                stale = true;
            }
            let mut presses = self.power();
            let mut events = self.desk.events();
            let measured_now = self.measuring.is_some();
            if let Some(measuring) = &self.measuring {
                if !std::mem::take(&mut presses).is_empty()
                    || self.touched()
                    || events.iter().any(wakes)
                    || now >= measuring.until
                    || measuring.shell.rings()
                {
                    self.stop_measuring();
                }
                touched = now;
            }
            for press in presses {
                match press {
                    Press::Short if self.pressed_twice() => {
                        if self.sinks.take().is_some() {
                            self.shell.rise();
                        }
                        self.shell.press_twice();
                        touched = now;
                        stale = true;
                    }
                    // A second press while it sinks brings it back.
                    Press::Short if self.sinks.take().is_some() => {
                        self.shell.rise();
                        touched = now;
                        stale = true;
                    }
                    Press::Short => (self.sinks, tired) = (Some(now), false),
                    Press::Long => {
                        self.shell.show_power_menu();
                        touched = now;
                        stale = true;
                    }
                    Press::Both => {
                        touched = now;
                        if let Some(newest) = newest {
                            self.take_shot(newest)?;
                            stale = true;
                        }
                    }
                }
            }
            stale |= self.shots.exchange(&mut self.shell);
            if let Some(since) = self.sinks {
                if self.shell.is_dark() || since.elapsed() > SINK {
                    return Ok(End::Asleep);
                }
                self.shell.fall_asleep();
                stale = true;
            }
            stale |= std::mem::take(&mut self.stale);
            let worked = !events.is_empty();
            if worked {
                let time = self.began.elapsed().as_secs_f64();
                for event in events.drain(..).filter(|_| !measured_now) {
                    self.mouse.take(event, &mut self.shell, time);
                }
                self.tell_used();
                stale = true;
            }
            if self.fingers_changed() | worked {
                touched = now;
                if std::mem::take(&mut tired) && self.sinks.take().is_some() {
                    self.shell.rise();
                    stale = true;
                }
                if speed == Speed::Rest {
                    (speed, settled) = (self.moving(), 0);
                    self.phone.set_speed(speed);
                }
            }

            if !queued && let Some(&next) = free.last() {
                stale |= self.films.owes();
                let time = self.began.elapsed().as_secs_f64();
                stale |= self.tell_time();
                let finger = self.touched();
                // While it is measured they wait for the user's own shell.
                let reports = match self.measuring {
                    None => std::mem::take(&mut self.reports),
                    Some(_) => Vec::new(),
                };
                let began = self.began;
                stale |= self.hand.guide(&mut self.shell, reports, began, time);
                if self.measuring.is_none() {
                    stale |= self.mouse.guide(&mut self.shell, finger, time);
                }
                for request in self.shell.requests() {
                    match request {
                        _ if self.measuring.is_some() => {}
                        Request::Measure | Request::Rush => {
                            self.measure(request == Request::Rush);
                            stale = true;
                            break;
                        }
                        Request::ScreenOff => self.sinks = Some(now),
                        Request::Restart => return Ok(End::Restart),
                        Request::PowerOff => return Ok(End::PowerOff),
                        Request::Lock => self.shell.lock(),
                    }
                }
                // What the fresh shell does is not for the phone.
                let measuring = self.measuring.is_some();
                if !measuring && brightness != self.shell.brightness() {
                    brightness = self.shell.brightness();
                    self.phone.set_brightness(brightness);
                }
                if !stale && started && self.shell.refresh_rate() != rate {
                    return Ok(End::Rate);
                }
                if stale {
                    free.pop();
                    // It stays so until nothing moves: going back and forth would show.
                    let heavy = |time: f32| f64::from(time) > HEAVY * period * 1000.0;
                    let heavy = settled >= SETTLED && self.painter.gpu_time().is_some_and(heavy);
                    let wanted = if speed == Speed::Full || heavy {
                        Speed::Full
                    } else {
                        self.moving()
                    };
                    settled += 1;
                    if speed != wanted {
                        (speed, settled) = (wanted, 0);
                        self.phone.set_speed(speed);
                    }
                    let start = Instant::now();
                    let (fence, more) = self.painter.draw(
                        &self.pictures[next],
                        &mut self.shell,
                        dt,
                        fences,
                        &mut self.films,
                    )?;
                    stale = more;
                    for feel in self.shell.feels() {
                        self.hardware.feel(feel);
                    }
                    if !measuring && self.torch != self.shell.torch() {
                        self.torch = self.shell.torch();
                        self.hardware.light(self.torch);
                    }
                    let mut waited = Duration::ZERO;
                    if !fences {
                        let start = Instant::now();
                        self.painter.finish()?;
                        waited = start.elapsed();
                    }
                    let fence = fence.as_ref().map(|fence| fence.as_fd());
                    if started {
                        screen.show_image(next, fence)?;
                    } else {
                        screen.start_image(next, fence)?;
                        started = true;
                        // Switching on brings back the driver's own brightness.
                        self.phone.set_brightness(brightness);
                    }
                    queued = true;
                    newest = Some(next);
                    let cpu = start.elapsed().saturating_sub(waited);
                    self.times.drawn(cpu, self.painter.gpu_time());
                } else {
                    // At rest. The next picture starts a new movement.
                    last_turn = None;
                    dt = period;
                    if speed != Speed::Rest && touched.elapsed() > Duration::from_millis(500) {
                        speed = Speed::Rest;
                        self.phone.set_speed(speed);
                    }
                }
            }

            let most = if queued {
                Duration::from_secs(2)
            } else if self.buttons.is_held() {
                Duration::from_millis(20)
            } else if self.arguments.play
                || self.measuring.is_some()
                || self.mouse.scrolls()
                || self.films.is_waiting()
            {
                Duration::from_millis(4)
            } else if self.touch.is_none() || speed != Speed::Rest {
                Duration::from_millis(100)
            } else {
                // Until the clock's next second.
                let past = SystemTime::now().duration_since(UNIX_EPOCH);
                let past = past.map_or(0, |time| time.subsec_millis());
                Duration::from_millis(u64::from(1001 - past))
            };
            let time = Timespec {
                tv_sec: most.as_secs() as i64,
                tv_nsec: most.subsec_nanos().into(),
            };
            let mut sources = Vec::with_capacity(8);
            // The screen only answers to a queued picture, and a finger can wait until it is shown.
            if queued {
                sources.push(PollFd::new(&screen, PollFlags::IN));
            } else {
                if let Some(touch) = &self.touch {
                    sources.push(PollFd::new(touch, PollFlags::IN));
                }
                sources.push(PollFd::new(&self.radio, PollFlags::IN));
                sources.push(PollFd::new(&self.files, PollFlags::IN));
                sources.push(PollFd::new(&self.net, PollFlags::IN));
                let extra = self.blue.fd().into_iter().chain(self.desk.fds());
                sources.extend(extra.map(|fd| PollFd::from_borrowed_fd(fd, PollFlags::IN)));
                let keys = self.keys.iter().flat_map(Keys::fds);
                sources.extend(keys.map(|fd| PollFd::from_borrowed_fd(fd, PollFlags::IN)));
            }
            let ready = rustix::io::retry_on_intr(|| poll(&mut sources, Some(&time)))?;
            if queued {
                if ready == 0 {
                    return Err("no answer from the display for 2 s".into());
                }
                if let Some(turn) = screen.turned()? {
                    queued = false;
                    free.extend(turn.free);
                    if let Some(last) = last_turn {
                        let passed = (turn.at.saturating_sub(last)).as_secs_f64();
                        self.times.shown(passed);
                        // Movement goes by whole refreshes, so that a late wake-up does not show.
                        dt = (passed / period).round().clamp(1.0, 6.0) * period;
                    }
                    last_turn = Some(turn.at);
                }
            }
        }
    }
}
