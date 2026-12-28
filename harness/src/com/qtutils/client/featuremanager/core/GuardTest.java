package com.qtutils.client.featuremanager.core;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Checks that an error stops only the part of the mod it is in, is logged and is told once. No game code.
 */
public final class GuardTest {

    private static int checks;
    private static int failed;

    private GuardTest() {
    }

    private static void check(boolean ok, String what) {
        checks++;
        if (!ok) {
            failed++;
            System.out.println("FAIL " + what);
        }
    }

    private static RuntimeException error() {
        return new IllegalStateException("broken");
    }

    public static void main(String[] args) {
        List<String> logged = new ArrayList<>();
        Guard.logTo((name, error) -> logged.add(name + ": " + error.getMessage()));
        List<String> done = new ArrayList<>();

        Guard good = new Guard("Good");
        Guard bad = new Guard("Bad");
        good.run(() -> done.add("a"));
        check(done.size() == 1 && good.ask(1, () -> 2) == 2 && good.test(() -> true), "a working part answers itself");
        check(Guard.takeUntold().isEmpty(), "nothing to tell while all is well");

        bad.run(() -> {
            done.add("b");
            throw error();
        });
        check(bad.isStopped() && !good.isStopped(), "an error stops only its own part");
        check(logged.equals(List.of("Bad: broken")), "the error is logged");
        check(Guard.takeUntold().equals(List.of("Bad")), "the player is told");
        check(Guard.takeUntold().isEmpty(), "only once");

        bad.run(() -> done.add("c"));
        check(done.size() == 2, "a stopped part runs nothing");
        check(bad.ask(1, () -> 2) == 1 && !bad.test(() -> true), "and changes nothing");
        bad.attempt(() -> done.add("d"));
        check(done.size() == 3, "but it can still save");
        bad.attempt(() -> {
            throw error();
        });
        check(logged.size() == 2 && Guard.takeUntold().isEmpty(), "another error is logged and not told again");

        Guard asked = new Guard("Asked");
        check(asked.ask("same", () -> {
            throw error();
        }).equals("same") && asked.isStopped(), "an error in an answer gives the harmless one");
        Guard tested = new Guard("Tested");
        check(!tested.test(() -> {
            throw error();
        }) && tested.isStopped(), "an error in a yes or no question is a no");
        Guard missing = new Guard("Missing");
        missing.run(() -> {
            throw new NoClassDefFoundError("gone");
        });
        check(missing.isStopped(), "another mod's missing class is caught too");
        Guard.takeUntold();

        Guard rules = new Guard("Rules");
        BooleanSupplier on = rules.condition(() -> true);
        Predicate<String> hides = rules.predicate(text -> text.length() > 3);
        Function<String, Integer> color = rules.function(Integer::parseInt);
        check(on.getAsBoolean() && hides.test("long") && !hides.test("no") && color.apply("7") == 7, "guarded rules answer");
        check(color.apply("x") == null && rules.isStopped(), "a rule with an error has no answer");
        check(!on.getAsBoolean() && !hides.test("long") && color.apply("7") == null, "and the owner's other rules are off");

        List<String> heard = new ArrayList<>();
        Guard listener = new Guard("Listener");
        listener.<String>consumer(text -> {
            heard.add(text);
            if (text.equals("bad")) throw error();
        }).accept("ok");
        check(heard.size() == 1 && !listener.isStopped(), "a guarded subscriber hears");
        listener.stop(error());
        check(listener.isStopped() && Guard.takeUntold().equals(List.of("Rules", "Listener")), "stopped by an error caught elsewhere");

        System.out.println(checks + " checks, " + failed + " failed");
        if (failed > 0) System.exit(1);
    }
}
