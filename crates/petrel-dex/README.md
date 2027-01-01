<!-- SPDX-License-Identifier: GPL-3.0-or-later -->

# petrel-dex

The next machine for Android apps, unfinished. **No Android app runs on it yet, and nothing uses it.** Apps run on `petrel-apk`, until this one can do all that `petrel-apk` can.

It is another way to do the same work. `petrel-apk` knows each part of Android that it can do by name, in Rust. That holds for a few apps, but every app that wants something else, above all those with Google's AppCompat library inside, needs more names. Here the parts of Java and Android are classes, written in Java by us from their documented behaviour, and the machine only runs them. An app can extend them, look at them by reflection and override what they do, as on Android.

Like `petrel-apk` it has no unsafe code, and it cannot open files, start programs or use the network.

## What there is

- **The machine** (`src/vm`): classes that are linked when they are first used, threads that take turns, a garbage collector, and limits for steps and memory. Lambdas work where `d8` has made classes of them; there is no `invoke-custom`.
- **Java** (`runtime/src/java` and others): language, collections, streams, threads and pools, texts and regular expressions, numbers of any size, dates, files, buffers, JSON and XML.
- **The beginning of Android** (`runtime/src/android`): `os`, `util` and `graphics`. Of `os` and `util` nothing was run yet, they only compile.
- **Drawing**: canvases for the screen and for bitmaps, with paths, gradients, blending and text.
- **Resources**: reading values, styles, themes and XML files, from the package and for Android's own numbers. The Java side does not use them yet.

## What is missing

Everything between that and an app on the screen: `Context`, `Resources`, `Activity`, views, layouts, widgets, text with styles, menus, dialogs, fragments, preferences, animations, and the loop of the main thread. `petrel.Main` only runs programs for the tests so far.

Also known: `Random.nextGaussian` can differ from Java's in the last digit. There are no time zones with summer time, no `ZipFile`, no `Deflater`, and no sockets.

## The classes

`runtime/runtime.dex` is made from `runtime/src` and is part of the repository, so that nobody needs a JDK to build PetrelOS. After a change:

```sh
python3 crates/petrel-dex/runtime/rebuild.py
```

It needs a JDK (21 was used) and `d8`. The compiler gets no other classes, so it finds everything that is missing. `--check` tells whether the file belongs to the code.

## Tests

`tests/programs.rs` runs two programs. `Check` uses a bit of everything from `java.*`, and its text has to be the one that a real JDK gives for the same code. `Shapes` draws and keeps a file. `tests/apps/rebuild.sh` packs them. One more test looks for an implementation of every native method.
