package com.qtutils.client.rules;

import java.util.List;
import java.util.Map;

//Checks for the rules behind hiding and highlighting
public final class TypeRulesTest {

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
        TypeRules<Thing, String> rules = new TypeRules<>();
        Arrow theirs = new Arrow(true);
        rules.refresh();
        check(rules.answerFor(theirs) == null && rules.isIdle(), "no rules answer nothing");
        rules.add(Arrow.class, () -> {
            onAsked++;
            return fight;
        }, arrow -> {
            arrowsAsked++;
            return arrow.theirs ? "fight" : null;
        });
        rules.add(Arrow.class, () -> always, arrow -> arrow.theirs ? "always" : null);
        rules.refresh();
        check(rules.answerFor(theirs) == null && arrowsAsked == 0, "a rule that is off is not asked");

        fight = true;
        check(rules.answerFor(theirs) == null, "turning on waits for the next refresh");
        rules.refresh();
        check(rules.answerFor(theirs) != null && rules.answerFor(new SpectralArrow()) != null, "a rule covers its type and what extends it");
        check(rules.answerFor(new Arrow(false)) == null, "one the rule does not pick stays");
        int before = arrowsAsked;
        check(rules.answerFor(new Enderman()) == null && rules.answerFor(new Enderman()) == null && arrowsAsked == before,
                "other types are not checked");
        before = onAsked;
        for (int i = 0; i < 100; i++) rules.answerFor(theirs);
        check(onAsked == before, "whether a rule is on is only looked at in a refresh");

        Arrow alsoTheirs = new Arrow(true);
        List<Thing> things = List.of(theirs, new Enderman(), new Arrow(false), alsoTheirs);
        Map<Thing, String> answers = rules.answersFor(things);
        check(answers.size() == 2 && "fight".equals(answers.get(theirs)) && "fight".equals(answers.get(alsoTheirs)),
                "asking about many keeps only the ones with an answer");
        before = arrowsAsked;
        for (int i = 0; i < 100; i++) answers.get(theirs);
        check(arrowsAsked == before, "kept answers do not ask the rules again");

        always = true;
        rules.refresh();
        check("fight".equals(rules.answerFor(theirs)), "the first rule with an answer wins");
        fight = false;
        rules.refresh();
        check("always".equals(rules.answerFor(theirs)), "another rule that is on still answers");
        always = false;
        rules.refresh();
        check(rules.answerFor(theirs) == null && rules.isIdle() && rules.answersFor(things).isEmpty(), "with every rule off there is no answer");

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
