package com.qtutils.client.features.end.zealot;

import com.qtutils.client.features.end.golem.GolemStage;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.Set;

//Checks for counting the lobby's Zealots toward a golem stage
public final class LobbyZealotsTest {

    private static int checks;
    private static int failed;

    public static void main(String[] args) {
        LobbyZealots lobby = new LobbyZealots();
        lobby.onTick(null, Set.of(1));
        lobby.onTick(GolemStage.AGITATED, Set.of(1, 2));
        lobby.onTick(GolemStage.AGITATED, Set.of(2));
        check(lobby.count() == 2, "each death counts once");
        check(!lobby.isComplete() && lobby.takeStep() == null, "joined midway");
        lobby.onTick(GolemStage.AGITATED, Set.of());
        lobby.onTick(GolemStage.AGITATED, Set.of(2));
        check(lobby.count() == 3, "an id used again is another Zealot");

        lobby.onTremor();
        LobbyZealots.Step step = lobby.takeStep();
        check(step.from() == GolemStage.AGITATED && step.counted() == 3 && !step.complete(), "a stage not seen from its start");
        check(lobby.takeStep() == null, "a step is told once");
        check(lobby.count() == 0 && lobby.isComplete() && lobby.stage() == GolemStage.DISTURBED, "the next one is");
        lobby.onTick(GolemStage.AGITATED, Set.of(2, 5));
        check(lobby.stage() == GolemStage.DISTURBED && lobby.count() == 1, "the tab list lags, a death before the tremor stays out");
        lobby.onTremor();
        check(lobby.takeStep() == null, "the same tremor twice");
        lobby.onTick(GolemStage.DISTURBED, Set.of(5, 6));
        check(lobby.takeStep() == null && lobby.count() == 2, "the tab list catching up is no new stage");

        lobby.onTick(GolemStage.AWAKENING, Set.of(6));
        step = lobby.takeStep();
        check(step.complete() && step.counted() == 2 && step.difference() == -1000, "a stage by the tab list alone");
        lobby.onTick(GolemStage.SUMMONED, Set.of(7));
        check(lobby.takeStep().from() == GolemStage.AWAKENING && lobby.count() == 1, "kills while the golem is up count for the next one");
        lobby.onTremor();
        check(lobby.stage() == GolemStage.SUMMONED && lobby.takeStep() == null, "no stage after the last");
        lobby.onTick(GolemStage.RESTING, Set.of(8));
        check(lobby.takeStep() == null && lobby.isComplete() && lobby.count() == 2, "a new golem begins");
        lobby.onTick(GolemStage.DISTURBED, Set.of());
        check(lobby.takeStep() == null && !lobby.isComplete() && lobby.count() == 0, "a jump cannot be compared");

        lobby.reset();
        check(lobby.stage() == null && !lobby.isComplete(), "another lobby");
        lobby.onTremor();
        lobby.takeStep();
        lobby.onTick(GolemStage.DORMANT, Set.of(1));
        check(lobby.isComplete() && lobby.count() == 1 && lobby.takeStep() == null, "a tremor before the tab list is known");
        golemKills();
        total();
        unseenKills();
        shared();
        lines();
        pooled();
        System.out.println(checks + " checks, " + failed + " failed");
        if (failed > 0) System.exit(1);
    }

    private static void golemKills() {
        LobbyZealots lobby = new LobbyZealots();
        lobby.onTick(GolemStage.SUMMONED, Set.of(1, 2));
        check(lobby.onTick(GolemStage.RESTING, Set.of(2, 4)).equals(Set.of(4)), "the kills counted now are told");
        check(lobby.count() == 3 && !lobby.isComplete(), "joined while the golem was up");
        lobby.onTremor();
        LobbyZealots.Step step = lobby.takeStep();
        check(step.golemUp() == 2 && step.counted() == 3, "those while it was up are told apart");
        lobby.onOthers(Set.of(20, 21), Set.of(30));
        lobby.onOthers(Set.of(21, 22), Set.of(30));
        lobby.onTick(GolemStage.DORMANT, Set.of());
        lobby.onTremor();
        step = lobby.takeStep();
        check(step.golemUp() == 0 && step.counted() == 0, "and only at its first stage");
        check(step.defenders() == 3 && step.skeletons() == 1, "other mobs are counted apart");
        lobby.onTremor();
        check(lobby.total() == 0, "a new stage starts at 0");
    }

