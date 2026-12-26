#!/usr/bin/env bash
# Checks telling the kinds of Zealot apart (no game code).
# Needs JDK 21 or newer. Run from the project folder: harness/zealot-highlight-test.sh
set -euo pipefail
here="$(cd "$(dirname "$0")/.." && pwd)"
out="$here/harness/out/zealot-highlight"
rm -rf "$out"
mkdir -p "$out"
javac -d "$out" "$here"/src/client/java/com/qtutils/client/features/end/zealot/ZealotKind.java \
  "$here"/harness/src/com/qtutils/client/features/end/zealot/ZealotKindTest.java
java -cp "$out" com.qtutils.client.features.end.zealot.ZealotKindTest
