# QTUtils features

A reference of everything the mod does, with every setting and command. It is the source for the
Modrinth page. Setup and building are in the [README](../README.md).

## Use at your own risk

A feature or setting that automates something has a dark blue
**[AYOR]** tag after its name in the settings window, and hovering the tag says "Use at your own
risk". We reccomend you think about the implications before utilizing these features, but will not
stop you from using them. With that said we take no liability if anything happens in the case that
you use them.

- **Queue Warp** (Warp Cooldown): sends a command for you once the wait is over. Off at first.

## Features

**Zealot Tracker.** Counts your Zealot kills in the Dragon's Nest and the Zealot Bruiser Hideout and
shows them in a small HUD: total and lobby kills, kills per hour, kills since the last Special
Zealot and active time. The HUD is moved and resized with `/qt gui`, and the count carries on
after you close and reopen the game. The count is checked against the
in-game Bestiary and aims to be within 0.2% accuracy.

The tracker is passive. It only reads what your client already shows (action bar, chat, sidebar,
tab list, sounds, name tags and menus you open) and draws a HUD.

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

**Warp Cooldown.** Holds back a command that moves you to another server (`/warp <place>`, `/hub`,
`/is`, `/island`) when it is sent within 3 seconds of joining a lobby on SkyBlock, Hypixel's own limit,
so Hypixel does not refuse it with "Couldn't warp you!" and restart the wait. A warp to a place on the
island you are already on, such as `/warp drag` or `/warp void` in The End, stays on the same server
and always goes; the island is read from the tab list's Area line (turn on the Area widget). With **Queue Warp** on, the
held-back command goes out by itself after the cooldown expires. Opening a menu while it waits (your inventory, a chest or a SkyBlock menu; not the pause menu or the chat) drops the queued warp. It stops the command before the game sends it, whether you typed it or a keybind
sent it, and adds nothing to what the game sends.

**HUD FPS Limit.** Redraws the HUD only as often as you choose (20 up to Unlimited) and shows the last
picture on the frames in between, which saves a considerable amount of processor time on huds with many elements. The crosshair, hotbar,
chat and health update at that rate. Menus are not affected: while one is open the HUD is drawn the
normal way.

