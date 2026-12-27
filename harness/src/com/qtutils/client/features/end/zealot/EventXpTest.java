package com.qtutils.client.features.end.zealot;

//Checks reading the skill XP boost from the messages of joining SkyBlock
public final class EventXpTest {

    private static int passed;
    private static int failed;

    public static void main(String[] args) {
        EventXpWatcher watcher = new EventXpWatcher();
        check("nothing before a join", watcher.poll(1_000) == EventXpWatcher.PENDING);

        watcher.onChat("Welcome to Hypixel SkyBlock!", 10_000, false);
        watcher.onChat("BONUS! Temporarily earn 30% more skill experience!", 10_010, false);
        check("waits for all messages", watcher.poll(11_000) == EventXpWatcher.PENDING);
        check("a bonus", watcher.poll(15_000) == 30);
        check("only once for a join", watcher.poll(16_000) == EventXpWatcher.PENDING);

        watcher.onChat("Welcome to Hypixel SkyBlock!", 20_000, false);
        watcher.onChat("HOLIDAYS! Temporarily earn 25% more skill AND dungeon experience!", 20_010, false);
        check("a holiday", watcher.poll(25_000) == 25);

        watcher.onChat("Welcome to Hypixel SkyBlock!", 30_000, false);
        watcher.onChat("Latest update: SkyBlock v0.24", 30_010, false);
        check("no boost", watcher.poll(35_000) == 0);

        watcher.onChat("[461] [MVP+] JeffQT: 50% more skill xp for all", 50_000, false);
        check("a player's message", watcher.poll(60_000) == EventXpWatcher.PENDING);

        //Two joins with the tracker off, so nothing asked in between
        watcher.onChat("Welcome to Hypixel SkyBlock!", 70_000, false);
        watcher.onChat("BONUS! Temporarily earn 30% more skill experience!", 70_010, false);
        watcher.onChat("Welcome to Hypixel SkyBlock!", 900_000, false);
        check("the last join counts", watcher.poll(906_000) == 0);

        System.out.println((passed + failed) + " checks, " + failed + " failed");
        if (failed > 0) System.exit(1);
    }

    private static void check(String name, boolean ok) {
        if (ok) passed++;
        else {
            failed++;
            System.out.println("FAILED: " + name);
        }
    }
}
