# QTUtils feature internals

What each feature does and how. Settings and commands are in [FEATURES.md](../FEATURES.md); the shared
subsystems named here are in [DESIGN.md](DESIGN.md). Update the entry in the same change as the feature.

Paths are under `src/client/java/com/qtutils/client/features/`.

| Feature | Class | Tests (`harness/`) |
| --- | --- | --- |
| Zealot Tracker | `end/zealot/ZealotTrackerFeature` | `replay-all.sh`, `tracker-test.sh` |
| Golem Tools | `end/golem/GolemFeature` | `golem-test.sh`, `tracker-test.sh` |
| Golem Tracker | `end/golem/GolemTrackerFeature` | `tracker-test.sh` |
| Dragon Tools | `end/dragon/DragonFeature` | `dragon-test.sh` |
| Dragon Tracker | `end/dragon/DragonTrackerFeature` | `dragon-test.sh` |
| Warp Cooldown | `warp/WarpCooldownFeature` | `tracker-test.sh` |
| Chat History | `chat/ChatHistoryFeature` | `chat-test.sh`, `search-test.sh` |
| Item Prices | `price/PriceFeature` | `price-test.sh` |
| QTUtils Players | `players/PlayersFeature` | `players-test.sh` |
| Performance HUD | `hud/HudInfoFeature` | `data-test.sh` (TPS) |
| Hide Other Players' Arrows | `render/HideArrowsFeature` | `arrow-test.sh`, `rules-test.sh` |
| Custom Hand | `render/CustomHandFeature` | `hand-test.sh` |
| HUD FPS Limit | `render/HudFpsLimiterFeature` | `hud-cache-test.sh` |

## Zealot Tracker

Counts Zealot and Bruiser kills, checked against the Bestiary.

- **Counting** (`ZealotKillEngine`): the action bar shows `+X Combat (total/next)`. The rise of the total divided
  by the reward gives the kills, including ones whose message never showed.
- **Dragon's Nest** (`ZealotNestSolver`): several mobs share the total, so each rise is split into whole mobs by
  what each would give at the player's Combat Wisdom. Kill dings, dying mobs' name tags (`NestKillTags`) and purse
  payments (`CoinEngine`) settle ties.
- **Runic mobs** give no Combat XP and are counted from the Runecrafting message.
- **Pity correction** (`PityCheck`): compares the count with the pity widget and corrects a gap that lasts, not a
  brief one.
- **Inputs it can't read passively** (Combat Wisdom widget, Bestiary, pets, accessories, Midas Touch, pity widget): one
  `QtChat.prompt` at a time, and `GuideSteps` picks the menu item `PromptGuideScreen` outlines.
- **Event XP** (`EventXpWatcher`): read from the boost message shown when joining from another Hypixel lobby.
- **Saved:** `qtutils-zealot-session.properties`, `qtutils-coin-data.properties`.
- **Limits:** estimating the whole lobby's kills from visible deaths was studied and is not accurate enough at
  every spot.

## Golem Tools

Two parts, Helper GUIs and Utilities. `GolemTracker` holds the lobby's state.

- **Stage:** the tab list line, read twice before it counts. The tremor and spawn chat messages come first and win
  over a late tab list.
- **Alerts:** when stage 4 or 5 is reached, or already is on joining; a sound, and a banner drawn in `onRenderHud`.
- **Location:** looks for the body's head block in the six spots' boxes (`GolemSpots`) as chunks load, and twice a
  second after. Five empty spots mean the sixth (`SpotSearch`).
- **Spawn timer:** a 400 server tick countdown from the spawn message. Joining at stage 5 without one gives a
  rough countdown, marked `~`.
- **S4 timer:** real time from the tremor message, or from the join.
- **Health:** the nearest name tag naming the Protector (`BossHealth`). Kept at zero for 10 s after death.
- **Highlight, waypoint:** a rule on `IronGolem`, and a `WorldGizmos` beam. The beam shows through stage 4, then
  only beyond 10 blocks (`GolemWaypoint`).
