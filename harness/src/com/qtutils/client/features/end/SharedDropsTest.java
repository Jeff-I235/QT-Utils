package com.qtutils.client.features.end;

import java.util.List;

//Checks for sharing rare drops
public final class SharedDropsTest {

    private static int checks;
    private static int failed;

    public static void main(String[] args) {
        SharedDrops drops = new SharedDrops(500);
        drops.lobbyChanged(1_000);
        check(!drops.hasNews(1_000) && drops.tell(1_000).isEmpty(), "nothing to tell at first");

        drops.found("tier_boost_core", 10_000);
        check(drops.hasNews(10_000), "a drop is news");
        List<SharedDrops.Own> told = drops.tell(12_000);
        check(told.size() == 1 && told.getFirst().item().equals("tier_boost_core") && told.getFirst().at() == 10_000, "it is told");
        check(!drops.hasNews(12_000), "only once is it news");
        check(drops.tell(40_000).equals(told), "it goes along again with the same number");
        drops.found("power_vii", 41_000);
        check(drops.tell(41_000).getLast().number() != told.getFirst().number(), "another one has another number");
        check(drops.tell(70_000).size() == 1 && drops.tell(101_000).isEmpty(), "each stops after a minute");
        for (int i = 0; i < 8; i++) drops.found("power_vii", 110_000);
        check(drops.tell(110_000).size() == 5, "no more than the server takes");

        drops.bossDied(200_000);
        check(!drops.hasNews(215_000) && drops.hasNews(216_000), "asks a while after a boss died");
        drops.tell(210_000);
        check(drops.hasNews(216_000), "a check-in before that does not count");
        drops.tell(216_000);
        check(!drops.hasNews(300_000), "asks once");

        check(drops.hear(7, 5_000, 300_000) && !drops.hear(7, 9_000, 304_000) && drops.hear(8, 0, 304_000), "each is shown once");
        drops.found("power_vii", 305_000);
        drops.bossDied(305_000);
        drops.lobbyChanged(306_000);
        check(!drops.hasNews(400_000) && drops.tell(306_000).isEmpty(), "a new lobby is told nothing of the old one");
        check(!drops.hear(9, 60_000, 310_000), "none from before joining");
        check(drops.hear(10, 2_000, 310_000), "one from after joining");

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
