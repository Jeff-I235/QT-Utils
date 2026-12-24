#!/usr/bin/env bash
# Checks what the chat search shows (no game code).
# Needs JDK 21 or newer. Run from the project folder: harness/search-test.sh
set -euo pipefail
here="$(cd "$(dirname "$0")/.." && pwd)"
out="$here/harness/out/search"
rm -rf "$out"
mkdir -p "$out"
javac -d "$out" "$here"/src/client/java/com/qtutils/client/features/chat/search/ChatFilter.java \
  "$here"/harness/src/com/qtutils/client/features/chat/ChatFilterTest.java
java -cp "$out" com.qtutils.client.features.chat.ChatFilterTest
