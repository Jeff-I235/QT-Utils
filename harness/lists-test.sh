#!/usr/bin/env bash
# Checks the keybinds, waypoints and players lists: which key does what, reading a typed waypoint,
# repairing saved values, and who joins and leaves the lobby (no game code).
# Needs JDK 21 or newer. Run from the project folder: harness/lists-test.sh
set -euo pipefail
here="$(cd "$(dirname "$0")/.." && pwd)"
out="$here/harness/out/lists"
lists="$here/src/client/java/com/qtutils/client/features/lists"
rm -rf "$out"
mkdir -p "$out"
javac -d "$out" "$lists"/Keybind.java "$lists"/KeyPresses.java "$lists"/Waypoint.java "$lists"/WaypointInput.java \
  "$lists"/WatchedPlayer.java "$lists"/LobbyWatch.java \
  "$here"/harness/src/com/qtutils/client/features/lists/ListsTest.java
java -cp "$out" com.qtutils.client.features.lists.ListsTest
