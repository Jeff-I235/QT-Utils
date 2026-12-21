<p align="center">
  <img src="branding/logo.png" alt="QTUtils" width="160">
</p>

# QTUtils

[![build](https://github.com/Jeff-I235/QT-Utils/actions/workflows/build.yml/badge.svg)](https://github.com/Jeff-I235/QT-Utils/actions/workflows/build.yml)

A Fabric client mod for Hypixel SkyBlock on Minecraft 26.2: trackers, helper screens and small
quality-of-life tools. It only reads what your client already shows and draws on-screen elements; it
does not send anything the game would not.

This page is for setting the mod up and building it. For what it does, see
[docs/FEATURES.md](docs/FEATURES.md).

## Requirements

| What | Version |
| --- | --- |
| Minecraft | 26.2 |
| Fabric Loader | 0.20.1 or newer |
| Fabric API | 0.161.0+26.2 (any build for 26.2 works) |
| Java | 25 |

## Installing the mod

1. Install [Fabric Loader](https://fabricmc.net/use/installer/) for Minecraft 26.2.
2. Put [Fabric API](https://modrinth.com/mod/fabric-api) and the QTUtils jar in the `mods` folder of
   your game folder (`%appdata%\.minecraft\mods` on Windows).
3. Start the game and type `/qt` in a world or on a server to open the settings.

## Building from source

You need a **JDK 25** (any distribution) and Git. Gradle itself comes with the project (the wrapper
downloads Gradle 9.8.2 the first time).

```
git clone https://github.com/Jeff-I235/QT-Utils.git
cd QT-Utils
./gradlew build          # Windows: gradlew.bat build
```

The mod jar is `build/libs/qtutils-<version>.jar`. The `-sources` jar beside it is for IDEs, not for
the `mods` folder.

**Version number.** Every `gradlew build` on your own computer raises the last number of `version` in
`gradle.properties` (1.0.0 builds as 1.0.1). Builds on GitHub (CI) keep the number, and
`gradlew build -PnoVersionBump` skips the bump.

**Which JDK Gradle uses.** Set `JAVA_HOME` to a JDK 25, or put
`org.gradle.java.home=<path to the JDK>` in `~/.gradle/gradle.properties` (your user folder, not this
project). `./gradlew --version` shows what it picked up.

**Continuous build.** `.github/workflows/build.yml` runs `./gradlew build` with JDK 25 on every push and
pull request and keeps the jars as a build artifact.

## Working on it

Open the project folder in IntelliJ IDEA (open `build.gradle` as a project) or VS Code with the Java
extensions. Gradle sets up the game's code and mappings (Mojang names) on the first import, which
takes a few minutes.

| Task | What it does |
| --- | --- |
| `./gradlew runClient` | Start a Minecraft client with the mod loaded (the `run` folder is its game folder) |
| `./gradlew genSources` | Decompile the game's source so the IDE can show it |
| `./gradlew build` | Compile, remap and write the jars |

The dev client is offline, so to try a Hypixel feature, copy the jar from `build/libs` into your
normal game folder instead, or use the settings, `/qt gui` and the debug commands in the dev client.

### Tests without the game

The counting and decision logic is plain Java and is checked outside Minecraft. Each script compiles
the classes it needs with `javac` and runs its checks. They need a JDK 21 or newer and a Bash shell
(Git Bash or WSL on Windows). From the project folder:

```
for t in harness/*-test.sh; do bash "$t"; done
```

The scripts are `chat`, `dragon`, `golem`, `gui`, `hand`, `highlight`, `hud-cache` and `tracker`.
`harness/replay-all.sh` replays Zealot Tracker recordings against the Bestiary. What each one covers
is in [harness/README.md](harness/README.md). Output goes to `harness/out`, which Git ignores.

## Source layout

Everything is under `src/client/java/com/qtutils/client`. The packages follow the settings window.

| Package | What is in it |
| --- | --- |
| `features/end/golem`, `features/end/dragon`, `features/end/zealot` | The End: Golem Tools and Golem Tracker, Dragon Tools and Dragon Tracker, the Zealot Tracker |
| `features/end/boss` | What the golem and the dragons share: the leaderboard reader and its click links, the fight clock, loot label reading, number text and the chat report pieces. It knows neither boss |
| `features/warp` | The Warp Cooldown, its gate and island table, and `WarpRule`: a feature adds a rule about warps with `WarpRules.register`, so the warp code never names Golem Tools or Dragon Tools |
| `features/chat`, `features/chat/history` | Chat History, the dad jokes, and the chat log code |
| `features/highlight`, `features/render`, `features/util` | The entity highlight and world gizmos, Custom Hand and the HUD FPS limit, and helpers (server ticks, countdowns, menu and chat observers, item reading) |
| `featuremanager`, `config`, `chat`, `hud`, `gui`, `mixin` | The feature and setting model, the saved config, chat output, on-screen elements, the settings window and the game hooks |

Other places: `src/main/resources/fabric.mod.json` (mod metadata and the icon, `assets/qtutils/icon.png`),
`branding/` (the full-size logo for store pages), `docs/` (feature reference), `harness/` (tests).

A new boss follows the golem and the dragon: its own package under `features/end`, the shared pieces
from `features/end/boss`, `WarpRules.register(this)` if it has a warp rule, and one line in
`QTUtilsClient` to register the feature. The warp code and the other bosses stay as they are.

A setting that automates something is marked with `markAyor()` (on a
`Setting`, or on the `Feature` itself): the settings window adds a dark blue [AYOR] tag after its name,
with "Use at your own risk" on hover. The list in [docs/FEATURES.md](docs/FEATURES.md) should follow.

## Troubleshooting

| Problem | Fix |
| --- | --- |
| `Unsupported class file major version` or Gradle says it needs Java 25 | Gradle is running on an older JDK. Point `JAVA_HOME` (or `org.gradle.java.home`) at JDK 25 |
| The IDE shows red code after the first import | Wait for the Gradle sync to finish, then run `./gradlew genSources` and reload the Gradle project |
| The game says Fabric API is missing | Put Fabric API for 26.2 beside the mod in `mods` |
| The version number went up when you only wanted to test a build | Use `./gradlew build -PnoVersionBump` |

## License

[MIT](LICENSE)
