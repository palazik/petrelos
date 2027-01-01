#!/bin/sh
# SPDX-License-Identifier: GPL-3.0-or-later
# Builds the test programs, and what a real JDK says to the same code. Needs a JDK and `d8`.
set -eu
here="$(cd "$(dirname "$0")" && pwd)"
pack="$here/../../../petrel-apk/tests/apps/pack.py"
work="$(mktemp -d)"
trap 'rm -rf "$work"' EXIT
cd "$work"
mkdir real build
javac --release 11 -Xlint:-options -encoding UTF-8 -d real "$here/test/Check.java" "$here/test/Library.java"
for name in Check Library; do
    java -Duser.timezone=UTC -Duser.language=en -Duser.country=US -Dstdout.encoding=UTF-8 -cp real "test.$name" > "$here/$name.txt"
done
# The programs that go into the packages are compiled against our own classes only.
python3 "$here/../../runtime/rebuild.py" --classes "$work/runtime"
javac -source 8 -target 8 -Xlint:none -nowarn -encoding UTF-8 -g:none -bootclasspath "$work/runtime" -d "$work/ours" "$here"/test/*.java
for name in Check Library Shapes; do
    d8 --release --min-api 26 --lib "${JAVA_HOME:-/usr/lib/jvm/default}" --output build "$work/ours/test/$name"*.class
    python3 "$pack" "$name"
    mv "$name.apk" "$here"
done
