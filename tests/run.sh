#!/usr/bin/env bash
# Tests the parts that need no Android device. Needs a JDK (17 or newer).
set -e
cd "$(dirname "$0")/.."
out=build/tests
mkdir -p "$out/tmp"
javac -encoding UTF-8 -d "$out" app/src/main/java/io/github/fish0969/consolelarp/Motion.java tests/MotionTest.java
java -cp "$out" io.github.fish0969.consolelarp.MotionTest
javac -encoding UTF-8 -d "$out" app/src/main/java/io/github/fish0969/consolelarp/Facts.java tests/FactsTest.java
java -cp "$out" io.github.fish0969.consolelarp.FactsTest
javac -encoding UTF-8 -d "$out" pc/ConsoleLarp.java tests/ConsoleLarpTest.java
# As much memory as the packed program has, and not in the folder where the real one keeps the last wallpaper
java -Xmx512m -Djava.io.tmpdir="$out/tmp" -cp "$out" ConsoleLarpTest
