package com.qtutils.client.features.players;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * How a player chose to have their QT tag shown to other QTUtils players. Whoever looks at it
 * draws the movement; only the choices are sent. No game code.
 *
 * @param rgb       the color, or {@code -1} if the player's mod did not send one
 * @param secondary the color it moves to and back from, the same as {@code rgb} for one that does not move
 * @param chroma    whether it is a moving rainbow instead
 * @param speed     how fast it moves, in percent
 */
public record PlayerLook(int rgb, int secondary, boolean chroma, int speed) {

    //The speeds a player can pick, which the server checks too
    public static final int NORMAL_SPEED = 100;
    public static final int MIN_SPEED = 10;
    public static final int MAX_SPEED = 200;

    //A player whose mod is too old to send a look
    public static final PlayerLook UNKNOWN = new PlayerLook(-1, -1, false, NORMAL_SPEED);

    private static final Pattern HEX = Pattern.compile("#[0-9A-Fa-f]{6}");

    /**
     * Reads what the server sent.
     *
     * @param color     the color, such as {@code #4300FF}
     * @param secondary the second color, or {@code null} from a server that does not know it
     * @param chroma    whether the tag is a rainbow
     * @param speed     how fast it moves, in percent
     * @return the look, {@link #UNKNOWN} if the color can't be read
     */
    public static PlayerLook of(String color, String secondary, boolean chroma, int speed) {
        if (!isHex(color)) return UNKNOWN;
        int rgb = parse(color);
        return new PlayerLook(rgb, isHex(secondary) ? parse(secondary) : rgb, chroma, Math.clamp(speed, MIN_SPEED, MAX_SPEED));
    }

    //A color as it is sent
    public static String hex(int color) {
        return String.format(Locale.ROOT, "#%06X", color & 0xFFFFFF);
    }

    public boolean isUnknown() {
        return rgb < 0;
    }

    //Whether the color changes over time: the rainbow, or two different colors
    public boolean moves() {
        return !isUnknown() && (chroma || rgb != secondary);
    }

    private static boolean isHex(String color) {
        return color != null && HEX.matcher(color).matches();
    }

    private static int parse(String color) {
        return Integer.parseInt(color.substring(1), 16);
    }
}
