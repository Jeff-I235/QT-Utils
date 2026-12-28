package com.qtutils.client.features.end.golem;

import com.qtutils.client.featuremanager.core.Guard;
import com.qtutils.client.features.end.boss.BossEvents;
import com.qtutils.client.features.end.boss.BossEvents.Boss;
import com.qtutils.client.features.end.boss.LabelRules;
import com.qtutils.client.features.end.boss.LootWindow;
import com.qtutils.client.features.end.boss.LootWindow.Verdict;
import com.qtutils.client.features.warp.WarpGate;
import com.qtutils.client.features.warp.WarpIslands;
import com.qtutils.client.features.warp.WarpRule;
import com.qtutils.client.features.warp.WarpRules;

import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

/**
 * Checks for the golem stats, the loot reading and the warp gate. Run with harness/tracker-test.sh.
 */
public final class TrackerTest {

    private static int checks;
    private static int failures;

    public static void main(String[] args) {
        stats();
        parser();
        tally();
        lootWindow();
        bossEvents();
        fields();
        warp();
        golemWarpGuard();
        warpRules();
        check(!GolemLootItem.ENCHANTED_END_STONE.showsDropRate() && !GolemLootItem.CRYSTAL_FRAGMENT.showsDropRate()
                && !GolemLootItem.PROTECTOR_SHARD.showsDropRate() && GolemLootItem.TIER_BOOST_CORE.showsDropRate()
                && GolemLootItem.LEGENDARY_GOLEM_PET.showsDropRate(), "only rare drops show a drop rate");
        System.out.println(checks + " checks, " + failures + " failed");
        if (failures > 0) System.exit(1);
    }

    private static void stats() {
        GolemStats stats = new GolemStats();
        check(stats.kills() == 0 && stats.averageDps() == 0 && stats.averageMillis() == 0, "starts empty");
        stats.record(1_000_000, 10_000, true);
        check(stats.kills() == 1, "a kill is counted");
        check(Math.abs(stats.averageDps() - 100_000) < 0.001 && stats.averageMillis() == 10_000, "one fight gives its own figures");
        stats.record(3_000_000, 20_000, true);
        check(Math.abs(stats.averageDps() - 125_000) < 0.001, "the average is over each fight's DPS");
        check(stats.averageMillis() == 15_000, "the average time");
        check(Math.abs(stats.highestDps() - 150_000) < 0.001 && stats.highestDamage() == 3_000_000, "the records");
        stats.record(0, 0, false);
        check(stats.kills() == 2, "a golem not hit is not a kill");
        check(Math.abs(stats.averageDps() - 125_000) < 0.001 && stats.averageMillis() == 15_000, "a golem not hit stays out of the averages");
        stats.record(0, 30_000, true);
        check(stats.kills() == 2 && stats.averageMillis() == 15_000, "no damage means no time either, even if timed");
        stats.record(500_000, 0, false);
        check(stats.kills() == 3 && stats.highestDamage() == 3_000_000, "an untimed fight counts damage only");
        check(Math.abs(stats.averageDps() - 125_000) < 0.001, "an untimed fight is not in the DPS average");
        Properties saved = new Properties();
        stats.save(saved);
        GolemStats loaded = new GolemStats();
        loaded.load(saved);
        check(loaded.kills() == 3 && loaded.highestDamage() == 3_000_000
                && Math.abs(loaded.averageDps() - 125_000) < 0.001 && loaded.averageMillis() == 15_000, "totals survive a save");
        Properties bad = new Properties();
        bad.setProperty("kills", "many");
        bad.setProperty("dps_sum", "NaN");
        bad.setProperty("highest_damage", "-5");
        loaded.load(bad);
        check(loaded.kills() == 0 && loaded.averageDps() == 0 && loaded.highestDamage() == 0, "damaged values are zero");
        stats.reset();
        check(stats.kills() == 0 && stats.highestDps() == 0, "reset");
    }

