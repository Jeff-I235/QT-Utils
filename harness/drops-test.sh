#!/usr/bin/env bash
# Checks when rare drops are told to other players and which of theirs are shown (no game code).
# Needs JDK 21 or newer. Run from the project folder: harness/drops-test.sh
set -euo pipefail
here="$(cd "$(dirname "$0")/.." && pwd)"
out="$here/harness/out/drops"
rm -rf "$out"
mkdir -p "$out"
javac -d "$out" "$here"/src/client/java/com/qtutils/client/features/end/SharedDrops.java \
  "$here"/harness/src/com/qtutils/client/features/end/SharedDropsTest.java
java -cp "$out" com.qtutils.client.features.end.SharedDropsTest
