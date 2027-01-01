// SPDX-License-Identifier: GPL-3.0-or-later
//! The Vulkan side. All memory is set up once. A frame only writes its items and records commands.

use std::mem::size_of;
use std::ops::Range;
use std::slice;
use std::sync::Arc;

use ash::{Device, Instance, prelude::VkResult, vk};

use crate::paper::{Land, Paper};
use crate::plan::{HALF, Planner, QUARTER, Source};
use crate::scene::{Item, PLATE, Photo, Scene, Tone};
use crate::sheet::{HIGH, WIDE};
use crate::text::{ATLAS, TALL, Text};

/// How many frames can be in progress at once.
pub const SLOTS: usize = 2;
const MOST_ITEMS: usize = 16384;
/// Levels of blur, each half the size of the one before. The first is sharp.
const LEVELS: u32 = 7;
/// How many rows of a photo go to the GPU in one frame, so that no frame takes long.
const STRIP: u32 = 256;
const DEEP: vk::Format = vk::Format::A2B10G10R10_UNORM_PACK32;

/// What a device must have switched on. Every GPU with Vulkan 1.3 has these.
pub fn features() -> vk::PhysicalDeviceVulkan13Features<'static> {
    vk::PhysicalDeviceVulkan13Features::default()
        .dynamic_rendering(true)
        .synchronization2(true)
        .shader_demote_to_helper_invocation(true) // `discard`
}

/// The device to draw with. The caller owns it and keeps it until after the renderer is gone.
pub struct Gpu<'a> {
    pub instance: &'a Instance,
    pub physical: vk::PhysicalDevice,
    pub device: &'a Device,
    pub family: u32,
}

/// The image a frame ends up in.
pub struct Target {
    pub image: vk::Image,
    pub view: vk::ImageView,
    /// The layout it is left in.
    pub layout: vk::ImageLayout,
}

struct Buffer {
    buffer: vk::Buffer,
    memory: vk::DeviceMemory,
    map: *mut u8,
}

struct Picture {
    size: vk::Extent2D,
    image: vk::Image,
    memory: vk::DeviceMemory,
    all: vk::ImageView,
    levels: Vec<vk::ImageView>,
}

struct Slot {
    items: Buffer,
    atlas: Buffer,
    sheet: Buffer,
    /// Some rows of a photo.
    strip: Buffer,
    /// What is read by the items up to the front veil, from there on, by the photo, and by what is on
    /// the sheet.
    sets: [vk::DescriptorSet; 4],
}

#[repr(C)]
#[derive(Clone, Copy, bytemuck::Pod, bytemuck::Zeroable)]
struct Screen {
    size: [f32; 2],
    density: f32,
    pixel: f32,
    hole: [f32; 4],
    first: f32,
    zoom: f32,
    /// The shader's next numbers come in fours.
    room: [f32; 2],
    tone: [[f32; 4]; 3],
}

/// The part of a photo that is the wallpaper, as in photo.frag.
#[repr(C)]
#[derive(Clone, Copy, bytemuck::Pod, bytemuck::Zeroable)]
struct Crop {
    from: [f32; 2],
    size: [f32; 2],
    most: [f32; 2],
}

/// What the wallpaper shows.
#[derive(Clone, Copy, PartialEq)]
enum Ground {
    Paper(Paper),
    Photo(u64),
}

pub struct Renderer {
    device: Device,
    size: vk::Extent2D,
    density: f32,
    slots: Vec<Slot>,
    atlas: Picture,
    wallpaper: Picture,
    /// What is behind a veil, drawn small. It begins at half of the size, so its levels are one less.
    small: Picture,
    /// What each veil shows.
    softs: [Picture; 2],
    /// The last photo, which one it is, and how many of its rows are there.
    plate: Picture,
    photo: (u64, u32),
    /// Small coloured pictures.
    sheet: Picture,
    planner: Planner,
    /// Reads one level of the wallpaper or the small picture, to make the next.
    shrink_sets: [Vec<vk::DescriptorSet>; 2],
    /// Reads all levels of the small picture.
    soften_set: vk::DescriptorSet,
    pool: vk::DescriptorPool,
    samplers: vk::Sampler,
    item_set: vk::DescriptorSetLayout,
    shrink_set: vk::DescriptorSetLayout,
    item_layout: vk::PipelineLayout,
    full_layout: vk::PipelineLayout,
    items_out: vk::Pipeline,
    items_deep: vk::Pipeline,
    shrink: vk::Pipeline,
    soften: vk::Pipeline,
    paint_wallpaper: vk::Pipeline,
    paint_photo: vk::Pipeline,
    /// Reads the photo, to make a wallpaper of it.
    photo_set: vk::DescriptorSet,
    clock: vk::QueryPool,
    clock_period: f32,
    clock_used: [bool; SLOTS],
    started: bool,
    /// How often the wallpaper was painted.
    grounds: u64,
    /// What the wallpaper shows now.
    ground: Option<Ground>,
}

