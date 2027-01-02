# PetrelOS: notes for coding sessions

A mobile OS in Rust for the OnePlus 13. This file is public: nothing private goes in it. Private notes are in `CLAUDE.local.md` and `private/`, both gitignored.

## Commands

```sh
cargo fmt --check
cargo clippy --all-targets --all-features -- -D warnings
cargo test --all-features
cargo build --release -p petrel-init --target aarch64-unknown-linux-musl --features dev
```

`docs/booting.md` has the image build.

## Rules

- `docs/safety.md` is binding. Never flash, erase, switch slots or relock. Only `fastboot boot`.
- Ask the maintainer before every phone reboot and before anything that changes state on the phone.
- Never commit serial numbers, IMEI, MAC addresses, device dumps, keys or proprietary firmware.
- Commits follow Conventional Commits and each one builds. Work on `dev`; `main` gets only what was tested on the phone. Never force-push.
- Record design decisions in `docs/decisions.md`.
- Say where something was verified: PC, QEMU or phone.

## Layout

- `crates/petrel-init`: PID 1. The `dev` feature adds the USB development channel. `start.rs` runs what the image brings.
- `crates/petrel-image`: puts PetrelOS into a prebuilt kernel `Image` and packs a boot image. `mine` does it with the firmware of the phone on the cable.
- `crates/petrel-motion`: springs, finger speed and soft edges. No clock, no drawing.
- `crates/petrel-render`: draws with Vulkan. After changing a shader, run `tools/shaders.sh` and commit the `.spv` files. `plan.rs` decides what is blurred and what is kept, and needs no GPU.
- `crates/petrel-shell`: lock screen, home, recent apps, controls and all apps. `stage.rs` has the gestures, `ui.rs` the toolkit, `apps/` one file for each app, `flow.rs` lists that move, `keep.rs` what outlives a restart of the interface (add new settings there).
- `crates/petrel-files`: does what the shell asks for with files, on threads of its own. Only `/home` can be changed, and the kernel checks that (`disk.rs`).
- `crates/petrel-dex`: runs Android apps: a machine for DEX code in Rust, and our own classes of Java and Android in `runtime/src`. After a change there run `runtime/rebuild.py`. No unsafe code, no I/O. Its README says what works.
- `crates/petrel-native`: loads the libraries that apps bring for the processor, with the functions of Android's C library and JNI that they need. All of it is unsafe by nature, so it only runs in the locked process of an app. `tests/app/rebuild.sh` needs Android's NDK.
- `crates/petrel-android`: a locked process for each Android app, and the messages between it and the shell. Whatever starts apps calls `run_if_asked` first in `main`.
- `crates/petrel-window`: the shell in a PC window. `cargo run --release -p petrel-window`, or `-- shot <dir> [state]..` for pictures at the phone's resolution, also of a movement on its way (`opening@0.3`, or after taps: `calendar+305,360@8`) and of an Android app (`apk:FILE:open:200,300`).
- `crates/petrel-record`: packs pictures of the screen as H.264 in an MP4. No unsafe code. `cargo run --release -p petrel-record --example check -- DIR` compares it with ffmpeg and measures. `petrel-window record FILE.mp4 [state]` films the shell, and `film.rs` in `petrel-ui` does it on the phone.
- `crates/petrel-display`: the screen, through KMS. Shows memory drawn by the CPU, or the GPU's pictures.
- `crates/petrel-gpu`: opens Vulkan, and shares pictures and fences with the display.
- `crates/petrel-ui`: the shell on the phone's screen, with touch, keys, motor and light. `play` moves it by itself and measures.
- `crates/petrel-haptics`: short vibrations. Its test needs `/dev/uinput`: `cargo test -p petrel-haptics -- --ignored`.
- `crates/petrel-power`: what is known about the battery. A voltage is never turned into a level.
- `crates/petrel-wifi`: Wi-Fi: scan, WPA2, DHCP, and a thread for the interface to talk to. `tools/wifi-test.sh` tests it, only in a virtual machine.
- `crates/petrel-net`: what is asked of the internet, on threads of its own: HTTPS with rustls and Graviola, no C. `cargo run -p petrel-net --example get -- URL` tries it. `src/apps.rs` makes the connections of Android apps.
- `crates/petrel-bluetooth`: starts the Bluetooth chip, pairs, and makes keyboards, mice and game controllers work. `petrel-ui` connects it to the shell if the chip and its firmware are there. `tools/bluetooth-test.sh` tests it, only in a virtual machine.
- `crates/petrel-torch`: the camera light. Whoever restarts the phone switches it off first.
- `crates/petrel-gpu-demo`: test program for the GPU. `tools/package-gpu.sh` packs it for the phone.
- `kit/`: the guide in the kit for users, which `.github/workflows/kit.yml` puts together. No firmware may get into it.
- `boot/`: which kernel modules an image has, which it must never have, and what it starts by itself.

## State

Milestones 0 to 2 are done: PID 1, the USB channel, the power key, the screen at 120 Hz and ten-finger touch all work on the phone, and storage stays out of reach. The GPU draws the interface there too. See `docs/phone-tests.md` for the numbers.

## Next

Milestone 3, the system core. There is a toolkit, and PID 1 keeps programs running. IPC and apps as programs of their own are missing. The apps of milestone 4 run inside the shell until then.

## The shell's rules

- Only show what works. No made-up values, no buttons without a function.
- A page is described anew in each frame, and asks for its taps while it draws. What is seen is what can be touched.
- Everything that moves has its own spring, so all of it can move at once and be caught at any time.
- A list that changes uses `Flow`, so nothing jumps.
- An app closes only from the bottom edge.
