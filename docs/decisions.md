# Decision log

Newest first. Each entry says what was decided, why, and what it rests on.

## 2027-01-02: Libraries of Android apps run natively, in the same lock

An app's own libraries are ARM64 code for Android. `petrel-native` loads them itself instead of using Android's loader and C library, which would mean shipping a part of Android. What they call goes to the C library that we link anyway, where it is the same, and to functions of ours where it is not.

Two choices are about safety:

- The machine in `petrel-dex` stays without unsafe code. It talks to a library over a narrow interface (`Bridge`) and never runs it on its own stack. Each Java thread has a real thread as its partner there.
- The lock of an app's process has two steps now. In the first one it may still turn memory into code, but nothing of the app has run. Its libraries are laid out then. The second step takes that away for good. Apps with libraries may have threads, pipes and timers besides; apps without them get exactly what they had before.

Tested on a PC and on an ARM64 server, not on the phone.

## 2027-01-02: Android apps run on the second machine, and the first one is gone

`petrel-dex` runs all apps now. `petrel-apk` is removed, and its test apps are tests of the new machine. All 21 apps from F-Droid that we try open, among them some with AppCompat and one with Jetpack Compose; the old machine ran three.

- **Landscape.** An app that wants a wide screen gets one, and the shell draws it turned by a quarter. PetrelOS itself stays upright.
- **What is drawn twice is kept.** Shapes that the GPU cannot draw by itself are drawn by the engine in memory. They are kept by how they look and not by where they are or how faint, so scrolling and fading cost nothing. A touch lights up with plain boxes instead of cut circles for the same reason.
- **The background waits for the screen.** Threads of an app get about 3 ms in each frame, not 17.

Times before and after on the same PC, for 95 of 100 frames: BobBall 13.2 and 0.7 ms, Dicer 17.5 and 0.3 ms, Chibe 10.7 and 4.4 ms, Crossword 38.3 and 10.2 ms. Before and after, 19 of 21 apps gave the same picture to the last pixel, and two differ by a rounding. Tested on the PC only.

## 2027-01-02: The screen is recorded by our own encoder, and the screen goes first

A tile in the controls and the menu of the power key record the screen. A red sign in the status bar shows the time and ends it with a tap. The film is an MP4 in Videos.

- **Encoder.** `petrel-record` writes H.264 (Constrained Baseline) in safe Rust. The chip has an encoder of its own, but that needs a driver and firmware that we do not load. Ours has what an interface needs: parts that stay cost nothing, and parts that move by whole pixels are found again. It has no half pixels and no deblocking, so a noisy camera picture would be large or coarse.
- **Nobody waits for it.** The GPU makes the small picture at the end of a frame that it draws anyway. A thread with lower priority waits for that, packs it and writes. With all three buffers in use, the film misses a picture and the screen does not. The last picture of a movement is always in it.
- **Time.** Each picture has its own time, at most 60 in a second. While nothing moves there are none.
- **Size.** Half of each side (720x1584), or all of it, which misses more pictures.
- **The file.** It is written in pieces of a second or more, so what is there can be played if the phone stops. At the end it gets a usual table, for players that want one.
- **When it ends by itself.** When the screen goes off, when the interface ends, at 1 GB, and with less than 2 GB of free memory. For the last two it says so. Files are in memory, so a restart deletes them.
- **Secrets.** While a passcode or a hidden password is typed, no key lights up and no finger is shown. Everything else on the screen is in the film, notices too.
- **What is missing.** Sound, and a player: Files says that a computer can play it.

The crate is built with `opt-level = 3`. The `s` of the others made it about fifteen times slower.

Every picture of five kinds of films is the same, bit for bit, in our encoder and in ffmpeg's decoder. On the PC, a laptop that saves power, packing took 4 to 13 ms for each picture of 720x1584 with four threads, 19 ms for pure noise. Tested on the PC only: how fast the phone is at it is not known.

## 2027-01-01: Larger text where somebody reads, bold text everywhere

The settings have a page "Accessibility".

- **Size.** Four sizes, for Notes and for pages in Web. Those are made of lines that can break anew. The rest of the interface places each row and label by hand, so larger letters would run into each other there; that needs rows that grow, and is not done.
- **Bold.** The font has every weight, so all text is asked for 130 units heavier, at the one place that shapes it.
- **Less movement.** Apps fade in where they stay, and pages within an app fade over each other. What a finger moves still follows it, because it would feel stuck otherwise.

Tested on the PC.

## 2027-01-01: Apps can ask for the passcode, each on its own

With a passcode, the page "Lock screen" in the settings has a list of apps that ask for it when they are opened. Such an app is not drawn at all before that, neither open nor as a card among the recent apps, so nothing of it can be seen for a moment. Its notices only say its name, search finds nothing in it, and a locked calendar tells no events on the home and lock screens. It is locked again as soon as somebody leaves it or the phone is locked. Typed on the lock screen, the passcode counts for the app that is in front then.

- **The settings.** They are locked as soon as another app is, or anybody could take the lock away there.
- **Length.** A passcode has 4 to 8 digits. The dots show how many, and the last one is enough: no key to confirm. The wait after wrong ones is the same as on the lock screen and counts for both.
- **Notices.** They can be switched off for each app that has some. Alarms and timers still ring.
- **What it is not.** Nothing is encrypted, and a locked Notes can still have been saved to Files.

Tested on the PC.

## 2027-01-01: Shortcuts are chosen, and the lock still counts

