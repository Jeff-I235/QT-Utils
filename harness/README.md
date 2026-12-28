# Zealot tracker replay harness

Replays a tracker recording (`/qt record` in debug mode, with Zealot Replay Lines on) through the mod's real counting classes, outside
Minecraft, and compares the count with every Bestiary checkpoint in the recording. A change to the
engine can be scored on all recordings in seconds.

`Replay.java` drives `ZealotKillEngine` the way `ZealotTrackerFeature` does: action bar, kill dings,
purse, chat (including hidden chat), Combat Wisdom, held item enchants, worn armor, name tags and
coin data, with the recorded timestamps and a tick every 50 ms. It is in the same package as the
engine so it can reach package-private members, but it lives here, outside the mod's source tree.

## Recorder

`/qt record` opens a page for starting a recording and choosing what goes in it. It only works in
debug mode and is not tab completed. Files are `qt-record-<time>.txt` in the game folder, one event per
line: milliseconds since the start, a tag and the details, separated by tabs. `PKT` and `SENT` are
whole packets, `ENT`, `PROJ` and `ENTGONE` entities, `VIEW...` what is on screen; other tags are the
Zealot Tracker's own. `CHUNKJOIN` and `CHUNKTIME` (Chunk Times) come 8 seconds after a join: for each
chunk, the milliseconds from the join until it was there (`arrived`) and until its first and last
visible part was ready to be drawn. `-1` is never, such as a chunk out of view.

## Running

From the project folder, with JDK 21 or newer:

```
harness/replay-all.sh            # every recording in recordings/
harness/replay-all.sh -Dtags=false
```

One recording, with a line per Bestiary checkpoint:

```
java -cp harness/out -Darea=nest -Dfollow=true -Dcoins=harness/qtutils-coin-data.properties \
  com.qtutils.client.features.end.zealot.Replay "recordings/<file>.txt"
```

Output per checkpoint: `CP <time> truth <Bestiary Zealots since start> replay <count> live <what the
tracker counted in game> interval <error in this interval> net <error so far>`.

## Options

| Option | Meaning |
| --- | --- |
| `-Darea=nest\|hideout` | Area at the start (the sidebar is not recorded) |
| `-Dfollow=true` | After the start, follow the areas the action bar names |
| `-Dcoins=<file>` | Saved coin data (`config/qtutils-coin-data.properties` from the game) |
| `-Devent=30` | Event Combat XP bonus in percent |
| `-Dtags=false` | Leave the name tags out, as a build without the tag scanner would |
| `-Dverbose=true` | Print every count |

The pet that was out at the start is taken from the recording's `COINDATA` line.

## Checks

The harness reproduces the live tracker exactly at every checkpoint when the recording was made
with the same engine (Hideout recording, 15 of 15 checkpoints; Nest recording with `-Dtags=false`,
because that game build had no tag scanner).

## Unit checks

Each script compiles one group of the mod's pure classes (no game code) with its checks and runs
them. Run from the project folder with JDK 21 or newer; each prints `<n> checks, <f> failed` and
exits non-zero on a failure.

