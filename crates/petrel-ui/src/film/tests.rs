// SPDX-License-Identifier: GPL-3.0-or-later
//! The clock, and a whole film with a real GPU but without a screen.

use petrel_gpu::{LINEAR, Options};
use petrel_shell::{HEIGHT, Phase, WIDTH};

use super::*;
use crate::frame::Painter;

#[test]
fn time_goes_by_the_movement() {
    let mut clock = Clock::default();
    assert_eq!(clock.step(0.008, 5.0), 5.0);
    // Drawn a little early and a little late.
    assert!((clock.step(0.008, 5.011) - 5.008).abs() < 1e-9);
    assert!((clock.step(0.008, 5.015) - 5.016).abs() < 1e-9);
    // After a rest it goes by the real time, and never back.
    assert_eq!(clock.step(0.008, 7.0), 7.0);
    assert_eq!(clock.step(0.008, 6.0), 7.0);
}

/// Waits, because the thread has work to do.
fn until(films: &mut Films, mut done: impl FnMut(&mut Films) -> bool) {
    let began = Instant::now();
    while !done(films) {
        assert!(began.elapsed() < Duration::from_secs(20));
        thread::sleep(Duration::from_millis(2));
    }
}

/// `cargo test --release -p petrel-ui film -- --ignored --nocapture`. `PETREL_FILM` may name a folder
/// where the film stays, and `PETREL_GPU` a part of the GPU's name.
#[test]
#[ignore = "needs a GPU that shares pictures"]
fn a_film_of_the_shell() {
    let features13 = petrel_render::features();
    let gpu = Gpu::open(Options {
        features13,
        device: std::env::var("PETREL_GPU").ok(),
        ..Options::default()
    })
    .unwrap();
    println!("drawing with {}", gpu.driver().0);
    let size = (1440, 3168);
    let usage = vk::ImageUsageFlags::COLOR_ATTACHMENT | vk::ImageUsageFlags::TRANSFER_SRC;
    let picture = || gpu.shared_image(Format::Xrgb8888, size, usage, &[LINEAR]);
    let pictures: Vec<_> = (0..3).map(|_| picture().unwrap()).collect();
    let mut painter = Painter::new(&gpu, size).unwrap();
    let mut shell = Shell::new();
    shell.set_can_film();
    shell.pose("home");
    let place = std::env::var_os("PETREL_FILM").map(PathBuf::from);
    let root = place.unwrap_or_else(|| {
        std::env::temp_dir().join(format!("petrel-film-{}", std::process::id()))
    });
    std::fs::create_dir_all(&root).unwrap();
    let mut films = Films::new();

    // A second without a film and two with one: open an app, and close it.
    let mut frame = 0_usize;
    let mut times = [Vec::new(), Vec::new()];
    for filmed in [false, true] {
        if filmed {
            let how = Filming { full: false };
            let access = (&gpu, painter.timeline());
            films.start(root.clone(), "Test.mp4".to_owned(), access, size, how);
            until(&mut films, Films::owes);
        }
        for i in 0..if filmed { 240 } else { 120 } {
            let now = frame as f64 / 120.0;
            shell.set_time(now, Some(1_798_744_500));
            match i {
                20 => shell.touch(0, Phase::Down, 64.0, 775.0, now),
                24 => shell.touch(0, Phase::Up, 64.0, 775.0, now),
                80 => shell.touch(0, Phase::Down, WIDTH / 2.0, HEIGHT - 6.0, now),
                81..90 => {
                    let y = HEIGHT - 6.0 - (i - 80) as f32 * 24.0;
                    shell.touch(0, Phase::Move, WIDTH / 2.0, y, now);
                }
                90 => shell.touch(0, Phase::Up, WIDTH / 2.0, HEIGHT - 220.0, now),
                _ => {}
            }
            let start = Instant::now();
            let picture = &pictures[frame % 3];
            painter
                .draw(picture, &mut shell, 1.0 / 120.0, false, &mut films)
                .unwrap();
            times[usize::from(filmed)].push(start.elapsed());
            let next = Duration::from_secs_f64(1.0 / 120.0);
            thread::sleep(next.saturating_sub(start.elapsed()));
            frame += 1;
        }
    }
    // The last one is in it, too.
    if films.is_waiting() {
        until(&mut films, Films::owes);
        let picture = &pictures[frame % 3];
        painter
            .draw(picture, &mut shell, 1.0 / 120.0, false, &mut films)
            .unwrap();
        frame += 1;
    }
    assert!(!films.is_waiting());
    painter.finish().unwrap();
    let last = gpu.read(&pictures[(frame - 1) % 3]).unwrap();
    films.stop();
    films.thread.take().unwrap().join().unwrap();
    let (result, why) = films.news.recv().unwrap();
    assert_eq!((&result, why), (&Ok("/home/Videos/Test.mp4".into()), None));
    let path = root.join(result.unwrap().strip_prefix("/").unwrap());
    for (name, times) in ["without", "with"].iter().zip(&mut times) {
        times.sort();
        println!(
            "{name} a film: {:?} to draw, 99 of 100 within {:?}",
            times[times.len() / 2],
            times[times.len() * 99 / 100],
        );
    }
    println!("{} bytes", std::fs::metadata(&path).unwrap().len());

    // The last picture of the film is what the screen shows, but smaller.
    let decoded = std::process::Command::new("ffmpeg")
        .args(["-v", "error", "-i"])
        .arg(&path)
        .args([
            "-fps_mode",
            "passthrough",
            "-vf",
            "scale=in_color_matrix=bt709:in_range=tv",
            "-pix_fmt",
            "gbrp",
        ])
        .args(["-f", "rawvideo", "-"])
        .output();
    if std::env::var_os("PETREL_FILM").is_none() {
        std::fs::remove_dir_all(&root).unwrap();
    }
    let Ok(decoded) = decoded else {
        println!("not looked at: there is no ffmpeg here");
        return;
    };
    let errors = String::from_utf8_lossy(&decoded.stderr);
    assert!(errors.is_empty(), "{errors}");
    let all = 720 * 1584;
    let count = decoded.stdout.len() / (all * 3);
    println!("{count} pictures in the film");
    assert!(count > 60);
    let green = &decoded.stdout[(count - 1) * all * 3..][..all];
    let mut wrong = 0;
    for (i, &seen) in green.iter().enumerate() {
        let (x, y) = (i % 720 * 2, i / 720 * 2);
        let at = |x: usize, y: usize| u32::from(last[(y * 1440 + x) * 4 + 1]);
        let mean = (at(x, y) + at(x + 1, y) + at(x, y + 1) + at(x + 1, y + 1) + 2) / 4;
        wrong += u64::from(mean.abs_diff(seen.into()));
    }
    let wrong = wrong as f64 / all as f64;
    println!("off by {wrong:.2} of 255 in the last picture");
    assert!(wrong < 2.5);
}
