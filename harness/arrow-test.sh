#!/usr/bin/env bash
# Checks how the extra arrows of a shot are matched to their shooter (no game code).
# Needs JDK 21 or newer. Run from the project folder: harness/arrow-test.sh
set -euo pipefail
here="$(cd "$(dirname "$0")/.." && pwd)"
src="$here/src/client/java/com/qtutils/client/data"
out="$here/harness/out/arrow"
rm -rf "$out"
mkdir -p "$out"
javac -d "$out" "$src"/ArrowVolleys.java \
  "$here"/harness/src/com/qtutils/client/data/ArrowVolleysTest.java
java -cp "$out" com.qtutils.client.data.ArrowVolleysTest
