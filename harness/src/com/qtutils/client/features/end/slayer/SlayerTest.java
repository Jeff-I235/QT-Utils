package com.qtutils.client.features.end.slayer;

import com.qtutils.client.features.end.boss.BossHealth;
import com.qtutils.client.features.end.boss.BossText;
import com.qtutils.client.features.end.slayer.GlyphWatch.State;
import com.qtutils.client.features.end.slayer.VoidgloomFight.Laser;

/**
 * Checks how a Voidgloom Seraph's tags are read and how its shield, laser and glyphs are followed.
 * The times are those of recorded fights.
 */
public final class SlayerTest {

    private static int checks;
    private static int failures;

    private SlayerTest() {
    }

    private static void laserEnd() {
        VoidgloomFight fight = new VoidgloomFight();
        fight.update(0, 0.9, -1, false);
        check("no laser to end", 0L, fight.laserEndTicks());
        fight.update(10, 0.8, -1, true);
        check("the whole laser", 166L, fight.laserEndTicks());
        fight.update(48, 0.8, -1, true);
        check("counts on when the beams start", 128L, fight.laserEndTicks());
        check("the same as the beams then", fight.laserTicksLeft(), fight.laserEndTicks());
        check("tier 4 health", true, VoidgloomFight.isBossHealth(210_000_000));
        check("and while Derpy is mayor", true, VoidgloomFight.isBossHealth(420_000_000));
        for (double health : new double[]{15_000_000, 30_000_000, 60_000_000}) {
            check("a miniboss's health", false, VoidgloomFight.isBossHealth(health));
        }
    }

    private static void beams() {
        check("on another boss", true, VoidgloomFight.isOthersBeam(0.05, 15));
        check("on the own boss", false, VoidgloomFight.isOthersBeam(15, 0.05));
        check("the bosses stand together", false, VoidgloomFight.isOthersBeam(0.05, 2));
        check("on neither", false, VoidgloomFight.isOthersBeam(7, 15));
        check("no other boss", false, VoidgloomFight.isOthersBeam(Double.MAX_VALUE, 15));
    }

    private static com.qtutils.client.features.util.ItemSnapshot board(String amount) {
        //From a recording
        return new com.qtutils.client.features.util.ItemSnapshot("Slayer Leaderboards", amount.startsWith("L") ? java.util.List.of(amount)
                : java.util.List.of("Ultimate bragging rights", "", "Revenant Horror: 6,718,305 (Top 0.15%)", "Voidgloom Seraph: " + amount,
                "Inferno Demonlord: 400,003 (Top 7.42%)"), "", "", 0);
    }

