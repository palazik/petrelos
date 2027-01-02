<!-- SPDX-License-Identifier: GPL-3.0-or-later -->

# petrel-dex

Runs Android apps without Android: no image of it, no container and no emulator. It reads an `.apk` from memory, runs its DEX code, and returns a list of things to draw. The classes of Java and Android that apps use are our own, written in Java from their documented behaviour. Apps can extend them, look at them by reflection and override what they do, as on Android.

It has no unsafe code, and it cannot open files, start programs or use the network by itself: it says what an app wants from the internet (`App::net_asks`), and whoever runs it decides. On the phone it also runs inside a locked process: see `crates/petrel-android`.

## What works

Tried with real apps from F-Droid, on a PC. Nothing of this was tried on the phone yet.

| App | |
|:--|:--|
| BobBall 1.17 | Menus, options, help, and the game itself |
| Crossword 1.26, Gridle 1.25 | Work |
| Currency 1.58 | Works, and gets the rates of the day |
| Diary 1.106, Editor 1.98, Notes 1.42 | Write, show and keep texts |
| Notepad 3.0.6 | Opens (Jetpack Compose) |
| Dicer 2.0.0, GameMaster Dice 1.2 | Work. Some button texts of GameMaster Dice are hard to read |
| Chibe 1.2.2, CEToolbox 1.6.1, Acrylic Paint 2.4.1, Dodge 1.5.1 | Work (AppCompat and Android's own controls) |
| Signal Generator 1.37 | Opens, in landscape. There is no sound |
| Tuner 1.58, Scope 1.40 | Open, and hear nothing: there is no microphone |
| Tri Peaks 1.2.1, NightLight light 1.0.0 | Open, and the cards are dealt. The game was not played to its end |
| Location Share 1.4.2, Shorty 1.16 | Open. What they are for, a place and shortcuts on Android's home screen, does not exist here |
| CountAway 1.3.1, Min Time 2.0.7, CaptainsLog 1.0, Tranquil Stopwatch 1.12.1, Post Writer 1.1, Monly 2.15, Signboard 1.4 | Open |
| Habits 1.2.0, Box Breathing 1.0.14 | Open. Box Breathing cannot speak |
| Minos 1.0.4, Cat Hunt 1.7, Six Shooter 1.2, TodoTree 1.5, Micro Timer 1.9, uNote 1.9.2, E6B Flight Computer 2.0 | Open and show what they should. They were not used further |

Libraries for the processor (`.so` files) run through [petrel-native](../petrel-native/README.md), as far as it goes. Google services, accounts, video, a camera or web pages with scripts do not work, and neither do most large apps. An app that asks whether there is sound, a sensor, a place, a SIM card or a camera is told that there is none.

## What there is

- **The machine** (`src/vm`): DEX files, classes that are linked when they are first used, threads that take turns on one real thread, a garbage collector, and limits for steps and memory. There is no `invoke-custom`; `d8` makes classes of lambdas.
- **Java** (`runtime/src/java` and others): language, collections, streams and collectors, threads, pools, futures and locks, texts and regular expressions with the letters of all scripts, 36 charsets, numbers of any size, dates and times of every time zone, annotations, proxies, files, buffers, packing, JSON, and XML as trees, events and text, with XPath (no stylesheets).
- **Android** (`runtime/src/android`): activities, fragments, views, layouts, lists, texts with styles and selection, menus, dialogs, preferences, animations, drawables, services inside the app, databases, and a `WebView` that shows simple pages. It says that it is Android 6 (`SDK_INT` 23), or the version that the app needs if that is newer, up to 34.
- **The internet** (`src/vm/native/net.rs`, `runtime/src/java/net`, `javax/net`): sockets, `HttpURLConnection` with and without TLS, cookies and certificates, in HTTP/1.1. Encryption is done outside, so an app cannot leave out the check of certificates; what it checks itself comes on top. Apps cannot be servers, and there is no UDP.
- **The phone around it** (`App::wishes`): notifications, the clipboard, links that open in the browser of PetrelOS, and files that the user chooses (`App::give`) or opens with the app (`App::open`). A text that an app shares goes to the clipboard. A service with a notification goes on while nobody sees the app.
- **Looks** (`src/system.rs`): the styles and themes of Android, with PetrelOS's own look.
- **Drawing** (`src/vm/canvas.rs`, `raster.rs`): plain shapes, text and pictures go to the GPU as they are. Everything else is drawn here once and kept for as long as it stays the same, wherever it is on the screen and however faint. Every command can also be kept and played again, so layers that blend, fade or blur, shadows and `RenderNode` work without running the app's code anew.
- **Pictures** (`src/image.rs`, `film.rs`): PNG, JPEG, WebP and GIF, also smaller than they are in the file, and GIF and WebP that move. An app can change what a photo says about itself (`ExifInterface`).
- **Documents** (`src/vm/pdf.rs`): an app can write PDF files. Shapes stay shapes and text can be searched and copied; only what PDF has no words for becomes a picture. They cannot be read yet, and there is no printer.
- **Landscape**: an app that wants it gets a wide screen, and the frame says that it is turned (`App::frame_turned`).

## Speed

An app has 8.3 ms for a frame at 120 Hz. Scrolling and playing in nine of the apps above, on a PC, 95 of 100 frames took at most 4.4 ms in seven of them. Crossword needed 10 ms while it loads its words, and Notepad 50 ms when a screen opens. In others, too, the first frame of a screen can take 30 ms. Threads in the background get about 3 ms in each frame, and go on while it is on its way to the screen.

## Limits

An app gets 192 MiB of memory, 64 threads, and a number of steps for each event that the host sets (`App::set_step_budget`). Signatures of `.apk` files are not checked.

Known differences: the last digit of `Random.nextGaussian`, and a file that the user has chosen has to be chosen again after the app was closed.

## Use

```rust
let apk = Apk::read(bytes)?;
let mut app = App::start(apk, screen, store, measure)?;
app.touch(Touch::Down, x, y);
app.tick(milliseconds);
for draw in app.frame() { /* .. */ }
```

All places are in points, 160 to the inch; colours are ARGB. `next_wake` says when the app wants its next `tick`. `store` has everything the app saved.

## The classes

`runtime/runtime.dex` is made from `runtime/src` and is part of the repository, so that nobody needs a JDK to build PetrelOS. After a change:

```sh
python3 crates/petrel-dex/runtime/rebuild.py
```

The time zones in `src/zones.bin` come from the database of IANA, which is in the public domain: `runtime/zones.py` packs them.

It needs a JDK (21 was used) and `d8`. The compiler gets no other classes, so it finds everything that is missing. `--check` tells whether the file belongs to the code.

## Tests

```sh
cargo test --offline -p petrel-dex
cargo run --offline --release -p petrel-dex --example apk -- run some.apk 120 72 --out frame.png
```

`tests/interactions.rs` uses small apps as a person does. `tests/programs.rs` runs programs: `Check`, `Library`, `Web` and `Scripts` use a bit of everything from `java.*`, and their text has to be the one that a real JDK gives for the same code. `Shapes` draws and keeps a file. One more test looks for an implementation of every native method. `tests/apps/rebuild.sh` builds the small apps, and needs a JDK, `d8` and Python 3.
