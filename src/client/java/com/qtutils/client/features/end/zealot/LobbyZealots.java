package com.qtutils.client.features.end.zealot;

import com.qtutils.client.features.end.golem.GolemStage;

import java.util.HashSet;
import java.util.Set;

/**
 * Estimates the Zealots the lobby has killed toward the golem's next stage: those seen dying, by the player and by
 * other QTUtils players, and those worked out to have died out of view. Whenever a stage is reached it can be
 * compared with the 1,000 a stage takes. No game code.
 */
public final class LobbyZealots {

    //The Zealots the lobby has to kill for each stage
    public static final int PER_STAGE = 1_000;
    //Ticks after the tremor message during which the stage before it is taken as not updated yet (20 seconds)
    private static final int LAG_TICKS = 400;

    /**
     * A stage that was just reached.
     *
     * @param from     the stage the count was for, or {@code null} if it was not known
     * @param counted  the deaths seen during it
     * @param complete whether it was watched from its beginning, by the player or one they share with, so the
     *                 count can be compared
     * @param total    the estimate the player was shown
     * @param together whether other players' kills are in it
     * @param unseen   the deaths estimated out of the player's own view, see {@link UnseenKills}
     * @param golemUp  how many of the counted deaths came while the last golem was up
     * @param defenders the Obsidian Defenders seen dying, which are not in the count
     * @param skeletons the skeletons seen dying, not in the count either
     */
    public record Step(GolemStage from, int counted, boolean complete, int total, boolean together, int unseen, int golemUp,
                       int defenders, int skeletons) {

        //How far the estimate was off: below 0 when it was too low
        public int difference() {
            return total - PER_STAGE;
        }
    }

    //Tells the deaths that began since the last tick from those still going on
    private static final class Deaths {
        private Set<Integer> dying = new HashSet<>();

        Set<Integer> begun(Set<Integer> now) {
            Set<Integer> begun = new HashSet<>(now);
            begun.removeAll(dying);
            dying = new HashSet<>(now);
            return begun;
        }
    }

    private Deaths zealotDeaths = new Deaths();
    private Deaths defenderDeaths = new Deaths();
    private Deaths skeletonDeaths = new Deaths();
    private GolemStage stage;
    private int count;
    private boolean complete;
    private int lagTicks;
    private Step reached;
    private final ZealotTally tally = new ZealotTally();
    //The estimate, as last worked out
    private int total;
    private int golemUp;
    private int defenders;
    private int skeletons;

    //Starts again for a new lobby
    public void reset() {
        zealotDeaths = new Deaths();
        defenderDeaths = new Deaths();
        skeletonDeaths = new Deaths();
        stage = null;
        lagTicks = 0;
        reached = null;
        begin(false);
    }

    /**
     * Notes the tremor message, which comes at every stage a couple of seconds before the tab list shows it.
     */
    public void onTremor() {
        //Without a stage before it nothing says which one this is, but the new count is complete
        if (stage == null) {
            reached = new Step(null, count, false, count, false, 0, 0, 0, 0);
            begin(true);
            return;
        }
        if (lagTicks > 0 || stage == GolemStage.SUMMONED) return;
        step(GolemStage.values()[stage.index() + 1]);
        lagTicks = LAG_TICKS;
    }

    /**
     * Takes one tick's look at the lobby.
     *
     * @param shown the stage, or {@code null} while it is not known
     * @param now   the entity ids of the Zealots in their death animation
     * @return the ids that were counted now
     */
    public Set<Integer> onTick(GolemStage shown, Set<Integer> now) {
        if (shown != null) follow(shown);
        if (lagTicks > 0) lagTicks--;
        Set<Integer> begun = zealotDeaths.begun(now);
        count += begun.size();
        //Those while the golem is up go toward the next one
        if (stage == GolemStage.SUMMONED) golemUp += begun.size();
        return begun;
    }

    /**
     * Takes one tick's look at the other mobs that might count, to compare. Call it after {@link #onTick}.
     *
     * @param dyingDefenders the entity ids of the Obsidian Defenders in their death animation
     * @param dyingSkeletons those of the nest's skeletons
     */
    public void onOthers(Set<Integer> dyingDefenders, Set<Integer> dyingSkeletons) {
        defenders += defenderDeaths.begun(dyingDefenders).size();
        skeletons += skeletonDeaths.begun(dyingSkeletons).size();
    }

    //Works out the estimate again, which is not needed every tick
    public void refresh() {
        total = tally.total();
    }

    //Where and when the deaths of this stage were, fed by whoever knows
    public ZealotTally tally() {
        return tally;
    }

    private void follow(GolemStage shown) {
        if (shown == stage) {
            lagTicks = 0;
            return;
        }
        if (stage == null) {
            stage = shown;
            return;
        }
        if (lagTicks > 0 && shown.index() == stage.index() - 1) return;
        if (shown.index() == stage.index() + 1) {
            step(shown);
            return;
        }
        //The golem is gone and a new one begins, which the kills since it rose already count for
        boolean next = stage == GolemStage.SUMMONED && shown == GolemStage.RESTING;
        stage = shown;
        //Otherwise something was missed
        if (!next) begin(false);
    }

    private void step(GolemStage next) {
        reached = new Step(stage, count, isComplete(), tally.total(), tally.isTogether(), tally.unseen(), golemUp, defenders, skeletons);
        stage = next;
        begin(true);
    }

    private void begin(boolean fromStart) {
        count = 0;
        total = 0;
        golemUp = 0;
        defenders = 0;
        skeletons = 0;
        complete = fromStart;
        tally.reset();
    }

    //The stage just reached, once, or null
    public Step takeStep() {
        Step step = reached;
        reached = null;
        return step;
    }

    //The stage counted for, or null while it is not known
    public GolemStage stage() {
        return stage;
    }

    //The deaths seen since the stage began, or since the lobby was joined
    public int count() {
        return count;
    }

    //The estimate of all the deaths since then
    public int total() {
        return total;
    }

    //Whether the player saw the stage begin
    public boolean sawBegin() {
        return complete;
    }

    //Whether the stage was watched from its beginning, by the player or one they share with
    public boolean isComplete() {
        return complete || tally.isWhole();
    }
}