    //100 deaths in view, seen from the hideout for five minutes
    private static void total() {
        LobbyZealots lobby = new LobbyZealots();
        lobby.onTick(GolemStage.DORMANT, Set.of());
        for (int id = 0; id < 100; id++) lobby.onTick(GolemStage.DORMANT, Set.of(id));
        for (int second = 0; second < 300; second++) lobby.tally().watch(20 * second, -516, -270);
        for (int kill = 0; kill < 100; kill++) lobby.tally().onKill(0, -516, -270);
        check(lobby.count() == 100 && lobby.total() == 0, "the estimate waits for its turn");
        lobby.refresh();
        int shown = lobby.total();
        check(shown > 100, "and has the kills out of view");
        lobby.onTremor();
        LobbyZealots.Step step = lobby.takeStep();
        check(step.total() == shown && step.unseen() == shown - 100 && !step.together(), "a stage reports what was shown");
        lobby.refresh();
        check(lobby.total() == 0, "the next one has none of it");
        lobby.tally().answered(1, 2, 400, true);
        check(lobby.isComplete() && lobby.sawBegin(), "seen by both");
        lobby.reset();
        check(!lobby.isComplete(), "a new lobby starts over");
        lobby.onTick(GolemStage.DORMANT, Set.of());
        lobby.tally().answered(1, 2, 400, true);
        lobby.refresh();
        check(lobby.isComplete() && !lobby.sawBegin() && lobby.total() == 400, "another player saw the stage begin");
    }

    //Kills as a lobby this busy makes them, seen from one place for some minutes
    private static ZealotTally lobby(double x, double z, double busy, int minutes) {
        ZealotTally tally = new ZealotTally();
        for (int second = 0; second < minutes * 60; second++) tally.watch(20 * second, x, z);
        //The Hideout's four busiest squares
        double[][] spots = {{-22, -12, 11.8}, {-22, -11, 10.1}, {-24, -10, 10.1}, {-22, -13, 8.7}};
        for (double[] spot : spots) {
            for (int kill = 0; kill < Math.round(spot[2] * busy * minutes); kill++) {
                tally.onKill(0, (spot[0] + 0.5) * 24, (spot[1] + 0.5) * 24);
            }
        }
        return tally;
    }

    private static void unseenKills() {
        long square = UnseenKills.squareAt(-590, -270);
        check(UnseenKills.seenFrom(square, -588, -276) == 1 && UnseenKills.seenFrom(square, -688, -376) == 1, "in view, also in a corner");
        check(UnseenKills.seenFrom(square, -700, -276) == 0.5, "half a square in view");
        check(UnseenKills.seenFrom(square, -720, -276) == 0 && UnseenKills.seenFrom(square, -588, -400) == 0, "out of view either way");
        check(new UnseenKills().estimate() == 0 && new ZealotTally().total() == 0, "nothing is known at first");
        double busy = lobby(-516, -270, 1, 5).unseen();
        double quiet = lobby(-516, -270, 0.5, 5).unseen();
        check(busy > 0 && Math.abs(quiet - busy / 2) < busy * 0.05, "a lobby half as busy gets half the estimate");
        check(lobby(-516, -270, 0, 5).unseen() == 0, "a lobby where nothing dies gets none");
        check(lobby(-598, -282, 1, 5).unseen() < busy / 4, "in the middle little is out of view");
        ZealotTally again = lobby(-516, -270, 1, 5);
        again.reset();
        check(again.total() == 0, "a new stage starts from nothing");
        again.onKill(0, 500, 500);
        check(again.unseen() == 0 && again.seen() == 1, "a kill outside the map says nothing about the rest");
    }

    //50 seconds in each of the slots, and one kill in it
    private static ZealotTally watched(int from, int to) {
        ZealotTally tally = new ZealotTally();
        for (int slot = from; slot <= to; slot++) {
            for (int second = 0; second < 50; second++) tally.watch(slot * 1000L + 20, -611, -266);
            tally.onKill(slot * 1000L - 40, -611, -266);
        }
        return tally;
    }

    private static void shared() {
        ZealotTally tally = watched(10, 10);
        check(!tally.isUntold() && tally.tell().isEmpty(), "a slot going on is not told");
        tally = watched(10, 13);
        check(tally.isUntold(), "finished ones are news");
        List<ZealotTally.Slot> sent = tally.tell();
        check(sent.size() == 3 && sent.getFirst().number() == 10 && sent.getFirst().seconds() == 50, "the finished slots");
        int view = 0;
        int kills = 0;
        for (int square = 0; square < sent.getFirst().squares(); square++) {
            view = Math.max(view, sent.getFirst().view(square));
            kills += sent.getFirst().kills(square) + (square == 0 ? sent.getFirst().more() : 0);
        }
        check(view == 50 && kills == 1, "what is in one");
        check(!tally.isUntold() && tally.tell().size() == 3, "sent again until it arrived");
        tally.answered(10, 12, -1, true);
        check(tally.tell().isEmpty() && !tally.isTogether() && !tally.isWhole(), "nobody else told any");
        tally.answered(8, 12, 300, true);
        check(tally.isTogether() && tally.isWhole() && tally.total() >= 301 && tally.total() < 310, "the others' total and what came since");
        tally.forgetOthers();
        check(tally.total() < 20, "alone again");

        //Two kills in the same slot each time, of which the player saw half
        tally = new ZealotTally();
        for (int slot = 10; slot <= 80; slot++) {
            for (int second = 0; second < 50; second++) tally.watch(slot * 1000L, -611, -266);
            tally.onKill(slot * 1000L, 500, 500);
        }
        tally.answered(10, 69, 120, true);
        check(tally.total() == 142, "the kills since are taken to be as far off as those before");
        tally.answered(5, 69, 200, true);
        check(tally.total() == 211, "but not when the total has slots from before the player came");

        tally.tellNothing();
        tally = watched(10, 13);
        tally.tell();
        tally.tellNothing();
        tally.answered(5, 9, 200, false);
        check(tally.tell().size() == 3, "slots whose check-in failed go out again");
        tally.answered(5, 12, 300, false);
        check(tally.tell().isEmpty(), "until they are there");
        tally = watched(10, 13);
        tally.tell();
        tally.heard(5, 12, 300, false);
        check(tally.isTogether() && tally.tell().size() == 3, "news from the server are no answer, so they are sent again");
        tally.answered(5, 12, 300, false);
        tally.heard(12, 12, 50, false);
        check(tally.isTogether() && tally.tell().isEmpty(), "nor do they mean that it started again");
        tally.answered(12, 12, 50, false);
        check(!tally.isTogether() && tally.tell().size() == 3, "a server that started again is told everything");

        tally = watched(10, 60);
        check(tally.tell().size() == 40, "no more at once than the server takes");
        tally.answered(10, 49, -1, true);
        check(tally.tell().size() == 10, "the rest the next time");
        tally = watched(10, 260);
        for (int time = 0; time < 7; time++) {
            tally.tell();
            tally.answered(80, 259, 900, true);
        }
        check(tally.isTogether() && tally.tell().isEmpty(), "the server forgets the start of a very long stage");
    }

