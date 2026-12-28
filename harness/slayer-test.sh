#!/usr/bin/env bash
# Compiles the Voidgloom Tools decisions (no game code) and runs their checks.
# Needs JDK 21 or newer. Run from the project folder: harness/slayer-test.sh
set -euo pipefail
here="$(cd "$(dirname "$0")/.." && pwd)"
src="$here/src/client/java/com/qtutils/client/features/end/slayer"
out="$here/harness/out/slayer"
rm -rf "$out"
mkdir -p "$out"
javac -d "$out" "$src"/VoidgloomTag.java "$src"/VoidgloomFight.java "$src"/GlyphWatch.java "$src"/DamageWatch.java "$src"/BossClock.java "$src"/SeraphFollow.java "$src"/KillBests.java "$src"/SeraphDrop.java "$src"/../Rarity.java "$src"/SeraphTally.java "$src"/SeraphLootWindow.java "$src"/Slayer.java "$src"/SlayerLevel.java "$src"/SlayerLevels.java "$src"/../../util/ItemSnapshot.java \
  "$src"/../boss/BossHealth.java "$src"/../boss/BossText.java \
  "$here"/harness/src/com/qtutils/client/features/end/slayer/SlayerTest.java
java -cp "$out" com.qtutils.client.features.end.slayer.SlayerTest
