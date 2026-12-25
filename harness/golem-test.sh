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
  "$src"/features/end/golem/GolemStage.java "$src"/features/end/golem/GolemSpot.java \
  "$src"/features/end/golem/GolemSpots.java "$src"/features/end/golem/SpotSearch.java "$src"/features/end/golem/GolemFightWindow.java "$src"/features/end/golem/GolemTracker.java \
  "$src"/features/end/golem/ProtectorLoot.java "$src"/features/end/boss/BossLeaderboardReader.java \
  "$src"/features/end/boss/FightClock.java "$src"/features/end/boss/BossText.java "$src"/features/end/boss/BossHealth.java "$src"/features/end/boss/LabelRules.java "$src"/features/end/golem/GolemWaypoint.java "$src"/features/end/golem/LobbyAge.java "$src"/features/end/golem/SharedS4.java "$src"/features/end/golem/Stage4Watch.java \
  "$here"/harness/src/com/qtutils/client/features/end/golem/GolemTest.java
java -cp "$out" com.qtutils.client.features.end.golem.GolemTest
