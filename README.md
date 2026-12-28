# QTUtils

<p align="center">
  <img src="branding/logo.png" alt="QTUtils" width="160">
</p>

## Description

QTUtils is a Fabric client mod for Hypixel SkyBlock on Minecraft 26.2. It adds trackers, helper
screens and small quality-of-life tools, mostly for farming in The End.

Type `/qt` in a world or on a server to open the settings, and `/qt gui` to move and restyle the
on-screen elements.

## Prerequisites

| What | Version |
| --- | --- |
| Minecraft | 26.2 |
| Fabric Loader | 0.20.1 or newer |
| Fabric API | 0.161.0+26.2 (any build for 26.2 works) |
| Java | 25 |

To build the mod yourself you also need Git and a JDK 25. Gradle comes with the project.

## Setup

### Installing the mod

1. Install [Fabric Loader](https://fabricmc.net/use/installer/) for Minecraft 26.2.
2. Put [Fabric API](https://modrinth.com/mod/fabric-api) and the QTUtils jar in the `mods` folder of
   your game folder (`%appdata%\.minecraft\mods` on Windows).
3. Start the game and type `/qt` to open the settings.

### Building from source

```
git clone https://github.com/Jeff-I235/QT-Utils.git
cd QT-Utils
./gradlew build          # Windows: gradlew.bat build
```

The mod jar is `build/libs/qtutils-<version>.jar`. Copy it to your `mods` folder. The `-sources` jar
beside it is not for the game.

If Gradle complains about the Java version, set `JAVA_HOME` to a JDK 25.

## Features

The full list, with every setting and command, is in [docs/FEATURES.md](docs/FEATURES.md).

- **Zealot Tracker:** counts your Zealot kills in the Dragon's Nest and the Zealot Bruiser Hideout,
  with kills per hour and kills since the last Special Zealot.
- **Lobby Zealots:** estimates how many Zealots your lobby still needs for the golem's next stage.
- **Zealot Highlight:** a color each for regular, Ender Chest and Special Zealots, Bruisers included.
- **Golem Tools and Golem Tracker:** End Stone Protector stage, location, spawn countdown, health
  bar, highlight, waypoint, fight report with loot weight and DPS, and your lifetime kills and drops.
- **Dragon Tools and Dragon Tracker:** spawn countdown, health bar, highlights, fight report with
  loot quality and DPS, and your lifetime dragon kills and drops.
- **Voidgloom Tools:** for the Enderman Slayer boss: health and time left, shield counter, glyph and laser timers,
  warnings, kill time, a color for your boss and its heads, and hiding other players' bosses or only their lasers.
- **Slayer Stats Tracker:** Voidgloom Seraph kills, average kill time, drops, drop rates and your Slayer level.
- **Rare drop alerts:** notifies you when you get a rare drop from the golem or a dragon.
- **Warp Cooldown:** holds back a warp that Hypixel would refuse right after joining a lobby, and can
  send it for you once the wait is over.
- **Chat History:** keeps your last 5,000 chat lines, brings them back when you rejoin a server, and lets you
  search them with Ctrl+F.
- **Hide Messages:** keeps power orb, flare and slayer messages out of your chat.
- **Copy Messages:** left-click a chat message to copy it, with Ctrl for clickable ones.
- **Item Prices:** shows the lowest BIN, the usual sale price and the bazaar prices in an item's tooltip.
- **Item Cooldowns:** shows how long item abilities still need, on the hotbar or in a list on screen.
- **QTUtils Players:** see who else in your lobby uses QTUtils by the QT behind their name in the tab list and the glow
  around them, and pick the color of yours.
- **Golem Sharing:** join a lobby during stage 4 and get the real timer from QTUtils players who were there first.
- **Smooth Steps:** smooths the camera when the Autostep Talisman, a slab or a stair takes you up.
- **Smooth Animated Skins:** stops helmets, pets and other heads with animated skins from flickering.
- **Custom Hand and HUD FPS Limit:** change how your hand looks in first person, and save processor
  time on busy HUDs.
- **Info Display:** FPS, coordinates, server TPS and server day.
- **Dark Mode:** turns bright blocks dark grey in The End and five other areas. Works with your resource pack.
- **Mute Portal Sounds, Mute Enderman Sounds and Mute Thunder from Voidstorm:** on SkyBlock only.
- **Hide Other Players' Arrows:** hides their arrows everywhere, or only during boss fights.
- **Hide Close Particles:** keeps particles out of your face in first person.
- **Keybinds:** send or type a command with a key.
- **Waypoints:** your own, for each island, with a name, a color and a beam.
- **Player Notifications:** know when a player on your list joins or leaves your lobby.
- **GUI editor and themes:** move, resize and recolor every on-screen element.

## What the mod sends

Online Features let QTUtils players in the same lobby help each other out:

- **See who else has QTUtils:** a **QT** behind their name in the tab list and a glow around them, in a color each player
  picks.
- **Shared stage 4 timers:** join late and still see when stage 4 really began.
- **Shared Zealot tracking:** a better count of how close the golem is, from what all of you see.
- **Shared rare drops:** see when one of your friends gets a Tier Boost Core, an Ender Dragon pet or another rare drop.

Online Features are on at first, and you can turn them off or back on at any time in `/qt`, under
API. While they are off, they send nothing.

**What is sent:** your name, how your QT looks, which lobby you are in (its id and clock), whether you use Item Prices and, if you
share timers, the golem's stage and when you saw stage 4 begin. If you share Zealot kills, how many Zealots you see dying in each part of
The End and which parts were in view, but only once another QTUtils player is or was in your lobby. If you share rare drops, which one you got
and when, but only while another QTUtils player is in your lobby.

**What is kept:** nothing about you is ever saved to disk. It stays in memory while it is needed, and only QTUtils players
in your lobby are told you are there. Timers and Zealot totals are shared without saying who they came from.
Rare drops are shown with your name.

Item Prices only downloads price lists from the api service and never shares private information with the server.

## License

[MIT](LICENSE)

QT Utils was made with the help of Claude AI, and as such will remain free and open source.
That being said, we take no responsibility for any actions that happen as a consequence of using it. 
Bug reports and suggestions can be forwarded to `jeffqt` on discord.
