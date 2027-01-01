// SPDX-License-Identifier: GPL-3.0-or-later
//! Pictures without a window.

use std::cell::Cell;
use std::collections::HashMap;
use std::error::Error;
use std::fs::{File, copy, create_dir_all, remove_file, write};
use std::path::Path;
use std::time::{Duration, UNIX_EPOCH};

use ash::vk;
use petrel_files::Files;
use petrel_render::{Renderer, Scene, Target, Text};
use petrel_shell::{Charge, HEIGHT, Health, Phase, Shell, Verb, WIDTH, Work};

use crate::folder::Folder;
use crate::live::Live;
use crate::utc;
use crate::vulkan::{Context, host_buffer};

const SIZE: (u32, u32) = (1440, 3168);
const STATES: [&str; 108] = [
    "battery",
    "event",
    "tiles",
    "looks",
    "alarm",
    "alarm-edit",
    "alarm-rings",
    "search",
    "search-typed",
    "told-home",
    "told-lock",
    "told-controls",
    "styled-home",
    "styled-lock",
    "warm-home",
    "photo-home",
    "lock",
    "asking",
    "unlocking",
    "home",
    "opening",
    "alert",
    "beside",
    "recents",
    "pulling",
    "controls",
    "clock",
    "stopwatch",
    "timer",
    "notes",
    "writing",
    "draw",
    "calendar",
    "calculator",
    "calculator-used",
    "folder",
    "folder-open",
    "folder-name",
    "monitor",
    "glide",
    "test",
    "touch",
    "flying",
    "settings",
    "display",
    "look",
    "wallpaper",
    "movement",
    "private",
    "access",
    "locked-app",
    "telling",
    "gestures",
    "shortcut",
    "locking",
    "passcode",
    "time",
    "developer",
    "about",
    "power",
    "wifi",
    "wifi-password",
    "controls-wifi",
    "controls-radios",
    "bluetooth",
    "gadget",
    "pairing",
    "pairing-code",
    "pairing-type",
    "shot",
    "files",
    "files-choose",
    "files-new",
    "files-rename",
    "files-delete",
    "files-move",
    "files-documents",
    "files-text",
    "files-edit",
    "files-picture",
    "files-picture-covered",
    "files-details",
    "files-system",
    "files-names",
    "files-bytes",
    "files-folder",
    "files-trouble",
    "files-work",
    "files-nowhere",
    "writing-saved",
    "draw-saved",
    "weather",
    "weather-empty",
    "weather-places",
    "weather-search",
    "weather-hour",
    "weather-snow",
    "weather-sun",
    "weather-trouble",
    "web",
    "web-new",
    "web-page",
    "web-loading",
    "web-failed",
    "web-file",
    "web-saving",
    "web-saved",
    "web-empty",
];

/// A finger on the glass: where, and for how many frames.
type Tap = (f32, f32, usize);

/// Lines in a folder, by their number.
const fn row(first: f32, i: usize) -> Tap {
    (200.0, first + 64.0 * i as f32, 3)
}
const fn held(tap: Tap) -> Tap {
    (tap.0, tap.1, 60)
}
/// Where the first line of the home folder is, and of a folder in it.
const HOME: f32 = 284.0;
const INSIDE: f32 = 262.0;
const DOCUMENTS: Tap = row(HOME, 0);
const BAR: f32 = HEIGHT - 82.0;
const HERE: Tap = (300.0, HEIGHT - 78.0, 3);

