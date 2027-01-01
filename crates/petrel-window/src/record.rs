// SPDX-License-Identifier: GPL-3.0-or-later
//! Films without a window, made the way the phone makes them: the GPU draws a frame and copies it,
//! smaller, and our encoder packs it. Here each picture is waited for, so none is missing.

use std::error::Error;
use std::fs::File;
use std::path::Path;
use std::slice;
use std::time::{Duration, Instant};

use ash::vk;
use petrel_record::{Movie, Order};
use petrel_render::{Renderer, Scene, Smaller, Target, Text};
use petrel_shell::{Charge, Phase, Shell, WIDTH};

use crate::shot::SIZE;
use crate::vulkan::{Context, canvas, host_buffer};

/// Opens apps, scrolls, pulls the controls down and goes home again.
const TOUR: &str = "home+64,775+198,620>198,300+200,866>200,746+300,8>300,500+198,800>198,200\
    +180,775+198,700>198,300+200,866>200,746";
/// The shell moves this often in a second, and every second frame is in the film.
const RATE: u32 = 120;
/// Threads that pack, as on the phone.
const THREADS: [usize; 2] = [4, 6];

type Place = (f32, f32);
/// Where a finger goes down and up.
type Move = (Place, Place);

fn place(word: &str) -> Result<Place, Box<dyn Error>> {
    let (x, y) = word.split_once(',').ok_or("a tap is x,y")?;
    Ok((x.parse()?, y.parse()?))
}

/// The state, and what a finger does after it.
fn moves(words: &str) -> Result<(&str, Vec<Move>), Box<dyn Error>> {
    let mut words = words.split('+');
    let state = words.next().unwrap_or_default();
    let moves = words.map(|word| {
        let (from, to) = word.split_once('>').unwrap_or((word, word));
        Ok((place(from)?, place(to)?))
    });
    Ok((state, moves.collect::<Result<_, Box<dyn Error>>>()?))
}

pub fn save(path: &Path, words: Option<&str>) -> Result<(), Box<dyn Error>> {
    let (state, moves) = moves(words.unwrap_or(TOUR))?;
    let mut shell = Shell::new();
    if !shell.pose(state) {
        return Err(format!("there is no state {state}").into());
    }
    let clock = |now: f64| Some(1_798_744_500 + now as i64);
    shell.set_time(0.0, clock(0.0));
    shell.set_charge(Some(Charge {
        percent: 64,
        charging: false,
    }));
    let full = std::env::var_os("FULL").is_some();
    let size = if full { SIZE } else { (SIZE.0 / 2, SIZE.1 / 2) };
    let context = Context::new(None)?;
    let device = &context.device;
    let format = vk::Format::R8G8B8A8_UNORM;
    let mut renderer = Renderer::new(&context.gpu(), SIZE, SIZE.0 as f32 / WIDTH, format)?;
    let smaller = Smaller::new(&context.gpu(), SIZE, size, format)?;
    let mut movie = Movie::new(
        File::create(path)?,
        size,
        Order::Rgba,
        THREADS[usize::from(full)],
    )?;
    let (mut text, mut scene) = (Text::new(), Scene::default());
    let mut spent = Vec::new();
    let at = |frame: u32| Duration::from_secs(1) * frame / RATE;
    // Half a second of rest, then one for each touch.
    let length = RATE / 2 + RATE * moves.len() as u32 + RATE / 2;
    // SAFETY: the handles are made here from one device. Each frame is waited for before its pixels are
    // read and before the next one, and everything is destroyed when the device has nothing to do.
    unsafe {
        let (image, memory, view) = canvas(&context, SIZE, format)?;
        let (buffer, buffer_memory, map) = host_buffer(&context, smaller.bytes() as u64)?;
        let layout = vk::ImageLayout::TRANSFER_SRC_OPTIMAL;
        let target = Target {
            image,
            view,
            layout,
        };
        for frame in 0..length {
            let now = at(frame).as_secs_f64();
            shell.set_time(now, clock(now));
            if let Some(since) = frame.checked_sub(RATE / 2)
                && let Some(&(from, to)) = moves.get((since / RATE) as usize)
            {
                // A swipe takes a sixth of a second.
                let t = ((since % RATE) as f32 / 20.0).min(1.0);
                let (x, y) = (from.0 + (to.0 - from.0) * t, from.1 + (to.1 - from.1) * t);
                let end = if from == to { 6 } else { 20 };
                match since % RATE {
                    0 => shell.touch(0, Phase::Down, x, y, now),
                    i if i < end => shell.touch(0, Phase::Move, x, y, now),
                    i if i == end => shell.touch(0, Phase::Up, x, y, now),
                    _ => {}
                }
            }
            shell.frame(1.0 / f64::from(RATE), &mut scene, &mut text, SIZE);
            if frame % 2 == 1 {
                continue;
            }
            let commands = context.begin(0)?;
            renderer.record(commands, 0, &scene, &mut text, &target);
            smaller.record(commands, image, layout, buffer);
            device.end_command_buffer(commands)?;
            let info = vk::SubmitInfo::default().command_buffers(slice::from_ref(&commands));
            device.queue_submit(context.queue, &[info], vk::Fence::null())?;
            device.queue_wait_idle(context.queue)?;
            let start = Instant::now();
            movie.add(slice::from_raw_parts(map, smaller.bytes()), at(frame))?;
            spent.push(start.elapsed().as_secs_f64() * 1000.0);
        }
        device.destroy_buffer(buffer, None);
        device.free_memory(buffer_memory, None);
        device.destroy_image_view(view, None);
        device.destroy_image(image, None);
        device.free_memory(memory, None);
    }
    let bytes = movie.finish(at(length))?.metadata()?.len();
    let all: f64 = spent.iter().sum();
    spent.sort_by(f64::total_cmp);
    println!(
        "{} pictures of {} x {}, {:.1} MB, drawn on {}",
        spent.len(),
        size.0,
        size.1,
        bytes as f64 / 1e6,
        context.name
    );
    println!(
        "packing one: {:.1} ms on average, 99 of 100 within {:.1} ms",
        all / spent.len() as f64,
        spent[spent.len() * 99 / 100]
    );
    Ok(())
}
