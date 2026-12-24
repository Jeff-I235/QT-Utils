# QTUtils design

The rules the code follows, the shared subsystems, and how to use them. How each feature works is in
[FEATURE-INTERNALS.md](FEATURE-INTERNALS.md); what players see is in [FEATURES.md](../FEATURES.md).

Client-only Fabric mod. Versions are in `gradle.properties`; Java 25, Mojang mappings. Paths below are under
`src/client/java/com/qtutils/client/`.

## Keeping these files current

Update in the same change as the code. Describe what is there now, with no history.

| Changed | Update |
| --- | --- |
| A feature's behavior, source of data or saved file | FEATURE-INTERNALS.md |
| A shared subsystem, a principle, a convention | this file |
| A setting, command or anything a player sees | FEATURES.md, and README.md for a new feature |
| A harness script | harness/README.md |

## Principles

1. **Read, don't act.** The mod reads what the client already has. It never clicks, opens menus or makes packets.
   Commands go out only through `ServerChat`, because the player clicked or turned on an option tagged [AYOR]
   (Queue Warp). Auto Paste Price, also [AYOR], types on an open sign but never confirms it. Holding back the player's own command is allowed; dropping a built packet is not, since that
   breaks the chat signing chain and gets the player kicked.
2. **Observe, don't poll.** Game data is read once and handed to subscribers. A feature does not scan the tab
   list, sidebar, entities or chat itself.
3. **Decide in pure classes.** Anything that parses, counts or decides takes plain values and imports no game
   code, so the harness can test it. Game-facing classes stay thin.
4. **Open for extension.** A new feature adds a rule, a subscription or a registration. If it needs an edit to
   another feature, or to a shared class that would name it, add a registry instead.
5. **Features stand alone.** Each works with every other one off. What two need goes in a service that belongs to
   neither (`EndServices`).
6. **Off costs nothing.** Rules check their switch once a tick, and unread data is never read. Hooks that run per
   entity per frame do a few field checks at most.
7. **Everything starts off,** except QTUtils Players, and settings are never renamed in a way that loses the player's choice.
8. **Unknown is not a guess.** If ownership or a value can't be worked out, leave it alone or mark it (`~`).
   If it is not known how something in SkyBlock works, check the wiki, then ask the project owner.

## Flow

```
Fabric events, mixins
  -> GameData (tab list, sidebar, entities, chat, arrows)      read once, shared
  -> FeatureManager -> Feature                                 if on, or it tracks while off
       -> pure classes                                         decide
       -> HudWidget | QtChat | Highlights | EntityVisibility | WorldGizmos | WarpRules
  -> EndServices (boss deaths, loot) -> golem and dragon features
```

End of each client tick, in order (`QTUtilsClient`): `ServerClock`, features, `EndServices`,
`EntityVisibility` and `Highlights` refresh, recorder. So a rule switched on in a tick applies from the end of
that tick. For a chat message: features, then `BossEvents`, then `onModifyGameMessage`.

## Subsystems

### Features: `featuremanager/`

`Feature` is the base class, `FeatureManager` dispatches, `Category` is the settings group (END, CHAT, ITEMS, RENDER).
Everything is registered in the constructor. Hooks run only while the feature is on, except
`registerCommands` and `onShutdown`.

| Need | Use |
| --- | --- |
| Tab list, sidebar, entities, each tick before `onClientTick` | `observeTabList`, `observeSidebar`, `observeEntities` |
| Read chat; chat another mod hid | `observeChat`; `observeHiddenChat` |
| Change a chat message | `onModifyGameMessage`, must return the message |
| Action bar, sounds, sent commands | `onActionBarMessage`, `onSoundEvent`, `onCommandSent` |
| Mute a sound | `blocksSound` |
| Several pages, each with a switch | `startPart(title, description)`, check `isPartOn(part)` |
| Heading in the sidebar; shorter page name | `getSubgroup`; `getPageTitle` |
| Keep counting while switched off | `tracksWhileDisabled` |
| Buttons that ask twice; `/qt help` lines | `getPageActions`; `getCommandHelp` |

