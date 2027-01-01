// SPDX-License-Identifier: GPL-3.0-or-later
//! Opens Vulkan on a PC and shows frames in a window.

use std::error::Error;
use std::ffi::CStr;
use std::slice;
use std::sync::Arc;

use ash::prelude::VkResult;
use ash::{Device, Entry, Instance, khr, vk};
use petrel_render::{Gpu, Renderer, SLOTS, Scene, Target, Text};
use petrel_shell::{Shell, WIDTH};
use winit::raw_window_handle::{HasDisplayHandle, HasWindowHandle};
use winit::window::Window;

/// A device with one queue, and a command buffer for each frame in progress.
pub struct Context {
    entry: Entry,
    instance: Instance,
    physical: vk::PhysicalDevice,
    pub device: Device,
    family: u32,
    pub queue: vk::Queue,
    pool: vk::CommandPool,
    commands: Vec<vk::CommandBuffer>,
    surface: vk::SurfaceKHR,
    pub name: String,
}

impl Context {
    pub fn new(window: Option<&Window>) -> Result<Self, Box<dyn Error>> {
        // SAFETY: the loader is the system's own. Handles are made in order and each belongs to the one
        // before. The window outlives the surface, because `Surface` keeps both.
        unsafe {
            let entry = Entry::load()?;
            let app = vk::ApplicationInfo::default()
                .application_name(c"PetrelOS")
                .api_version(vk::API_VERSION_1_3);
            let extensions = match window {
                Some(w) => ash_window::enumerate_required_extensions(w.display_handle()?.as_raw())?
                    .to_vec(),
                None => Vec::new(),
            };
            let info = vk::InstanceCreateInfo::default()
                .application_info(&app)
                .enabled_extension_names(&extensions);
            let instance = entry.create_instance(&info, None)?;
            let surface = match window {
                Some(w) => ash_window::create_surface(
                    &entry,
                    &instance,
                    w.display_handle()?.as_raw(),
                    w.window_handle()?.as_raw(),
                    None,
                )?,
                None => vk::SurfaceKHR::null(),
            };
            let surfaces = khr::surface::Instance::new(&entry, &instance);
            // The integrated GPU is closer to a phone's than a separate card is.
            let mut found: Option<(u32, vk::PhysicalDevice, u32, String)> = None;
            for physical in instance.enumerate_physical_devices()? {
                let about = instance.get_physical_device_properties(physical);
                let families = instance.get_physical_device_queue_family_properties(physical);
                for (i, family) in families.iter().enumerate() {
                    let shows = surface == vk::SurfaceKHR::null()
                        || surfaces
                            .get_physical_device_surface_support(physical, i as u32, surface)?;
                    if about.api_version < vk::API_VERSION_1_3
                        || !family.queue_flags.contains(vk::QueueFlags::GRAPHICS)
                        || !shows
                    {
                        continue;
                    }
                    let rank = match about.device_type {
                        vk::PhysicalDeviceType::INTEGRATED_GPU => 0,
                        vk::PhysicalDeviceType::DISCRETE_GPU => 1,
                        _ => 2,
                    };
                    let name = about.device_name_as_c_str()?.to_string_lossy().into_owned();
                    if found.as_ref().is_none_or(|(best, ..)| rank < *best) {
                        found = Some((rank, physical, i as u32, name));
                    }
                }
            }
            let (_, physical, family, name) = found.ok_or("no GPU with Vulkan 1.3")?;
            let mut modern = petrel_render::features();
            let queues = vk::DeviceQueueCreateInfo::default()
                .queue_family_index(family)
                .queue_priorities(&[1.0]);
            let swapchain: &CStr = khr::swapchain::NAME;
            let names = [swapchain.as_ptr()];
            let info = vk::DeviceCreateInfo::default()
                .queue_create_infos(slice::from_ref(&queues))
                .enabled_extension_names(if window.is_some() { &names } else { &[] })
                .push_next(&mut modern);
            let device = instance.create_device(physical, &info, None)?;
            let queue = device.get_device_queue(family, 0);
            let pool = device.create_command_pool(
                &vk::CommandPoolCreateInfo::default()
                    .queue_family_index(family)
                    .flags(vk::CommandPoolCreateFlags::RESET_COMMAND_BUFFER),
                None,
            )?;
            let commands = device.allocate_command_buffers(
                &vk::CommandBufferAllocateInfo::default()
                    .command_pool(pool)
                    .command_buffer_count(SLOTS as u32),
            )?;
            Ok(Self {
                entry,
                instance,
                physical,
                device,
                family,
                queue,
                pool,
                commands,
                surface,
                name,
            })
        }
    }

