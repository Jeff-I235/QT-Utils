package com.qtutils.client.data;

//Checks that a value is read once per tick and only when asked for
public final class TickValueTest {

    private static int checks;
    private static int failures;
    private static int reads;

    public static void main(String[] args) {
        TickValue<Integer> value = new TickValue<>(() -> ++reads);
        check(reads == 0, "nothing is read until asked");
        check(value.get() == 1 && value.get() == 1 && reads == 1, "one read however often it is asked");
        value.expire();
        check(reads == 1, "expiring does not read");
        check(value.get() == 2 && reads == 2, "the next request reads again");
        TickValue<String> empty = new TickValue<>(() -> {
            reads++;
            return null;
        });
        empty.get();
        empty.get();
        check(reads == 3, "a missing value is remembered too");
        System.out.println(checks + " checks, " + failures + " failed");
        if (failures > 0) System.exit(1);
    }

    private static void check(boolean passed, String what) {
        checks++;
        if (passed) return;
        failures++;
        System.out.println("FAILED: " + what);
    }
}
