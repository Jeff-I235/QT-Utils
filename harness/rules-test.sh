#!/usr/bin/env bash
# Checks the rules behind hiding and highlighting (no game code).
# Needs JDK 21 or newer. Run from the project folder: harness/rules-test.sh
set -euo pipefail
here="$(cd "$(dirname "$0")/.." && pwd)"
out="$here/harness/out/rules"
rm -rf "$out"
mkdir -p "$out"
javac -d "$out" "$here"/src/client/java/com/qtutils/client/rules/TypeRules.java \
  "$here"/harness/src/com/qtutils/client/rules/TypeRulesTest.java
java -cp "$out" com.qtutils.client.rules.TypeRulesTest
