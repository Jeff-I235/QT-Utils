package com.qtutils.client.features.end.zealot;

import java.util.List;
import java.util.Set;

/**
 * Checks the menu path to the tab list widgets and the missing-widget counter, using the menus from
 * a recorded walk-through. No game code.
 */
public final class GuideStepsTest {

    private static int checks;
    private static int failed;

    private GuideStepsTest() {
    }

    private static void check(String name, Object actual, Object expected) {
        checks++;
        if (!actual.equals(expected)) {
            failed++;
            System.out.println("FAIL " + name + ": expected " + expected + " but got " + actual);
        }
    }

    private static List<Integer> steps(String title, Set<String> missing, GuideSteps.Item... items) {
        List<Integer> slots = GuideSteps.slotsToOutline(title, List.of(items), missing);
        //The quick look at the title must never leave out a menu with a step
        if (!slots.isEmpty()) check("the title is enough: " + title, GuideSteps.mayHoldStep(title, missing), true);
        return slots;
    }

    public static void main(String[] args) {
        Set<String> pity = Set.of(GuideSteps.PITY_WIDGET);
        Set<String> wisdom = Set.of(GuideSteps.COMBAT_WISDOM);

        check("other menus are not looked at", GuideSteps.mayHoldStep("Auction House", Set.of(GuideSteps.PITY_WIDGET,
                GuideSteps.COMBAT_WISDOM, GuideSteps.BESTIARY, GuideSteps.PETS, GuideSteps.ACCESSORIES, GuideSteps.MIDAS)), false);
        check("nor any while nothing is missing", GuideSteps.mayHoldStep("Bestiary", Set.of()), false);
        check("pity: tablist widgets", steps("Tablist Widgets", pity,
                new GuideSteps.Item(11, "Widgets in The End"), new GuideSteps.Item(12, "Widgets in The Hub")), List.of(11));
        check("pity: widget on the page", steps("Widgets in The End", pity,
                new GuideSteps.Item(20, "Stats Widget"), new GuideSteps.Item(21, "Pity Widget")), List.of(21));
        check("pity: enabled widget name", steps("Widgets in The End", pity,
                new GuideSteps.Item(21, "\u2714 Pity Widget")), List.of(21));
        check("pity: widget on the next page", steps("Widgets in The End", pity,
                new GuideSteps.Item(20, "Stats Widget"), new GuideSteps.Item(50, "Next Page")), List.of(50));
        check("pity: widget settings", steps("Pity Widget Settings", pity,
                new GuideSteps.Item(20, "Shown Pity"), new GuideSteps.Item(40, "Go Back")), List.of(20));
        check("pity: trackers first", steps("Shown Pity Setting - Pity Widget", pity,
                new GuideSteps.Item(22, "The End Pity Trackers")), List.of(22));
        check("pity: special zealots", steps("Shown Pity Setting - Pity Widget", pity,
                new GuideSteps.Item(19, "Special Zealots"), new GuideSteps.Item(22, "Go Back")), List.of(19));
        check("pity: wrong area", steps("Widgets in The Hub", pity,
                new GuideSteps.Item(40, "Go Back")), List.of(40));
        check("pity: unrelated menu", steps("Bestiary", pity, new GuideSteps.Item(3, "The End")), List.of());
        check("pity: not needed", steps("Pity Widget Settings", Set.of(),
                new GuideSteps.Item(20, "Shown Pity")), List.of());

        check("wisdom: stats widget", steps("Widgets in The End", wisdom,
                new GuideSteps.Item(20, "\u2714 Stats Widget"), new GuideSteps.Item(21, "Pity Widget")), List.of(20));
        check("wisdom: widget settings", steps("Stats Widget Settings", wisdom,
                new GuideSteps.Item(20, "Shown Stats")), List.of(20));
        check("wisdom: combat wisdom", steps("Shown Stats Setting - Stats Widget", wisdom,
                new GuideSteps.Item(10, "Combat Wisdom"), new GuideSteps.Item(11, "Crit Chance")), List.of(10));

        MissingWidget widget = new MissingWidget();
        for (int i = 0; i < MissingWidget.MISSING_READS - 1; i++) widget.read(false, true);
        check("widget: not yet missing", widget.isMissing(), false);
        widget.read(false, true);
        check("widget: missing after the reads", widget.isMissing(), true);
        widget.read(true, true);
        check("widget: found again", widget.isMissing(), false);
        for (int i = 0; i < 20; i++) widget.read(false, false);
        check("widget: never missing outside the End", widget.isMissing(), false);
        for (int i = 0; i < MissingWidget.MISSING_READS; i++) widget.read(false, true);
        widget.reset();
        check("widget: reset", widget.isMissing(), false);

        System.out.println(checks + " checks, " + failed + " failed");
        if (failed > 0) System.exit(1);
    }
}