    private static void level() {
        SlayerLevel level = new SlayerLevel(Slayer.ENDERMAN);
        check("nothing known", false, level.isKnown());
        check("another slayer", false, level.onChat("Zombie Slayer LVL 7 - Next LVL in 12,500 XP!", 4));
        level.onChat("Enderman Slayer LVL 8 - Next LVL in 437,500 XP!", 4);
        check("level 8", "Lvl 8 562k / 1m", level.levelText() + " " + level.xpText());
        level.onChat("RNG Meter - 1,000 Stored XP", 4);
        check("the meter changes nothing there", "562k / 1m", level.xpText());
        level.onChat("Enderman Slayer LVL 6 - Next LVL in 18,000 XP!", 4);
        check("level 6", "82k / 100k", level.xpText());
        level.onChat("Enderman Slayer LVL 0 - Next LVL in 5 XP!", 1);
        check("level 0", "Lvl 0 5 / 10", level.levelText() + " " + level.xpText());
        level.onChat("Enderman Slayer LVL 8 - Next LVL in 100 XP!", 4);
        check("not rounded up", "999k / 1m", level.xpText());
        level.onChat("Enderman Slayer LVL 9 - LVL MAXED OUT!", 4);
        check("reaching level 9", "Lvl 9 1m", level.levelText() + " " + level.xpText());

        SlayerLevel maxed = new SlayerLevel(Slayer.ENDERMAN);
        maxed.onChat("Enderman Slayer LVL 9 - LVL MAXED OUT!", 4);
        check("level 9 without an amount", "Lvl 9", (maxed.levelText() + " " + maxed.xpText()).trim());
        maxed.onChat("RNG Meter - 609,475 Stored XP", 4);
        maxed.onMenu(java.util.List.of(board("1,339,500 (Top 0.5%)")));
        maxed.onChat("Enderman Slayer LVL 9 - LVL MAXED OUT!", 4);
        maxed.onChat("RNG Meter - 609,975 Stored XP", 4);
        check("a tier 4 adds 500", "1.34m", maxed.xpText());
        maxed.onMenu(java.util.List.of(board("1,339,000 (Top 0.5%)")));
        maxed.onChat("Enderman Slayer LVL 9 - LVL MAXED OUT!", 4);
        maxed.onChat("RNG Meter - 610,725 Stored XP", 4);
        check("an event adds what the meter says, 750", "1.33m", maxed.xpText());
        java.util.Properties saved = new java.util.Properties();
        maxed.save(saved);
        check("exactly", "1339750", saved.getProperty("slayer_xp"));
        maxed.onChat("Enderman Slayer LVL 9 - LVL MAXED OUT!", 3);
        maxed.onChat("RNG Meter - 700,000 Stored XP", 3);
        maxed.save(saved);
        check("a big jump counts as one quest", "1339850", saved.getProperty("slayer_xp"));
        maxed.onChat("RNG Meter - 700,100 Stored XP", 3);
        maxed.save(saved);
        check("a meter line without a quest", "1339850", saved.getProperty("slayer_xp"));
        SlayerLevel loaded = new SlayerLevel(Slayer.ENDERMAN);
        loaded.load(saved);
        check("saved", "Lvl 9 1.33m", loaded.levelText() + " " + loaded.xpText());
        loaded.load(new java.util.Properties());
        check("nothing saved", false, loaded.isKnown());

        check("a round amount", "10k", SlayerLevel.shorten(10_000));
        check("an amount with a decimal", "1.5k", SlayerLevel.shorten(1_500));
        check("a round small amount", "5k", SlayerLevel.shorten(5_000));
        check("ten million", "10m", SlayerLevel.shorten(10_000_000));

        SlayerLevel menu = new SlayerLevel(Slayer.ENDERMAN);
        var rewards = new com.qtutils.client.features.util.ItemSnapshot("Boss Leveling Rewards", java.util.List.of("Enderman Slayer LVL", "",
                "1. Kill boss to get XP", "Current LVL: 9", "Reached max level!"), "", "", 0);
        check("the menu", true, menu.onMenu(java.util.List.of(rewards)));
        check("says the level", "Lvl 9", menu.levelText());
        check("which is known then", false, menu.onMenu(java.util.List.of(rewards)));
        check("still loading", false, menu.onMenu(java.util.List.of(board("Loading..."))));
        menu.onMenu(java.util.List.of(board("1,058,500 (Top 1.03%)")));
        check("the leaderboard", "Lvl 9 1.05m", menu.levelText() + " " + menu.xpText());
        for (int quest = 0; quest < 4; quest++) menu.onChat("Enderman Slayer LVL 9 - LVL MAXED OUT!", 4);
        menu.onMenu(java.util.List.of(board("1,058,500 (Top 1.03%)")));
        check("still the old amount", "1.06m", menu.xpText());
        menu.onMenu(java.util.List.of(board("1,059,500 (Top 1.03%)")));
        check("newer, but still behind", "1.06m", menu.xpText());
        menu.onMenu(java.util.List.of(board("1,116,300 (Top 0.85%)")));
        check("quests on another computer", "1.11m", menu.xpText());
        menu.onMenu(java.util.List.of(board("82,400 (Top 12.5%)")));
        check("another profile", "Lvl 6 82k / 100k", menu.levelText() + " " + menu.xpText());
        SlayerLevel reached = new SlayerLevel(Slayer.ENDERMAN);
        reached.onMenu(java.util.List.of(rewards, board("999,900 (Top 1.1%)")));
        check("an amount from before the level", "Lvl 9", (reached.levelText() + " " + reached.xpText()).trim());
    }

    private static String shown(SlayerLevels levels) {
        return (levels.current().levelText() + " " + levels.current().xpText()).trim();
    }