    pub fn gpu(&self) -> Gpu<'_> {
        Gpu {
            instance: &self.instance,
            physical: self.physical,
            device: &self.device,
            family: self.family,
        }
    }

    /// Starts a frame's commands.
    ///
    /// # Safety
    /// The GPU must be done with the last frame in this slot.
    pub unsafe fn begin(&self, slot: usize) -> VkResult<vk::CommandBuffer> {
        let commands = self.commands[slot];
        // SAFETY: the caller promises that the buffer is not in use.
        unsafe {
            self.device
                .reset_command_buffer(commands, vk::CommandBufferResetFlags::empty())?;
            let once = vk::CommandBufferBeginInfo::default()
                .flags(vk::CommandBufferUsageFlags::ONE_TIME_SUBMIT);
            self.device.begin_command_buffer(commands, &once)?;
        }
        Ok(commands)
    }

    /// # Safety
    /// `needs` must come from this device.
    pub unsafe fn allocate(
        &self,
        needs: vk::MemoryRequirements,
        flags: vk::MemoryPropertyFlags,
    ) -> VkResult<vk::DeviceMemory> {
        // SAFETY: the type is one the device lists, and the size is what it asked for.
        unsafe {
            let memory = self
                .instance
                .get_physical_device_memory_properties(self.physical);
            let kind = (0..memory.memory_type_count)
                .find(|&i| {
                    needs.memory_type_bits & (1 << i) != 0
                        && memory.memory_types[i as usize]
                            .property_flags
                            .contains(flags)
                })
                .ok_or(vk::Result::ERROR_FEATURE_NOT_PRESENT)?;
            let info = vk::MemoryAllocateInfo::default()
                .allocation_size(needs.size)
                .memory_type_index(kind);
            self.device.allocate_memory(&info, None)
        }
    }
}

impl Drop for Context {
    fn drop(&mut self) {
        // SAFETY: everything made from the device is gone by now, and nothing is in progress.
        unsafe {
            let _ = self.device.device_wait_idle();
            self.device.destroy_command_pool(self.pool, None);
            self.device.destroy_device(None);
            if self.surface != vk::SurfaceKHR::null() {
                khr::surface::Instance::new(&self.entry, &self.instance)
                    .destroy_surface(self.surface, None);
            }
            self.instance.destroy_instance(None);
        }
    }
}

/// A picture to draw on and to copy from, its memory and its view.
///
/// # Safety
/// The caller destroys all three before the context is gone, once the GPU is done with them.
pub unsafe fn canvas(
    context: &Context,
    (width, height): (u32, u32),
    format: vk::Format,
) -> VkResult<(vk::Image, vk::DeviceMemory, vk::ImageView)> {
    let device = &context.device;
    let info = vk::ImageCreateInfo::default()
        .image_type(vk::ImageType::TYPE_2D)
        .format(format)
        .extent(vk::Extent3D {
            width,
            height,
            depth: 1,
        })
        .mip_levels(1)
        .array_layers(1)
        .samples(vk::SampleCountFlags::TYPE_1)
        .usage(vk::ImageUsageFlags::COLOR_ATTACHMENT | vk::ImageUsageFlags::TRANSFER_SRC);
    // SAFETY: the memory fits the picture and is bound once.
    unsafe {
        let image = device.create_image(&info, None)?;
        let needs = device.get_image_memory_requirements(image);
        let memory = context.allocate(needs, vk::MemoryPropertyFlags::DEVICE_LOCAL)?;
        device.bind_image_memory(image, memory, 0)?;
        let info = vk::ImageViewCreateInfo::default()
            .image(image)
            .view_type(vk::ImageViewType::TYPE_2D)
            .format(format)
            .subresource_range(vk::ImageSubresourceRange {
                aspect_mask: vk::ImageAspectFlags::COLOR,
                base_mip_level: 0,
                level_count: 1,
                base_array_layer: 0,
                layer_count: 1,
            });
        let view = device.create_image_view(&info, None)?;
        Ok((image, memory, view))
    }
}

/// Memory that the GPU writes a picture into and the CPU reads.
///
/// # Safety
/// The caller destroys the buffer and frees the memory before the context goes.
pub unsafe fn host_buffer(
    context: &Context,
    size: u64,
) -> VkResult<(vk::Buffer, vk::DeviceMemory, *const u8)> {
    let device = &context.device;
    let plain = vk::MemoryPropertyFlags::HOST_VISIBLE | vk::MemoryPropertyFlags::HOST_COHERENT;
    // SAFETY: the memory fits the buffer and is bound once.
    unsafe {
        let info = vk::BufferCreateInfo::default()
            .size(size)
            .usage(vk::BufferUsageFlags::TRANSFER_DST);
        let buffer = device.create_buffer(&info, None)?;
        let needs = device.get_buffer_memory_requirements(buffer);
        // Reading is much faster from cached memory, where there is any.
        let memory = context
            .allocate(needs, plain | vk::MemoryPropertyFlags::HOST_CACHED)
            .or_else(|_| context.allocate(needs, plain))?;
        device.bind_buffer_memory(buffer, memory, 0)?;
        let map = device.map_memory(memory, 0, vk::WHOLE_SIZE, vk::MemoryMapFlags::empty())?;
        Ok((buffer, memory, map.cast_const().cast()))
    }
}

