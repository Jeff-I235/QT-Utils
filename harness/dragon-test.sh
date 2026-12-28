#!/usr/bin/env bash
# Compiles the dragon logic and the leaderboard reader (no game code) and runs their checks.
# Needs JDK 21 or newer. Run from the project folder: harness/dragon-test.sh
set -euo pipefail
here="$(cd "$(dirname "$0")/.." && pwd)"
src="$here/src/client/java/com/qtutils/client"
out="$here/harness/out/dragon"
rm -rf "$out"
mkdir -p "$out"
javac -d "$out" "$src"/features/end/dragon/DragonType.java "$src"/features/end/dragon/DragonLoot.java \
  "$src"/features/end/dragon/DragonTracker.java "$src"/features/end/dragon/DragonDrops.java "$src"/features/end/Rarity.java "$src"/features/end/boss/LootCount.java \
  "$src"/features/end/dragon/DragonTally.java "$src"/features/end/dragon/DragonWarpGuard.java "$src"/features/end/dragon/DragonTab.java "$src"/features/end/dragon/DragonBossBar.java "$src"/features/end/boss/BossLeaderboardReader.java \
  "$src"/features/end/boss/BossText.java "$src"/features/end/boss/RareStreak.java \
  "$here"/harness/src/com/qtutils/client/features/end/dragon/DragonTest.java
java -cp "$out" com.qtutils.client.features.end.dragon.DragonTest
