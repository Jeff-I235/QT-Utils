#!/usr/bin/env bash
# Compiles the golem stats, loot reading, warp gate and tab widget guide (no game code) and runs their checks.
# Needs JDK 21 or newer. Run from the project folder: harness/tracker-test.sh
set -euo pipefail
here="$(cd "$(dirname "$0")/.." && pwd)"
src="$here/src/client/java/com/qtutils/client"
out="$here/harness/out/tracker"
rm -rf "$out"
mkdir -p "$out"
javac -d "$out" "$src"/features/end/golem/GolemStats.java "$src"/features/end/boss/FightClock.java "$src"/features/end/boss/LabelRules.java \
  "$src"/features/end/Rarity.java "$src"/features/end/boss/LootCount.java "$src"/featuremanager/core/Guard.java "$src"/features/end/golem/GolemLootItem.java "$src"/features/end/golem/GolemLootParser.java \
  "$src"/features/end/golem/GolemLootTally.java "$src"/features/end/boss/LootWindow.java "$src"/features/end/boss/BossEvents.java "$src"/features/end/boss/BossLeaderboardReader.java "$src"/features/end/golem/GolemStatFields.java \
  "$src"/features/warp/WarpGate.java "$src"/features/warp/WarpRule.java "$src"/features/warp/WarpRules.java "$src"/features/warp/WarpIslands.java "$src"/features/end/golem/GolemWarpGuard.java \
  "$src"/features/end/zealot/GuideSteps.java "$src"/features/end/zealot/MissingWidget.java \
  "$src"/features/end/zealot/EventXpWatcher.java "$src"/data/ChatObserver.java \
  "$here"/harness/src/com/qtutils/client/features/end/zealot/EventXpTest.java \
  "$here"/harness/src/com/qtutils/client/features/end/golem/TrackerTest.java \
  "$here"/harness/src/com/qtutils/client/features/end/zealot/GuideStepsTest.java
java -cp "$out" com.qtutils.client.features.end.golem.TrackerTest
java -cp "$out" com.qtutils.client.features.end.zealot.GuideStepsTest
java -cp "$out" com.qtutils.client.features.end.zealot.EventXpTest