impl Renderer {
    /// `density` is the number of pixels per point.
    pub fn new(
        gpu: &Gpu,
        (width, height): (u32, u32),
        density: f32,
        format: vk::Format,
    ) -> VkResult<Self> {
        let device = gpu.device;
        let size = vk::Extent2D { width, height };
        // SAFETY: the caller keeps the device alive, and every handle used below was just made from it.
        unsafe {
            let memory = gpu
                .instance
                .get_physical_device_memory_properties(gpu.physical);
            let limits = gpu
                .instance
                .get_physical_device_properties(gpu.physical)
                .limits;
            let make = Maker { device, memory };
            let levels = LEVELS.min(32 - width.min(height).leading_zeros());
            let drawn = vk::ImageUsageFlags::COLOR_ATTACHMENT | vk::ImageUsageFlags::SAMPLED;
            let wallpaper = make.picture(size, levels, DEEP, drawn)?;
            let shrunk = |level: u32| vk::Extent2D {
                width: (width >> level).max(1),
                height: (height >> level).max(1),
            };
            let small = make.picture(shrunk(HALF), (levels - 1).max(1), DEEP, drawn)?;
            let soft = || make.picture(shrunk(QUARTER), 1, DEEP, drawn);
            let softs = [soft()?, soft()?];
            let square = vk::Extent2D {
                width: ATLAS,
                height: TALL,
            };
            let copied = vk::ImageUsageFlags::TRANSFER_DST | vk::ImageUsageFlags::SAMPLED;
            let atlas = make.picture(square, 1, vk::Format::R8_UNORM, copied)?;

            let square = vk::Extent2D {
                width: PLATE,
                height: PLATE,
            };
            let plate = make.picture(square, 1, vk::Format::R8G8B8A8_UNORM, copied)?;
            let square = vk::Extent2D {
                width: WIDE,
                height: HIGH,
            };
            let sheet = make.picture(square, 1, vk::Format::R8G8B8A8_UNORM, copied)?;
            let samplers = device.create_sampler(
                &vk::SamplerCreateInfo::default()
                    .mag_filter(vk::Filter::LINEAR)
                    .min_filter(vk::Filter::LINEAR)
                    .mipmap_mode(vk::SamplerMipmapMode::NEAREST)
                    .address_mode_u(vk::SamplerAddressMode::CLAMP_TO_EDGE)
                    .address_mode_v(vk::SamplerAddressMode::CLAMP_TO_EDGE)
                    .max_lod(vk::LOD_CLAMP_NONE),
                None,
            )?;
            let binding = |n, kind, stages| {
                vk::DescriptorSetLayoutBinding::default()
                    .binding(n)
                    .descriptor_type(kind)
                    .descriptor_count(1)
                    .stage_flags(stages)
            };
            let fragment = vk::ShaderStageFlags::FRAGMENT;
            let both = fragment | vk::ShaderStageFlags::VERTEX;
            let storage = vk::DescriptorType::STORAGE_BUFFER;
            let sampled = vk::DescriptorType::COMBINED_IMAGE_SAMPLER;
            let item_set = device.create_descriptor_set_layout(
                &vk::DescriptorSetLayoutCreateInfo::default().bindings(&[
                    binding(0, storage, both),
                    binding(1, sampled, fragment),
                    binding(2, sampled, fragment),
                    binding(3, sampled, fragment),
                ]),
                None,
            )?;
            let shrink_set = device.create_descriptor_set_layout(
                &vk::DescriptorSetLayoutCreateInfo::default()
                    .bindings(&[binding(0, sampled, fragment)]),
                None,
            )?;
            let push = vk::PushConstantRange::default()
                .stage_flags(both)
                .size(size_of::<Screen>() as u32);
            let item_layout = device.create_pipeline_layout(
                &vk::PipelineLayoutCreateInfo::default()
                    .set_layouts(slice::from_ref(&item_set))
                    .push_constant_ranges(slice::from_ref(&push)),
                None,
            )?;
            let push = vk::PushConstantRange::default()
                .stage_flags(fragment)
                .size(size_of::<Paper>() as u32);
            let full_layout = device.create_pipeline_layout(
                &vk::PipelineLayoutCreateInfo::default()
                    .set_layouts(slice::from_ref(&shrink_set))
                    .push_constant_ranges(slice::from_ref(&push)),
                None,
            )?;

            let item_vert = make.shader(include_bytes!("../shaders/item.vert.spv"))?;
            let item_frag = make.shader(include_bytes!("../shaders/item.frag.spv"))?;
            let full_vert = make.shader(include_bytes!("../shaders/full.vert.spv"))?;
            let shrink_frag = make.shader(include_bytes!("../shaders/shrink.frag.spv"))?;
            let soften_frag = make.shader(include_bytes!("../shaders/soften.frag.spv"))?;
            let paper_frag = make.shader(include_bytes!("../shaders/wallpaper.frag.spv"))?;
            let photo_frag = make.shader(include_bytes!("../shaders/photo.frag.spv"))?;
            let strip = vk::PrimitiveTopology::TRIANGLE_STRIP;
            let list = vk::PrimitiveTopology::TRIANGLE_LIST;
            let items_out = make.pipeline(item_layout, item_vert, item_frag, format, strip)?;
            let items_deep = make.pipeline(item_layout, item_vert, item_frag, DEEP, strip)?;
            let shrink = make.pipeline(full_layout, full_vert, shrink_frag, DEEP, list)?;
            let soften = make.pipeline(full_layout, full_vert, soften_frag, DEEP, list)?;
            let paint_wallpaper = make.pipeline(full_layout, full_vert, paper_frag, DEEP, list)?;
            let paint_photo = make.pipeline(full_layout, full_vert, photo_frag, DEEP, list)?;
            for shader in [
                photo_frag,
                item_vert,
                item_frag,
                full_vert,
                shrink_frag,
                soften_frag,
                paper_frag,
            ] {
                device.destroy_shader_module(shader, None);
            }

            let pictures = [&wallpaper, &small];
            let shrinks: u32 = pictures.map(|p| p.levels.len() as u32 - 1).iter().sum();
            let per_layer = 4 * SLOTS as u32;
            let pool = device.create_descriptor_pool(
                &vk::DescriptorPoolCreateInfo::default()
                    .max_sets(per_layer + shrinks + 2)
                    .pool_sizes(&[
                        vk::DescriptorPoolSize {
                            ty: storage,
                            descriptor_count: per_layer,
                        },
                        vk::DescriptorPoolSize {
                            ty: sampled,
                            descriptor_count: per_layer * 3 + shrinks + 2,
                        },
                    ]),
                None,
            )?;
            let set = |layout: vk::DescriptorSetLayout| -> VkResult<vk::DescriptorSet> {
                let info = vk::DescriptorSetAllocateInfo::default()
                    .descriptor_pool(pool)
                    .set_layouts(slice::from_ref(&layout));
                Ok(device.allocate_descriptor_sets(&info)?[0])
            };
            let show = |set, at, view| {
                let image = vk::DescriptorImageInfo {
                    sampler: samplers,
                    image_view: view,
                    image_layout: vk::ImageLayout::SHADER_READ_ONLY_OPTIMAL,
                };
                let write = vk::WriteDescriptorSet::default()
                    .dst_set(set)
                    .dst_binding(at)
                    .descriptor_type(sampled)
                    .image_info(slice::from_ref(&image));
                device.update_descriptor_sets(&[write], &[]);
            };
            let mut slots = Vec::new();
            for _ in 0..SLOTS {
                let items = make.buffer(
                    (MOST_ITEMS * size_of::<Item>()) as u64,
                    vk::BufferUsageFlags::STORAGE_BUFFER,
                )?;
                let upload =
                    make.buffer((ATLAS * TALL) as u64, vk::BufferUsageFlags::TRANSFER_SRC)?;
                let row = (PLATE * 4) as u64;
                let strip = make.buffer(row * STRIP as u64, vk::BufferUsageFlags::TRANSFER_SRC)?;
                let sets = [
                    set(item_set)?,
                    set(item_set)?,
                    set(item_set)?,
                    set(item_set)?,
                ];
                let sheet_rows =
                    make.buffer((WIDE * HIGH * 4) as u64, vk::BufferUsageFlags::TRANSFER_SRC)?;
                // Photo and sheet are read from where everything else finds what is behind it.
                let read = [
                    (&wallpaper, &softs[0]),
                    (&small, &softs[1]),
                    (&plate, &softs[0]),
                    (&sheet, &softs[0]),
                ];
                for (set, (behind, soft)) in sets.into_iter().zip(read) {
                    let info = vk::DescriptorBufferInfo {
                        buffer: items.buffer,
                        offset: 0,
                        range: vk::WHOLE_SIZE,
                    };
                    let write = vk::WriteDescriptorSet::default()
                        .dst_set(set)
                        .dst_binding(0)
                        .descriptor_type(storage)
                        .buffer_info(slice::from_ref(&info));
                    device.update_descriptor_sets(&[write], &[]);
                    show(set, 1, atlas.all);
                    show(set, 2, behind.all);
                    show(set, 3, soft.all);
                }
                slots.push(Slot {
                    items,
                    atlas: upload,
                    strip,
                    sheet: sheet_rows,
                    sets,
                });
            }
            let mut shrink_sets = [Vec::new(), Vec::new()];
            for (sets, picture) in shrink_sets.iter_mut().zip(pictures) {
                for view in &picture.levels[..picture.levels.len() - 1] {
                    let set = set(shrink_set)?;
                    show(set, 0, *view);
                    sets.push(set);
                }
            }
            let soften_set = set(shrink_set)?;
            show(soften_set, 0, small.all);
            let photo_set = set(shrink_set)?;
            show(photo_set, 0, plate.all);
            let clock = device.create_query_pool(
                &vk::QueryPoolCreateInfo::default()
                    .query_type(vk::QueryType::TIMESTAMP)
                    .query_count(2 * SLOTS as u32),
                None,
            )?;
            Ok(Self {
                device: device.clone(),
                size,
                density,
                slots,
                atlas,
                wallpaper,
                small,
                softs,
                plate,
                photo: (0, 0),
                sheet,
                planner: Planner::default(),
                shrink_sets,
                soften_set,
                pool,
                samplers,
                item_set,
                shrink_set,
                item_layout,
                full_layout,
                items_out,
                items_deep,
                shrink,
                soften,
                paint_wallpaper,
                paint_photo,
                photo_set,
                clock,
                clock_period: limits.timestamp_period,
                clock_used: [false; SLOTS],
                started: false,
                grounds: 0,
                ground: None,
            })
        }
    }

