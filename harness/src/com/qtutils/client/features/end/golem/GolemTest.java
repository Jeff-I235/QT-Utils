package com.qtutils.client.features.end.golem;

import com.qtutils.client.features.end.boss.BossHealth;
import com.qtutils.client.features.end.boss.BossLeaderboardReader;
import com.qtutils.client.features.end.boss.BossText;
import com.qtutils.client.features.end.boss.FightClock;
import com.qtutils.client.features.end.boss.LabelRules;
import com.qtutils.client.features.end.golem.GolemTracker.Alert;
import com.qtutils.client.features.util.ServerClock;
import com.qtutils.client.features.util.TickCountdown;

import java.util.ArrayList;
import java.util.List;

/**
 * Checks the golem stage, spot and countdown logic. Run with harness/golem-test.sh.
 */
public final class GolemTest {

    private static final double REACH = 6.0;

    private static int checks;
    private static int failed;

    public static void main(String[] args) {
        stages();
        spots();
        spotSearch();
        fightWindow();
        clock();
        countdown();
        tracker();
        tracker2();
        chatStage();
        loot();
        deathReader();
        fightClock();
        waypoint();
        roughCountdown();
        health();
        dpsText();
        tremor();
        labels();
        lobbyAge();
        sharedS4();
        stage4Watch();
        System.out.println(checks + " checks, " + failed + " failed");
        if (failed > 0) System.exit(1);
    }

    private static void stages() {
        check(GolemStage.fromTabLine("Protector: Awakening") == GolemStage.AWAKENING, "the line from the screenshot");
        check(GolemStage.fromTabLine(" \u00A76Protector\u00A7f: \u00A76Awakening ") == GolemStage.AWAKENING, "colour codes and spaces are dropped");
        check(GolemStage.fromTabLine("protector:resting") == GolemStage.RESTING, "case and spacing do not matter");
        check(GolemStage.fromTabLine("Protector: Summoned") == GolemStage.SUMMONED, "summoned is stage 5");
        check(GolemStage.fromTabLine("Protector: Nonsense") == null, "an unknown name is no stage");
        check(GolemStage.fromTabLine("Wispfall: in 29m") == null, "another widget line is no stage");
        check(GolemStage.fromTabLine("Eyes placed: 0/8") == null, "the eyes line is no stage");
        check(GolemStage.fromTabLine(null) == null, "null is no stage");
        check(GolemStage.DORMANT.index() == 1 && GolemStage.AWAKENING.index() == 4 && GolemStage.SUMMONED.index() == 5, "stage numbers");
        check(!GolemStage.RESTING.hasBody() && GolemStage.DORMANT.hasBody(), "the body is there from stage 1");
        check(GolemStage.values().length == 6, "six stages");
    }

    private static void fightWindow() {
        GolemStage s5 = GolemStage.SUMMONED;
        check(!GolemFightWindow.active(GolemStage.AWAKENING, false, false, false, 100, 0), "not muted before stage 5");
        check(!GolemFightWindow.active(null, false, false, false, 100, 0), "not muted with no stage");
        check(GolemFightWindow.active(s5, false, false, false, 100, 0), "muted from stage 5, before the spawn");
        check(GolemFightWindow.active(s5, true, false, true, 100, 0), "muted through the spawn and the fight");
        check(GolemFightWindow.active(null, true, false, false, 100, 0), "muted while the golem is up even if the stage is lost");
        check(GolemFightWindow.active(null, false, false, true, 100, 0), "muted while the fight clock runs");
        check(GolemFightWindow.active(s5, false, true, false, 100, 140), "still muted just after it died");
        check(GolemFightWindow.active(s5, false, true, false, 139, 140), "muted on the last tick of the 2 seconds");
        check(!GolemFightWindow.active(s5, false, true, false, 140, 140), "not muted 2 seconds after it died");
        check(!GolemFightWindow.active(s5, false, true, false, 500, 0), "a dead golem's stage does not mute");
        check(GolemFightWindow.LINGER_TICKS == 40, "2 seconds is 40 ticks");
    }

    private static void spotSearch() {
        SpotSearch search = new SpotSearch();
        GolemSpot[] all = GolemSpot.values();
        check(search.lastLeft() == null, "no spot is inferred before any was searched");
        for (int i = 0; i < 4; i++) search.foundEmpty(all[i]);
        check(search.lastLeft() == null, "two spots still unknown means no guess");
        search.foundEmpty(all[4]);
        check(search.lastLeft() == all[5], "five empty spots leave the sixth");
        search.foundEmpty(all[4]);
        check(search.lastLeft() == all[5], "seeing a spot empty twice changes nothing");
        search.foundEmpty(all[5]);
        check(search.lastLeft() == null, "all six empty gives no guess");
        search.reset();
        check(search.lastLeft() == null, "a reset forgets what was seen");
        for (int i = 1; i < all.length; i++) search.foundEmpty(all[i]);
        check(search.lastLeft() == all[0], "any spot can be the one left");
    }

    private static void spots() {
        GolemSpots spots = GolemSpots.withStart();
        check(spots.nearest(-643, 9, -269, REACH) == GolemSpot.MIDDLE_FRONT, "the middle front start coordinate");
        check(spots.nearest(-726, 8, -284, REACH) == GolemSpot.MIDDLE_BACK, "the middle back start coordinate");
        check(spots.nearest(-646.5, 7, -266, REACH) == GolemSpot.MIDDLE_FRONT, "near the spot still counts");
        check(spots.nearest(-643, 9, -250, REACH) == null, "far from every spot is none");
        check(spots.nearest(-643, 40, -269, REACH) == null, "too far above is none");
        check(spots.nearest(-648, 6, -219, REACH) == GolemSpot.LEFT && spots.nearest(-688, 9, -272, REACH) == GolemSpot.MIDDLE && spots.nearest(-638, 8, -328, REACH) == GolemSpot.RIGHT_FRONT, "the other start coordinates");
        check(spots.nearest(-678, 7, -332, REACH) == GolemSpot.RIGHT_BACK, "the right back start coordinate");
        check(new GolemSpots().position(GolemSpot.LEFT) == null, "an empty table has no position");

        spots.put(GolemSpot.LEFT, -666, 5, -240);
        check(spots.nearest(-666, 5, -241, REACH) == GolemSpot.LEFT && spots.nearest(-648, 6, -219, REACH) == null, "a spot can be set to another place");
        check(GolemSpots.withStart().nearest(-648, 6, -219, REACH) == GolemSpot.LEFT, "a new table starts with the known coordinates");

        int[] box = spots.searchBox(GolemSpot.MIDDLE_FRONT);
        check(box[0] == -643 - GolemSpots.HEAD_RADIUS && box[1] == -643 + GolemSpots.HEAD_RADIUS, "the search box is centred on the spot's block in x");
        check(box[4] == -269 - GolemSpots.HEAD_RADIUS && box[5] == -269 + GolemSpots.HEAD_RADIUS, "and in z");
        check(box[2] == 4 && box[3] == 11, "the search covers the heights the head is at");
        check(spots.searchBox(GolemSpot.RIGHT_BACK) != null, "every built-in spot has a box");
        check(new GolemSpots().searchBox(GolemSpot.LEFT) == null, "a spot with no position has no box");
        for (GolemSpot a : GolemSpot.values()) {
            for (GolemSpot b : GolemSpot.values()) {
                if (a == b) continue;
                int[] boxA = spots.searchBox(a);
                int[] boxB = spots.searchBox(b);
                boolean overlap = boxA[0] <= boxB[1] && boxB[0] <= boxA[1] && boxA[4] <= boxB[5] && boxB[4] <= boxA[5];
                check(!overlap, "search boxes of " + a + " and " + b + " do not overlap");
            }
        }

        GolemSpots close = new GolemSpots();
        close.put(GolemSpot.LEFT, 0, 0, 0);
        close.put(GolemSpot.MIDDLE, 8, 0, 0);
        check(close.nearest(5, 0, 0, REACH) == GolemSpot.MIDDLE, "the nearer of two spots wins");
        check(close.nearest(2, 0, 0, REACH) == GolemSpot.LEFT, "and the other way");

        double[] copy = spots.position(GolemSpot.MIDDLE_FRONT);
        copy[0] = 999;
        check(spots.position(GolemSpot.MIDDLE_FRONT)[0] == -643, "a returned position is a copy");
        check(GolemSpot.fromId("middle_front") == GolemSpot.MIDDLE_FRONT && GolemSpot.fromId("x") == null, "spot ids");
        check(GolemSpot.values().length == 6, "six spots");
    }