### Settings and config: `featuremanager/settings/`, `config/`

`registerSetting(...)` gives a setting its row and its saving. Kinds: `BooleanSetting`, `IntSetting`,
`ChoiceSetting`, `ColorSetting` (follows a theme color until the player picks one), `HeadingSetting` (a title only).

- Call `getValue()` at the time of use; never cache it.
- The config key is the name in snake_case. To rename: `.key("old_key")` on a setting, `getLegacyConfigKey()` on
  a feature. A feature that became a setting: `.formerFeature("old_feature")` on the setting.
- `markAyor()` tags anything that acts for the player.
- `ConfigManager` owns `config/qtutils.json`. Register a feature before `ConfigManager.load`.

### Game data: `data/`

`GameData.shared()` holds `tabList()`, `sidebar()`, `entities()`, `chat()` and `arrows()`. The first three are
`TickValue`s: read at most once a tick, and only if asked. `arrows().isOtherPlayers(entity)` is false when the
shooter is unknown.

New source: a class here built on `TickValue`, an accessor and `expire()` in `GameData`, an observer interface,
and an `observe...` method in `Feature`.

### Rules: `rules/TypeRules`

The engine behind hiding and highlighting. A rule is a type, an `on` check (once a tick) and an answer (null
means no opinion); the first answer wins. Rules are cached per class, so other entity types cost almost nothing.

- **Hide:** `EntityVisibility.shared().hideEntities(Type.class, on, predicate)`, or `hideNameTags`. Drawing only;
  the entity stays in the world.
- **Highlight:** `Highlights.add(Type.class, on, entity -> style)`. Create a `HighlightSettings` for the mode,
  color and through-walls settings, register its `all()`, and answer with its `style()`.

### World shapes: `features/highlight/WorldGizmos`

`WorldGizmos.register(drawer)` once; it is called every frame. Draw with the game's `Gizmos`. Shapes stay behind
blocks unless the player chose otherwise. Use `entity.getPosition(partialTick)` for anything that moves.

### End services: `features/end/EndServices`

Passed into the golem and dragon features' constructors. Runs whichever features are on, and resets on a world
change.

- `bosses().onDeath(Boss, listener)`: a kill, with the leaderboard result and the fight if one was timed.
- `bosses().timeWith(Boss, supplier)`: supplies that fight. `onGolemSpawnWait`: stage 4 to 5 time.
- `golemLoot()`, `dragonLoot()`: `onDrop(listener)`, each kind of item once per kill. The window is 15 s after a
  kill you did damage in, 24 blocks (golem) or 30 (dragon) around it.

A new boss means a `Boss` value, a reader in `BossEvents` and a `LootScan` here.

### Warp rules: `features/warp/`

Implement `WarpRule` and call `WarpRules.register(this)`. `holdsBack(command)` stops a warp being sent;
`watchQueued()` returns a watch that gives a reason to drop a queued one. All outgoing commands pass through
`WarpHooks.intercept`.

### On-screen elements: `hud/`

Extend `HudWidget`, call `registerHudWidget`. Build the lines in `measure`, draw them at 0,0 in `draw`;
`HudLayout` owns place, size and look, and the GUI editor and config need nothing more.

- The id is saved, so it never changes.
- Keys in the primary color, values in the secondary: `HudText.keyValue`. No fixed colors, apart from rarities.
- `isShown()` hides it in game. The editor always draws it, so `measure` needs sample text.
- `onlyMoves()` is for a marker of where something of the game's own goes: no scale and no look.
- `HealthBarWidget` is the boss bar; `RareDropAlert.show(...)` is the rare drop notice.

### Chat output: `chat/`

`QtChat` is the only way to write to chat, `ServerChat` the only way to send.