struct Chain {
    handle: vk::SwapchainKHR,
    size: vk::Extent2D,
    /// Each image, its view, and the signal that it is drawn.
    images: Vec<(vk::Image, vk::ImageView, vk::Semaphore)>,
    renderer: Renderer,
}

/// Shows the shell in a window.
pub struct Surface {
    chain: Option<Chain>,
    swapchains: khr::swapchain::Device,
    fences: Vec<vk::Fence>,
    acquired: Vec<vk::Semaphore>,
    slot: usize,
    text: Text,
    scene: Scene,
    context: Context,
    _window: Arc<Window>,
}

impl Surface {
    pub fn new(window: Arc<Window>) -> Result<Self, Box<dyn Error>> {
        let context = Context::new(Some(&window))?;
        println!("drawing with {}", context.name);
        let swapchains = khr::swapchain::Device::new(&context.instance, &context.device);
        let signaled = vk::FenceCreateInfo::default().flags(vk::FenceCreateFlags::SIGNALED);
        let (mut fences, mut acquired) = (Vec::new(), Vec::new());
        for _ in 0..SLOTS {
            // SAFETY: the device is valid.
            unsafe {
                fences.push(context.device.create_fence(&signaled, None)?);
                acquired.push(context.device.create_semaphore(&Default::default(), None)?);
            }
        }
        Ok(Self {
            chain: None,
            swapchains,
            fences,
            acquired,
            slot: 0,
            text: Text::new(),
            scene: Scene::default(),
            context,
            _window: window,
        })
    }

    fn make_chain(&mut self, (width, height): (u32, u32)) -> Result<Chain, Box<dyn Error>> {
        let context = &self.context;
        let surfaces = khr::surface::Instance::new(&context.entry, &context.instance);
        // SAFETY: the surface and the device are valid, and the old chain is gone.
        unsafe {
            let limits = surfaces
                .get_physical_device_surface_capabilities(context.physical, context.surface)?;
            let formats =
                surfaces.get_physical_device_surface_formats(context.physical, context.surface)?;
            let format = formats
                .iter()
                .find(|f| f.format == vk::Format::B8G8R8A8_UNORM)
                .or_else(|| {
                    formats
                        .iter()
                        .find(|f| f.format == vk::Format::R8G8B8A8_UNORM)
                })
                .ok_or("the window has no plain 8 bit format")?;
            let size = vk::Extent2D {
                width: width.clamp(limits.min_image_extent.width, limits.max_image_extent.width),
                height: height.clamp(
                    limits.min_image_extent.height,
                    limits.max_image_extent.height,
                ),
            };
            let most = if limits.max_image_count == 0 {
                u32::MAX
            } else {
                limits.max_image_count
            };
            let info = vk::SwapchainCreateInfoKHR::default()
                .surface(context.surface)
                .min_image_count((limits.min_image_count + 1).min(most))
                .image_format(format.format)
                .image_color_space(format.color_space)
                .image_extent(size)
                .image_array_layers(1)
                .image_usage(vk::ImageUsageFlags::COLOR_ATTACHMENT)
                .pre_transform(limits.current_transform)
                .composite_alpha(vk::CompositeAlphaFlagsKHR::OPAQUE)
                .present_mode(vk::PresentModeKHR::FIFO)
                .clipped(true);
            let handle = self.swapchains.create_swapchain(&info, None)?;
            let mut images = Vec::new();
            for image in self.swapchains.get_swapchain_images(handle)? {
                let info = vk::ImageViewCreateInfo::default()
                    .image(image)
                    .view_type(vk::ImageViewType::TYPE_2D)
                    .format(format.format)
                    .subresource_range(vk::ImageSubresourceRange {
                        aspect_mask: vk::ImageAspectFlags::COLOR,
                        base_mip_level: 0,
                        level_count: 1,
                        base_array_layer: 0,
                        layer_count: 1,
                    });
                let view = context.device.create_image_view(&info, None)?;
                let drawn = context.device.create_semaphore(&Default::default(), None)?;
                images.push((image, view, drawn));
            }
            let density = size.width as f32 / WIDTH;
            let gpu = context.gpu();
            // A new renderer starts without an atlas, so the text is drawn again too.
            self.text = Text::new();
            Shell::rehearse(&mut self.text, (size.width, size.height));
            let renderer = Renderer::new(&gpu, (size.width, size.height), density, format.format)?;
            Ok(Chain {
                handle,
                size,
                images,
                renderer,
            })
        }
    }

