package com.qtutils.client.features.end.dragon;

import com.qtutils.client.features.end.boss.BossLeaderboardReader;
import com.qtutils.client.features.end.boss.RareStreak;

/**
 * Checks the dragon logic with lines copied from real fights: eyes, spawns, the leaderboard,
 * loot quality and the dropped pet labels.
 */
public final class DragonTest {

    private static final String BAR = "\u25AC".repeat(64);
    private static int checks;
    private static int failures;

    private DragonTest() {
    }

    public static void main(String[] args) {
        rareStreak();
        tracker();
        leaderboard();
        quality();
        drops();
        pets();
        dropLabels();
        tally();
        warpGuard();
        tabList();
        bossBar();
        colors();
        System.out.println(checks + " checks, " + failures + " failed");
        if (failures > 0) System.exit(1);
    }

    private static void tracker() {
        DragonTracker tracker = new DragonTracker();
        check(tracker.onChat("\u262C Sanchez212 placed a Summoning Eye! (1/8)") == DragonTracker.Event.EYE
                && tracker.placed() == 1 && tracker.yours() == 0, "someone else's eye");
        check(tracker.onChat("\u00A75\u262C \u00A7dYou placed a Summoning Eye! \u00A77(\u00A7a5\u00A77/\u00A7a8\u00A77)") == DragonTracker.Event.EYE
                && tracker.placed() == 5 && tracker.yours() == 1, "your eye, with colors");
        tracker.onChat("\u262C You placed a Summoning Eye! (6/8)");
        check(tracker.onChat("\u262C BzzN_ placed a powerful Summoning Eye! (7/8)") == DragonTracker.Event.EYE
                && tracker.yours() == 2, "a recombobulated eye");
        check(tracker.onChat("\u262C _tomtom24_ placed a Summoning Eye! Brace yourselves! (8/8)") == DragonTracker.Event.ALL_EYES,
                "the eighth eye starts the countdown");
        check(tracker.onChat("\u262C The \u00A7c\u00A7lSuperior Dragon has spawned!") == DragonTracker.Event.SPAWNED
                && tracker.type() == DragonType.SUPERIOR, "the spawn names the dragon");
        check(tracker.onChat("[222] \u262C Storm_Tobias: The Old Dragon has spawned!") == DragonTracker.Event.NONE
                && tracker.onChat("\u262C vxdj destroyed an Ender Crystal!") == DragonTracker.Event.NONE
                && tracker.onChat(null) == DragonTracker.Event.NONE, "other lines mean nothing");
        tracker.onDeath();
        check(tracker.placed() == 0 && tracker.yours() == 0 && tracker.type() == null, "a death starts over");
        //The leaderboard of the last dragon was missed, so nothing said it died
        tracker.onChat("\u262C You placed a Summoning Eye! (8/8)");
        tracker.onChat("\u262C The Old Dragon has spawned!");
        tracker.onChat("\u262C You placed a Summoning Eye! (1/8)");
        check(tracker.placed() == 1 && tracker.yours() == 1 && tracker.type() == null, "an eye after a spawn is for the next dragon");
        tracker.reset();
        tracker.onChat("\u262C You placed a Summoning Eye! Brace yourselves! (8/8)");
        tracker.onChat("\u262C BzzN_ placed a Summoning Eye! (2/8)");
        check(tracker.placed() == 2 && tracker.yours() == 0, "and after a full altar, with the spawn missed too");
        tracker.reset();
        tracker.onChat("\u262C You placed a Summoning Eye! (4/8)");
        tracker.onChat("\u262C You placed a Summoning Eye! (5/8)");
        check(tracker.onChat("You recovered a Summoning Eye!") == DragonTracker.Event.NONE
                && tracker.placed() == 4 && tracker.yours() == 1, "an eye taken back is not yours in the altar");
        tracker.onChat("\u262C You placed a Summoning Eye! (5/8)");
        check(tracker.placed() == 5 && tracker.yours() == 2, "and counts once when placed again");
        tracker.onChat("Bob: You recovered a Summoning Eye!");
        check(tracker.yours() == 2, "a player saying so means nothing");
        tracker.reset();
        tracker.onChat("You recovered a Summoning Eye!");
        check(tracker.placed() == 0 && tracker.yours() == 0, "never below zero");
        check(DragonTracker.SPAWN_TICKS == 200, "the spawn comes 10 s after the eighth eye");
    }

