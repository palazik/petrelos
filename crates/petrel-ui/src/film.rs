// SPDX-License-Identifier: GPL-3.0-or-later
//! Films of the screen. The GPU copies a picture, made small, at the end of a frame that is drawn
//! anyway. A thread of its own waits for it, packs it and writes the file.
//!
//! The screen goes first. The thread that draws never waits here: if the film is behind, pictures are
//! missing in the film. The last one of a movement is not among those, because it stays.

use std::path::PathBuf;
use std::sync::Arc;
use std::sync::mpsc::{Receiver, RecvTimeoutError, Sender, channel};
use std::thread::{self, JoinHandle};
use std::time::{Duration, Instant};

use ash::vk;
use petrel_files::FilmFile;
use petrel_gpu::{Error, Format, Gpu, HostBuffer, Result, Step, Timeline};
use petrel_record::{Movie, Order};
use petrel_render::Smaller;
use petrel_shell::{Filming, Shell};

/// So many pictures can be on their way.
const BUFFERS: usize = 3;
/// Pictures in a second, at most, and how much earlier than that one may come.
const RATE: f64 = 60.0;
const EARLY: f64 = 0.002;
/// A film does not become larger than this, because it is in memory.
const MOST: u64 = 1_000_000_000;
/// It ends when less than 2 GB are free. Half of one is not counted as room in the first place.
const ROOM: u64 = 1_500_000_000;
/// After this time without a new picture, the last one is made as good as it can be.
const CALM: Duration = Duration::from_millis(250);
const LIMIT: Duration = Duration::from_secs(5);

/// What makes the small pictures. It goes before the GPU does.
struct Kit {
    smaller: Smaller,
    _gpu: Gpu,
}

enum Task {
    Picture {
        buffer: HostBuffer,
        /// What the timeline reaches once it is there.
        value: u64,
        at: Duration,
    },
    End(Duration),
}

