# Zealot tracker replay harness

Replays a tracker recording (`/qtzealot record`) through the mod's real counting classes, outside
Minecraft, and compares the count with every Bestiary checkpoint in the recording. A change to the
engine can be scored on all recordings in seconds.

`Replay.java` drives `ZealotKillEngine` the way `ZealotTrackerFeature` does: action bar, kill dings,
purse, chat (including hidden chat), Combat Wisdom, held item enchants, worn armor, name tags and
coin data, with the recorded timestamps and a tick every 50 ms. It is in the same package as the
engine so it can reach package-private members, but it lives here, outside the mod's source tree.

## Running

From the project folder, with JDK 21 or newer:

```
harness/replay-all.sh            # every recording in recordings/
harness/replay-all.sh -Dtags=false
```

One recording, with a line per Bestiary checkpoint:

```
java -cp harness/out -Darea=nest -Dfollow=true -Dcoins=harness/qtutils-coin-data.properties \
  com.qtutils.client.features.skyblock.Replay "recordings/<file>.txt"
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
