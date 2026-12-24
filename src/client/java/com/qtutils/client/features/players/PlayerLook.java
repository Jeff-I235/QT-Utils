package com.qtutils.client.features.players;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * How a player chose to have their name shown to other QTUtils players. The rainbow is drawn by
 * whoever looks at it; only whether it is on and its speed are sent. No game code.
 *
 * @param rgb    the color, or {@code -1} if the player's mod did not send one
 * @param chroma whether the name is a moving rainbow instead
 * @param speed  how fast the rainbow moves, in percent
 */
public record PlayerLook(int rgb, boolean chroma, int speed) {

    //The speeds a player can pick, which the server checks too
    public static final int NORMAL_SPEED = 100;
    public static final int MIN_SPEED = 10;
    public static final int MAX_SPEED = 200;

    //A player whose mod is too old to send a look
    public static final PlayerLook UNKNOWN = new PlayerLook(-1, false, NORMAL_SPEED);

    private static final Pattern HEX = Pattern.compile("#[0-9A-Fa-f]{6}");

    /**
     * Reads what the server sent.
     *
     * @param color  the color, such as {@code #4300FF}
     * @param chroma whether the name is a rainbow
     * @param speed  how fast the rainbow moves, in percent
     * @return the look, {@link #UNKNOWN} if the color can't be read
     */
    public static PlayerLook of(String color, boolean chroma, int speed) {
        if (color == null || !HEX.matcher(color).matches()) return UNKNOWN;
        return new PlayerLook(Integer.parseInt(color.substring(1), 16), chroma, Math.clamp(speed, MIN_SPEED, MAX_SPEED));
    }

    //The color as it is sent
    public String hex() {
        return String.format(Locale.ROOT, "#%06X", rgb & 0xFFFFFF);
    }

    //The color, or another one if the player's is not known
    public int rgbOr(int other) {
        return rgb < 0 ? other : rgb;
    }
}
