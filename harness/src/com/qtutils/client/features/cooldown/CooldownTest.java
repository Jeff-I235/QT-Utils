package com.qtutils.client.features.cooldown;

import java.util.List;

/**
 * Checks how item lore is read and when a cooldown starts, ends and is corrected.
 */
public final class CooldownTest {

    private static final ItemAbility.Button LEFT = ItemAbility.Button.LEFT;
    private static final ItemAbility.Button RIGHT = ItemAbility.Button.RIGHT;
    private static final List<ItemAbility> RAGNAROCK = ItemAbility.read(List.of(
            "Damage: +260", "", "\u29BE Ability: Ragnarock  RIGHT CLICK", "Begin a channel.",
            "After not taking damage for 3s, gain 1.5x this", "weapon's Strength for 10s.",
            "Mana Cost: 450", "Cooldown: 20s", "", "LEGENDARY AXE"));
    private static final List<ItemAbility> SHURIKEN = ItemAbility.read(List.of(
            "Can be thrown at Enemies to tag", "them. Grants +5 Magic Find when a",
            "tagged Enemy is killed.", "Cooldown: 1s", "", "RARE"));

    private static int checks;
    private static int failures;

    private CooldownTest() {
    }

    private static void check(String what, Object expected, Object actual) {
        checks++;
        if (expected.equals(actual)) return;
        failures++;
        System.out.println("FAIL " + what + ": expected " + expected + ", got " + actual);
    }

    public static void main(String[] args) {
        lore();
        clicks();
        corrections();
        severalAbilities();
        text();
        System.out.println(checks + " checks, " + failures + " failed");
        if (failures > 0) System.exit(1);
    }

    private static void lore() {
        check("a named ability", List.of(new ItemAbility("Ragnarock", RIGHT, false, 20_000)), RAGNAROCK);
        check("an item without one", List.of(new ItemAbility("", RIGHT, false, 1_000)), SHURIKEN);
        check("a bow's shot cooldown is not an ability's", List.of(), ItemAbility.read(List.of(
                "Shot Cooldown: 0.2s", "Ability: Salvation LEFT CLICK", "Can be cast after landing 3 hits.")));
        check("no cooldown", List.of(), ItemAbility.read(List.of("Ability: Instant Transmission RIGHT CLICK", "Mana Cost: 50")));
        check("half a second", 500L, only("Cooldown: 0.5s"));
        check("minutes", 120_000L, only("Cooldown: 2m"));
        check("minutes and seconds", 90_000L, only("Cooldown: 1m 30s"));
        check("120 seconds", 120_000L, only("Cooldown: 120s"));
        check("nothing behind it", List.of(), ItemAbility.read(List.of("Cooldown: ")));
        check("a widget's text", List.of(), ItemAbility.read(List.of("Cooldown: AVAILABLE")));
        check("one that works by itself", List.of(), ItemAbility.read(List.of(
                "Ability: Second Wind", "Heals you before you die.", "Cooldown: 30s")));
        check("sneaking", List.of(new ItemAbility("Ether Transmission", RIGHT, true, 3_000)), ItemAbility.read(List.of(
                "Ability: Ether Transmission SNEAK RIGHT CLICK", "Cooldown: 3s")));
        check("no lore", List.of(), ItemAbility.read(List.of()));
    }

    private static long only(String line) {
        return ItemAbility.read(List.of("Ability: Test RIGHT CLICK", line)).getFirst().millis();
    }

    private static void clicks() {
        CooldownTracker tracker = new CooldownTracker();
        check("idle", true, tracker.isIdle());
        use(tracker, RAGNAROCK, 1_000);
        CooldownTracker.Running running = ragnarock(tracker, 1_000);
        check("label", "Ragnarock", running.label());
        check("full", 1.0, running.share(1_000));
        check("half", 0.5, running.share(11_000));
        check("left", 5_000L, running.left(16_000));
        use(tracker, RAGNAROCK, 5_000);
        check("a click while it runs changes nothing", 21_000L, ragnarock(tracker, 5_000).end());
        check("over", true, ragnarock(tracker, 21_000) == null);
        use(tracker, RAGNAROCK, 30_000);
        check("used again", 50_000L, ragnarock(tracker, 30_000).end());
        tracker.click("RAGNAROCK_AXE", "Axe", RAGNAROCK, LEFT, false, 60_000);
        check("the other button does not use it", true, ragnarock(tracker, 60_000) == null);
        use(tracker, List.of(), 60_000);
        check("an item without a cooldown", List.of(), tracker.all(60_000));
        tracker.click("FAKE_SHURIKEN", "Extremely Real Shuriken", SHURIKEN, RIGHT, false, 70_000);
        use(tracker, RAGNAROCK, 70_000);
        check("the item's name without an ability's", "Extremely Real Shuriken", tracker.all(70_000).getFirst().label());
        check("the first to be over on top", 2, tracker.all(70_000).size());
        check("only what is left", 1, tracker.all(71_000).size());
        tracker.reset();
        check("reset", true, tracker.isIdle());
    }