- **Mute Explosions, Hide Damage Numbers, Hide Other Players' Arrows:** on during `GolemFightWindow`, from stage 5
  until 2 s after the death. They use `blocksSound`, a name tag rule and an entity rule.
- **Warps:** implements `WarpRule`; decisions in `GolemWarpGuard`. The same warp sent again within 5 s goes.
- **After the kill:** `BossEvents` gives the leaderboard. `ProtectorLoot` works out the loot weight, `FightClock`
  the time in server ticks, `GolemReport` the lines. They print a tick later, to land under the leaderboard.
- **Leaderboard names:** `LeaderboardLinks` adds the `/pv` click in `onModifyGameMessage`.

## Golem Tracker

Totals over every session, counted while switched off too.

- **Kills, DPS, damage:** from `BossEvents.onDeath`, only if you did damage. Averages cover the last 50
  (`GolemStats`).
- **Fight and spawn times** come from Golem Tools, so they need it on.
- **Drops:** the floating labels, through `golemLoot()`, once per kind per kill. The Shard goes straight to the
  Hunting Box, so it is read from chat.
- **Crystal Fragments from end crystals:** breaking one always gives exactly one fragment, straight to the inventory
  or sacks, and never drops an item. Each "You destroyed an Ender Crystal!" line adds one.
- **Saved:** `qtutils-golem-tracker.properties`, 5 s after a change.

## Dragon Tools

Two parts, Helper GUIs and Utilities. `DragonTracker` reads chat, `DragonTab` the tab list.

- **Spawn timer:** starts at the eighth eye, in server ticks.
- **Eyes and dragon:** from chat, and from the tab list for a lobby joined midway. The tab list is ignored for 5 s
  after a dragon dies, because it lags.
- **Health bar:** `BossHealth`. Hide Vanilla Boss Bar and Remove Stuck Boss Bar (`DragonBossBar`) hide the game's
  bars through `BossHealthOverlayAccessor`. A bar is stuck if no dragon is alive.
- **Highlights:** rules on `EnderDragon` and `EndCrystal`.
- **Hide Egg Explosion:** the flying blocks are block displays. Those within 20 blocks of the egg are hidden from
  the eighth eye until 10 s after the spawn.
- **Hide Other Players' Arrows:** an entity rule, on from the eighth eye until the dragon is gone.
- **Warps:** implements `WarpRule`; decisions in `DragonWarpGuard`.
- **Loot Quality, Fight Time & DPS:** as the golem's, with `DragonLoot` and `DragonReport`. Only eyes seen in chat
  count as yours.

## Dragon Tracker

Counts every drop and kill, and shows the kills and the two Ender Dragon pets. Kills come from
`BossEvents.onDeath` if you did damage, drops from `dragonLoot()`, Dragon Essence from the leaderboard. Totals are
in `DragonTally`, saved to `qtutils-dragon-tracker.properties`.

## Rare drop alerts

The golem and dragon tools each listen to their loot scan and call `RareDropAlert.show`. `ScreenEffectRendererMixin`
slows the totem animation it plays. `show` also prints "<player> has obtained <item>!" through `QtChat`, so it is
local, and `/qt raredroptest` prints it too. The dragon alert is for the two pets, the Power VII Book and the dye.

## Warp Cooldown

- `ClientPacketListenerMixin` passes every outgoing command to `WarpHooks`: feature rules first, then `WarpGate`,
  which holds a warp for 3 s after a join.
- `WarpIslands` maps warps to islands. A warp within the tab list's Area always goes.
- Queue Warp sends the held command through `ServerChat` about 3.2 s after the join, unless a menu is open or a
  `WarpRule` drops it.

## Chat History

- `ChatComponentMixin` raises the chat window's three limits of 100 and reports each stored message.
- `ChatLogStore` appends to one file per server per day in `qtutils-chat/`, and gzips finished days on a worker
  thread.
- On joining, saved messages go straight into the window's own list, behind the new ones. They skip the message
  events, so nothing counts them twice. Clicks that run commands are removed.
- `CarryOver` spots a Hypixel server switch, which keeps the window, so nothing is restored on top of it.
- `SentFilter` keeps password commands out.

