# Booting

Read [safety.md](safety.md) first. The bootloader must already be unlocked. Unlocking erases the phone.

The [kit](../kit/README.txt) makes an image with everything in it. What follows is for development.

## Making an image

1. Get `Image` from the AnyKernel3 zip of kernel release [test-102](https://github.com/palazik/op13_kernel_6.18/releases/tag/test-102). Do not flash the zip.
2. Build `petrel-init`, then:

```sh
cargo run --release -p petrel-image -- build \
    --kernel Image \
    --init target/aarch64-unknown-linux-musl/release/petrel-init \
    --modules boot/modules-phone.txt --deny boot/modules-deny.txt \
    --cmdline "petrel.failsafe=60" \
    --out out/petrel-boot.img
```

The kernel release has its drivers built in as an initramfs, which it unpacks after the phone's own ramdisks. `petrel-image` replaces that archive inside `Image` with PetrelOS and the drivers it needs, so no kernel build is necessary.

## Starting it

```sh
adb reboot bootloader
fastboot getvar current-slot
fastboot boot out/petrel-boot.img
```

The bring-up image draws nothing: the bootloader's logo stays on the screen.

## An image that starts by itself

The image above waits for a PC. With programs in it, PetrelOS loads its drivers and starts the interface alone:

```sh
tools/package-gpu.sh <Turnip directory> <firmware directory>
cargo run --release -p petrel-image -- build \
    ... \
    --system out/gpu --start boot/start-phone.txt \
    --cmdline "petrel.failsafe=180 petrel.clock=SECONDS petrel.zone=MINUTES"
```

- **Such an image contains the phone's firmware. Never publish it.**
- With Wi-Fi or the battery it needs more room than test-102's `Image` has: see `kernel/README.md`. Their drivers are in `boot/modules-wifi.txt` and `boot/modules-battery.txt`, and the start file gets `extra battery` and `extra wifi` at its end. Folders in `--system` stay folders: the Wi-Fi firmware belongs in `peach/` and `wlan/`.
- PID 1 starts a program again when it ends. After five failures in a minute it gives up, and restarts the phone twenty seconds later, unless a PC is connected. It does the same if a driver group fails.
- If the interface shows no sign of life for 20 seconds, PID 1 stops it and starts it again. The first sign after a start may take 40 seconds. After five times in a row without two minutes of work in between it gives up, as above.
- The phone's clock cannot be set and counts from an unknown start. `petrel.clock` is how far it is behind the real time. It was the same in four starts, to within a second. To find it, compare `setting system clock to` in PetrelOS' kernel log with the PC's time.
- `petrel.zone` is the local time's distance from UTC.

## Getting back to Android

Any of these restarts into Android, since nothing was flashed:

- Hold **Power** for half a second and choose Restart, if the interface runs.
- Hold **Power** for about a second and a half if it does not run, or for five seconds if it does.
- Wait: with `petrel.failsafe=60`, PetrelOS restarts after 60 to 110 seconds unless somebody connects or touches the screen.
- If it hangs, hold **Power + Volume Up** until the screen goes dark and the logo returns.

If Android does not come back, stop and report what is on the screen. Do not flash anything.

## When it shows nothing

The failsafe adds 10 seconds for each stage of start-up that was reached (`crates/petrel-init/src/progress.rs`), so the time until the restart tells where it stopped:

| Seconds after the base time | PetrelOS was |
|--:|:--|
| 0 | loading kernel modules |
| 10 | waiting for the USB driver |
| 20 | waiting for the USB device controller |
| 30 | setting up the USB gadget |
| 40 | waiting for the PC to configure it |
| 50 | ready, but nobody connected |

Android cannot show the kernel log of that boot: the two kernels keep it at different addresses.

## The development channel

NetworkManager needs to be told that this link has no DHCP, or it drops the address every 45 seconds:

```sh
nmcli connection add type ethernet con-name petrel-dev 802-3-ethernet.mac-address 02:50:45:54:52:02 \
    ipv4.method disabled ipv6.method link-local
```

Images built with the `dev` feature are a USB network adapter to the PC. It gives root to anyone with the cable, so releases must not have it.

```sh
nc fe80::50:45ff:fe54:5201%<interface> 7770
```

`help` lists the commands. `put` and `run` start new programs without a restart.

## Testing the GPU

`tools/package-gpu.sh <Turnip directory> <firmware directory>` builds the demo, collects its files in `out/gpu`, and prints the commands for the development channel, in order. It does not talk to the phone. Turnip comes from the Mesa workflow; the firmware is on the phone's `vendor` partition and must never be published.

On a PC, `petrel-gpu-demo offscreen` draws into memory and compares every pixel with the CPU's result. `tools/gpu-test.sh` also uses a virtual screen, and is for a virtual machine or CI: it would take over a real one.
