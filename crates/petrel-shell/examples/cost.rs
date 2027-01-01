// SPDX-License-Identifier: GPL-3.0-or-later
//! How long the CPU needs to describe a frame, for each kind of screen, and how much there is to do
//! for the GPU. That part is counted and not measured.

use std::time::Instant;

use petrel_render::{Planner, Scene, Text};
use petrel_shell::{Phase, Shell};

const FRAMES: usize = 600;
const SIZE: (u32, u32) = (1440, 3168);

fn main() {
    let start = Instant::now();
    let mut known = Text::new();
    Shell::rehearse(&mut known, SIZE);
    let time = start.elapsed().as_secs_f64() * 1000.0;
    let (letters, full) = known.drawn();
    println!("rehearsal: {time:.0} ms, {letters} letters, {full:.2} of the atlas");
    println!("            median      99%    worst   shapes");
    for pose in [
        "lock", "home", "opening", "beside", "recents", "controls", "clock", "writing", "calendar",
        "monitor", "flying", "settings", "power",
    ] {
        let mut shell = Shell::new();
        let (mut scene, text) = (Scene::default(), &mut known);
        shell.set_time(0.0, Some(1_798_744_500));
        shell.pose(pose);
        let mut times = Vec::with_capacity(FRAMES);
        for i in 0..FRAMES {
            let now = i as f64 / 120.0;
            shell.set_time(now, Some(1_798_744_500 + now as i64));
            // A finger that never rests keeps everything alive.
            let y = 500.0 + (now * 5.0).sin() as f32 * 120.0;
            let phase = if i == 0 { Phase::Down } else { Phase::Move };
            shell.touch(0, phase, 200.0, y, now);
            let start = Instant::now();
            shell.frame(1.0 / 120.0, &mut scene, text, SIZE);
            times.push(start.elapsed().as_secs_f64() * 1000.0);
        }
        // The first frames draw every letter for the first time.
        let first = times[0];
        times.sort_by(f64::total_cmp);
        println!(
            "{pose:9} {:6.3} ms {:6.3} ms {:6.3} ms {:6}   first {first:.1} ms",
            times[FRAMES / 2],
            times[FRAMES * 99 / 100],
            times[FRAMES - 1],
            scene.len(),
        );
    }
    println!();
    println!(
        "                 passes   shaded    reads   (screens, and for each pixel of the screen)"
    );
    for pose in [
        "home",
        "folder",
        "folder-open",
        "weather",
        "weather-places",
        "web",
        "web-page",
        "calculator-used",
        "opening@0.1",
        "opening@0.4",
        "opening@0.8",
        "settings",
        "lifting@0.1",
        "lifting@0.5",
        "rising@0.1",
        "rising@0.5",
        "recents",
        "pulling@0.1",
        "pulling@0.5",
        "controls",
        "covering@0.1",
        "covering@0.5",
        "covering@1",
        "menu",
        "unlocking@0.1",
        "unlocking@0.3",
        "unlocking@0.8",
        "alert",
        "told-lock",
        "told-home",
        "told-controls",
        "search@0.3",
        "search",
        "styled-home",
    ] {
        for name in [pose.to_owned(), format!("plain-{pose}")] {
            let mut shell = Shell::new();
            let mut scene = Scene::default();
            shell.set_time(0.0, Some(1_798_744_500));
            shell.pose(&name);
            shell.frame(1.0 / 120.0, &mut scene, &mut known, SIZE);
            let cost = Planner::default().plan(&scene).cost(&scene, SIZE);
            let (passes, shaded, reads) = (cost.passes, cost.shaded, cost.reads);
            println!("{name:20} {passes:2} {shaded:8.2} {reads:8.2}");
        }
    }
}