    /// Records a frame. The GPU must be done with the frame that last used `slot`.
    pub fn record(
        &mut self,
        commands: vk::CommandBuffer,
        slot: usize,
        scene: &Scene,
        text: &mut Text,
        target: &Target,
    ) {
        use vk::ImageLayout as L;
        let device = self.device.clone();
        let read = L::SHADER_READ_ONLY_OPTIMAL;
        let draw = L::COLOR_ATTACHMENT_OPTIMAL;
        let count = scene.items.len().min(MOST_ITEMS);
        // SAFETY: the caller promises that this slot is idle, so nothing reads its buffers. The writes
        // stay within them, because the count is limited above.
        unsafe {
            let items = self.slots[slot].items.map.cast::<Item>();
            items.copy_from_nonoverlapping(scene.items.as_ptr(), count);

            let first_query = 2 * slot as u32;
            device.cmd_reset_query_pool(commands, self.clock, first_query, 2);
            device.cmd_write_timestamp2(
                commands,
                vk::PipelineStageFlags2::TOP_OF_PIPE,
                self.clock,
                first_query,
            );

            let old = if self.started { read } else { L::UNDEFINED };
            if let Some(rows) = text.dirty.take() {
                let upload = &self.slots[slot].atlas;
                self.rows(
                    commands,
                    (&self.atlas, old),
                    (ATLAS, 1),
                    rows,
                    &text.pixels,
                    upload,
                );
            }
            let sheet = &mut text.sheet;
            if let Some(rows) = sheet.dirty.take() {
                let upload = &self.slots[slot].sheet;
                self.rows(
                    commands,
                    (&self.sheet, old),
                    (WIDE, 4),
                    rows,
                    &sheet.pixels,
                    upload,
                );
            } else if !self.started {
                self.turn(commands, self.sheet.image, 0, 1, old, read);
            }

            // The photo for the wallpaper goes first. It is needed only once.
            let backdrop = scene.backdrop.as_ref();
            let missing = backdrop.filter(|photo| self.ground != Some(Ground::Photo(photo.id)));
            if let Some(photo) = missing.or(scene.photo.as_ref()) {
                self.send(commands, slot, photo);
            }
            self.paint_ground(commands, scene);
            self.planner.ground = self.grounds;
            let whole = self.shown_photo(scene);
            let most = self.small.levels.len() as u32;
            let plan = self.planner.plan_up_to(scene, whole, most);

            if !self.started {
                self.started = true;
                // What the shaders could read must have a valid layout, also in frames without blur.
                for picture in [&self.small, &self.softs[0], &self.softs[1]] {
                    let levels = picture.levels.len() as u32;
                    self.turn(commands, picture.image, 0, levels, L::UNDEFINED, read);
                }
            }

            let sets = self.slots[slot].sets;
            for (which, soft) in plan.softs.iter().enumerate() {
                let Some(soft) = soft else {
                    continue;
                };
                if let Some((range, level)) = &soft.draw {
                    let at = (level - HALF).min(most - 1);
                    let size = self.small.sized(at);
                    let range = range.start..range.end.min(count);
                    // The blur beside an app must not know that the app hides a part.
                    let hole = scene.hole.filter(|_| which == 1);
                    self.turn(commands, self.small.image, at, 1, L::UNDEFINED, draw);
                    self.pass(commands, self.small.levels[at as usize], size, || {
                        self.items(
                            commands,
                            self.items_deep,
                            sets,
                            (scene, range, hole),
                            *level,
                        )
                    });
                    self.turn(commands, self.small.image, at, 1, draw, read);
                }
                let (from, to) = soft.shrink;
                self.shrink(commands, 1, (from - HALF) as usize..(to - HALF) as usize);
                if let Some(level) = soft.mix {
                    let picture = &self.softs[which];
                    self.turn(commands, picture.image, 0, 1, L::UNDEFINED, draw);
                    self.pass(commands, picture.all, picture.size, || {
                        let level = level - HALF as f32;
                        device.cmd_push_constants(
                            commands,
                            self.full_layout,
                            vk::ShaderStageFlags::FRAGMENT,
                            0,
                            bytemuck::bytes_of(&level),
                        );
                        self.full(commands, self.soften, self.soften_set);
                    });
                    self.turn(commands, picture.image, 0, 1, draw, read);
                }
            }

            self.turn(commands, target.image, 0, 1, L::UNDEFINED, draw);
            self.pass(commands, target.view, self.size, || {
                let range = plan.first..count;
                self.items(
                    commands,
                    self.items_out,
                    sets,
                    (scene, range, scene.hole),
                    0,
                )
            });
            self.turn(commands, target.image, 0, 1, draw, target.layout);
            device.cmd_write_timestamp2(
                commands,
                vk::PipelineStageFlags2::BOTTOM_OF_PIPE,
                self.clock,
                first_query + 1,
            );
        }
        self.clock_used[slot] = true;
    }