    private static void leaderboard() {
        String[] log = {
            BAR,
            "                           OLD DRAGON DOWN!",
            "",
            "                   [MVP+] Lwbler dealt the final blow.",
            "",
            "             1st Damager - [MVP+] JeffQT - 6,601,148",
            "             2nd Damager - [MVP+] Lwbler - 6,037,771",
            "            3rd Damager - [VIP+] whylol6d - 4,351,654",
            "",
            "                 Your Damage: 6,601,148 (Position #1)",
            "                           Runecrafting: +374 XP",
            "                            +5 Dragon Essence",
            "",
            BAR};
        BossLeaderboardReader reader = BossLeaderboardReader.forDragons();
        BossLeaderboardReader.Result result = null;
        for (String line : log) {
            BossLeaderboardReader.Result got = reader.accept(line);
            if (got != null) result = got;
        }
        check(result != null && result.position() == 1 && result.damage() == 6_601_148L && result.firstDamage() == 6_601_148L
                && result.boss().equals("OLD") && result.top().size() == 3, "a dragon's leaderboard is read");
        check(result != null && DragonType.fromName(result.boss()) == DragonType.OLD, "and names the dragon");
        check(result != null && result.essence() == 5, "and the Dragon Essence it gave");

        BossLeaderboardReader golem = new BossLeaderboardReader();
        boolean any = false;
        for (String line : log) any |= golem.accept(line) != null;
        check(!any, "the golem's reader ignores a dragon");
        BossLeaderboardReader dragons = BossLeaderboardReader.forDragons();
        dragons.accept("END STONE PROTECTOR DOWN!");
        check(dragons.accept(BAR) == null, "and the dragon's reader ignores the golem");
        BossLeaderboardReader colored = BossLeaderboardReader.forDragons();
        colored.accept("\u00A76\u00A7l                       SUPERIOR DRAGON DOWN!");
        colored.accept("Your Damage: 8,409,799 (Position #1)");
        BossLeaderboardReader.Result superior = colored.accept(BAR);
        check(superior != null && superior.boss().equals("SUPERIOR"), "with color codes");
    }

    private static void quality() {
        //GanKura showed 400 at first place with no eyes and 700 after three eyes
        check(DragonLoot.quality(1, 6_601_148, 6_601_148, 0) == 400, "first place, no eyes: 400");
        check(DragonLoot.quality(1, 12_760_021, 12_760_021, 3) == 700, "first place, three eyes: 700");
        check(Math.abs(DragonLoot.quality(2, 6_037_771, 6_601_148, 0) - (250 + 100.0 * 6_037_771 / 6_601_148)) < 1e-9, "second place");
        check(DragonLoot.baseQuality(3, 1) == 200 && DragonLoot.baseQuality(4, 1) == 125 && DragonLoot.baseQuality(5, 1) == 110
                && DragonLoot.baseQuality(8, 1) == 100 && DragonLoot.baseQuality(10, 1) == 90 && DragonLoot.baseQuality(12, 1) == 80
                && DragonLoot.baseQuality(20, 1) == 70 && DragonLoot.baseQuality(20, 0) == 10 && DragonLoot.baseQuality(0, 0) == 0,
                "the placement table");
        check(DragonLoot.eyeQuality(8) == 800 && DragonLoot.eyeQuality(12) == 800 && DragonLoot.eyeQuality(-1) == 0, "eyes count up to 8");
        check(DragonLoot.damageQuality(5, 0) == 0 && DragonLoot.damageQuality(20, 10) == 100, "damage quality stays within 0 and 100");
    }

