#!/usr/bin/env bash
# Compiles the HUD FPS Limit decisions (no game code) and runs their checks.
# Needs JDK 21 or newer. Run from the project folder: harness/hud-cache-test.sh
set -euo pipefail
here="$(cd "$(dirname "$0")/.." && pwd)"
out="$here/harness/out/hud-cache"
rm -rf "$out"
mkdir -p "$out"
javac -d "$out" "$here"/src/client/java/com/qtutils/client/features/render/HudCacheMath.java \
  "$here"/harness/src/com/qtutils/client/features/render/HudCacheMathTest.java
java -cp "$out" com.qtutils.client.features.render.HudCacheMathTest