    private static void clock() {
        ServerClock clock = new ServerClock();
        long start = clock.ticks();
        for (int i = 0; i < 20; i++) clock.onClientTick();
        check(clock.ticks() - start <= ServerClock.TICKS_PER_SYNC, "before the first update it moves on by at most one step");
        clock.onSync(1000);
        long first = clock.ticks();
        for (int i = 0; i < 20; i++) clock.onClientTick();
        check(clock.ticks() - first == 20, "twenty client ticks are twenty server ticks");
        for (int i = 0; i < 50; i++) clock.onClientTick();
        check(clock.ticks() - first == 20, "it waits for the next update and does not run ahead");
        clock.onSync(1020);
        check(clock.ticks() - first == 20, "an update on time leaves it where it was");
        long before = clock.ticks();
        clock.onSync(1040);
        check(clock.ticks() - before == 20, "a late update catches up the ticks it covers");

        ServerClock lag = new ServerClock();
        lag.onSync(0);
        lag.onSync(20);
        long base = lag.ticks();
        for (int i = 0; i < 30; i++) lag.onClientTick();
        lag.onSync(40);
        check(lag.ticks() - base == 20, "a slow server's second still counts 20 ticks");

        ServerClock jump = new ServerClock();
        jump.onSync(100);
        long j0 = jump.ticks();
        jump.onSync(5_000_000);
        check(jump.ticks() - j0 == 20, "a huge jump in the server time counts as one ordinary step");
        long j1 = jump.ticks();
        jump.onSync(5_000_000);
        check(jump.ticks() - j1 == 20, "a time that does not move counts as one ordinary step");
        jump.onSync(4_999_000);
        check(jump.ticks() - j1 == 40, "a time that goes back counts as one ordinary step");

        ServerClock fast = new ServerClock();
        fast.onSync(0);
        long f0 = fast.ticks();
        fast.onSync(10);
        check(fast.ticks() - f0 == 10, "a short step counts its own ticks");
        for (int i = 0; i < 30; i++) fast.onClientTick();
        check(fast.ticks() - f0 == 20, "and the wait is as short as the step");
        check(ServerClock.shared() == ServerClock.shared(), "one shared clock");
    }

    private static void countdown() {
        ServerClock clock = new ServerClock();
        clock.onSync(0);
        TickCountdown countdown = new TickCountdown(clock);
        check(!countdown.isRunning() && !countdown.isFinished() && countdown.remainingTicks() == 0, "starts idle");
        check(countdown.format().equals("0.0s"), "idle reads zero");
        countdown.start(400);
        check(countdown.isRunning() && countdown.remainingTicks() == 400, "starts at the full time");
        check(countdown.format().equals("20.0s"), "twenty seconds");
        for (int i = 0; i < 20; i++) clock.onClientTick();
        check(countdown.remainingTicks() == 380 && countdown.format().equals("19.0s"), "one second later");
        clock.onSync(20);
        for (int i = 0; i < 7; i++) clock.onClientTick();
        check(countdown.remainingTicks() == 373, "keeps on through an update");
        check(countdown.format().equals("18.7s"), "tenths show: " + countdown.format());
        check(TickCountdown.format(1).equals("0.1s"), "a single tick shows as 0.1s, never 0.0s while running");
        check(TickCountdown.format(0).equals("0.0s"), "zero ticks is 0.0s");
        check(TickCountdown.format(-9).equals("0.0s"), "negative is 0.0s");
        check(TickCountdown.format(400).equals("20.0s"), "format 400");
        check(TickCountdown.format(399).equals("20.0s"), "399 ticks round up to 20.0s");
        check(TickCountdown.format(381).equals("19.1s"), "381 ticks");

        //Server lag: the clock waits, the countdown waits
        long beforeLag = countdown.remainingTicks();
        for (int i = 0; i < 100; i++) clock.onClientTick();
        check(beforeLag - countdown.remainingTicks() <= 13, "without updates it stops a little after the last one: " + (beforeLag - countdown.remainingTicks()));

        countdown.cancel();
        check(!countdown.isRunning() && !countdown.isFinished(), "cancel stops it without finishing");

        ServerClock run = new ServerClock();
        run.onSync(0);
        TickCountdown timer = new TickCountdown(run);
        timer.start(40);
        long t = 20;
        for (int second = 0; second < 2; second++) {
            for (int i = 0; i < 20; i++) run.onClientTick();
            run.onSync(t);
            t += 20;
        }
        check(timer.isFinished() && !timer.isRunning() && timer.remainingTicks() == 0, "finishes after its ticks");
        check(timer.format().equals("0.0s"), "finished reads zero");
        timer.start(20);
        check(timer.isRunning() && !timer.isFinished(), "can be started again");
        timer.start(0);
        check(timer.isFinished(), "zero ticks finishes at once");
    }