    private static void corrections() {
        CooldownTracker tracker = new CooldownTracker();
        use(tracker, RAGNAROCK, 0);
        tracker.notEnoughMana(300);
        check("no mana takes it back", true, ragnarock(tracker, 300) == null);
        use(tracker, RAGNAROCK, 1_000);
        tracker.notEnoughMana(4_000);
        check("a late mana message is about something else", 21_000L, ragnarock(tracker, 4_000).end());
        use(tracker, RAGNAROCK, 5_000);
        tracker.notEnoughMana(5_100);
        check("one that already ran stays", 21_000L, ragnarock(tracker, 5_100).end());
        tracker.stillCooling(16, 5_200);
        check("the server agrees", 21_000L, ragnarock(tracker, 5_200).end());

        tracker.reset();
        use(tracker, RAGNAROCK, 0);
        tracker.stillCooling(8, 100);
        CooldownTracker.Running corrected = ragnarock(tracker, 100);
        check("the server's time wins", 7_500L, corrected.left(100));
        check("and the share fits it", 0.375, corrected.share(100));
        tracker.reset();
        use(tracker, RAGNAROCK, 0);
        tracker.stillCooling(20, 100);
        check("just started", 20_000L, ragnarock(tracker, 100).end());
        tracker.stillCooling(3, 5_000);
        check("a late answer is not ours", 20_000L, ragnarock(tracker, 5_000).end());
        tracker.reset();
        tracker.stillCooling(8, 0);
        check("an answer without a click", true, tracker.isIdle());
        use(tracker, SHURIKEN, 0);
        tracker.stillCooling(24, 100);
        check("longer than the lore says", 1.0, tracker.all(100).getFirst().share(100));
    }

    private static void severalAbilities() {
        List<ItemAbility> wand = ItemAbility.read(List.of(
                "Ability: Gravity Storm LEFT CLICK", "Cooldown: 30s", "",
                "Ability: Cells Alignment RIGHT CLICK", "Cooldown: 10s"));
        check("two abilities", 2, wand.size());
        CooldownTracker tracker = new CooldownTracker();
        tracker.click("WAND", "Wand", wand, RIGHT, false, 0);
        check("the right one", "Cells Alignment", tracker.longest("WAND", wand, 0).label());
        tracker.click("WAND", "Wand", wand, LEFT, false, 1_000);
        check("the longer one is shown", "Gravity Storm", tracker.longest("WAND", wand, 1_000).label());
        check("both are listed", 2, tracker.all(1_000).size());
        check("another item with the ability shares it", "Gravity Storm", tracker.longest("OTHER", wand, 1_000).label());
        check("another item without a named one does not", true, tracker.longest("OTHER", SHURIKEN, 1_000) == null);

        List<ItemAbility> sneak = ItemAbility.read(List.of("Ability: Plain RIGHT CLICK", "Cooldown: 5s",
                "Ability: Low SNEAK RIGHT CLICK", "Cooldown: 9s"));
        tracker.reset();
        tracker.click("X", "X", sneak, RIGHT, true, 0);
        check("sneaking uses its own", "Low", tracker.all(0).getFirst().label());
        tracker.reset();
        tracker.click("X", "X", sneak, RIGHT, false, 0);
        check("standing uses the other", "Plain", tracker.all(0).getFirst().label());
        tracker.reset();
        tracker.click("RAGNAROCK_AXE", "Axe", RAGNAROCK, RIGHT, true, 0);
        check("sneaking without one of its own", "Ragnarock", tracker.all(0).getFirst().label());
    }

    private static void text() {
        check("rounded up", "12s", CooldownTracker.shortText(11_001));
        check("a whole second", "11s", CooldownTracker.shortText(11_000));
        check("ten seconds", "10s", CooldownTracker.shortText(10_000));
        check("just under ten", "10s", CooldownTracker.shortText(9_950));
        check("tenths under ten", "9.9s", CooldownTracker.shortText(9_900));
        check("tenths rounded up", "3.5s", CooldownTracker.shortText(3_401));
        check("a full second keeps its tenth", "3.0s", CooldownTracker.shortText(3_000));
        check("under a second", "0.4s", CooldownTracker.shortText(400));
        check("the last moment", "0.1s", CooldownTracker.shortText(1));
        check("no minutes on the hotbar", "120s", CooldownTracker.shortText(120_000));
        check("seconds", "12s", CooldownTracker.text(11_500));
        check("tenths in the list too", "3.4s", CooldownTracker.text(3_400));
        check("a minute", "1m 0s", CooldownTracker.text(60_000));
        check("more", "1m 5s", CooldownTracker.text(64_200));
    }

    private static void use(CooldownTracker tracker, List<ItemAbility> abilities, long now) {
        tracker.click("RAGNAROCK_AXE", "Axe", abilities, RIGHT, false, now);
    }

    private static CooldownTracker.Running ragnarock(CooldownTracker tracker, long now) {
        return tracker.longest("RAGNAROCK_AXE", RAGNAROCK, now);
    }
}