    private static void drops() {
        String superior = names(DragonType.SUPERIOR);
        check(superior.contains("Dragon Horn") && superior.contains("Power VII Book") && !superior.contains("Aspect of the Dragons")
                && superior.contains("Superior Dragon Chestplate"), "the Superior Dragon's drops");
        String young = names(DragonType.YOUNG);
        check(young.contains("Dragon Scale") && !young.contains("Dragon Horn") && young.contains("Aspect of the Dragons"),
                "the Young Dragon's drops");
        check(names(DragonType.UNSTABLE).contains("Travel Scroll") && !names(DragonType.OLD).contains("Travel Scroll"),
                "the Unstable Dragon's scroll");
        double last = Double.MAX_VALUE;
        boolean ordered = true;
        for (DragonLoot.Drop drop : DragonLoot.DROPS) {
            ordered &= drop.required() <= last;
            last = drop.required();
        }
        check(ordered, "highest quality first");
        DragonLoot.Drop legendary = DragonLoot.DROPS.get(0);
        check(Math.abs(legendary.chanceWith(3) - 0.075) < 1e-12 && legendary.chanceWith(0) == 0
                && DragonLoot.formatChance(legendary.chanceWith(3)).equals("0.075%")
                && DragonLoot.formatChance(30).equals("30%"), "the pet's chance grows with your eyes");
    }

    private static void pets() {
        check(DragonLoot.petIn("\u00A77[Lvl 1] \u00A76Ender Dragon") == DragonLoot.Pet.LEGENDARY, "a Legendary pet");
        check(DragonLoot.petIn("\u00A77[Lvl 1] \u00A75Ender Dragon") == DragonLoot.Pet.EPIC, "an Epic pet");
        check(DragonLoot.petIn("\u00A77[Lvl 100] \u00A76Ender Dragon") == null
                && DragonLoot.petIn("\u00A77[Lvl 1] \u00A76Golem") == null
                && DragonLoot.petIn("Ender Dragon") == null && DragonLoot.petIn(null) == null, "anything else is not");
    }

    private static void dropLabels() {
        DragonDrops.Drop fragments = DragonDrops.parse("\u00A75Old Dragon Fragment \u00A78x12");
        check(fragments != null && fragments.item().key().equals("old_fragment") && fragments.count() == 12, "fragments with a count");
        DragonDrops.Drop chest = DragonDrops.parse("\u00A76Superior Dragon Chestplate");
        check(chest != null && chest.item().key().equals("superior_chestplate") && chest.count() == 1
                && chest.item().type() == DragonType.SUPERIOR, "an armor piece");
        check(DragonDrops.parse("\u00A79Ender Pearl \u00A78x5").item().key().equals("ender_pearl")
                && DragonDrops.parse("3x Enchanted Ender Pearl").count() == 3, "pearls");
        check(DragonDrops.parse("\u00A76Aspect of the Dragons").item().key().equals("aspect_of_the_dragons")
                && DragonDrops.parse("Dragon Claw").item().group() == DragonDrops.Group.RARE
                && DragonDrops.parse("Travel Scroll to Dragon's Nest").item().key().equals("travel_scroll")
                && DragonDrops.parse("Enchanted Book").item().key().equals("power_vii"), "the rare drops");
        check(DragonDrops.parse("\u00A77[Lvl 1] \u00A76Ender Dragon").item() == DragonDrops.LEGENDARY_PET
                && DragonDrops.parse("\u00A77[Lvl 1] \u00A75Ender Dragon").item() == DragonDrops.EPIC_PET, "the pets");
        check(DragonDrops.parse("\u00A7c[Lv333] Old Dragon \u00A7a12M\u00A7f/\u00A7a15M\u2764") == null
                && DragonDrops.parse("[Lvl 100] Ender Dragon") == null && DragonDrops.parse("Zealot") == null
                && DragonDrops.parse(null) == null, "anything else is not loot");
        int armor = 0;
        for (DragonDrops.Item item : DragonDrops.items()) if (item.group() == DragonDrops.Group.ARMOR) armor++;
        check(armor == 35, "a fragment and four armor pieces for each of the seven dragons");
    }