    private static void levels() {
        SlayerLevels levels = new SlayerLevels();
        check("no quest", false, levels.hasQuest());
        levels.onMenu(java.util.List.of(board("1,116,300 (Top 0.85%)")));
        check("Enderman before any quest", "Lvl 9 1.11m", shown(levels));
        check("a new slayer", true, levels.onSidebar(java.util.List.of("Purse: 98,090", "Slayer Quest", "Revenant Horror V", "(440/2.4k) Combat XP")));
        check("on a quest", true, levels.hasQuest());
        check("not an Enderman quest", false, levels.hasQuest(Slayer.ENDERMAN));
        check("the leaderboard had every slayer", "Lvl 9 6.71m", shown(levels));
        levels.onChat("Zombie Slayer LVL 9 - LVL MAXED OUT!");
        java.util.Properties saved = new java.util.Properties();
        levels.save(saved);
        check("a tier 5 gives 1,500", "6719805", saved.getProperty("slayer_xp_zombie"));
        check("the others stay", "1116300", saved.getProperty("slayer_xp"));
        levels.onSidebar(java.util.List.of("Slayer Quest", "Inferno Demonlord IV"));
        check("exactly level 8", "Lvl 8 400k / 1m", shown(levels));
        levels.onChat("Blaze Slayer LVL 8 - Next LVL in 599,497 XP!");
        check("and one quest on", "Lvl 8 400k / 1m", shown(levels));
        levels.onSidebar(java.util.List.of("Slayer Quest", "Tarantula Broodfather II"));
        check("not on the test's leaderboard", false, levels.current().isKnown());
        levels.onChat("Spider Slayer LVL 1 - Next LVL in 5 XP!");
        check("a Spider level needs less", "Lvl 1 10 / 15", shown(levels));
        levels.onSidebar(java.util.List.of("Slayer Quest", "Riftstalker Bloodfiend III"));
        levels.onChat("Vampire Slayer LVL 4 - Next LVL in 400 XP!");
        check("a Vampire's last level is 5", "Lvl 4 2k / 2.4k", shown(levels));
        check("the same slayer", false, levels.onSidebar(java.util.List.of("Slayer Quest", "Riftstalker Bloodfiend IV")));
        levels.save(saved);

        levels.onSidebar(java.util.List.of("Purse: 98,090"));
        levels.tick();
        check("between two quests", true, levels.hasQuest());
        check("the slayer stays", "Lvl 4 2k / 2.4k", shown(levels));
        for (int tick = 0; tick < SlayerLevels.LINGER_TICKS; tick++) levels.tick();
        check("no quest anymore", false, levels.hasQuest());
        levels.onSidebar(java.util.List.of("Voidgloom Seraph IV"));
        check("a boss name alone is no quest", false, levels.hasQuest());
        levels.onSidebar(java.util.List.of("Slayer Quest", "Voidgloom Seraph IV", "Slay the boss!"));
        check("an Enderman quest", true, levels.hasQuest(Slayer.ENDERMAN));

        SlayerLevels loaded = new SlayerLevels();
        loaded.load(saved);
        check("the last slayer is saved", "Lvl 4 2k / 2.4k", shown(loaded));
        check("a quest is not", false, loaded.hasQuest());
    }

    private static void damage() {
        DamageWatch watch = new DamageWatch();
        check("no boss", false, watch.mayHide(true));
        watch.update(7, 1000, 1, -1, false);
        check("a new boss", true, watch.mayHide(true));
        watch.update(7, 1099, 1, -1, false);
        check("just before 5 s", true, watch.mayHide(true));
        watch.update(7, 1100, 1, -1, false);
        check("5 s without damage", false, watch.mayHide(true));
        watch.update(7, 1101, 0.5, -1, false);
        check("trusted again once it is hurt", true, watch.mayHide(true));
        watch.update(8, 1102, 1, 100, false);
        check("the next boss is", true, watch.mayHide(true));
        watch.update(8, 1190, 1, 99, false);
        watch.update(8, 1280, 1, 99, false);
        check("a shield hit is damage", true, watch.mayHide(true));
        watch.update(8, 1285, 0.9, -1, false);
        watch.update(8, 1380, 0.95, -1, false);
        check("less health is damage", true, watch.mayHide(true));
        watch.update(8, 1385, 0.96, 60, false);
        check("healing and a new shield are not", false, watch.mayHide(true));
        DamageWatch when = new DamageWatch();
        when.expect(false, false, 0);
        check("no boss of your own hides others", true, when.mayHide(false));
        when.expect(true, false, 1000);
        check("yours is about to be found", true, when.mayHide(false));
        when.update(7, 1017, 1, -1, false);
        when.expect(true, true, 1017);
        check("found", true, when.mayHide(true));
        when.update(7, 1117, 1, -1, false);
        when.expect(true, true, 1117);
        check("no damage in the first 5 seconds shows them", false, when.mayHide(true));
        when.expect(true, false, 1120);
        check("also while yours is out of sight", false, when.mayHide(false));
        when.update(7, 1130, 0.5, -1, false);
        when.expect(true, true, 1130);
        check("damage after that hides them again", true, when.mayHide(true));
        when.update(7, 1240, 0.5, -1, false);
        when.expect(true, true, 1240);
        check("until it stops again", false, when.mayHide(true));
        when.expect(false, false, 1250);
        check("or yours is gone", true, when.mayHide(false));
        when.expect(true, false, 2000);
        when.expect(true, false, 2099);
        check("not found yet", true, when.mayHide(false));
        when.expect(true, false, 2100);
        check("never found shows them", false, when.mayHide(false));
        when.update(8, 2110, 1, -1, false);
        when.expect(true, true, 2110);
        check("until it is found", true, when.mayHide(true));
        when.reset();
        check("another lobby", true, when.mayHide(false));

        DamageWatch laser = new DamageWatch();
        laser.update(9, 0, 0.8, -1, false);
        for (int tick = 38; tick < 166; tick++) laser.update(9, tick, 0.8, -1, true);
        laser.update(9, 260, 0.8, -1, false);
        check("the beams do not count", true, laser.mayHide(true));
        laser.update(9, 265, 0.8, -1, false);
        check("5 s after them do", false, laser.mayHide(true));
        laser.update(9, 300, 0.8, -1, true);
        check("beams alone do not hide them again", false, laser.mayHide(true));
        //From a recording: 16.8 seconds before the first hit on a tier 3 boss
        laser.update(10, 0, 1, 60, false);
        laser.update(10, 330, 1, 60, false);
        check("a late start", false, laser.mayHide(true));
        laser.update(10, 336, 1, 56, false);
        check("hides them from the first hit", true, laser.mayHide(true));
        laser.reset();
        laser.update(9, 0, 1, -1, false);
        check("the same id in another lobby", true, laser.mayHide(true));
    }

