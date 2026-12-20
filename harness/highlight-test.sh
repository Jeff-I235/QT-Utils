#!/usr/bin/env bash
# Compiles the highlight logic and its settings (no game code) and runs their checks.
# Needs JDK 21 or newer. Run from the project folder: harness/highlight-test.sh
set -euo pipefail
here="$(cd "$(dirname "$0")/.." && pwd)"
src="$here/src/client/java/com/qtutils/client"
out="$here/harness/out/highlight"
rm -rf "$out"
mkdir -p "$out"
javac -d "$out" "$src"/featuremanager/settings/Setting.java "$src"/featuremanager/settings/BooleanSetting.java \
  "$src"/featuremanager/settings/ChoiceSetting.java "$src"/featuremanager/settings/ColorSetting.java \
  "$src"/features/highlight/HighlightMode.java "$src"/features/highlight/HighlightStyle.java \
  "$src"/features/highlight/HighlightRegistry.java "$src"/features/highlight/HighlightSettings.java \
  "$here"/harness/src/com/qtutils/client/features/highlight/HighlightTest.java
java -cp "$out" com.qtutils.client.features.highlight.HighlightTest
