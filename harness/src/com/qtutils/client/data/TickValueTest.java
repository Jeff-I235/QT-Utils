package com.qtutils.client.data;

import com.qtutils.client.features.sound.Voidstorm;
import com.qtutils.client.features.util.TpsMeter;

import java.time.Instant;
import java.util.List;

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
        presence();
        voidstorm();
        System.out.println(checks + " checks, " + failures + " failed");
        if (failures > 0) System.exit(1);
    }

    private static void voidstorm() {
        //The tab list said "in 28m" at 11:06 in a recording
        check(!storm("2026-12-26T11:06:00Z", "The End"), "before it");
        check(!storm("2026-12-26T11:34:30Z", "The End"), "just before it");
        check(storm("2026-12-26T11:35:00Z", "The End"), "from 35 past");
        check(storm("2026-12-26T11:54:59Z", "The End"), "for 20 minutes");
        check(!storm("2026-12-26T11:55:30Z", "The End"), "over");
        check(!storm("2026-12-26T12:40:00Z", "The End"), "the next weather is another one");
        check(!storm("2026-12-26T13:40:00Z", "The End"), "and the one after");
        check(storm("2026-12-26T14:40:00Z", "The End"), "the third is one again");
        check(storm("2026-12-26T23:40:00Z", "The End") && storm("2026-12-27T02:40:00Z", "The End"), "across midnight");
        check(!storm("2026-12-26T11:40:00Z", "Hub"), "not on another island");
        check(storm("2026-12-26T11:40:00Z", null), "without an area the time decides");
        //The tab list knows better than the clock
        long quiet = Instant.parse("2026-12-26T11:06:00Z").toEpochMilli();
        long stormy = Instant.parse("2026-12-26T11:40:00Z").toEpochMilli();
        check(Voidstorm.isActive(quiet, "The End", List.of("Gems: 0", "Voidstorm: for 4m 25s")), "going on");
        check(Voidstorm.isActive(quiet, "The End", List.of("Voidstorm: for 17s \u26C8")), "nearly over, with its icon");
        check(!Voidstorm.isActive(stormy, "The End", List.of(" Voidstorm: in 28m ")), "still to come");
        check(!Voidstorm.isActive(stormy, "The End", List.of("Wispfall: for 1m 30s")), "another weather");
        check(!Voidstorm.isActive(stormy, "The End", List.of("Wispfall: in 37m")), "another weather to come");
        check(Voidstorm.isActive(stormy, "The End", List.of("Protector: Disturbed")), "no weather in the tab list");
    }

    private static boolean storm(String time, String area) {
        return Voidstorm.isActive(Instant.parse(time).toEpochMilli(), area, List.of());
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

    private static void presence() {
        SkyBlockPresence presence = new SkyBlockPresence();
        check(!presence.isOnSkyBlock(), "not on SkyBlock at first");
        presence.update(true, true, 1_000);
        check(presence.isOnSkyBlock(), "the sidebar says SkyBlock");
        presence.update(false, false, 15_999);
        check(presence.isOnSkyBlock(), "still so while the next lobby loads");
        presence.update(false, false, 16_000);
        check(!presence.isOnSkyBlock(), "but not for long");
        presence.update(true, true, 17_000);
        presence.update(true, false, 17_050);
        check(!presence.isOnSkyBlock(), "another game's sidebar counts at once");
        presence.update(false, false, 17_100);
        check(!presence.isOnSkyBlock(), "and stays the answer");
    }

    private static void check(boolean passed, String what) {
        checks++;
        if (passed) return;
        failures++;
        System.out.println("FAILED: " + what);
    }
}
