package com.qtutils.client.data;

import com.qtutils.client.features.util.TpsMeter;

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
        tps();
        System.out.println(checks + " checks, " + failures + " failed");
        if (failures > 0) System.exit(1);
    }

    private static void tps() {
        long second = 1_000_000_000L;
        TpsMeter meter = new TpsMeter();
        meter.onSync(100, 0);
        check(meter.tps(0) < 0, "one update is not enough");
        meter.onSync(120, second);
        check(meter.tps(second) == 20.0, "20 ticks in a second is full speed");
        meter.onSync(140, 3 * second);
        check(Math.abs(meter.tps(3 * second) - 40.0 / 3) < 0.001, "a slow server reads lower");
        check(meter.tps(8 * second) == 5.0, "silence counts against it");
        meter.onSync(5_000, 9 * second);
        check(meter.tps(9 * second) < 0, "another server starts again");
        meter.onSync(5_020, 9 * second + second / 2);
        check(meter.tps(9 * second + second / 2) == 20.0, "never more than 20");
    }

    private static void check(boolean passed, String what) {
        checks++;
        if (passed) return;
        failures++;
        System.out.println("FAILED: " + what);
    }
}
