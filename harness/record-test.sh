#!/usr/bin/env bash
# Checks the recorder, the sorting of packets and the writing of unknown objects (no game code).
# Needs JDK 21 or newer. Run from the project folder: harness/record-test.sh
set -euo pipefail
here="$(cd "$(dirname "$0")/.." && pwd)"
src="$here/src/client/java/com/qtutils/client/record"
out="$here/harness/out/record"
rm -rf "$out"
mkdir -p "$out"
javac -d "$out" "$src"/RecordSource.java "$src"/Recorder.java "$src"/ObjectDump.java "$src"/SkinText.java \
  "$here"/harness/src/com/qtutils/client/record/RecordTest.java
java -cp "$out" com.qtutils.client.record.RecordTest
