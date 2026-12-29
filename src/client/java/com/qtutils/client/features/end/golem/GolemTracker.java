package com.qtutils.client.features.end.golem;

import com.qtutils.client.features.util.ServerClock;
import com.qtutils.client.features.util.TickCountdown;

import java.util.regex.Pattern;

/**
 * Follows one lobby's End Stone Protector: its stage, its spot and the spawn countdown.
 * <p>
 * It is fed what the game shows (the tab list line, chat, a change of world) and says when the
 * lobby just became worth an alert. It never touches the game itself, so it can be tested alone.
 */
public final class GolemTracker {

    //What the lobby just reached, if anything
    public enum Alert { NONE, STAGE_4, STAGE_5 }

    //Server ticks from the spawn message to the golem rising (20 seconds)
    public static final int SPAWN_TICKS = 400;
    //Tab reads (one a tick) ignored after a change of world on the same connection, while the old lobby's list may still be showing
    public static final int SETTLE_READS = 10;
    //Reads in a row that must agree before a new stage is believed
    public static final int CONFIRM_READS = 2;
    //Reads in a row without the golem's line before it is taken as gone (2 seconds)
    public static final int MISSING_READS = 40;
    //Reads (ticks) after the spawn message during which a lower stage in the tab list is taken as not updated yet
    public static final int LAG_READS = 200;
    //Reads (ticks) at stage 5 with no spawn countdown and no golem in sight before a rough countdown starts, so a golem that is already up is found first
    public static final int ROUGH_GRACE_READS = 20;
    //Reads (ticks) after the tremor message during which a stage 3 in the tab list is taken as not updated yet (20 seconds)
    public static final int S4_LAG_READS = 400;

    private static final Pattern PROTECTOR_NAME = Pattern.compile("(?i)end\\s?stone\\s+protector");
    //Hypixel says this at every step the golem takes; at stage 3 it means stage 4
    private static final Pattern TREMOR_MESSAGE = Pattern.compile("(?i)tremor\\s+from\\s+beneath\\s+the\\s+earth");
    private static final Pattern SPAWN_MESSAGE = Pattern.compile("(?i)protector\\s+rises\\s+from\\s+(?:below|beneath)");

    private final TickCountdown countdown;
    private GolemStage stage;
    private GolemSpot spot;
    private GolemStage candidate;
    private int candidateReads;
    private int missingReads;
    private int settleReads = SETTLE_READS;
    private boolean spawned;
    private boolean dead;
    private boolean fromChat;
    private int chatReads;
    //Whether the tremor message put the golem at stage 4 before the tab list did
    private boolean s4FromChat;
    private int s4ChatReads;
    //Whether the countdown was started by joining at stage 5 and not by the spawn message, so it is only a rough guide
    private boolean rough;
    private int roughReads;
    private Alert chatAlert = Alert.NONE;

    /**
     * Creates a tracker.
     *
     * @param clock the server clock the spawn countdown runs on
     */
    public GolemTracker(ServerClock clock) {
        this.countdown = new TickCountdown(clock);
    }

    /**
     * Takes one reading of the tab list.
     *
     * @param reading the stage the tab list shows, or {@code null} if it has no golem line
     * @return the alert to give, if the lobby just reached stage 4 or 5
     */
    public Alert onTabRead(GolemStage reading) {
        Alert alert = read(reading);
        watchRough();
        return alert;
    }

    //Counts the reads spent at stage 5 with nothing known about the spawn; after the grace, a countdown from what is left of the 20 seconds is the best guess
    private void watchRough() {
        boolean unknown = stage == GolemStage.SUMMONED && !fromChat && !dead && !spawned
                && !countdown.isRunning() && !countdown.isFinished();
        if (!unknown) {
            roughReads = 0;
            return;
        }
        if (++roughReads < ROUGH_GRACE_READS) return;
        countdown.start(SPAWN_TICKS - ROUGH_GRACE_READS);
        rough = true;
        roughReads = 0;
    }