| Need | Call |
| --- | --- |
| A line; with hover text | `info(text)`; `info(text, hover)` |
| A line made of parts | `line(text)`, append, `send(line)` |
| Debug detail | `detail(text)` behind `DebugMode.isEnabled()` |
| Green button; yes or no | `action(...)`; `question(...)` |
| Ask for a menu, with "don't ask again" | `prompt(id, ...)` |
| Tip shown once ever | `tipOnce(id, ...)`, then save the config |

A line printed while a message is being read lands above it. To print below, keep it until the next tick.

### Time: `features/util/`

`ServerClock` counts server ticks and `TickCountdown` counts down in them, so lag does not end a timer early.
`TpsMeter` measures TPS. Use these for anything the server times.

### QTUtils server: `server/`

`QtServer` is the only way to `api.qtutils.win`: `request(path)`, then `send`. Answers arrive on other threads, so keep
them in a volatile field or hand them over with `client.execute`. Never wait for one on the game thread. `Backoff` says
how long to leave a failing server alone. Start the game with `-Dqtutils.server=http://localhost:8080` to use a local one.

What the mod sends is listed in the README under "What the mod sends". Anything new that is sent goes there, and
players are told in game before it is sent the first time.

### Menus: `features/util/MenuWatcher`

Hands an open menu to each `MenuObserver` as `ItemSnapshot`s when it changes. Used by the Zealot Tracker.

### Settings window and editor: `gui/`

`QTUtilsConfigScreen` (`/qt`) builds pages from the features; `HudEditScreen` (`/qt gui`) edits `HudLayout`.
Layout, theme, sliders, search and folds are pure classes in `gui/model/`. All colors come from `GuiTheme`.
A new setting kind needs a `Row`, a case in `FeaturePage`, and saving in `ConfigManager`.

### Mixins: `mixin/`

Keep them to one call into a hook class or registry (`ChatHistoryHooks`, `CustomHandHooks`, `HudCacheHooks`,
`WarpHooks`), which returns the game's own value while the feature is off. List each in
`qtutils.client.mixins.json`; a wrong target crashes at launch. Prefer a Fabric event when there is one.

### Recorder: `record/`

`Recorder.shared()` writes `qt-record-<time>.txt` for finding out what the client sees. `RecordSource` lists what
it can write. Debug mode only; format in [harness/README.md](../../harness/README.md). Record before guessing how
Hypixel sends something.

### Harness: `harness/`

Plain JDK tests of the pure classes, one script per area. `replay-all.sh` replays Zealot recordings against the
Bestiary; run it after any change to the counting.

## Recipes

**Feature:** a `Feature` subclass in `features/<area>/`, registered in `QTUtilsClient` before
`ConfigManager.load`. Off by default, one-sentence descriptions of what each setting changes. Put decisions in a
pure class with a harness test. Reset lobby state when `client.level` changes.

**Command:** add a branch under both `qt` and `qtutils` in `registerCommands`, and a line in `getCommandHelp`.
Debug commands use `.requires(source -> DebugMode.isEnabled())`. Open screens through `client.execute`.

**Saved data:** a `.properties` file in the config folder. Read it in the constructor (damaged values become
defaults), write a few seconds after a change and again in `onShutdown`. Large data goes in its own game folder.

**Reading chat:** text arrives without color codes and may hold several lines. Match the server's exact wording
from the start of the line, since players can type look-alikes.

## Conventions

- One-line comments are `//` with no space after. `/** */` is for multi-line Javadoc.
- The project owner commits and pushes.
- Player docs are short, say what and not how, and skip the obvious.
- Recordings hold chat and player names, and are never published.

## Known gaps

- `GolemFeature` and `DragonFeature` are large. New golem options go in `GolemFeature` until it is split
  (alerts, waypoint, fight report).
- Sounds, action bar and sent commands are hooks on `Feature`, not subscriptions.
- `BossEvents` names its bosses and has a golem-only spawn wait.
- `ChatHistoryFeature` listens for hidden chat itself, because it needs the styled message.