A page "Gestures" in the settings says what quick presses do: two taps on an empty part of the home or lock screen switch the screen off (off at first), the power key pressed twice does nothing, lights the torch or opens an app, and so do two round buttons at the bottom of the lock screen. An app that is opened from there asks for the passcode first; the torch does not.

- **No delay.** The first press of the power key lets the picture sink at once, as before. If a second one comes within half a second, the picture comes back and the action follows, also if the screen was dark by then.
- **Left out.** A one-handed mode needs a second set of coordinates for fingers, hits and the blurred layers, so it is a work of its own. Holding both volume keys does nothing, because one of them already takes part in screenshots.

Tested on the PC. The double press was only compiled for the phone, and not pressed on it.

## 2027-01-01: One way to select text, and a clipboard that stays in memory

Every text that can be written selects in the same way, because one part draws it (`marking.rs`): a tap places the cursor, a held word gets two handles, and a bar offers to cut, copy, paste and select all. The app only says where its letters are. Web pages can be selected too, from one paragraph to the next.

- **Out of the way.** The bar is above the selection, or below it if there is no room, and never under the keyboard or the clock. It goes while a finger holds something and while the page scrolls. A lens above the finger shows the line.
- **Clipboard.** It is one text in the memory of the interface. It is not written to the file that outlives a restart, and nothing empties it without being asked. What is typed as a password is never copied from its field, not even with Ctrl+C.
- **Undo.** Notes remember changes and not copies of the text: up to 400 of them, and what was typed is taken back word by word. This is not kept when the interface restarts. Files have no undo yet.
- **Real keyboards.** Ctrl with C, X, V, A, Z and Y.

Tested on the PC.

## 2027-01-01: The battery page says only what was measured

`battery.rs` keeps what the phone said about its battery since it started, and when the screen was on. The page in the settings draws exactly that. Voltage, temperature and the like are left out if the phone does not name them, and there is no "health" and no share for each app, because nothing measures those.

- **Time left.** It is worked out from the last stretch without a charger, and only once that has at least 15 minutes and three whole steps of the level. Before that the page says that it does not know yet. Charging is estimated only up to 80 %, since it slows down after that in a way that we have not measured.
- **Saver.** It lowers the frame rate to 60 Hz, leaves out the blur, dims, shortens the time until the screen goes off, asks less often in the background, and lowers the floor for the GPU. None of it writes over a setting: each value is worked out from what the user set and whether the saver is on, so nothing has to be put back when it ends. Whoever turns one of them up again while it is on keeps that.
- **By itself.** At 15, 20 or 30 %, and it ends with the charger. Switched off by hand, it stays off until the next charge.

Tested on the PC. What it saves was not measured on the phone.
## 2027-01-01: The next machine for Android apps has its classes in Java

`petrel-apk` does each part of Android by name, in Rust. Apps with Google's AppCompat library inside extend, inspect and override hundreds of framework classes, and a list of names cannot give them that: 21 small apps together refer to 1067 classes and 9507 of their members. So the next machine, `crates/petrel-dex`, runs framework classes of our own, written in Java from the documented behaviour, with short native methods in Rust below them.

It is not finished. Java itself and the graphics classes work, views and activities do not exist. So it is a crate beside `petrel-apk`, which still runs all apps, and nothing uses it. It replaces `petrel-apk` only when BobBall, Crossword and Shorty look and work on it as they do now. Whether it will be faster is not known: nothing was measured.

Tested on the PC only: a program that uses a bit of everything from `java.*` gives the same text as a real JDK 21. The last digits of `Random.nextGaussian` can differ.

## 2027-01-01: Web pages are read, not run

A browser engine is millions of lines, and none fits here. So `Web` shows what a page says and not how it looks: headings, text, lists, links, pictures, and files to save. It runs no scripts, keeps no cookies and sends no forms, and says so on pages that need them.

- **Reading.** `petrel-net/src/tags.rs` cuts the page into tags once from start to end, and `html.rs` turns them into blocks with a stack of limited height. There is no tree and no recursion. The worst 4 MB that we could think of take 3 seconds on a thread of their own, and a long article a tenth of one without optimizations. Menus go behind the text if the page marks them, or if many links stand before the first paragraph.
- **Addresses.** `https` comes first. Without encryption only if somebody asks for it, and then the bar says so. Pages from the internet cannot load pictures from the network at home. What is no address is searched for with the script-free page of DuckDuckGo.
- **Pictures.** PNG, JPEG and WebP, with decoders in Rust (`zune-jpeg`, `image-webp`). They are asked for when they come near the screen.
- **Downloads.** Files are in memory, so the free memory is checked before and every 4 MB, and 512 MB of it are never taken. Up to two go at once, and a stopped one leaves nothing behind.
- **Letters.** The font has only Latin ones. A page with others says that they are missing.

Tested on the PC with real pages and with made-up hostile ones. Not tested on the phone.

## 2027-01-01: The internet has one door, and no C behind it

`crates/petrel-net` is the only part that asks servers for anything. The shell queues questions, threads answer them, and a wake-up tells the main loop, as with files. Every question has limits for time and size and can be given up. It sends no cookies, no referrer, and `PetrelOS/0.1` as its name.

- **TLS.** `rustls` with `rustls-graviola`: there is no C cross compiler for the phone, and the usual providers need one. Graviola is by the author of rustls and uses the formally verified assembler of s2n-bignum. `rustls-rustcrypto` still says of itself that it is an alpha. Root certificates are Mozilla's, compiled in (`webpki-roots`).
- **Time.** Certificates need a clock that is right. `petrel-wifi` asks a time server after it joined; an encrypted question waits for that for up to 8 seconds and then tries anyway. The chip that keeps the time without power is not written.
- **Weather.** From Open-Meteo.com: free, without a key or an account. Nothing is asked before somebody chose a place. After that, the app asks for all places while it is open, and the home screen for the first one every 20 minutes while the screen is on, unless that is switched off in the app.

