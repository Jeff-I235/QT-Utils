package com.qtutils.client.features.end.slayer;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reads the name tags around a Voidgloom Seraph. Each is an armor stand of its own: the name with
 * its health or shield hits, the time left, and whose boss it is. No game code.
 */
public final class VoidgloomTag {

    //The name tag's entity id is the boss's plus this
    public static final int NAME_OFFSET = 1;
    //The timer's entity id is the boss's plus this
    public static final int TIMER_OFFSET = 2;
    //The owner tag's entity id is the boss's plus 3 to 8, so a little further is looked at
    public static final int MAX_OWNER_OFFSET = 12;

    private static final Pattern NAME = Pattern.compile("Voidgloom Seraph (I{1,3}|IV)\\b");
    private static final Pattern HITS = Pattern.compile("(\\d{1,4}) Hits?$");
    private static final Pattern TIME = Pattern.compile("(\\d{1,2}):(\\d{2})");
    //A name that ends in s may get only an apostrophe
    private static final Pattern OWNER = Pattern.compile("(\\w{1,16})'s? SLAYER BOSS");

    private VoidgloomTag() {}

    //The boss's tier, 1 to 4, or 0 if this is not its tag
    public static int tier(String text) {
        Matcher matcher = NAME.matcher(text);
        if (!matcher.find()) return 0;
        return matcher.group(1).equals("IV") ? 4 : matcher.group(1).length();
    }

    //The shield hits left, or -1 when the tag shows health instead
    public static int hits(String text) {
        Matcher matcher = HITS.matcher(text.trim());
        return matcher.find() ? Integer.parseInt(matcher.group(1)) : -1;
    }

    //Where the shield hits start in the tag, or -1 when it shows health instead
    public static int hitsStart(String text) {
        Matcher matcher = HITS.matcher(text.stripTrailing());
        return matcher.find() ? matcher.start() : -1;
    }

    //The time left like 3:59, or an empty string if this is not the timer
    public static String time(String text) {
        Matcher matcher = TIME.matcher(text.trim());
        return matcher.matches() ? Integer.parseInt(matcher.group(1)) + ":" + matcher.group(2) : "";
    }

    //The seconds in a time like 3:59, or -1 if it is empty
    public static int seconds(String time) {
        Matcher matcher = TIME.matcher(time);
        return matcher.matches() ? Integer.parseInt(matcher.group(1)) * 60 + Integer.parseInt(matcher.group(2)) : -1;
    }

    //Whose boss the tag says it is, or null if it is another tag
    public static String owner(String text) {
        Matcher matcher = OWNER.matcher(text.trim());
        return matcher.matches() ? matcher.group(1) : null;
    }
}