    private static void check(String what, Object expected, Object actual) {
        checks++;
        if (expected == null ? actual == null : expected.equals(actual)) return;
        failures++;
        System.out.println("FAIL " + what + ": expected " + expected + ", got " + actual);
    }

    private static void bests() {
        KillBests bests = new KillBests();
        check("no best yet", -1.0, bests.best(4));
        check("the first kill beats nothing", new KillBests.Outcome(false, -1), bests.record(4, 30.3));
        check("but sets the best", 30.3, bests.best(4));
        check("faster beats it", new KillBests.Outcome(true, 30.3), bests.record(4, 25.8));
        check("slower does not", new KillBests.Outcome(false, 25.8), bests.record(4, 26.7));
        check("the same as shown does not", new KillBests.Outcome(false, 25.8), bests.record(4, 25.76));
        check("the best stays", 25.8, bests.best(4));
        check("each tier has its own", new KillBests.Outcome(false, -1), bests.record(3, 9.95));
        check("an unknown tier counts nothing", new KillBests.Outcome(false, -1), bests.record(0, 5));
        java.util.Properties saved = new java.util.Properties();
        bests.save(saved);
        KillBests loaded = new KillBests();
        loaded.load(saved);
        check("saved and loaded", 25.8, loaded.best(4));
        check("saved without a best", -1.0, loaded.best(1));
        saved.setProperty("best_tier_4", "broken");
        loaded.load(saved);
        check("a broken value is no best", -1.0, loaded.best(4));
        check("text", "25.8s", KillBests.text(25.75));
    }

    private static void tracker() {
        check("an item by its id", SeraphDrop.NULL_ATOM, SeraphDrop.of("NULL_ATOM", ""));
        check("a book by its enchantment", SeraphDrop.BIG_BRAIN, SeraphDrop.of("ENCHANTED_BOOK", "big_brain"));
        check("another book", null, SeraphDrop.of("ENCHANTED_BOOK", "dragon_hunter"));
        check("a rune by its kind", SeraphDrop.ENDERSNAKE_RUNE, SeraphDrop.of("RUNE", "ENDERSNAKE"));
        check("another rune", null, SeraphDrop.of("RUNE", "GOLDEN"));
        check("something else", null, SeraphDrop.of("ENDER_PEARL", ""));
        check("tier 1 has no atoms", false, SeraphDrop.NULL_ATOM.dropsIn(1));
        check("tier 3 has", true, SeraphDrop.NULL_ATOM.dropsIn(3));

        SeraphTally tally = new SeraphTally();
        tally.add(SeraphDrop.NULL_SPHERE, 5);
        check("a drop before any kill counts nothing", 0, tally.lastTier());
        check("no average yet", -1.0, tally.averageSeconds(4));
        tally.recordKill(4, 30);
        tally.add(SeraphDrop.NULL_SPHERE, 64);
        tally.add(SeraphDrop.NULL_SPHERE, 12);
        tally.recordKill(4, 20);
        tally.add(SeraphDrop.NULL_SPHERE, 58);
        tally.add(SeraphDrop.NULL_ATOM, 1);
        tally.recordKill(4, -1);
        tally.recordKill(4, 25);
        tally.recordKill(3, 9.5);
        check("kills of a tier", 4L, tally.kills(4));
        check("the last tier", 3, tally.lastTier());
        check("a kill with no time is left out of the average", 25.0, tally.averageSeconds(4));
        check("every item counts", 134L, tally.count(4, SeraphDrop.NULL_SPHERE));
        check("a split stack is one drop", 50.0, tally.dropRate(4, SeraphDrop.NULL_SPHERE));
        check("a rare one", 25.0, tally.dropRate(4, SeraphDrop.NULL_ATOM));
        check("tiers are apart", 0L, tally.count(3, SeraphDrop.NULL_SPHERE));
        tally.recordKill(0, 10);
        check("an unknown tier counts nothing", 3, tally.lastTier());

        java.util.Properties saved = new java.util.Properties();
        tally.save(saved);
        long spheres = tally.count(3, SeraphDrop.NULL_SPHERE);
        long threes = tally.kills(3);
        tally.recordKill(0, 12);
        tally.add(SeraphDrop.NULL_SPHERE, 40);
        check("a boss of an unknown tier counts nothing", threes, tally.kills(3));
        check("nor do its drops", spheres, tally.count(3, SeraphDrop.NULL_SPHERE));
        SeraphTally loaded = new SeraphTally();
        loaded.load(saved);
        check("kills saved", 4L, loaded.kills(4));
        check("average saved", 25.0, loaded.averageSeconds(4));
        check("rate saved", 25.0, loaded.dropRate(4, SeraphDrop.NULL_ATOM));
        check("last tier saved", 3, loaded.lastTier());
        loaded.reset();
        check("reset", 0L, loaded.kills(4) + loaded.count(4, SeraphDrop.NULL_SPHERE) + loaded.lastTier());
    }

