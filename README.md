# PetrelOS

A mobile operating system for the OnePlus 13, with a userspace written from scratch in Rust. It is not an Android ROM, a Linux distribution, or a skin over either. The kernel is Linux.

Named after the petrel, a seabird that glides just above the waves.

![The interface at different hours, with recent apps, notes and settings](docs/pictures/interface.webp)

**Status: early. It starts on the phone, and its interface runs there, drawn by the GPU and moved by your fingers. It is not a phone you can use yet: no calls or sound, and nothing is kept after a restart.**

| | State |
|:--|:--|
| Putting our own `/init` into a prebuilt 6.18 kernel | Works on the phone |
| `petrel-init` (PID 1), USB development channel | Works on the phone ([tests](docs/phone-tests.md)) |
| Screen (1440x3168 at 120 Hz) and touch (ten fingers) | Works on the phone |
| Drawing with the GPU, through Mesa's Turnip | Works on the phone |
| Lock screen, home, recent apps, controls, power menu | An earlier version ran on the phone, this one on a PC |
| Clock with alarms, Calendar with reminders, Notes, Draw, Files, Calculator, Monitor, Settings, and a game | Work on a PC |
| Search, notices, several home pages, folders, your own look, keyboards for ten languages | Work on a PC |
| Weather, and a web reader with downloads | Work on a PC. Pages are read, not run: no scripts, no logins |
| A battery page with a graph and an honest estimate, and a battery saver | Work on a PC |
| Selecting, copying and pasting text, and undo in Notes | Work on a PC |
| Shortcuts: two taps for the screen, power pressed twice, two buttons on the lock screen | Work on a PC, except for the power key, which is not tested yet |
| Apps that ask for the passcode, 4 to 8 digits, and notices for each app | Work on a PC |
| Larger text in Notes and Web, bold text, less movement | Work on a PC |
| Recording the screen as an MP4, without sound | Works on a PC, with the real renderer. Not tried on the phone yet |
| Starting the interface without a PC | Works in QEMU |
| Vibration, torch, battery level | Work on the phone |
| Volume keys, and screenshots with power and volume down | Work in a virtual machine |
| Small and middle-sized Android apps (`.apk`), run by our own code and installed from Files | 21 tried ones open on a PC ([what works](crates/petrel-dex/README.md)) |
| Wi-Fi with WPA2 | Works on the phone, and starts by itself |
| A kernel with room for all of this (same source and configuration) | Works on the phone |
| Bluetooth for keyboards, mice and game controllers | Written, with its pages in the settings. Tested only with pretended devices in a virtual machine |
| Sound, calls, storage | Not there yet |

To try the interface on a Linux PC with Vulkan: `cargo run --release -p petrel-window`.

## On your OnePlus 13

The phone's firmware may not be passed on, so there is no finished image to download. The [kit](kit/README.txt) makes one instead: a program for Linux or Windows copies the firmware from your own phone, which must run Android with root, and puts it together with the rest. It only reads from the phone.

The kit comes from the [Kit workflow](https://github.com/palazik/petrelos/actions/workflows/kit.yml). Its program was tested against a copy of one phone's files, not yet on a phone.

## How it runs

`fastboot boot` loads one image into the phone's memory. Nothing is flashed, and restarting the phone brings Android back. See [docs/booting.md](docs/booting.md), and read [docs/safety.md](docs/safety.md) first.

## What is open and what is not

All code in this repository is free software. The kernel is [op13_kernel_6.18](https://github.com/palazik/op13_kernel_6.18), under GPL-2.0. The phone's own firmware (GPU, DSPs, modem, Wi-Fi, touch controller) is proprietary. PetrelOS does not include or distribute it.

## Building

With [rustup](https://rustup.rs):

```sh
cargo test --all-features
cargo build --release -p petrel-init --target aarch64-unknown-linux-musl --features dev
```

[docs/booting.md](docs/booting.md) explains how to make an image from that.

## License

GPL-3.0-or-later. See [LICENSE](LICENSE).