    private Alert read(GolemStage reading) {
        if (settleReads > 0) {
            settleReads--;
            return Alert.NONE;
        }
        if (reading == null) {
            candidate = null;
            candidateReads = 0;
            if (stage != null && ++missingReads >= MISSING_READS) forget();
            return Alert.NONE;
        }
        missingReads = 0;
        if (fromChat) {
            //The spawn message came first; the tab list catches up a moment later
            chatReads++;
            if (reading == GolemStage.SUMMONED || chatReads > LAG_READS) {
                fromChat = false;
            } else if (reading.index() < GolemStage.SUMMONED.index()) {
                return Alert.NONE;
            }
        }
        if (s4FromChat) {
            //The tremor message came first; the tab list shows stage 4 a moment later
            s4ChatReads++;
            if (reading.index() >= GolemStage.AWAKENING.index() || s4ChatReads > S4_LAG_READS) {
                s4FromChat = false;
            } else {
                return Alert.NONE;
            }
        }
        if (reading == stage) {
            candidate = null;
            candidateReads = 0;
            return Alert.NONE;
        }
        if (reading != candidate) {
            candidate = reading;
            candidateReads = 1;
        } else {
            candidateReads++;
        }
        if (candidateReads < CONFIRM_READS) return Alert.NONE;

        GolemStage previous = stage;
        stage = reading;
        candidate = null;
        candidateReads = 0;
        if (!stage.hasBody()) spot = null;
        if (stage.index() < GolemStage.AWAKENING.index()) countdown.cancel();
        //A stage below 5 is a new golem, so the old fight is over
        if (stage != GolemStage.SUMMONED) {
            spawned = false;
            dead = false;
        }
        if (stage == GolemStage.AWAKENING && previous != GolemStage.AWAKENING) return Alert.STAGE_4;
        if (stage == GolemStage.SUMMONED && previous != GolemStage.SUMMONED) return Alert.STAGE_5;
        return Alert.NONE;
    }

    /**
     * Tells whether a name tag belongs to the spawned golem. Its tag has the name between a level
     * and its health, like {@code [Lv310] End Stone Protector 5M/5M}.
     *
     * @param name the tag's text
     * @return {@code true} if it names the End Stone Protector
     */
    public static boolean isProtectorName(String name) {
        return name != null && PROTECTOR_NAME.matcher(name).find();
    }

    /**
     * Starts again for a new world or lobby.
     */
    public void onWorldChanged() {
        onWorldChanged(false);
    }

    /**
     * Starts again for a new world or lobby.
     *
     * @param freshList {@code true} when the tab list is new too, as on a new connection, so it
     *                  cannot still show the old lobby and is read at once
     */
    public void onWorldChanged(boolean freshList) {
        forget();
        settleReads = freshList ? 0 : SETTLE_READS;
    }

    /**
     * Notes that the risen golem was seen, which also covers joining a lobby after it spawned,
     * when there is no head and no spawn message.
     *
     * @return {@code true} if this is the first sight of it
     */
    public boolean onGolemSeen() {
        if (dead || spawned) return false;
        spawned = true;
        //A rough countdown was only a guess; the golem is up, so it is over
        if (rough) {
            countdown.cancel();
            rough = false;
        }
        return true;
    }

    /**
     * Notes that the golem was killed. Nothing about it shows until the lobby moves on to a new
     * golem or a new world.
     */
    public void onDeath() {
        dead = true;
        spawned = false;
        spot = null;
        rough = false;
        countdown.cancel();
    }

    /**
     * Tells whether the golem has risen and is still alive.
     *
     * @return {@code true} once it was seen or its countdown ran out
     */
    public boolean isSpawned() {
        return !dead && (spawned || countdown.isFinished());
    }

    /**
     * Tells whether the golem was killed in this lobby and no new one has started.
     *
     * @return {@code true} if it was
     */
    public boolean isDead() {
        return dead;
    }