**Chat Search** (`ChatSearch`), a setting of Chat History:

- Fabric's screen events catch Ctrl+F on a `ChatScreen` and add the box. Keys typed in it don't reach the chat
  screen, apart from Escape and the page keys.
- `ChatComponentMixin` leaves messages `ChatFilter` doesn't match out of the drawn lines. The stored messages are
  untouched, so clearing the filter and redrawing brings them back.
- The box goes where its `HudWidget`, a marker drawn only in the GUI editor, is placed.

## Item Prices

- **Download** (`PriceList`): `/v1/lowestbin` and `/v1/bazaar` whole, once a minute while on SkyBlock, off the game
  thread. The ETag makes an unchanged list a tiny reply. After failures it waits up to 5 minutes and keeps the old
  prices. The bazaar is only downloaded while Bazaar Prices is on.
- **Key** (`PriceKey`): the SkyBlock id, plus what tells pets, books, runes and potions apart. It must match
  `Item.java` and `Bazaar.key` in the server project; change them together. In debug mode the tooltip shows the key.
- **Tooltip** (`PriceFeature`): Fabric's `ItemTooltipCallback`, looked up in memory. The last item's key is kept,
  since a tooltip asks every frame.
- **Odd prices** (`Price.verdict`): under half or over double the median, with at least 10 sales.
- **Price sign:** the item is taken from slot 13 of Create BIN Auction as that menu closes (`AuctionMenu`), and used
  when a sign reading "Your auction / starting bid" opens. Auto Paste types through the sign's own text field
  (`AbstractSignEditScreenAccessor`). The offset is taken once from the stack's price (`Price.listingPrice`).
- **Age** (`PriceTable`): measured with the server's clock, so a wrong computer clock does not matter.
- **Limits:** stars, reforges, attributes and pet levels are not in the key, so a warning can be about an upgrade.

## QTUtils Players

Checks in with the server whether the feature is on or off; the switch only decides about the colors.

- **Names** (`PlayerRow`): the tab list rows that start with a level, `[508] Name`. SkyBlock's rows are placeholders
  without the player's UUID, so names are all there is.
- **When** (`CheckInTimer`): 2 s after a lobby change, at most every 10 s then, every 30 s for players who join the
  lobby, and every 2 minutes regardless. `KnownPlayers` keeps each answer, so a name is asked about again only after
  about 2 minutes.
- **Login** (`PlayerService`): the server sends a challenge, the mod joins through Mojang with the SHA-1 of `qtutils:`
  and the challenge, and gets a token for a day. The mod makes the id itself so that the server can't have the player
  join somewhere else. A 401 later means logging in again.
- **Notice:** the first check-in waits until the chat message about what is sent was shown once.
- **Colors:** `PlayerTabOverlayMixin` passes each row to `TabNameHooks`. Other mods' own tab lists don't go through it.
- In debug mode chat says how many names each check-in asked about.

## Performance HUD

Four small `HudWidget`s. TPS comes from `TpsMeter`, which times the server's time packets. The day is the world time
divided by 24,000.

## Hide Other Players' Arrows

One entity rule using `arrows().isOtherPlayers`; the golem and dragon options add the same rule with their own `on`
check.

- Hypixel names the shooter of only the first arrow of a shot. `ArrowVolleys` matches the extras (Terminator and
  similar) by position: same x and z, up to 0.5 lower, within 1 s.
- Some mobs are built as players. They have a version 2 UUID or a name no account could have, and count as mobs.
- An arrow with no known shooter stays visible.

## Custom Hand

`ItemInHandRendererMixin` moves, turns and scales each hand; `LivingEntityMixin` changes the local player's swing
length. Both ask `CustomHandHooks`, with the math in `HandMath`. Visual only.

## HUD FPS Limit

`HudCacheHooks` draws the HUD into its own picture at the chosen rate and shows that picture on the frames between.
`HudCacheMath` decides which frames redraw. Bypassed while a menu is open, or if anything fails.

Profilers count the game's own HUD drawing as QTUtils while this is on.
