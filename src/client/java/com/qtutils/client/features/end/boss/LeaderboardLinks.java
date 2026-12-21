package com.qtutils.client.features.end.boss;

import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;

import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Makes the player names on the golem and dragon leaderboards clickable: a click runs
 * {@code /pv <name>}, the profile viewer. The line looks exactly as it did, with no hover text;
 * only the name itself, not the rank before it, gets the click. It is the player's own click that
 * sends the command, as with any link in chat.
 */
public final class LeaderboardLinks {

    //"1st Damager - [MVP+] Name - 1,234": the name is group 1; the rank is optional and the name has no spaces
    private static final Pattern LINE = Pattern.compile(
            "^\\s*\\d+(?:st|nd|rd|th) Damager - (?:\\[[^\\]]+\\]\\s*)?(\\w{1,16})\\s+- [\\d,]+\\s*$",
            Pattern.CASE_INSENSITIVE);

    private LeaderboardLinks() {
    }

    /**
     * Finds the player's name on a leaderboard line.
     *
     * @param plain the line without formatting
     * @return the name, or {@code null} if the line is not a damager line
     */
    public static String nameIn(String plain) {
        if (plain == null) return null;
        Matcher match = LINE.matcher(plain);
        return match.matches() ? match.group(1) : null;
    }

    /**
     * Returns the line with its player name clickable. The text and every color stay as they were.
     *
     * @param message the leaderboard line
     * @return the line with the click, or the same message if it is not a damager line
     */
    public static Component link(Component message) {
        String plain = message.getString();
        Matcher match = LINE.matcher(plain);
        if (!match.matches()) return message;
        int from = match.start(1);
        int to = match.end(1);
        ClickEvent click = new ClickEvent.RunCommand("/pv " + match.group(1));
        MutableComponent out = Component.empty();
        int[] position = {0};
        message.visit((style, text) -> {
            int start = position[0];
            int end = start + text.length();
            position[0] = end;
            int cutFrom = Math.max(start, from) - start;
            int cutTo = Math.min(end, to) - start;
            if (cutFrom >= cutTo) {
                out.append(piece(text, style));
                return Optional.empty();
            }
            out.append(piece(text.substring(0, cutFrom), style));
            out.append(piece(text.substring(cutFrom, cutTo), style.withClickEvent(click)));
            out.append(piece(text.substring(cutTo), style));
            return Optional.empty();
        }, Style.EMPTY);
        return out;
    }

    //A piece of text with a style; nothing for an empty piece
    private static Component piece(String text, Style style) {
        return text.isEmpty() ? Component.empty() : Component.literal(text).setStyle(style);
    }
}
