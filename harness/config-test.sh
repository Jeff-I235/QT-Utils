#!/usr/bin/env bash
# Checks how saved files are written, and what happens to a damaged one (no game code).
# Needs JDK 21 or newer. Run from the project folder: harness/config-test.sh
set -euo pipefail
here="$(cd "$(dirname "$0")/.." && pwd)"
src="$here/src/client/java/com/qtutils/client/config"
out="$here/harness/out/config"
rm -rf "$out"
mkdir -p "$out"
javac -d "$out" "$src"/SafeFile.java "$src"/PropertiesFile.java \
  "$here"/harness/src/com/qtutils/client/config/SafeFileTest.java
# From inside the folder, so java gets no Unix path
cd "$out"
java -cp . com.qtutils.client.config.SafeFileTest .
