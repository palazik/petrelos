// SPDX-License-Identifier: GPL-3.0-or-later
//! The clock: here and in other cities, a stopwatch with laps, and a timer that is set by turning it.

use std::f32::consts::TAU;

use petrel_render::{Align, Look, Rect, mix};

use super::wheel::Wheel;
use crate::alarm::{self, Alarm};
use crate::apps::App;
use crate::flow::Flow;
use crate::system::Timer;
use crate::time::{Summer, local};
use crate::ui::{Feel, Id, Kind, Style, Ui, id, nth};
use crate::wifi::fit;
use crate::{BOLD, HEIGHT, MARGIN, MEDIUM, Phase, REGULAR, WIDTH, faded, icons, lerp, time};

const CITIES: [(&str, i64, Summer); 8] = [
    ("Los Angeles", -480, Summer::America),
    ("New York", -300, Summer::America),
    ("São Paulo", -180, Summer::Never),
    ("London", 0, Summer::Europe),
    ("Berlin", 60, Summer::Europe),
    ("Dubai", 240, Summer::Never),
    ("Delhi", 330, Summer::Never),
    ("Tokyo", 540, Summer::Never),
];
/// One round of the dial, in seconds.
const ROUND: f64 = 3600.0;
const DIAL: Id = id("dial");

pub(crate) struct Clock {
    tab: usize,
    /// What the timer is set to, in seconds.
    set: f64,
    /// The finger's angle on the dial, in rounds.
    angle: f32,
    /// How far a finger pushes the parts aside, in widths of the screen.
    pull: f32,
    /// The alarm that is being changed, with its hour and its minute.
    edit: Option<(u32, Wheel, Wheel)>,
    /// The one that was changed before, while it closes.
    closing: Option<(u32, Wheel, Wheel)>,
    alarms: Flow<Alarm>,
    /// It has just been made and has to be seen.
    new: bool,
}

/// "4:07", and with hours after the first one.
pub(crate) fn left(seconds: f64) -> String {
    let all = seconds.ceil() as u64;
    let (hours, minutes, seconds) = (all / 3600, all / 60 % 60, all % 60);
    if hours > 0 {
        format!("{hours}:{minutes:02}:{seconds:02}")
    } else {
        format!("{minutes}:{seconds:02}")
    }
}

/// "04:07.35", and with hours after the first one.
fn stopped(seconds: f64) -> String {
    let all = (seconds * 100.0) as u64;
    let (minutes, rest) = (all / 6000, all % 6000);
    let (second, part) = (rest / 100, rest % 100);
    if minutes < 60 {
        format!("{minutes:02}:{second:02}.{part:02}")
    } else {
        let (hours, minutes) = (minutes / 60, minutes % 60);
        format!("{hours}:{minutes:02}:{second:02}.{}", part / 10)
    }
}

/// A place on a circle. 0 is above, and 1 is there again, after one round.
fn around((x, y): (f32, f32), radius: f32, turn: f32) -> (f32, f32) {
    let (sin, cos) = (turn * TAU).sin_cos();
    (x + sin * radius, y - cos * radius)
}

/// How tall an alarm is, and how much more while it is changed.
const LOW: f32 = 84.0;
const MORE: f32 = 270.0;
/// Stands for the key of whichever alarm is the first one.
const FIRST: u32 = u32::MAX;

/// How far an alarm is open, from 0 to 1.
fn opened(ui: &mut Ui, key: u32, edited: Option<u32>) -> f32 {
    let open = f32::from(u8::from(edited == Some(key)));
    let key = nth(id("alarm"), key as usize * 20);
    ui.to(nth(key, 1), open, 0.4, 0.95).max(0.0)
}

impl Clock {
    pub fn new() -> Self {
        Self {
            tab: 0,
            set: 300.0,
            angle: 0.0,
            pull: 0.0,
            edit: None,
            closing: None,
            alarms: Flow::default(),
            new: false,
        }
    }