    /// How long the GPU took for the last finished frame in a slot, in milliseconds.
    pub fn gpu_time(&self, slot: usize) -> Option<f32> {
        if !self.clock_used[slot] {
            return None;
        }
        let mut ticks = [0_u64; 2];
        // SAFETY: the pool has two queries for each slot.
        unsafe {
            self.device
                .get_query_pool_results(
                    self.clock,
                    2 * slot as u32,
                    &mut ticks,
                    vk::QueryResultFlags::TYPE_64,
                )
                .ok()?;
        }
        Some(ticks[1].wrapping_sub(ticks[0]) as f32 * self.clock_period / 1e6)
    }

    /// Changes the layout of some levels of an image, after everything before it and before
    /// everything after it. There are only a few of these in a frame.
    fn turn(
        &self,
        commands: vk::CommandBuffer,
        image: vk::Image,
        level: u32,
        count: u32,
        from: vk::ImageLayout,
        to: vk::ImageLayout,
    ) {
        let barrier = vk::ImageMemoryBarrier2::default()
            .src_stage_mask(vk::PipelineStageFlags2::ALL_COMMANDS)
            .src_access_mask(vk::AccessFlags2::MEMORY_WRITE)
            .dst_stage_mask(vk::PipelineStageFlags2::ALL_COMMANDS)
            .dst_access_mask(vk::AccessFlags2::MEMORY_READ | vk::AccessFlags2::MEMORY_WRITE)
            .old_layout(from)
            .new_layout(to)
            .src_queue_family_index(vk::QUEUE_FAMILY_IGNORED)
            .dst_queue_family_index(vk::QUEUE_FAMILY_IGNORED)
            .image(image)
            .subresource_range(range(level, count));
        let info = vk::DependencyInfo::default().image_memory_barriers(slice::from_ref(&barrier));
        // SAFETY: the command buffer is being recorded, and the image belongs to the same device.
        unsafe { self.device.cmd_pipeline_barrier2(commands, &info) };
    }

