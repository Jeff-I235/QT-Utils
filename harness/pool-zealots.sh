#!/usr/bin/env bash
# Tries community Zealot tracking on the recordings two players made in one lobby (no game code).
# Usage, from the project folder: harness/pool-zealots.sh first.txt second.txt
# Needs JDK 21 or newer. Record with Lobby Zealot Lines on, from before a stage begins until it ends.
set -euo pipefail
here="$(cd "$(dirname "$0")/.." && pwd)"
zealot="com/qtutils/client/features/end/zealot"
out="$here/harness/out/pool-zealots"
rm -rf "$out"
mkdir -p "$out"
javac -d "$out" "$here/src/client/java/$zealot"/UnseenKills.java "$here/src/client/java/$zealot"/LobbyZealotLines.java \
  "$here/harness/src/$zealot"/PoolZealots.java
java -cp "$out" com.qtutils.client.features.end.zealot.PoolZealots "$@"