    private static void parser() {
        check(drop("\u00A7aEnchanted End Stone \u00A78x7", GolemLootItem.ENCHANTED_END_STONE, 7), "a colored label with a count");
        check(drop("Enchanted End Stone", GolemLootItem.ENCHANTED_END_STONE, 1), "a label with no count is one");
        check(drop("\u00A75Crystal Fragment \u00A78x2", GolemLootItem.CRYSTAL_FRAGMENT, 2), "crystal fragments");
        check(drop("Crystal Fragment (2)", GolemLootItem.CRYSTAL_FRAGMENT, 2), "a count in brackets");
        check(drop("2x Crystal Fragment", GolemLootItem.CRYSTAL_FRAGMENT, 2), "a count in front");
        check(drop("\u00A76Tier Boost Core", GolemLootItem.TIER_BOOST_CORE, 1), "tier boost core");
        check(drop("Protection VII", GolemLootItem.PROTECTION_VII, 1), "the book is not mistaken for a count");
        check(drop("Enchanted Book", GolemLootItem.PROTECTION_VII, 1), "the book by its item name");
        check(drop("Pearlescent Dye", GolemLootItem.PEARLESCENT_DYE, 1), "the dye");
        check(drop("\u00A79End Stone Rose", GolemLootItem.END_STONE_ROSE, 1), "the rose");
        check(drop("\u00A77[Lvl 1] \u00A75Golem", GolemLootItem.EPIC_GOLEM_PET, 1), "an epic pet by its color");
        check(drop("\u00A77[Lvl 1] \u00A76Golem", GolemLootItem.LEGENDARY_GOLEM_PET, 1), "a legendary pet by its color");
        check(GolemLootParser.parse("[Lvl 1] Golem") == null, "a pet with no color is not guessed");
        check(GolemLootParser.parse("End Stone Protector") == null, "the golem's own name is not loot");
        check(GolemLootParser.parse("[Lv310] End Stone Protector 5M/5M") == null, "the golem's name tag is not loot");
        check(GolemLootParser.parse("Enchanted Ender Pearl") == null && GolemLootParser.parse("Unstable Dragon Fragment") == null,
                "other drops are ignored");
        check(GolemLootParser.parse("Enchanted End Stone Block") == null, "a longer name is another item");
        check(GolemLootParser.parse("") == null && GolemLootParser.parse(null) == null, "empty text");
        check(GolemLootParser.shardsIn("\u00A75\u00A7lSHARD!\u00A77 Your contribution earned you the \u00A76End Stone Protector \u00A77Shard!") == 1,
                "the shard message, as the chat shows it");
        check(GolemLootParser.shardsIn("SHARD! Your contribution earned you the 2x End Stone Protector Shards!") == 2, "a count in the shard message");
        check(GolemLootParser.shardsIn("Sold 1x End Stone Protector Shard for 165,899 coins!") == 0, "a bazaar line is not a drop");
        check(GolemLootParser.shardsIn(null) == 0, "null line");
        check(LabelRules.legacyCode(0xAA00AA) == '5' && LabelRules.legacyCode(0xFFFFAA00) == '6'
                && LabelRules.legacyCode(0x123456) == 0, "chat colors to legacy codes");

        check(LabelRules.isNew(0, 0) && LabelRules.isNew(30, 0) && LabelRules.isNew(100, 60),
                "a label that appeared around or after the kill is read");
        check(!LabelRules.isNew(41, 0) && !LabelRules.isNew(1100, 20),
                "a label lying there before the kill, such as dragon loot, is left out");
    }