Tested on the PC with real servers, and with a server of the tests' own. Not tested on the phone.

## 2027-01-01: What the user set up outlives a restart of the interface

The interface can be replaced and can fail while the phone goes on. So it writes settings, the passcode, alarms, events, timers, notes, drawings, places for the weather, bookmarks and the history of Web, icon places and installed apps to `/run/petrel/kept`, and the next one reads them (`keep.rs`). That file is in memory and only root can read it. Restarting the phone still forgets all of it, because nothing may be written to its storage.

What rings goes on ringing. Times are kept by the wall clock, because the clock that never jumps begins anew. Everything read is checked: a damaged file costs what is damaged, and nothing else.

## 2027-01-01: Alarms, reminders and notices, without sound

An alarm or a reminder lights up the screen and vibrates. There is no sound yet, and the app says so. The phone has to stay on: nothing wakes it from being switched off. Notices come only from things that happened: the battery, a lost network, a device that connected, a missed alarm, a saved screenshot, files that were copied, an app that was installed, an event.

Notices and the next event on the lock screen have one switch. Five wrong passcodes lock the keypad for 30 seconds, and every further one for twice as long. The passcode keeps other people out of the interface. It encrypts nothing.

## 2027-01-01: Folders on the home screen

An icon that is dropped onto another makes a folder with it, and one that is held beside another for a moment takes its place, as before. An app in a folder keeps a hidden place of its own on the pages, so nothing has to be made when it leaves, and the last app gets the folder's place. Up to 8 folders with 12 apps each. An open folder is the same icon grown into a panel, so an app that closes flies back into it.

## 2027-01-01: Lists move

A list that changes keeps its rows apart by a key (`flow.rs`). New rows make room, those that leave close the gap, and the others slide when the order changes. A row that leaves cannot be touched any more. Folders with many files do the same with one spring for all lines, and draw only what is seen.

## 2027-01-01: The keyboard's languages are those the font can write

Ten layouts with Latin letters. The font has no Cyrillic or Greek, so these are missing. A held key offers its accents, those of the chosen language first, with the likeliest one right above the key. There are no word suggestions: that would need a dictionary for each language.

## 2027-01-01: Screenshots are files in Pictures

The power key together with volume down saves what was drawn last, read back from the GPU, and not what the display shows: the kernel's display driver would have to be stopped for that. Packing it as PNG happens on a thread of its own. The screen flashes, and a small print of the picture waits in the corner for a few seconds. A tap opens the file, but not past the lock. Like all files it is in memory, and gone after a restart. Seen working in a virtual machine, with virtual keys. Not tested on the phone.

## 2027-01-01: Android apps run on our own code, in locked processes

The wish was native `.apk` support. Android's own runtime needs its services, SELinux policy, binder and hundreds of megabytes of libraries, which would be Android inside PetrelOS. So `petrel-apk` reads the app's code and does the work of the parts of Android that it calls. Only simple apps work, and each one says what it lacks. Google's libraries and native code are far away.

An app is somebody else's code, so it does not run where the interface runs. Each one has a process of its own, which locks itself before it reads the app: no user, no capabilities, an empty folder as its whole file system, no network, and only the system calls that computing and answering need. It talks through two pipes. The interface checks all it gets, takes one frame at a time, and stops an app that does not answer for 10 seconds.

What an app saves is kept in memory and is gone after a restart, like all files so far.

Tested on the PC, with tests that try to break out, and with real apps. `petrel-android-check` also passes in QEMU with the phone's kernel, which is built without namespaces for users, processes and messages. Not tested on the phone.

## 2027-01-02: Android apps reach the internet through somebody else

An app's process still has no network of its own. It asks for names, connections and bytes in messages, and `petrel-net` outside makes the connections, one thread for each. So the lock of the process stays as tight as it was.

- **The user decides.** An app that wants the internet gets it, and a switch on its page takes it away, which closes everything that is open at once. The shell's side enforces this, not the app's process.
- **Not everything can be called.** The phone's own addresses are refused, so an app cannot talk to what runs here. Devices at home are allowed, because apps for them exist.
- **Encryption is done outside.** It always checks who the other side is, with the same roots as the browser. Apps that come with trust of their own, or with none, cannot make that weaker. So servers with a certificate of their own cannot be reached yet.
- **There is a window.** An app that does not read gets no more than 256 KB, and one that does not wait can send no more than that.

Tested on the PC: with servers of our own, and with Currency, which got the rates of the day. Not tested on the phone.

## 2027-01-02: What an app may do to the phone around it

An app says what it wants, and the shell decides.

- **Notices** are shown with the name of the app in front, and each app has a switch for them. The app is not told about the switch.
- **The clipboard** can be read only by the app in front, and only when it asks. Each time a line says so.
- **Links** open in Web, also only for the app in front, and only `http` and `https`.
- **Files** are chosen by the user in Files, which opens for that. The app gets a number for each, and asks for the contents by it; where a file is, it does not learn. It can write only what was opened for that or made by "Save here". The numbers are forgotten when its process ends. A file may have 16 MB.
- **Open with.** The details of a file list the apps whose manifest says that they can show its type, and those that take it from others. Nobody is asked before, and the app gets this one file. The type comes from the end of the name.
- **Icons.** The process that looks at a package also draws its icon, since many are drawings and not pictures. An icon with a front and a back covers the whole tile and gets its corners. Code of the app does not run for that.
- **No Android app comes with the system.** An image holds none that the person who built it did not put into `apps`. People install their own: a link in Web saves an `.apk` to Downloads, and its notice leads to Install.
- **In the background** an app rests, as before. Only one whose service shows a notification goes on, at most ten times a second, until the service ends or its card is thrown away.

