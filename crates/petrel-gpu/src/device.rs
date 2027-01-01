// SPDX-License-Identifier: GPL-3.0-or-later

use std::collections::BTreeSet;
use std::ffi::{CStr, CString};
use std::path::PathBuf;
use std::sync::{Arc, Mutex, MutexGuard, PoisonError};

use ash::{ext, khr, vk};
use libloading::os::unix::Library;

use crate::driver::{DRIVER_VARIABLE, load_file, load_system};
use crate::{Error, Result, Step};

/// Whether a device and one of its queue families can be used, for instance to draw into a window.
/// It is asked once the instance exists, and may make its surface then.
pub type Accept<'a> = dyn FnMut(&ash::Entry, &ash::Instance, vk::PhysicalDevice, u32) -> bool + 'a;

#[derive(Default)]
pub struct Options<'a> {
    /// A Vulkan driver file. Without one, the file in `PETREL_VULKAN_DRIVER`, or else the system's
    /// Vulkan loader.
    pub driver: Option<PathBuf>,
    /// Part of the name of the GPU to use, where there are several.
    pub device: Option<String>,
    pub instance_extensions: Vec<&'a CStr>,
    pub device_extensions: Vec<&'a CStr>,
    /// Features to enable besides the ones this crate needs. Their chains are not followed.
    pub features: vk::PhysicalDeviceFeatures,
    pub features11: vk::PhysicalDeviceVulkan11Features<'static>,
    pub features12: vk::PhysicalDeviceVulkan12Features<'static>,
    pub features13: vk::PhysicalDeviceVulkan13Features<'static>,
    pub accept: Option<&'a mut Accept<'a>>,
}

/// An open GPU with one queue for graphics. Everything made from it keeps it open. A clone is the same
/// one, for another thread.
#[derive(Clone)]
pub struct Gpu {
    pub(crate) inner: Arc<Inner>,
}

pub(crate) struct Inner {
    pub device: ash::Device,
    pub instance: ash::Instance,
    pub entry: ash::Entry,
    pub physical: vk::PhysicalDevice,
    pub family: u32,
    pub queue: Mutex<vk::Queue>,
    pub properties: vk::PhysicalDeviceProperties,
    pub memory: vk::PhysicalDeviceMemoryProperties,
    pub extensions: BTreeSet<CString>,
    pub external_memory: Option<khr::external_memory_fd::Device>,
    pub modifiers: Option<ext::image_drm_format_modifier::Device>,
    pub external_semaphore: Option<khr::external_semaphore_fd::Device>,
    /// The queue family that stands for everything outside Vulkan, such as the display.
    pub outside: u32,
    /// Declared last: the driver's code has to stay until all of the above is gone.
    _driver: Option<Library>,
}

impl Drop for Inner {
    fn drop(&mut self) {
        // SAFETY: everything made from the device holds a reference to this, so nothing is left.
        // Waiting makes sure the GPU is done, too.
        unsafe {
            let _ = self.device.device_wait_idle();
            self.device.destroy_device(None);
            self.instance.destroy_instance(None);
        }
    }
}

/// Destroys the instance if a later step fails.
struct InstanceGuard(Option<ash::Instance>);

impl Drop for InstanceGuard {
    fn drop(&mut self) {
        if let Some(instance) = &self.0 {
            // SAFETY: only reached before a device was made from it.
            unsafe { instance.destroy_instance(None) };
        }
    }
}

/// What sharing pictures needs. Sharing fences is separate: without it the CPU waits instead.
const SHARING: [&CStr; 3] = [
    khr::external_memory_fd::NAME,
    ext::external_memory_dma_buf::NAME,
    ext::image_drm_format_modifier::NAME,
];