    private static void tally() {
        GolemLootTally tally = new GolemLootTally();
        tally.add(GolemLootItem.CRYSTAL_FRAGMENT, 2);
        tally.add(GolemLootItem.CRYSTAL_FRAGMENT, 1);
        tally.add(GolemLootItem.TIER_BOOST_CORE, 0);
        tally.add(null, 3);
        check(tally.count(GolemLootItem.CRYSTAL_FRAGMENT) == 3 && tally.drops(GolemLootItem.CRYSTAL_FRAGMENT) == 2, "counts and kills add up");
        check(tally.count(GolemLootItem.TIER_BOOST_CORE) == 0, "a zero count is nothing");
        check(Math.abs(tally.dropRate(GolemLootItem.CRYSTAL_FRAGMENT, 4) - 50.0) < 0.001, "drop rate is kills with the drop over all kills");
        check(tally.dropRate(GolemLootItem.CRYSTAL_FRAGMENT, 0) == 0, "no kills, no rate");
        check(tally.dropRate(GolemLootItem.CRYSTAL_FRAGMENT, 1) == 100.0, "the rate never passes 100%");
        Properties saved = new Properties();
        tally.save(saved);
        GolemLootTally loaded = new GolemLootTally();
        loaded.load(saved);
        check(loaded.count(GolemLootItem.CRYSTAL_FRAGMENT) == 3 && loaded.drops(GolemLootItem.CRYSTAL_FRAGMENT) == 2, "counts survive a save");
        Properties old = new Properties();
        old.setProperty("loot_tier_boost_core", "2");
        old.setProperty("loot_crystal_fragment", "5");
        loaded.load(old);
        check(loaded.drops(GolemLootItem.TIER_BOOST_CORE) == 2 && loaded.drops(GolemLootItem.CRYSTAL_FRAGMENT) == 0,
                "an older file gives one-per-kill items their kills");
        old.setProperty("loot_tier_boost_core", "lots");
        loaded.load(old);
        check(loaded.count(GolemLootItem.TIER_BOOST_CORE) == 0, "a damaged count is zero");
        loaded.set(GolemLootItem.TIER_BOOST_CORE, 3);
        check(loaded.count(GolemLootItem.TIER_BOOST_CORE) == 3 && loaded.drops(GolemLootItem.TIER_BOOST_CORE) == 3,
                "setting a one-per-kill item sets its kills too");
        loaded.set(GolemLootItem.ENCHANTED_END_STONE, 40);
        check(loaded.drops(GolemLootItem.ENCHANTED_END_STONE) == 0, "setting a stacking item leaves its kills");
        loaded.setDrops(GolemLootItem.ENCHANTED_END_STONE, 6);
        check(loaded.drops(GolemLootItem.ENCHANTED_END_STONE) == 6, "its kills are set on their own");
        loaded.reset();
        check(loaded.count(GolemLootItem.CRYSTAL_FRAGMENT) == 0 && loaded.drops(GolemLootItem.TIER_BOOST_CORE) == 0, "reset");
        check(GolemLootItem.fromKey("crystal_fragment") == GolemLootItem.CRYSTAL_FRAGMENT && GolemLootItem.fromKey("x") == null, "keys");
        check(GolemLootItem.TIER_BOOST_CORE.rarity().rgb() == 0xFFAA00 && GolemLootItem.ENCHANTED_END_STONE.rarity().rgb() == 0x55FF55,
                "in-game colors");
    }

    private static void lootWindow() {
        LootWindow<GolemLootParser.Drop> golem =
                new LootWindow<>(3, GolemLootParser::parse, GolemLootParser.Drop::item);
        check(!golem.isOpen(), "a window starts closed");
        golem.open();
        check(golem.advance() == 1 && golem.advance() == 2 && golem.isOpen() && golem.advance() == 3 && !golem.isOpen(),
                "it closes by itself after its ticks");
        golem.open();
        check(golem.isOpen() && golem.advance() == 1, "opening it again starts over");
        check(golem.read(1, "\u00A75Crystal Fragment").verdict() == Verdict.COUNTED, "the first label of a kind counts");
        check(golem.read(1, "\u00A75Crystal Fragment").verdict() == Verdict.CLAIMED, "the same label does not count again");
        check(golem.read(2, "\u00A75Crystal Fragment").verdict() == Verdict.REPEAT, "nor a second label of the same kind");
        check(golem.read(3, "Crystal Fragment x1").verdict() == Verdict.REPEAT, "nor one written another way");
        LootWindow.Reading<GolemLootParser.Drop> stone = golem.read(4, "\u00A7aEnchanted End Stone \u00A78x4");
        check(stone.verdict() == Verdict.COUNTED && stone.drop().count() == 4, "another kind still counts");
        check(golem.read(5, "Zealot").verdict() == Verdict.UNKNOWN, "other labels are skipped");
        golem.open();
        check(golem.read(6, "\u00A75Crystal Fragment").verdict() == Verdict.COUNTED, "the next kill counts again");

        golem.open();
        check(golem.read(6, "\u00A75Crystal Fragment").verdict() == Verdict.CLAIMED,
                "a label still lying there from the last kill does not");
        golem.close();
        check(!golem.isOpen(), "it can be closed");
        golem.open();
        check(golem.read(6, "\u00A75Crystal Fragment").verdict() == Verdict.COUNTED, "a new lobby's labels are all new");
    }

    private static final String BAR = "\u25AC".repeat(20);