Tested on the PC with an app of our own. Not tested on the phone.

## 2027-01-01: Bluetooth on the kernel's stack, with a chip start of our own

`crates/petrel-bluetooth` finds devices, pairs with them, and makes keyboards, mice and game controllers work. Nothing of it was tested on the phone, with a real chip or with a real device.

- **The chip.** The kernel's driver for Qualcomm's chips needs a description in the device tree that the phone does not have. So `chip/` does its work: power, version, patch, settings, speed, and then the kernel's plain H4 line discipline takes the serial port. The order and the numbers are those of Linux's `btqca.c` and `hci_qca.c`; the code is our own, because theirs is GPL-2.0-only.
- **Power.** `/dev/btpower` gets one request, on or off. Its others can write to cells that keep their contents, or stop the kernel. Loading the driver writes nothing (read from its machine code). It also adds a switch to rfkill that turns the chip on, so nothing may ever unblock "all" there.
- **Sleep.** H4 does not know the chip's way of falling asleep. It is switched off in the settings before they are sent, and the serial driver is told to stay awake. Both cost power while Bluetooth is on. How much is not known.
- **Files.** The patch is `brhbtfw20.tlv` or alike, by the chip's version, and the settings `brhbtnv20.bin` or the variant for the board. If the expected name is missing and there is exactly one other candidate, that one is used, and the log says so. We have not seen the phone's files yet.
- **The address** is made up at every start of the phone, like for Wi-Fi. Keys stay in memory, because there is no storage. So devices have to be paired again after a restart.
- **Pairing.** Nobody can find the phone, and only paired devices can connect. `Command::Pair` is the user's yes: a device without display and keys is then paired without a question, and nothing proves that it is the right one. Questions from any other device are refused.
- **Input.** Classic devices go to the kernel's `hidp`. For Low Energy a thread of ours reads the reports and gives them to `/dev/uhid`, because the kernel has no driver for that. Mice that change their address come back only if the kernel is told to give the chip their key (`Set Device Flags`).
- **In the interface** there is no sign of Bluetooth unless the chip's device and its firmware are there. The settings have a page for it, a device's own page, and one for pairing that shows the number or asks for it; leaving that page is a "no". Codes are never written to a log.
- **Keyboards and mice** (`petrel-input/src/desk.rs`) are read from the kernel directly, by their bus, so those on a USB cable would work too. Keys write as on an English (US) keyboard. The mouse's button and wheel are fingers for the shell, so nothing in it had to change. A key for power or volume on them does nothing. Nothing uses game controllers yet.
- **Left out:** sound, because the phone has none yet, files, and tethering. Other devices can be paired, but `Device::usable` says that they are of no use.

