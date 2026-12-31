# QTUtils

<p align="center">
  <img src="branding/logo.png" alt="QTUtils" width="160">
</p>

## Description

A Fabric mod for Hypixel SkyBlock that adds various trackers and quality-of-life tools, mostly for farming in The End. 

## Prerequisites

- Fabric API 0.161.0+26.2 (any build for 26.2 works)
- Java 25

## Setup

### Installing the mod

1. Place the [Fabric API](https://modrinth.com/mod/fabric-api) and QTUtils in your `mods` folder.
2. Open in game using `/qt`.

### Building from source

**1.** First, clone the repository
```
git clone https://github.com/Jeff-I235/QT-Utils.git
```
**2.** Change your open directory to the repository
```
cd QT-Utils
```
**3.** Finally, build the project
```
./gradlew build
```

The built mod jar is `build/libs/qtutils-<version>.jar`. Copy it to your `mods` folder. The `-sources` jar
beside it is not for the game.

If Gradle complains about the Java version, set `JAVA_HOME` to a JDK 25.

## Features

### The End
- Zealots: 
	- Kill tracker: Tracks zealot kills
	- Highlight zealots: Highlights zealots different colors depending on their type
	- Lobby Zealot Estimate: Estimate of how close your end lobby is to the next stage of the golem
- Golem and dragons: 
	- Spawn timers: Count down to spawn
	- Health bars: Displays how much health it has remaining
	- Fight reports: How long they took and what your DPS was
	- Loot and stats trackers: Displays average stats and drops for each
- Voidgloom Seraph: 
	- Timers: Count downs for the different phases
	- Alerts: Last Phase Skip warning and boss ending warning and more
	- Stats and Loot Tracking: Kill time and Personal Best, average kill time, and drop tracker
	- QOL visual tweaks: Hide other peoples lasers, bosses and other annoiances during slayers

### Everywhere
- Item Prices: 
	- lowest BIN: Show the lowest bin for a given item in its tooltips
	- Usual price: Shows the typical prices for a given item in its tooltip
	- Bazaar prices: Shows Buy and Sell prices in items tooltips
- Item cooldowns: Display how long until items with cooldowns can be used again
- Warp Cooldowns: Prevent warping after a warp until the warp cooldown has expired
- Chat: Extended history, search, click to copy, and spam filtering
- Keybinds: Map sending commands to custom keybinds
- Waypoints: Mark locations throughout skyblock islands with cutom waypoints
- Player notifications: Notify when a specific player joins or leaves your lobby
- Visuals: Customizable skyblock dark mode, custom hand, smooth steps, hidden arrows and particles
- Editor: move, resize and recolor everything with `/qt gui`

### Online Features

Online Features let QTUtil players in the same lobby help each other:

- **See who else has QTUtils:** a **QT** next to their name in the tab list and a glow around them in a custom color each player picks.
- **Shared stage 4 timers:** when you join late you get the earliest timer in the lobby, for a more accurate idea of when to expect stage 5.
- **Shared Zealot tracking:** a more accurate count of how close the golem is, zealots are counted by all players and averaged.
- **Shared rare drops:** see when your friends get a Tier Boost Core, an Ender Dragon pet or other rare drop.

Online Features are on at first, and you can turn them off or back on at any time in the menu in the API page. While they are off, they send nothing.

**What is sent:** 
- Your in game display name.
- How your QT looks (color settings)
- Which lobby you are in (its id and clock)
- Whether you use Item Prices 
- If you share timers
- The golem's stage and when you saw stage 4 begin
- If you share Zealot kills, how many Zealots you see dying in each part of your end lobby, but only while another QTUtils player is in your lobby.
- If you share rare drops, which one you got and when, but only while another QTUtils player is in your lobby.

**What is kept:** nothing about you is ever saved to storage. It is only ever kept in memory while it is needed, and only QTUtils players
in your lobby are told you are there. Timers and Zealot totals are shared anonymously.

Item Prices only download price lists from the api service and never send private information with the server.

## License

[MIT](LICENSE)

