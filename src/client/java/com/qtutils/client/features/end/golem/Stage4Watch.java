package com.qtutils.client.features.end.golem;

import com.qtutils.client.features.util.ServerClock;

/**
 * Finds out when stage 4 begins in a lobby and notes it in {@link SharedS4}, whether or not Golem
 * Tools is on. No game code.
 */
public final class Stage4Watch {

    private final GolemTracker tracker;
    private final SharedS4 stage4;
    private long startedAt;
    private boolean seen;

    /**
     * Creates the watch.
     *
     * @param clock  the server clock
     * @param stage4 where to note it
     */
    public Stage4Watch(ServerClock clock, SharedS4 stage4) {
        this.tracker = new GolemTracker(clock);
        this.stage4 = stage4;
    }

    /**
     * Starts again for a new lobby.
     *
     * @param freshList whether the tab list is new too, so it cannot still show the old lobby
     */
    public void lobbyChanged(boolean freshList) {
        tracker.onWorldChanged(freshList);
        stage4.reset();
    }

    public void onChat(String text, long now) {
        tracker.onChat(text);
        //The tremor message comes a couple of seconds before the tab list shows it
        if (tracker.takeChatAlert() == GolemTracker.Alert.STAGE_4) begin(now, true);
    }

    //Takes the stage in the tab list, or null, once a tick
    public void onTick(GolemStage reading, long now) {
        GolemStage before = tracker.stage();
        //With no stage before it, the lobby was joined during stage 4
        if (tracker.onTabRead(reading) == GolemTracker.Alert.STAGE_4) begin(now, before != null);
        GolemStage stage = tracker.stage();
        stage4.observe(stage == null ? SharedS4.UNKNOWN : stage.index(), startedAt, seen);
    }

    private void begin(long now, boolean seen) {
        this.startedAt = now;
        this.seen = seen;
    }
}