    //Whether the lobby is at a stage before the golem rises
    public boolean isWaiting() {
        return stage != null && stage != GolemStage.SUMMONED;
    }

    private void forget() {
        stage = null;
        spot = null;
        candidate = null;
        candidateReads = 0;
        missingReads = 0;
        spawned = false;
        dead = false;
        fromChat = false;
        chatReads = 0;
        s4FromChat = false;
        s4ChatReads = 0;
        roughReads = 0;
        rough = false;
        chatAlert = Alert.NONE;
        countdown.cancel();
    }

    /**
     * Looks at a chat line for the message that starts the spawn countdown. That message also
     * means the golem is at stage 5.
     *
     * @param text the line without formatting
     * @return {@code true} if the countdown was started
     */
    public boolean onChat(String text) {
        if (text == null) return false;
        if (isTremor(text)) {
            onTremor();
            return false;
        }
        if (!SPAWN_MESSAGE.matcher(text).find()) return false;
        countdown.start(SPAWN_TICKS);
        rough = false;
        s4FromChat = false;
        //The message is the server saying the golem is at stage 5, before the tab list shows it
        if (!dead && stage != GolemStage.SUMMONED) {
            stage = GolemStage.SUMMONED;
            candidate = null;
            candidateReads = 0;
            fromChat = true;
            chatReads = 0;
            chatAlert = Alert.STAGE_5;
        }
        return true;
    }

    //Whether a chat line is the tremor message
    public static boolean isTremor(String text) {
        return text != null && TREMOR_MESSAGE.matcher(text).find();
    }

    //The tremor message comes at every stage; only from stage 3 does it mean the golem is awake, and then the
    //stage is set at once, as the spawn message does for stage 5, because the tab list is a couple of seconds behind
    private void onTremor() {
        if (stage != GolemStage.DISTURBED) return;
        stage = GolemStage.AWAKENING;
        candidate = null;
        candidateReads = 0;
        spawned = false;
        dead = false;
        s4FromChat = true;
        s4ChatReads = 0;
        chatAlert = Alert.STAGE_4;
    }

    /**
     * Takes the alert the spawn message caused, if it has not been taken yet.
     *
     * @return the alert, {@link Alert#NONE} if there is none
     */
    public Alert takeChatAlert() {
        Alert alert = chatAlert;
        chatAlert = Alert.NONE;
        return alert;
    }

    /**
     * Returns the stage the lobby is at.
     *
     * @return the stage, or {@code null} if the tab list shows none
     */
    public GolemStage stage() {
        return stage;
    }

    /**
     * Returns where the golem's body is.
     *
     * @return the spot, or {@code null} if not found yet
     */
    public GolemSpot spot() {
        return spot;
    }

    /**
     * Sets where the golem's body was found. Ignored when there is no body.
     *
     * @param found the spot
     */
    public void setSpot(GolemSpot found) {
        if (hasBody()) spot = found;
    }

    /**
     * Tells whether the golem's body is in the ground and its spot is still being looked for.
     *
     * @return {@code true} if a search is wanted
     */
    public boolean needsSpot() {
        return hasBody() && spot == null;
    }

    /**
     * Tells whether the golem has a body in the world: a head in the ground or the risen golem.
     *
     * @return {@code true} if there is something to find
     */
    public boolean hasBody() {
        if (dead) return false;
        return isSpawned() || (stage != null && stage.hasBody());
    }

    /**
     * Tells whether the spawn countdown is only a guess: it was started by joining at stage 5, not
     * by the spawn message, so the real spawn is at most that far off.
     *
     * @return {@code true} for a rough countdown
     */
    public boolean isRough() {
        return rough;
    }

    /**
     * Returns the spawn countdown.
     *
     * @return the countdown
     */
    public TickCountdown spawnCountdown() {
        return countdown;
    }
}
