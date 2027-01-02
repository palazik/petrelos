<!-- SPDX-License-Identifier: GPL-3.0-or-later -->
# petrel-native

Some Android apps bring libraries: machine code, which Java calls through JNI. This crate runs it, without Android and without an emulator. The phone's processor runs the code itself.

- **`elf.rs`** lays a library out in memory and connects it, with all forms that Android's tools write: packed and relative connections, old and new hash tables, and variables for each thread.
- **`c.rs`** and **`names.rs`** are Android's C library for it. About 1170 functions are those of the C library that PetrelOS has anyway (musl), by name. About 260 differ on Android or are only there, and are written here: the checked forms of `memcpy` and its like, locks and semaphores with Android's layout, signals, properties, and the log.
- **`jni.rs`** has the 229 functions of JNI, and the four of the Java machine.
- **`talk.rs`** gives each Java thread a partner, a real thread on which the library runs. It asks the machine in `petrel-dex` for everything that has to do with Java. Threads that a library starts itself can join.
- **`dl.rs`** lets libraries find each other.

If nobody has a function that a library wants, the library still loads. The app ends with the name of that function when it is called.

## What is missing

Files work (`src/files.rs`): an app's process has none, so a file that a library opens is fetched from the machine into memory that the kernel treats as a file, and given back when it is closed or synced.

The network, `libandroid` (assets, windows, sensors), OpenGL ES, sound, and `libz` are not there yet. Libraries that make code while they run do not work, and will not soon: no memory of an app's process can become code. Libraries for 32-bit processors do not work, as the phone's processor cannot run them.

## Safety

Such code does what it wants within its process. So only `petrel-android` runs it, in a process that was locked before it read the app.

## Tests

`tests/jni.rs` runs a library that Android's own compiler has built, for x86-64 and for ARM64. It has to say exactly what the same code says on a real JDK. It does on a PC, and on an ARM64 server with the same C library as the phone. It has not run on the phone yet.