    private static void follow() {
        SeraphFollow follow = new SeraphFollow();
        check("nothing to follow", SeraphFollow.Event.NONE, follow.onTick(false, 0, -1, false));
        check("no search without a boss", false, follow.wantsSearch(false, false));
        check("searches for one", true, follow.wantsSearch(true, false));
        follow.found(7, 100);
        check("followed", SeraphFollow.Event.NONE, follow.onTick(true, 4, 239, false));
        check("its tier", 4, follow.tier());
        check("no search while it is in sight", false, follow.wantsSearch(true, true));
        for (int i = 0; i < SeraphFollow.UNSEEN_TICKS; i++) follow.onTick(false, 0, -1, false);
        check("still the boss after 5 s out of sight", 7, follow.bossId());
        follow.onTick(false, 0, -1, false);
        check("then let go", 0, follow.bossId());
        follow.found(7, 400);
        check("a minute left", SeraphFollow.Event.MINUTE_LEFT, follow.onTick(true, 4, 58, false));
        check("said once", SeraphFollow.Event.NONE, follow.onTick(true, 4, 57, false));
        check("killed", SeraphFollow.Event.KILLED, follow.onTick(true, 4, 50, true));
        check("the time from when it was first found", 30.0, follow.seconds(700));
        check("killed once", SeraphFollow.Event.NONE, follow.onTick(true, 4, 50, true));
        check("dead", true, follow.isDead());
        check("the next one is looked for", true, follow.wantsSearch(true, true));
        follow.found(9, 800);
        check("a new boss is alive and of no known tier", true, !follow.isDead() && follow.tier() == 0 && follow.bossId() == 9);
        follow.onTick(true, 3, 239, true);
        for (int i = 0; i <= SeraphFollow.DEAD_TICKS; i++) follow.onTick(false, 0, -1, false);
        check("a dead boss is let go after 3 s", 0, follow.bossId());
        follow.found(11, 900);
        follow.reset();
        check("another lobby", 0, follow.bossId());
        check("starts over", -1.0, follow.seconds(2_000));
    }

    private static void lootWindow() {
        SeraphLootWindow window = new SeraphLootWindow();
        check("closed before a death", false, window.take(1, 0, 0));
        window.open();
        check("an item that came just before the death", true, window.take(1, 2, 0.2));
        check("only once", false, window.take(1, 2, 0.2));
        check("one that lay there before", false, window.take(2, 40, 0.2));
        check("one too far away", false, window.take(3, 0, 8));
        for (int i = 0; i < 10; i++) window.tick();
        check("a late one", true, window.take(4, 1, 1));
        check("an old one is still old", false, window.take(2, 50, 0.2));
        for (int i = 0; i < 11; i++) window.tick();
        check("closed after a second", false, window.isOpen());
        window.open();
        check("a new death forgets the ids", true, window.take(1, 0, 0.2));
    }

    public static void main(String[] args) {
        tags();
        clock();
        bests();
        tracker();
        follow();
        lootWindow();
        dps();
        heads();
        health();
        shield();
        laser();
        laserUnderShield();
        lastLaser();
        glyph();
        glyphCalledOff();
        glyphEdges();
        laserEnd();
        beams();
        level();
        levels();
        damage();
        System.out.println(checks + " checks, " + failures + " failed");
        if (failures > 0) System.exit(1);
    }

