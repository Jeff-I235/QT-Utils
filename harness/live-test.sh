#!/usr/bin/env bash
# Checks the live connection against a small server of its own: events, breaking, coming back and refusals (no game code).
# Needs JDK 21 or newer. Run from the project folder: harness/live-test.sh
set -euo pipefail
here="$(cd "$(dirname "$0")/.." && pwd)"
out="$here/harness/out/live"
rm -rf "$out"
mkdir -p "$out"
server="$here/src/client/java/com/qtutils/client/server"
javac -d "$out" "$here"/harness/stubs/com/qtutils/QTUtils.java "$here"/harness/stubs/com/qtutils/client/ModInfo.java \
  "$server"/Backoff.java "$server"/QtServer.java "$server"/EventReader.java "$server"/LiveTimer.java "$server"/LiveConnection.java "$server"/PriceNews.java \
  "$here"/harness/src/com/qtutils/client/server/LiveTest.java
java -Dqtutils.server=http://127.0.0.1:18099 -cp "$out" com.qtutils.client.server.LiveTest
