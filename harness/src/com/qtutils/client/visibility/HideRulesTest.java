package com.qtutils.client.visibility;

//Checks for the rules for what is not drawn
public final class HideRulesTest {

    private static int checks;
    private static int failed;
    private static boolean fight;
    private static boolean always;
    private static int onAsked;
    private static int arrowsAsked;

    private static class Thing {}

    private static class Arrow extends Thing {
        final boolean theirs;

        Arrow(boolean theirs) {
            this.theirs = theirs;
        }
    }

    private static final class SpectralArrow extends Arrow {
        SpectralArrow() {
            super(true);
        }
    }

    private static final class Enderman extends Thing {}

    public static void main(String[] args) {
        HideRules<Thing> rules = new HideRules<>();
        Arrow theirs = new Arrow(true);
        rules.refresh();
        check(!rules.hides(theirs), "no rules hide nothing");
        rules.add(Arrow.class, () -> {
            onAsked++;
            return fight;
        }, arrow -> {
            arrowsAsked++;
            return arrow.theirs;
        });
        rules.add(Arrow.class, () -> always, arrow -> arrow.theirs);
        rules.refresh();
        check(!rules.hides(theirs) && arrowsAsked == 0, "a rule that is off is not asked");

        fight = true;
        check(!rules.hides(theirs), "turning on waits for the next refresh");
        rules.refresh();
        check(rules.hides(theirs) && rules.hides(new SpectralArrow()), "a rule covers its type and what extends it");
        check(!rules.hides(new Arrow(false)), "one the rule does not pick stays");
        int before = arrowsAsked;
        check(!rules.hides(new Enderman()) && !rules.hides(new Enderman()) && arrowsAsked == before,
                "other types are not checked");
        before = onAsked;
        for (int i = 0; i < 100; i++) rules.hides(theirs);
        check(onAsked == before, "whether a rule is on is only looked at in a refresh");

        always = true;
        rules.refresh();
        fight = false;
        rules.refresh();
        check(rules.hides(theirs), "another rule that is on still hides it");
        always = false;
        rules.refresh();
        check(!rules.hides(theirs), "with every rule off it is back");

        System.out.println(checks + " checks, " + failed + " failed");
        if (failed > 0) System.exit(1);
    }

    private static void check(boolean passed, String what) {
        checks++;
        if (passed) return;
        failed++;
        System.out.println("FAILED: " + what);
    }
}
