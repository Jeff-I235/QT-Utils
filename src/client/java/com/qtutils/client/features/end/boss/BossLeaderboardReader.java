package com.qtutils.client.features.end.boss;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reads the leaderboard Hypixel prints when the End Stone Protector dies, one chat line at a
 * time, and gives the result once the closing line arrives. {@link #forDragons()} reads the same
 * leaderboard after a dragon dies. No game code.
 */
public final class BossLeaderboardReader {

    /**
     * What the leaderboard said.
     *
     * @param position    the player's damage placement, 0 if the player dealt no damage
     * @param damage      the player's damage
     * @param firstDamage first place's damage
     * @param zealots     the Zealots the player contributed
     * @param top         the top damagers the leaderboard listed, first place first
     * @param boss        the word before DRAGON DOWN! for a dragon, such as OLD, else empty
     * @param essence     the Dragon Essence the leaderboard gave the player, 0 for none
     */
    public record Result(int position, long damage, long firstDamage, int zealots, List<Damager> top, String boss,
                         int essence) {

        public Result {
            top = List.copyOf(top);
        }

        /**
         * Tells whether the player hit the golem.
         *
         * @return {@code true} if the leaderboard had a line for the player
         */
        public boolean damaged() {
            return position > 0;
        }
    }

    /**
     * One of the top damagers on the leaderboard.
     *
     * @param place  the placement, 1 to 3
     * @param name   the player's name, without the rank
     * @param damage the damage they dealt
     */
    public record Damager(int place, String name, long damage) {
    }

    //More lines than the leaderboard has; past this an unfinished one is dropped
    private static final int MAX_LINES = 40;

    private static final Pattern GOLEM_HEADER = Pattern.compile("(?i)^END\\s?STONE PROTECTOR DOWN!?$");
    private static final Pattern DRAGON_HEADER = Pattern.compile("(?i)^([A-Z]+) DRAGON DOWN!?$");
    private static final Pattern DAMAGER = Pattern.compile("(?i)^(\\d+)(?:st|nd|rd|th) Damager - (.+) - ([\\d,]+)$");
    private static final Pattern RANK = Pattern.compile("^\\[[^\\]]+\\]\\s*");
    private static final Pattern YOURS = Pattern.compile("(?i)^Your Damage: ([\\d,]+) \\(Position #(\\d+)\\)");
    private static final Pattern ZEALOTS = Pattern.compile("(?i)^Zealots Contributed: (\\d+)");
    private static final Pattern ESSENCE = Pattern.compile("(?i)^\\+(\\d+) Dragon Essence$");
    private static final Pattern FORMATTING = Pattern.compile("\u00A7.");
    //The bar above and below the leaderboard
    private static final char BAR = '\u25AC';

    private final Pattern header;
    private boolean reading;
    private String boss = "";
    private int essence;
    private int lines;
    private int position;
    private long damage;
    private long firstDamage;
    private int zealots;
    private final List<Damager> top = new ArrayList<>();

    /**
     * Creates a reader for the End Stone Protector's leaderboard.
     */
    public BossLeaderboardReader() {
        this(GOLEM_HEADER);
    }

    private BossLeaderboardReader(Pattern header) {
        this.header = header;
    }

    /**
     * Creates a reader for the leaderboard after a dragon dies.
     *
     * @return the reader
     */
    public static BossLeaderboardReader forDragons() {
        return new BossLeaderboardReader(DRAGON_HEADER);
    }

    /**
     * Reads one chat line.
     *
     * @param raw the line, with or without formatting codes
     * @return the result when this line closed the leaderboard, else {@code null}
     */
    public Result accept(String raw) {
        if (raw == null) return null;
        String line = FORMATTING.matcher(raw).replaceAll("").trim();
        Matcher opened = header.matcher(line);
        if (opened.matches()) {
            start();
            boss = opened.groupCount() > 0 ? opened.group(1).toUpperCase(Locale.ROOT) : "";
            return null;
        }
        if (!reading) return null;
        if (++lines > MAX_LINES) {
            reading = false;
            return null;
        }
        if (isBar(line)) {
            reading = false;
            long first = firstDamage > 0 ? firstDamage : position == 1 ? damage : 0;
            top.sort(Comparator.comparingInt(Damager::place));
            return new Result(position, damage, first, zealots, top, boss, essence);
        }
        Matcher match = DAMAGER.matcher(line);
        if (match.matches()) {
            int place = Integer.parseInt(match.group(1));
            long dealt = number(match.group(3));
            if (place == 1) firstDamage = dealt;
            String name = RANK.matcher(match.group(2).trim()).replaceFirst("");
            if (top.size() < 3) top.add(new Damager(place, name, dealt));
            return null;
        }
        match = YOURS.matcher(line);
        if (match.find()) {
            damage = number(match.group(1));
            position = Integer.parseInt(match.group(2));
            return null;
        }
        match = ZEALOTS.matcher(line);
        if (match.find()) zealots = Integer.parseInt(match.group(1));
        match = ESSENCE.matcher(line);
        if (match.matches()) essence = (int) Math.min(Integer.MAX_VALUE, number(match.group(1)));
        return null;
    }

    /**
     * Tells whether a leaderboard has been opened and not closed yet.
     *
     * @return {@code true} between the header line and the closing bar
     */
    public boolean isReading() {
        return reading;
    }

    /**
     * Forgets a leaderboard that was being read, for a change of lobby.
     */
    public void reset() {
        reading = false;
    }

    private void start() {
        reading = true;
        lines = 0;
        position = 0;
        damage = 0;
        firstDamage = 0;
        zealots = 0;
        essence = 0;
        top.clear();
    }

    private static boolean isBar(String line) {
        if (line.length() < 8) return false;
        for (int i = 0; i < line.length(); i++) {
            if (line.charAt(i) != BAR) return false;
        }
        return true;
    }

    private static long number(String digits) {
        try {
            return Long.parseLong(digits.replace(",", ""));
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}
