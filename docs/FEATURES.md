# QTUtils features

Everything QTUtils does, with its settings and commands. Setup is in the [README](../README.md).

Open the settings with `/qt`. Every on-screen element can be moved, resized and recolored with
`/qt gui`. Each feature has its own switch, and most have switches for their parts. **Everything is
off the first time you start the mod**, except [Online Features](#online-features), so turn on only what you want.

## Use at your own risk

A setting that does something for you, instead of only showing information, has a dark blue
**[AYOR]** tag after its name in the settings window. Hovering the tag says "Use at your own risk".
Think about what the setting does before turning it on. We take no responsibility for what happens
if you use one.

## The End

### Zealot Tracker

Counts your Zealot kills in the Dragon's Nest and the Zealot Bruiser Hideout and shows them in a
small on-screen element:

- total kills and kills in this lobby
- kills per hour
- kills since your last Special Zealot
- active time

The count is saved and carries on after you close and reopen the game. It is checked against your
in-game Bestiary and aims to stay within 0.2%. **Reset Zealot Session** on the tracker's page starts
over at 0 kills.

The tracker is passive. It reads the action bar, chat, sidebar, tab list, sounds, name tags and the
menus you open, and draws an element on screen.

**Getting the best count.** The mod tells you in chat when it needs something, with a green button
that opens the right menu and outlines the next item to click. A red button stops that prompt for
good (`/qt resetprompts` brings the prompts back).

- Turn on the Stats widget with Combat Wisdom shown (`/tablist`, Widgets in The End).
- With **Correct with Pity Widget** on, also turn on the Pity widget with Special Zealots shown in the
  same menu. The tracker compares its count with the widget and fixes missed or extra kills within
  about a minute.
- Open `/be` and The End page once, `/pets` once, and every page of `/ab` once. The mod remembers
  what it read.

While a tab list widget is missing in The End, the Zealot Tracker shows a red line about it and
reminds you in chat every minute.

Pet bonuses (Grandma Wolf, Enderman) and Hypixel's skill XP boosts are picked up on their own from your Pets
menu and chat. A boost is read when you join SkyBlock from a Hypixel lobby.

### Zealot Highlight

Its page is under The End, then Zealot. Each kind has its own switch and color:

- **Regular Zealots:** normal Zealots and Bruisers.
- **Ender Chest Zealots:** Zealots and Bruisers holding an Ender Chest.
- **Special Zealots**

**Style** is a hitbox, a glow or both. Neither shows through walls: a Zealot peeking out from behind
a block glows only where you can see it.

### Lobby Zealots

A prototype. Shows about how many Zealots the lobby has killed toward the golem's next stage, out of 1,000. Kills too far away
to see are estimated. Near the Dragon's Nest gate it is usually within 50; from the edges of the map it can be off by more.
With [Share Zealot Kills](#online-features) it also counts what other QTUtils players see, which is far closer. A `+` means nobody
counted from the start of the stage. **Only Show During Stage 4** hides it in the other stages, but still counts.

### Golem Tools

Follows the End Stone Protector in the Dragon's Nest. Its pages are under The End, then Golem, and each
has its own switch.

**HUD**

- **Golem Stage:** the golem's current stage, read from the tab list.
- **Golem Loc:** which of the six spots the golem is on once its body is in the ground (Left, Middle
  Front, Middle, Middle Back, Right Front, Right Back, as seen from the Dragon's Gate facing the
  egg). Once five spots have been seen without a golem, the sixth is shown, even before you get
  close to it.
- **Golem Spawn:** a 20 second countdown that starts when the server announces the spawn. If you join
  a stage 5 lobby where no spawn was announced, it starts from what is left and shows a `~` in front
  of the time, because it is a guess. The real countdown replaces it when the spawn is announced.
  Lag does not make it end early.
- **Golem S4 Timer:** counts up from stage 4 (Since S4: 3m 12s). It starts at Hypixel's tremor
  message, a couple of seconds before the tab list shows stage 4. When stage 5 is reached, the time
  stage 4 took is printed in chat. Joining during stage 4 starts the timer at 0,
  unless [Share Stage 4 Timer](#online-features) knows better.
- **Health Bar:** a bar for the spawned golem. Its name uses the element's
  primary color and the bar its secondary color, which you set in the GUI editor. The numbers come
  from the golem's name tag, so you need to be close, and they change in steps of about 0.1M. After
  the golem dies, the bar stays up at zero for 10 seconds.

**Alerts & Chat**

- **Stage 4 / 5 Alert:** plays a sound, shows a banner (**S4 Found**, **S5 SPAWNED**) or both, also when
  you join a lobby where the golem is already there.
- **Rare Drop Alert:** see [Rare drop alerts](#rare-drop-alerts).
- **Old Lobby Alert:** a chat message at stage 4 if the lobby is 30 or more days old and may restart.
- **Stage 4 Time**, **Loot Weight** and **Fight Time & DPS** are chat messages; see After the kill.
- **Hide Shard Message:** the Golem Tracker still counts the Shard.

**Visuals & Sound**

- **Highlight:** marks the spawned golem. Hitbox draws a box around it, Glow outlines it through
  walls, and Both does both. **Highlight Color** sets the color. It is off until you pick a mode.
- **Waypoint:** a beacon beam above the golem through stage 4, so it is easy to find when you arrive.
  At stage 5 it only shows while you are more than 10 blocks away. **Waypoint Color** sets its color.
- **Mute Explosions:** mutes explosion sounds from stage 5 until the golem is dead.
- **Hide Damage Numbers:** hides damage numbers from stage 5 until the golem is dead.
- **Hide Other Players' Arrows:** hides their arrows from stage 5 until the golem is dead.

**Warps**

- **Confirm Warp at Stage 4:** while the golem is at stage 4, a warp out of the lobby is held
  back once and only goes if you send the same command again within 5 seconds. Warps to other places
  in The End, such as `/warp drag`, go at once.
- **Cancel Queued Warp at Stage 4 / 5:** a warp queued by the Warp Cooldown is dropped if the
  golem reaches stage 4 or 5 while it waits. A warp you queue when the golem is already at stage 4 is
  kept.

**Clickable names.** On the golem's and the dragons' leaderboards, a click on a
player's name runs `/pv <name>`. It is always on.

**After the kill.** QTUtils reads the leaderboard and prints your **Golem Loot Weight**: your damage
placement, plus the Zealots you contributed (up to 100), plus 50 × your damage divided by first
place's damage. Hover over it to see how it adds up and which drops you had enough weight for (Tier
Boost Core 250, Protection VII 240, End Stone Protector Shard 240). A second line shows how long the
fight took and your **DPS**, timed from the spawn, or from when you arrived if you came in late.
Hover over it to see the top three damagers' DPS. DPS is written in thousands with one decimal, so
3,678,100 shows as 3,678.1k. Fights are timed in server ticks, so a laggy server does not lower your
DPS.

### Golem Tracker

An on-screen element (Stats Tracker page under Golem) with your End Stone Protector totals over every
session:

- golem kills, average DPS, average golem time, average spawn time
- highest DPS and highest damage
- each drop, with its name in its in-game color (Tier Boost Core in Legendary gold, Crystal Fragment
  in Epic purple, and so on)

The page has a master switch, **Only in The End**, and a switch for every stat and
drop. A golem counts only if you did damage to it. Drops are counted from the labels that float where
the golem died, and the End Stone Protector Shard from its chat message. Everything is
counted even while the tracker is switched off.

- **Show Droprate** shows the share of your kills each rare drop came from, in dark gray. Enchanted
  End Stone, Crystal Fragments and the Shard come with nearly every kill, so they get none.
- **Count Dragon Crystals** adds the Crystal Fragments you get from end crystals you
  break in a dragon fight.
- **Reset Stats** and **Reset Loot** ask for a second click.
- Average DPS, golem time and spawn time are taken over your **last 50** fights or waits, so older
  fights drop out. Highest DPS and highest damage are your best ever.
- `/qt golemstats set <figure> <value>` sets a figure by hand, for example `kills`, `highest_dps`,
  `average_time` or `average_spawn_time` (in seconds), `tier_boost_core`, or `crystal_fragment_drops`
  (the kills it dropped in). Chat suggests the names. Setting an average makes it stand in for the
  last 50, and each new fight then moves it by a fiftieth.

### Dragon Tools

Follows the Ender Dragon fights in the Dragon's Nest. Its pages are under The End, then Dragon.

**HUD**

- **Dragon Spawn:** counts down the 10 seconds to the spawn once the eighth Summoning Eye goes in.
- **Health Bar:** a bar with the dragon's health. Its name uses the element's primary color and
  the bar its secondary color, which you set in the GUI editor. **Match Health Bar to Dragon** colors
  both by dragon type instead. The bar stays up at zero for 10 seconds after the dragon dies.
- **Hide Vanilla Boss Bar:** hides the game's own boss bar for dragons. Other boss bars are not
  touched.

**Alerts & Chat**

- **Rare Drop Alert:** see [Rare drop alerts](#rare-drop-alerts).
- **Loot Quality:** prints your loot quality when the dragon dies, with the drops it reaches and your
  chance of each. Hover over it to see how it adds up. Eyes are counted from chat, so eyes placed
  before you joined the lobby are not yours.
- **Fight Time & DPS:** prints the fight time and your DPS, with the top three damagers' on hover.

**Visuals**

- **Highlight:** marks the dragon with a box, a glow or both. **Match Highlight to Dragon** colors it
  by dragon type. **End Crystal Highlight** does the same for the end crystals on the pillars.
- **Hide Other Players' Arrows:** hides their arrows during the dragon fight.
- **Hide Egg Explosion:** hides the flying blocks when the dragon egg explodes.
- **Remove Stuck Boss Bar:** hides the dragon's boss bar when it is left on screen with no dragon
  alive. A bar the server is still updating is shown again.

**Warps**

- **Cancel Queued Warp on Dragon Spawn** drops a queued warp when the dragon starts to spawn
  (the eighth eye) or spawns. **Cancel Queued Warp on Eye Placed** drops it when an eye is placed while
  it waits, or when 5 or more eyes are in. A warp queued when the dragon was already spawning or up
  is kept. The eyes and the dragon are read from the tab list as well as chat, so a lobby joined with a
  dragon already up is known too.

The names on the dragon leaderboard are clickable (`/pv <name>`), like the golem's.

### Dragon Tracker

Your dragon totals over every session (Stats Tracker page under Dragon). It counts each dragon's
fragments and armor, Aspect of the Dragons, Dragon Claw, Horn and Scale, the Travel Scroll, Power VII,
Pearlescent Dye, the pearls and the two Ender Dragon pets, plus your kills of each dragon and the
Dragon Essence from the leaderboard.

The on-screen element shows your dragon kills and the Epic and Legendary pets, in their rarity colors.
**Show Droprate** adds the share of kills each came from, and **Only in The End** hides it elsewhere.
`/qt dragonstats` lists everything. A dragon counts only if you did damage to it. Kills and drops are counted even
while the tracker is switched off.

### Voidgloom Tools

For the Enderman Slayer boss, all tiers. Its pages are under Slayer. Only your own boss counts, so
other players' bosses and glyphs never set anything off.

**HUD**

- **Health & Time Left:** shows the hits left in place of the health while the shield is up. The time turns red for the last
  minute.
- **Shield Counter:** the hits left, your hits per second and about when the shield breaks. Hits do not count while the
  laser's beams are out, so it shows how long that lasts instead.
- **Glyph Timer:** the time until a Yang Glyph kills you. It starts when the boss picks up the beacon, about 8 seconds
  ahead, with a `~` until the glyph has landed. If a shield goes up before the throw, the glyph comes later and the timer
  says Holding.
- **Laser Timer:** the time until the beams start and until the laser is over.

**Alerts & Chat**

- **1 Minute Warning:** a red alert on screen when your boss has 1 minute left.
- **Glyph Sound:** a bell when the boss picks up a beacon and again when it throws it.
- **Last Laser Banner** and **Last Laser Sound:** tier 4 only. When the boss sits down for its last laser, you have 1.9
  seconds to kill it before the beams start.
- **Kill Time:** says in chat how long your boss took to kill. Hover over the time to see your DPS. A boss you did not see
  from its start gets no time.
- **Personal Best:** says when you beat your fastest kill of a tier. Your best is also shown when you hover over the kill time.

**Visuals**

- **Recolor Boss:** draws your own boss in the **Boss Color**.
- **Nukekubi Head Highlight:** a glow around your boss's heads in the **Head Color**, not through walls.
- **Glyph Highlight:** a box around your glyph in the air and on the ground, also through walls. **Glyph Color** sets its
  color.
- **Laser Countdown on Boss:** the time until the laser is over, floating on your boss. **Countdown Position** puts it at
  the feet, chest or head.
- **Hide Other Bosses:** hides other players' Voidgloom Seraphs, their name tags and their laser beams. If you do no damage
  to your boss for 5 seconds, they show again until you hit it, in case the wrong one was hidden. Time under the
  laser's beams does not count. Beams within 3 blocks of your boss always show, and so do all glyphs and heads.
- **Hide Other Lasers:** hides only the laser beams of other players' bosses, with the same safety. It works on its own,
  whether Hide Other Bosses is on or off.
- **Hide Others When** sets when both work: only while your own boss is up, or always. Always also hides the bosses you help
  others with.

### Slayer Stats Tracker

An on-screen element with your Voidgloom Seraph kills, average kill time and drops, for the tier you killed last. Choose the
lines on its page. **Show Droprate** adds how often a drop came from your kills. `/qt slayerstats` lists every tier.

**Show Slayer Level** adds an element of its own with your level and XP, such as `Lvl 8 562k / 1m`, for the slayer of your
current or last quest. Open Maddox's Slayer menu once to load your XP from the leaderboard there. Every quest after that is added.

**Only During a Slayer Quest** hides both elements until you start a quest. The stats need a Voidgloom Seraph quest, the
level any slayer quest.

Kills and drops are counted even while the tracker is off, and are kept when you restart the game. A boss that dies out of your
sight is not counted. **Reset Slayer Stats** on its page starts over.

### Rare drop alerts

Notifies you on screen and in chat when you get a rare drop from the golem or a dragon. Each has its own
**Rare Drop Alert** switch under Alerts & Chat. Only you see the chat message.

A dragon death sound is added if you get another rare drop within 10 seconds, or if the same boss gives you one on two
kills in a row.

## Warp Cooldown

Hypixel refuses a warp sent within 3 seconds of joining a lobby on SkyBlock ("Couldn't warp you!") and
restarts the wait. The Warp Cooldown holds back such a command (`/warp <place>`, `/hub`, `/is`,
`/island`) until it can go, and tells you in chat.

- A warp to a place on the island you are already on, such as `/warp drag` or `/warp void` in The End,
  always goes. The island is read from the tab list's Area line, so turn on the Area widget.
- **Queue Warp** **[AYOR]** sends the held-back command for you once the cooldown is
  over. If a menu is open when it is due (your inventory, a chest or a SkyBlock menu; not the pause
  menu or chat), the warp is dropped instead.
- **Show Message** tells you when a warp is queued.

The golem and dragon features can also cancel a queued warp; see their settings above.

## Chat

### Chat History

Keeps your last 5,000 chat lines on screen instead of Minecraft's 100, and puts them back when you
rejoin the same server, with their colors and hover text. The messages and commands you typed come
back in the up-arrow history.

- Everything is saved on your computer only, per server, in `qtutils-chat` in the game folder.
- Messages another mod hid are saved too, but never shown again.
- Singleplayer worlds are not saved, and commands that carry a password, such as `/login`, are never
  saved.
- `/qt clearchat` deletes it all.

**Chat Search** is a switch on the same page and needs Chat History on. Press Ctrl+F while chat is open, then type to
show only the messages containing that text. Closing chat brings everything back. Move the search box in the GUI
editor (`/qt gui`).

### Hide Messages

Each has its own switch:

- **Power orbs:** `Your previous ... Power Orb was removed!` and `Your ... Power Orb despawned.`
- **Flares:** when your Warning, Alert or SOS Flare is removed or disappears.
- **Slayer healing:** `Your Slayer Kill gave you ... HP healing for ... seconds!`
- **Slayer quests:** `SLAYER QUEST COMPLETE!`, your Slayer level, `SLAYER QUEST STARTED!` and what to kill. You still see
  when a quest fails or the boss spawns.
- **RNG Meter:** the Stored XP line after a quest.

### Copy Messages

Left-click a message while chat is open to copy all of it, without colors. Hold Ctrl to copy links and other
clickable text, which otherwise still do what they normally do.

## Sounds

They work on SkyBlock only, and start off.

- **Mute Portal Sounds:** the hum near a portal, the whirl while you stand in it and the sound of going through.
- **Mute Enderman Sounds:** ambient, scream, stare and death. You still hear endermen being hit and teleporting.
- **Mute Thunder from Voidstorm:** lightning in The End during a Voidstorm. At other times you still hear it.

If Hypixel uses one of these sounds for something else, that is muted too.

## Items

Prices in an item's tooltip while you are on SkyBlock. The two pages are under Items, then Prices.

**Auction House**

- **Lowest BIN:** the cheapest Buy It Now listing. A stack shows the price of the whole stack, then of one.
  If nobody is selling the item it says `None (Last seen 4.50m, 3h 12m ago)`: the last lowest BIN, for the whole
  stack, and how long ago it was there. It is cut off after two decimals and shown for up to 30 days.
- **Usual Price:** the middle price of recent BIN sales, with how many sold and over how long. A `~` means
  fewer than 10 sold, so it is only a hint.
- **Odd Price Warning:** says when the lowest BIN is under half or over double the usual price. If only one
  listing is that cheap, it also shows the next cheapest.
- **Copy Lowest BIN:** when you click the price in the Create BIN Auction menu, copies the item's lowest BIN, ready
  to paste on the sign. A stack uses the price of the whole stack. Chat shows the price, and warns if it is far
  below usual.
- **Auto Paste Price** **[AYOR]** types that price on the sign for you. It leaves the sign empty if the price is far
  below usual. Closing the sign, with Escape too, sets the price; you still create the auction yourself.
- **Copy Offset** (-1 to -250,000 coins) is how far below the lowest BIN the price is. If that is more than 10% of the price,
  the price is 1 coin below the lowest BIN instead and chat says so.

**Bazaar**

- The insta-buy and insta-sell price of a bazaar item. A stack shows the price of the whole stack, then
  of one. Enchanted books are included.
- In a sack, the price is for everything stored of that item, then for one. With none stored it is for one.

On both pages:

- **Label Color** and **Value Color:** the colors of the labels (such as `Lowest BIN:`) and the prices. Labels
  follow the theme's primary color until you pick one; prices start light gray.

Prices ignore stars, reforges and other upgrades, and pets are told apart by type and rarity but not level, so an
upgraded item or a high-level pet can be worth much more than shown. Items that are not on the bazaar and
were not on the auction house in the last 30 days show nothing.

The prices come from the QTUtils server (`api.qtutils.win`). With [Online Features](#online-features) on you get new ones as soon as they
are out, and the server is told that you use this feature. Otherwise they are asked for once a minute. Nothing about your items is sent. A line in the tooltip says so if the prices are over 10 minutes old.

**Item Cooldowns.** Shows how long an item's ability still needs, on SkyBlock. Works for items with a Cooldown line in
their description. Each way to show it has its own switch:

- **Hotbar Overlay:** the item's hotbar slot fills with color and drains from top to bottom. **Overlay Color** sets the
  color; it follows your theme until you pick one.
- **Hotbar Countdown:** the seconds left, small in the item's top left corner. **Countdown Color** sets its color.
- **Cooldown List:** every active cooldown in an on-screen element, hidden while there is none.

Under 10 seconds the time shows tenths, such as 3.4s. It starts when you click. If you lack the mana it is taken back,
and if Hypixel names another time it is corrected.
Joining another lobby clears it.

## Visuals

**Info Display.** Small on-screen readouts, each with its own switch and movable in the GUI editor:

- **FPS:** your frames per second.
- **Coordinates:** the block you are standing in.
- **Server TPS:** how fast the server is ticking. 20 is full speed.
- **Server Day:** how many in-game days old the server is.

**Dark Mode.** Turns bright blocks dark grey in the areas you choose. Your resource pack's textures are
kept, and items look the same as always. Each area has its own switch and brightness:

- **The End:** end stone, sandstone, birch and more.
- **Crimson Isle:** netherrack, red sand, terracotta and more.
- **The Rift:** snow, clay and iron blocks.
- **The Mist:** white carpet and glass, anywhere in the Dwarven Mines.
- **Glacite:** snow, anywhere in the Dwarven Mines and in Mineshafts.
- **Jerry's Workshop:** snow, diorite and quartz slabs.

Turning Dark Mode on reloads your textures once, like changing a resource pack.

**Hide Other Players' Arrows.** Hides arrows shot by other players everywhere, not only during
the golem and dragon fights.

**Hide Close Particles.** Hides particles within half a block of you in first person.

**Custom Hand.** Changes how your hand and the item in it look in first person. It starts off, with
every value at Minecraft's own, and only changes how things look.

- Position X, Y and Z (in centimetres) and Rotation X, Y and Z (in degrees) move and turn it.
- Hand Scale (0.1 to 2.0) makes the hand and item smaller or bigger.
- An option keeps an empty hand as Minecraft draws it, and another includes the off hand, mirrored.
- Swing Speed (0.1 to 3.0) makes your arm swing faster or slower.
- 1.7 Block Hit shows the old sword blocking pose while you hold right-click with a sword. Nothing
  actually blocks.

**Smooth Steps.** Smooths the first person camera when you walk up something without jumping, instead of jolting up
with it. Jumps, going down and teleports look as always, and so does third person.

- **Autostep Talisman:** full blocks, which the talisman walks you up.
- **Slabs & Stairs:** starts off, and works without the talisman.
- **Smoothing Time** (100 to 400 ms) is how long the camera takes for one step.
- Only the camera moves: you walk, aim and hit exactly as without it. While you hold attack or use, nothing is
  smoothed, so that you see what you aim at.

**Smooth Animated Skins.** Heads with an animated skin, such as helmets and pets, no longer flash a plain player head in
the first round of the animation. They keep the last picture until the next one is there, so that round can look a little
slower. It works in menus, in your hand, on anyone's head and for pets that follow you. The very first picture of a head can still flash once.

**HUD FPS Limit.** Redraws the HUD only as often as you choose (20 up to Unlimited) and shows the last
picture on the frames in between. This saves a lot of processor time on HUDs with many elements. The
crosshair, hotbar, chat and health update at that rate. Menus are not affected.

## API

### Online Features

Connects you with the QTUtils players in your lobby. Everything here is on at first and has its settings on this one page.
What it sends is in the [README](../README.md#what-the-mod-sends).

The **Online Features** switch at the top is for all of it. While it is off nothing is sent, you see nobody and nobody sees
you. Turning it off turns off everything below, and turning on anything below turns it on.

**QTUtils Players**

- **Show Online Players:** a bold **QT** behind the names of players in your lobby who also use QTUtils, in the tab list on
  SkyBlock, your own included. New players in your lobby usually show within 10 seconds. With this off, they still see
  yours.
- **QT Color:** the color of your own QT, which everyone with QTUtils sees. It follows your theme's primary color until
  you pick one. Others can take half a minute to see a change.
- **Player Glow:** a glow around QTUtils players in the color of their QT: around none, everyone, everyone but you or only
  you. You see your own in third person. Blocks hide it, invisible players have none, and it needs Show Online Players on.

SkyHanni's compact tab list shows the QTs too, unless its option to hide emblems is on. In other mods' tab lists the QT gets
the closest of Minecraft's 16 text colors, or is not shown.

**Golem**

- **Share Stage 4 Timer:** if you join a lobby during stage 4, the S4 timer and the Stage 4 Time message use the real start
  from a QTUtils player who saw it, instead of starting at 0. If nobody there saw it, the timer counts from the first of
  you to arrive, with a `~` in front.

It works both ways: you only get timers while you share yours. Yours is shared even with Golem Tools off or its S4 timer
hidden, but you need Golem Tools to see the time. It can take a few seconds after joining. Your average spawn time in the
Golem Tracker still counts only your own wait.

**Zealots**

- **Share Zealot Kills:** Lobby Zealots counts together with the QTUtils players in your lobby, and knows what they saw
  before you joined. It works both ways, and yours are shared even with Lobby Zealots off. The total catches up every 30 seconds to 2 minutes.

**Rare Drops**

- **Share Rare Drops:** tells the QTUtils players in your lobby when you get one of the [rare drops](#rare-drop-alerts), and tells you
  about theirs. It works both ways, and with the Rare Drop Alerts off too. It can take 10 seconds.
- **Show Others' Rare Drops:** shows theirs in your chat.

## Lists

A window of its own for your keybinds, waypoints and players, opened from the About page or with the [commands](#commands).
The switch at the left of a line turns it on or off. The red x deletes it, and needs a second click.

### Keybinds

Run a command with a key or a mouse button, on every island. Keys work while no menu is open.

- **Key:** click it, then press the key, with Ctrl, Shift or Alt if you like. Escape leaves it without a key. An orange key is
  also used by something else.
- **Action:** Send sends the command. Type opens the chat with it written, so you can finish it yourself.
- **When:** On Press runs once, also while you hold the key. On Release waits until you let go.

### Waypoints

A colored block with a beam and a name, on the island you choose at the top. The block and the name show through walls, the
beam does not. **+ Add Here** adds one on the block you are standing on.

### Players

Tells you when a player joins or leaves your lobby, or is already there when you join. A green mark shows who is in your lobby now.
Your note is shown with the chat message. Only you see this list.

## The settings window

`/qt` opens it on the page you had open last, until the game is closed. After a restart it opens on
About, which is at the top of the list. The other pages are grouped by The End (Golem, Dragon and Zealot), Slayer, General, Items, Visuals, API
and Mod Settings, with a search box at the top. Under Mod Settings, the Theme page sets the
primary color, secondary color, background opacity, text size and chroma speed. On-screen elements, the golem
highlight and the waypoint follow the theme's colors until you give them their own.

- The feature list on the left folds. Click a heading (The End) or a subheading (Golem) to hide what is
  under it, and click again to open it. The **+** and **-** buttons beside About open or fold
  everything. It stays as you left it after a restart. Folds are ignored while you search, so a match is never hidden.
- Color settings are a small swatch. Click it to open a picker (saturation and brightness square, hue
  bar, hex field and Reset) that closes when you click away.

If a feature runs into an error, the chat says so and that feature stays off until you restart the game. Its switch and settings are kept.

## The GUI editor

`/qt gui` shows the on-screen elements that are switched on, over a dimmed screen.

- Drag an element to move it. Scroll over it to resize it (down to 20%). Ctrl and right-click puts its
  place and size back.
- Right-click an element to open its settings. Closing them brings you back to the editor.
- **Show All** also shows the elements that are switched off.
- **All Islands** goes through the islands and shows only the elements you would see there.
- Click the small color square beside an element to change its look: primary color (titles and keys
  such as `Kills:`), secondary color (values), text alignment (left, center, right), a background on
  or off, and chroma (a moving rainbow instead of the color), which you turn on for whichever of the
  two colors is selected. The Theme page's Chroma Speed sets how fast it moves.
- On a health bar the primary color is the name and the secondary color is the bar. The health
  written on the bar is white, or black when the bar is too bright for white.
- The boss health bars have a small square at each end of the bar. Drag one to make the bar wider or
  narrower. The name and the rest of the element keep their size, and the bar cannot get too narrow
  for its text. Ctrl and right-click puts the width back with the place and size.
- **Reset All** puts every place, size and look back. It says **Reset Shown** while some elements are hidden,
  and leaves those alone.
- **Cancel** undoes every change to places, sizes and looks since you opened the editor, and keeps it open. **Esc** saves
  and closes.
- **Hide Tips** removes the box of instructions at the top until you press **Show Tips**. The box fades
  while the mouse is over it.

## Commands

| Command | What it does |
| --- | --- |
| `/qt` or `/qtutils` | Open the settings |
| `/qt gui` | Open the GUI editor |
| `/qt help` | List every command |
| `/qt keybinds` or `/qt binds` | Open your keybinds |
| `/qt waypoint` or `/qt wp` | Open your waypoints |
| `/qt wp add [x y z] [name] [name=on\|off] [beam=on\|off]` | Add a waypoint without opening the list. Everything is optional: `/qt wp add Gate` adds one named Gate on the block under you |
| `/qt players` | Open your players |
| `/qt players add <name>` | Add a player and open the list |
| `/qt resetprompts` | Show the tips you chose not to see again |
| `/qt debug` | Turn debug mode on or off (extra commands and HUD lines) |
| `/qt clearchat` | Delete the saved chat history of every server |
| `/qt golemstats set <figure> <value>` | Set a Golem Tracker figure by hand, such as `kills`, `average_time` (seconds) or `crystal_fragment` |
| `/qt slayerstats` | List your Voidgloom Seraph kills and drops of every tier |
| `/qt dragonstats` | List your dragon kills of each dragon and every drop tracked |

### Debug commands

These only exist after `/qt debug` turns debug mode on, and are left out of `/qt help` until then.

| Command | What it does |
| --- | --- |
| `/qt raredroptest <item>` | Show the rare drop notice for `tier_boost_core`, `protection_vii`, `power_vii`, `pearlescent_dye`, `epic_ender_dragon_pet` or `legendary_ender_dragon_pet`, without a kill. `sharing` sends a test drop to QTUtils players in your lobby, who only see it in debug mode |
