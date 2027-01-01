// SPDX-License-Identifier: GPL-3.0-or-later
//! Draws on the screen and follows fingers, to test a phone.
//!
//!   petrel-demo [seconds] [hertz] [full] [virtual]
//!
//! `full` redraws every pixel of every frame, to see what the CPU can do. `virtual` takes
//! a virtual screen instead of the built-in one. It ends with the frame times it measured.

mod paint;

use std::error::Error;
use std::time::{Duration, Instant};

use petrel_display::{Screen, Which};
use petrel_input::Touch;
use rustix::event::{PollFd, PollFlags, Timespec, poll};

use paint::Picture;

fn main() -> Result<(), Box<dyn Error>> {
    let (mut seconds, mut hertz, mut full, mut which) = (20, 120, false, Which::BuiltIn);
    let mut numbers = 0;
    for argument in std::env::args().skip(1) {
        match argument.as_str() {
            "full" => full = true,
            "virtual" => which = Which::Virtual,
            number => {
                let number = number.parse()?;
                *[&mut seconds, &mut hertz][numbers.min(1)] = number;
                numbers += 1;
            }
        }
    }

    let mut screen = Screen::open(which, hertz)?;
    let (width, height) = screen.size();
    println!("modes: {:?}", screen.modes()?);
    println!("using {width}x{height} at {} Hz", screen.refresh_rate());
    // The phone's touch driver starts only after the screen is on, so this is tried again below.
    let mut touch = Touch::open().ok();
    let mut last_try = Instant::now();

    let mut picture = Picture::new(width, height);
    let began = Instant::now();
    screen.start(|mut frame| picture.draw(&mut frame, 0.0, &[], full))?;
    println!("first frame queued after {} ms", ms(began.elapsed()));

    let mut times = Times::new(screen.refresh_rate());
    let mut fingers = Vec::new();
    let mut most_fingers = 0;
    let mut reports = 0;
    let limit = Duration::from_secs(seconds.into());
    while began.elapsed() < limit {
        let (flipped, touched) = wait(&screen, touch.as_ref())?;
        if !flipped && !touched {
            println!(
                "no answer from the display for 2 s, at {} frames",
                times.shown
            );
            return Err("the display stopped".into());
        }
        if touch.is_none() && last_try.elapsed() > Duration::from_millis(500) {
            touch = Touch::open().ok();
            last_try = Instant::now();
            if touch.is_some() {
                println!("touch panel found after {} ms", ms(began.elapsed()));
            }
        }
        if touched && let Some(touch) = &mut touch {
            reports += touch.reports()?.len();
            fingers.clear();
            fingers.extend(touch.fingers());
            if fingers.len() > most_fingers {
                most_fingers = fingers.len();
                println!("{most_fingers} finger(s): {fingers:?}");
            }
        }
        if flipped && let Some(at) = screen.shown()? {
            if times.shown == 0 {
                println!("first frame shown after {} ms", ms(began.elapsed()));
            }
            times.frame(at);
            let start = Instant::now();
            let time = began.elapsed().as_secs_f32();
            let mut drawn = Duration::ZERO;
            screen.show(|mut frame| {
                picture.draw(&mut frame, time, &fingers, full);
                drawn = start.elapsed();
            })?;
            times.draw(drawn);
        }
    }
    println!("{}", times.summary());
    let name = touch.as_ref().map_or("no panel", |touch| touch.name());
    println!("touch: {name}, {reports} reports, at most {most_fingers} finger(s)");
    Ok(())
}

/// Waits for the display or the touch panel, for at most 2 seconds.
fn wait(screen: &Screen, touch: Option<&Touch>) -> rustix::io::Result<(bool, bool)> {
    let mut sources = vec![PollFd::new(screen, PollFlags::IN)];
    if let Some(touch) = touch {
        sources.push(PollFd::new(touch, PollFlags::IN));
    }
    let timeout = Timespec {
        tv_sec: 2,
        tv_nsec: 0,
    };
    poll(&mut sources, Some(&timeout))?;
    let ready = |index: usize| {
        sources
            .get(index)
            .is_some_and(|source| !source.revents().is_empty())
    };
    Ok((ready(0), ready(1)))
}

fn ms(time: Duration) -> u128 {
    time.as_millis()
}

/// What happened to the frames.
struct Times {
    period: Duration,
    first: Option<Duration>,
    last: Option<Duration>,
    shown: u32,
    missed: u32,
    longest: Duration,
    draws: Vec<Duration>,
}

impl Times {
    fn new(hertz: u32) -> Self {
        Self {
            period: Duration::from_secs(1) / hertz.max(1),
            first: None,
            last: None,
            shown: 0,
            missed: 0,
            longest: Duration::ZERO,
            draws: Vec::new(),
        }
    }

    fn frame(&mut self, at: Duration) {
        self.shown += 1;
        if let Some(last) = self.last {
            let gap = at.saturating_sub(last);
            self.longest = self.longest.max(gap);
            // A gap of two periods means one refresh without a new frame.
            let periods = gap.as_secs_f32() / self.period.as_secs_f32();
            self.missed += (periods.round() as u32).saturating_sub(1);
        }
        self.first.get_or_insert(at);
        self.last = Some(at);
    }

    fn draw(&mut self, time: Duration) {
        self.draws.push(time);
    }

    fn summary(&mut self) -> String {
        self.draws.sort();
        let at = |part: f32| {
            let index = (self.draws.len() as f32 * part) as usize;
            let time = self.draws.get(index).or(self.draws.last());
            time.map_or(0.0, |time| time.as_secs_f32() * 1000.0)
        };
        let refreshes = self.shown + self.missed;
        let time = self.last.zip(self.first).map(|(last, first)| last - first);
        let rate = self.shown.saturating_sub(1) as f32 / time.unwrap_or(self.period).as_secs_f32();
        format!(
            "{} frames shown, {rate:.1} per second, {} missed ({:.2}%), longest gap {:.1} ms\n\
             drawing took {:.2} ms (median), {:.2} ms (99%), {:.2} ms (worst); a refresh is {:.2} ms",
            self.shown,
            self.missed,
            self.missed as f32 * 100.0 / refreshes.max(1) as f32,
            self.longest.as_secs_f32() * 1000.0,
            at(0.5),
            at(0.99),
            at(1.0),
            self.period.as_secs_f32() * 1000.0,
        )
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn counts_missed_frames() {
        let mut times = Times::new(100);
        for at in [1000, 1010, 1021, 1050, 1060] {
            times.frame(Duration::from_millis(at));
        }
        assert_eq!((times.shown, times.missed), (5, 2));
        assert_eq!(times.longest, Duration::from_millis(29));
    }
}