    fn world(&mut self, ui: &mut Ui) {
        ui.each_second();
        let area = Rect::new(0.0, 48.0, WIDTH, HEIGHT - 48.0 - 122.0);
        ui.scroll(id("world"), area, |ui, _| {
            let t = ui.theme;
            let Some(utc) = ui.system.utc() else {
                ui.p.text(
                    28.0,
                    80.0,
                    "The time is not set",
                    22.0,
                    MEDIUM,
                    t.soft,
                    Align::Left,
                );
                return 100.0;
            };
            let (wall, long) = (ui.system.wall.unwrap_or(utc), ui.system.long_hours);
            face(ui, wall);
            let day = format!("{} {}", time::weekday(wall), time::day(wall));
            ui.p.text(
                WIDTH / 2.0,
                356.0,
                &day,
                18.0,
                MEDIUM,
                t.soft,
                Align::Center,
            );
            ui.y = 384.0;
            ui.card(CITIES.len());
            for (name, zone, summer) in CITIES {
                let there = local(utc, zone, summer);
                let r = ui.next_row(60.0);
                let y = r.center().1;
                ui.p.text(r.x + 18.0, y - 2.0, name, 17.0, MEDIUM, t.ink, Align::Left);
                let apart = (there - wall) / 60;
                let sign = if apart < 0 { '−' } else { '+' };
                let apart = apart.abs();
                let hours = match (apart / 60, apart % 60) {
                    (0, 0) => "Same time".to_owned(),
                    (hours, 0) => format!("{sign}{hours} h"),
                    (hours, minutes) => format!("{sign}{hours}:{minutes:02} h"),
                };
                let day = match there.div_euclid(86_400) - wall.div_euclid(86_400) {
                    0 => "",
                    1.. => ", tomorrow",
                    _ => ", yesterday",
                };
                let detail = format!("{hours}{day}");
                ui.p.text(
                    r.x + 18.0,
                    y + 17.0,
                    &detail,
                    13.5,
                    REGULAR,
                    t.soft,
                    Align::Left,
                );
                let half = if long { "" } else { time::half(there) };
                let text = format!("{}{}", time::minute(there, long), half.replace(',', ""));
                ui.p.text(
                    r.x + r.w - 18.0,
                    y + 8.0,
                    &text,
                    24.0,
                    BOLD,
                    t.ink,
                    Align::Right,
                );
            }
            ui.y + 20.0
        });
    }

    fn alarms(&mut self, ui: &mut Ui) {
        ui.each_second();
        let area = Rect::new(0.0, 48.0, WIDTH, 632.0 - 48.0 - 10.0);
        ui.scroll(id("alarms"), area, |ui, _| {
            let mut gone = None;
            let mut flow = std::mem::take(&mut self.alarms);
            let list = ui.system.alarms.list.clone();
            let none = list.is_empty();
            let list_first = list.first().map(|alarm| alarm.key);
            flow.set(ui, list.into_iter().map(|alarm| (alarm.key.into(), alarm)));
            if let (Some(edit), Some(first)) = (&mut self.edit, list_first)
                && edit.0 == FIRST
            {
                edit.0 = first;
            }
            let edited = self.edit.as_ref().map(|edit| edit.0);
            let all = flow.arrange(ui, 14.0, |ui, alarm| {
                LOW + MORE * opened(ui, alarm.key, edited) + 10.0
            });
            // The new one is the last one, and the list goes along while it grows.
            self.new &= flow.moves && ui.scroll_along(id("alarms"), 14.0 + all);
            flow.draw(ui, |ui, alarm, at, r| {
                if self.alarm(ui, alarm, at, r) {
                    gone = at;
                }
            });
            self.alarms = flow;
            if let Some(i) = gone {
                ui.system.alarms.list.remove(i);
                self.closing = self.edit.take();
            }
            let empty = ui.to(id("no alarms"), f32::from(u8::from(none)), 0.36, 1.0);
            ui.group((0.0, (1.0 - empty) * 12.0), 1.0, (0.0, 0.0), empty, |ui| {
                let soft = ui.theme.soft;
                ui.p.icon(WIDTH / 2.0, 190.0, icons::BELL, 62.0, faded(soft, 0.6));
                let text = "No alarms";
                ui.p.text(WIDTH / 2.0, 258.0, text, 20.0, MEDIUM, soft, Align::Center);
            });
            ui.y = (14.0 + all).max(300.0 * empty);
            let how = if ui.system.can_vibrate {
                "An alarm lights up the screen and vibrates. There is no sound yet, and the phone has to stay on."
            } else {
                "An alarm only lights up the screen. There is no sound yet, and the phone has to stay on."
            };
            ui.note(how);
            ui.y + 8.0
        });
        let (left, _) = halves(632.0);
        let wide = Rect::new(left.x, left.y, WIDTH - MARGIN * 2.0, left.h);
        let full = ui.system.alarms.list.len() >= alarm::MOST;
        if !full && ui.button(id("new alarm"), wide, "New alarm", Style::Accent) {
            // The next full hour, which is never far from what is wanted.
            let now = ui.system.wall.unwrap_or(0).rem_euclid(86_400) / 3600;
            let hour = (now as u32 + 1) % 24;
            let alarm = Alarm::new(hour * 60);
            self.edit = Some((alarm.key, Wheel::new(hour as usize), Wheel::new(0)));
            self.new = true;
            ui.system.alarms.list.push(alarm);
        }
    }