    fn drop_chain(&mut self) {
        if let Some(chain) = self.chain.take() {
            // SAFETY: after waiting, nothing uses the chain. The renderer goes first.
            unsafe {
                let _ = self.context.device.device_wait_idle();
                drop(chain.renderer);
                for (_, view, drawn) in chain.images {
                    self.context.device.destroy_image_view(view, None);
                    self.context.device.destroy_semaphore(drawn, None);
                }
                self.swapchains.destroy_swapchain(chain.handle, None);
            }
        }
    }

    /// Moves the shell on by `dt` seconds and shows it. Returns whether there is more to come.
    pub fn draw(
        &mut self,
        size: (u32, u32),
        shell: &mut Shell,
        dt: f64,
    ) -> Result<bool, Box<dyn Error>> {
        if size.0 == 0 || size.1 == 0 {
            return Ok(false);
        }
        // A second try is enough after the window changed its size.
        for _ in 0..2 {
            let fits = |c: &Chain| (c.size.width, c.size.height) == size;
            if !self.chain.as_ref().is_some_and(fits) {
                self.drop_chain();
                self.chain = Some(self.make_chain(size)?);
            }
            if let Some(moving) = self.try_draw(shell, dt)? {
                return Ok(moving);
            }
            self.drop_chain();
        }
        Ok(true)
    }

    /// Returns nothing if the swapchain has to be made again.
    fn try_draw(&mut self, shell: &mut Shell, dt: f64) -> Result<Option<bool>, Box<dyn Error>> {
        let chain = self.chain.as_mut().ok_or("no swapchain")?;
        let device = &self.context.device;
        let slot = self.slot;
        // SAFETY: the fence shows that the last frame in this slot is done, so its commands and buffers
        // are free. The semaphores follow the order of acquiring, drawing and presenting.
        unsafe {
            device.wait_for_fences(&[self.fences[slot]], true, u64::MAX)?;
            let next = self.swapchains.acquire_next_image(
                chain.handle,
                u64::MAX,
                self.acquired[slot],
                vk::Fence::null(),
            );
            let index = match next {
                Ok((index, _)) => index,
                Err(vk::Result::ERROR_OUT_OF_DATE_KHR) => return Ok(None),
                Err(error) => return Err(error.into()),
            };
            device.reset_fences(&[self.fences[slot]])?;
            let (image, view, drawn) = chain.images[index as usize];
            let moving = shell.frame(
                dt,
                &mut self.scene,
                &mut self.text,
                (chain.size.width, chain.size.height),
            );
            let commands = self.context.begin(slot)?;
            let target = Target {
                image,
                view,
                layout: vk::ImageLayout::PRESENT_SRC_KHR,
            };
            chain
                .renderer
                .record(commands, slot, &self.scene, &mut self.text, &target);
            device.end_command_buffer(commands)?;
            let wait = vk::SemaphoreSubmitInfo::default()
                .semaphore(self.acquired[slot])
                .stage_mask(vk::PipelineStageFlags2::ALL_COMMANDS);
            let signal = vk::SemaphoreSubmitInfo::default()
                .semaphore(drawn)
                .stage_mask(vk::PipelineStageFlags2::ALL_COMMANDS);
            let run = vk::CommandBufferSubmitInfo::default().command_buffer(commands);
            let submit = vk::SubmitInfo2::default()
                .wait_semaphore_infos(slice::from_ref(&wait))
                .signal_semaphore_infos(slice::from_ref(&signal))
                .command_buffer_infos(slice::from_ref(&run));
            device.queue_submit2(self.context.queue, &[submit], self.fences[slot])?;
            let present = vk::PresentInfoKHR::default()
                .wait_semaphores(slice::from_ref(&drawn))
                .swapchains(slice::from_ref(&chain.handle))
                .image_indices(slice::from_ref(&index));
            self.slot = (slot + 1) % SLOTS;
            match self.swapchains.queue_present(self.context.queue, &present) {
                Ok(_) => Ok(Some(moving)),
                Err(vk::Result::ERROR_OUT_OF_DATE_KHR) => Ok(None),
                Err(error) => Err(error.into()),
            }
        }
    }
}

impl Drop for Surface {
    fn drop(&mut self) {
        self.drop_chain();
        // SAFETY: dropping the chain waited for the device, and the context is still there.
        unsafe {
            let _ = self.context.device.device_wait_idle();
            for fence in &self.fences {
                self.context.device.destroy_fence(*fence, None);
            }
            for semaphore in &self.acquired {
                self.context.device.destroy_semaphore(*semaphore, None);
            }
        }
    }
}
