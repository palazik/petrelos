#!/bin/sh
# SPDX-License-Identifier: GPL-3.0-or-later
# Builds the test app and its library for both processors, and what a real JDK says to the same code.
# Needs a JDK, `d8`, a C++ compiler and Android's NDK in ANDROID_NDK_HOME.
set -eu
here="$(cd "$(dirname "$0")" && pwd)"
dex="$here/../../../petrel-dex"
tools="${ANDROID_NDK_HOME:-/opt/android-ndk}/toolchains/llvm/prebuilt/linux-x86_64/bin"
java="${JAVA_HOME:-/usr/lib/jvm/default}"
work="$(mktemp -d)"
trap 'rm -rf "$work"' EXIT
cd "$work"
mkdir -p real ours build/Native
javac -Xlint:none -nowarn -encoding UTF-8 -d real "$here/test/Native.java"
c++ -O1 -shared -fPIC -I"$java/include" -I"$java/include/linux" -o real/libnative.so "$here/native.cpp" -pthread
java -Duser.language=en -Dstdout.encoding=UTF-8 -Djava.library.path=real -cp real test.Native 2> errors > "$here/Native.txt"
for machine in aarch64:arm64-v8a x86_64:x86_64; do
    mkdir -p "lib/${machine#*:}"
    # A new enough Android lets the processor find the variables of a thread, and packs connections.
    "$tools/${machine%:*}-linux-android29-clang++" -O2 -shared -fPIC -static-libstdc++ -fvisibility=hidden -ffunction-sections \
        -fstack-protector-strong -Wl,--gc-sections,-s,--pack-dyn-relocs=${PACK:-android},-soname,libnative.so \
        -o "lib/${machine#*:}/libnative.so" "$here/native.cpp" -llog
done
python3 "$dex/runtime/rebuild.py" --classes "$work/runtime"
javac -source 8 -target 8 -Xlint:none -nowarn -encoding UTF-8 -g:none -bootclasspath "$work/runtime" -d ours "$here/test/Native.java"
d8 --release --min-api 26 --lib "$java" --classpath ours --output build/Native ours/test/*.class
python3 "$dex/tests/apps/pack.py" Native
zip -q -X -D -r Native.apk lib
mv Native.apk "$here/"