    /// An alarm on a card of its own, which opens to change it. True if it shall go.
    fn alarm(&mut self, ui: &mut Ui, alarm: &Alarm, at: Option<usize>, r: Rect) -> bool {
        let t = ui.theme;
        let key = nth(id("alarm"), alarm.key as usize * 20);
        let edit = self.edit.as_ref().map(|edit| edit.0);
        let edited = edit == Some(alarm.key);
        let open = opened(ui, alarm.key, edit);
        let (top, tall) = (r.y, LOW + MORE * open);
        ui.y = top;
        ui.card_of(tall);
        let r = ui.next_row(LOW);
        let row = Rect::new(r.x, r.y, r.w - 84.0, r.h);
        ui.row_light(nth(key, 2), r);
        if ui.tap(nth(key, 2), row) {
            self.closing = self.edit.take();
            self.edit = (!edited).then(|| {
                let (hour, minute) = (alarm.minute / 60, alarm.minute % 60);
                let wheels = (Wheel::new(hour as usize), Wheel::new(minute as usize));
                (alarm.key, wheels.0, wheels.1)
            });
        }
        let lit = ui.to(nth(key, 3), f32::from(u8::from(alarm.on)), 0.24, 1.0);
        let (time, long) = (i64::from(alarm.minute) * 60, ui.system.long_hours);
        let text = time::minute(time, long);
        let ink = faded(t.ink, lerp(0.42, 1.0, lit));
        let (x, y) = (r.x + 18.0, r.y + 43.0);
        ui.p.text(x, y, &text, 34.0, BOLD, ink, Align::Left);
        if !long {
            let x = x + ui.p.width(&text, 34.0, BOLD) + 8.0;
            let half = &time::half(time)[2..];
            ui.p.text(x, y, half, 16.0, MEDIUM, ink, Align::Left);
        }
        let wall = ui.system.wall;
        let next = wall.and_then(|wall| Some((wall, alarm.next(wall)?)));
        let detail = match next {
            Some((wall, next)) => format!("{}, {}", alarm.when(), alarm::until(wall, next)),
            None => alarm.when(),
        };
        let detail = fit(ui.p, &detail, 14.0, REGULAR, r.w - 110.0);
        ui.p.text(x, r.y + 66.0, &detail, 14.0, REGULAR, t.soft, Align::Left);
        let (x, y) = (r.x + r.w - 46.0, r.center().1);
        let knob = nth(key, 4);
        if ui.tap(knob, Rect::new(x - 38.0, r.y, 84.0, r.h))
            && let Some(at) = at
        {
            ui.system.alarms.list[at].switch(!alarm.on);
            ui.feel(Feel::Click);
        }
        ui.knob(knob, (x, y), alarm.on);

        let mut gone = false;
        if open > 0.005 {
            let deaf = ui.deaf;
            ui.deaf |= !edited;
            ui.clipped(Rect::new(r.x, top, r.w, tall), |ui| {
                let r = Rect::new(r.x, top + LOW, r.w, MORE);
                gone = self.change(ui, (alarm, at), key, r);
            });
            ui.deaf = deaf;
        }
        gone
    }