    private static void tracker() {
        ServerClock clock = new ServerClock();
        clock.onSync(0);
        GolemTracker tracker = new GolemTracker(clock);
        check(tracker.stage() == null && tracker.spot() == null && !tracker.needsSpot(), "starts empty");
        //The first reads after joining are ignored
        for (int i = 0; i < GolemTracker.SETTLE_READS; i++) {
            check(tracker.onTabRead(GolemStage.AWAKENING) == Alert.NONE, "ignored while settling " + i);
        }
        check(tracker.stage() == null, "settling reads do not set the stage");
        check(tracker.onTabRead(GolemStage.AWAKENING) == Alert.NONE && tracker.stage() == null, "one read is not believed yet");
        check(tracker.onTabRead(GolemStage.AWAKENING) == Alert.STAGE_4 && tracker.stage() == GolemStage.AWAKENING, "two reads in a row give the joining alert");
        check(tracker.onTabRead(GolemStage.AWAKENING) == Alert.NONE, "no second alert for the same stage");
        check(tracker.needsSpot(), "a body with no spot wants a search");
        tracker.setSpot(GolemSpot.RIGHT_FRONT);
        check(tracker.spot() == GolemSpot.RIGHT_FRONT && !tracker.needsSpot(), "the spot is kept");

        //A single odd read does not change anything
        check(tracker.onTabRead(GolemStage.DORMANT) == Alert.NONE && tracker.stage() == GolemStage.AWAKENING, "one odd read is ignored");
        check(tracker.onTabRead(GolemStage.AWAKENING) == Alert.NONE && tracker.stage() == GolemStage.AWAKENING, "and it is forgotten");
        check(tracker.onTabRead(GolemStage.DORMANT) == Alert.NONE, "odd read again");
        check(tracker.onTabRead(null) == Alert.NONE && tracker.stage() == GolemStage.AWAKENING, "a missing line breaks the run");

        //Going on to stage 5
        check(tracker.onTabRead(GolemStage.SUMMONED) == Alert.NONE, "first stage 5 read");
        check(tracker.onTabRead(GolemStage.SUMMONED) == Alert.STAGE_5 && tracker.stage() == GolemStage.SUMMONED, "stage 5 alert");
        check(tracker.spot() == GolemSpot.RIGHT_FRONT, "the spot stays through the stages");

        //The spawned golem's name tag
        check(GolemTracker.isProtectorName("[Lv310] End Stone Protector 5M/5M\u2764"), "the tag with level and health");
        check(GolemTracker.isProtectorName("\u00A7c\u00A7lEndstone Protector"), "the old spelling and colour codes");
        check(GolemTracker.isProtectorName("end stone protector"), "case does not matter");
        check(!GolemTracker.isProtectorName("[Lv55] Zealot 13M/13M") && !GolemTracker.isProtectorName(null) && !GolemTracker.isProtectorName(""), "other tags are not the golem");
        check(!GolemTracker.isProtectorName("Protector: Awakening"), "the tab line is not a tag");

        //The countdown
        check(!tracker.onChat("You feel a tremor from beneath the earth!"), "another message does not start it");
        check(!tracker.onChat(null), "null chat is fine");
        check(tracker.onChat("The ground begins to shake as an End Stone Protector rises from below!"), "the spawn message starts it");
        check(tracker.spawnCountdown().isRunning() && tracker.spawnCountdown().remainingTicks() == GolemTracker.SPAWN_TICKS, "twenty seconds");
        check(tracker.onChat("The ground begins to shake as an Endstone Protector rises from below!"), "the old spelling works");

        //Back to resting after the fight
        tracker.onTabRead(GolemStage.RESTING);
        check(tracker.onTabRead(GolemStage.RESTING) == Alert.NONE && tracker.stage() == GolemStage.RESTING, "back to resting");
        check(tracker.spot() == null && !tracker.spawnCountdown().isRunning(), "no spot and no countdown at resting");
        tracker.setSpot(GolemSpot.LEFT);
        check(tracker.spot() == null, "no spot can be set without a body");

        //Stage 3 to stage 4 while in the lobby
        tracker.onTabRead(GolemStage.DISTURBED);
        check(tracker.onTabRead(GolemStage.DISTURBED) == Alert.NONE && tracker.stage() == GolemStage.DISTURBED, "stage 3 gives no alert");
        tracker.onTabRead(GolemStage.AWAKENING);
        check(tracker.onTabRead(GolemStage.AWAKENING) == Alert.STAGE_4, "stage 4 alert while in the lobby");

        //Leaving the End
        for (int i = 0; i < GolemTracker.MISSING_READS - 1; i++) tracker.onTabRead(null);
        check(tracker.stage() == GolemStage.AWAKENING, "a short gap keeps the stage");
        tracker.onTabRead(null);
        check(tracker.stage() == null && tracker.spot() == null, "a long gap clears it");

        //A new lobby alerts again
        tracker.onChat("The ground begins to shake as an End Stone Protector rises from below!");
        tracker.onWorldChanged();
        check(!tracker.spawnCountdown().isRunning() && tracker.stage() == null, "a new world clears the countdown");
        for (int i = 0; i < GolemTracker.SETTLE_READS; i++) tracker.onTabRead(GolemStage.AWAKENING);
        tracker.onTabRead(GolemStage.AWAKENING);
        check(tracker.onTabRead(GolemStage.AWAKENING) == Alert.STAGE_4, "joining another stage 4 lobby alerts again");

        //Joining a lobby that is already at stage 5
        tracker.onWorldChanged();
        for (int i = 0; i < GolemTracker.SETTLE_READS; i++) tracker.onTabRead(GolemStage.SUMMONED);
        tracker.onTabRead(GolemStage.SUMMONED);
        check(tracker.onTabRead(GolemStage.SUMMONED) == Alert.STAGE_5, "joining a stage 5 lobby alerts");
        check(!tracker.spawnCountdown().isRunning(), "but there is no countdown without the message");

        //A stale list from the old lobby is ignored while settling, and a quiet new lobby gives no alert
        tracker.onWorldChanged();
        for (int i = 0; i < GolemTracker.SETTLE_READS; i++) tracker.onTabRead(GolemStage.AWAKENING);
        tracker.onTabRead(GolemStage.RESTING);
        check(tracker.onTabRead(GolemStage.RESTING) == Alert.NONE && tracker.stage() == GolemStage.RESTING, "a quiet lobby after a stale list gives no alert");
    }

    private static void chatStage() {
        ServerClock clock = new ServerClock();
        clock.onSync(0);
        GolemTracker tracker = new GolemTracker(clock);
        tracker.onWorldChanged(true);
        for (int i = 0; i < 3; i++) tracker.onTabRead(GolemStage.AWAKENING);
        check(tracker.stage() == GolemStage.AWAKENING, "stage 4 is read");
        check(tracker.takeChatAlert() == Alert.NONE, "no chat alert yet");
        tracker.onChat("The ground begins to shake as an End Stone Protector rises from below!");
        check(tracker.stage() == GolemStage.SUMMONED, "the spawn message sets stage 5 at once");
        check(tracker.takeChatAlert() == Alert.STAGE_5 && tracker.takeChatAlert() == Alert.NONE, "it gives one stage 5 alert");
        //The tab list still says stage 4 for a while
        for (int i = 0; i < 10; i++) check(tracker.onTabRead(GolemStage.AWAKENING) == Alert.NONE, "a late tab list does not alert");
        check(tracker.stage() == GolemStage.SUMMONED, "a late tab list does not bring stage 4 back");
        check(tracker.onTabRead(GolemStage.SUMMONED) == Alert.NONE && tracker.stage() == GolemStage.SUMMONED, "the tab list catching up gives no second alert");
        //Once the tab list has caught up it is trusted again
        tracker.onTabRead(GolemStage.RESTING);
        tracker.onTabRead(GolemStage.RESTING);
        check(tracker.stage() == GolemStage.RESTING, "a later stage change is followed");
        //A tab list that never catches up is trusted after a while
        tracker.onChat("The ground begins to shake as an End Stone Protector rises from below!");
        for (int i = 0; i <= GolemTracker.LAG_READS + 3; i++) tracker.onTabRead(GolemStage.AWAKENING);
        check(tracker.stage() == GolemStage.AWAKENING, "the tab list wins after the wait");
        //A dead golem is not raised again by a repeated message
        tracker.onWorldChanged(true);
        tracker.onTabRead(GolemStage.SUMMONED);
        tracker.onTabRead(GolemStage.SUMMONED);
        tracker.onDeath();
        tracker.onChat("The ground begins to shake as an End Stone Protector rises from below!");
        check(tracker.takeChatAlert() == Alert.NONE, "no alert for a dead golem");
    }