    private static void tally() {
        DragonTally tally = new DragonTally();
        tally.recordKill(DragonType.OLD, 5);
        tally.add(DragonDrops.byKey("old_fragment"), 12);
        tally.recordKill(DragonType.SUPERIOR, 10);
        tally.add(DragonDrops.byKey("old_fragment"), 8);
        tally.add(DragonDrops.EPIC_PET, 1);
        check(tally.kills() == 2 && tally.kills(DragonType.OLD) == 1 && tally.kills(DragonType.SUPERIOR) == 1
                && tally.essence() == 15, "kills of each dragon and essence");
        check(tally.count(DragonDrops.byKey("old_fragment")) == 20 && tally.dropRate(DragonDrops.EPIC_PET) == 50.0,
                "counts and drop rate");
        java.util.Properties saved = new java.util.Properties();
        tally.save(saved);
        saved.setProperty("loot_not_an_item", "9");
        saved.setProperty("kills_dragon", "4");
        DragonTally loaded = new DragonTally();
        loaded.load(saved);
        check(loaded.kills() == 2 && loaded.kills(DragonType.SUPERIOR) == 1 && loaded.essence() == 15
                && loaded.count(DragonDrops.byKey("old_fragment")) == 20 && loaded.dropRate(DragonDrops.EPIC_PET) == 50.0,
                "saved and read back, unknown keys ignored");
        loaded.reset();
        check(loaded.kills() == 0 && loaded.count(DragonDrops.EPIC_PET) == 0 && loaded.dropRate(DragonDrops.EPIC_PET) == 0,
                "reset");
    }

    private static void tabList() {
        java.util.List<String> filling = java.util.List.of("Area: The End", "Server: mini112C", "Gems: 0", "Eyes placed: 4/8", "Protector: Dormant");
        DragonTab.Reading eyes = DragonTab.read(filling);
        check(eyes.eyes() == 4 && !eyes.spawning() && eyes.type() == null, "the eyes line is read");
        check(DragonTab.read(java.util.List.of("  Eyes placed: 0/8 ")).eyes() == 0, "no eyes is 0, not unknown");
        DragonTab.Reading spawning = DragonTab.read(java.util.List.of("Fairy Souls: 12/12", "Dragon spawned!", "Protector: Dormant"));
        check(spawning.spawning() && spawning.eyes() == -1 && spawning.type() == null, "the spawn line is read");
        check(DragonTab.read(java.util.List.of("Dragon spawned")).spawning(), "with or without the mark");
        DragonTab.Reading up = DragonTab.read(java.util.List.of("Dragon: (Young)", "JeffQT: 2.7M"));
        check(up.type() == DragonType.YOUNG && !up.spawning() && up.eyes() == -1, "the dragon's type is read");
        check(DragonTab.read(java.util.List.of("Dragon: (Superior)")).type() == DragonType.SUPERIOR, "any type");
        check(DragonTab.read(java.util.List.of("Dragon: (Banana)")).isEmpty(), "an unknown type is nothing");
        check(DragonTab.read(java.util.List.of("Dragon 15: MAX", "Dragon_Emperor_: 148.2k", "Players (23)")).isEmpty(), "other lines with Dragon in them are nothing");
        check(DragonTab.read(java.util.List.of()).isEmpty() && DragonTab.NONE.isEmpty(), "an empty list is nothing");
        check(DragonTab.read(java.util.Arrays.asList(null, "", "Eyes placed: 9/8")).eyes() == 9, "an odd line cannot crash it");
    }