    fn change(
        &mut self,
        ui: &mut Ui,
        (shown, at): (&Alarm, Option<usize>),
        key: Id,
        r: Rect,
    ) -> bool {
        let t = ui.theme;
        let middle = r.x + r.w / 2.0;
        let strip = Rect::new(r.x + 14.0, r.y + 51.0, r.w - 28.0, 46.0);
        ui.p.shape(strip, Look::paint(faded(t.ink, 0.06), 16.0));
        ui.p.text(middle, r.y + 85.0, ":", 32.0, BOLD, t.ink, Align::Center);
        let mut wheels = self.edit.iter_mut().chain(&mut self.closing);
        if let Some((_, hour, minute)) = wheels.find(|edit| edit.0 == shown.key) {
            let wide = r.w / 2.0 - 30.0;
            let left = Rect::new(middle - 14.0 - wide, r.y, wide, 148.0);
            let right = Rect::new(middle + 14.0, r.y, wide, 148.0);
            let hour = hour.show(ui, nth(key, 5), left, 24);
            let minute = minute.show(ui, nth(key, 6), right, 60);
            let new = (hour * 60 + minute) as u32;
            if let Some(at) = at
                && ui.system.alarms.list[at].minute != new
            {
                let alarm = &mut ui.system.alarms.list[at];
                alarm.minute = new;
                alarm.switch(true);
            }
        }
        let step = (r.w - 28.0) / 7.0;
        for (day, letter) in ["M", "T", "W", "T", "F", "S", "S"].into_iter().enumerate() {
            let (x, y) = (r.x + 14.0 + (day as f32 + 0.5) * step, r.y + 182.0);
            let key = nth(key, 7 + day);
            let on = shown.days[day];
            if ui.tap(key, Rect::new(x - step / 2.0, y - 26.0, step, 52.0))
                && let Some(at) = at
            {
                ui.system.alarms.list[at].days[day] = !on;
                ui.system.alarms.list[at].switch(true);
                ui.feel(Feel::Click);
            }
            let lit = ui.to(nth(key, 1), f32::from(u8::from(on)), 0.24, 1.0);
            let half = 20.0 - ui.pressed(key) * 2.0;
            let dot = Rect::new(x - half, y - half, half * 2.0, half * 2.0);
            let color = mix(faded(t.ink, 0.08), t.accent, lit);
            ui.p.shape(dot, Look::paint(color, half));
            let ink = mix(t.ink, t.on_accent, lit);
            ui.p.text(x, y + 5.4, letter, 15.0, BOLD, ink, Align::Center);
        }
        let button = Rect::new(r.x + 14.0, r.y + 214.0, r.w - 28.0, 44.0);
        ui.button(nth(key, 15), button, "Delete", Style::Quiet)
    }

