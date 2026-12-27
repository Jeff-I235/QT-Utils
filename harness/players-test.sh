#!/usr/bin/env bash
# Checks reading players and the lobby from the tab list, remembering them, and when to ask the server (no game code).
# Needs JDK 21 or newer. Run from the project folder: harness/players-test.sh
set -euo pipefail
here="$(cd "$(dirname "$0")/.." && pwd)"
out="$here/harness/out/players"
rm -rf "$out"
mkdir -p "$out"
client="$here/src/client/java/com/qtutils/client"
players="$client/features/players"
javac -encoding UTF-8 -d "$out" "$players"/PlayerRow.java "$players"/KnownPlayers.java "$players"/LobbyId.java "$players"/CheckInTimer.java "$players"/StandardColor.java "$players"/PlayerLook.java "$players"/PlayerGlow.java \
  "$client"/featuremanager/settings/Setting.java "$client"/featuremanager/settings/ChoiceSetting.java \
  "$client"/server/Backoff.java "$here"/harness/src/com/qtutils/client/features/players/PlayersTest.java
java -cp "$out" com.qtutils.client.features.players.PlayersTest