    private static void tracker2() {
        ServerClock clock = new ServerClock();
        clock.onSync(0);
        GolemTracker tracker = new GolemTracker(clock);
        //A new connection's tab list is read straight away
        tracker.onWorldChanged(true);
        tracker.onTabRead(GolemStage.SUMMONED);
        check(tracker.onTabRead(GolemStage.SUMMONED) == Alert.STAGE_5, "a fresh tab list gives the stage on the second tick");
        //Joining after the golem rose: no head, no message, only the golem
        check(tracker.needsSpot() && !tracker.isSpawned(), "stage 5 wants a search before the golem is seen");
        check(tracker.onGolemSeen() && tracker.isSpawned(), "seeing the golem marks it as risen");
        check(!tracker.onGolemSeen(), "only the first sight counts");
        tracker.setSpot(GolemSpot.MIDDLE);
        check(tracker.spot() == GolemSpot.MIDDLE && !tracker.needsSpot(), "the risen golem's spot is kept");
        //The kill
        tracker.onDeath();
        check(tracker.isDead() && !tracker.isSpawned() && !tracker.hasBody() && !tracker.needsSpot(), "a dead golem has nothing to find");
        check(!tracker.onGolemSeen() && !tracker.isSpawned(), "a golem seen after the kill does not bring it back");
        tracker.setSpot(GolemSpot.LEFT);
        check(tracker.spot() == null, "no spot after the kill");
        tracker.onTabRead(GolemStage.SUMMONED);
        check(tracker.isDead(), "the tab list still saying stage 5 keeps it dead");
        tracker.onTabRead(GolemStage.RESTING);
        tracker.onTabRead(GolemStage.RESTING);
        check(!tracker.isDead() && tracker.stage() == GolemStage.RESTING, "a new golem starts the lobby over");
        //The countdown running out counts as risen
        tracker.onTabRead(GolemStage.SUMMONED);
        tracker.onTabRead(GolemStage.SUMMONED);
        tracker.onChat("The ground begins to shake as an End Stone Protector rises from below!");
        for (int i = 1; i <= 21; i++) clock.onSync(i * 20L);
        check(tracker.isSpawned(), "the countdown running out means it rose");
        //The golem seen when the tab line is not one the mod knows
        GolemTracker odd = new GolemTracker(clock);
        odd.onWorldChanged(true);
        check(odd.onGolemSeen() && odd.hasBody() && odd.needsSpot(), "a golem with no known stage is still found");
        //A changed world on the same connection still settles
        GolemTracker same = new GolemTracker(clock);
        same.onWorldChanged(false);
        for (int i = 0; i < GolemTracker.SETTLE_READS + 1; i++) same.onTabRead(GolemStage.AWAKENING);
        check(same.stage() == null, "the old list is not believed while settling");
        check(same.onTabRead(GolemStage.AWAKENING) == Alert.STAGE_4, "then it is");
    }

    private static void loot() {
        double weight = ProtectorLoot.weight(2, 8_010_529L, 17_011_768L, 91);
        check(BossText.formatWeight(weight).equals("289.54"), "the log's second place is 289.54, got " + weight);
        check(BossText.formatWeight(ProtectorLoot.weight(1, 100, 100, 100)).equals("350.00"), "first with every zealot is 350");
        check(ProtectorLoot.weight(1, 5, 5, 500) == 350, "zealots stop at 100");
        check(ProtectorLoot.weight(3, 0, 0, -4) == 150, "no first damage and negative zealots add nothing");
        int[][] bases = {{1, 200}, {2, 175}, {3, 150}, {4, 125}, {5, 110}, {6, 100}, {8, 100}, {9, 90}, {10, 90}, {11, 80}, {12, 80}, {13, 70}, {40, 70}};
        for (int[] row : bases) check(ProtectorLoot.baseWeight(row[0], 1000) == row[1], "base weight of place " + row[0]);
        check(ProtectorLoot.baseWeight(20, 0) == 10, "no damage below 12th is 10");
        check(ProtectorLoot.WEIGHT_DROPS.size() == 3 && ProtectorLoot.WEIGHT_DROPS.get(0).required() == 250, "three weight drops, core first");
        check(BossText.ordinal(1).equals("1st") && BossText.ordinal(2).equals("2nd") && BossText.ordinal(3).equals("3rd")
                && BossText.ordinal(4).equals("4th") && BossText.ordinal(11).equals("11th") && BossText.ordinal(12).equals("12th")
                && BossText.ordinal(13).equals("13th") && BossText.ordinal(21).equals("21st") && BossText.ordinal(22).equals("22nd"), "ordinals");
        check(BossText.commas(8_010_529L).equals("8,010,529"), "commas");
    }

    private static final String BAR = "\u25AC".repeat(64);

    private static void deathReader() {
        String[] log = {
            BAR,
            "                    END STONE PROTECTOR DOWN!",
            "",
            "                    [MVP++] vfgs dealt the final blow.",
            "",
            "             1st Damager - [MVP++] vfgs - 17,011,768",
            "             2nd Damager - [MVP+] Someone - 8,010,529",
            "             3rd Damager - [MVP+] DanMead - 451,056",
            "",
            "                 Your Damage: 8,010,529 (Position #2)",
            "                       Zealots Contributed: 91/100",
            "                           Runecrafting: +400 XP",
            "",
            BAR};
        BossLeaderboardReader reader = new BossLeaderboardReader();
        BossLeaderboardReader.Result result = null;
        int results = 0;
        for (String line : log) {
            BossLeaderboardReader.Result got = reader.accept(line);
            if (got != null) {
                result = got;
                results++;
            }
        }
        check(results == 1, "one result for the leaderboard, got " + results);
        check(result != null && result.position() == 2 && result.damage() == 8_010_529L && result.firstDamage() == 17_011_768L
                && result.zealots() == 91, "the leaderboard is read");
        check(result != null && BossText.formatWeight(ProtectorLoot.weight(result)).equals("289.54"), "and gives 289.54");
        check(result != null && result.top().size() == 3
                && result.top().get(0).equals(new BossLeaderboardReader.Damager(1, "vfgs", 17_011_768L))
                && result.top().get(1).equals(new BossLeaderboardReader.Damager(2, "Someone", 8_010_529L))
                && result.top().get(2).equals(new BossLeaderboardReader.Damager(3, "DanMead", 451_056L)), "the top three, ranks dropped");
        check(reader.accept(BAR) == null, "a bar on its own afterwards gives nothing");

        //First place, with colour codes, and a player outside the top three
        BossLeaderboardReader first = new BossLeaderboardReader();
        first.accept("\u00A76\u00A7l    END STONE PROTECTOR DOWN!");
        first.accept("\u00A7e1st Damager \u00A77- \u00A7bMe \u00A77- \u00A7e9,000,000");
        first.accept("\u00A7eYour Damage: \u00A7a9,000,000 \u00A77(Position #1)");
        BossLeaderboardReader.Result top = first.accept("\u00A7a\u00A7l" + BAR);
        check(top != null && top.position() == 1 && top.firstDamage() == 9_000_000L && top.zealots() == 0
                && BossText.formatWeight(ProtectorLoot.weight(top)).equals("250.00"), "first place with no zealots is 250");

        BossLeaderboardReader low = new BossLeaderboardReader();
        low.accept("END STONE PROTECTOR DOWN!");
        low.accept("1st Damager - [VIP] Big - 10,000,000");
        low.accept("Your Damage: 1,000,000 (Position #7)");
        low.accept("Zealots Contributed: 100/100");
        BossLeaderboardReader.Result seventh = low.accept(BAR);
        check(seventh != null && BossText.formatWeight(ProtectorLoot.weight(seventh)).equals("205.00"), "seventh: 100 + 100 + 5");

        BossLeaderboardReader none = new BossLeaderboardReader();
        none.accept("END STONE PROTECTOR DOWN!");
        none.accept("1st Damager - [VIP] Big - 10,000,000");
        BossLeaderboardReader.Result absent = none.accept(BAR);
        check(absent != null && !absent.damaged(), "a player not on the leaderboard did no damage");
        check(absent != null && absent.top().size() == 1 && absent.top().get(0).name().equals("Big"), "a short leaderboard lists who it has");
        check(top != null && top.top().size() == 1 && top.top().get(0).name().equals("Me"), "a name with color codes and no rank");

        //Every leaderboard starts with an empty top three
        reader.accept("END STONE PROTECTOR DOWN!");
        BossLeaderboardReader.Result fresh = reader.accept(BAR);
        check(fresh != null && fresh.top().isEmpty(), "the last leaderboard's damagers are forgotten");

        BossLeaderboardReader runaway = new BossLeaderboardReader();
        runaway.accept("END STONE PROTECTOR DOWN!");
        for (int i = 0; i < 60; i++) runaway.accept("chatter " + i);
        check(runaway.accept(BAR) == null, "an unfinished leaderboard is dropped after too many lines");
        check(new BossLeaderboardReader().accept(null) == null && new BossLeaderboardReader().accept(BAR) == null, "nothing without the header");
    }