    fn stopwatch(&mut self, ui: &mut Ui) {
        let t = ui.theme;
        let now = ui.now();
        let elapsed = ui.system.stopwatch.elapsed(now);
        let running = ui.system.stopwatch.since.is_some();
        if running {
            ui.keep_moving();
        }
        let center = (WIDTH / 2.0, 214.0);
        ring(
            ui,
            center,
            128.0,
            (elapsed % 60.0 / 60.0) as f32,
            running,
            id("round"),
        );
        let text = stopped(elapsed);
        let size = if text.len() > 8 { 38.0 } else { 46.0 };
        ui.digits(center.0, center.1 + 16.0, &text, size, t.ink, Align::Center);
        let laps = ui.system.stopwatch.laps.clone();
        if !laps.is_empty() {
            let area = Rect::new(0.0, 372.0, WIDTH, 240.0);
            ui.scroll(id("laps"), area, |ui, _| {
                // The newest one pushes the others down.
                let new = ui.from(nth(id("new lap"), laps.len()), 0.0, 1.0, 0.34, 0.95);
                let hidden = (1.0 - new) * 48.0;
                let tall = laps.len() as f32 * 48.0 - hidden;
                ui.y = 4.0;
                ui.card_of(tall);
                ui.y -= hidden;
                let card = Rect::new(0.0, 4.0, WIDTH, tall);
                let lengths: Vec<f64> = laps
                    .iter()
                    .scan(0.0, |before, &end| {
                        let long = end - *before;
                        *before = end;
                        Some(long)
                    })
                    .collect();
                let best = lengths.iter().copied().fold(f64::MAX, f64::min);
                ui.rounded(card, 24.0, |ui| {
                    for (i, long) in lengths.iter().enumerate().rev() {
                        let r = ui.next_row(48.0);
                        let y = r.center().1 + 6.0;
                        let color = if *long == best && lengths.len() > 1 {
                            t.accent
                        } else {
                            t.ink
                        };
                        let name = format!("Lap {}", i + 1);
                        ui.p.text(r.x + 18.0, y, &name, 16.0, MEDIUM, t.soft, Align::Left);
                        ui.digits(
                            r.x + r.w - 18.0,
                            y,
                            &stopped(*long),
                            18.0,
                            color,
                            Align::Right,
                        );
                    }
                });
                ui.y + 8.0
            });
        }
        let (left, right) = halves(632.0);
        let label = if running { "Lap" } else { "Reset" };
        if ui.button(id("lap"), left, label, Style::Quiet) {
            let watch = &mut ui.system.stopwatch;
            if running {
                watch.laps.push(elapsed);
                ui.scroll_to_start(id("laps"));
            } else {
                *watch = Default::default();
            }
        }
        let (label, style) = match (running, elapsed > 0.0) {
            (true, _) => ("Stop", Style::Alert),
            (_, true) => ("Go on", Style::Accent),
            _ => ("Start", Style::Accent),
        };
        if ui.button(id("start"), right, label, style) {
            ui.system.stopwatch.toggle(now);
        }
    }

    fn timer(&mut self, ui: &mut Ui) {
        let t = ui.theme;
        let now = ui.now();
        let center = (WIDTH / 2.0, 262.0);
        let radius = 142.0;
        let (left_over, off) = match ui.system.timer {
            Timer::Off | Timer::Rings { .. } => (self.set, true),
            Timer::Paused { left, .. } => (left, false),
            Timer::Runs { until, .. } => {
                ui.each_second();
                ((until - now).max(0.0), false)
            }
        };
        if off {
            // Turning it goes on past one round. It clicks at every minute.
            let r = Rect::new(center.0 - 190.0, center.1 - 180.0, 380.0, 360.0);
            for s in ui.drag(DIAL, r) {
                let turn = (s.x - center.0).atan2(center.1 - s.y) / TAU;
                if s.phase == Phase::Down {
                    self.angle = turn;
                }
                if matches!(s.phase, Phase::Up | Phase::Cancel) {
                    continue;
                }
                let by = (turn - self.angle + 0.5).rem_euclid(1.0) - 0.5;
                self.angle = turn;
                let before = (self.set / 60.0).round();
                self.set = (self.set + f64::from(by) * ROUND).clamp(0.0, 12.0 * 3600.0 - 1.0);
                if (self.set / 60.0).round() != before {
                    ui.feel(Feel::Tick);
                }
            }
            if !ui.held(DIAL) {
                self.set = ((self.set / 60.0).round() * 60.0).max(60.0);
            }
        }
        let target = (left_over / ROUND) as f32;
        let response = if ui.held(DIAL) { 0.06 } else { 0.42 };
        let shown = ui.to(id("shown"), target, response, 0.86);
        let on = !off;
        ring(
            ui,
            center,
            radius,
            if shown > 1.0 { shown.fract() } else { shown },
            true,
            id("ring"),
        );
        if off {
            let knob = around(center, radius - 12.0, shown);
            let held = ui.to(id("knob"), f32::from(u8::from(ui.held(DIAL))), 0.2, 0.7);
            let half = 15.0 + held * 6.0;
            let dot = Rect::new(knob.0 - half, knob.1 - half, half * 2.0, half * 2.0);
            ui.p.shadow(dot, half, 8.0, faded(t.ink, 0.25));
            ui.p.shape(dot, Look::paint(mix(t.accent, t.on_accent, 0.86), half));
            ui.p.shape(dot.grow(-6.0), Look::paint(t.accent, half - 6.0));
        }
        let seconds = if off {
            (self.set / 60.0).round() * 60.0
        } else {
            left_over
        };
        ui.digits(
            center.0,
            center.1 + 20.0,
            &left(seconds),
            58.0,
            t.ink,
            Align::Center,
        );
        let hint = match ui.system.timer {
            Timer::Paused { .. } => "Paused",
            _ if on => "",
            _ => "Turn to set",
        };
        ui.p.text(
            center.0,
            center.1 + 54.0,
            hint,
            14.5,
            MEDIUM,
            t.soft,
            Align::Center,
        );

        // Often needed lengths, which move away while it runs.
        let away = ui.to(id("presets"), f32::from(u8::from(on)), 0.36, 0.9);
        ui.group((0.0, away * 30.0), 1.0, center, 1.0 - away, |ui| {
            for (i, minutes) in [1, 3, 5, 10, 25].into_iter().enumerate() {
                let wide = (WIDTH - MARGIN * 2.0 - 4.0 * 8.0) / 5.0;
                let r = Rect::new(MARGIN + i as f32 * (wide + 8.0), 486.0, wide, 48.0);
                let label = format!("{minutes} m");
                if ui.button(nth(id("preset"), i), r, &label, Style::Quiet) {
                    self.set = f64::from(minutes) * 60.0;
                }
            }
        });
        let (first, second) = halves(632.0);
        let wide = Rect::new(first.x, first.y, WIDTH - MARGIN * 2.0, first.h);
        match ui.system.timer {
            Timer::Off | Timer::Rings { .. } => {
                if ui.button(id("begin"), wide, "Start", Style::Accent) {
                    ui.system.timer = Timer::Runs {
                        until: now + self.set,
                        whole: self.set,
                    };
                }
            }
            Timer::Runs { whole, .. } => {
                if ui.button(id("cancel"), first, "Cancel", Style::Quiet) {
                    ui.system.timer = Timer::Off;
                } else if ui.button(id("pause"), second, "Pause", Style::Alert) {
                    ui.system.timer = Timer::Paused {
                        left: left_over,
                        whole,
                    };
                }
            }
            Timer::Paused { left, whole } => {
                if ui.button(id("cancel"), first, "Cancel", Style::Quiet) {
                    ui.system.timer = Timer::Off;
                } else if ui.button(id("pause"), second, "Go on", Style::Accent) {
                    ui.system.timer = Timer::Runs {
                        until: now + left,
                        whole,
                    };
                }
            }
        }
    }
}

