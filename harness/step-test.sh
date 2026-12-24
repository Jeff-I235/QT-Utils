#!/usr/bin/env bash
# Checks what counts as an autostep and how the camera glides after one (no game code).
# Needs JDK 21 or newer. Run from the project folder: harness/step-test.sh
set -euo pipefail
here="$(cd "$(dirname "$0")/.." && pwd)"
out="$here/harness/out/step"
rm -rf "$out"
mkdir -p "$out"
javac -d "$out" "$here"/src/client/java/com/qtutils/client/features/render/StepSmoother.java \
  "$here"/harness/src/com/qtutils/client/features/render/StepSmootherTest.java
java -cp "$out" com.qtutils.client.features.render.StepSmootherTest