/// How to get to a page about files from the first one.
fn way(state: &str) -> Vec<Tap> {
    const LONG: Tap = held(row(INSIDE, 1));
    match state {
        "files-choose" => vec![DOCUMENTS, LONG, row(INSIDE, 2)],
        "files-new" => vec![(WIDTH - 62.0, HEIGHT - 86.0, 3)],
        "files-rename" => vec![DOCUMENTS, LONG, (198.0, BAR, 3)],
        "files-delete" => vec![DOCUMENTS, LONG, row(INSIDE, 2), (268.0, BAR, 3)],
        "files-move" => vec![DOCUMENTS, LONG, (128.0, BAR, 3)],
        "files-documents" => vec![DOCUMENTS],
        "files-text" => vec![DOCUMENTS, row(INSIDE, 3)],
        "files-edit" => vec![DOCUMENTS, row(INSIDE, 3), (WIDTH - 62.0, HEIGHT - 86.0, 3)],
        "files-picture" | "files-picture-covered" => vec![row(HOME, 2), row(208.0, 0)],
        "files-details" => vec![row(HOME, 1), row(208.0, 0)],
        "files-system" => vec![(200.0, 510.0, 3)],
        "files-names" => vec![(200.0, 510.0, 3), row(INSIDE, 0)],
        "files-bytes" => vec![DOCUMENTS, row(INSIDE, 2)],
        "files-folder" => vec![held(DOCUMENTS), (346.0, BAR, 3)],
        // Into itself, which does not work.
        "files-trouble" => vec![held(DOCUMENTS), (52.0, BAR, 3), DOCUMENTS, HERE],
        "files-nowhere" => vec![held(DOCUMENTS), (52.0, BAR, 3), (200.0, 510.0, 3)],
        "writing-saved" => vec![(WIDTH - 42.0, 109.0, 3)],
        "draw-saved" => vec![(WIDTH - 146.0, HEIGHT - 74.0, 3)],
        _ => vec![],
    }
}

/// What follows a state: taps, and how many frames after the last one the picture is taken, to see
/// something while it moves. `calendar+350,594@8` is one. A third number is for how many frames the
/// finger stays, and with `@0` it is still there.
fn taps(state: &str) -> Result<(&str, Vec<Tap>, usize), Box<dyn Error>> {
    let (state, moment) = match state.split_once('@') {
        Some((rest, count)) if rest.contains('+') => (rest, count.parse()?),
        _ => (state, 120),
    };
    let mut words = state.split('+');
    let first = words.next().unwrap_or(state);
    let taps = words.map(|word| {
        let (x, y) = word.split_once(',').ok_or("a tap is x,y")?;
        let (y, count) = y.split_once(',').unwrap_or((y, "3"));
        Ok((x.parse()?, y.parse()?, count.parse()?))
    });
    Ok((first, taps.collect::<Result<_, Box<dyn Error>>>()?, moment))
}

/// Files to look at.
fn fill(root: &Path) -> Result<(), Box<dyn Error>> {
    for folder in [
        "home/Documents/Trip to the coast",
        "home/Pictures",
        "home/Downloads",
        "dev",
        "etc",
        "init.d",
        "lib",
        "proc",
        "run",
        "sys",
    ] {
        create_dir_all(root.join(folder))?;
    }
    let story = "Petrels glide on the air above the waves, and hardly ever need to beat their wings.\n\nThey come to land only to nest, and mostly at night.\n\n";
    let texts = [
        (
            "Trip to the coast/Packing list.txt",
            "Boots\nMap\n".to_owned(),
        ),
        ("Shopping.txt", "Milk\nBread\nApples\n".to_owned()),
        ("Ideas 10.txt", story.to_owned()),
        ("Ideas 2.txt", story.repeat(4)),
        (
            "A name that is much longer than there is room for on one line.md",
            story.to_owned(),
        ),
        ("Two\nlines and \u{202E}turned.txt", String::new()),
        ("Data.bin", "\0\u{1}\u{2}Example\0".repeat(40)),
    ];
    let time = |hours: u64| UNIX_EPOCH + Duration::from_secs(1_798_740_000 - hours * 3600);
    for (i, (name, text)) in texts.into_iter().enumerate() {
        let path = root.join("home/Documents").join(name);
        write(&path, text)?;
        File::open(&path)?.set_modified(time(i as u64 * 29))?;
    }
    write(root.join("home/Downloads/Example.apk"), vec![0; 4_200_000])?;
    for name in ["console", "null", "zero"] {
        write(root.join("dev").join(name), "")?;
    }
    // Hills in the evening.
    let (width, height) = (1600_u32, 1200_u32);
    let mut pixels = Vec::new();
    for y in 0..height {
        for x in 0..width {
            let (u, v) = (x as f32 / width as f32, y as f32 / height as f32);
            let mut color = [250.0 - v * 60.0, 190.0 - v * 40.0, 150.0 + v * 40.0];
            for i in 0..4 {
                let i = i as f32;
                let hill = 0.42 + i * 0.14 + (u * (5.0 + i * 2.0) + i * 1.7).sin() * 0.05;
                if v > hill {
                    color = [90.0 - i * 22.0, 120.0 - i * 26.0, 140.0 - i * 26.0];
                }
            }
            pixels.extend(color.map(|c| c as u8));
        }
    }
    let file = File::create(root.join("home/Pictures/Evening.png"))?;
    let mut encoder = png::Encoder::new(file, width, height);
    encoder.set_color(png::ColorType::Rgb);
    encoder.write_header()?.write_image_data(&pixels)?;
    for (i, path) in [
        "home/Pictures/Evening.png",
        "home/Downloads/Example.apk",
        "home/Documents/Trip to the coast",
        "home/Documents",
        "home/Pictures",
        "home/Downloads",
        "home",
    ]
    .into_iter()
    .enumerate()
    {
        File::open(root.join(path))?.set_modified(time(i as u64 + 1))?;
    }
    Ok(())
}

