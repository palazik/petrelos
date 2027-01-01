// SPDX-License-Identifier: GPL-3.0-or-later
//! Draws the shell into pictures for the display.

use std::os::fd::OwnedFd;
use std::sync::Arc;
use std::time::Duration;

use ash::vk;
use petrel_gpu::{Error, Gpu, Result, Semaphore, SharedImage, Step, Timeline};
use petrel_render::{Renderer, SLOTS, Scene, Target, Text};
use petrel_shell::{Shell, WIDTH};

use crate::film::Films;

const LIMIT: Duration = Duration::from_secs(5);

struct Slot {
    commands: vk::CommandBuffer,
    done: Semaphore,
    /// What the timeline reaches when the GPU is done with it.
    value: u64,
}

pub struct Painter<'a> {
    gpu: &'a Gpu,
    /// `None` only while it is dropped.
    renderer: Option<Renderer>,
    scene: Scene,
    text: Text,
    size: (u32, u32),
    pool: vk::CommandPool,
    slots: Vec<Slot>,
    timeline: Arc<Timeline>,
    submitted: u64,
    gpu_time: Option<f32>,
}

impl<'a> Painter<'a> {
    pub fn new(gpu: &'a Gpu, size: (u32, u32)) -> Result<Self> {
        let device = gpu.device();
        let access = petrel_render::Gpu {
            instance: gpu.instance(),
            physical: gpu.physical_device(),
            device,
            family: gpu.queue_family(),
        };
        let format = petrel_gpu::Format::Xrgb8888.vulkan();
        let density = size.0 as f32 / WIDTH;
        let renderer = Renderer::new(&access, size, density, format).step("the renderer")?;
        // SAFETY: the device is open for as long as `gpu` is borrowed.
        let (pool, commands) = unsafe {
            let info = vk::CommandPoolCreateInfo::default()
                .queue_family_index(gpu.queue_family())
                .flags(vk::CommandPoolCreateFlags::RESET_COMMAND_BUFFER);
            let pool = device
                .create_command_pool(&info, None)
                .step("vkCreateCommandPool")?;
            let info = vk::CommandBufferAllocateInfo::default()
                .command_pool(pool)
                .command_buffer_count(SLOTS as u32);
            let commands = device
                .allocate_command_buffers(&info)
                .step("vkAllocateCommandBuffers")?;
            (pool, commands)
        };
        let slots = commands
            .into_iter()
            .map(|commands| {
                Ok(Slot {
                    commands,
                    done: gpu.semaphore()?,
                    value: 0,
                })
            })
            .collect::<Result<_>>()?;
        let mut text = Text::new();
        Shell::rehearse(&mut text, size);
        Ok(Self {
            gpu,
            renderer: Some(renderer),
            scene: Scene::default(),
            text,
            size,
            pool,
            slots,
            timeline: Arc::new(gpu.timeline()?),
            submitted: 0,
            gpu_time: None,
        })
    }

    fn wait(&self, value: u64) -> Result<()> {
        if self.timeline.wait(value, LIMIT)? {
            return Ok(());
        }
        let text = format!("the GPU did not finish frame {value} in {LIMIT:?}");
        Err(Error::new("wait for the GPU", text))
    }

    /// It reaches the number of a frame when the GPU is done with it.
    pub fn timeline(&self) -> &Arc<Timeline> {
        &self.timeline
    }

    /// Waits for the newest frame.
    pub fn finish(&self) -> Result<()> {
        self.wait(self.submitted)
    }

    /// The GPU's time for the frame before last, in milliseconds.
    pub fn gpu_time(&self) -> Option<f32> {
        self.gpu_time
    }

    /// Starts drawing. The picture must not be on the screen. With `fence`, returns a sync file that
    /// tells when it is finished, or `None` if it is already. Moves the shell on by `dt` seconds first, and
    /// also returns whether there is more to come.
    /// The frame is in the film too, if there is one.
    pub fn draw(
        &mut self,
        picture: &SharedImage,
        shell: &mut Shell,
        dt: f64,
        fence: bool,
        films: &mut Films,
    ) -> Result<(Option<OwnedFd>, bool)> {
        let slot = self.submitted as usize % SLOTS;
        self.wait(self.slots[slot].value)?;
        let device = self.gpu.device();
        let renderer = self.renderer.as_mut().expect("only gone after the drop");
        self.gpu_time = renderer.gpu_time(slot);
        let moving = shell.frame(dt, &mut self.scene, &mut self.text, self.size);
        let target = Target {
            image: picture.raw(),
            view: picture.view(),
            layout: vk::ImageLayout::COLOR_ATTACHMENT_OPTIMAL,
        };
        let copy = films.next(dt);
        let used = &mut self.slots[slot];
        let once = vk::CommandBufferBeginInfo::default()
            .flags(vk::CommandBufferUsageFlags::ONE_TIME_SUBMIT);
        // SAFETY: the GPU is done with this slot. What the commands use lives until the painter goes,
        // which waits for the GPU first, and the caller keeps the picture for longer than that.
        unsafe {
            device
                .begin_command_buffer(used.commands, &once)
                .step("vkBeginCommandBuffer")?;
            renderer.record(used.commands, slot, &self.scene, &mut self.text, &target);
            if let Some(copy) = &copy {
                copy.record(used.commands, picture.raw());
            }
            picture.finish_drawing(used.commands);
            device
                .end_command_buffer(used.commands)
                .step("vkEndCommandBuffer")?;
        }
        self.submitted += 1;
        used.value = self.submitted;
        let signal = |semaphore, value| {
            vk::SemaphoreSubmitInfo::default()
                .semaphore(semaphore)
                .value(value)
                .stage_mask(vk::PipelineStageFlags2::ALL_COMMANDS)
        };
        let signals = [
            signal(self.timeline.raw(), self.submitted),
            signal(used.done.raw(), 0),
        ];
        let commands = [vk::CommandBufferSubmitInfo::default().command_buffer(used.commands)];
        let submit = [vk::SubmitInfo2::default()
            .command_buffer_infos(&commands)
            .signal_semaphore_infos(&signals[..if fence { 2 } else { 1 }])];
        // SAFETY: the queue is locked, and the commands are complete.
        unsafe { device.queue_submit2(*self.gpu.queue(), &submit, vk::Fence::null()) }
            .step("vkQueueSubmit2")?;
        if let Some(copy) = copy {
            films.sent(copy, self.submitted);
        }
        if !fence {
            return Ok((None, moving));
        }
        // SAFETY: the work above signals the semaphore, and nothing else waits for it.
        let fence = unsafe { used.done.export_sync_file() }?;
        Ok((fence, moving))
    }
}

impl Drop for Painter<'_> {
    fn drop(&mut self) {
        // The renderer waits until the GPU has nothing left to do.
        drop(self.renderer.take());
        // SAFETY: nothing uses the commands any more.
        unsafe { self.gpu.device().destroy_command_pool(self.pool, None) };
    }
}