    private static void tags() {
        String shielded = "[Lv655] \uE078 Voidgloom Seraph IV 100 Hits";
        String hurt = "[Lv534] \uE078 Voidgloom Seraph III 32.9M/50M\u2764";
        check("tier 1", 1, VoidgloomTag.tier("[Lv185] Voidgloom Seraph I 15 Hits"));
        check("tier 2", 2, VoidgloomTag.tier("[Lv393] Voidgloom Seraph II 8.6M/12M\u2764"));
        check("tier 3", 3, VoidgloomTag.tier(hurt));
        check("tier 4", 4, VoidgloomTag.tier(shielded));
        check("no tier", 0, VoidgloomTag.tier(""));
        check("hits", 100, VoidgloomTag.hits(shielded));
        check("one hit", 1, VoidgloomTag.hits("[Lv655] Voidgloom Seraph IV 1 Hit"));
        check("no hits", -1, VoidgloomTag.hits(hurt));
        check("only the hits", "100 Hits", shielded.substring(VoidgloomTag.hitsStart(shielded)));
        check("no hits to cut out", -1, VoidgloomTag.hitsStart(hurt));
        check("time", "3:59", VoidgloomTag.time("03:59"));
        check("no time left", "0:00", VoidgloomTag.time("00:00"));
        check("not a time", "", VoidgloomTag.time(hurt));
        check("owner", "JeffQT", VoidgloomTag.owner("JeffQT's SLAYER BOSS"));
        check("owner ending in s", "Bosses", VoidgloomTag.owner("Bosses' SLAYER BOSS"));
        check("owner with 's", "Bosses", VoidgloomTag.owner("Bosses's SLAYER BOSS"));
        check("miniboss", null, VoidgloomTag.owner("SLAYER MINIBOSS"));
        check("no owner", null, VoidgloomTag.owner(""));
    }

    //A tier 4 boss of the recording: seen 28.4 seconds, 3:59 left at first
    private static void clock() {
        BossClock clock = new BossClock();
        check("no boss yet", -1.0, clock.seconds(50));
        clock.follow(7, 100);
        check("the timer is not there yet", false, clock.update(-1));
        check("fresh", false, clock.update(239));
        check("alive for 28.4 seconds", 28.4, clock.seconds(668));
        clock.follow(7, 400);
        check("the same boss back in sight", 28.4, clock.seconds(668));
        check("61 seconds left", false, clock.update(61));
        check("a minute left", true, clock.update(60));
        check("said once", false, clock.update(59));
        clock.follow(7, 900);
        check("not again when it comes back", false, clock.update(40));
        clock.follow(8, 1000);
        check("the next boss", false, clock.update(239));
        check("counts from its own start", 10.0, clock.seconds(1200));
        check("and is warned about, also late", true, clock.update(32));
        clock.follow(9, 2000);
        clock.update(180);
        check("not seen from its start", -1.0, clock.seconds(2100));
        clock.follow(10, 3000);
        check("out of time", false, clock.update(0));
        clock.reset();
        check("another lobby", -1.0, clock.seconds(3100));
        check("seconds", 239, VoidgloomTag.seconds("3:59"));
        check("no seconds", -1, VoidgloomTag.seconds(""));
    }

    private static void dps() {
        check("under a thousand", "950.0", BossText.compact(950));
        check("thousands", "78.1k", BossText.compact(78_125));
        check("millions", "7.3m", BossText.compact(210e6 / 28.4));
        check("billions", "1.2b", BossText.compact(1.25e9));
        check("never 1000.0k", "999.9k", BossText.compact(999_960));
        check("nothing", "0.0", BossText.compact(0));
    }

    private static void heads() {
        check("from the own boss", true, VoidgloomFight.isOwnHead(2.2, 20));
        check("no other boss", true, VoidgloomFight.isOwnHead(2.9, Double.MAX_VALUE));
        check("from another boss", false, VoidgloomFight.isOwnHead(22, 2.2));
        check("both close", false, VoidgloomFight.isOwnHead(4, 2.2));
        check("from one out of sight", false, VoidgloomFight.isOwnHead(9, Double.MAX_VALUE));
    }