fn halves(y: f32) -> (Rect, Rect) {
    let w = (WIDTH - MARGIN * 2.0 - 10.0) / 2.0;
    (
        Rect::new(MARGIN, y, w, 68.0),
        Rect::new(MARGIN + w + 10.0, y, w, 68.0),
    )
}

/// A ring of sixty strokes. Those that count are in colour, and the newest one stands out.
fn ring(ui: &mut Ui, center: (f32, f32), radius: f32, part: f32, bright: bool, key: Id) {
    let t = ui.theme;
    let on = ui.to(key, f32::from(u8::from(bright)), 0.3, 1.0);
    for i in 0..60 {
        let at = i as f32 / 60.0;
        let lit = ((part - at) * 60.0).clamp(0.0, 1.0);
        let near = (1.0 - (part - at).abs() * 60.0 / 4.0).max(0.0) * lit;
        let long = if i % 5 == 0 { 20.0 } else { 14.0 };
        let color = mix(faded(t.ink, 0.16), t.accent, lit * lerp(0.6, 1.0, on));
        let inner = around(center, radius - long - near * 5.0, at);
        let outer = around(center, radius + near * 4.0, at);
        ui.p.line(inner, outer, 3.4, color);
    }
}

/// A clock with hands. The second hand moves on with a small swing.
fn face(ui: &mut Ui, wall: i64) {
    let t = ui.theme;
    let center = (WIDTH / 2.0, 178.0);
    let disc = Rect::new(center.0 - 136.0, center.1 - 136.0, 272.0, 272.0);
    ui.p.shape(disc, Look::paint(t.card, 136.0));
    for i in 0..60 {
        let at = i as f32 / 60.0;
        let (long, wide, color) = if i % 5 == 0 {
            (13.0, 3.6, t.ink)
        } else {
            (6.0, 2.0, faded(t.ink, 0.28))
        };
        let (a, b) = (around(center, 122.0 - long, at), around(center, 122.0, at));
        ui.p.line(a, b, wide, color);
    }
    let day = wall.rem_euclid(86_400);
    let minutes = day as f32 / 60.0;
    // The seconds count on for an hour, so that the hand never turns back. Each hour has a spring of
    // its own, which begins where the last one ended.
    let second = wall.rem_euclid(3600) as f32;
    let key = nth(id("second"), wall.div_euclid(3600).rem_euclid(24) as usize);
    let hand = ui.from(key, second - 1.0, second, 0.26, 0.55);
    for (turn, long, wide) in [
        ((minutes / 720.0).fract(), 66.0, 9.0),
        ((minutes / 60.0).fract(), 98.0, 6.0),
    ] {
        let (a, b) = (around(center, 0.0, turn), around(center, long, turn));
        ui.p.line(a, b, wide, t.ink);
    }
    let turn = hand / 60.0;
    let (a, b) = (around(center, -24.0, turn), around(center, 108.0, turn));
    ui.p.line(a, b, 2.6, t.accent);
    let dot = Rect::new(center.0 - 7.0, center.1 - 7.0, 14.0, 14.0);
    ui.p.shape(dot, Look::paint(t.accent, 7.0));
}

