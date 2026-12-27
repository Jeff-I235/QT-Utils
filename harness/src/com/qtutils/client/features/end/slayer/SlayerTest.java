package com.qtutils.client.features.end.slayer;

import com.qtutils.client.features.end.boss.BossHealth;
import com.qtutils.client.features.end.slayer.GlyphWatch.State;
import com.qtutils.client.features.end.slayer.VoidgloomFight.Laser;

import java.util.List;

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
        check("not trusted again", false, watch.mayHide(true));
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
        check("damage after that does not hide them again", false, when.mayHide(true));
        when.expect(false, false, 1200);
        check("until yours is gone", true, when.mayHide(false));
        when.expect(true, false, 2000);
        when.expect(true, false, 2099);
        check("not found yet", true, when.mayHide(false));
        when.expect(true, false, 2100);
        check("never found shows them", false, when.mayHide(false));
        when.update(8, 2110, 1, -1, false);
        when.expect(true, true, 2110);
        check("also if it is found later", false, when.mayHide(true));
        when.reset();
        check("another lobby", true, when.mayHide(false));

        DamageWatch laser = new DamageWatch();
        laser.update(9, 0, 0.8, -1, false);
        for (int tick = 38; tick < 166; tick++) laser.update(9, tick, 0.8, -1, true);
        laser.update(9, 260, 0.8, -1, false);
        check("the beams do not count", true, laser.mayHide(true));
        laser.update(9, 265, 0.8, -1, false);
        check("5 s after them do", false, laser.mayHide(true));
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

    public static void main(String[] args) {
        tags();
        marks();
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
        damage();
        System.out.println(checks + " checks, " + failures + " failed");
        if (failures > 0) System.exit(1);
    }

    private static void tags() {
        String shielded = "[Lv655] \uE078 Voidgloom Seraph IV 100 Hits";
        String hurt = "[Lv534] \uE078 Voidgloom Seraph III 32.9M/50M\u2764";
        check("name", "Voidgloom Seraph IV", VoidgloomTag.name(shielded));
        check("name with health", "Voidgloom Seraph III", VoidgloomTag.name(hurt));
        check("other name", null, VoidgloomTag.name("[Lv448] Voidling Radical 15M/15M\u2764"));
        check("tier 1", 1, VoidgloomTag.tier("[Lv185] Voidgloom Seraph I 15 Hits"));
        check("tier 2", 2, VoidgloomTag.tier("[Lv393] Voidgloom Seraph II 8.6M/12M\u2764"));
        check("tier 3", 3, VoidgloomTag.tier(hurt));
        check("tier 4", 4, VoidgloomTag.tier(shielded));
        check("no tier", 0, VoidgloomTag.tier(""));
        check("hits", 100, VoidgloomTag.hits(shielded));
        check("one hit", 1, VoidgloomTag.hits("[Lv655] Voidgloom Seraph IV 1 Hit"));
        check("no hits", -1, VoidgloomTag.hits(hurt));
        check("time", "3:59", VoidgloomTag.time("03:59"));
        check("no time left", "0:00", VoidgloomTag.time("00:00"));
        check("not a time", "", VoidgloomTag.time(hurt));
        check("owner", "JeffQT", VoidgloomTag.owner("JeffQT's SLAYER BOSS"));
        check("owner ending in s", "Bosses", VoidgloomTag.owner("Bosses' SLAYER BOSS"));
        check("owner with 's", "Bosses", VoidgloomTag.owner("Bosses's SLAYER BOSS"));
        check("miniboss", null, VoidgloomTag.owner("SLAYER MINIBOSS"));
        check("no owner", null, VoidgloomTag.owner(""));
    }

    private static void marks() {
        check("two shields", 2, VoidgloomFight.shieldMarks().size());
        check("three lasers", 3, VoidgloomFight.laserMarks(4).size());
        check("no lasers in tier 3", List.of(), VoidgloomFight.laserMarks(3));
        //175M, 105M and 35M of 210M
        check("last laser", 35.0, Math.rint(VoidgloomFight.laserMarks(4).get(2) * 210));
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
