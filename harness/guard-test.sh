#!/usr/bin/env bash
# Checks that an error stops only the feature it is in (no game code).
# Needs JDK 21 or newer. Run from the project folder: harness/guard-test.sh
set -euo pipefail
here="$(cd "$(dirname "$0")/.." && pwd)"
src="$here/src/client/java/com/qtutils/client/featuremanager/core"
out="$here/harness/out/guard"
rm -rf "$out"
mkdir -p "$out"
javac -d "$out" "$src"/Guard.java "$here"/harness/src/com/qtutils/client/featuremanager/core/GuardTest.java
java -cp "$out" com.qtutils.client.featuremanager.core.GuardTest