impl Gpu {
    pub fn open(options: Options) -> Result<Self> {
        let path = options
            .driver
            .or_else(|| std::env::var_os(DRIVER_VARIABLE).map(PathBuf::from));
        let (entry, driver) = match path {
            Some(path) => load_file(&path).map(|(entry, library)| (entry, Some(library)))?,
            None => (load_system()?, None),
        };

        let application = vk::ApplicationInfo::default()
            .application_name(c"PetrelOS")
            .api_version(vk::API_VERSION_1_3);
        let names: Vec<_> = pointers(&options.instance_extensions);
        let info = vk::InstanceCreateInfo::default()
            .application_info(&application)
            .enabled_extension_names(&names);
        // SAFETY: the info and all it points to live until the call returns.
        let instance = unsafe { entry.create_instance(&info, None) }.step("vkCreateInstance")?;
        let mut guard = InstanceGuard(Some(instance.clone()));

        let accept = options.accept;
        let wanted = options.device.as_deref();
        let choice = choose(
            &entry,
            &instance,
            wanted,
            &options.device_extensions,
            accept,
        )?;

        let mut enabled: BTreeSet<&CStr> = options.device_extensions.iter().copied().collect();
        let has = |name: &CStr| choice.extensions.contains(name);
        let sharing = SHARING.iter().all(|name| has(name));
        if sharing {
            enabled.extend(SHARING);
        }
        let fences = has(khr::external_semaphore_fd::NAME);
        if fences {
            enabled.insert(khr::external_semaphore_fd::NAME);
        }
        let foreign = has(ext::queue_family_foreign::NAME);
        if foreign {
            enabled.insert(ext::queue_family_foreign::NAME);
        }
        let enabled: Vec<_> = enabled.into_iter().collect();
        let names = pointers(&enabled);

        let queues = [vk::DeviceQueueCreateInfo::default()
            .queue_family_index(choice.family)
            .queue_priorities(&[1.0])];
        let mut features11 = options.features11;
        let mut features12 = options.features12.timeline_semaphore(true);
        let mut features13 = options
            .features13
            .dynamic_rendering(true)
            .synchronization2(true);
        // Chains of the caller's could point anywhere.
        features11.p_next = std::ptr::null_mut();
        features12.p_next = std::ptr::null_mut();
        features13.p_next = std::ptr::null_mut();
        let info = vk::DeviceCreateInfo::default()
            .queue_create_infos(&queues)
            .enabled_extension_names(&names)
            .enabled_features(&options.features)
            .push_next(&mut features11)
            .push_next(&mut features12)
            .push_next(&mut features13);
        // SAFETY: the physical device is the instance's; the info lives until the call returns.
        let device = unsafe { instance.create_device(choice.physical, &info, None) }
            .step("vkCreateDevice")?;
        // SAFETY: the device was made with one queue of this family.
        let queue = unsafe { device.get_device_queue(choice.family, 0) };
        // SAFETY: the physical device is the instance's.
        let memory = unsafe { instance.get_physical_device_memory_properties(choice.physical) };
        guard.0 = None; // the instance now belongs to `Inner`

        Ok(Self {
            inner: Arc::new(Inner {
                external_memory: sharing
                    .then(|| khr::external_memory_fd::Device::new(&instance, &device)),
                modifiers: sharing
                    .then(|| ext::image_drm_format_modifier::Device::new(&instance, &device)),
                external_semaphore: fences
                    .then(|| khr::external_semaphore_fd::Device::new(&instance, &device)),
                outside: if foreign {
                    vk::QUEUE_FAMILY_FOREIGN_EXT
                } else {
                    vk::QUEUE_FAMILY_IGNORED
                },
                device,
                instance,
                entry,
                physical: choice.physical,
                family: choice.family,
                queue: Mutex::new(queue),
                properties: choice.properties,
                memory,
                extensions: choice.extensions,
                _driver: driver,
            }),
        })
    }

    /// Copies of what these return must not be used after the last of this `Gpu`, its pictures,
    /// buffers and semaphores is gone.
    pub fn entry(&self) -> &ash::Entry {
        &self.inner.entry
    }

    pub fn instance(&self) -> &ash::Instance {
        &self.inner.instance
    }

    pub fn physical_device(&self) -> vk::PhysicalDevice {
        self.inner.physical
    }

    pub fn device(&self) -> &ash::Device {
        &self.inner.device
    }

    /// The queue. Hold on to the lock while handing it work: only one thread may do that at a time.
    pub fn queue(&self) -> MutexGuard<'_, vk::Queue> {
        self.inner.lock_queue()
    }

    pub fn queue_family(&self) -> u32 {
        self.inner.family
    }

    pub fn properties(&self) -> &vk::PhysicalDeviceProperties {
        &self.inner.properties
    }

    /// The driver's name, its version as text, and the version of Vulkan it conforms to.
    pub fn driver(&self) -> (String, String, String) {
        let mut driver = vk::PhysicalDeviceDriverProperties::default();
        let mut all = vk::PhysicalDeviceProperties2::default().push_next(&mut driver);
        // SAFETY: the physical device is the instance's; the structures live until it returns.
        unsafe {
            self.instance()
                .get_physical_device_properties2(self.inner.physical, &mut all);
        }
        let text = |field: Option<&CStr>| field.unwrap_or_default().to_string_lossy().into_owned();
        let conforms = driver.conformance_version;
        (
            text(driver.driver_name_as_c_str().ok()),
            text(driver.driver_info_as_c_str().ok()),
            format!(
                "{}.{}.{}.{}",
                conforms.major, conforms.minor, conforms.subminor, conforms.patch
            ),
        )
    }

    /// Every extension the device has, enabled or not.
    pub fn extensions(&self) -> impl Iterator<Item = &CStr> {
        self.inner.extensions.iter().map(CString::as_c_str)
    }

    /// Whether it can make pictures for the display.
    pub fn shares_images(&self) -> bool {
        self.inner.external_memory.is_some()
    }
}