/// The file, or why there is none, and why it ended by itself.
type Over = (std::result::Result<PathBuf, String>, Option<&'static str>);

struct Running {
    /// None until the thread has made it.
    kit: Option<Arc<Kit>>,
    kits: Receiver<Arc<Kit>>,
    spare: Vec<HostBuffer>,
    returned: Receiver<HostBuffer>,
    tasks: Sender<Task>,
    clock: Clock,
    /// When the last picture was taken.
    last: Option<f64>,
    /// The screen shows something that is not in the film yet.
    owes: bool,
    /// The shell knows that it runs.
    told: bool,
}

/// A picture that is copied in this frame.
pub struct Copy {
    kit: Arc<Kit>,
    buffer: HostBuffer,
    at: f64,
}

pub struct Films {
    began: Instant,
    running: Option<Running>,
    thread: Option<JoinHandle<()>>,
    tell: Sender<Over>,
    news: Receiver<Over>,
}

/// The time in the film. While something moves it goes by the steps of the movement, so that a frame
/// that was drawn a little late does not show.
#[derive(Default)]
struct Clock(f64);

impl Clock {
    fn step(&mut self, dt: f64, now: f64) -> f64 {
        let next = self.0 + dt;
        self.0 = if (next - now).abs() < 0.04 {
            next
        } else {
            now.max(self.0)
        };
        self.0
    }
}

impl Films {
    pub fn new() -> Self {
        let (tell, news) = channel();
        Self {
            began: Instant::now(),
            running: None,
            thread: None,
            tell,
            news,
        }
    }

    /// Begins and ends as the shell wants, and tells it what came of it. True if the picture changes.
    pub fn exchange(
        &mut self,
        shell: &mut Shell,
        gpu: &Gpu,
        timeline: &Arc<Timeline>,
        size: (u32, u32),
    ) -> bool {
        let mut new = false;
        // Asked before the news are read, so that they cannot be about the film before.
        let free = self.thread.as_ref().is_none_or(JoinHandle::is_finished);
        while let Ok((result, why)) = self.news.try_recv() {
            match &result {
                Ok(path) => println!("recording: {}", path.display()),
                Err(error) => println!("no recording: {error}"),
            }
            self.running = None;
            shell.film_over(result, why);
            new = true;
        }
        match (shell.filming(), &mut self.running) {
            (Some(how), None) if free => {
                self.start("/".into(), shell.film_name(), (gpu, timeline), size, how);
            }
            (None, Some(_)) => self.stop(),
            (_, Some(running)) if running.last.is_some() && !running.told => {
                running.told = true;
                shell.film_runs();
                new = true;
            }
            _ => {}
        }
        new
    }

    fn start(
        &mut self,
        root: PathBuf,
        name: String,
        (gpu, timeline): (&Gpu, &Arc<Timeline>),
        size: (u32, u32),
        how: Filming,
    ) {
        let (give, kits) = channel();
        let (back, returned) = channel();
        let (tasks, todo) = channel();
        let (gpu, timeline) = (gpu.clone(), Arc::clone(timeline));
        let (tell, began) = (self.tell.clone(), self.began);
        let small = if how.full {
            (size.0 & !1, size.1 & !1)
        } else {
            (size.0 / 4 * 2, size.1 / 4 * 2)
        };
        let threads = if how.full { 6 } else { 4 };
        let work = move || {
            let kit = prepare(gpu, size, small, &back);
            let over = match &kit {
                Ok(kit) => {
                    let _ = give.send(Arc::clone(kit));
                    let pictures = (&todo, &back);
                    film(root, &name, small, threads, pictures, &timeline, began)
                }
                Err(error) => (Err(error.to_string()), None),
            };
            let _ = tell.send(over);
            // The GPU may still write to what is on its way here. This ends once nobody films any more.
            for task in todo {
                if let Task::Picture { buffer, value, .. } = task {
                    take(&timeline, buffer, value).ok();
                }
            }
            drop(kit);
        };
        match thread::Builder::new().name("film".into()).spawn(work) {
            Ok(thread) => self.thread = Some(thread),
            Err(error) => {
                let _ = self.tell.send((Err(error.to_string()), None));
            }
        }
        self.running = Some(Running {
            kit: None,
            kits,
            spare: Vec::new(),
            returned,
            tasks,
            clock: Clock::default(),
            last: None,
            owes: true,
            told: false,
        });
    }

    fn stop(&mut self) {
        if let Some(running) = self.running.take() {
            let _ = running.tasks.send(Task::End(self.began.elapsed()));
        }
    }

    /// Ends the film, and waits until its file is whole. For when the screen goes off.
    pub fn end(&mut self, shell: &mut Shell) {
        self.stop();
        shell.end_film();
        if let Some(thread) = self.thread.take() {
            let _ = thread.join();
        }
        while let Ok((result, why)) = self.news.try_recv() {
            shell.film_over(result, why);
        }
    }

    /// A picture has to be drawn for the film alone, because the last one is not in it.
    pub fn owes(&mut self) -> bool {
        let now = self.began.elapsed().as_secs_f64();
        let running = self.running.as_mut();
        running.is_some_and(|running| running.owes && running.is_ready(now))
    }

    /// Whether `owes` wants to be asked again soon.
    pub fn is_waiting(&self) -> bool {
        self.running.as_ref().is_some_and(|running| running.owes)
    }

    /// What to copy the next frame with, if it shall be in the film. `dt` is how far everything moves
    /// in it, in seconds.
    pub fn next(&mut self, dt: f64) -> Option<Copy> {
        let running = self.running.as_mut()?;
        let now = self.began.elapsed().as_secs_f64();
        let at = running.clock.step(dt, now);
        running.owes = true;
        if !running.is_ready(at) {
            return None;
        }
        Some(Copy {
            kit: Arc::clone(running.kit.as_ref()?),
            buffer: running.spare.pop()?,
            at,
        })
    }

    /// The GPU has the commands of that frame, and its timeline reaches `value` after them.
    pub fn sent(&mut self, copy: Copy, value: u64) {
        if let Some(running) = &mut self.running {
            running.last = Some(copy.at);
            running.owes = false;
            // If the thread is gone, it told why.
            let _ = running.tasks.send(Task::Picture {
                buffer: copy.buffer,
                value,
                at: Duration::from_secs_f64(copy.at),
            });
        }
    }
}

impl Running {
    /// Whether the next picture can be taken, and it is time for it.
    fn is_ready(&mut self, now: f64) -> bool {
        if self.kit.is_none() {
            self.kit = self.kits.try_recv().ok();
        }
        self.spare.extend(self.returned.try_iter());
        let due = self.last.is_none_or(|last| now - last > 1.0 / RATE - EARLY);
        due && self.kit.is_some() && !self.spare.is_empty()
    }
}

impl Copy {
    /// # Safety
    /// `commands` must be recording, outside of rendering. The picture must be one of the screen's,
    /// just drawn and ready to be drawn into.
    pub unsafe fn record(&self, commands: vk::CommandBuffer, picture: vk::Image) {
        let layout = vk::ImageLayout::COLOR_ATTACHMENT_OPTIMAL;
        // SAFETY: passed on to the caller. The buffer was made for this, and it and the kit go to the
        // thread that waits for the GPU before it reads or frees them.
        unsafe {
            self.kit
                .smaller
                .record(commands, picture, layout, self.buffer.raw());
        }
    }
}

/// Makes what the GPU needs, so that the thread that draws does not have to.
fn prepare(
    gpu: Gpu,
    size: (u32, u32),
    small: (u32, u32),
    back: &Sender<HostBuffer>,
) -> Result<Arc<Kit>> {
    let access = petrel_render::Gpu {
        instance: gpu.instance(),
        physical: gpu.physical_device(),
        device: gpu.device(),
        family: gpu.queue_family(),
    };
    let format = Format::Xrgb8888.vulkan();
    let smaller = Smaller::new(&access, size, small, format).step("the small picture")?;
    let usage = vk::BufferUsageFlags::TRANSFER_DST;
    for _ in 0..BUFFERS {
        let _ = back.send(gpu.host_buffer(smaller.bytes(), usage, true)?);
    }
    Ok(Arc::new(Kit { smaller, _gpu: gpu }))
}

/// Waits until the GPU has filled a buffer.
fn take(timeline: &Timeline, buffer: HostBuffer, value: u64) -> Result<HostBuffer> {
    let error = match timeline.wait(value, LIMIT) {
        Ok(true) => return Ok(buffer),
        Ok(false) => Error::new("wait for a small picture", "the GPU took too long"),
        Err(error) => error,
    };
    // Nobody knows when the GPU is done with it, so it can never go.
    std::mem::forget(buffer);
    Err(error)
}

fn film(
    root: PathBuf,
    name: &str,
    size: (u32, u32),
    threads: usize,
    (todo, back): (&Receiver<Task>, &Sender<HostBuffer>),
    timeline: &Timeline,
    began: Instant,
) -> Over {
    // The threads that share the work are like this one: drawing goes before them.
    let _ = rustix::process::setpriority_process(Some(rustix::thread::gettid()), 5);
    let (file, out) = match FilmFile::begin(root, name) {
        Ok(begun) => begun,
        Err(why) => return (Err(why), None),
    };
    if file.room() < ROOM {
        file.remove();
        let why = "There is too little free memory";
        return (Err(why.to_owned()), None);
    }
    let mut asked = Instant::now();
    let mut count = 0_u32;
    let work = || -> std::result::Result<Option<&'static str>, Box<dyn std::error::Error>> {
        let mut movie = Movie::new(out, size, Order::Bgra, threads)?;
        let mut why = None;
        let end = loop {
            match todo.recv_timeout(CALM) {
                Ok(Task::Picture { buffer, value, at }) => {
                    let mut buffer = take(timeline, buffer, value)?;
                    movie.add(buffer.bytes(), at)?;
                    count += 1;
                    let _ = back.send(buffer);
                }
                Ok(Task::End(at)) => break at,
                Err(RecvTimeoutError::Timeout) if movie.is_coarse() => {
                    movie.refine(began.elapsed())?;
                }
                Err(RecvTimeoutError::Timeout) => {}
                Err(RecvTimeoutError::Disconnected) => break began.elapsed(),
            }
            if movie.bytes() > MOST {
                why = Some("It reached 1 GB, the most there is room for");
            } else if asked.elapsed() > Duration::from_secs(1) {
                asked = Instant::now();
                if file.room() < ROOM {
                    why = Some("There is too little free memory");
                }
            }
            if why.is_some() {
                break began.elapsed();
            }
        };
        movie.finish(end)?;
        Ok(why)
    };
    let result = work();
    match result {
        _ if count == 0 => {
            file.remove();
            let why = result.err().map(|error| error.to_string());
            let why = why.unwrap_or_else(|| "It ended before it began".to_owned());
            (Err(why), None)
        }
        Ok(why) => (Ok(file.path()), why),
        // What is there can be played.
        Err(error) => {
            println!("recording: {error}");
            (
                Ok(file.path()),
                Some("Something went wrong, the end is missing"),
            )
        }
    }
}

#[cfg(test)]
mod tests;
