#!/usr/bin/env bash
# Compiles the chat history log (no game code) and runs its checks. Run from the project folder.
# Needs JDK 21 or newer.
set -euo pipefail
cd "$(dirname "$0")/.."
unset JAVA_TOOL_OPTIONS _JAVA_OPTIONS
OUT=harness/out/chat
rm -rf "$OUT"
mkdir -p "$OUT"
javac -d "$OUT" \
  src/client/java/com/qtutils/client/features/chat/history/*.java \
  harness/src/com/qtutils/client/features/chat/history/ChatLogTest.java
java -cp "$OUT" com.qtutils.client.features.chat.history.ChatLogTest
