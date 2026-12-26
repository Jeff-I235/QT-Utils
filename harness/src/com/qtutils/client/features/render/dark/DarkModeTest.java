package com.qtutils.client.features.render.dark;

import com.qtutils.client.features.warp.WarpIslands;

import java.util.Collections;
import java.util.Map;

/**
 * Checks Dark Mode's color math and when it draws the world again.
 */
public final class DarkModeTest {

    private static int checks;
    private static int failures;

    private DarkModeTest() {
    }

    private static void check(String what, Object expected, Object actual) {
        checks++;
        if (expected.equals(actual)) return;
        failures++;
        System.out.println("FAIL " + what + ": expected " + expected + ", got " + actual);
    }

    public static void main(String[] args) {
        color();
        average();
        shade();
        coordinates();
        switching();
        areas();
        islands();
        System.out.println(checks + " checks, " + failures + " failed");
        if (failures > 0) System.exit(1);
    }

    private static void color() {
        check("white", 255, GreyMath.brightness(0xFFFFFFFF));
        check("black", 0, GreyMath.brightness(0xFF000000));
        check("grey stays", 0xFF7B7B7B, GreyMath.grey(0xFF7B7B7B));
        int endStone = GreyMath.grey(0xFFDDDFA5);
        check("no color left", endStone & 0xFF, endStone >> 8 & 0xFF);
        check("no color left in red", endStone & 0xFF, endStone >> 16 & 0xFF);
        check("see-through stays", 0x40, GreyMath.grey(0x4000FF00) >>> 24);
        check("green looks brighter than blue", true,
                GreyMath.brightness(0xFF00FF00) > GreyMath.brightness(0xFF0000FF));
    }

    private static void average() {
        GreyMath.Average none = new GreyMath.Average();
        none.add(0x00FFFFFF);
        check("invisible counts for nothing", 0, none.get());
        GreyMath.Average two = new GreyMath.Average();
        two.add(0xFF000000);
        two.add(0xFFC8C8C8);
        two.add(0x00FFFFFF);
        check("the visible ones", 100, two.get());
        GreyMath.Average large = new GreyMath.Average();
        for (int i = 0; i < 4_000_000; i++) large.add(0xFFFFFFFF);
        check("a huge texture does not overflow", 255, large.get());
    }

    private static void shade() {
        check("percent", 77, GreyMath.fromPercent(30));
        check("down to the level", 0xFF585858, GreyMath.shade(220, 76));
        check("already darker", 0xFFFFFFFF, GreyMath.shade(50, 76));
        check("same", 0xFFFFFFFF, GreyMath.shade(76, 76));
        check("empty texture", 0xFFFFFFFF, GreyMath.shade(0, 76));
    }

    private static void coordinates() {
        check("start", 0.5F, GreyMath.move(0.25F, 0.25F, 0.5F, 0.5F, 0.75F));
        check("end", 0.75F, GreyMath.move(0.5F, 0.25F, 0.5F, 0.5F, 0.75F));
        check("middle", 0.625F, GreyMath.move(0.375F, 0.25F, 0.5F, 0.5F, 0.75F));
    }

    private static void switching() {
        Map<String, Integer> none = Map.of();
        Map<String, Integer> end = Map.of("end_stone", 77);
        ShadeSwitch shade = new ShadeSwitch(3);
        check("starts off", false, shade.update(none));
        check("on at once", true, shade.update(end));
        check("once only", false, shade.update(end));
        check("slider moves", false, shade.update(Map.of("end_stone", 90)));
        Map<String, Integer> brighter = Map.of("end_stone", 100);
        check("still moving", false, shade.update(brighter));
        check("1 tick still", false, shade.update(brighter));
        check("2 ticks still", false, shade.update(brighter));
        check("settled", true, shade.update(brighter));
        check("settled once", false, shade.update(brighter));
        check("slider out", false, shade.update(end));
        check("and back", false, shade.update(brighter));
        for (int i = 0; i < 5; i++) check("nothing changed", false, shade.update(brighter));
        check("other blocks at once", true, shade.update(Map.of("end_stone", 100, "snow", 50)));
        check("off at once", true, shade.update(none));
        check("stays off", false, shade.update(none));
    }

    private static void islands() {
        IslandWatch.Spot nest = new IslandWatch.Spot(-607, 22, -276);
        IslandWatch.Spot far = new IslandWatch.Spot(1, 2, 3);
        IslandWatch.Spot origin = new IslandWatch.Spot(0, 0, 0);
        IslandWatch watch = new IslandWatch();
        watch.newWorld();
        check("nothing to go by", "", watch.update(origin, null));
        check("a known landing spot", "end", watch.update(nest, null));
        check("walking off it", "end", watch.update(far, null));
        check("the tab list agrees", "end", watch.update(far, "end"));
        check("the tab list empties on leaving", "end", watch.update(far, null));
        for (int i = 0; i < 19; i++) check("a short change on leaving", "end", watch.update(far, "hub"));
        check("a lasting one counts", "hub", watch.update(far, "hub"));

        IslandWatch.Spot rift = new IslandWatch.Spot(-45, 122, 69);
        watch.newWorld();
        check("the first visit is not known", "", watch.update(rift, null));
        check("then it is named", "rift", watch.update(rift, "rift"));
        watch.newWorld();
        check("the second visit is", "rift", watch.update(rift, null));
        check("the tab list is right, not the guess", "park", watch.update(rift, "park"));
        watch.newWorld();
        check("a spot of two islands says nothing", "", watch.update(rift, null));
        watch.update(rift, "rift");
        watch.newWorld();
        check("and never does again", "", watch.update(rift, null));
        check("a spot shared by all does not stop the next", "end", watch.update(nest, null));
        check("nor does it undo a guess", "end", watch.update(rift, null));
    }

    private static void areas() {
        check("no area", Map.of(), DarkArea.shades("", area -> 50));
        check("an island without blocks", Map.of(), DarkArea.shades("hub", area -> 50));
        check("the tab list's name", DarkArea.THE_END.blocks(),
                DarkArea.shades(WarpIslands.areaKey("The End"), area -> 50).keySet());
        check("switched off", Map.of(), DarkArea.shades("end", area -> null));
        Map<String, Integer> mines = DarkArea.shades(WarpIslands.areaKey("Dwarven Mines"),
                area -> area == DarkArea.THE_MIST ? 40 : 60);
        check("the mist's own brightness", 40, mines.get("white_carpet"));
        check("glacite's own brightness", 60, mines.get("snow"));
        check("only glacite", DarkArea.GLACITE.blocks(),
                DarkArea.shades("dwarven mines", area -> area == DarkArea.GLACITE ? 60 : null).keySet());
        String[] names = {"The Rift", "Crimson Isle", "Mineshaft", "Jerry's Workshop"};
        for (String name : names) {
            check(name, false, DarkArea.shades(WarpIslands.areaKey(name), area -> 50).isEmpty());
        }
        check("another apostrophe", DarkArea.JERRYS_WORKSHOP.blocks(),
                DarkArea.shades(WarpIslands.areaKey("Jerry\u2019s Workshop"), area -> 50).keySet());
        for (DarkArea one : DarkArea.values()) {
            check("all blocks has " + one, true, DarkArea.allBlocks().containsAll(one.blocks()));
            for (DarkArea other : DarkArea.values()) {
                if (one == other || Collections.disjoint(one.islands(), other.islands())) continue;
                check(one + " and " + other + " share no block", true, Collections.disjoint(one.blocks(), other.blocks()));
            }
        }
    }
}