    fn pass(
        &self,
        commands: vk::CommandBuffer,
        view: vk::ImageView,
        size: vk::Extent2D,
        draw: impl FnOnce(),
    ) {
        // Everything covers its whole target, so there is nothing to load or clear.
        let color = vk::RenderingAttachmentInfo::default()
            .image_view(view)
            .image_layout(vk::ImageLayout::COLOR_ATTACHMENT_OPTIMAL)
            .load_op(vk::AttachmentLoadOp::DONT_CARE)
            .store_op(vk::AttachmentStoreOp::STORE);
        let info = vk::RenderingInfo::default()
            .render_area(size.into())
            .layer_count(1)
            .color_attachments(slice::from_ref(&color));
        let port = vk::Viewport {
            width: size.width as f32,
            height: size.height as f32,
            max_depth: 1.0,
            ..Default::default()
        };
        // SAFETY: the command buffer is being recorded, and the view is in the layout named above.
        unsafe {
            self.device.cmd_begin_rendering(commands, &info);
            self.device.cmd_set_viewport(commands, 0, &[port]);
            self.device.cmd_set_scissor(commands, 0, &[size.into()]);
            draw();
            self.device.cmd_end_rendering(commands);
        }
    }

    /// Copies some rows of a picture to the GPU. `wide` is its width and how many bytes a pixel has.
    ///
    /// # Safety
    /// Nothing may use `upload`, which has room for all of the picture.
    unsafe fn rows(
        &self,
        commands: vk::CommandBuffer,
        (picture, old): (&Picture, vk::ImageLayout),
        (wide, bytes): (u32, u32),
        (top, bottom): (u32, u32),
        pixels: &[u8],
        upload: &Buffer,
    ) {
        use vk::ImageLayout as L;
        let start = (top * wide * bytes) as usize;
        let rows = &pixels[start..(bottom * wide * bytes) as usize];
        // SAFETY: the buffer is as large as the picture, so the rows have the same place in both.
        unsafe {
            let to = upload.map.add(start);
            to.copy_from_nonoverlapping(rows.as_ptr(), rows.len());
        }
        self.turn(commands, picture.image, 0, 1, old, L::TRANSFER_DST_OPTIMAL);
        let region = vk::BufferImageCopy::default()
            .buffer_offset(start as u64)
            .image_subresource(vk::ImageSubresourceLayers {
                aspect_mask: vk::ImageAspectFlags::COLOR,
                mip_level: 0,
                base_array_layer: 0,
                layer_count: 1,
            })
            .image_offset(vk::Offset3D {
                x: 0,
                y: top as i32,
                z: 0,
            })
            .image_extent(vk::Extent3D {
                width: wide,
                height: bottom - top,
                depth: 1,
            });
        // SAFETY: the rows lie within the buffer and within the image, which was just made ready.
        unsafe {
            self.device.cmd_copy_buffer_to_image(
                commands,
                upload.buffer,
                picture.image,
                L::TRANSFER_DST_OPTIMAL,
                &[region],
            );
        }
        let read = L::SHADER_READ_ONLY_OPTIMAL;
        self.turn(commands, picture.image, 0, 1, L::TRANSFER_DST_OPTIMAL, read);
    }

    /// Copies the next rows of a photo to the GPU, if some are missing.
    ///
    /// # Safety
    /// The GPU must be done with the frame that last used `slot`.
    unsafe fn send(&mut self, commands: vk::CommandBuffer, slot: usize, photo: &Photo) {
        use vk::ImageLayout as L;
        if self.photo.0 != photo.id {
            self.photo = (photo.id, 0);
        }
        let (width, height) = photo.size;
        let top = self.photo.1;
        if top > height {
            return;
        }
        // One more pixel at the right and at the bottom, for what is read between the last two.
        let rows = STRIP.min(height + 1 - top);
        let wide = width as usize * 4;
        let step = wide + 4;
        for row in 0..rows {
            let from = (top + row).min(height - 1) as usize * wide;
            let pixels = &photo.pixels[from..from + wide];
            // SAFETY: a strip has room for `STRIP` rows of `PLATE` pixels, a photo is narrower than
            // that, and the caller promises that nothing reads this one.
            unsafe {
                let to = self.slots[slot].strip.map.add(row as usize * step);
                to.copy_from_nonoverlapping(pixels.as_ptr(), wide);
                to.add(wide)
                    .copy_from_nonoverlapping(pixels[wide - 4..].as_ptr(), 4);
            }
        }
        let (read, write) = (L::SHADER_READ_ONLY_OPTIMAL, L::TRANSFER_DST_OPTIMAL);
        let from = if top == 0 { L::UNDEFINED } else { read };
        self.turn(commands, self.plate.image, 0, 1, from, write);
        let region = vk::BufferImageCopy::default()
            .image_subresource(vk::ImageSubresourceLayers {
                aspect_mask: vk::ImageAspectFlags::COLOR,
                mip_level: 0,
                base_array_layer: 0,
                layer_count: 1,
            })
            .image_offset(vk::Offset3D {
                x: 0,
                y: top as i32,
                z: 0,
            })
            .image_extent(vk::Extent3D {
                width: width + 1,
                height: rows,
                depth: 1,
            });
        // SAFETY: the rows lie within the buffer and within the image, which was just made ready.
        unsafe {
            self.device.cmd_copy_buffer_to_image(
                commands,
                self.slots[slot].strip.buffer,
                self.plate.image,
                write,
                &[region],
            );
        }
        self.turn(commands, self.plate.image, 0, 1, write, read);
        let whole = top + rows > height;
        self.photo.1 = if whole { u32::MAX } else { top + rows };
    }

