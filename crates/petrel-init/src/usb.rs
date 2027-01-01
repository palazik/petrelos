// SPDX-License-Identifier: GPL-3.0-or-later
//! The development USB gadget: a network link (NCM) and a serial port (ACM).
#![cfg(feature = "dev")]

use std::fs;
use std::io;
use std::os::fd::AsRawFd;
use std::os::unix::fs::symlink;
use std::path::Path;
use std::thread;
use std::time::Duration;

use rustix::net::{AddressFamily, SocketType, socket};

use crate::log::log;
use crate::progress::{self, Stage};

const GADGET: &str = "/sys/kernel/config/usb_gadget/petrel";
/// Made-up, locally administered addresses. The phone's gives it the fixed IPv6 link-local address
/// fe80::50:45ff:fe54:5201.
const PHONE_MAC: &str = "02:50:45:54:52:01";
const PC_MAC: &str = "02:50:45:54:52:02";

const DRIVER: &str = "/sys/bus/platform/drivers/msm-dwc3";

/// The running gadget, on this USB device controller.
pub struct Gadget {
    controller: String,
}

pub fn start() -> io::Result<Gadget> {
    let controller = wait_for_controller()?;
    progress::reached(Stage::SettingUpUsb);
    for (path, value) in [
        // pid.codes' test IDs: for private use, not for products
        ("idVendor", "0x1209"),
        ("idProduct", "0x0001"),
        ("strings/0x409/manufacturer", "PetrelOS"),
        ("strings/0x409/product", "PetrelOS development"),
        ("strings/0x409/serialnumber", "petrel"),
        ("functions/ncm.usb0/dev_addr", PHONE_MAC),
        ("functions/ncm.usb0/host_addr", PC_MAC),
        ("configs/c.1/strings/0x409/configuration", "development"),
    ] {
        let path = Path::new(GADGET).join(path);
        if let Some(parent) = path.parent() {
            fs::create_dir_all(parent)?;
        }
        fs::write(&path, value).map_err(|error| {
            io::Error::new(error.kind(), format!("{}: {error}", path.display()))
        })?;
    }
    fs::create_dir_all(format!("{GADGET}/functions/acm.usb0"))?;
    for function in ["ncm.usb0", "acm.usb0"] {
        symlink(
            format!("{GADGET}/functions/{function}"),
            format!("{GADGET}/configs/c.1/{function}"),
        )?;
    }
    fs::write(format!("{GADGET}/UDC"), &controller)?;
    let interface = fs::read_to_string(format!("{GADGET}/functions/ncm.usb0/ifname"))?;
    bring_up(interface.trim())?;
    log!(
        "usb: gadget on {controller}, network interface {}",
        interface.trim()
    );
    Ok(Gadget { controller })
}

/// Whether a PC has set up the gadget and is still there.
pub fn is_connected() -> bool {
    let Ok(controllers) = fs::read_dir("/sys/class/udc") else {
        return false;
    };
    controllers.flatten().any(|controller| {
        fs::read_to_string(controller.path().join("state"))
            .is_ok_and(|state| state.trim() == "configured")
    })
}

impl Gadget {
    /// Returns once the PC has set up the gadget. Until then, starts the connection over from time
    /// to time.
    pub fn wait_for_pc(&self) {
        progress::reached(Stage::WaitingForPc);
        let mut last = String::new();
        for tick in 1_u32.. {
            let path = format!("/sys/class/udc/{}/state", self.controller);
            let state = fs::read_to_string(path).unwrap_or_default();
            if state != last {
                log!("usb: {}", state.trim());
            }
            if state.trim() == "configured" {
                return;
            }
            last = state;
            // Somebody who pulled the cable does not need it ten times a minute. After the first
            // minute it looks less often, too, because that wakes the phone up.
            let (pause, again) = if tick < 600 { (100, 100) } else { (1000, 300) };
            if tick % again == 0 {
                set_role(Path::new(DRIVER), "none");
                thread::sleep(Duration::from_millis(500));
                set_role(Path::new(DRIVER), "peripheral");
            }
            thread::sleep(Duration::from_millis(pause));
        }
    }
}

/// Writes the role of every controller `driver` runs, and returns how many there are.
///
/// The driver normally learns the role from the charger firmware, which is on the phone's storage.
fn set_role(driver: &Path, role: &str) -> usize {
    let Ok(devices) = fs::read_dir(driver) else {
        return 0;
    };
    let mut count = 0;
    for device in devices.flatten() {
        let mode = device.path().join("mode");
        if mode.exists() {
            count += 1;
            match fs::write(&mode, role) {
                Ok(()) => log!("usb: {} set to {role}", mode.display()),
                Err(error) => log!("usb: {}: {error}", mode.display()),
            }
        }
    }
    count
}

/// Two things to wait for. The driver starts some time after its module is loaded, when the last of
/// its suppliers is there. And it creates the device controller only once it has a role.
fn wait_for_controller() -> io::Result<String> {
    progress::reached(Stage::WaitingForUsbDriver);
    let mut has_role = false;
    loop {
        if !has_role && set_role(Path::new(DRIVER), "peripheral") > 0 {
            has_role = true;
            progress::reached(Stage::WaitingForUsbController);
        }
        if let Some(entry) = fs::read_dir("/sys/class/udc")?.flatten().next() {
            return Ok(entry.file_name().to_string_lossy().into_owned());
        }
        thread::sleep(Duration::from_millis(100));
    }
}

fn bring_up(interface: &str) -> io::Result<()> {
    let socket = socket(AddressFamily::INET6, SocketType::DGRAM, None)?;
    // SAFETY: ifreq is plain data, for which all zeroes is a valid value.
    let mut request: libc::ifreq = unsafe { std::mem::zeroed() };
    if interface.len() >= request.ifr_name.len() {
        return Err(io::Error::other("interface name too long"));
    }
    for (to, from) in request.ifr_name.iter_mut().zip(interface.bytes()) {
        *to = from as libc::c_char;
    }
    request.ifr_ifru.ifru_flags = libc::IFF_UP as libc::c_short;
    // SAFETY: SIOCSIFFLAGS reads an ifreq, which is initialised and outlives the call.
    if unsafe {
        libc::ioctl(
            socket.as_raw_fd(),
            libc::SIOCSIFFLAGS as _,
            &raw const request,
        )
    } != 0
    {
        return Err(io::Error::last_os_error());
    }
    Ok(())
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn a_driver_without_devices_has_no_role_to_set() {
        let driver = std::env::temp_dir().join(format!("petrel-usb-{}", std::process::id()));
        assert_eq!(set_role(&driver, "peripheral"), 0, "driver not loaded");
        fs::create_dir_all(&driver).unwrap();
        fs::write(driver.join("bind"), "").unwrap();
        assert_eq!(set_role(&driver, "peripheral"), 0, "no device yet");
        fs::create_dir(driver.join("a600000.ssusb")).unwrap();
        fs::write(driver.join("a600000.ssusb/mode"), "none").unwrap();
        assert_eq!(set_role(&driver, "peripheral"), 1);
        let mode = fs::read_to_string(driver.join("a600000.ssusb/mode")).unwrap();
        fs::remove_dir_all(&driver).unwrap();
        assert_eq!(mode, "peripheral");
    }
}
