#!/usr/bin/env bash
# Checks which particles Hide Close Particles hides (no game code).
# Needs JDK 21 or newer. Run from the project folder: harness/particles-test.sh
set -euo pipefail
here="$(cd "$(dirname "$0")/.." && pwd)"
out="$here/harness/out/particles"
rm -rf "$out"
mkdir -p "$out"
javac -d "$out" "$here"/src/client/java/com/qtutils/client/features/render/CloseParticles.java \
  "$here"/harness/src/com/qtutils/client/features/render/CloseParticlesTest.java
java -cp "$out" com.qtutils.client.features.render.CloseParticlesTest
