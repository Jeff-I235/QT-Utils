#!/usr/bin/env bash
# Compiles the golem stats, loot reading and warp gate (no game code) and runs their checks.
# Needs JDK 21 or newer. Run from the project folder: harness/tracker-test.sh
set -euo pipefail
here="$(cd "$(dirname "$0")/.." && pwd)"
src="$here/src/client/java/com/qtutils/client"
out="$here/harness/out/tracker"
rm -rf "$out"
mkdir -p "$out"
javac -d "$out" "$src"/features/golem/GolemStats.java "$src"/features/golem/FightClock.java \
  "$src"/features/golem/GolemLootItem.java "$src"/features/golem/GolemLootParser.java \
  "$src"/features/golem/GolemLootTally.java "$src"/features/golem/GolemLootWindow.java "$src"/features/golem/GolemStatFields.java "$src"/features/golem/GolemEvents.java \
  "$src"/features/chat/WarpGate.java "$src"/features/chat/WarpIslands.java "$src"/features/golem/GolemWarpGuard.java \
  "$here"/harness/src/com/qtutils/client/features/golem/TrackerTest.java
java -cp "$out" com.qtutils.client.features.golem.TrackerTest
