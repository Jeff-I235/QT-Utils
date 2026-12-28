package com.qtutils.client.features.end.boss;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A loot label taken apart: what it names and how many. No game code.
 *
 * @param name  the name without formatting or count
 * @param count how many, 1 if the label does not say and 0 if the number makes no sense
 */
public record LootCount(String name, int count) {

    private static final int MOST = 1_000_000;
    private static final Pattern FORMATTING = Pattern.compile("\u00A7.");
    //A count behind the name: "Crystal Fragment x2", "Crystal Fragment (2)"
    private static final Pattern COUNT_LAST = Pattern.compile("^(.+?)\\s*(?:x\\s*(\\d[\\d,]*)|\\((\\d[\\d,]*)\\))$");
    //A count in front of the name: "2x Crystal Fragment"
    private static final Pattern COUNT_FIRST = Pattern.compile("^(\\d[\\d,]*)\\s*x\\s+(.+)$");

    //Reads a label, with or without its color codes
    public static LootCount of(String label) {
        String plain = plain(label);
        Matcher last = COUNT_LAST.matcher(plain);
        if (last.matches()) return new LootCount(last.group(1).trim(), number(last.group(2) != null ? last.group(2) : last.group(3)));
        Matcher first = COUNT_FIRST.matcher(plain);
        if (first.matches()) return new LootCount(first.group(2).trim(), number(first.group(1)));
        return new LootCount(plain, 1);
    }

    //A text without its color codes
    public static String plain(String text) {
        return FORMATTING.matcher(text).replaceAll("").trim();
    }

    //A number with commas, or 0 if it is too long to be one
    public static int number(String digits) {
        try {
            return Math.min(MOST, Integer.parseInt(digits.replace(",", "")));
        } catch (NumberFormatException exception) {
            return 0;
        }
    }
}
