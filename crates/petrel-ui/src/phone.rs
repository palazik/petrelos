// SPDX-License-Identifier: GPL-3.0-or-later
//! The phone's own files: brightness, temperatures, memory and the GPU's speed. A driver can take its
//! time to answer, so all of this runs on a thread of its own and never holds up a frame.

use std::fs;
use std::path::{Path, PathBuf};
use std::sync::mpsc::{Receiver, RecvTimeoutError, Sender, TryRecvError, channel};
use std::sync::{Arc, Mutex};
use std::thread;
use std::time::Duration;

use petrel_power::{Battery, Gauge, State};
use petrel_shell::{Cell, Charge, Health, Meter};

const GPU: &str = "/sys/class/kgsl/kgsl-3d0";
/// The slowest GPU speed while something moves. On a OnePlus 13 at 660 MHz, one frame in a hundred took
/// 7.7 of the 8.3 ms there are, and 2.3% came late. The driver's own governor stays at 222 MHz and
/// misses almost every second frame.
const SMOOTH: u64 = 800_000_000;
/// The same at 60 Hz with the battery saver: each picture has twice the time.
const CALM: u64 = 450_000_000;

/// How fast the GPU has to be at least.
#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum Speed {
    /// As slow as its driver likes.
    Rest,
    /// Something moves, and the battery shall last.
    Calm,
    /// Something moves.
    Smooth,
    /// The pictures are so heavy that some would come late: as fast as PID 1 allows.
    Full,
}

pub type Readings = Vec<(String, String)>;

enum Task {
    Brightness(f64),
    Speed(Speed),
    Read,
    Measure,
}

pub struct Phone {
    tasks: Sender<Task>,
    readings: Receiver<Readings>,
    health: Receiver<Health>,
    charge: Receiver<(Option<Charge>, Cell)>,
    lit: Sender<bool>,
}

/// How often the battery's gauge is asked while the screen is on, and while it is off.
const LIT: Duration = Duration::from_secs(10);
const DARK: Duration = Duration::from_secs(60);

impl Phone {
    pub fn new(screen: String) -> Self {
        let (tasks, todo) = channel();
        let (answers, readings) = channel();
        let (measured, health) = channel();
        let (levels, charge) = channel();
        let (lit, light) = channel();
        let battery = Arc::new(Mutex::new(Battery::default()));
        let shared = Arc::clone(&battery);
        thread::spawn(move || work(&todo, &answers, &measured, &screen, &shared));
        thread::spawn(move || watch(&levels, &battery, &light));
        Self {
            tasks,
            readings,
            health,
            charge,
            lit,
        }
    }

    // If the thread is gone, the interface goes on without it.

    pub fn set_brightness(&self, level: f64) {
        let _ = self.tasks.send(Task::Brightness(level));
    }

    pub fn set_speed(&self, speed: Speed) {
        let _ = self.tasks.send(Task::Speed(speed));
    }

    /// Whether the screen is on. When it comes on, the battery is asked at once.
    pub fn set_lit(&self, lit: bool) {
        let _ = self.lit.send(lit);
    }

    pub fn ask_readings(&self) {
        let _ = self.tasks.send(Task::Read);
    }

    pub fn ask_health(&self) {
        let _ = self.tasks.send(Task::Measure);
    }

    pub fn health(&self) -> Option<Health> {
        self.health.try_iter().last()
    }

    /// News from the battery's gauge. Without a level it does not answer any more.
    pub fn charge(&self) -> Option<(Option<Charge>, Cell)> {
        self.charge.try_iter().last()
    }

    pub fn readings(&self) -> Option<Readings> {
        self.readings.try_iter().last()
    }
}

/// Asks the battery's gauge now and then. It has a thread of its own, because the firmware behind it
/// can be slow. Without that firmware this only looks whether it has come.
fn watch(levels: &Sender<(Option<Charge>, Cell)>, shared: &Mutex<Battery>, lit: &Receiver<bool>) {
    let mut gauge = None;
    let (mut last, mut pause) = (None, LIT);
    loop {
        if gauge.is_none() {
            gauge = Gauge::open().unwrap_or_else(|error| {
                println!("battery: {error}");
                None
            });
        }
        let found = match gauge.as_mut().map(Gauge::battery) {
            Some(Ok(battery)) => battery,
            Some(Err(error)) => {
                println!("battery: {error}");
                gauge = None; // the firmware has gone, and may come back
                Battery::default()
            }
            None => Battery::default(),
        };
        if let Ok(mut shared) = shared.lock() {
            *shared = found;
        }
        let charge = found.percent.map(|percent| Charge {
            percent,
            charging: found.state == Some(State::Charging),
        });
        let cell = Cell {
            millivolts: found.millivolts,
            celsius: found.celsius,
        };
        if last != Some((charge, cell)) && levels.send((charge, cell)).is_err() {
            return;
        }
        last = Some((charge, cell));
        pause = match next_pause(pause, lit) {
            Some(pause) => pause,
            None => return,
        };
    }
}