    private static void fightClock() {
        check(FightClock.formatMinutes(42_900).equals("0m 42s") && FightClock.formatMinutes(425_000).equals("7m 5s"),
                "stage 4 times in minutes and seconds");
        check(FightClock.formatMinutes(-5).equals("0m 0s") && FightClock.formatMinutes(3_600_000).equals("60m 0s"), "edge times");
        FightClock clock = new FightClock();
        check(!clock.isRunning() && clock.elapsed(5000) == 0, "starts stopped");
        clock.start(1000, true);
        clock.start(3000, false);
        check(clock.isRunning() && clock.fromSpawn() && clock.elapsed(73_400) == 72_400, "the first start counts");
        check(FightClock.format(72_400).equals("1m 12.4s"), "minutes and seconds");
        check(FightClock.format(48_240).equals("48.2s"), "seconds only");
        check(FightClock.format(59_960).equals("1m 0.0s"), "rounding up to a minute");
        check(Math.round(FightClock.dps(8_010_529L, 72_400)) == 110_643, "dps");
        check(FightClock.dps(5, 0) == 0, "no time is no dps");
        clock.reset();
        check(!clock.isRunning() && !clock.fromSpawn(), "reset stops it");

        //A 5 s fight in real time on a lagging server that only got through 80 ticks
        FightClock ticks = new FightClock();
        ticks.start(10_000, 1_000, true);
        check(ticks.elapsed(15_000, 1_080, true) == 4_000, "in server ticks: 80 ticks is 4 s");
        check(ticks.elapsed(15_000, 1_080, false) == 5_000, "in real time: 5 s");
        check(Math.round(FightClock.dps(8_000_000, ticks.elapsed(15_000, 1_080, true))) == 2_000_000,
                "so lag does not lower the DPS");
        FightClock realOnly = new FightClock();
        realOnly.start(10_000, true);
        check(realOnly.elapsed(15_000, 1_080, true) == 5_000, "a clock started without ticks gives real time");
        ticks.reset();
        check(ticks.elapsed(20_000, 2_000, true) == 0, "and reset clears the ticks");
    }

    private static void waypoint() {
        check(GolemWaypoint.visible(GolemStage.AWAKENING, false, false, 2), "stage 4 shows even up close");
        check(!GolemWaypoint.visible(GolemStage.DISTURBED, false, false, 50), "stage 3 does not show");
        check(!GolemWaypoint.visible(null, false, false, 50), "no stage does not show");
        check(GolemWaypoint.visible(GolemStage.SUMMONED, false, false, 10.5), "stage 5 shows from afar");
        check(!GolemWaypoint.visible(GolemStage.SUMMONED, false, false, 10), "stage 5 hides within 10 blocks");
        check(GolemWaypoint.visible(null, true, false, 30) && !GolemWaypoint.visible(null, true, false, 4), "a risen golem with no stage follows the distance");
        check(!GolemWaypoint.visible(GolemStage.SUMMONED, false, true, 50), "nothing after the kill");
    }

    private static void roughCountdown() {
        int grace = GolemTracker.ROUGH_GRACE_READS;
        //Joining at stage 5 with no spawn message: a rough countdown starts after a moment
        GolemTracker tracker = joinedAt(GolemStage.SUMMONED);
        check(!tracker.spawnCountdown().isRunning() && !tracker.isRough(), "no countdown on the join read, in case the golem is already up");
        for (int i = 0; i < grace - 2; i++) tracker.onTabRead(GolemStage.SUMMONED);
        check(!tracker.spawnCountdown().isRunning(), "still waiting just before the grace is over");
        tracker.onTabRead(GolemStage.SUMMONED);
        check(tracker.spawnCountdown().isRunning() && tracker.isRough(), "after the grace a rough countdown runs");
        check(tracker.spawnCountdown().remainingTicks() == GolemTracker.SPAWN_TICKS - grace, "it starts from what is left of the twenty seconds");
        check(!tracker.isSpawned(), "and the golem is not taken as up yet");

        //Seeing the golem ends the guess
        check(tracker.onGolemSeen(), "the golem is seen");
        check(!tracker.spawnCountdown().isRunning() && !tracker.isRough() && tracker.isSpawned(), "the rough countdown is dropped when the golem is up");

        //A golem already up when joining: found within the grace, so no countdown ever starts
        GolemTracker early = joinedAt(GolemStage.SUMMONED);
        early.onGolemSeen();
        for (int i = 0; i < grace * 3; i++) early.onTabRead(GolemStage.SUMMONED);
        check(!early.spawnCountdown().isRunning() && !early.isRough(), "a golem seen in time needs no countdown");

        //The real message wins
        GolemTracker real = joinedAt(GolemStage.SUMMONED);
        for (int i = 0; i < grace; i++) real.onTabRead(GolemStage.SUMMONED);
        check(real.isRough(), "a rough countdown is running");
        check(real.onChat("The ground begins to shake as an End Stone Protector rises from below!"), "then the spawn message comes");
        check(!real.isRough() && real.spawnCountdown().remainingTicks() == GolemTracker.SPAWN_TICKS, "it restarts as a real countdown");

        //The message first: never rough
        ServerClock clock = new ServerClock();
        clock.onSync(0);
        GolemTracker chat = new GolemTracker(clock);
        for (int i = 0; i < GolemTracker.SETTLE_READS; i++) chat.onTabRead(null);
        chat.onChat("The ground begins to shake as an End Stone Protector rises from below!");
        for (int i = 0; i < grace * 2; i++) chat.onTabRead(GolemStage.SUMMONED);
        check(!chat.isRough() && chat.spawnCountdown().remainingTicks() == GolemTracker.SPAWN_TICKS, "a countdown from the message is not touched");

        //Not at stage 5, dead, or a new lobby
        GolemTracker four = joinedAt(GolemStage.AWAKENING);
        for (int i = 0; i < grace * 3; i++) four.onTabRead(GolemStage.AWAKENING);
        check(!four.spawnCountdown().isRunning(), "no guess before stage 5");
        GolemTracker dead = joinedAt(GolemStage.SUMMONED);
        dead.onDeath();
        for (int i = 0; i < grace * 3; i++) dead.onTabRead(GolemStage.SUMMONED);
        check(!dead.spawnCountdown().isRunning() && !dead.isRough(), "no guess for a golem that died");
        check(!new GolemTracker(new ServerClock()).isWaiting() && !joinedAt(GolemStage.SUMMONED).isWaiting(),
                "not between golems while the stage is unknown or the golem is up");
        check(joinedAt(GolemStage.AWAKENING).isWaiting(), "stage 4 is before the next golem");
        GolemTracker lobby = joinedAt(GolemStage.SUMMONED);
        for (int i = 0; i < grace; i++) lobby.onTabRead(GolemStage.SUMMONED);
        lobby.onWorldChanged();
        check(!lobby.spawnCountdown().isRunning() && !lobby.isRough(), "a new lobby forgets the guess");
    }

