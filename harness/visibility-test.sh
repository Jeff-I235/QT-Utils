#!/usr/bin/env bash
# Checks the rules for what is not drawn (no game code).
# Needs JDK 21 or newer. Run from the project folder: harness/visibility-test.sh
set -euo pipefail
here="$(cd "$(dirname "$0")/.." && pwd)"
out="$here/harness/out/visibility"
rm -rf "$out"
mkdir -p "$out"
javac -d "$out" "$here"/src/client/java/com/qtutils/client/visibility/HideRules.java \
  "$here"/harness/src/com/qtutils/client/visibility/HideRulesTest.java
java -cp "$out" com.qtutils.client.visibility.HideRulesTest