/// Waits until the battery is to be asked again, and returns how long the next wait may be. `None`:
/// nobody is interested any more.
fn next_pause(mut pause: Duration, lit: &Receiver<bool>) -> Option<Duration> {
    loop {
        match lit.recv_timeout(pause) {
            Ok(true) => return Some(LIT),
            Ok(false) => pause = DARK,
            Err(RecvTimeoutError::Timeout) => return Some(pause),
            Err(RecvTimeoutError::Disconnected) => return None,
        }
    }
}

fn work(
    todo: &Receiver<Task>,
    answers: &Sender<Readings>,
    measured: &Sender<Health>,
    screen: &str,
    battery: &Mutex<Battery>,
) {
    let mut meter = Meter::default();
    meter.measure();
    let backlight = Backlight::find();
    let gpu = Path::new(GPU);
    while let Ok(first) = todo.recv() {
        // Only the newest of each kind counts.
        let (mut level, mut speed, mut read, mut health) = (None, None, false, false);
        let mut next = Ok(first);
        loop {
            match next {
                Ok(Task::Brightness(new)) => level = Some(new),
                Ok(Task::Speed(new)) => speed = Some(new),
                Ok(Task::Read) => read = true,
                Ok(Task::Measure) => health = true,
                Err(TryRecvError::Empty | TryRecvError::Disconnected) => break,
            }
            next = todo.try_recv();
        }
        if let Some(speed) = speed {
            set_speed(gpu, speed);
        }
        if let (Some(level), Some(backlight)) = (level, &backlight) {
            backlight.set(level);
        }
        if read && answers.send(measure(screen, battery)).is_err() {
            return;
        }
        if health && measured.send(check(&mut meter, gpu)).is_err() {
            return;
        }
    }
}

/// Sets the slowest step the governor may choose. The fastest one is limited by PID 1.
fn set_speed(gpu: &Path, speed: Speed) {
    let steps = text(gpu.join("gpu_available_frequencies")).unwrap_or_default();
    let count = |lowest: u64| {
        let fits = |step: &&str| step.parse().is_ok_and(|step: u64| step >= lowest);
        steps.split_whitespace().filter(fits).count()
    };
    let step = match speed {
        Speed::Rest => count(1).checked_sub(1),
        Speed::Calm => count(CALM).checked_sub(1),
        Speed::Smooth => count(SMOOTH).checked_sub(1),
        Speed::Full => text(gpu.join("max_pwrlevel")).and_then(|step| step.parse().ok()),
    };
    if let Some(step) = step {
        let _ = fs::write(gpu.join("min_pwrlevel"), step.to_string());
    }
}

pub struct Backlight {
    file: PathBuf,
    most: f64,
}

/// Steps look even when the light grows like this power of the slider.
const CURVE: f64 = 2.2;

impl Backlight {
    pub fn find() -> Option<Self> {
        let folder = fs::read_dir("/sys/class/backlight")
            .ok()?
            .flatten()
            .next()?;
        let most = text(folder.path().join("max_brightness"))?.parse().ok()?;
        let file = folder.path().join("brightness");
        Some(Self { file, most })
    }

    pub fn get(&self) -> Option<f64> {
        let now: f64 = text(&self.file)?.parse().ok()?;
        Some((now / self.most).clamp(0.0, 1.0).powf(1.0 / CURVE))
    }

    fn set(&self, level: f64) {
        let _ = fs::write(&self.file, steps(level, self.most).to_string());
    }
}

/// Never so dark that the slider cannot be found again.
fn steps(level: f64, most: f64) -> u32 {
    (level.clamp(0.0, 1.0).powf(CURVE) * most).max(most * 0.004) as u32
}

fn text(path: impl AsRef<Path>) -> Option<String> {
    Some(fs::read_to_string(path).ok()?.trim().to_owned())
}

/// The hottest of all processor cores, in thousandths of a degree.
fn processor_heat() -> Option<f64> {
    let zones = fs::read_dir("/sys/class/thermal").ok()?.flatten();
    zones
        .filter(|zone| text(zone.path().join("type")).is_some_and(|kind| kind.starts_with("cpu")))
        .filter_map(|zone| number(zone.path().join("temp")))
        .reduce(f64::max)
}

fn number(file: PathBuf) -> Option<f64> {
    text(file)?.parse().ok()
}

fn check(meter: &mut Meter, gpu: &Path) -> Health {
    let degrees = |heat: f64| (heat / 1000.0) as f32;
    let busy = text(gpu.join("gpu_busy_percentage"));
    let busy = busy.and_then(|text| text.split_whitespace().next()?.parse::<f32>().ok());
    Health {
        graphics: busy.map(|percent| percent / 100.0),
        graphics_speed: number(gpu.join("gpuclk")).map(|speed| (speed / 1e6) as f32),
        graphics_heat: number(gpu.join("temp")).map(degrees),
        processor_heat: processor_heat().map(degrees),
        ..meter.measure()
    }
}