| Script | Covers | Checks |
| --- | --- | --- |
| `harness/chat-test.sh` | Chat History log, codec, server keys, sent filter, server-switch carry-over | 53 |
| `harness/search-test.sh` | What the chat search shows | 8 |
| `harness/messages-test.sh` | Which of Hypixel's messages Hide Messages can hide | 29 |
| `harness/guard-test.sh` | An error stops only the feature it is in, is logged and told once, and its rules and listeners go quiet | 18 |
| `harness/config-test.sh` | Saving over a file safely, setting a damaged one aside, not writing over one that cannot be read | 20 |
| `harness/data-test.sh` | The once-per-tick value behind the shared game data, the TPS meter, knowing SkyBlock while a lobby loads, when a Voidstorm is on | 34 |
| `harness/dragon-test.sh` | Dragon eyes, spawns, leaderboard and essence, loot quality, drops for each dragon, loot labels, the tracker's totals, the queued-warp rules for a spawn and an eye, the stuck boss bar rule, the tab list reader, rare drops on two kills in a row | 93 |
| `harness/golem-test.sh` | Golem stage, spots, tracker, spawn countdown, loot weight, leaderboard reader and top damagers, fight clock in real time and server ticks, waypoint, the rough spawn countdown, health reading from name tags and scoreboard lines, inferring the last spot, the shared stage 4 timer, a whole golem from stage 4 to its death | 373 |
| `harness/slayer-test.sh` | Voidgloom Seraph tags, its health on the entity, shield speed, laser and last laser timing, following a glyph, when other bosses may be hidden, whose a beam or head is, kill time and the 1 minute warning, personal bests, short DPS, tracker totals and which items are drops, the level and XP of every slayer, the current quest, following the own boss out of sight and after its death | 282 |
| `harness/lobby-zealots-test.sh` | Counting the lobby's Zealots toward a golem stage, when a count can be compared, and the estimate of kills out of view, what is shared with other players, combining two players' recordings | 66 |
| `harness/zealot-highlight-test.sh` | Telling Zealots from other endermen, and which kind each is | 35 |
| `harness/tracker-test.sh` | Golem Tracker stats and spawn waits, loot labels, boss events, once-per-kill loot counting, older labels left out, drop rates, `/qt golemstats set`, Warp Cooldown gate, queue and same-island warps, the golem's stage 4 warp confirmation and queued-warp cancel, the warp rule registry, the menu path to the Combat Wisdom and pity tab widgets, the missing-widget counter, reading the skill XP boost | 153 + 31 + 8 |
| `harness/highlight-test.sh` | Highlight modes, settings, theme-following colors | 41 |
| `harness/gui-test.sh` | Settings window and GUI editor models: theme and chroma speed, layout, looks and secondary chroma, text contrast, element sizes, what the editor shows, cancelling its changes, sliders and what a number setting says, search, scroll, the [AYOR] tag, sidebar folds and keeping them | 409 |
| `harness/hand-test.sh` | Custom Hand math | 39 |
| `harness/skins-test.sh` | Which skin a head shows while the next one loads or is missing, telling items apart | 16 |
| `harness/step-test.sh` | What counts as a step up a block or a slab, the camera glide after one | 67 |
| `harness/particles-test.sh` | Which particles are too close to be drawn | 17 |
| `harness/cooldown-test.sh` | Item ability lore, when a cooldown starts and how the server corrects it | 60 |
| `harness/dark-mode-test.sh` | Dark Mode colors, brightness, areas, which island it is and when the world is drawn again | 90 |
| `harness/hud-cache-test.sh` | HUD FPS Limit timing | 18 |
| `harness/record-test.sh` | The recorder, packet sorting, writing unknown objects, naming skins | 39 |
| `harness/price-test.sh` | Item price keys, odd price warnings, the listing price, the auction price sign, bazaar prices as text, last seen prices, amounts in sacks, price age, when prices are downloaded | 79 |
| `harness/live-test.sh` | The live connection against a small server of its own: events, breaking, coming back, refusals, price versions. Uses `harness/stubs` in place of the classes that need the game | 40 |
| `harness/players-test.sh` | Player names and the lobby in the tab list, what is remembered about players, when to check in, waiting after failures, who glows | 78 |
| `harness/arrow-test.sh` | Matching the extra arrows of a shot to their shooter, telling players from mobs built as players | 15 |
| `harness/drops-test.sh` | Which rare drops are told to other players and when, and which of theirs are shown | 15 |
| `harness/lists-test.sh` | Keybinds (which one a press runs, modifiers, once while held, on release), reading `/qt wp add`, waypoint names, player names, who joined or left the lobby | 52 |
| `harness/rules-test.sh` | The rules behind hiding and highlighting | 12 |

## Two players' Lobby Zealots together

`harness/pool-zealots.sh first.txt second.txt` compares two recordings of one lobby, made with only Lobby Zealot
Lines on. For each stage that ended in both it shows what each player saw, what they saw together, and whether entity ids and the
lobby's clock agree between the two.