    private static void bossEvents() {
        BossEvents bosses = new BossEvents();
        List<String> told = new ArrayList<>();
        bosses.onDeath(Boss.GOLEM, death -> told.add("golem " + death.result().damage() + " "
                + (death.fight() == null ? "untimed" : death.fight().elapsedMillis())));
        bosses.onDeath(Boss.GOLEM, death -> told.add("second"));
        bosses.onDeath(Boss.DRAGON, death -> told.add(death.result().boss() + " " + death.result().essence()));
        String golem = "END STONE PROTECTOR DOWN!\n1st Damager - [MVP+] Someone - 5,000\nYour Damage: 1,234 (Position #7)\n" + BAR;
        bosses.onChat(golem);
        check(told.equals(List.of("golem 1234 untimed", "second")), "a golem's death is told once to each, with no one timing it: " + told);
        told.clear();
        bosses.timeWith(Boss.GOLEM, () -> new BossEvents.Fight(30_000, true, true, Double.NaN, 0, 0));
        for (String line : golem.split("\n")) {
            check(told.isEmpty(), "nothing is told before the leaderboard closes");
            bosses.onChat(line);
        }
        check(told.equals(List.of("golem 1234 30000", "second")), "a timed fight comes with its time: " + told);
        told.clear();
        bosses.onChat("SUPERIOR DRAGON DOWN!");
        check(bosses.isReading(Boss.DRAGON) && !bosses.isReading(Boss.GOLEM), "only the dragon's leaderboard is open");
        bosses.onChat("Your Damage: 9 (Position #1)");
        bosses.onChat("+45 Dragon Essence");
        bosses.onChat(BAR);
        check(told.equals(List.of("SUPERIOR 45")) && !bosses.isReading(Boss.DRAGON), "a dragon's death is told to its own listeners: " + told);
        told.clear();
        bosses.onChat("END STONE PROTECTOR DOWN!");
        bosses.reset();
        bosses.onChat(BAR);
        check(told.isEmpty(), "a change of lobby drops a half read leaderboard");
        check(!new BossEvents.Fight(1, true, true, Double.NaN, 0, 0).hasPlace()
                && new BossEvents.Fight(1, true, true, 0, 0, 0).hasPlace(), "a fight knows if it has a place");
        List<Long> waits = new ArrayList<>();
        bosses.onGolemSpawnWait(waits::add);
        bosses.golemSpawnWaited(420_000);
        bosses.golemSpawnWaited(0);
        check(waits.equals(List.of(420_000L, 0L)), "spawn waits are told in order");
    }