impl App for Clock {
    fn closed(&mut self) {
        (self.tab, self.pull, self.edit) = (0, 0.0, None);
    }

    fn show(&mut self, ui: &mut Ui) {
        let t = ui.theme;
        let all = Rect::new(0.0, 0.0, WIDTH, HEIGHT);
        ui.p.shape(all, Look::paint(t.paper, 0.0));
        // The three parts are beside each other, and a finger can push them along.
        let key = id("tabs");
        ui.hot(key, Rect::new(0.0, 48.0, WIDTH, 690.0), Kind::Swipe);
        for s in ui.samples(key) {
            self.pull = (s.x0 - s.x) / WIDTH;
            if matches!(s.phase, Phase::Up | Phase::Cancel) {
                let goes = self.pull - s.vx / WIDTH * 0.15;
                let step = i32::from(goes > 0.35) - i32::from(goes < -0.35);
                self.tab = (self.tab as i32 + step).clamp(0, 3) as usize;
                self.pull = 0.0;
            }
        }
        let target = (self.tab as f32 + self.pull).clamp(-0.2, 3.2);
        let at = if ui.held(key) {
            ui.to(nth(key, 1), target, 0.04, 1.0)
        } else {
            ui.to(nth(key, 1), target, 0.36, 0.92)
        };
        for tab in 0..4 {
            let x = (tab as f32 - at) * WIDTH;
            if x.abs() >= WIDTH - 1.0 {
                continue;
            }
            let deaf = ui.deaf;
            ui.deaf |= tab != self.tab;
            ui.group((x, 0.0), 1.0, (0.0, 0.0), 1.0, |ui| match tab {
                0 => self.world(ui),
                1 => self.alarms(ui),
                2 => self.stopwatch(ui),
                _ => self.timer(ui),
            });
            ui.deaf = deaf;
        }
        let bar = Rect::new(MARGIN, HEIGHT - 104.0, WIDTH - MARGIN * 2.0, 54.0);
        let names = ["World", "Alarm", "Stopwatch", "Timer"];
        if let Some(tab) = ui.segments(id("bar"), bar, &names, self.tab) {
            self.tab = tab;
        }
    }

    fn pose(&mut self, name: &str) {
        self.tab = match name {
            "alarm" | "alarm-edit" => 1,
            "stopwatch" => 2,
            "timer" => 3,
            _ => 0,
        };
        if name == "alarm-edit" {
            self.edit = Some((FIRST, Wheel::new(6), Wheel::new(45)));
        }
    }

    fn visit(&mut self, page: &str) {
        self.pose(page);
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn times() {
        assert_eq!(stopped(67.351), "01:07.35");
        assert_eq!(stopped(3_723.45), "1:02:03.4");
        assert_eq!(left(59.2), "1:00");
        assert_eq!(left(0.0), "0:00");
        assert_eq!(left(3_700.0), "1:01:40");
    }
}
