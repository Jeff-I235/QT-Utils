#!/usr/bin/env bash
# Compiles the golem logic and the server tick countdown (no game code) and runs their checks.
# Needs JDK 21 or newer. Run from the project folder: harness/golem-test.sh
set -euo pipefail
here="$(cd "$(dirname "$0")/.." && pwd)"
src="$here/src/client/java/com/qtutils/client"
out="$here/harness/out/golem"
rm -rf "$out"
mkdir -p "$out"
javac -d "$out" "$src"/features/util/ServerClock.java "$src"/features/util/TickCountdown.java \
  "$src"/features/golem/GolemStage.java "$src"/features/golem/GolemSpot.java \
  "$src"/features/golem/GolemSpots.java "$src"/features/golem/GolemTracker.java \
  "$src"/features/golem/ProtectorLoot.java "$src"/features/golem/ProtectorDeathReader.java \
  "$src"/features/golem/FightClock.java "$src"/features/golem/GolemWaypoint.java \
  "$here"/harness/src/com/qtutils/client/features/golem/GolemTest.java
java -cp "$out" com.qtutils.client.features.golem.GolemTest
