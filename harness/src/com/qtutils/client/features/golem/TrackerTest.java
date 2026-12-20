package com.qtutils.client.features.golem;

import com.qtutils.client.features.chat.WarpGate;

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
        fields();
        warp();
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
        check(drop("Enchanted End Stone", GolemLootItem.ENCHANTED_END_STONE, 1), "a plain name");
        check(drop("\u00A7a\u00A7lEnchanted End Stone", GolemLootItem.ENCHANTED_END_STONE, 1), "formatting is ignored");
        check(drop("5x Enchanted End Stone", GolemLootItem.ENCHANTED_END_STONE, 5), "a count in front");
        check(drop("+7 Enchanted End Stone", GolemLootItem.ENCHANTED_END_STONE, 7), "a plus count");
        check(drop("Crystal Fragment x3", GolemLootItem.CRYSTAL_FRAGMENT, 3), "a count behind");
        check(drop("Crystal Fragment (2)", GolemLootItem.CRYSTAL_FRAGMENT, 2), "a count in brackets");
        check(drop("crystal fragment", GolemLootItem.CRYSTAL_FRAGMENT, 1), "any case");
        check(drop("Tier Boost Core", GolemLootItem.TIER_BOOST_CORE, 1), "tier boost core");
        check(drop("Protection VII", GolemLootItem.PROTECTION_VII, 1), "the book is not mistaken for a count");
        check(drop("Enchanted Book Protection VII", GolemLootItem.PROTECTION_VII, 1), "the book by its item name");
        check(drop("Pearlescent Dye", GolemLootItem.PEARLESCENT_DYE, 1), "the dye");
        check(drop("End Stone Protector Shard", GolemLootItem.PROTECTOR_SHARD, 1), "the shard is not mistaken for end stone");
        check(drop("Enchanted End Stone (+192 Magic Find)", GolemLootItem.ENCHANTED_END_STONE, 1), "a magic find note is dropped");
        GolemLootParser.Drop stacked = GolemLootParser.parse("Enchanted End Stone", 12);
        check(stacked != null && stacked.count() == 12, "the held stack's count is used when the text has none");
        GolemLootParser.Drop named = GolemLootParser.parse("4x Enchanted End Stone", 12);
        check(named != null && named.count() == 4, "a count in the text wins over the stack");
        check(GolemLootParser.parse("End Stone Protector", 1) == null, "the golem's own name is not loot");
        check(GolemLootParser.parse("[Lv310] End Stone Protector 5M/5M", 1) == null, "the golem's name tag is not loot");
        check(GolemLootParser.parse("", 1) == null && GolemLootParser.parse(null, 1) == null, "empty text");
        check(GolemLootParser.parse("Enchanted Ender Pearl", 1) == null, "other drops are ignored");
        check(GolemLootParser.shardsIn("\u00A75\u00A7lSHARD!\u00A77 Your contribution earned you the \u00A76End Stone Protector \u00A77Shard!") == 1,
                "the shard message, as the chat shows it");
        check(GolemLootParser.shardsIn("SHARD! Your contribution earned you the End Stone Protector Shard!") == 1, "the shard message, plain");
        check(GolemLootParser.shardsIn("SHARD! Your contribution earned you the 2x End Stone Protector Shards!") == 2, "a count in the shard message");
        check(GolemLootParser.shardsIn("Sold 1x End Stone Protector Shard for 165,899 coins!") == 0, "a bazaar line is not a drop");
        check(GolemLootParser.shardsIn(null) == 0, "null line");
    }

    private static void tally() {
        GolemLootTally tally = new GolemLootTally();
        tally.add(GolemLootItem.CRYSTAL_FRAGMENT, 2);
        tally.add(GolemLootItem.CRYSTAL_FRAGMENT, 1);
        tally.add(GolemLootItem.TIER_BOOST_CORE, 0);
        tally.add(null, 3);
        check(tally.count(GolemLootItem.CRYSTAL_FRAGMENT) == 3 && tally.count(GolemLootItem.TIER_BOOST_CORE) == 0, "counts add up");
        Properties saved = new Properties();
        tally.save(saved);
        GolemLootTally loaded = new GolemLootTally();
        loaded.load(saved);
        check(loaded.count(GolemLootItem.CRYSTAL_FRAGMENT) == 3, "counts survive a save");
        saved.setProperty("loot_tier_boost_core", "lots");
        loaded.load(saved);
        check(loaded.count(GolemLootItem.TIER_BOOST_CORE) == 0, "a damaged count is zero");
        loaded.reset();
        check(loaded.count(GolemLootItem.CRYSTAL_FRAGMENT) == 0, "reset");
        check(GolemLootItem.fromKey("crystal_fragment") == GolemLootItem.CRYSTAL_FRAGMENT && GolemLootItem.fromKey("x") == null, "keys");
        GolemEvents.Kill kill = new GolemEvents.Kill(1, 2, true, Double.NaN, 0, 0);
        check(!kill.hasPlace() && new GolemEvents.Kill(1, 2, true, 0, 0, 0).hasPlace(), "a kill knows if it has a place");
        int[] heard = {0};
        GolemEvents.onKill(k -> heard[0]++);
        GolemEvents.killed(kill);
        check(heard[0] == 1, "listeners hear a kill");
    }

    private static void fields() {
        GolemStats stats = new GolemStats();
        GolemLootTally loot = new GolemLootTally();
        check(GolemStatFields.set(stats, loot, "kills", 12) == null && stats.kills() == 12, "set kills");
        check(GolemStatFields.set(stats, loot, "highest_damage", 5_000_000) == null && stats.highestDamage() == 5_000_000, "set highest damage");
        check(GolemStatFields.set(stats, loot, "highest_dps", 123456.5) == null && Math.abs(stats.highestDps() - 123456.5) < 0.001, "set highest dps");
        check(GolemStatFields.set(stats, loot, "average_dps", 80_000) == null && Math.abs(stats.averageDps() - 80_000) < 0.001, "set average dps");
        check(GolemStatFields.set(stats, loot, "average_time", 45.5) == null && stats.averageMillis() == 45_500, "set average time in seconds");
        stats.record(1_000_000, 10_000, true);
        check(Math.abs(stats.averageDps() - (80_000 * 12 + 100_000) / 13.0) < 0.01, "later fights join the set average");
        check(GolemStatFields.set(stats, loot, "tier_boost_core", 3) == null && loot.count(GolemLootItem.TIER_BOOST_CORE) == 3, "set a loot count");
        check(GolemStatFields.set(stats, loot, "Tier_Boost_Core_Count", 4) == null && loot.count(GolemLootItem.TIER_BOOST_CORE) == 4, "a _count ending and any case");
        check(GolemStatFields.set(stats, loot, "tier_boost_core", 0) == null && loot.count(GolemLootItem.TIER_BOOST_CORE) == 0, "setting 0 clears it");
        check(GolemStatFields.set(stats, loot, "nope", 1) != null, "an unknown figure is refused");
        check(GolemStatFields.set(stats, loot, "kills", -1) != null && stats.kills() == 13, "a negative value is refused");
        check(GolemStatFields.names().contains("kills") && GolemStatFields.names().contains("protector_shard"), "names for suggestions");
        GolemStats fresh = new GolemStats();
        GolemStatFields.set(fresh, loot, "average_dps", 5000);
        check(Math.abs(fresh.averageDps() - 5000) < 0.001, "an average can be set on empty stats");
    }

    private static void warp() {
        check(WarpGate.isWarp("warp hub") && WarpGate.isWarp("/warp drag") && WarpGate.isWarp("  /WARP   Hub "), "warp commands");
        check(!WarpGate.isWarp("warp") && !WarpGate.isWarp("warpx hub") && !WarpGate.isWarp("hub") && !WarpGate.isWarp(null), "other commands");
        check(!WarpGate.isWarp("is") && !WarpGate.isWarp("p warp hub"), "only a command that starts with warp");
        WarpGate gate = new WarpGate();
        check(!gate.blocks("warp hub", 1000, 3000, true), "nothing is held back before any join");
        gate.onJoin(10_000);
        check(gate.blocks("warp drag", 10_000, 3000, true), "held back at the join");
        check(gate.blocks("/warp hub", 12_999, 3000, true), "held back just before the wait ends");
        check(!gate.blocks("warp hub", 13_000, 3000, true), "let through when the wait ends");
        check(gate.remaining(11_000, 3000) == 2000 && gate.remaining(20_000, 3000) == 0, "the time left");
        check(!gate.blocks("warp hub", 10_500, 3000, false), "never held back off SkyBlock");
        check(!gate.blocks("hub", 10_500, 3000, true) && !gate.blocks("p warp", 10_500, 3000, true), "only warps are held back");
        gate.onJoin(50_000);
        check(gate.blocks("warp hub", 51_000, 3000, true), "a new join starts the wait again");
        check(!gate.blocks("warp hub", 51_000, 500, true), "a shorter wait setting");
    }

    private static boolean drop(String text, GolemLootItem item, int count) {
        GolemLootParser.Drop drop = GolemLootParser.parse(text, 1);
        return drop != null && drop.item() == item && drop.count() == count;
    }

    private static void check(boolean condition, String what) {
        checks++;
        if (!condition) {
            failures++;
            System.out.println("FAIL: " + what);
        }
    }
}