    //The game lowers the health to 1,024 when the boss comes into view
    private static void health() {
        BossHealth health = new BossHealth();
        health.feedEntity(1024, 1024, 210e6, null);
        check("new boss under its shield", "210M / 210M (100%)", health.valueText());
        health.feedEntity(1024, 1024, 210e6, BossHealth.fromNameTag("Voidgloom Seraph IV 208.1M/210M\u2764"));
        check("the tag instead", "208.1M / 210M (99%)", health.valueText());
        health.feedEntity(149368290, 1024, 210e6, null);
        check("the entity after a hit", "149.4M / 210M (71%)", health.valueText());
        health.feedEntity(1024, 1024, 210e6, null);
        check("back in view under a shield", "149.4M / 210M (71%)", health.valueText());
        health.feedEntity(0, 1024, 210e6, null);
        check("dead", 0.0, health.fraction());
        BossHealth small = new BossHealth();
        small.feedEntity(1000, 1000, 1000, null);
        check("a maximum below the cap is right", "1K / 1K (100%)", small.valueText());
    }

    private static void shield() {
        VoidgloomFight fight = new VoidgloomFight();
        check("nothing yet", false, fight.isShielded());
        for (int tick = 0; tick <= 9; tick++) fight.update(tick, 1, 100 - tick, false);
        check("shielded", true, fight.isShielded());
        check("hits left", 91, fight.hitsLeft());
        check("too early for a speed", 0.0, fight.hitsPerSecond());
        check("too early for a time", -1.0, fight.secondsToBreak());
        for (int tick = 10; tick <= 40; tick++) fight.update(tick, 1, 100 - tick, false);
        check("a hit a tick", 20.0, fight.hitsPerSecond());
        check("time to break", 3.0, fight.secondsToBreak());
        for (int tick = 41; tick <= 61; tick++) fight.update(tick, 1, 60, false);
        check("no hits lately", 0.0, fight.hitsPerSecond());
        check("never at this speed", -1.0, fight.secondsToBreak());
        fight.update(62, 1, -1, false);
        check("broken", false, fight.isShielded());
        check("no speed without one", 0.0, fight.hitsPerSecond());
        //A new shield has more hits than the last one, which is not a speed
        fight.update(63, 0.65, 100, false);
        check("new shield", 0.0, fight.hitsPerSecond());
    }

    private static void laser() {
        VoidgloomFight fight = new VoidgloomFight();
        fight.update(0, 0.9, -1, false);
        check("no laser", Laser.NONE, fight.laser());
        check("no laser time", 0L, fight.laserTicksLeft());
        fight.update(1, 0.83, -1, true);
        check("sits", Laser.WINDUP, fight.laser());
        check("until the beams", 38L, fight.laserTicksLeft());
        check("not the last", false, fight.isLastChance());
        fight.update(38, 0.8, -1, true);
        check("last tick before", Laser.WINDUP, fight.laser());
        fight.update(39, 0.8, -1, true);
        check("beams", Laser.BEAMS, fight.laser());
        check("until the end", 128L, fight.laserTicksLeft());
        fight.update(170, 0.8, -1, true);
        check("never below zero", 0L, fight.laserTicksLeft());
        fight.update(171, 0.8, -1, false);
        check("stands up", Laser.NONE, fight.laser());
        fight.update(300, 0.5, -1, true);
        check("next one starts over", 38L, fight.laserTicksLeft());
    }

    //With a lot of damage the shield goes up while the laser winds up: the boss stands up and sits again
    private static void laserUnderShield() {
        VoidgloomFight fight = new VoidgloomFight();
        for (int tick = 0; tick < 13; tick++) fight.update(tick, 0.7, -1, true);
        for (int tick = 13; tick < 39; tick++) fight.update(tick, 0.657, 100 - (tick - 13) / 2, false);
        check("still the same laser", Laser.BEAMS, fight.laser());
        fight.update(39, 0.657, 87, true);
        check("timed from the first sit", 127L, fight.laserTicksLeft());
        check("no speed under the beams", 0.0, fight.hitsPerSecond());
        for (int tick = 40; tick < 166; tick++) fight.update(tick, 0.657, 87, true);
        for (int tick = 166; tick <= 186; tick++) fight.update(tick, 0.657, 87 - (tick - 166), false);
        check("over", Laser.NONE, fight.laser());
        check("speed starts over", 20.0, fight.hitsPerSecond());
        VoidgloomFight short1 = new VoidgloomFight();
        short1.update(0, 0.7, -1, true);
        for (int tick = 1; tick <= 40; tick++) short1.update(tick, 0.7, -1, false);
        check("standing for a while", Laser.BEAMS, short1.laser());
        short1.update(41, 0.7, -1, false);
        check("standing for too long", Laser.NONE, short1.laser());
    }

