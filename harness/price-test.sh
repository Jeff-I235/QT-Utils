#!/usr/bin/env bash
# Checks the item price keys, odd price rules, price age and when prices are downloaded (no game code).
# Needs JDK 21 or newer. Run from the project folder: harness/price-test.sh
set -euo pipefail
here="$(cd "$(dirname "$0")/.." && pwd)"
out="$here/harness/out/price"
rm -rf "$out"
mkdir -p "$out"
price="$here/src/client/java/com/qtutils/client/features/price"
javac -d "$out" "$price"/PriceKey.java "$price"/Price.java "$price"/PriceTable.java "$price"/LastSeen.java "$price"/SackAmount.java "$price"/AuctionMenu.java "$price"/BazaarPrice.java "$price"/PriceTimer.java \
  "$here"/src/client/java/com/qtutils/client/server/PriceNews.java \
  "$here"/harness/src/com/qtutils/client/features/price/PriceTest.java
java -cp "$out" com.qtutils.client.features.price.PriceTest
