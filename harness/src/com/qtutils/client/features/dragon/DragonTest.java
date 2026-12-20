package com.qtutils.client.features.dragon;

import com.qtutils.client.features.golem.ProtectorDeathReader;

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
        tracker();
        leaderboard();
        quality();
        drops();
        pets();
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
        ProtectorDeathReader reader = ProtectorDeathReader.forDragons();
        ProtectorDeathReader.Result result = null;
        for (String line : log) {
            ProtectorDeathReader.Result got = reader.accept(line);
            if (got != null) result = got;
        }
        check(result != null && result.position() == 1 && result.damage() == 6_601_148L && result.firstDamage() == 6_601_148L
                && result.boss().equals("OLD") && result.top().size() == 3, "a dragon's leaderboard is read");
        check(result != null && DragonType.fromName(result.boss()) == DragonType.OLD, "and names the dragon");

        ProtectorDeathReader golem = new ProtectorDeathReader();
        boolean any = false;
        for (String line : log) any |= golem.accept(line) != null;
        check(!any, "the golem's reader ignores a dragon");
        ProtectorDeathReader dragons = ProtectorDeathReader.forDragons();
        dragons.accept("END STONE PROTECTOR DOWN!");
        check(dragons.accept(BAR) == null, "and the dragon's reader ignores the golem");
        ProtectorDeathReader colored = ProtectorDeathReader.forDragons();
        colored.accept("\u00A76\u00A7l                       SUPERIOR DRAGON DOWN!");
        colored.accept("Your Damage: 8,409,799 (Position #1)");
        ProtectorDeathReader.Result superior = colored.accept(BAR);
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

    private static String names(DragonType type) {
        StringBuilder names = new StringBuilder();
        for (DragonLoot.Drop drop : DragonLoot.dropsFor(type)) names.append(drop.nameFor(type)).append('|');
        return names.toString();
    }

    private static void check(boolean condition, String what) {
        checks++;
        if (!condition) {
            failures++;
            System.out.println("FAIL: " + what);
        }
    }
}
