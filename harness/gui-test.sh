#!/usr/bin/env bash
# Compiles the settings window's plain-Java classes (no game code) and runs their checks.
# Needs JDK 21 or newer. Run from the project folder: harness/gui-test.sh
set -euo pipefail
here="$(cd "$(dirname "$0")/.." && pwd)"
out="$here/harness/out/gui"
rm -rf "$out"
mkdir -p "$out"
javac -d "$out" "$here"/src/client/java/com/qtutils/client/gui/model/*.java \
  "$here"/src/client/java/com/qtutils/client/featuremanager/settings/Setting.java \
  "$here"/src/client/java/com/qtutils/client/featuremanager/settings/IntSetting.java \
  "$here"/harness/src/com/qtutils/client/gui/model/GuiModelTest.java
java -cp "$out" com.qtutils.client.gui.model.GuiModelTest
