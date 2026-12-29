#!/usr/bin/env bash
# Tests the parts that need no Android device. Needs a JDK (17 or newer).
set -e
cd "$(dirname "$0")/.."
out=build/tests
mkdir -p "$out"
javac -encoding UTF-8 -d "$out" app/src/main/java/io/github/fish0969/consolelarp/Motion.java tests/MotionTest.java
java -cp "$out" io.github.fish0969.consolelarp.MotionTest
javac -encoding UTF-8 -d "$out" app/src/main/java/io/github/fish0969/consolelarp/Facts.java tests/FactsTest.java
java -cp "$out" io.github.fish0969.consolelarp.FactsTest
javac -encoding UTF-8 -d "$out" pc/ConsoleLarp.java tests/ConsoleLarpTest.java
java -cp "$out" ConsoleLarpTest