    /// Which photo is there with all of its rows.
    fn whole_photo(&self) -> Option<u64> {
        (self.photo.1 == u32::MAX).then_some(self.photo.0)
    }

    /// The photo that the scene shows, once all of it is there.
    fn shown_photo(&self, scene: &Scene) -> Option<u64> {
        let wanted = scene.photo.as_ref().map(|photo| photo.id);
        self.whole_photo().filter(|there| Some(*there) == wanted)
    }

    /// Paints the wallpaper if it shall show something else.
    fn paint_ground(&mut self, commands: vk::CommandBuffer, scene: &Scene) {
        use vk::ImageLayout as L;
        let there = |photo: &&Arc<Photo>| self.whole_photo() == Some(photo.id);
        let photo = scene.backdrop.as_ref();
        let wanted = match (photo, photo.filter(there), self.ground) {
            (Some(_), Some(photo), _) => Ground::Photo(photo.id),
            (Some(_), None, Some(_)) => return, // still on its way, or painted already
            _ => Ground::Paper(
                scene
                    .paper
                    .unwrap_or_else(|| Paper::at(19.2, Land::Swells, 0.0)),
            ),
        };
        if self.ground == Some(wanted) {
            return;
        }
        self.ground = Some(wanted);
        self.grounds += 1;
        let (read, draw) = (L::SHADER_READ_ONLY_OPTIMAL, L::COLOR_ATTACHMENT_OPTIMAL);
        let device = &self.device;
        let graphics = vk::PipelineBindPoint::GRAPHICS;
        let push = |bytes: &[u8]| {
            let stage = vk::ShaderStageFlags::FRAGMENT;
            // SAFETY: the command buffer is being recorded, and the layout has room for a `Paper`.
            unsafe { device.cmd_push_constants(commands, self.full_layout, stage, 0, bytes) };
        };
        self.turn(commands, self.wallpaper.image, 0, 1, L::UNDEFINED, draw);
        self.pass(commands, self.wallpaper.levels[0], self.size, || {
            match (wanted, photo) {
                (Ground::Photo(_), Some(photo)) => {
                    let size = (self.size.width as f32, self.size.height as f32);
                    push(bytemuck::bytes_of(&Crop::of(photo.size, size)));
                    self.full(commands, self.paint_photo, self.photo_set);
                }
                (Ground::Paper(paper), _) => {
                    push(bytemuck::bytes_of(&paper));
                    // SAFETY: called within a pass, with a pipeline of the same layout.
                    unsafe {
                        device.cmd_bind_pipeline(commands, graphics, self.paint_wallpaper);
                        device.cmd_draw(commands, 3, 1, 0, 0);
                    }
                }
                _ => {}
            }
        });
        self.turn(commands, self.wallpaper.image, 0, 1, draw, read);
        self.shrink(commands, 0, 0..self.wallpaper.levels.len() - 1);
    }

    /// Draws some of the items, but not the wallpaper and the first veil where the hole is.
    fn items(
        &self,
        commands: vk::CommandBuffer,
        pipeline: vk::Pipeline,
        sets: [vk::DescriptorSet; 4],
        (scene, range, hole): (&Scene, Range<usize>, Option<[f32; 4]>),
        level: u32,
    ) {
        let (w, h) = (self.size.width as f32, self.size.height as f32);
        let zoom = scene.ground.map_or(1.0, |i| scene.items[i].more[0]);
        // What is drawn small is read again, and must not change twice.
        let out = pipeline == self.items_out;
        let tone = scene.tone.filter(|_| out).unwrap_or(Tone::PLAIN);
        let none = [w / 2.0, h / 2.0, w / 2.0, h / 2.0];
        let graphics = vk::PipelineBindPoint::GRAPHICS;
        let stages = vk::ShaderStageFlags::VERTEX | vk::ShaderStageFlags::FRAGMENT;
        // SAFETY: called within a pass, with a pipeline and sets of the same layout.
        unsafe {
            self.device.cmd_bind_pipeline(commands, graphics, pipeline);
            let mut bound = None;
            for run in scene.runs(range) {
                if run.source == Source::Photo && self.shown_photo(scene).is_none() {
                    continue;
                }
                let set = match run.source {
                    Source::Behind => usize::from(run.front),
                    Source::Photo => 2,
                    Source::Sheet => 3,
                };
                if bound != Some((set, run.front)) {
                    bound = Some((set, run.front));
                    let screen = Screen {
                        size: [w, h],
                        density: self.density,
                        pixel: (1_u32 << level) as f32,
                        hole: hole.filter(|_| !run.front).unwrap_or(none),
                        first: if run.front { HALF as f32 } else { 0.0 },
                        zoom: if run.front { 1.0 } else { zoom },
                        room: [0.0; 2],
                        tone: tone.columns(),
                    };
                    self.device.cmd_bind_descriptor_sets(
                        commands,
                        graphics,
                        self.item_layout,
                        0,
                        &[sets[set]],
                        &[],
                    );
                    self.device.cmd_push_constants(
                        commands,
                        self.item_layout,
                        stages,
                        0,
                        bytemuck::bytes_of(&screen),
                    );
                }
                let vertices = if run.ring { 10 } else { 4 };
                let (first, count) = (run.items.start as u32, run.items.len() as u32);
                self.device.cmd_draw(commands, vertices, count, 0, first);
            }
        }
    }