    //A tracker that has just alerted for a stage read on joining
    private static GolemTracker joinedAt(GolemStage stage) {
        ServerClock clock = new ServerClock();
        clock.onSync(0);
        GolemTracker tracker = new GolemTracker(clock);
        for (int i = 0; i < GolemTracker.SETTLE_READS; i++) tracker.onTabRead(stage);
        tracker.onTabRead(stage);
        tracker.onTabRead(stage);
        return tracker;
    }

    private static void health() {
        check(BossHealth.parseAmount("4.9M") == 4_900_000 && BossHealth.parseAmount("5M") == 5_000_000, "millions");
        check(BossHealth.parseAmount("13,000") == 13_000 && BossHealth.parseAmount("148.2k") == 148_200, "commas and k");
        check(BossHealth.parseAmount("1.2B") == 1_200_000_000.0 && BossHealth.parseAmount("750") == 750, "billions and plain");
        check(BossHealth.parseAmount("abc") == -1 && BossHealth.parseAmount("") == -1 && BossHealth.parseAmount(null) == -1, "not a number");

        BossHealth.Reading tag = BossHealth.fromNameTag("[Lv310]  End Stone Protector 4.9M/5M\u2764 ");
        check(tag != null && tag.current() == 4_900_000 && tag.max() == 5_000_000, "the golem's tag from a recording");
        BossHealth.Reading full = BossHealth.fromNameTag("[Lv310]  End Stone Protector 5M/5M\u2764");
        check(full != null && full.current() == full.max(), "full health");
        BossHealth.Reading zealot = BossHealth.fromNameTag("[Lv73]  Zealot 0/13,000\u2764");
        check(zealot != null && zealot.current() == 0 && zealot.max() == 13_000, "zero with a comma maximum");
        check(BossHealth.fromNameTag("End Stone Protector") == null && BossHealth.fromNameTag(null) == null, "no health in the text");
        check(BossHealth.fromNameTag("Zealot 5M/0\u2764") == null, "a zero maximum is refused");
        BossHealth.Reading over = BossHealth.fromNameTag("Boss 6M/5M\u2764");
        check(over != null && over.current() == 5_000_000, "health above the maximum is cut to it");

        java.util.List<String> none = java.util.List.of();
        BossHealth.Reading hp = BossHealth.fromLines(java.util.List.of("Your Damage: 5,000", "Dragon HP: 4.2M"), none);
        check(hp != null && hp.current() == 4_200_000 && hp.max() == 0, "a scoreboard line with the current health");
        BossHealth.Reading both = BossHealth.fromLines(java.util.List.of("Dragon HP: 4.2M / 9M"), none);
        check(both != null && both.max() == 9_000_000, "a scoreboard line with both");
        check(BossHealth.fromLines(java.util.List.of("Health: 100"), none) != null, "a plain health line on the scoreboard counts");
        check(BossHealth.fromLines(none, java.util.List.of("Health: 1,250", "Dragon_Emperor_: 148.2k\u2764")) == null,
                "tab list health that is not a dragon's is left alone");
        BossHealth.Reading tab = BossHealth.fromLines(none, java.util.List.of("Dragon HP: 3M"));
        check(tab != null && tab.current() == 3_000_000, "a tab line that names a dragon counts");
        BossHealth.Reading first = BossHealth.fromLines(java.util.List.of("HP: 1M"), java.util.List.of("Dragon HP: 3M"));
        check(first != null && first.current() == 1_000_000, "the scoreboard comes first");
        check(BossHealth.fromLines(java.util.List.of("Purse: 1,000", "Combat Wisdom"), none) == null, "other lines give nothing");

        check(BossHealth.format(4_900_000).equals("4.9M") && BossHealth.format(5_000_000).equals("5M"), "short millions");
        check(BossHealth.format(1_250).equals("1.3K") && BossHealth.format(800).equals("800") && BossHealth.format(1.2e9).equals("1.2B"), "short thousands, plain and billions");

        BossHealth bar = new BossHealth();
        check(!bar.isKnown() && bar.fraction() == 0, "nothing read yet");
        bar.feed(new BossHealth.Reading(4_900_000, 5_000_000), "name tag");
        check(bar.isKnown() && Math.abs(bar.fraction() - 0.98) < 1e-9, "98 percent");
        check(bar.valueText().equals("4.9M / 5M (98%)") && bar.source().equals("name tag"), "the text and where it came from");
        BossHealth open = new BossHealth();
        open.feed(new BossHealth.Reading(9_000_000, 0), "scoreboard");
        open.feed(new BossHealth.Reading(4_500_000, 0), "scoreboard");
        check(Math.abs(open.fraction() - 0.5) < 1e-9, "without a stated maximum the most seen is the maximum");
        open.feed(new BossHealth.Reading(4_500_000, 9_000_000), "scoreboard");
        check(Math.abs(open.fraction() - 0.5) < 1e-9, "a stated maximum is used");
        BossHealth fill = new BossHealth();
        fill.feedFraction(0.4, "boss bar");
        check(Math.abs(fill.fraction() - 0.4) < 1e-9 && fill.valueText().equals("40%"), "only a fraction gives a percent");
        fill.feedFraction(1.7, "boss bar");
        check(fill.fraction() == 1.0, "a fraction above 1 is cut");
        bar.reset();
        check(!bar.isKnown() && bar.fraction() == 0 && bar.source().isEmpty(), "reset forgets it");
    }

    private static void dpsText() {
        check(BossText.dps(3_678_100).equals("3,678.1k"), "the example: 3678100 is 3,678.1k");
        check(BossText.dps(3_678_199).equals("3,678.1k") && BossText.dps(3_678_999.9).equals("3,678.9k"), "it is cut, not rounded");
        check(BossText.dps(1000).equals("1.0k") && BossText.dps(12_345.6).equals("12.3k"), "one decimal always");
        check(BossText.dps(25_000_000).equals("25,000.0k"), "millions stay in thousands");
        check(BossText.dps(999.9).equals("999") && BossText.dps(0).equals("0") && BossText.dps(-5).equals("0") && BossText.dps(Double.NaN).equals("0"), "small and odd values");
    }