**Golem Tools.** Follows the End Stone Protector in the Dragon's Nest. It reads the golem's stage
from the tab list and shows it as **Golem Stage**; once the body is in the ground, **Golem Loc** shows
which of the six spots it is on (Left, Middle Front, Middle, Middle Back, Right Front, Right Back, as
seen from the Dragon's Gate facing the egg); and when the server announces the spawn, **Golem Spawn**
counts down the 20 seconds. From stage 4, **Golem S4 Timer** counts up (Since S4: 3m 12s), and
when stage 5 is reached the time stage 4 took is printed in chat and kept for the Golem Tracker's
average spawn time. The timer starts from Hypixel's tremor message at stage 3, which comes a couple of seconds before the tab list shows stage 4. Joining a lobby during stage 4 starts the timer at 0, and joining at stage 5 counts
as a wait of 0. If you join a stage 5 lobby where no spawn was announced and the golem is not in sight after a second, Golem Spawn starts anyway, from what is left of the 20 seconds, and shows a `~` in front of the time because it is a guess. It stops as soon as the golem is seen, and a spawn message replaces it with the real countdown. The spawn message also sets stage 5 at once, before the tab list catches up. The countdown follows the server's own ticks, so lag does not make it
end early. Reaching stage 4 or 5 plays a sound and shows a banner (**S4 Found**,
**S5 SPAWNED**), also when you join a lobby where it is already there. Each element can be moved and
recolored in `/qt gui`. In the settings, Golem Tools has two pages under End, then Golem: **Helper
GUIs** (the four elements) and **Utilities** (the alerts, the highlight, the waypoint and the chat
lines), each with its own switch, so either can be turned off without the other.

Two Utilities settings guard your warps in a golem lobby (both on at first). **Confirm Warp at S4**:
while the golem is at stage 4, a warp out of the lobby is held back once and only goes if you send
the same command again within 5 seconds; warps to other places in The End, such as `/warp drag`,
go at once. **Cancel Queued Warp at S4/S5**: a warp the Warp Cooldown queued is dropped if the
golem reaches stage 4 or 5 while it waits, for example when you queued it before the tab list
showed the stage. A warp you queue knowing the golem is already at stage 4 is kept. All six spots come with coordinates built in; with debug mode on, any that are off can be fixed with
`/qtgolem mark <spot>` while standing next to that golem's head.

**Golem health bar.** Under Helper GUIs, **Show Health Bar** adds an on-screen bar for the spawned golem and **Health Bar Color** sets the fill (it follows the theme's primary color until you pick one, and Reset goes back to that; the element is moved and restyled in `/qt gui` like the other elements). The numbers come from the golem's name tag, which you can read when you are close, so they are as exact as the tag (about 0.1M steps). With **Debug Mode** on, the bar shows where its reading came from. When the golem dies, the bar stays up at zero for 10 seconds.

**Click a name for the profile viewer.** On the golem's and the dragons' leaderboards each player's
name is clickable: a click runs `/pv <name>`, yours too. It is always on and has no setting. The line
looks the same and shows no hover text; only the name is clickable, not the rank before it.

The **Highlight** setting marks the spawned golem on your screen: Hitbox
draws a box around it, Glow outlines it and shows it through walls, Both does both, and **Highlight Color**
sets the color. Only the golem's Iron Golem is marked, and only in a lobby whose tab list shows a golem. It is off until you pick a mode, and nothing is sent to the server.

A **Waypoint** beacon beam rises from the golem through stage 4, so it is easy to spot when you
arrive; at stage 5 it only shows while you are more than 10 blocks away, so it is not in your way
during the fight. Like a real beacon beam, it does not show through blocks. Its color is set with
**Waypoint Color**.

When the golem dies, QTUtils reads the leaderboard and prints your **Golem Loot Weight** (what the
wiki calls Quality: placement + Zealots contributed, up to 100, + 50 × your damage / first place's
damage). Hover over it to see how it adds up and which drops you had enough weight for (Tier Boost Core
250, Protection VII 240, End Stone Protector Shard 240). A second line shows how long the fight took in real seconds and your
**DPS** (damage / seconds), timed from the spawn, or from when you arrived if you came in late. The
fight is timed in server ticks (20 a second), so a lagging server does not lower your DPS. DPS is written in thousands, cut to one decimal (3,678.1k for 3,678,100), in chat, the hover and the Golem Tracker. Dragon
Tools times its fights the same way. Hover over
it to see the DPS of the top three damagers.

**Golem Tracker** (the Stats Tracker page under Golem). An on-screen element, moved and restyled in `/qt gui`, that keeps End Stone
Protector totals over every session: golem kills, average DPS, average golem time, average spawn time,
highest DPS and highest damage, then each drop with its name in its in-game color (Tier Boost Core in
Legendary gold, Crystal Fragment in Epic purple, and so on). The settings page has the master switch
at the top and **Only in The End** (on at first), then a switch for every stat and every drop, grouped
under Stats and Loot. **Count Dragon Crystals** (on at first) adds the Crystal Fragments you get
from end crystals you break in a dragon fight to the Crystal Fragment total: when the chat says you
destroyed an Ender Crystal, the labels around you are read for 5 seconds and any Crystal Fragment
among them is counted once. **Show
Droprate** puts the share of your kills each rare drop came from after its count, in dark gray;
Enchanted End Stone, Crystal Fragments and the End Stone Protector Shard come with nearly every
kill, so they get none. A golem
counts only if you did damage to it. Drops are read from the labels that float where the golem died,
each kind once per kill; the End Stone Protector Shard is counted from its chat message, since it goes
straight to your Hunting Box. The fight time and the spawn wait come from Golem Tools, so those
figures are only kept while Golem Tools is on. Reset Stats and Reset Loot ask for a second click.
`/qt golemstats set <figure> <value>` sets any figure by hand, for example `kills`, `highest_dps`,
`average_time` or `average_spawn_time` (in seconds), `tier_boost_core`, or `crystal_fragment_drops`
(the kills it dropped in); chat suggests the names. The three averages (DPS, golem time and spawn time) are over your last 50 fights or waits only, not over the kill count, so setting `kills` to your bestiary number does not weigh them down. Setting an average makes it stand in for those 50, and each new fight moves it by a fiftieth. Highest DPS and highest damage are your best ever.

**Dragon Tools.** Follows the Ender Dragon fights in the Dragon's Nest, with two pages under End,
then Dragon. **Helper GUIs** has the **Dragon Spawn** element: when the eighth Summoning Eye goes in,
it counts down the 10 seconds to the spawn on the server's own ticks. **Utilities** prints two lines
when a dragon you hit dies. **Remove Stuck Boss Bar** (on at first) hides the dragon's boss bar at the top of the screen when no living dragon has been around for a second and the server has not changed the bar, which happens when dragons die too fast for the server to clear it, and also when you join a lobby where the bar is stuck. It goes by what is in the world, not by whether a death was seen. **Show Health Bar** and **Health Bar Color** (Helper GUIs) add a dragon health bar. **Match Health Bar to Dragon** (off at first) colors the bar like the dragon instead, and **Hide Vanilla Boss Bar** (Helper GUIs, off at first) stops the game from drawing its own boss bar for the dragon, since the health bar shows the same thing; other boss bars are not touched. **Match Highlight to Dragon** does the same for its highlight (not the crystals'): orange for Superior, red for Strong, purple for Unstable, beige for Old, gray for Protector, aqua for Wise and white for Young. While the kind is not known the chosen color is used. It reads the health from the scoreboard or tab list; if no line there can be read it falls back to the percentage in the vanilla boss bar. When you join mid-fight and only the current health is shown, the highest value seen is taken as the maximum. After the dragon dies the bar stays up at zero for 10 seconds.

**Loot Quality** is your base for your damage placement (300 for 1st,
250 for 2nd, 200 for 3rd, down to 70), plus 100 for each eye you placed, plus 100 times your damage
over first place's; hover over it for how it adds up and which drops of that dragon it reaches, with
your chance (the pet, Aspect of the Dragons and Dragon Claw chances grow with your eyes). Each dragon
has its own armor, and the Superior (Dragon Horn, Power VII), Young (Dragon Scale) and Unstable
(Travel Scroll) dragons have extras. **Fight Time & DPS** gives the time from the spawn to the death
and your damage per second, with the top three damagers' on hover. The **Highlight** setting marks
the dragon with a box, a glow or both, and **End Crystal Highlight** does the same for the end
crystals on the pillars. Eyes are counted from chat, so eyes placed before you joined the lobby are
not counted as yours. Two **Warps** settings guard a warp the Warp Cooldown queued (both on at
first): **Cancel Queued Warp on Dragon Spawn** drops it if the dragon spawns while it waits, and
**Cancel Queued Warp on Eye Placed** drops it if a Summoning Eye goes in while it waits. A warp queued
when the dragon was already up, or the eyes already going, is kept. The names on the
dragon leaderboard are clickable too.

**Dragon Tracker** (the Stats Tracker page under Dragon). Keeps your dragon totals over every
session. Every drop is counted: each dragon's fragments and armor, Aspect of the Dragons, Dragon
Claw, Horn and Scale, the Travel Scroll, Power VII, Pearlescent Dye, the pearls and the two Ender
Dragon pets, plus your kills of each dragon and the Dragon Essence from the leaderboard. The
on-screen element only shows your dragon kills and the Epic and Legendary pets (in their rarity
colors, with **Show Droprate** for the share of kills each came from), and **Only in The End** hides
it elsewhere. `/qt dragonstats` lists everything. A dragon counts only if you did damage, and drops
are read from the loot labels near you, each kind once per kill.

**Rare drop alerts.** When a rare drop lands for you, its name shows big and bold in the middle of
the screen in its rarity's color, between scrambled letters, with the challenge-complete sound: a
Tier Boost Core, Protection VII or Pearlescent Dye from the golem (Rare Drop Alert in Golem, Utilities)
and an Epic or Legendary Ender Dragon pet or a Pearlescent Dye from a dragon (Rare Drop Alert in
Dragon, Utilities). The alert also plays the totem of undying animation with the item in it: a red
dye for the Tier Boost Core, an enchanted book for Protection VII, the pet's head for the dragon pets
and the dye's head for the dye, with the totem's own particles. It is part of the alert, so there is
one switch for both.

**Custom Hand.** Changes how your hand and the item in it look in first person. Move it with Position
X, Y and Z (in centimetres) and turn it with Rotation X, Y and Z (in degrees); Hand Scale (0.1 to 2.0)
makes the hand and item smaller or bigger. An option keeps an empty hand as Minecraft draws it, and
another includes the off hand, mirrored. Swing Speed (0.1 to 3.0) makes your arm swing faster or slower, and 1.7 Block Hit shows the old sword blocking pose while you hold right-click
with a sword. It only changes how things look; nothing is sent to the server and nothing actually
blocks. It starts off, with every value at Minecraft's own.

## The settings window

The window opens on the page you had open last, until the game is closed; after a restart it opens on About. The feature list on the left folds. Click a heading (End) or a subheading (Golem) to hide what is under it, and click again to open it. The **+** and **-** buttons on the first heading open or fold everything. Folds are kept while the game is running and are ignored while you search, so a match is never hidden. Color settings are a small swatch; click it to open a picker (saturation and brightness square, hue bar, hex field and Reset) that closes when you click away.

## Commands

| Command | What it does |
| --- | --- |
| `/qt` or `/qtutils` | Open the settings: an About page, then pages grouped by End (Golem with its Helper GUIs, Utilities and Stats Tracker, Dragon with its Helper GUIs, Utilities and Stats Tracker, then the Zealot Tracker), General Chat and Render & World, a search box, and under Mod Settings a Theme page for the primary color, secondary color, background opacity and text size. On-screen elements, the golem highlight and the waypoint follow the theme's colors until you give them their own |
| `/qt gui` | Open the GUI editor: every on-screen element is shown over a dimmed screen. Drag one to move it, scroll over it to resize it (down to 20%), Ctrl and right-click it to put its place and size back. Click the small color square beside an element to change its look: primary color (titles and keys such as `Kills:`) and secondary color (values), text alignment (left, center, right), a background on or off (off at first), and chroma (a moving rainbow instead of the primary color). Reset All also puts the looks back. Hide Tips removes the box of instructions at the top so elements can be placed behind it, and Show Tips brings it back |
| `/qt help` | List every command |
| `/qt resetprompts` | Show the tips you chose not to see again |
| `/qt debug` | Turn debug mode on or off (extra commands and HUD lines) |
| `/qtchat clear` | Delete the saved chat history of every server |
| `/qt golemstats set <figure> <value>` | Set a Golem Tracker figure by hand, such as `kills`, `average_time` (seconds) or `crystal_fragment` |
| `/qt dragonstats` | List your dragon kills of each dragon and every drop tracked: pets, rare drops, each dragon's fragments and armor, pearls and Dragon Essence |

### Debug commands

These only exist after `/qt debug` turns debug mode on, and are left out of `/qt help` until then.

| Command | What it does |
| --- | --- |
| `/qt raredroptest <item>` | Show the rare drop notice, with its sound and totem animation, for `tier_boost_core`, `protection_vii`, `pearlescent_dye`, `epic_dragon_pet` or `legendary_dragon_pet`, without a kill |
| `/qtgolem spots` | List where each of the six golem spots is |
| `/qtgolem mark <spot>` | Record a golem spot (`left`, `middle_front`, `middle`, `middle_back`, `right_front`, `right_back`) at the nearest placed head, or where you stand |
| `/qtgolem scan` | List placed heads near you and what the tab list says about the golem |
| `/qtgolem reset` | Forget the spots you recorded |
| `/qtzealot reset` | Start a new Zealot Tracker session at 0 kills |
| `/qtzealot record` | Start or stop a recording for bug reports |
| `/qtzealot debug` | Show what the Zealot Tracker has read so far |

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