    /// Fills a whole target with what a shader makes of one picture.
    fn full(&self, commands: vk::CommandBuffer, pipeline: vk::Pipeline, set: vk::DescriptorSet) {
        let graphics = vk::PipelineBindPoint::GRAPHICS;
        // SAFETY: called within a pass, with a pipeline and a set of the same layout.
        unsafe {
            self.device.cmd_bind_pipeline(commands, graphics, pipeline);
            self.device.cmd_bind_descriptor_sets(
                commands,
                graphics,
                self.full_layout,
                0,
                &[set],
                &[],
            );
            self.device.cmd_draw(commands, 3, 1, 0, 0);
        }
    }

    /// Makes smaller levels of the wallpaper (0) or the small picture (1), each from the one before.
    fn shrink(&self, commands: vk::CommandBuffer, which: usize, from: Range<usize>) {
        use vk::ImageLayout as L;
        let picture = [&self.wallpaper, &self.small][which];
        for (i, set) in self.shrink_sets[which][from.clone()].iter().enumerate() {
            let level = (from.start + i + 1) as u32;
            let (read, draw) = (L::SHADER_READ_ONLY_OPTIMAL, L::COLOR_ATTACHMENT_OPTIMAL);
            self.turn(commands, picture.image, level, 1, L::UNDEFINED, draw);
            let view = picture.levels[level as usize];
            self.pass(commands, view, picture.sized(level), || {
                self.full(commands, self.shrink, *set)
            });
            self.turn(commands, picture.image, level, 1, draw, read);
        }
    }
}

impl Crop {
    /// The middle of a photo that fills a screen of this size.
    fn of((w, h): (u32, u32), screen: (f32, f32)) -> Self {
        let (w, h) = (w as f32, h as f32);
        let by = (screen.0 / w).max(screen.1 / h);
        let size = (screen.0 / by, screen.1 / by);
        let plate = PLATE as f32;
        Self {
            from: [(w - size.0) / 2.0 / plate, (h - size.1) / 2.0 / plate],
            size: [size.0 / plate, size.1 / plate],
            most: [(w - 0.5) / plate, (h - 0.5) / plate],
        }
    }
}

impl Picture {
    /// How large a level is.
    fn sized(&self, level: u32) -> vk::Extent2D {
        vk::Extent2D {
            width: (self.size.width >> level).max(1),
            height: (self.size.height >> level).max(1),
        }
    }
}

impl std::ops::Drop for Renderer {
    fn drop(&mut self) {
        let device = &self.device;
        // SAFETY: waiting makes sure the GPU uses none of this any more. Each handle is destroyed once.
        unsafe {
            let _ = device.device_wait_idle();
            for slot in &self.slots {
                for buffer in [&slot.items, &slot.atlas, &slot.strip, &slot.sheet] {
                    device.destroy_buffer(buffer.buffer, None);
                    device.free_memory(buffer.memory, None);
                }
            }
            let [soft, other] = &self.softs;
            for picture in [
                &self.atlas,
                &self.wallpaper,
                &self.small,
                soft,
                other,
                &self.plate,
                &self.sheet,
            ] {
                for view in picture.levels.iter().chain([&picture.all]) {
                    device.destroy_image_view(*view, None);
                }
                device.destroy_image(picture.image, None);
                device.free_memory(picture.memory, None);
            }
            for pipeline in [
                self.items_out,
                self.items_deep,
                self.shrink,
                self.soften,
                self.paint_wallpaper,
                self.paint_photo,
            ] {
                device.destroy_pipeline(pipeline, None);
            }
            device.destroy_pipeline_layout(self.item_layout, None);
            device.destroy_pipeline_layout(self.full_layout, None);
            device.destroy_descriptor_pool(self.pool, None);
            device.destroy_descriptor_set_layout(self.item_set, None);
            device.destroy_descriptor_set_layout(self.shrink_set, None);
            device.destroy_sampler(self.samplers, None);
            device.destroy_query_pool(self.clock, None);
        }
    }
}

fn range(level: u32, count: u32) -> vk::ImageSubresourceRange {
    vk::ImageSubresourceRange {
        aspect_mask: vk::ImageAspectFlags::COLOR,
        base_mip_level: level,
        level_count: count,
        base_array_layer: 0,
        layer_count: 1,
    }
}

/// Creates things while the renderer is set up.
struct Maker<'a> {
    device: &'a Device,
    memory: vk::PhysicalDeviceMemoryProperties,
}

