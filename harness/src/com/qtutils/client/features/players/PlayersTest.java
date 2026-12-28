package com.qtutils.client.features.players;

import com.qtutils.client.server.Backoff;

import java.util.List;
import java.util.Map;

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
        lobby();
        looks();
        timer();
        backoff();
        glow();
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
        PlayerRow.Tag tag = PlayerRow.findTag("[508] JeffQT QT \u2672");
        check("tag", tag != null && tag.name().equals("JeffQT") && tag.nameEnd() == 12 && tag.end() == 15);
        check("tag without a level", "JeffQT".equals(PlayerRow.findTag("JeffQT QT").name()));
        check("tag with a bare level", "JeffQT".equals(PlayerRow.findTag("508 JeffQT QT").name()));
        check("tag behind a rank", "Famous".equals(PlayerRow.findTag("[300] [YOUTUBE] Famous QT").name()));
        check("tag of a player called QT", "QT".equals(PlayerRow.findTag("[5] QT QT").name()));
        for (String other : new String[]{"[508] JeffQT", "[5] QT", "JeffQT QTs", "Area: The End", ""}) {
            check("no tag: " + other, PlayerRow.findTag(other) == null);
        }
        check("a standard color stays", StandardColor.nearest(0xFFAA00) == 0xFFAA00);
        check("another becomes the closest", StandardColor.nearest(0x4300FF) == 0x5555FF);
        check("the alpha is ignored", StandardColor.nearest(0xFFFE0101) == StandardColor.nearest(0xFE0101));
    }

    private static void known() {
        KnownPlayers known = new KnownPlayers();
        List<String> lobby = List.of("Amy", "Ben");
        PlayerLook look = new PlayerLook(0x4300FF, 0xFFFFFF, true, 100);
        check("a rainbow and a fade move", look.moves() && new PlayerLook(1, 2, false, 100).moves()
                && new PlayerLook(1, 1, true, 100).moves());
        check("one color stays still", !new PlayerLook(1, 1, false, 100).moves() && !PlayerLook.UNKNOWN.moves());
        check("nobody known", known.lookOf("Ben", 0) == null && !known.hasNewcomer(0));
        known.look(lobby, 0);
        check("the server may not know them yet", !known.hasNewcomer(4_999) && known.hasNewcomer(5_000));
        known.checkedIn(1_000);
        known.answered(Map.of("BEN", look), 1_000);
        check("online, any case", look.equals(known.lookOf("ben", 1_001)) && known.lookOf("Amy", 1_001) == null);
        check("asked again for those who came along", known.hasNewcomer(26_000));
        known.checkedIn(26_000);
        check("once", !known.hasNewcomer(90_000));
        known.look(List.of("Amy", "Ben", "Cat"), 90_000);
        check("a newcomer", !known.hasNewcomer(94_999) && known.hasNewcomer(95_000));
        known.look(lobby, 95_000);
        check("gone again", !known.hasNewcomer(200_000));
        known.look(List.of("Ben"), 200_000);
        known.look(List.of("AMY", "Ben"), 201_000);
        check("someone who comes back is new", known.hasNewcomer(206_000));
        check("still counts", known.lookOf("Ben", 300_999) != null);
        check("forgotten", known.lookOf("Ben", 301_000) == null);
        known.answered(Map.of("Ben", look), 301_000);
        known.lobbyChanged();
        check("kept into the next lobby", known.lookOf("Ben", 302_000) != null && !known.hasNewcomer(400_000));
        known.answered(Map.of(), 303_000);
        check("went offline", known.lookOf("Ben", 303_001) == null);
    }

    private static void lobby() {
        check("lobby", "mini22CN".equals(LobbyId.find(List.of("Area: The End", "Server: mini22CN", "Gems: 0"))));
        check("spaces", "mini2DT".equals(LobbyId.find(List.of(" Server:  mini2DT "))));
        for (String row : new String[]{"Server:", "Server: a b", "Server: x", "My Server: mini2DT", "[5] Server", ""}) {
            check("not a lobby: " + row, LobbyId.find(List.of(row)) == null);
        }
    }

    private static void looks() {
        PlayerLook look = new PlayerLook(0x0043FF, 0xAB, true, 50);
        check("sent and read back", PlayerLook.of(PlayerLook.hex(look.rgb()), PlayerLook.hex(look.secondary()), true, 50).equals(look));
        check("black is a color", !PlayerLook.of("#000000", null, false, 100).isUnknown());
        check("the speed has limits", PlayerLook.of("#000000", null, true, 9_999).speed() == 200 && PlayerLook.of("#000000", null, true, -5).speed() == 10);
        check("no color", PlayerLook.UNKNOWN.isUnknown());
        for (String bad : new String[]{null, "", "4300FF", "#4300F", "#4300FFF", "#43 0FF"}) {
            check("unreadable: " + bad, PlayerLook.of(bad, "#FFFFFF", true, 100) == PlayerLook.UNKNOWN
                    && PlayerLook.of("#123456", bad, true, 100).secondary() == 0x123456);
        }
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
        check("a new lobby is always due", timer.isDue(13_000, false));
        timer.checkedIn(13_000);
        check("newcomers wait 25 seconds", !timer.shouldLook(37_999) && timer.shouldLook(38_000) && timer.isDue(38_000, true));
        check("nothing new, nothing sent", !timer.isDue(38_000, false));
        check("regular", !timer.isDue(132_999, false) && timer.isDue(133_000, false));
        timer.checkedIn(133_000);
        timer.hurry();
        check("news waits 10 seconds", !timer.shouldLook(142_999) && timer.shouldLook(143_000) && timer.isDue(143_000, false));
        CheckInTimer late = new CheckInTimer();
        check("works far below zero", late.shouldLook(-9_000_000_000L) && late.isDue(-9_000_000_000L, false));
    }

    private static void glow() {
        var choice = PlayerGlow.setting("");
        check("everyone glows at first", PlayerGlow.includes(choice.getValue(), true) && PlayerGlow.includes(choice.getValue(), false));
        choice.select(0);
        check("none", "None".equals(choice.label()) && PlayerGlow.isOff(choice.getValue())
                && !PlayerGlow.includes(choice.getValue(), true) && !PlayerGlow.includes(choice.getValue(), false));
        choice.select(2);
        check("everyone but me", !PlayerGlow.includes(choice.getValue(), true) && PlayerGlow.includes(choice.getValue(), false));
        choice.select(3);
        check("only me", !PlayerGlow.isOff(choice.getValue()) && PlayerGlow.includes(choice.getValue(), true)
                && !PlayerGlow.includes(choice.getValue(), false));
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
