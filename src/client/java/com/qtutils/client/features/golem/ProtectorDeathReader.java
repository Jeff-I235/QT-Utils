package com.qtutils.client.features.golem;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reads the leaderboard Hypixel prints when the End Stone Protector dies, one chat line at a
 * time, and gives the result once the closing line arrives. No game code.
 */
public final class ProtectorDeathReader {

    /**
     * What the leaderboard said.
     *
     * @param position    the player's damage placement, 0 if the player dealt no damage
     * @param damage      the player's damage
     * @param firstDamage first place's damage
     * @param zealots     the Zealots the player contributed
     */
    public record Result(int position, long damage, long firstDamage, int zealots) {

        /**
         * Tells whether the player hit the golem.
         *
         * @return {@code true} if the leaderboard had a line for the player
         */
        public boolean damaged() {
            return position > 0;
        }

        /**
         * Returns the player's loot weight.
         *
         * @return the weight
         */
        public double weight() {
            return ProtectorLoot.weight(position, damage, firstDamage, zealots);
        }
    }

    //More lines than the leaderboard has; past this an unfinished one is dropped
    private static final int MAX_LINES = 40;

    private static final Pattern HEADER = Pattern.compile("(?i)^END\\s?STONE PROTECTOR DOWN!?$");
    private static final Pattern DAMAGER = Pattern.compile("(?i)^(\\d+)(?:st|nd|rd|th) Damager - .+ - ([\\d,]+)$");
    private static final Pattern YOURS = Pattern.compile("(?i)^Your Damage: ([\\d,]+) \\(Position #(\\d+)\\)");
    private static final Pattern ZEALOTS = Pattern.compile("(?i)^Zealots Contributed: (\\d+)");
    private static final Pattern FORMATTING = Pattern.compile("\u00A7.");
    //The bar above and below the leaderboard
    private static final char BAR = '\u25AC';

    private boolean reading;
    private int lines;
    private int position;
    private long damage;
    private long firstDamage;
    private int zealots;

    /**
     * Reads one chat line.
     *
     * @param raw the line, with or without formatting codes
     * @return the result when this line closed the leaderboard, else {@code null}
     */
    public Result accept(String raw) {
        if (raw == null) return null;
        String line = FORMATTING.matcher(raw).replaceAll("").trim();
        if (HEADER.matcher(line).matches()) {
            start();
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
            return new Result(position, damage, first, zealots);
        }
        Matcher match = DAMAGER.matcher(line);
        if (match.matches()) {
            if (Integer.parseInt(match.group(1)) == 1) firstDamage = number(match.group(2));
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
        return null;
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