Seen working in a virtual machine (Linux 7.1, not the phone's 6.18) with `tools/bluetooth-test.sh`: pretended controllers and devices, but the kernel's real Bluetooth on both sides. All kinds of pairing, wrong codes, input and the keyboard's light, coming back, off and on again, and the whole way from a pretended chip on a serial line to a mouse that moves. A pretended chip only does what we think that a real one does.

## 2027-01-01: The same kernel, built with more room

Drivers, battery firmware and Wi-Fi firmware need about 36 MB, and test-102's `Image` has room for 26.7 MB. `.github/workflows/kernel.yml` builds the same commit with the same sources again and puts 40 MiB of noise into its initramfs, which `petrel-image` takes out later. See `kernel/README.md`. Reading the firmware from the phone instead would have needed storage drivers, and the maintainer decided against that.

Its configuration is the same but for the path of the initramfs, and all 685 modules are the same but for their signatures and build marks. An image with everything takes 46 of 69 MB. `tools/qemu-test.sh` passes with it. Not tested on the phone.

## 2027-01-01: Wi-Fi starts by itself, under a made-up address

Tested in a virtual machine, except for what only the phone's driver does.

- `extra wifi` in the start file loads the drivers and tells them that the firmware is there. Before that, PID 1 switches the driver's own recovery on. Without it the driver restarts the whole phone when the chip does not answer in time (test 9), so if that cannot be done, the chip stays off.
- The driver asks the modem for the phone's address for 11 seconds, and the modem does not run. `@rename` hides the setting that makes it ask.
- `petrel-wifi` makes up a random address at every start of the phone. Nothing can be stored, so it cannot be kept for a network. Places that only let known devices in will ask again.

## 2027-01-01: The time comes from the internet

Once Wi-Fi is up, `petrel-wifi` asks `time.cloudflare.com`, or else `time.google.com`, and sets the kernel's clock. It asks again once a day. Only the kernel's clock changes: the phone's own one stays as it is, for Android. `petrel.clock` still helps until there is a network.

The question holds nothing but a random mark. The answer is not signed, so somebody who controls the network can give a wrong time, and nothing may rely on it. The time zone is not known from this and still comes from the image or the settings.

Tested on the PC against the real server, without setting the clock there, and with a clock that is set in a virtual machine (`tools/wifi-test.sh`).

## 2027-01-01: Full GPU speed for heavy pictures

On the phone, 0.3% to 6% of the frames came late, with about the same median times. The display wants a picture some time before it shows it, and one in a hundred took 7.7 of the 8.3 ms. So when a picture takes more than 60% of the time there is, the GPU gets the highest speed that PID 1 allows, until nothing moves any more.

This is a guess at the cause, not tested on the phone. `petrel-ui` now also prints the GPU's times for late frames alone. If they are no longer than the others, the cause is something else.

## 2027-01-01: Files are in memory, and only `/home` can be changed

PetrelOS runs from RAM, and the phone's storage stays out of reach. So the Files app works in `/home` of the root file system, which is gone after a restart, and says so under the free space. It never opens a block device and never mounts anything.

The shell does no I/O. It asks questions (`petrel_shell::FileCommand`), and `petrel-files` answers from two threads: one looks, one copies, moves and deletes. The phone, the PC window and the tests use the same code.

- **The kernel keeps changes inside `/home`.** Every change opens its folder with `openat2` relative to `/home`, with `RESOLVE_BENEATH`, `RESOLVE_NO_SYMLINKS` and `RESOLVE_NO_XDEV`, and works on that descriptor. A check of the path before the change could be outrun by a link that is put there in between.
- **Links are followed to look, not to change.** Deleting or copying a link means the link.
- **`/dev`, `/proc` and `/sys` only show names**, because reading some files there has effects. So does every file system of the kernel, wherever it is mounted.
- **Memory is not filled up.** All programs need it too, so 512 MB of it do not count as free.
- **Pictures** are PNG, scaled down to at most 2047 pixels on the longer side, and go to the GPU in strips over a few frames. One is shown at a time, with the shader that was there already.

Files that end in `.apk` go through `open_apk` in `apps/files.rs`, which shows their details for now.

Works on a PC. Not tested on the phone yet.

## 2027-01-01: Blur is drawn small, and comes and goes with the finger

Checked on a PC with pictures and tests, not on the phone yet.

Things that come in front push what is behind them out of focus: an app the home screen, cards the wallpaper, the controls everything. How far is worked out from the springs that move them, so it follows the finger, and can be caught and turned around. Unlocking goes out of focus and back in, because lock screen and home screen are both sharp at rest and share one wallpaper.

A scene is one list with up to two veils in it: one between the home screen and the apps, one in front of all that. A veil blurs what is before it in the list:

1. That is drawn at half of the screen's width, or at a quarter where the blur is strong, and shrunk only as far as needed.
2. The two nearest levels are mixed into one soft picture at a quarter of the width. The veil, and the glass on it, read that once for each pixel.
3. The first step of a blur is a crossfade over the sharp picture, which is drawn straight to the screen. From there on the sharp picture is not drawn.

So nothing of the screen's full size is drawn besides the screen itself. The small pictures are kept while nothing behind the veil changes, for example while cards move or a slider is held. The wallpaper and the first veil are left out where an app covers them, and shadows where their own app does.

Counted from the items of a frame at 1440x3168, not measured (`cargo run --release -p petrel-shell --example cost`). Shaded pixels are in screens of 4.6 million, reads are for each pixel of the screen. The number behind a movement is how far it has come.

| | Passes before | Shaded | Reads | Passes now | Shaded | Reads |
|:--|--:|--:|--:|--:|--:|--:|
| Home screen, still | 1 | 1.26 | 1.9 | 1 | 1.26 | 1.5 |
| App opens, 0.1 | 1 | 1.47 | 1.9 | 4 | 2.83 | 3.9 |
| App opens, 0.4 | 1 | 2.16 | 1.9 | 5 | 2.05 | 2.7 |
| App opens, 0.8 | 1 | 3.74 | 1.8 | 5 | 2.57 | 1.3 |
| App open, still (settings) | 1 | 2.68 | 0.1 | 1 | 2.68 | 0.1 |
| App to card, 0.1 | 1 | 4.22 | 8.0 | 5 | 2.78 | 1.1 |
| App to card, 0.5 | 1 | 3.54 | 8.0 | 6 | 2.55 | 1.3 |
| Home to cards, 0.1 | 1 | 1.71 | 8.9 | 4 | 3.06 | 3.9 |
| Home to cards, 0.5 | 1 | 2.48 | 8.9 | 5 | 2.12 | 1.8 |
| Cards | 1 | 3.42 | 8.0 | 6 | 2.73 | 1.5 |
| Controls over home, 0.1 | 8 | 2.59 | 14.2 | 4 | 2.70 | 3.9 |
| Controls over home, 0.5 | 8 | 2.83 | 16.0 | 6 | 1.41 | 2.1 |
| Controls over home | 8 | 2.88 | 16.3 | 7 | 1.47 | 2.2 |
| Controls over an app, 0.1 | 8 | 3.73 | 12.4 | 4 | 4.12 | 2.1 |
| Controls over an app | 8 | 4.03 | 14.4 | 7 | 1.54 | 2.1 |
| Power menu | 8 | 2.59 | 14.3 | 7 | 1.17 | 1.9 |
| Unlocking, 0.1 | 1 | 1.15 | 1.6 | 4 | 2.55 | 3.7 |
| Unlocking, 0.3 | 1 | 1.12 | 1.6 | 5 | 1.19 | 1.9 |
| Message over home | 8 | 3.02 | 8.4 | 5 | 1.78 | 2.4 |

Before, those with 8 passes also stored a second picture of the full size and read it back. The dearest moments now are the first few frames of a blur, while the sharp picture still shows through.

"Blur" in the display settings switches all of it off. Then there is one pass, glass is paint, and things only get darker.

## 2027-01-01: The boot image's own ramdisk is no way out

PetrelOS replaces the initramfs inside a finished kernel, so it has only the room that was there: 26.7 MB. Battery firmware and Wi-Fi drivers together need 32 MB. The image's own ramdisk has no such limit, and `petrel-image --ramdisk` could fill it.

The kernel unpacked it in an emulator. On the phone, the bootloader took the phone's own ramdisks and left ours out (test 10). What does not fit needs a kernel with more room, or has to be read from the phone's firmware partition. `--ramdisk` is gone again.

Taking the debugging data out of the drivers would break their signatures.

## 2027-01-01: Wi-Fi without wpa_supplicant

Tested in a virtual machine with simulated radios (`tools/wifi-test.sh`), and on the phone with WPA2 (test 10).

Qualcomm's driver authenticates and associates by itself. What is left for WPA2 with a password is the 4-way handshake, a few hundred lines, so `petrel-wifi` does it and DHCP too. The cryptographic primitives come from RustCrypto. WPA3 alone, enterprise networks, WEP and the first WPA are shown as not supported. Networks that offer both WPA2 and WPA3 are joined with WPA2.

A key that is installed is never installed again (KRACK). With a password, an open network of the same name is never joined. The driver is given one access point and does not choose another by itself, because a change needs a new handshake; if the signal is lost, the network is looked for again.

The kernel disconnects when the program dies, and the address runs out with its lease. Passwords and keys are only in memory.

## 2026-12-31: The interface rehearses before it is seen

Measured on a PC, not on the phone yet.

A frame costs the CPU 0.02 to 0.2 ms, but letters are drawn when they are first needed. The first look at a page took 4 to 8 ms for that, which is a whole frame at 120 Hz. So before the first picture, a hidden copy of the shell opens and closes every app once. That takes about 0.2 seconds at the start, and the first look at a page then costs 0.1 to 0.5 ms.

For all letters to stay in the atlas, zoomed text uses the size it has at rest, or one of a few sizes below that in steps of the square root of two. The atlas is 2048x4096 pixels, 4 MB more than before, and about 80% full after the rehearsal.

`cargo run --release -p petrel-shell --example cost` measures this.

## 2026-12-31: PetrelOS starts its interface by itself

Tested in QEMU with a program that always fails, not on the phone yet.

An image can bring programs and a list of steps (`boot/start-phone.txt`). PID 1 loads the driver groups in the order that was tested by hand, sets the GPU's speed limit, and keeps the programs running. If a step fails, those after it are not done: without the speed limit nothing may use the GPU.

The rules for a test without a PC are about never being stuck:

- The failsafe ends when a finger touches the screen, because only then somebody sees something.
- The interface writes a file once a second. While it does, PID 1 leaves the held power key to the interface's menu for five seconds. Without it the phone restarts after 1.2 seconds, as before.
- A program that fails five times in a minute is given up, and the phone restarts.

The time comes from the phone's own clock plus a fixed distance on the command line. The clock kept its distance to the PC's time in four starts, to within 0.6 seconds.

## 2026-12-31: The shell describes its pages anew in each frame

Checked on a PC, with 12,000 random touches of three fingers in the tests.

The first shell kept pictures of pages and moved them. Buttons were drawn in one place and tested for touches in another, and that went wrong. Now an app has one function that draws its page and asks for its taps there. The places of buttons are noted while they are drawn and used for the next touch, so they cannot differ from what is seen.

What lasts between frames is kept by name: springs, scroll positions, the text field in use. Each app window has four springs of its own (icon to app, app to card, place in the row, height). So an app can open while another one closes and the row still moves, and each can be caught on its way.

Groups are cut to round corners by a mask in the shader. Only what lies near a corner pays for it.

## 2026-12-31: The wallpaper is drawn for the hour

Checked on a PC.

Sky, light and land come from one small shader with nine moods for the hours of a day, mixed in between. It costs no storage and no loading, and fits any screen. It is painted once and kept, and painted again only when the light has changed.

## 2026-12-31: Vibration, with a charger module that stays idle

Not tested on the phone.

The motor hangs on the PMIH010x power chip, and `qcom-hv-haptics` drives it through the kernel's force feedback interface. The waveforms are in the device tree, so no firmware is needed. `petrel-haptics` asks for three of them, for a tap, a click and a heavy click, at 38%, 50% and 75% of full strength, and can buzz for up to a second.

- The driver only stops when an effect is erased, not when it is told to play it 0 times. So every effect is erased after its time, and the kernel erases all of them when the program ends.
- The driver may sleep, so a thread talks to it and no caller waits.

The module needs two functions of OnePlus's charger module `oplus_chg_v2`. That one works with firmware on the audio processor, which PetrelOS does not start, and it can write to the power chips and switch the phone off. `@idle` in the module list lets it load without ever getting a device: PID 1 sets `drivers_autoprobe` of the platform and I2C buses to 0 meanwhile, then looks whether one of its drivers has a device after all, and stops loading the group if so.

Verified in QEMU with the phone's kernel: all modules load. A device made for one of the charger's drivers was left alone, and was taken when the pause was left out, which PID 1 noticed. The requests of `buzz` were checked with a virtual motor (uinput); uinput cannot carry waveforms.

## 2026-12-31: A battery voltage is shown as a voltage

Not tested on the phone.

The battery's level is counted by firmware on the audio processor (ADSP). Without it there are only measurements:

| Source | Gives | Needs |
|:--|:--|:--|
| Low-voltage guard, thermal zone `vbat` | Millivolts, perhaps of the phone's supply and not of the battery itself | Nothing, it is loaded at start |
| Converter in the power chips | Battery voltage, input current, charging current | `[power]`, one driver and its helper |
| `ibat` thermal zones | 0, in Android too | |

`petrel-power` gives these as they are. The voltage depends on load, temperature and charging, so no level is derived from it. If a gauge ever appears in `/sys/class/power_supply`, its level and state are used.

Starting the ADSP would give the real level. It needs its firmware from the phone, `qcom_smp2p`, a service that tells the processor's parts about each other, and the charger with its devices. The firmware is checked and started by the secure world, through the kernel's PAS calls (initialise the image, set up memory, authenticate and reset; twice, for the firmware and for its device tree). The driver stops the whole kernel if that fails. So it is not done without a separate decision.

`qcom_smp2p` must stay out of images until then: the drivers for the ADSP, the modem and two more processors are loaded and set to start by themselves, and only wait for it.

## 2026-12-31: Volume keys

Not tested on the phone. On this phone volume up is `pmic_resin` and volume down is `gpio-keys`. `petrel-input` finds keys by what they can send, not by these names, and reports presses, releases and their times. Verified in QEMU with virtual keys.

## 2026-12-31: The torch needs no camera software

Not tested on the phone. `leds-qti-flash` is a plain LED driver. It needs one function of the idle charger module, so its group loads after `[haptics]`. The driver has no time limit for the torch and leaves it on at a restart. `petrel-torch` uses two of the four lights at 40 mA each, of 500 that the driver allows, and switches them off when dropped. The brighter flash is not used.

## 2026-12-31: Only what works is shown

The first shell had placeholders: chats, a song, Wi-Fi. The maintainer tried it on the phone and did not want any of that. So nothing is shown that is not real. There is no battery level yet, because the phone's charging firmware is not running in PetrelOS.

Settings last until PetrelOS restarts, as nothing is written to the phone's storage. The time comes from the PC that starts PetrelOS: the phone's own clock only counts from an unknown start.

## 2026-12-31: The GPU keeps at least 650 MHz while something moves

First run on the phone (OnePlus 13, 1440x3168 at 120 Hz, `petrel-ui play`). The driver's own governor stayed at 222 MHz, although the GPU was busy for three quarters of the time:

| Slowest step allowed | Missed frames | GPU time, median and 99% |
|:--|--:|:--|
| 160 MHz (the driver's choice) | 44.60% | 9.4 ms, 18.7 ms |
| 389 MHz | 31.81% | 5.4 ms, 11.0 ms |
| 525 MHz | 29.07% | 4.0 ms, 8.1 ms |
| 660 MHz | 0.28% | 5.9 ms, 6.5 ms |
| 832 MHz | 0.28% | 4.7 ms, 5.2 ms |

These were runs of 9 seconds, the first one 17. `petrel-ui` sets the lower limit when a finger comes down or something moves, and lets go half a second after both ended.

The fences between GPU and display work with Qualcomm's `input_fence`. The driver offered 1100 MHz at most, the same as in Android.

## 2026-12-31: Our own renderer, shared by the phone and a PC window

`petrel-render` draws everything with Vulkan: rounded shapes, text, icons, and glass that blurs what is behind it. Shapes are computed for each pixel, so they stay sharp at any size and can flow into each other. It is given a device and a target image, and knows nothing about windows or screens. `petrel-shell` holds the interface and `petrel-window` shows it on a PC.

Libraries do the parts that are not ours to reinvent: HarfRust shapes text, Skrifa reads the font, Kurbo handles paths, and winit opens the PC window. The font is Archivo, under the SIL Open Font License.

Movement comes from springs with an exact solution (`petrel-motion`), so it is the same at any frame rate and can be interrupted at any time. When nothing moves, nothing is drawn.

The look is still a proposal.

## 2026-12-31: Pictures go from the GPU to the display without a copy

`petrel-gpu` draws into three dma-bufs, and `petrel-display` shows them. The GPU's driver allocates them, because Turnip can export its memory but the display's cannot be drawn to by every GPU. The display waits for the GPU by itself, with a fence, so the CPU can sleep.

**On the phone the fence needs Qualcomm's property.** Atomic KMS has `IN_FENCE_FD` for this. `msm_drm` of test-102 has that property too, but its function for reading fences (`msm_dma_resv_get_excl`) always returns nothing, so it would show unfinished pictures without any error. Its own property, `input_fence`, works according to the source. `petrel-display` prefers it where it exists. Tested on the phone; the demo's `wait` option lets the CPU wait instead.

**Compressed pictures (UBWC)** are used only if both drivers list the same layout. The phone's display takes them with red as the first byte (`XB24`, `AB24`), not in the order that the screen's plain pictures have (`XR24`).

## 2026-12-31: Programs that use the GPU are linked dynamically

Turnip is loaded at run time, and a static musl program cannot do that. `tools/package-gpu.sh` links such programs with the musl that comes with Turnip. All other programs stay static. Rust's unwinder is linked in, so `libgcc_s` is not needed.

There is no Vulkan loader on the phone: `petrel-gpu` opens the driver file itself, through the interface that the loader uses.

Shaders are checked in as SPIR-V next to their sources, with checksums, so building needs no shader compiler. `tools/shaders.sh` makes them.

## 2026-12-31: The GPU driver, and what it asks of the secure world and the fuses

Agreed by the maintainer, and tested on the phone. Checked in the driver's source (OnePlus's for this phone) and in test-102's binary.

The `[gpu]` group adds three modules: `msm_kgsl`, and `msm_performance` and `msm_sysstats`, which it needs. None is on the deny list.

The driver calls the secure world by itself, as it does in Android:

| When | Call | What for |
|:--|:--|:--|
| the module loads | `kgsl_set_smmu_aperture`, `set_smmu_lpac_aperture` | lets the GPU switch between the programs' page tables |
| the module loads | `iommu_set_secure_vmid` | names the owner of the memory context for protected video |
| the module loads | `dcvs_init_v2`, `dcvs_init_ca_v2` | gives the frequency governor its table |
| while it draws | `dcvs_update_v2`, `dcvs_reset` | asks for the next GPU frequency |
| a program opens the GPU | `kgsl_init_regs` | switches on current and temperature limits, each time the GPU's controller starts |
| the first time only | `pas_init_image`, `pas_mem_setup`, `pas_auth_and_reset` | has the signature of `gen80000_zap.mbn` checked, so that the GPU can leave its secure mode |

Memory is handed to protected owners (`hyp_assign`) only for protected content, which PetrelOS does not ask for. No call writes a fuse. The GPU stays off, and no firmware is read, until a program opens `/dev/kgsl-3d0`.

**The fuse.** The driver reads its speed grade from a fuse (`speed_bin`), like the display driver. Here the stand-in for the fuse driver is not enough: the kernel's answer is "not there yet", and the driver then puts its start off, again and again. There would be no `/dev/kgsl-3d0`, and no other harm.

So `petrel-image` changes the name that the module asks for (`@rename` in `boot/modules-phone.txt`, three bytes). The device tree has no fuse of that name, and the driver has an answer for that: speed grade 0. No fuse is read. The changed module loses its signature. This kernel is built to load unsigned modules.

With speed grade 0 the driver chooses the frequencies by the chip's product code. For codes 1 and 2 the highest is 1100 MHz, the same as in Android on the maintainer's phone. For codes 0 and 3 it is 1200 MHz, which that chip may not be made for. So PID 1 limits the driver to 1100 MHz right after loading it, before anything can switch the GPU on, and reads the limit back. If that fails, it removes `/dev/kgsl-3d0`, and the GPU stays off.

## 2026-12-31: The interface is drawn by the GPU, through Mesa's Turnip

The maintainer wants the GPU from the start, for blur, shadows and large animations. This moves the GPU milestone before the compositor.

Mesa lists the Adreno 830 with this phone's chip ID (`0x44050001`), for the KGSL kernel driver that the phone's kernel has. `tools/build-turnip.sh` builds it against musl in CI. Not tested on the phone yet. Others report rendering errors on this GPU with tiled rendering (GMEM); `TU_DEBUG=sysmem` turns that off.

The GPU needs firmware from the phone's `vendor` partition. Images have no storage drivers, so during development the PC sends the firmware over USB. The kernel driver has the secure world check one of these files (`gen80000_zap.mbn`) before the GPU starts, as it does in Android.

## 2026-12-31: The display driver brings secure-world modules along

`msm_drm` does not load without `hdcp_qseecom_dlkm`, `smcinvoke_dlkm` and `qseecom_proxy`. The maintainer approved them after this check of the driver's source and of test-102's binaries:

- HDCP is copy protection for external displays. For the built-in panel the driver only allocates its data structures; the calls into the secure world start when a DisplayPort screen is connected.
- The driver's one direct call (`qcom_scm_mem_protect_sd_ctrl`) switches to protected content, which PetrelOS never asks for.
- The driver also reads a fuse, for an optional feature. PetrelOS leaves the fuse driver out, and the display driver then turns that feature off. The kernel would wait for the missing driver forever, so PID 1 binds a driver that does nothing to the fuse controller (`simple-pm-bus`, by `driver_override`).

`oplus_bsp_fw_update`, which the touch driver needs, only loads a firmware file for it. No image has one, so the driver has nothing to write to the touch controller.

## 2026-12-31: Display and touch drivers load on request

They are the drivers most likely to hang, so they are groups of their own in `boot/modules-phone.txt`. The phone first starts with USB, and the log can be read while they load.

## 2026-12-31: Images leave out the storage drivers

`BLKROSET` does not stop writes that come from kernel drivers (Linux 6.18, `bio_check_ro()`), and the vendor kernel has many OnePlus drivers. The UFS drivers are separate modules that USB, display, touch and GPU do not depend on, so bring-up images do without them.

## 2026-12-31: Our `/init` goes into the kernel's built-in initramfs, by editing `Image`

arm64 `Image` files are not compressed, so the built-in archive can be replaced in place: write the new one, then update the size stored after it. This takes seconds; building the kernel takes about 35 minutes. The archive is unpacked after the bootloader's ramdisks, so our `/init` replaces Android's.

The limit is that the new archive cannot be larger than the old one (25.4 MiB compressed). Leaving out unneeded drivers makes room.

Works on the phone.

## 2026-12-31: Touch without Android's daemon

On this phone Android runs `touchDaemon`, which computes touches from raw sensor frames with proprietary libraries. The driver's source shows that it switches the controller to raw frames only while a program has `/dev/tcm_hbp0` open. Otherwise the controller finds the fingers itself, and the driver reports them through evdev.

So PetrelOS uses evdev and never opens that device. Works on the phone, with ten fingers.

## 2026-12-31: A network link for development, not a serial port

A USB network interface with a fixed IPv6 link-local address needs no root or udev rules on the PC. The gadget has a serial port too, as a fallback.
