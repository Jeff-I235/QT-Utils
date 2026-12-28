#!/usr/bin/env bash
# Checks which messages can be hidden (no game code).
# Needs JDK 21 or newer. Run from the project folder: harness/messages-test.sh
set -euo pipefail
here="$(cd "$(dirname "$0")/.." && pwd)"
out="$here/harness/out/messages"
rm -rf "$out"
mkdir -p "$out"
javac -d "$out" "$here"/src/client/java/com/qtutils/client/features/chat/ServerMessages.java \
  "$here"/harness/src/com/qtutils/client/features/chat/ServerMessagesTest.java
java -cp "$out" com.qtutils.client.features.chat.ServerMessagesTest
