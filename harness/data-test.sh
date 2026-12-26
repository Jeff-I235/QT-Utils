#!/usr/bin/env bash
# Checks the once-per-tick value behind the shared game data, the TPS meter and SkyBlockPresence (no game code).
# Needs JDK 21 or newer. Run from the project folder: harness/data-test.sh
set -euo pipefail
here="$(cd "$(dirname "$0")/.." && pwd)"
out="$here/harness/out/data"
rm -rf "$out"
mkdir -p "$out"
javac -d "$out" "$here"/src/client/java/com/qtutils/client/data/TickValue.java \
  "$here"/src/client/java/com/qtutils/client/data/SkyBlockPresence.java \
  "$here"/src/client/java/com/qtutils/client/features/sound/Voidstorm.java \
  "$here"/src/client/java/com/qtutils/client/features/util/TpsMeter.java \
  "$here"/harness/src/com/qtutils/client/data/TickValueTest.java
java -cp "$out" com.qtutils.client.data.TickValueTest
