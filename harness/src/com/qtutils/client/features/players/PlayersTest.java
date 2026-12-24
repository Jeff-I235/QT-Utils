package com.qtutils.client.features.players;

import com.qtutils.client.server.Backoff;

import java.util.ArrayList;
import java.util.List;

/**
 * Checks reading player names from the tab list, what is remembered about players, when the mod
 * checks in and how long it waits after a failure.
 */
public final class PlayersTest {

    private static int passed;
    private static int failed;

    private PlayersTest() {
    }

    public static void main(String[] args) {
        rows();
        known();
        timer();
        backoff();
        System.out.println((passed + failed) + " checks, " + failed + " failed");
        if (failed > 0) System.exit(1);
    }

    private static void rows() {
        check("plain", "JeffQT".equals(name("[508] JeffQT")));
        check("emblem", "Some_Name1".equals(name("[12] Some_Name1 \u2672")));
        check("rank", "Famous".equals(name("[300] [YOUTUBE] Famous \u0b9c")));
        check("space before", "Abc".equals(name(" [1] Abc")));
        PlayerRow.Found found = PlayerRow.find("[508] JeffQT \u2672");
        check("place in the row", "[508] JeffQT \u2672".substring(found.start(), found.end()).equals("JeffQT"));
        for (String other : new String[]{"SB Level: [508] 65/100 XP", "Area: The End", "Players (24)", "", "Server: mini2DT",
                "collin232: 495.2k\u2764", "[508]", "[Lvl 100] Bee", "[5] name-with-dash", "[5] ThisNameIsTooLong17"}) {
            check("not a player: " + other, PlayerRow.find(other) == null);
        }
    }

    private static void known() {
        KnownPlayers known = new KnownPlayers();
        List<String> lobby = List.of("Amy", "Ben");
        check("nobody known", known.hasUnknown(lobby, 0) && known.toAsk(lobby, 0).equals(lobby));
        check("empty lobby", !known.hasUnknown(List.of(), 0) && known.toAsk(List.of(), 0).isEmpty());
        known.answered(lobby, List.of("BEN"), 0);
        check("online, any case", known.isOnline("ben", 1) && !known.isOnline("Amy", 1) && !known.isOnline("Cat", 1));
        check("not asked twice", !known.hasUnknown(lobby, 1) && known.toAsk(lobby, 109_999).isEmpty());
        check("asked again with the regular check-in", known.toAsk(lobby, 110_000).equals(lobby) && !known.hasUnknown(lobby, 110_000));
        check("only the new one", known.toAsk(List.of("Amy", "Cat"), 1).equals(List.of("Cat")));
        check("still counts", known.isOnline("Ben", 299_999));
        check("forgotten", !known.isOnline("Ben", 300_000) && known.hasUnknown(lobby, 300_000));
        known.answered(List.of("Ben"), List.of(), 10);
        check("went offline", !known.isOnline("Ben", 11));
        List<String> crowd = new ArrayList<>();
        for (int i = 0; i < 150; i++) crowd.add("P" + i);
        check("at most 100", known.toAsk(crowd, 20).size() == 100);
        known.answered(crowd.subList(0, 100), List.of(), 20);
        check("then the rest", known.toAsk(crowd, 21).equals(crowd.subList(100, 150)));
    }

    private static void timer() {
        CheckInTimer timer = new CheckInTimer();
        timer.lobbyChanged(0);
        check("waits for the tab list", !timer.shouldLook(1_999));
        check("then looks", timer.shouldLook(2_000) && timer.isDue(2_000, false));
        check("once a second", !timer.shouldLook(2_999) && timer.shouldLook(3_000));
        timer.checkedIn(3_000);
        timer.lobbyChanged(4_000);
        check("a hop waits 10 seconds", !timer.shouldLook(12_999) && timer.shouldLook(13_000));
        check("nobody new, nothing sent", !timer.isDue(13_000, false) && timer.isDue(13_000, true));
        timer.checkedIn(13_000);
        check("newcomers wait 30 seconds", !timer.shouldLook(42_999) && timer.shouldLook(43_000) && timer.isDue(43_000, true));
        check("regular", !timer.isDue(132_999, false) && timer.isDue(133_000, false));
        CheckInTimer late = new CheckInTimer();
        check("works far below zero", late.shouldLook(-9_000_000_000L) && late.isDue(-9_000_000_000L, false));
    }

    private static void backoff() {
        Backoff backoff = new Backoff(1_000, 3);
        check("starts working", backoff.isWorking());
        check("grows, then stays", backoff.failed() == 1_000 && backoff.failed() == 2_000 && backoff.failed() == 3_000 && backoff.failed() == 3_000);
        check("failing", !backoff.isWorking());
        backoff.succeeded();
        check("starts over", backoff.isWorking() && backoff.failed() == 1_000);
    }

    private static String name(String row) {
        PlayerRow.Found found = PlayerRow.find(row);
        return found == null ? null : found.name();
    }

    private static void check(String name, boolean ok) {
        if (ok) passed++;
        else {
            failed++;
            System.out.println("FAILED: " + name);
        }
    }
}
