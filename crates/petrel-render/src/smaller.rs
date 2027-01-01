// SPDX-License-Identifier: GPL-3.0-or-later
//! Copies a finished picture to where the CPU can read it, and makes it smaller on the way. The GPU
//! does this after the drawing of a frame, so nobody waits for it.

use std::slice;

use ash::{Device, prelude::VkResult, vk};

use crate::Gpu;

/// All of a simple picture.
const LAYERS: vk::ImageSubresourceLayers = vk::ImageSubresourceLayers {
    aspect_mask: vk::ImageAspectFlags::COLOR,
    mip_level: 0,
    base_array_layer: 0,
    layer_count: 1,
};
const ALL: vk::ImageSubresourceRange = vk::ImageSubresourceRange {
    aspect_mask: vk::ImageAspectFlags::COLOR,
    base_mip_level: 0,
    level_count: 1,
    base_array_layer: 0,
    layer_count: 1,
};

pub struct Smaller {
    device: Device,
    from: vk::Extent2D,
    to: vk::Extent2D,
    /// What is between the two. Not needed if they are of the same size.
    image: vk::Image,
    memory: vk::DeviceMemory,
}

impl Smaller {
    /// Both pictures have four bytes for each pixel, in this format. The caller keeps the device alive
    /// until after this is gone.
    pub fn new(gpu: &Gpu, from: (u32, u32), to: (u32, u32), format: vk::Format) -> VkResult<Self> {
        let size = |(width, height)| vk::Extent2D { width, height };
        // From here on, dropping this frees what was made.
        let mut made = Self {
            device: gpu.device.clone(),
            from: size(from),
            to: size(to),
            image: vk::Image::null(),
            memory: vk::DeviceMemory::null(),
        };
        if from == to {
            return Ok(made);
        }
        let device = gpu.device;
        // SAFETY: the caller keeps the device alive, and every handle used below was just made from it.
        unsafe {
            let can = gpu
                .instance
                .get_physical_device_format_properties(gpu.physical, format);
            let needs = vk::FormatFeatureFlags::SAMPLED_IMAGE_FILTER_LINEAR
                | vk::FormatFeatureFlags::BLIT_DST;
            if !can.optimal_tiling_features.contains(needs) {
                return Err(vk::Result::ERROR_FORMAT_NOT_SUPPORTED);
            }
            let info = vk::ImageCreateInfo::default()
                .image_type(vk::ImageType::TYPE_2D)
                .format(format)
                .extent(made.to.into())
                .mip_levels(1)
                .array_layers(1)
                .samples(vk::SampleCountFlags::TYPE_1)
                .usage(vk::ImageUsageFlags::TRANSFER_SRC | vk::ImageUsageFlags::TRANSFER_DST);
            made.image = device.create_image(&info, None)?;
            let needs = device.get_image_memory_requirements(made.image);
            let memory = gpu
                .instance
                .get_physical_device_memory_properties(gpu.physical);
            let types = memory.memory_types_as_slice();
            let near = vk::MemoryPropertyFlags::DEVICE_LOCAL;
            let fits = |&(i, kind): &(u32, &vk::MemoryType)| {
                needs.memory_type_bits & (1 << i) != 0 && kind.property_flags.contains(near)
            };
            let (kind, _) = (0..)
                .zip(types)
                .find(fits)
                .ok_or(vk::Result::ERROR_FEATURE_NOT_PRESENT)?;
            let info = vk::MemoryAllocateInfo::default()
                .allocation_size(needs.size)
                .memory_type_index(kind);
            made.memory = device.allocate_memory(&info, None)?;
            device.bind_image_memory(made.image, made.memory, 0)?;
        }
        Ok(made)
    }

    /// How large the small picture is, in pixels.
    pub fn size(&self) -> (u32, u32) {
        (self.to.width, self.to.height)
    }

    /// How many bytes a buffer for it needs.
    pub fn bytes(&self) -> usize {
        self.to.width as usize * self.to.height as usize * 4
    }

    /// Records the copy of a picture, which is in `layout` and is left in it. Once the commands are
    /// done, the CPU can read the pixels from the buffer, row by row.
    ///
    /// # Safety
    /// `commands` must be recording, outside of rendering. The picture must be of the size and the
    /// format that this was made for, and can be copied from. The buffer must have room for `bytes()`,
    /// and nobody else may use it until the commands are done. This has to live until then, too.
    pub unsafe fn record(
        &self,
        commands: vk::CommandBuffer,
        picture: vk::Image,
        layout: vk::ImageLayout,
        buffer: vk::Buffer,
    ) {
        use vk::ImageLayout as L;
        let (read, write) = (L::TRANSFER_SRC_OPTIMAL, L::TRANSFER_DST_OPTIMAL);
        self.turn(commands, picture, layout, read);
        let mut source = picture;
        // SAFETY: the caller vouches for the commands, the picture and the buffer. Every picture was
        // just brought into the layout that it is used in.
        unsafe {
            if self.image != vk::Image::null() {
                // After whatever the last frame did with it.
                self.turn(commands, self.image, L::UNDEFINED, write);
                let corner = |size: vk::Extent2D| vk::Offset3D {
                    x: size.width as i32,
                    y: size.height as i32,
                    z: 1,
                };
                let region = vk::ImageBlit::default()
                    .src_subresource(LAYERS)
                    .src_offsets([vk::Offset3D::default(), corner(self.from)])
                    .dst_subresource(LAYERS)
                    .dst_offsets([vk::Offset3D::default(), corner(self.to)]);
                self.device.cmd_blit_image(
                    commands,
                    picture,
                    read,
                    self.image,
                    write,
                    &[region],
                    vk::Filter::LINEAR,
                );
                self.turn(commands, self.image, write, read);
                source = self.image;
            }
            let region = vk::BufferImageCopy::default()
                .image_subresource(LAYERS)
                .image_extent(self.to.into());
            self.device
                .cmd_copy_image_to_buffer(commands, source, read, buffer, &[region]);
            let visible = vk::MemoryBarrier2::default()
                .src_stage_mask(vk::PipelineStageFlags2::ALL_TRANSFER)
                .src_access_mask(vk::AccessFlags2::TRANSFER_WRITE)
                .dst_stage_mask(vk::PipelineStageFlags2::HOST)
                .dst_access_mask(vk::AccessFlags2::HOST_READ);
            let info = vk::DependencyInfo::default().memory_barriers(slice::from_ref(&visible));
            self.device.cmd_pipeline_barrier2(commands, &info);
        }
        if layout != read {
            self.turn(commands, picture, read, layout);
        }
    }

    /// Changes the layout of a picture, after everything before it and before everything after it.
    fn turn(
        &self,
        commands: vk::CommandBuffer,
        image: vk::Image,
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
            .subresource_range(ALL);
        let info = vk::DependencyInfo::default().image_memory_barriers(slice::from_ref(&barrier));
        // SAFETY: only `record` calls this, whose caller vouches for the commands and the picture.
        unsafe { self.device.cmd_pipeline_barrier2(commands, &info) };
    }
}

impl Drop for Smaller {
    fn drop(&mut self) {
        // SAFETY: both are this value's own, and the GPU is done with them, as `record` asks for. What
        // was never made is null, which is allowed.
        unsafe {
            self.device.destroy_image(self.image, None);
            self.device.free_memory(self.memory, None);
        }
    }
}
