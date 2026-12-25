#!/usr/bin/env bash
# Compiles the Item Cooldowns decisions (no game code) and runs their checks.
# Needs JDK 21 or newer. Run from the project folder: harness/cooldown-test.sh
set -euo pipefail
here="$(cd "$(dirname "$0")/.." && pwd)"
src="$here/src/client/java/com/qtutils/client/features/cooldown"
out="$here/harness/out/cooldown"
rm -rf "$out"
mkdir -p "$out"
javac -d "$out" "$src"/ItemAbility.java "$src"/CooldownTracker.java \
  "$here"/harness/src/com/qtutils/client/features/cooldown/CooldownTest.java
java -cp "$out" com.qtutils.client.features.cooldown.CooldownTest