const EXAMPLES: [(&str, &str); 4] = [
    ("Processor", "41 °C"),
    ("Graphics", "44 °C"),
    ("Memory used", "0.6 of 14.8 GB"),
    ("Screen", "1440 x 3168"),
];

pub fn save(folder: &Path, states: &[String]) -> Result<(), Box<dyn Error>> {
    create_dir_all(folder)?;
    let states: Vec<&str> = if states.is_empty() {
        STATES.to_vec()
    } else {
        states.iter().map(String::as_str).collect()
    };
    let context = Context::new(None)?;
    let device = &context.device;
    let format = vk::Format::R8G8B8A8_UNORM;
    let density = SIZE.0 as f32 / WIDTH;
    let mut renderer = Renderer::new(&context.gpu(), SIZE, density, format)?;
    let mut text = Text::new();
    let mut scene = Scene::default();
    let extent = vk::Extent3D {
        width: SIZE.0,
        height: SIZE.1,
        depth: 1,
    };
    // SAFETY: the handles are made here from one device, used one frame at a time, and destroyed after
    // the device is idle.
    unsafe {
        let info = vk::ImageCreateInfo::default()
            .image_type(vk::ImageType::TYPE_2D)
            .format(format)
            .extent(extent)
            .mip_levels(1)
            .array_layers(1)
            .samples(vk::SampleCountFlags::TYPE_1)
            .usage(vk::ImageUsageFlags::COLOR_ATTACHMENT | vk::ImageUsageFlags::TRANSFER_SRC);
        let image = device.create_image(&info, None)?;
        let needs = device.get_image_memory_requirements(image);
        let memory = context.allocate(needs, vk::MemoryPropertyFlags::DEVICE_LOCAL)?;
        device.bind_image_memory(image, memory, 0)?;
        let layers = vk::ImageSubresourceLayers {
            aspect_mask: vk::ImageAspectFlags::COLOR,
            mip_level: 0,
            base_array_layer: 0,
            layer_count: 1,
        };
        let view = device.create_image_view(
            &vk::ImageViewCreateInfo::default()
                .image(image)
                .view_type(vk::ImageViewType::TYPE_2D)
                .format(format)
                .subresource_range(vk::ImageSubresourceRange {
                    aspect_mask: vk::ImageAspectFlags::COLOR,
                    base_mip_level: 0,
                    level_count: 1,
                    base_array_layer: 0,
                    layer_count: 1,
                }),
            None,
        )?;
        let bytes = SIZE.0 as usize * SIZE.1 as usize * 4;
        let (buffer, buffer_memory, map) = host_buffer(&context, bytes as u64)?;
        let target = Target {
            image,
            view,
            layout: vk::ImageLayout::TRANSFER_SRC_OPTIMAL,
        };
        for state in states {
            let mut shell = Shell::new();
            let asked = state;
            let (state, extra, moment) = taps(state)?;
            let named = state.strip_prefix("dark-").unwrap_or(state);
            let package = named.strip_prefix("apk:").map(|words| words.split(':'));
            let files = if named.starts_with("files")
                || named.starts_with("writing")
                || named.starts_with("draw")
                || package.is_some()
                || named.starts_with("net:")
            {
                let folder = Folder::new()?;
                fill(folder.path())?;
                if let Some(file) = package.clone().and_then(|mut words| words.next()) {
                    let downloads = folder.path().join("home/Downloads");
                    remove_file(downloads.join("Example.apk"))?;
                    copy(file, downloads.join("App.apk"))?;
                }
                Some((Files::start(folder.path().to_owned(), || {}), folder))
            } else {
                None
            };
            let mut android = match &files {
                Some((_, folder)) if package.is_some() => Some(folder.android(|| {})?),
                _ => None,
            };
            let live = named.strip_prefix("net:");
            let pose = match named.split_once('-') {
                _ if let Some(words) = live => match (words.split(':').next(), state != named) {
                    (Some("weather"), true) => "dark-weather-empty",
                    (Some("weather"), false) => "weather-empty",
                    (_, true) => "dark-web-new",
                    _ => "web-new",
                },
                _ if package.is_some() => state.split_once("apk:").map_or("files", |(dark, _)| {
                    if dark.is_empty() {
                        "files"
                    } else {
                        "dark-files"
                    }
                }),
                Some((app @ ("files" | "writing" | "draw"), _)) => {
                    state.trim_end_matches(&named[app.len()..])
                }
                _ => state,
            };
            if !shell.pose(pose) {
                return Err(format!("there is no state {state}").into());
            }
            // As if there were a connection. Nothing is asked.
            shell.set_net(Vec::new());
            // The same moment in every picture, and examples of what a phone measures.
            shell.set_time(0.0, Some(1_798_744_500));
            shell.set_readings(
                EXAMPLES
                    .map(|(name, value)| (name.to_owned(), value.to_owned()))
                    .into(),
            );
            shell.set_health(Health {
                cores: vec![0.42, 0.18, 0.09, 0.31, 0.05, 0.12, 0.77, 0.22],
                graphics: Some(0.38),
                graphics_speed: Some(660.0),
                processor_heat: Some(41.0),
                graphics_heat: Some(44.0),
                memory: Some((0.6, 14.8)),
            });
            shell.set_charge(Some(Charge {
                percent: 64,
                charging: state.starts_with("controls"),
            }));
            // What comes in with a movement has arrived.
            let mut now = 0.0;
            let clock = if live.is_some() { utc() } else { 1_798_744_500 };
            let moves = Cell::new(false);
            let mut frames = |shell: &mut Shell, scene: &mut Scene, count: usize| {
                for _ in 0..count {
                    now += 1.0 / 120.0;
                    shell.set_time(now, Some(clock));
                    if let Some((files, _)) = &files {
                        files.exchange(shell);
                        if named == "files-work" {
                            // Real work is over before it can be photographed.
                            let work = Work {
                                verb: Verb::Copy,
                                part: 0.4,
                                done: 2,
                                all: 7,
                            };
                            shell.set_files(Vec::new(), Some(work));
                        }
                        // An app needs as long as it needs.
                        let time = if android.is_some() { 8 } else { 1 };
                        std::thread::sleep(Duration::from_millis(time));
                    }
                    if let Some(android) = &mut android {
                        android.exchange(shell);
                    }
                    moves.set(shell.frame(1.0 / 120.0, scene, &mut text, SIZE));
                }
                now
            };
            let mut time = frames(&mut shell, &mut scene, 90);
            if let Some(words) = live {
                let mut draw = |shell: &mut Shell| {
                    time = frames(shell, &mut scene, 1);
                    (moves.get(), time)
                };
                let root = files.as_ref().map(|(_, folder)| folder.path().to_owned());
                Live::new(root.unwrap_or_default()).play(&mut shell, words, &mut draw)?;
            }
            let mut way = way(named);
            way.extend(extra);
            let mut swipes = HashMap::new();
            if let Some(mut words) = package {
                words.next();
                way.extend([row(HOME, 1), row(208.0, 0)]);
                for word in words {
                    way.push(match word {
                        "open" => (200.0, 287.0, 3),
                        "back" => (34.0, 70.0, 3),
                        "home" => (200.0, HEIGHT - 1.0, 3),
                        _ => {
                            let place = |word: &str| -> Result<(f32, f32), Box<dyn Error>> {
                                let (x, y) = word.split_once(',').ok_or("a tap is x,y")?;
                                Ok((x.parse()?, y.parse()?))
                            };
                            let (from, to) = word.split_once('>').unwrap_or((word, ""));
                            let (x, y) = place(from)?;
                            if !to.is_empty() {
                                swipes.insert((x as i32, y as i32), place(to)?);
                            }
                            (x, y, 3)
                        }
                    });
                }
            }
            let last = way.len();
            for (i, (x, y, count)) in way.into_iter().enumerate() {
                shell.touch(0, Phase::Down, x, y, time);
                time = frames(&mut shell, &mut scene, count);
                let (mut x, mut y) = (x, y);
                if let Some((to_x, to_y)) = swipes.remove(&(x as i32, y as i32)) {
                    for step in 1..=8 {
                        let t = step as f32 / 8.0;
                        let at = (x + (to_x - x) * t, y + (to_y - y) * t);
                        shell.touch(0, Phase::Move, at.0, at.1, time);
                        time = frames(&mut shell, &mut scene, 1);
                    }
                    (x, y) = (to_x, to_y);
                }
                let count = if i + 1 == last { moment } else { 120 };
                if count == 0 {
                    break;
                }
                shell.touch(0, Phase::Up, x, y, time);
                time = frames(&mut shell, &mut scene, count);
            }
            // Reading a picture takes a moment, and a photo takes several frames to arrive.
            if named.starts_with("files-picture") || named == "draw-saved" {
                std::thread::sleep(Duration::from_millis(800));
                time = frames(&mut shell, &mut scene, 120);
            }
            if named == "files-picture-covered" {
                // Something in front of it that blurs it, also while it arrives.
                shell.touch(0, Phase::Down, 300.0, 12.0, time);
                for step in 1..=20 {
                    time = frames(&mut shell, &mut scene, 1);
                    let y = 12.0 + 20.0 * step as f32;
                    shell.touch(0, Phase::Move, 300.0, y, time);
                }
                shell.touch(0, Phase::Up, 300.0, 412.0, time);
                frames(&mut shell, &mut scene, 120);
            }
            for _ in 0..if named.contains("files-picture") || named.contains("photo-") {
                10
            } else {
                0
            } {
                let commands = context.begin(0)?;
                renderer.record(commands, 0, &scene, &mut text, &target);
                device.end_command_buffer(commands)?;
                let info =
                    vk::SubmitInfo::default().command_buffers(std::slice::from_ref(&commands));
                device.queue_submit(context.queue, &[info], vk::Fence::null())?;
                device.queue_wait_idle(context.queue)?;
            }
            let commands = context.begin(0)?;
            renderer.record(commands, 0, &scene, &mut text, &target);
            let region = vk::BufferImageCopy::default()
                .image_subresource(layers)
                .image_extent(extent);
            device.cmd_copy_image_to_buffer(
                commands,
                image,
                vk::ImageLayout::TRANSFER_SRC_OPTIMAL,
                buffer,
                &[region],
            );
            device.end_command_buffer(commands)?;
            let info = vk::SubmitInfo::default().command_buffers(std::slice::from_ref(&commands));
            device.queue_submit(context.queue, &[info], vk::Fence::null())?;
            device.queue_wait_idle(context.queue)?;
            let pixels = std::slice::from_raw_parts(map, bytes);
            let name = asked.rsplit('/').next().unwrap_or(asked);
            let name = name.replace([':', '>', '|', '?', '/', ' ', '\n'], "_");
            let path = folder.join(format!("{name}.png"));
            let mut encoder = png::Encoder::new(File::create(&path)?, SIZE.0, SIZE.1);
            encoder.set_color(png::ColorType::Rgba);
            encoder.set_compression(png::Compression::Fast);
            encoder.write_header()?.write_image_data(pixels)?;
            let time = renderer.gpu_time(0).unwrap_or(0.0);
            println!("{state}: {time:.2} ms on {}", context.name);
        }
        device.destroy_buffer(buffer, None);
        device.free_memory(buffer_memory, None);
        device.destroy_image_view(view, None);
        device.destroy_image(image, None);
        device.free_memory(memory, None);
    }
    Ok(())
}
