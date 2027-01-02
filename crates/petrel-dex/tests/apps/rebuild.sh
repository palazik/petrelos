#!/bin/sh
# SPDX-License-Identifier: GPL-3.0-or-later
# Builds the test programs, and what a real JDK says to the same code. Needs a JDK and `d8`.
set -eu
here="$(cd "$(dirname "$0")" && pwd)"
pack="$here/pack.py"
work="$(mktemp -d)"
trap 'rm -rf "$work"' EXIT
cd "$work"
mkdir real build
javac --release 11 -Xlint:-options -encoding UTF-8 -d real "$here/test/Check.java" "$here/test/Library.java" "$here/test/Web.java" "$here/test/Scripts.java" \
    "$here/test/Codes.java" "$here/test/Times.java" "$here/test/Mirrors.java"
# These also use what came after Java 11.
javac -Xlint:none -nowarn -encoding UTF-8 -d real "$here/test/Gather.java" "$here/test/Together.java" "$here/test/Words.java" "$here/test/Bytes.java" "$here/test/Turns.java" "$here/test/Finds.java" "$here/test/Places.java" "$here/test/Money.java" "$here/test/Heaps.java" "$here/test/Links.java" "$here/test/Doors.java"
for name in Check Library Web Scripts Codes Times Mirrors Gather Together Words Bytes Turns Finds Places Money Heaps Links Doors; do
    java -Duser.timezone=UTC -Duser.language=en -Duser.country=US -Dstdout.encoding=UTF-8 -cp real "test.$name" > "$here/$name.txt"
done
# The programs that go into the packages are compiled against our own classes only.
python3 "$here/../../runtime/rebuild.py" --classes "$work/runtime"
javac -source 8 -target 8 -Xlint:none -nowarn -encoding UTF-8 -g:none -bootclasspath "$work/runtime" -d "$work/ours" "$here"/test/*.java
# Each one has its own classes, those within them, and what several share.
build() {
    mkdir "build/$1"
    d8 --release --min-api 26 --lib "${JAVA_HOME:-/usr/lib/jvm/default}" --classpath "$work/ours" --output "build/$1" \
        "$work/ours/test/$1.class" $(find "$work/ours/test" -name "$1\$*.class") "$work"/ours/test/Column*.class
    python3 "$pack" "$1"
}
for name in Check Library Web Scripts Codes Times Mirrors Gather Together Words Bytes Turns Finds Places Money Heaps Links Doors Layers Papers Shades Films Fetch Shapes Exports Calculator Countdown Counter Files Pressure Rows Stopwatch Surface Talks Target Todo Workers; do
    build "$name" &
done
wait
python3 "$pack" Sample
mv ./*.apk "$here"
