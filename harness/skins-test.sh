#!/usr/bin/env bash
# Checks which skin a head shows while the next one loads (no game code).
# Needs JDK 21 or newer. Run from the project folder: harness/skins-test.sh
set -euo pipefail
here="$(cd "$(dirname "$0")/.." && pwd)"
out="$here/harness/out/skins"
rm -rf "$out"
mkdir -p "$out"
render="$here/src/client/java/com/qtutils/client/features/render"
javac -d "$out" "$render"/LastReady.java "$render"/HeadItemKey.java \
  "$here"/harness/src/com/qtutils/client/features/render/SkinsTest.java
java -cp "$out" com.qtutils.client.features.render.SkinsTest