    private static void lastLaser() {
        VoidgloomFight fight = new VoidgloomFight();
        fight.update(0, 0.2, -1, false);
        check("before it", false, fight.isLastChance());
        fight.update(1, 0.16, -1, true);
        check("last chance", true, fight.isLastChance());
        fight.update(20, 0.05, -1, true);
        check("still", true, fight.isLastChance());
        fight.update(39, 0.05, -1, true);
        check("beams are out", false, fight.isLastChance());
        VoidgloomFight second = new VoidgloomFight();
        second.update(0, 0.45, -1, true);
        check("second laser", false, second.isLastChance());
    }

    private static GlyphWatch heldFor(int ticks) {
        GlyphWatch glyph = new GlyphWatch();
        for (int tick = 0; tick <= ticks; tick++) glyph.update(tick, true, false);
        return glyph;
    }

    private static void glyph() {
        GlyphWatch glyph = new GlyphWatch();
        glyph.update(-1, false, false);
        check("none", State.NONE, glyph.state());
        check("no time", -1L, glyph.ticksLeft());
        check("no warning", false, glyph.takeWarning());
        glyph.update(0, true, false);
        check("held", State.HELD, glyph.state());
        check("eight seconds", 161L, glyph.ticksLeft());
        check("rough", true, glyph.isRough());
        check("warns", true, glyph.takeWarning());
        check("warns once", false, glyph.takeWarning());
        check("not thrown at once", false, glyph.mayBeThrown());
        for (int tick = 1; tick <= 50; tick++) glyph.update(tick, true, false);
        check("a late throw does not run the time down", 116L, glyph.ticksLeft());
        check("may be thrown", true, glyph.mayBeThrown());
        glyph.thrown();
        check("thrown", State.THROWN, glyph.state());
        check("warns again", true, glyph.takeWarning());
        //The boss can be seen holding it for a tick more
        glyph.update(51, true, false);
        check("still thrown", State.THROWN, glyph.state());
        check("only once", false, glyph.mayBeThrown());
        for (int tick = 52; tick <= 65; tick++) glyph.update(tick, false, false);
        glyph.landed();
        check("five seconds", 100L, glyph.ticksLeft());
        check("exact", false, glyph.isRough());
        glyph.update(100, false, false);
        check("counts down", 65L, glyph.ticksLeft());
        glyph.gone();
        glyph.update(101, false, false);
        check("broken", State.NONE, glyph.state());
        check("quiet", false, glyph.takeWarning());
    }

    private static void glyphCalledOff() {
        GlyphWatch glyph = heldFor(36);
        glyph.takeWarning();
        glyph.update(37, true, true);
        check("called off by a shield", State.WAITING, glyph.state());
        check("no telling when", -1L, glyph.ticksLeft());
        for (int tick = 38; tick <= 310; tick++) glyph.update(tick, true, tick < 236);
        check("still waiting", State.WAITING, glyph.state());
        glyph.update(311, false, false);
        check("may be thrown as it lets go", true, glyph.mayBeThrown());
        glyph.thrown();
        check("thrown at last", State.THROWN, glyph.state());
        check("warns at the throw", true, glyph.takeWarning());
    }

    private static void glyphEdges() {
        //Picked up in the tick the shield breaks, when its tag can still show hits
        GlyphWatch glyph = new GlyphWatch();
        glyph.update(0, false, true);
        glyph.update(1, true, true);
        glyph.update(2, true, false);
        check("a breaking shield does not call it off", State.HELD, glyph.state());
        GlyphWatch overdue = heldFor(56);
        check("overdue", State.WAITING, overdue.state());
        GlyphWatch dropped = heldFor(10);
        dropped.update(11, false, false);
        check("put away", State.NONE, dropped.state());
        check("nothing to throw", false, dropped.mayBeThrown());
        GlyphWatch late = heldFor(45);
        for (int tick = 46; tick <= 49; tick++) late.update(tick, false, false);
        check("too late to be its own", false, late.mayBeThrown());
        GlyphWatch lost = heldFor(45);
        lost.thrown();
        for (int tick = 46; tick <= 86; tick++) lost.update(tick, false, false);
        check("never seen landing", State.NONE, lost.state());
        GlyphWatch spent = heldFor(45);
        spent.thrown();
        spent.landed();
        for (int tick = 46; tick <= 155; tick++) spent.update(tick, false, false);
        check("gone off", 0L, spent.ticksLeft());
        spent.update(156, false, false);
        check("over", State.NONE, spent.state());
        //The next one is picked up while the last one lies there
        GlyphWatch two = heldFor(45);
        two.thrown();
        two.landed();
        two.takeWarning();
        two.update(46, false, false);
        two.update(100, true, false);
        check("the one on the ground first", State.LANDED, two.state());
        two.gone();
        two.update(101, true, false);
        check("then the next", State.HELD, two.state());
        check("its time", 160L, two.ticksLeft());
    }
}
