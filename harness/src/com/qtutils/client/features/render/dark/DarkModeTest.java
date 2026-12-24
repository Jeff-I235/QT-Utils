package com.qtutils.client.features.render.dark;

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
        ShadeSwitch shade = new ShadeSwitch(3);
        check("starts off", false, shade.update(ShadeSwitch.OFF));
        check("on at once", true, shade.update(77));
        check("once only", false, shade.update(77));
        check("slider moves", false, shade.update(90));
        check("still moving", false, shade.update(100));
        check("1 tick still", false, shade.update(100));
        check("2 ticks still", false, shade.update(100));
        check("settled", true, shade.update(100));
        check("settled once", false, shade.update(100));
        check("slider out", false, shade.update(110));
        check("and back", false, shade.update(100));
        for (int i = 0; i < 5; i++) check("nothing changed", false, shade.update(100));
        check("off at once", true, shade.update(ShadeSwitch.OFF));
        check("stays off", false, shade.update(ShadeSwitch.OFF));
    }
}
