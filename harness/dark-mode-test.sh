#!/usr/bin/env bash
# Compiles the Dark Mode decisions (no game code) and runs their checks.
# Needs JDK 21 or newer. Run from the project folder: harness/dark-mode-test.sh
set -euo pipefail
here="$(cd "$(dirname "$0")/.." && pwd)"
src="$here/src/client/java/com/qtutils/client/features"
out="$here/harness/out/dark"
rm -rf "$out"
mkdir -p "$out"
javac -d "$out" "$src"/render/dark/GreyMath.java "$src"/render/dark/ShadeSwitch.java "$src"/render/dark/IslandWatch.java \
  "$src"/render/dark/DarkArea.java "$src"/warp/WarpIslands.java \
  "$here"/harness/src/com/qtutils/client/features/render/dark/DarkModeTest.java
java -cp "$out" com.qtutils.client.features.render.dark.DarkModeTest
