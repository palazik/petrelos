// SPDX-License-Identifier: GPL-3.0-or-later
//! Prints what the touch panel reports.
//!
//!   fingers [seconds]

use std::thread::sleep;
use std::time::{Duration, Instant};

use petrel_input::Touch;

fn main() -> Result<(), Box<dyn std::error::Error>> {
    let seconds = std::env::args()
        .nth(1)
        .map_or(Ok(10), |text| text.parse())?;
    let mut touch = Touch::open()?;
    println!("{}", touch.name());
    let (mut reports, mut most, mut printed) = (0, 0, Instant::now());
    let start = Instant::now();
    while start.elapsed() < Duration::from_secs(seconds) {
        let new = touch.reports()?.len();
        if new > 0 {
            reports += new;
            let fingers: Vec<_> = touch.fingers().collect();
            if fingers.len() > most || printed.elapsed() > Duration::from_secs(1) {
                println!("{:.1} s: {fingers:.2?}", start.elapsed().as_secs_f32());
                printed = Instant::now();
            }
            most = most.max(fingers.len());
        }
        sleep(Duration::from_millis(1));
    }
    println!("{reports} reports, at most {most} finger(s)");
    Ok(())
}