    private static void warpGuard() {
        DragonWarpGuard.State quiet = new DragonWarpGuard.State(false, 0);
        DragonWarpGuard.State up = new DragonWarpGuard.State(true, 8);
        DragonWarpGuard.State threeEyes = new DragonWarpGuard.State(false, 3);
        DragonWarpGuard.State fourEyes = new DragonWarpGuard.State(false, 4);
        DragonWarpGuard.State fiveEyes = new DragonWarpGuard.State(false, 5);
        DragonWarpGuard.State sixEyes = new DragonWarpGuard.State(false, 6);
        DragonWarpGuard.State spawning = new DragonWarpGuard.State(true, 8);
        check(DragonWarpGuard.spawnCancels(quiet, up), "a dragon that spawned while the warp waited drops it");
        check(DragonWarpGuard.spawnCancels(sixEyes, spawning), "the eighth eye starts a spawn that drops it");
        check(!DragonWarpGuard.spawnCancels(up, up), "a warp queued while the dragon was up stays");
        check(!DragonWarpGuard.spawnCancels(spawning, up), "a warp queued while it was spawning stays when it is up");
        check(!DragonWarpGuard.spawnCancels(quiet, quiet), "no dragon, no cancel");
        check(!DragonWarpGuard.spawnCancels(up, quiet), "the dragon dying does not cancel");
        check(DragonWarpGuard.eyeCancels(quiet, threeEyes), "an eye placed while the warp waited drops it");
        check(DragonWarpGuard.eyeCancels(threeEyes, fourEyes), "one more eye drops it");
        check(!DragonWarpGuard.eyeCancels(threeEyes, threeEyes), "eyes already there when it was queued stay");
        check(!DragonWarpGuard.eyeCancels(fourEyes, fourEyes), "four eyes and waiting is left alone");
        check(DragonWarpGuard.eyeCancels(fiveEyes, fiveEyes), "five eyes drop a warp even if they were there");
        check(DragonWarpGuard.eyeCancels(sixEyes, sixEyes), "and so do six");
        check(!DragonWarpGuard.eyeCancels(up, up), "a warp queued with the dragon up stays whatever the eyes");
        check(DragonWarpGuard.eyePlaced(fourEyes, fiveEyes) && !DragonWarpGuard.eyePlaced(sixEyes, sixEyes), "an eye placed is told from eyes already in");
        check(!DragonWarpGuard.eyeCancels(fourEyes, quiet), "eyes going back to 0 after a death do not cancel");
        check(DragonDrops.parse("\u00A76Pearlescent Dye") != null
                && DragonDrops.parse("\u00A76Pearlescent Dye").item() == DragonDrops.PEARLESCENT_DYE,
                "a Pearlescent Dye label is read as the dye");
        BossLeaderboardReader reader = BossLeaderboardReader.forDragons();
        check(!reader.isReading(), "a new reader is not reading");
        reader.accept("                       OLD DRAGON DOWN!");
        check(reader.isReading(), "the header opens the leaderboard");
        reader.accept("             1st Damager - [MVP+] Name - 1,000");
        check(reader.isReading(), "a damager line keeps it open");
        reader.accept("\u25AC\u25AC\u25AC\u25AC\u25AC\u25AC\u25AC\u25AC\u25AC\u25AC");
        check(!reader.isReading(), "the closing bar ends it");
    }

    private static String names(DragonType type) {
        StringBuilder names = new StringBuilder();
        for (DragonLoot.Drop drop : DragonLoot.dropsFor(type)) names.append(drop.nameFor(type)).append('|');
        return names.toString();
    }