    private static void lines() {
        LobbyZealotLines.Place kill = new LobbyZealotLines.Place("mini69BV", 670020, 371587, -587.1, -315);
        check(kill.equals(LobbyZealotLines.Place.read(kill.write())), "a kill is read as it was written");
        LobbyZealotLines.Reached end = new LobbyZealotLines.Reached("mini69BV", 670020, -1, true);
        check(end.equals(LobbyZealotLines.Reached.read(end.write())), "and a stage");
        check(LobbyZealotLines.Place.read("something else") == null, "other lines are left out");
    }

    //A player's recording of a stage in which the Nest and the Hideout were busy, seen from one place from a second on
    private static List<String> recording(double x, double z, int since, int seconds) {
        List<String> lines = new ArrayList<>();
        Random lobby = new Random(5);
        Random eyes = new Random(Double.hashCode(x));
        int id = 1000;
        for (int second = 0; second < seconds; second++) {
            long clock = (500 + second / 50) * 1000L + 20;
            if (second >= since) lines.add("0\tLZAT\t" + new LobbyZealotLines.Place("mini1A", clock, 0, x, z).write());
            for (int kill = 0; kill < 2; kill++) {
                //Anywhere from the far west to the Hideout's east side
                double killX = -740 + lobby.nextDouble() * 230;
                double killZ = -300 + lobby.nextDouble() * 40;
                boolean seen = eyes.nextDouble() < UnseenKills.seenFrom(UnseenKills.squareAt(killX, killZ), x, z);
                id++;
                if (seen && second >= since) {
                    lines.add("0\tLZKILL\t" + new LobbyZealotLines.Place("mini1A", clock, id, killX, killZ).write());
                }
            }
        }
        lines.add("0\tLZSTAGE\t" + new LobbyZealotLines.Reached("mini1A", (500 + seconds / 50) * 1000L, 2, since == 0).write());
        return lines;
    }

    private static void pooled() {
        PoolZealots.Stage gate = PoolZealots.read(recording(-560, -280, 0, 500)).get(0);
        PoolZealots.Stage west = PoolZealots.read(recording(-690, -280, 0, 500)).get(0);
        PoolZealots.Stage late = PoolZealots.read(recording(-561, -280, 400, 500)).get(0);
        int alone = PoolZealots.pool(List.of(gate)).seen();
        int together = PoolZealots.pool(List.of(gate, west)).seen();
        check(alone < 850 && PoolZealots.pool(List.of(west)).seen() < 850, "neither sees all 1,000");
        check(together > 970 && together <= 1000, "together they do, and count none twice");
        check(PoolZealots.byId(gate, west) <= 1000 && PoolZealots.byId(gate, west) >= together, "by id as well");
        check(PoolZealots.pool(List.of(gate, gate)).seen() == alone, "two in one place see no more than one");
        check(!late.complete && PoolZealots.isSame(gate, late), "one who joined late is in the same stage");
        check(PoolZealots.pool(List.of(late, gate)).seen() >= alone - 5, "and gets the kills from before");
        List<String> left = new ArrayList<>(recording(-560, -280, 0, 100));
        left.remove(left.size() - 1);
        String elsewhere = "0\tLZAT\t" + new LobbyZealotLines.Place("mini2B", 9000, 0, 0, 0).write();
        left.add(elsewhere);
        left.add("0\tLZSTAGE\t" + new LobbyZealotLines.Reached("mini2B", 9000, 3, false).write());
        PoolZealots.Stage other = PoolZealots.read(left).get(0);
        check(other.kills.isEmpty() && !PoolZealots.isSame(gate, other), "another lobby begins from nothing");
    }

    private static void check(boolean ok, String what) {
        checks++;
        if (ok) return;
        failed++;
        System.out.println("FAILED: " + what);
    }
}