    private static void fields() {
        GolemStats stats = new GolemStats();
        GolemLootTally loot = new GolemLootTally();
        check(GolemStatFields.set(stats, loot, "kills", 12) == null && stats.kills() == 12, "set kills");
        check(GolemStatFields.set(stats, loot, "highest_damage", 5_000_000) == null && stats.highestDamage() == 5_000_000, "set highest damage");
        check(GolemStatFields.set(stats, loot, "highest_dps", 123456.5) == null && Math.abs(stats.highestDps() - 123456.5) < 0.001, "set highest dps");
        check(GolemStatFields.set(stats, loot, "average_dps", 80_000) == null && Math.abs(stats.averageDps() - 80_000) < 0.001, "set average dps");
        check(GolemStatFields.set(stats, loot, "average_time", 45.5) == null && stats.averageMillis() == 45_500, "set average time in seconds");
        check(GolemStatFields.set(stats, loot, "average_spawn_time", 300) == null && stats.averageSpawnMillis() == 300_000,
                "set average spawn time in seconds");
        stats.record(1_000_000, 10_000, true);
        check(Math.abs(stats.averageDps() - (80_000 * 49 + 100_000) / 50.0) < 0.01, "later fights join the set average by their share of the window");
        check(GolemStatFields.set(stats, loot, "tier_boost_core", 3) == null && loot.count(GolemLootItem.TIER_BOOST_CORE) == 3, "set a loot count");
        check(GolemStatFields.set(stats, loot, "Tier_Boost_Core_Count", 4) == null && loot.count(GolemLootItem.TIER_BOOST_CORE) == 4, "a _count ending and any case");
        check(GolemStatFields.set(stats, loot, "crystal_fragment_drops", 5) == null && loot.drops(GolemLootItem.CRYSTAL_FRAGMENT) == 5, "set the kills a drop came in");
        check(GolemStatFields.set(stats, loot, "tier_boost_core", 0) == null && loot.count(GolemLootItem.TIER_BOOST_CORE) == 0, "setting 0 clears it");
        check(GolemStatFields.set(stats, loot, "nope", 1) != null && GolemStatFields.set(stats, loot, "nope_drops", 1) != null, "an unknown figure is refused");
        check(GolemStatFields.set(stats, loot, "kills", -1) != null && stats.kills() == 13, "a negative value is refused");
        check(GolemStatFields.names().contains("kills") && GolemStatFields.names().contains("protector_shard")
                && GolemStatFields.names().contains("average_spawn_time") && GolemStatFields.names().contains("crystal_fragment_drops"),
                "names for suggestions");
        GolemStats fresh = new GolemStats();
        GolemStatFields.set(fresh, loot, "average_dps", 5000);
        check(Math.abs(fresh.averageDps() - 5000) < 0.001, "an average can be set on empty stats");
        GolemStatFields.set(fresh, loot, "kills", 9);
        check(fresh.kills() == 9 && Math.abs(fresh.averageDps() - 5000) < 0.001, "setting kills after an average keeps it");
        fresh.record(100_000, 10_000, true);
        check(Math.abs(fresh.averageDps() - (5000 * 49 + 10_000) / 50.0) < 0.01, "the average weighs the window, not the kills");
        GolemStats huge = new GolemStats();
        huge.record(1_000_000, 10_000, true);
        huge.setKills(26_000);
        huge.record(2_000_000, 10_000, true);
        check(huge.kills() == 26_001 && Math.abs(huge.averageDps() - 150_000) < 0.001,
                "a huge kill count does not weigh down the average");
        GolemStats rolling = new GolemStats();
        for (int fight = 0; fight < GolemStats.WINDOW; fight++) rolling.record(1_000_000, 10_000, true);
        for (int fight = 0; fight < GolemStats.WINDOW; fight++) rolling.record(2_000_000, 10_000, true);
        check(rolling.kills() == 2L * GolemStats.WINDOW && Math.abs(rolling.averageDps() - 200_000) < 0.001,
                "only the last fights are in the average");
        check(Math.abs(rolling.highestDps() - 200_000) < 0.001, "the best fight is kept for good");
        GolemStats waits = new GolemStats();
        for (int wait = 0; wait < GolemStats.WINDOW; wait++) waits.recordSpawn(600_000);
        for (int wait = 0; wait < GolemStats.WINDOW; wait++) waits.recordSpawn(300_000);
        check(waits.averageSpawnMillis() == 300_000, "only the last spawn waits are in the average");
        Properties kept = new Properties();
        rolling.save(kept);
        GolemStats back = new GolemStats();
        back.load(kept);
        check(back.kills() == rolling.kills() && Math.abs(back.averageDps() - 200_000) < 0.001 && back.averageMillis() == 10_000,
                "the last fights survive a save");
        back.record(4_000_000, 10_000, true);
        check(Math.abs(back.averageDps() - (200_000 * 49 + 400_000) / 50.0) < 0.01, "the saved window keeps its size");
        Properties old = new Properties();
        old.setProperty("kills", "26000");
        old.setProperty("timed_kills", "26000");
        old.setProperty("dps_sum", String.valueOf(26_000 * 50_000.0));
        old.setProperty("total_millis", String.valueOf(26_000L * 20_000L));
        old.setProperty("spawn_count", "10");
        old.setProperty("spawn_total_millis", "3000000");
        GolemStats migrated = new GolemStats();
        migrated.load(old);
        check(migrated.kills() == 26_000 && Math.abs(migrated.averageDps() - 50_000) < 0.001
                && migrated.averageMillis() == 20_000 && migrated.averageSpawnMillis() == 300_000, "an old save keeps its averages");
        migrated.record(1_000_000, 10_000, true);
        check(Math.abs(migrated.averageDps() - (50_000 * 5 + 100_000) / 6.0) < 0.01,
                "an old save's average counts as a few fights, so new fights move it");
        GolemStats noAverages = new GolemStats();
        noAverages.setKills(4);
        check(noAverages.averageDps() == 0 && noAverages.averageMillis() == 0, "setting kills makes up no averages");

        GolemStats spawns = new GolemStats();
        check(!spawns.hasSpawns() && spawns.averageSpawnMillis() == 0, "no spawn waits at first");
        spawns.recordSpawn(400_000);
        spawns.recordSpawn(0);
        spawns.recordSpawn(200_000);
        check(spawns.hasSpawns() && spawns.averageSpawnMillis() == 200_000, "joining at stage 5 counts as a wait of 0");
        check(spawns.kills() == 0, "a spawn wait is not a kill");
        Properties saved = new Properties();
        spawns.save(saved);
        GolemStats loaded = new GolemStats();
        loaded.load(saved);
        check(loaded.averageSpawnMillis() == 200_000, "spawn waits survive a save");
        loaded.reset();
        check(!loaded.hasSpawns(), "reset clears the spawn waits");
    }

