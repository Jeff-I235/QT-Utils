#!/usr/bin/env bash
# Compiles the dragon logic and the leaderboard reader (no game code) and runs their checks.
# Needs JDK 21 or newer. Run from the project folder: harness/dragon-test.sh
set -euo pipefail
here="$(cd "$(dirname "$0")/.." && pwd)"
src="$here/src/client/java/com/qtutils/client"
out="$here/harness/out/dragon"
rm -rf "$out"
mkdir -p "$out"
javac -d "$out" "$src"/features/dragon/DragonType.java "$src"/features/dragon/DragonLoot.java \
  "$src"/features/dragon/DragonTracker.java "$src"/features/golem/ProtectorDeathReader.java \
  "$src"/features/golem/ProtectorLoot.java \
  "$here"/harness/src/com/qtutils/client/features/dragon/DragonTest.java
java -cp "$out" com.qtutils.client.features.dragon.DragonTest