impl Maker<'_> {
    /// # Safety
    /// `needs` must come from a buffer or an image of this device.
    unsafe fn allocate(
        &self,
        needs: vk::MemoryRequirements,
        flags: vk::MemoryPropertyFlags,
    ) -> VkResult<vk::DeviceMemory> {
        let kind = (0..self.memory.memory_type_count)
            .find(|&i| {
                needs.memory_type_bits & (1 << i) != 0
                    && self.memory.memory_types[i as usize]
                        .property_flags
                        .contains(flags)
            })
            .ok_or(vk::Result::ERROR_FEATURE_NOT_PRESENT)?;
        let info = vk::MemoryAllocateInfo::default()
            .allocation_size(needs.size)
            .memory_type_index(kind);
        // SAFETY: the type exists, and the size is the one the driver asked for.
        unsafe { self.device.allocate_memory(&info, None) }
    }

    /// # Safety
    /// The device must be valid.
    unsafe fn buffer(&self, size: u64, usage: vk::BufferUsageFlags) -> VkResult<Buffer> {
        let flags = vk::MemoryPropertyFlags::HOST_VISIBLE | vk::MemoryPropertyFlags::HOST_COHERENT;
        // SAFETY: the memory fits the buffer, is bound once, and stays mapped until it is freed.
        unsafe {
            let info = vk::BufferCreateInfo::default().size(size).usage(usage);
            let buffer = self.device.create_buffer(&info, None)?;
            let memory =
                self.allocate(self.device.get_buffer_memory_requirements(buffer), flags)?;
            self.device.bind_buffer_memory(buffer, memory, 0)?;
            let map =
                self.device
                    .map_memory(memory, 0, vk::WHOLE_SIZE, vk::MemoryMapFlags::empty())?;
            Ok(Buffer {
                buffer,
                memory,
                map: map.cast(),
            })
        }
    }

    /// # Safety
    /// The device must be valid.
    unsafe fn picture(
        &self,
        size: vk::Extent2D,
        levels: u32,
        format: vk::Format,
        usage: vk::ImageUsageFlags,
    ) -> VkResult<Picture> {
        let info = vk::ImageCreateInfo::default()
            .image_type(vk::ImageType::TYPE_2D)
            .format(format)
            .extent(size.into())
            .mip_levels(levels)
            .array_layers(1)
            .samples(vk::SampleCountFlags::TYPE_1)
            .usage(usage);
        // SAFETY: the memory fits the image and is bound once, before the views are made.
        unsafe {
            let image = self.device.create_image(&info, None)?;
            let needs = self.device.get_image_memory_requirements(image);
            let memory = self.allocate(needs, vk::MemoryPropertyFlags::DEVICE_LOCAL)?;
            self.device.bind_image_memory(image, memory, 0)?;
            let view = |level, count| {
                let info = vk::ImageViewCreateInfo::default()
                    .image(image)
                    .view_type(vk::ImageViewType::TYPE_2D)
                    .format(format)
                    .subresource_range(range(level, count));
                self.device.create_image_view(&info, None)
            };
            Ok(Picture {
                size,
                image,
                memory,
                all: view(0, levels)?,
                levels: (0..levels).map(|i| view(i, 1)).collect::<Result<_, _>>()?,
            })
        }
    }

    /// # Safety
    /// `code` must be valid SPIR-V.
    unsafe fn shader(&self, code: &[u8]) -> VkResult<vk::ShaderModule> {
        let words: Vec<u32> = bytemuck::pod_collect_to_vec(code);
        // SAFETY: the caller vouches for the code.
        unsafe {
            self.device
                .create_shader_module(&vk::ShaderModuleCreateInfo::default().code(&words), None)
        }
    }

    /// # Safety
    /// The shaders must fit the layout.
    unsafe fn pipeline(
        &self,
        layout: vk::PipelineLayout,
        vertex: vk::ShaderModule,
        fragment: vk::ShaderModule,
        format: vk::Format,
        topology: vk::PrimitiveTopology,
    ) -> VkResult<vk::Pipeline> {
        let stage = |stage, module| {
            vk::PipelineShaderStageCreateInfo::default()
                .stage(stage)
                .module(module)
                .name(c"main")
        };
        let stages = [
            stage(vk::ShaderStageFlags::VERTEX, vertex),
            stage(vk::ShaderStageFlags::FRAGMENT, fragment),
        ];
        let no_input = vk::PipelineVertexInputStateCreateInfo::default();
        let assembly = vk::PipelineInputAssemblyStateCreateInfo::default().topology(topology);
        let viewport = vk::PipelineViewportStateCreateInfo::default()
            .viewport_count(1)
            .scissor_count(1);
        let raster = vk::PipelineRasterizationStateCreateInfo::default().line_width(1.0);
        let samples = vk::PipelineMultisampleStateCreateInfo::default()
            .rasterization_samples(vk::SampleCountFlags::TYPE_1);
        // Only items are see-through, and they are the only ones drawn as strips.
        let blend = vk::PipelineColorBlendAttachmentState::default()
            .blend_enable(topology == vk::PrimitiveTopology::TRIANGLE_STRIP)
            .src_color_blend_factor(vk::BlendFactor::ONE)
            .dst_color_blend_factor(vk::BlendFactor::ONE_MINUS_SRC_ALPHA)
            .src_alpha_blend_factor(vk::BlendFactor::ONE)
            .dst_alpha_blend_factor(vk::BlendFactor::ONE_MINUS_SRC_ALPHA)
            .color_write_mask(vk::ColorComponentFlags::RGBA);
        let blending =
            vk::PipelineColorBlendStateCreateInfo::default().attachments(slice::from_ref(&blend));
        let dynamic = vk::PipelineDynamicStateCreateInfo::default()
            .dynamic_states(&[vk::DynamicState::VIEWPORT, vk::DynamicState::SCISSOR]);
        let mut rendering = vk::PipelineRenderingCreateInfo::default()
            .color_attachment_formats(slice::from_ref(&format));
        let info = vk::GraphicsPipelineCreateInfo::default()
            .stages(&stages)
            .vertex_input_state(&no_input)
            .input_assembly_state(&assembly)
            .viewport_state(&viewport)
            .rasterization_state(&raster)
            .multisample_state(&samples)
            .color_blend_state(&blending)
            .dynamic_state(&dynamic)
            .layout(layout)
            .push_next(&mut rendering);
        // SAFETY: everything the description points to lives until the call returns.
        unsafe {
            self.device
                .create_graphics_pipelines(vk::PipelineCache::null(), &[info], None)
                .map(|pipelines| pipelines[0])
                .map_err(|(_, error)| error)
        }
    }
}