    private static void tremor() {
        int lag = GolemTracker.S4_LAG_READS;
        //At stage 3 the tremor message means stage 4, before the tab list says so
        GolemTracker tracker = joinedAt(GolemStage.DISTURBED);
        check(tracker.stage() == GolemStage.DISTURBED && tracker.takeChatAlert() == Alert.NONE, "at stage 3 with nothing said");
        check(!tracker.onChat(TREMOR), "the tremor message starts no countdown");
        check(tracker.stage() == GolemStage.AWAKENING && tracker.takeChatAlert() == Alert.STAGE_4, "stage 4 at once, with its alert");
        check(tracker.takeChatAlert() == Alert.NONE, "the alert is given once");
        //The tab list still says stage 3 for a while
        boolean quiet = true;
        for (int i = 0; i < 60; i++) quiet &= tracker.onTabRead(GolemStage.DISTURBED) == Alert.NONE;
        check(quiet && tracker.stage() == GolemStage.AWAKENING, "a lagging tab list does not undo it");
        quiet = true;
        for (int i = 0; i < 5; i++) quiet &= tracker.onTabRead(GolemStage.AWAKENING) == Alert.NONE;
        check(quiet && tracker.stage() == GolemStage.AWAKENING, "the tab list catching up gives no second alert");
        for (int i = 0; i < lag + 5; i++) tracker.onTabRead(GolemStage.AWAKENING);
        check(tracker.stage() == GolemStage.AWAKENING, "and stays at stage 4");

        //Skipping straight on to stage 5 still works
        GolemTracker skip = joinedAt(GolemStage.DISTURBED);
        skip.onChat(TREMOR);
        skip.takeChatAlert();
        skip.onTabRead(GolemStage.SUMMONED);
        check(skip.onTabRead(GolemStage.SUMMONED) == Alert.STAGE_5 && skip.stage() == GolemStage.SUMMONED, "stage 5 follows from the tab list");

        //The message at other stages does nothing
        for (GolemStage stage : new GolemStage[] {GolemStage.DORMANT, GolemStage.AGITATED, GolemStage.AWAKENING, GolemStage.SUMMONED}) {
            GolemTracker other = joinedAt(stage);
            other.takeChatAlert();
            other.onChat(TREMOR);
            check(other.stage() == stage && other.takeChatAlert() == Alert.NONE, "the tremor at " + stage.label() + " changes nothing");
        }
        GolemTracker unknown = new GolemTracker(new ServerClock());
        unknown.onChat(TREMOR);
        check(unknown.stage() == null && unknown.takeChatAlert() == Alert.NONE, "or when no stage is known");

        //A tab list that never catches up wins after a long time
        GolemTracker stuck = joinedAt(GolemStage.DISTURBED);
        stuck.onChat(TREMOR);
        for (int i = 0; i < lag + 10; i++) stuck.onTabRead(GolemStage.DISTURBED);
        check(stuck.stage() == GolemStage.DISTURBED, "after a long wait the tab list is believed again");

        //The spawn message after it
        GolemTracker then = joinedAt(GolemStage.DISTURBED);
        then.onChat(TREMOR);
        then.takeChatAlert();
        check(then.onChat("The ground begins to shake as an End Stone Protector rises from below!") && then.stage() == GolemStage.SUMMONED, "the spawn message still works after it");
        check(then.takeChatAlert() == Alert.STAGE_5, "with its stage 5 alert");
        check(!joinedAt(GolemStage.DISTURBED).onChat(null), "no text is fine");
    }

    private static void lobbyAge() {
        long old = 30 * 24_000L;
        LobbyAge lobby = new LobbyAge();
        boolean early = false;
        check(!tellsWithin(lobby, old, true, 59), "waits for the tab list after a join");
        check(lobby.update(old, true, true), "a lobby of 30 days is old");
        check(!tellsWithin(lobby, old + 24_000, true, 200), "said once per lobby");
        lobby.reset();
        check(tellsWithin(lobby, old, true, 60), "said again in the next lobby");
        lobby.reset();
        check(!tellsWithin(lobby, old - 1, true, 200), "just under 30 days is not old");
        check(lobby.update(old, true, true), "turning 30 days old while you are there counts");
        lobby.reset();
        check(!tellsWithin(lobby, old * 20, false, 200), "only in The End");
        check(!tellsWithin(lobby, old * 20, true, 59) && !lobby.update(old * 20, false, true)
                && !tellsWithin(lobby, old * 20, true, 59), "a tab list still naming the last lobby is not trusted");
        lobby.reset();
        for (int i = 0; i < 200; i++) early |= lobby.update(old * 2, true, false);
        check(!early, "not before stage 4");
        check(lobby.update(old * 2, true, true), "said when stage 4 is reached");
        check(!lobby.update(old * 2, true, false) && !lobby.update(old * 2, true, true), "and not again there");
        check(LobbyAge.message(old).equals("This lobby is 30.0 Days old and may restart"), "the message");
        check(LobbyAge.message(31 * 24_000L + 23_999).equals("This lobby is 31.9 Days old and may restart"),
                "days are cut off, not rounded");
    }

    private static boolean tellsWithin(LobbyAge lobby, long age, boolean inTheEnd, int ticks) {
        for (int i = 0; i < ticks; i++) {
            if (lobby.update(age, inTheEnd, true)) return true;
        }
        return false;
    }

    private static void sharedS4() {
        SharedS4 s4 = new SharedS4();
        check(s4.best() == null && !s4.hasNews(), "shared stage 4: nothing at first");
        s4.observe(3, new SharedS4.Start(0, false));
        check(!s4.hasNews() && s4.own() == null, "shared stage 4: not at stage 3");
        s4.observe(4, new SharedS4.Start(10_000, true));
        check(s4.hasNews() && s4.own().equals(new SharedS4.Start(10_000, true)), "shared stage 4: seen from its start");
        s4.told();
        s4.observe(4, new SharedS4.Start(10_000, true));
        check(!s4.hasNews(), "shared stage 4: told once");
        s4.hear(new SharedS4.Start(1_000, true));
        check(!s4.isFromOthers() && s4.best().startedAt() == 10_000, "shared stage 4: what the player saw wins");
        s4.observe(5, new SharedS4.Start(0, false));
        check(s4.hasNews() && s4.best() == null, "shared stage 4: over");
        s4.hear(new SharedS4.Start(1_000, true));
        s4.observe(4, new SharedS4.Start(90_000, true));
        check(!s4.isFromOthers(), "shared stage 4: nothing old is kept for the next golem");

        s4.reset();
        s4.hear(new SharedS4.Start(5_000, true));
        check(s4.best() == null, "shared stage 4: waits until the tab list shows it");
        s4.observe(SharedS4.UNKNOWN, new SharedS4.Start(0, false));
        s4.observe(4, new SharedS4.Start(60_000, false));
        check(s4.hasNews() && s4.isFromOthers() && s4.best().startedAt() == 5_000, "shared stage 4: joined later, heard from others");
        check(s4.own().startedAt() == 60_000 && !s4.own().seen(), "shared stage 4: only tells its own");
        s4.hear(new SharedS4.Start(30_000, false));
        check(s4.best().seen(), "shared stage 4: an arrival does not replace a witness");
        s4.hear(new SharedS4.Start(6_000, true));
        check(s4.best().startedAt() == 6_000, "shared stage 4: a new answer counts");
        SharedS4.Start mine = new SharedS4.Start(60_010, false);
        check(s4.isFromOthers(s4.bestWith(mine)), "shared stage 4: better than the timer's own arrival");
        SharedS4.Start witnessed = new SharedS4.Start(50_000, true);
        check(s4.bestWith(witnessed) == witnessed && !s4.isFromOthers(witnessed), "shared stage 4: not better than what it saw");
        s4 = joinedAt(60_000);
        check(!s4.isFromOthers() && s4.best().startedAt() == 60_000, "shared stage 4: nobody else there");
        SharedS4.Start late = new SharedS4.Start(80_000, false);
        check(s4.bestWith(late) == s4.own() && !s4.isFromOthers(s4.own()), "shared stage 4: a timer switched on late");
        check(new SharedS4().bestWith(late) == late, "shared stage 4: nothing while sharing is off");
        s4.hear(new SharedS4.Start(70_000, true));
        check(!s4.isFromOthers(), "shared stage 4: cannot begin after the player found it going on");
        s4.hear(new SharedS4.Start(64_000, true));
        check(s4.isFromOthers(), "shared stage 4: apart from slow connections");
        s4 = joinedAt(60_000);
        s4.hear(new SharedS4.Start(61_000, false));
        check(!s4.isFromOthers(), "shared stage 4: the longer of two arrivals");
        s4.hear(new SharedS4.Start(20_000, false));
        check(s4.isFromOthers() && !s4.best().seen(), "shared stage 4: the longer of two arrivals, from others");
        s4.reset();
        check(s4.stage() == SharedS4.UNKNOWN && s4.best() == null && !s4.hasNews(), "shared stage 4: a new lobby");
    }