    private static void bossBar() {
        check(DragonBossBar.isDragonBar("Superior Dragon") && DragonBossBar.isDragonBar("ENDER DRAGON"), "dragon bars are found by name");
        check(!DragonBossBar.isDragonBar("Wither") && !DragonBossBar.isDragonBar("") && !DragonBossBar.isDragonBar(null), "other bars are not");

        //A bar with no dragon is removed once it is old enough and nothing has been alive long enough
        DragonBossBar stuck = DragonBossBar.watch();
        int removedAt = 0;
        for (int tick = 1; tick <= 200 && removedAt == 0; tick++) {
            if (stuck.tick(true, false)) removedAt = tick;
        }
        check(removedAt == Math.max(DragonBossBar.MIN_AGE_TICKS, DragonBossBar.ABSENT_TICKS), "a stuck bar goes after " + removedAt + " ticks");

        //A living dragon keeps the bar for as long as it lives
        DragonBossBar fight = DragonBossBar.watch();
        boolean ever = false;
        for (int tick = 0; tick < 500; tick++) ever |= fight.tick(true, true);
        check(!ever, "a bar is never removed while a dragon is alive");
        //The dragon dies and, as fast kills do, the server never removes the bar
        int gone = 0;
        for (int tick = 1; tick <= 100 && gone == 0; tick++) {
            if (fight.tick(true, false)) gone = tick;
        }
        check(gone == DragonBossBar.ABSENT_TICKS, "after a fight the bar goes once no dragon has been alive for a second");

        //A dragon that is only loading in is not mistaken for none
        DragonBossBar loading = DragonBossBar.watch();
        boolean early = false;
        for (int tick = 0; tick < DragonBossBar.ABSENT_TICKS - 1; tick++) early |= loading.tick(true, false);
        check(!early, "a short absence is not enough");
        loading.tick(true, true);
        boolean after = false;
        for (int tick = 0; tick < DragonBossBar.ABSENT_TICKS - 1; tick++) after |= loading.tick(true, false);
        check(!after, "a dragon showing up starts the wait again");

        //A bar that goes away starts over, so the next one gets its time
        DragonBossBar again = DragonBossBar.watch();
        for (int tick = 0; tick < 30; tick++) again.tick(true, false);
        check(!again.tick(false, false), "no bar, nothing to remove");
        boolean quick = false;
        for (int tick = 0; tick < DragonBossBar.MIN_AGE_TICKS - 1; tick++) quick |= again.tick(true, false);
        check(!quick, "a new bar is not removed before it has had its time");
        DragonBossBar cleared = DragonBossBar.watch();
        for (int tick = 0; tick < 30; tick++) cleared.tick(true, false);
        cleared.reset();
        boolean fresh = false;
        for (int tick = 0; tick < DragonBossBar.MIN_AGE_TICKS - 1; tick++) fresh |= cleared.tick(true, false);
        check(!fresh, "reset forgets what was seen");
    }

    private static void colors() {
        check(DragonType.SUPERIOR.rgb() == 0xFFAA00, "Superior is Legendary orange");
        check(DragonType.STRONG.rgb() == 0xFF5555 && DragonType.UNSTABLE.rgb() == 0xAA00AA, "Strong is red and Unstable purple");
        check(DragonType.OLD.rgb() == 0xDCC9A0 && DragonType.PROTECTOR.rgb() == 0xAAAAAA, "Old is beige and Protector gray");
        check(DragonType.WISE.rgb() == 0x55FFFF && DragonType.YOUNG.rgb() == 0xFFFFFF, "Wise is aqua and Young white");
        java.util.Set<Integer> seen = new java.util.HashSet<>();
        for (DragonType type : DragonType.values()) seen.add(type.rgb());
        check(seen.size() == DragonType.values().length, "every dragon has its own color");
    }

    private static void rareStreak() {
        RareStreak streak = new RareStreak();
        streak.onKill();
        check(!streak.onRareDrop() && !streak.onRareDrop(), "two rare drops of one kill are no streak");
        streak.onKill();
        check(streak.onRareDrop() && streak.onRareDrop(), "the next kill's are");
        streak.onKill();
        streak.onKill();
        check(!streak.onRareDrop(), "a kill without one ends it");
    }

    private static void check(boolean condition, String what) {
        checks++;
        if (!condition) {
            failures++;
            System.out.println("FAIL: " + what);
        }
    }
}
