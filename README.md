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

**HUD FPS Limit.** Redraws the HUD only as often as you choose (20 up to Unlimited) and shows the last
picture on the frames in between, which saves processor time on a fast machine. The crosshair, hotbar,
chat and health update at that rate. Menus are not affected: while one is open the HUD is drawn the
normal way.

**Golem Tools.** Follows the End Stone Protector in the Dragon's Nest. It reads the golem's stage
from the tab list and shows it as **Golem Stage**; once the body is in the ground, **Golem Loc** shows
which of the six spots it is on (Left, Middle Front, Middle, Middle Back, Right Front, Right Back, as
seen from the Dragon's Gate facing the egg); and when the server announces the spawn, **Golem Spawn**
counts down the 20 seconds. The countdown follows the server's own ticks, so lag does not make it
end early. Reaching stage 4 or 5 plays a sound (the iron golem's death sound at stage 4, an anvil landing at stage 5) and shows a banner (**S4 Found**,
**S5 SPAWNED**), also when you join a lobby where it is already there. Each element can be moved and
recolored in `/qt gui`, and the alert, sound, banner and each element can be switched off in the
settings. All six spots come with coordinates built in; fix any that are off with
`/qtgolem mark <spot>` while standing next to that golem's head.

The **Highlight** setting marks the spawned golem (every Iron Golem you can see) on your screen: Hitbox
draws a box around it, Glow outlines it and shows it through walls, Both does both, and **Highlight Color**
sets the color. It is off until you pick a mode, and nothing is sent to the server.

A **Waypoint** beacon beam rises from the golem through stage 4, so it is easy to spot when you
arrive; at stage 5 it only shows while you are more than 10 blocks away, so it is not in your way
during the fight. Like a real beacon beam, it does not show through blocks. Its color is set with
**Waypoint Color**.

When the golem dies, QTUtils reads the leaderboard and prints your **Golem Loot Weight** (what the
wiki calls Quality: placement + Zealots contributed, up to 100, + 50 × your damage / first place's
damage). Hover over it to see how it adds up and which drops you had enough weight for (Tier Boost Core
250, Protection VII 240, End Stone Protector Shard 240). A second line shows how long the fight took in real seconds and your
**DPS** (damage / seconds), timed from the spawn, or from when you arrived if you came in late.

**Custom Hand.** Changes how your hand and the item in it look in first person. Move it with Position
X, Y and Z (in centimetres) and turn it with Rotation X, Y and Z (in degrees); Hand Scale (0.1 to 2.0)
makes the hand and item smaller or bigger. An option keeps an empty hand as Minecraft draws it, and
another includes the off hand, mirrored. Swing Speed (0.1 to 3.0) makes your arm swing faster or slower, and 1.7 Block Hit shows the old sword blocking pose while you hold right-click
with a sword. It only changes how things look; nothing is sent to the server and nothing actually
blocks. It starts off, with every value at Minecraft's own.

**Golem Tracker.** Keeps totals for the End Stone Protector over every session, on its own page: golem kills, average and highest DPS, average golem time, highest damage, and how many of each drop you found. A golem you did no damage to counts for nothing. Drops are read from the loot that floats where the golem died, and the End Stone Protector Shard from the chat message, since it goes straight to your Hunting Box. The page has buttons to reset the stats and the loot. `/qt golemstats set <figure> <value>` sets any figure by hand, for example `kills`, `highest_dps`, `average_time` (in seconds) or `tier_boost_core`; chat suggests the names.

**Warp Cooldown.** Holds back a `/warp <place>` sent within a few seconds of joining a lobby on SkyBlock (3 by default), so Hypixel does not refuse it with "Couldn't warp you!" and restart the wait. It stops the command before the game sends it, whether you typed it or a macro or keybind did, and adds nothing to what the game sends.

## Commands

| Command | What it does |
| --- | --- |
| `/qt` or `/qtutils` | Open the settings: an About page, a page for each feature, a search box, and a Theme page for the accent color, secondary color, background opacity and text size. Elements and highlight colors without a color of their own follow the theme's accent and secondary colors |
| `/qt gui` | Open the GUI editor: every on-screen element is shown over a dimmed screen. Drag one to move it, scroll over it to resize it (down to 20%), Ctrl and right-click it to put its place and size back. Click the small color square beside an element to change its look: accent and primary color (the color of titles and values, and of the other text), text alignment (left, center, right), a background on or off, and chroma (a moving rainbow instead of the accent color). Reset All also puts the looks back |
| `/qt help` | List every command |
| `/qt resetprompts` | Show the tips you chose not to see again |
| `/qt debug` | Turn debug mode on or off (extra commands and HUD lines) |
| `/qtchat clear` | Delete the saved chat history of every server |
| `/qtgolem spots` | List where each of the six golem spots is |
| `/qtgolem mark <spot>` | Record a golem spot (`left`, `middle_front`, `middle`, `middle_back`, `right_front`, `right_back`) at the nearest placed head, or where you stand |
| `/qtgolem scan` | List placed heads near you and what the tab list says about the golem |
| `/qtgolem reset` | Forget the spots you recorded |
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