    private static SharedS4 joinedAt(long time) {
        SharedS4 s4 = new SharedS4();
        s4.observe(4, new SharedS4.Start(time, false));
        return s4;
    }

    private static void stage4Watch() {
        check(GolemStage.find(List.of("Area: The End", "Protector: Awakening")) == GolemStage.AWAKENING
                && GolemStage.find(List.of("[5] Protector", "")) == null, "stage 4 watch: finds the row");
        fight();
    }

    private static final String TREMOR = "You feel a tremor from beneath the earth!";
    private static final String RISES = "The ground begins to shake as an End Stone Protector rises from below!";

    //A fight in a lobby whose tab list can be read at once, with what it told its listeners
    private static GolemFight fightIn(ServerClock clock, List<String> told) {
        GolemFight fight = new GolemFight(clock);
        fight.onStage((reached, start, waited) -> told.add(reached + " " + (start != null) + " " + waited));
        fight.lobbyChanged(true);
        return fight;
    }

    private static void read(GolemFight fight, GolemStage stage, int times, long now) {
        for (int i = 0; i < times; i++) fight.onTabRead(stage, now + i * 50L);
    }

    private static void fight() {
        ServerClock clock = new ServerClock();
        clock.onSync(0);
        List<String> told = new ArrayList<>();
        GolemFight fight = fightIn(clock, told);
        read(fight, GolemStage.DISTURBED, 5, 1_000);
        check(fight.stage4() == null && told.isEmpty(), "golem fight: stage 3");
        fight.onChat(TREMOR, 2_000);
        fight.onTabRead(GolemStage.DISTURBED, 2_050);
        check(new SharedS4.Start(2_000, true).equals(fight.stage4()) && told.equals(List.of("STAGE_4 true 0")),
                "golem fight: stage 4 from the tremor message");
        read(fight, GolemStage.AWAKENING, 100, 2_100);
        check(fight.stage4().startedAt() == 2_000 && told.size() == 1, "golem fight: the tab list does not start it again");
        fight.onChat(RISES, 9_000);
        check(told.getLast().equals("STAGE_5 true 7000") && fight.stage4() == null, "golem fight: stage 5 says how long stage 4 took");
        read(fight, GolemStage.SUMMONED, 5, 9_050);
        check(told.size() == 2 && !fight.isTimed(), "golem fight: stage 5 once, and no fight yet");
        fight.onGolemSeen(20_000, 220);
        fight.onGolemSeen(21_000, 240);
        check(fight.isTimed() && fight.isFromSpawn() && fight.elapsed(30_000, 420) == 10_000, "golem fight: timed from the first sight, in ticks");
        fight.onDeath();
        fight.onGolemSeen(31_000, 440);
        fight.onCountdown(31_000, 440);
        check(!fight.isTimed() && fight.tracker().isDead(), "golem fight: over at the death");

        //The leaderboard is missed, so nothing says the golem died
        fight = fightIn(clock, told);
        read(fight, GolemStage.SUMMONED, 3, 40_000);
        check(told.getLast().equals("STAGE_5 false 0"), "golem fight: joined at stage 5, so nothing was waited");
        fight.onGolemSeen(41_000, 1_000);
        check(fight.isTimed() && !fight.isFromSpawn(), "golem fight: timed from the arrival");
        read(fight, null, 1, 50_000);
        check(fight.isTimed(), "golem fight: a tab list without the line ends nothing");
        read(fight, GolemStage.RESTING, 5, 60_000);
        check(!fight.isTimed(), "golem fight: the next golem ends a fight whose end was missed");
        fight.onGolemSeen(400_000, 8_000);
        check(fight.elapsed(401_000, 8_020) == 1_000, "golem fight: and its own is timed afresh");

        fight = fightIn(clock, told);
        read(fight, GolemStage.AWAKENING, 5, 500_000);
        check(fight.stage4() != null && !fight.stage4().seen() && fight.stage4().startedAt() <= 500_100, "golem fight: joined during stage 4");
        fight.lobbyChanged(false);
        read(fight, GolemStage.AWAKENING, GolemTracker.SETTLE_READS, 510_000);
        check(fight.stage4() == null && fight.tracker().stage() == null, "golem fight: the old lobby's list is not believed");

        SharedS4 shared = new SharedS4();
        shared.observe(3, null);
        check(!shared.hasNews(), "golem sharing: nothing new at stage 3");
        shared.observe(4, new SharedS4.Start(2_000, true));
        check(shared.hasNews() && shared.own().startedAt() == 2_000, "golem sharing: stage 4 is news");
        shared.observe(5, null);
        check(shared.own() == null && shared.stage() == 5, "golem sharing: over");
    }

    private static void labels() {
        check(LabelRules.isDamageNumber("\u00A7e\u2727\u00A76\u00A730,673\u2727") && LabelRules.isDamageNumber("\u272F24,206\u272F"), "damage numbers with symbols");
        check(LabelRules.isDamageNumber("9,797") && LabelRules.isDamageNumber("1.5M") && LabelRules.isDamageNumber("  \u00A7c12k "), "plain, short and spaced numbers");
        check(LabelRules.isDamageNumber("\u272733,203\u2727\u2764") && LabelRules.isDamageNumber("\u272F24,206\u272F\u2764") && LabelRules.isDamageNumber("\u272733,203\u2727\u2764+"), "crits as recorded in game, with a heart");
        check(!LabelRules.isDamageNumber("StormEwe's Tank Zombie 500\u2764"), "a pet's health tag is not a damage number");
        check(!LabelRules.isDamageNumber("Enchanted End Stone x21") && !LabelRules.isDamageNumber("Crystal Fragment x2"), "loot is not a damage number");
        check(!LabelRules.isDamageNumber("BOSS") && !LabelRules.isDamageNumber("") && !LabelRules.isDamageNumber(null), "words, nothing and null");
        check(!LabelRules.isDamageNumber("\u272F") && !LabelRules.isDamageNumber("Tier Boost Core"), "symbols alone and items");

        BossHealth bar = new BossHealth();
        bar.markDead();
        check(!bar.isKnown(), "a boss never seen stays unseen");
        bar.feed(new BossHealth.Reading(172_000, 5_000_000), "name tag");
        bar.markDead();
        check(bar.isKnown() && bar.fraction() == 0 && bar.valueText().equals("0 / 5M (0%)"), "a dead boss shows zero of its maximum");
    }

    private static void check(boolean condition, String what) {
        checks++;
        if (!condition) {
            failed++;
            System.out.println("FAIL: " + what);
        }
    }
}