impl Inner {
    pub fn lock_queue(&self) -> MutexGuard<'_, vk::Queue> {
        // The handle stays valid whatever happened to the thread that had it.
        self.queue.lock().unwrap_or_else(PoisonError::into_inner)
    }
}

fn pointers(names: &[&CStr]) -> Vec<*const std::ffi::c_char> {
    names.iter().map(|name| name.as_ptr()).collect()
}

struct Choice {
    physical: vk::PhysicalDevice,
    family: u32,
    properties: vk::PhysicalDeviceProperties,
    extensions: BTreeSet<CString>,
}

/// The best GPU that has everything, or an error that says what each one lacks.
fn choose(
    entry: &ash::Entry,
    instance: &ash::Instance,
    wanted: Option<&str>,
    extensions: &[&CStr],
    mut accept: Option<&mut Accept>,
) -> Result<Choice> {
    const STEP: &str = "choose a GPU";
    // SAFETY: a plain query on a valid instance.
    let devices =
        unsafe { instance.enumerate_physical_devices() }.step("vkEnumeratePhysicalDevices")?;
    let mut best: Option<(u32, Choice)> = None;
    let mut problems = Vec::new();
    for physical in devices {
        // SAFETY: the physical device is the instance's, here and below.
        let properties = unsafe { instance.get_physical_device_properties(physical) };
        let name = properties.device_name_as_c_str().unwrap_or_default();
        let name = name.to_string_lossy().into_owned();
        if wanted.is_some_and(|wanted| !name.contains(wanted)) {
            problems.push(format!("{name}: not asked for"));
            continue;
        }
        // SAFETY: as above.
        let available = unsafe { instance.enumerate_device_extension_properties(physical) }
            .step("vkEnumerateDeviceExtensionProperties")?;
        let available: BTreeSet<CString> = available
            .iter()
            .filter_map(|extension| extension.extension_name_as_c_str().ok())
            .map(CStr::to_owned)
            .collect();
        let mut lacks = lacking(instance, physical, &properties);
        for name in extensions {
            if !available.contains(*name) {
                lacks.push(name.to_string_lossy().into_owned());
            }
        }
        // SAFETY: as above.
        let families = unsafe { instance.get_physical_device_queue_family_properties(physical) };
        let family = (0..).zip(&families).find_map(|(index, family)| {
            let draws = family.queue_flags.contains(vk::QueueFlags::GRAPHICS);
            let accepted = |accept: &mut &mut Accept| accept(entry, instance, physical, index);
            (draws && lacks.is_empty() && accept.as_mut().is_none_or(accepted)).then_some(index)
        });
        let Some(family) = family else {
            if lacks.is_empty() {
                lacks.push("a usable graphics queue".to_owned());
            }
            problems.push(format!("{name}: lacks {}", lacks.join(", ")));
            continue;
        };
        let rank = match properties.device_type {
            vk::PhysicalDeviceType::DISCRETE_GPU => 3,
            vk::PhysicalDeviceType::INTEGRATED_GPU => 2,
            vk::PhysicalDeviceType::CPU => 0,
            _ => 1,
        };
        if best.as_ref().is_none_or(|(other, _)| rank > *other) {
            let choice = Choice {
                physical,
                family,
                properties,
                extensions: available,
            };
            best = Some((rank, choice));
        }
    }
    let none = || match problems.is_empty() {
        true => Error::new(STEP, "the driver found none"),
        false => Error::new(STEP, problems.join("; ")),
    };
    best.map(|(_, choice)| choice).ok_or_else(none)
}

/// What this crate itself needs and the device does not have.
fn lacking(
    instance: &ash::Instance,
    physical: vk::PhysicalDevice,
    properties: &vk::PhysicalDeviceProperties,
) -> Vec<String> {
    let version = properties.api_version;
    if version < vk::API_VERSION_1_3 {
        let (major, minor) = (
            vk::api_version_major(version),
            vk::api_version_minor(version),
        );
        return vec![format!("Vulkan 1.3 (it has {major}.{minor})")];
    }
    let mut features12 = vk::PhysicalDeviceVulkan12Features::default();
    let mut features13 = vk::PhysicalDeviceVulkan13Features::default();
    let mut features = vk::PhysicalDeviceFeatures2::default()
        .push_next(&mut features12)
        .push_next(&mut features13);
    // SAFETY: the physical device is the instance's, and has Vulkan 1.3, which knows the chained
    // structures.
    unsafe { instance.get_physical_device_features2(physical, &mut features) };
    [
        (features12.timeline_semaphore, "timeline semaphores"),
        (features13.dynamic_rendering, "dynamic rendering"),
        (features13.synchronization2, "synchronization2"),
    ]
    .into_iter()
    .filter(|(has, _)| *has == vk::FALSE)
    .map(|(_, name)| name.to_owned())
    .collect()
}
