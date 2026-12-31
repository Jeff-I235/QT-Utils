package com.qtutils.client.features.end.dragon;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Follows one lobby's dragon from chat: the Summoning Eyes placed, how many were yours, when the
 * eighth goes in, which dragon spawned, when it dies and when the egg is back. No game code.
 */
public final class DragonTracker {

    /**
     * What a chat line meant.
     */
    public enum Event { NONE, EYE, ALL_EYES, SPAWNED, DIED, EGG }

    //Server ticks from the eighth eye to the spawn; 13 fights logged took 9.5 to 10.5 seconds
    public static final long SPAWN_TICKS = 200;
    //Server ticks from a death to the egg; 570 of 657 waits logged took 60 or 61 seconds, none less than 59
    public static final long EGG_TICKS = 1200;

    private static final Pattern FORMATTING = Pattern.compile("\u00A7.");
    private static final Pattern EYE = Pattern.compile(
            "^\u262C (\\S+) placed a (?:powerful )?Summoning Eye!(?: Brace yourselves!)? \\((\\d)/8\\)$");
    private static final Pattern SPAWN = Pattern.compile("^\u262C The (\\w+) Dragon has spawned!$");
    private static final Pattern RECOVERED = Pattern.compile("^(?:\u262C )?You recovered a Summoning Eye!$");
    private static final Pattern DIED = Pattern.compile("^\\w+ DRAGON DOWN!$");
    private static final Pattern EGG = Pattern.compile("^\u262C The Dragon Egg has spawned!$");
    private static final String YOU = "You";

    private int placed;
    private int yours;
    private DragonType type;

    /**
     * Reads one chat line.
     *
     * @param line the line, with or without formatting codes
     * @return what it meant
     */
    public Event onChat(String line) {
        if (line == null) return Event.NONE;
        String plain = FORMATTING.matcher(line).replaceAll("").trim();
        Matcher eye = EYE.matcher(plain);
        if (eye.matches()) {
            //The altar was full or the dragon up, so this eye is for the next one and the last leaderboard was missed
            if (type != null || placed >= 8) onDeath();
            placed = Integer.parseInt(eye.group(2));
            if (eye.group(1).equals(YOU)) yours++;
            return placed >= 8 ? Event.ALL_EYES : Event.EYE;
        }
        if (RECOVERED.matcher(plain).matches()) {
            placed = Math.max(0, placed - 1);
            yours = Math.max(0, yours - 1);
            return Event.NONE;
        }
        if (DIED.matcher(plain).matches()) return Event.DIED;
        if (EGG.matcher(plain).matches()) return Event.EGG;
        Matcher spawn = SPAWN.matcher(plain);
        if (spawn.matches()) {
            DragonType spawned = DragonType.fromName(spawn.group(1));
            if (spawned != null) {
                type = spawned;
                return Event.SPAWNED;
            }
        }
        return Event.NONE;
    }

    /**
     * Returns how many eyes are in the altar.
     *
     * @return 0 to 8
     */
    public int placed() {
        return placed;
    }

    /**
     * Returns how many eyes you placed for this dragon, as far as this lobby's chat has shown.
     *
     * @return the count
     */
    public int yours() {
        return yours;
    }

    /**
     * Returns the dragon that spawned.
     *
     * @return the dragon, or {@code null} before the spawn message
     */
    public DragonType type() {
        return type;
    }

    /**
     * Forgets the dragon after it died, so the next one starts counting again.
     */
    public void onDeath() {
        placed = 0;
        yours = 0;
        type = null;
    }

    /**
     * Forgets everything, for a new lobby.
     */
    public void reset() {
        onDeath();
    }
}
