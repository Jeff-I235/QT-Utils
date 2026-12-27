#!/usr/bin/env bash
# Checks counting the lobby's Zealots toward a golem stage (no game code).
# Needs JDK 21 or newer. Run from the project folder: harness/lobby-zealots-test.sh
set -euo pipefail
here="$(cd "$(dirname "$0")/.." && pwd)"
src="$here/src/client/java/com/qtutils/client/features/end"
out="$here/harness/out/lobby-zealots"
rm -rf "$out"
mkdir -p "$out"
javac -d "$out" "$src"/golem/GolemStage.java "$src"/zealot/LobbyZealots.java "$src"/zealot/UnseenKills.java "$src"/zealot/ZealotTally.java "$src"/zealot/LobbyZealotLines.java \
  "$here"/harness/src/com/qtutils/client/features/end/zealot/PoolZealots.java \
  "$here"/harness/src/com/qtutils/client/features/end/zealot/LobbyZealotsTest.java
java -cp "$out" com.qtutils.client.features.end.zealot.LobbyZealotsTest