    private static void warp() {
        check(WarpGate.isWarp("warp hub") && WarpGate.isWarp("/warp drag") && WarpGate.isWarp("  /WARP   Hub "), "warp commands");
        check(WarpGate.isWarp("/hub") && WarpGate.isWarp("hub") && WarpGate.isWarp("/is") && WarpGate.isWarp("/island"), "warp shortcuts");
        check(!WarpGate.isWarp("warp") && !WarpGate.isWarp("warpx hub") && !WarpGate.isWarp(null), "other commands");
        check(!WarpGate.isWarp("hub now") && !WarpGate.isWarp("is there") && !WarpGate.isWarp("p warp hub") && !WarpGate.isWarp("hubs"),
                "only the whole command counts");
        WarpGate gate = new WarpGate();
        check(!gate.blocks("warp hub", 1000, true, null), "nothing is held back before any join");
        gate.onJoin(10_000);
        check(gate.blocks("warp drag", 10_000, true, null) && gate.blocks("/hub", 10_000, true, null), "held back at the join");
        check(gate.blocks("/warp hub", 12_999, true, null), "held back just before 3 seconds");
        check(!gate.blocks("warp hub", 13_000, true, null), "let through at 3 seconds");
        check(gate.remaining(11_000) == 2000 && gate.remaining(20_000) == 0, "the time left");
        check(!gate.blocks("warp hub", 10_500, false, null), "never held back off SkyBlock");
        check(!gate.blocks("p warp", 10_500, true, null), "only warps are held back");

        check(!gate.blocks("/warp drag", 10_500, true, "The End") && !gate.blocks("warp void", 10_500, true, "The End")
                && !gate.blocks("warp end", 10_500, true, "the end"), "a warp within The End always goes");
        check(gate.blocks("warp hub", 10_500, true, "The End") && gate.blocks("warp drag", 10_500, true, "Hub"),
                "a warp to another island is still held back");
        check(!gate.blocks("/hub", 10_500, true, "Hub") && !gate.blocks("warp da", 10_500, true, "Hub")
                && !gate.blocks("warp crypts", 10_500, true, "Hub"), "the hub's own warps");
        check(!gate.blocks("warp forge", 10_500, true, "Dwarven Mines") && !gate.blocks("warp camp", 10_500, true, "Dwarven Mines")
                && !gate.blocks("warp nest", 10_500, true, "Spider\u2019s Den") && !gate.blocks("warp kuudra", 10_500, true, "Crimson Isle")
                && !gate.blocks("warp desert", 10_500, true, "The Farming Islands") && !gate.blocks("warp murk", 10_500, true, "Galatea"),
                "other islands' own warps");
        check(gate.blocks("/is", 10_500, true, "Private Island") && gate.blocks("warp garden", 10_500, true, "The Garden"),
                "your island and garden count as moves, since the same Area shows on someone else's");
        check(gate.blocks("warp deeper", 10_500, true, "Deep Caverns") && gate.blocks("warp deeper", 10_500, true, "Dwarven Mines")
                && gate.blocks("warp safari", 10_500, true, "Torrhus Canyon"), "a warp the sources disagree on is held back");
        check(gate.blocks("warp drag", 10_500, true, null) && gate.blocks("warp drag", 10_500, true, "")
                && gate.blocks("warp drag extra", 10_500, true, "The End"), "an unknown island or odd command is held back");
        check(WarpIslands.staysOnIsland("warp drag", "The End") && !WarpIslands.staysOnIsland("warp drag", "Hub")
                && !WarpIslands.staysOnIsland(null, "The End"), "the island table");
        check(gate.queue("warp drag", 0) == 13_200, "a queued warp goes 3.2 s after the join");
        check(gate.takeDue(13_199) == null && gate.hasQueued(), "not before its time");
        check("warp drag".equals(gate.takeDue(13_200)) && !gate.hasQueued(), "then once");
        check(gate.takeDue(14_000) == null, "and not again");
        check(gate.queue("hub", -500) == 13_100 && gate.queue("hub", 900) == 13_350, "the offset is kept within -100 and +150 ms");
        gate.queue("warp drag", 40);
        check("warp drag".equals(gate.takeDue(13_240)), "a later warp replaces the queued one");
        gate.queue("hub", 0);
        gate.onJoin(50_000);
        check(!gate.hasQueued(), "a new lobby drops the queued warp");
        gate.queue("hub", 0);
        gate.cancelQueue();
        check(gate.takeDue(60_000) == null, "a cancelled warp is not sent");
    }

