package com.qtutils.client.features.end.golem;

import com.qtutils.client.features.end.boss.FightClock;
import com.qtutils.client.features.end.golem.GolemTracker.Alert;
import com.qtutils.client.features.util.ServerClock;

import java.util.ArrayList;
import java.util.List;

/**
 * Follows one lobby's golem for everything that needs it: its stage, how long stage 4 has lasted and how long the fight has.
 * {@link GolemWatch} feeds it what the game shows. No game code.
 */
public final class GolemFight {

    //Told when stage 4 or 5 is reached
    public interface StageListener {

        /**
         * Called before anything of stage 4 is forgotten.
         *
         * @param reached {@code STAGE_4} or {@code STAGE_5}
         * @param stage4  when stage 4 began, or {@code null} if stage 5 was reached without it being seen
         * @param waited  at stage 5, how long stage 4 took in milliseconds as far as the player was there; 0 if it was not seen
         */
        void onStage(Alert reached, SharedS4.Start stage4, long waited);
    }

    private final GolemTracker tracker;
    private final FightClock fightClock = new FightClock();
    private final List<StageListener> listeners = new ArrayList<>();
    private SharedS4.Start stage4;

    public GolemFight(ServerClock clock) {
        this.tracker = new GolemTracker(clock);
    }

    //Subscribes to the golem reaching stage 4 and 5, told in the order of subscribing
    public void onStage(StageListener listener) {
        listeners.add(listener);
    }

    //The stage, the spot and the spawn countdown
    public GolemTracker tracker() {
        return tracker;
    }

    //When stage 4 began, or when the player arrived during it, or null while it is another stage
    public SharedS4.Start stage4() {
        return stage4;
    }

    //Whether a fight is being timed
    public boolean isTimed() {
        return fightClock.isRunning();
    }

    //Whether the time covers the whole fight, and not only since the player arrived
    public boolean isFromSpawn() {
        return fightClock.fromSpawn();
    }

    //How long the fight has lasted in server ticks, as milliseconds, so a lagging server does not lower the DPS
    public long elapsed(long now, long ticks) {
        return fightClock.elapsed(now, ticks, true);
    }

    /**
     * Starts again for a new lobby.
     *
     * @param freshList whether the tab list is new too, so it cannot still show the old lobby
     */
    public void lobbyChanged(boolean freshList) {
        tracker.onWorldChanged(freshList);
        fightClock.reset();
        stage4 = null;
    }

    //Looks for the spawn and tremor messages, which come a couple of seconds before the tab list shows the stage
    public void onChat(String text, long now) {
        tracker.onChat(text);
        reached(tracker.takeChatAlert(), true, now);
    }

    /**
     * Takes the stage in the tab list. Call every tick.
     *
     * @param reading the stage, or {@code null} if there is none
     * @param now     the time in milliseconds
     */
    public void onTabRead(GolemStage reading, long now) {
        GolemStage before = tracker.stage();
        //With no stage before it, the lobby was joined during stage 4
        reached(tracker.onTabRead(reading), before != null, now);
        if (tracker.stage() != GolemStage.AWAKENING) stage4 = null;
        //The lobby is on to the next golem and the last leaderboard was missed
        if (fightClock.isRunning() && tracker.isWaiting()) fightClock.reset();
    }

    //Notes that the risen golem is in sight. The first time starts the fight, unless the countdown did
    public void onGolemSeen(long now, long ticks) {
        if (!tracker.onGolemSeen()) return;
        //Seen rising after the spawn message; otherwise the time is from when the player arrived
        boolean sawSpawn = tracker.spawnCountdown().isRunning() || tracker.spawnCountdown().isFinished();
        fightClock.start(now, ticks, sawSpawn);
    }

    //Starts the fight when the countdown runs out, if the golem was not seen first. Call every tick, after looking for it
    public void onCountdown(long now, long ticks) {
        if (fightClock.isRunning() || tracker.isDead() || !tracker.spawnCountdown().isFinished()) return;
        //A rough countdown ending says nothing about when the fight began, so it is timed from the arrival
        fightClock.start(now, ticks, !tracker.isRough());
    }

    public void onDeath() {
        fightClock.reset();
        tracker.onDeath();
    }

    private void reached(Alert alert, boolean seen, long now) {
        if (alert == Alert.NONE) return;
        if (alert == Alert.STAGE_4 && stage4 == null) stage4 = new SharedS4.Start(now, seen);
        long waited = alert == Alert.STAGE_5 && stage4 != null ? Math.max(0, now - stage4.startedAt()) : 0;
        for (StageListener listener : listeners) listener.onStage(alert, stage4, waited);
        if (alert == Alert.STAGE_5) stage4 = null;
    }
}
