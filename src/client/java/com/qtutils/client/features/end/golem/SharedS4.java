package com.qtutils.client.features.end.golem;

/**
 * When stage 4 began in this lobby: what the player saw, and what other QTUtils players there know.
 * Golem Sharing fills and sends it, and it stays empty while that is off. Golem Tools shows it. Times
 * are in milliseconds on any one clock. No game code.
 */
public final class SharedS4 {

    //No golem line in the tab list, or not read yet
    public static final int UNKNOWN = -1;

    private static final int STAGE_4 = GolemStage.AWAKENING.index();
    //How much later than the player's own arrival a beginning can seem to be from slow connections
    private static final long MARGIN_MS = 5_000;

    /**
     * When stage 4 began.
     *
     * @param startedAt the time
     * @param seen      whether someone was there for it, or else arrived then while it was going on
     */
    public record Start(long startedAt, boolean seen) {}

    private int stage = UNKNOWN;
    private Start own;
    private Start others;
    private boolean news;

    //For a change of lobby
    public void reset() {
        stage = UNKNOWN;
        own = null;
        others = null;
        news = false;
    }

    /**
     * Notes what the player sees. Called every tick.
     *
     * @param now       the golem's stage, 0 to 5, or {@link #UNKNOWN}
     * @param startedAt when the player saw stage 4 begin or arrived during it; ignored at any other stage
     * @param seen      whether they saw it begin
     */
    public void observe(int now, long startedAt, boolean seen) {
        boolean began = now == STAGE_4 && stage != STAGE_4;
        boolean ended = now != STAGE_4 && now != UNKNOWN && stage == STAGE_4;
        if (began || ended) news = true;
        stage = now;
        if (began) own = new Start(startedAt, seen);
        if (now != STAGE_4) own = null;
        if (now != STAGE_4 && now != UNKNOWN) others = null;
    }

    public int stage() {
        return stage;
    }

    //What the player knows themselves, or null. Only this is ever sent, so nobody repeats what they were told
    public Start own() {
        return own;
    }

    //Whether stage 4 began or ended since it was last told
    public boolean hasNews() {
        return news;
    }

    public void told() {
        news = false;
    }

    //Takes in what other players know
    public void hear(Start start) {
        if (stage != UNKNOWN && stage != STAGE_4) return;
        //Whoever saw it may leave, and then only later arrivals are left
        if (others != null && others.seen() && !start.seen()) return;
        others = start;
    }

    //The best that is known, or null while it is not stage 4
    public Start best() {
        return isFromOthers() ? others : own;
    }

    /**
     * Returns when stage 4 began for someone who timed it themselves: their own time, unless more is
     * known here.
     *
     * @param mine what they timed
     * @return {@code mine} or {@link #best}
     */
    public Start bestWith(Start mine) {
        Start known = best();
        if (known == null || mine.seen()) return mine;
        return known.seen() || known.startedAt() < mine.startedAt() ? known : mine;
    }

    //Whether a time from here is another player's
    public boolean isFromOthers(Start start) {
        return start != null && start == others;
    }

    //Whether the best that is known came from another player
    public boolean isFromOthers() {
        if (own == null || own.seen() || others == null) return false;
        //It cannot have begun after the player found it going on
        return others.seen() ? others.startedAt() <= own.startedAt() + MARGIN_MS : others.startedAt() < own.startedAt();
    }
}
