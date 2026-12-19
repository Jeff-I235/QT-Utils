# QTUtils

A Fabric utility mod for Hypixel SkyBlock on Minecraft 26.2.

## Features

**Zealot Tracker.** Counts your Zealot kills in the Dragon's Nest and the Zealot Bruiser Hideout and
shows them in a small HUD: total and lobby kills, kills per hour, kills since the last Special
Zealot and active time. The HUD is moved and resized with `/qt gui`, and the count carries on
after you close and reopen the game. The count is checked against the
in-game Bestiary and aims to be within 2 kills per 1,000.

The tracker is passive. It only reads what your client already shows (action bar, chat, sidebar,
tab list, sounds, name tags and menus you open) and draws a HUD. It never sends packets, clicks or
opens menus for you.

A few values can only be read from a menu, such as your Bestiary coin bonus. When one is missing,
the mod asks once in chat with a green button that runs the command for that menu, and a red
button to stop asking. Pet bonuses (Grandma Wolf, Enderman) and the skill XP boost are picked up
on their own from your Pets menu and chat; there is nothing to set by hand.

**Chat History.** Keeps your last 5,000 chat lines on screen instead of Minecraft's 100, and puts
them back when you rejoin the same server, with their colors and hover text. The messages and commands you
typed come back in the up-arrow history, in order. Everything is saved on your computer only, per server, in
`qtutils-chat` in the game folder, compressed once a day. Messages another mod hid are saved too
but never shown again. `/qtchat clear` deletes it all. Singleplayer worlds are not saved, and
commands that carry a password, such as `/login`, are never saved.

## Commands

| Command | What it does |
| --- | --- |
| `/qt` or `/qtutils` | Open the settings: an About page, a page for each feature, a search box, and a Theme page for the accent color, background opacity and text size |
| `/qt gui` | Open the GUI editor: every on-screen element is shown over a dimmed screen. Drag one to move it, scroll over it to resize it (down to 20%), right-click it to put it back |
| `/qt help` | List every command |
| `/qt resetprompts` | Show the tips you chose not to see again |
| `/qt debug` | Turn debug mode on or off (extra commands and HUD lines) |
| `/qtchat clear` | Delete the saved chat history of every server |
| `/qtzealot reset` | Start a new Zealot Tracker session at 0 kills |
| `/qtzealot eventxp <percent>` | Set the skill XP boost by hand |
| `/qtzealot record` | Start or stop a recording for bug reports (debug mode) |
| `/qtzealot debug` | Show what the Zealot Tracker has read so far (debug mode) |

## Getting the best count

The mod tells you in chat when it needs something, with a green button that opens the right menu
and the next item to click outlined in green. A red button stops that prompt for good (`/qt
resetprompts` brings them back).

- Turn on a tab list widget that shows Combat Wisdom (`/tablist`, Widgets in The End).
- Open `/be` and The End page once, `/pets` once, and every page of `/ab` once. The mod remembers
  what it read between sessions.
- Optional: turn on the Special Zealot pity widget in the same menu. The tracker compares its count
  with the widget and fixes missed or extra kills within about a minute (setting: Correct with Pity
  Widget).

## Installing

Requires Fabric Loader 0.20.1 or newer, Fabric API and Java 25. Put the jar in your `mods` folder.

## Building

Run `gradlew build`. The jar is written to `build/libs`. Each build on your own computer raises the last number of the version in `gradle.properties` (1.0.0 builds as 1.0.1); builds on GitHub keep it, and `gradlew build -PnoVersionBump` skips the bump. Gradle needs a JDK 25 or newer: set `JAVA_HOME` to it, or put `org.gradle.java.home=<path to the JDK>` in `~/.gradle/gradle.properties`, not in this project. The Zealot Tracker's counting can be
tested without the game: see `harness/README.md`.
