package com.qtutils.client.features.end.zealot;

//Checks for telling the kinds of Zealot apart. The health values are from a recording; while Derpy is mayor
//they are doubled
public final class ZealotKindTest {

    private static int checks;
    private static int failed;

    public static void main(String[] args) {
        for (double health : new double[]{13_000, 65_000, 52_000, 260_000, 26_000, 130_000, 104_000, 520_000}) {
            check(ZealotKind.isZealotHealth(health), "a Zealot's health: " + health);
        }
        //New endermen have 40 for a moment. Then plain and Runic Endermen, Voidlings and slayer bosses
        for (double health : new double[]{40, 1_024, 4_500, 6_000, 9_000, 12_000, 18_000, 36_000, 72_000, 300_000, 750_000, 3_000_000,
                7_500_000, 8_000_000, 12_000_000, 15_000_000, 30_000_000, 32_000_000, 50_000_000, 210_000_000}) {
            check(!ZealotKind.isZealotHealth(health), "not a Zealot's health: " + health);
        }
        check(ZealotKind.isZealotTag("[Lv73] \ue078 Zealot 13,000/13,000\u2764"), "a Zealot's tag");
        check(ZealotKind.isZealotTag("[Lv115] \ue078 Zealot Bruiser 10.3k/260k\u2764"), "a Bruiser's tag");
        check(!ZealotKind.isZealotTag("[Lv59] \ue078 Enderman 9,000/9,000\u2764"), "an Enderman's tag");
        check(!ZealotKind.isZealotTag("[Lv183] \ue078 Voidling Fanatic 750k/750k\u2764"), "a Voidling's tag");
        check(ZealotKind.holding(false, false) == ZealotKind.REGULAR, "nothing held");
        check(ZealotKind.holding(true, false) == ZealotKind.ENDER_CHEST, "an Ender Chest held");
        check(ZealotKind.holding(false, true) == ZealotKind.SPECIAL, "a portal frame held");
        System.out.println(checks + " checks, " + failed + " failed");
        if (failed > 0) System.exit(1);
    }

    private static void check(boolean ok, String what) {
        checks++;
        if (ok) return;
        failed++;
        System.out.println("FAILED: " + what);
    }
}