    private static void golemWarpGuard() {
        GolemWarpGuard guard = new GolemWarpGuard();
        check(!guard.holdBack("warp hub", 3, 0) && !guard.holdBack("warp hub", 5, 0) && !guard.holdBack("warp hub", -1, 0),
                "only stage 4 asks for confirmation");
        check(guard.holdBack("/warp hub", 4, 1_000), "the first warp at stage 4 is held back");
        check(guard.holdBack("warp da", 4, 2_000), "another warp starts over");
        check(!guard.holdBack("  /WARP   DA ", 4, 6_000), "the same warp again within 5 s goes");
        check(!guard.holdBack("warp da", 4, 60_000), "once confirmed it goes freely, such as when queued");
        check(guard.holdBack("warp hub", 4, 60_000) && guard.holdBack("warp hub", 4, 65_001),
                "a second send after 5 s only holds it back again");
        guard.reset();
        check(guard.holdBack("warp da", 4, 70_000), "a new lobby forgets the confirmation");

        check(GolemWarpGuard.cancelsQueued(-1, 4) && GolemWarpGuard.cancelsQueued(3, 4) && GolemWarpGuard.cancelsQueued(2, 5)
                && GolemWarpGuard.cancelsQueued(4, 5), "a queued warp is dropped when stage 4 or 5 comes while it waits");
        check(!GolemWarpGuard.cancelsQueued(4, 4) && !GolemWarpGuard.cancelsQueued(5, 5),
                "one queued knowing the stage was 4 or 5 stays");
        check(!GolemWarpGuard.cancelsQueued(-1, -1) && !GolemWarpGuard.cancelsQueued(-1, 3) && !GolemWarpGuard.cancelsQueued(2, 3),
                "lower stages leave it alone");
    }

    private static boolean drop(String text, GolemLootItem item, int count) {
        GolemLootParser.Drop drop = GolemLootParser.parse(text);
        return drop != null && drop.item() == item && drop.count() == count;
    }

    private static void warpRules() {
        WarpRule holds = new WarpRule() {
            @Override
            public boolean holdsBack(String command) {
                return command.equals("hub");
            }
        };
        WarpRule watches = new WarpRule() {
            @Override
            public QueuedWatch watchQueued() {
                return () -> "it changed";
            }
        };
        check(!WarpRules.holdsBack("hub") && WarpRules.watchQueued().isEmpty(), "no rules, nothing held and nothing watched");
        Guard guard = new Guard("Test");
        WarpRules.register(guard, holds);
        WarpRules.register(guard, watches);
        check(WarpRules.holdsBack("hub") && !WarpRules.holdsBack("is"), "a rule holds back the warp it names");
        check("it changed".equals(WarpRules.cancelReason(WarpRules.watchQueued())), "a watch can drop a queued warp");
        check(WarpRules.watchQueued().size() == 1, "a rule that watches nothing adds no watch");
        check(WarpRules.cancelReason(java.util.List.of()) == null, "no watches keep the warp");
        guard.stop(new IllegalStateException());
        check(!WarpRules.holdsBack("hub") && WarpRules.watchQueued().isEmpty(), "the rules of a stopped feature are off");
        WarpRules.unregister(holds);
        WarpRules.unregister(watches);
        check(!WarpRules.holdsBack("hub"), "a rule taken away stops holding");
    }

    private static void check(boolean condition, String what) {
        checks++;
        if (!condition) {
            failures++;
            System.out.println("FAIL: " + what);
        }
    }
}
