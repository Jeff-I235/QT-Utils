#!/usr/bin/env bash
# Compiles the tracker's counting classes with the replay harness and replays every recording.
# Usage: harness/replay-all.sh [extra -D options], run from the project folder.
# Needs JDK 21 or newer. Set COINS to the saved coin data file if it is not in the default place.
set -euo pipefail
cd "$(dirname "$0")/.."
unset JAVA_TOOL_OPTIONS _JAVA_OPTIONS
SRC=src/client/java/com/qtutils/client/features
OUT=harness/out
COINS=${COINS:-harness/qtutils-coin-data.properties}
rm -rf "$OUT"
mkdir -p "$OUT"
javac -d "$OUT" \
  $SRC/end/zealot/ZealotKillEngine.java $SRC/end/zealot/ZealotNestSolver.java $SRC/end/zealot/NestKillTags.java \
  $SRC/end/zealot/CoinEngine.java $SRC/end/zealot/CoinSources.java $SRC/end/zealot/ZealotChatObserver.java $SRC/end/zealot/PityCheck.java \
  $SRC/../data/ChatObserver.java $SRC/util/MenuObserver.java $SRC/util/ItemSnapshot.java \
  harness/src/com/qtutils/client/features/end/zealot/Replay.java

run() {
  local area=$1 file=$2
  shift 2
  java -cp "$OUT" -Darea="$area" -Dfollow=true -Dcoins="$COINS" "$@" \
    com.qtutils.client.features.end.zealot.Replay "$file" | tail -1
}

# Each recording starts in the area listed in harness/start-areas.txt (file name, a tab, nest or
# hideout), else in the Hideout if its name says so, else in the Nest. After that the area follows
# the action bar.
AREAS=harness/start-areas.txt
for f in recordings/*.txt; do
  name=$(basename "$f")
  area=$( [ -f "$AREAS" ] && awk -F'\t' -v n="$name" '$1==n {print $2}' "$AREAS" )
  if [ -z "$area" ]; then
    case "$f" in
      *Hideout*) area=hideout ;;
      *) area=nest ;;
    esac
  fi
  printf '%-60.60s ' "$(basename "$f")"
  run "$area" "$f" "$@"
done