fn measure(screen: &str, gauge: &Mutex<Battery>) -> Readings {
    let gpu = Path::new(GPU);
    let mut found = Readings::new();
    let mut add = |name: &str, value: Option<String>| {
        found.extend(value.map(|value| (name.to_owned(), value)));
    };
    let degrees = |value: f64| format!("{:.0} °C", value / 1000.0);
    add("Processor", processor_heat().map(degrees));
    add("Graphics", number(gpu.join("temp")).map(degrees));
    let speed = number(gpu.join("gpuclk")).filter(|speed| *speed > 0.0);
    add(
        "Graphics speed",
        speed.map(|speed| format!("{:.0} MHz", speed / 1e6)),
    );
    add("Graphics chip", text(gpu.join("gpu_model")));
    let memory = text("/proc/meminfo").unwrap_or_default();
    let line = |name: &str| -> Option<f64> {
        let line = memory.lines().find_map(|line| line.strip_prefix(name))?;
        line.split_whitespace().next()?.parse().ok()
    };
    let used = line("MemTotal:").zip(line("MemAvailable:"));
    add(
        "Memory used",
        used.map(|(all, free)| {
            let gigabytes = |kilobytes: f64| kilobytes / 1024.0 / 1024.0;
            format!("{:.1} of {:.1} GB", gigabytes(all - free), gigabytes(all))
        }),
    );
    let battery = petrel_power::battery().unwrap_or_default();
    let gauge = gauge.lock().map(|gauge| *gauge).unwrap_or_default();
    add(
        "Battery",
        gauge
            .percent
            .or(battery.percent)
            .map(|percent| format!("{percent}%")),
    );
    add(
        "Battery temperature",
        gauge.celsius.map(|heat| format!("{heat:.1} °C")),
    );
    let volts = gauge
        .millivolts
        .or(battery.millivolts)
        .map(|volts| f64::from(volts) / 1000.0);
    add(
        "Battery voltage",
        volts.map(|volts| format!("{volts:.2} V")),
    );
    let load = text("/proc/loadavg").and_then(|text| text.split(' ').next().map(str::to_owned));
    add("Processor load", load);
    add("Screen", Some(screen.to_owned()));
    let up = text("/proc/uptime").and_then(|text| text.split('.').next()?.parse::<u64>().ok());
    add("Running for", up.map(duration));
    add("Kernel", text("/proc/sys/kernel/osrelease").map(short));
    add("PetrelOS", Some(env!("CARGO_PKG_VERSION").to_owned()));
    found
}

fn short(version: String) -> String {
    let end = version.find(|c: char| !c.is_ascii_digit() && c != '.');
    format!("Linux {}", &version[..end.unwrap_or(version.len())])
}

fn duration(seconds: u64) -> String {
    match (seconds / 3600, seconds / 60 % 60) {
        (0, minutes) => format!("{minutes} min {} s", seconds % 60),
        (hours, minutes) => format!("{hours} h {minutes} min"),
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn texts() {
        assert_eq!(duration(75), "1 min 15 s");
        assert_eq!(duration(7300), "2 h 1 min");
        assert_eq!(short("6.18.70-palaziks".to_owned()), "Linux 6.18.70");
    }

    #[test]
    fn the_battery_is_asked_when_the_screen_comes_on() {
        let (tell, lit) = channel();
        tell.send(false).unwrap();
        tell.send(true).unwrap();
        assert_eq!(next_pause(LIT, &lit), Some(LIT));
        let soon = Duration::from_millis(1);
        assert_eq!(next_pause(soon, &lit), Some(soon));
        drop(tell);
        assert_eq!(next_pause(DARK, &lit), None);
    }

    #[test]
    fn brightness_stays_visible() {
        assert_eq!(steps(1.0, 4094.0), 4094);
        assert_eq!(steps(0.0, 4094.0), 16);
    }

    #[test]
    fn speeds() {
        let dir = std::env::temp_dir().join(format!("petrel-ui-gpu-{}", std::process::id()));
        fs::create_dir_all(&dir).unwrap();
        let steps = "1100000000 900000000 832000000 734000000 160000000 \n";
        fs::write(dir.join("gpu_available_frequencies"), steps).unwrap();
        set_speed(&dir, Speed::Smooth);
        assert_eq!(text(dir.join("min_pwrlevel")).unwrap(), "2");
        set_speed(&dir, Speed::Calm);
        assert_eq!(text(dir.join("min_pwrlevel")).unwrap(), "3");
        set_speed(&dir, Speed::Rest);
        assert_eq!(text(dir.join("min_pwrlevel")).unwrap(), "4");
        fs::write(dir.join("max_pwrlevel"), "1\n").unwrap();
        set_speed(&dir, Speed::Full);
        assert_eq!(text(dir.join("min_pwrlevel")).unwrap(), "1");
        fs::remove_dir_all(&dir).unwrap();
    }
}
