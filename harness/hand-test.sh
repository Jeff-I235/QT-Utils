#!/usr/bin/env bash
# Compiles the Custom Hand decisions (no game code) and runs their checks.
# Needs JDK 21 or newer. Run from the project folder: harness/hand-test.sh
set -euo pipefail
here="$(cd "$(dirname "$0")/.." && pwd)"
out="$here/harness/out/hand"
rm -rf "$out"
mkdir -p "$out"
javac -d "$out" "$here"/src/client/java/com/qtutils/client/features/render/HandMath.java \
  "$here"/harness/src/com/qtutils/client/features/render/HandMathTest.java
java -cp "$out" com.qtutils.client.features.render.HandMathTest
