package com.qtutils.client.features.golem;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reads the text of a loot armor stand, or of the item it holds, and says which golem drop it
 * shows and how many. No game code.
 */
public final class GolemLootParser {

    /**
     * One drop that was read.
     *
     * @param item  what it is
     * @param count how many
     */
    public record Drop(GolemLootItem item, int count) {}

    private static final Pattern FORMATTING = Pattern.compile("\u00A7.");
    //A count in front: "5x Enchanted End Stone", "+5 Enchanted End Stone", "5 Enchanted End Stone"
    private static final Pattern COUNT_FIRST = Pattern.compile("^\\+?(\\d[\\d,]*)\\s*x?\\s+(.+)$");
    //A count behind: "Enchanted End Stone x5", "Enchanted End Stone (5)"
    private static final Pattern COUNT_LAST = Pattern.compile("^(.+?)\\s*(?:x\\s*(\\d[\\d,]*)|\\((\\d[\\d,]*)\\))$");
    //The pet level or the stack mark in front of a name
    private static final Pattern LEVEL = Pattern.compile("^\\[lvl \\d+]\\s*");
    //Hypixel's message for a shard that went straight into the Hunting Box
    private static final Pattern SHARD_MESSAGE = Pattern.compile(
            "(?i)^SHARD!\\s*Your contribution earned you the (?:(\\d+)x?\\s+)?(?:End\\s?Stone) Protector Shards?!?");
    private static final Pattern MAGIC_FIND = Pattern.compile("\\s*\\(\\+\\d+.*$");

    /** Not used: every method is static. */
    private GolemLootParser() {
    }

    /**
     * Reads one text.
     *
     * @param text       the stand's name or the item's name, with or without formatting
     * @param stackCount how many items the stand holds, used when the text has no count; at least 1
     * @return the drop, or {@code null} if the text is not golem loot
     */
    public static Drop parse(String text, int stackCount) {
        if (text == null) return null;
        String plain = FORMATTING.matcher(text).replaceAll("").trim();
        plain = MAGIC_FIND.matcher(plain).replaceAll("").trim();
        if (plain.isEmpty()) return null;
        int count = 0;
        String name = plain;
        Matcher first = COUNT_FIRST.matcher(plain);
        Matcher last = COUNT_LAST.matcher(plain);
        if (first.matches()) {
            count = number(first.group(1));
            name = first.group(2);
        } else if (last.matches()) {
            count = number(last.group(2) != null ? last.group(2) : last.group(3));
            name = last.group(1);
        }
        String normalized = LEVEL.matcher(name.toLowerCase(Locale.ROOT).trim()).replaceAll("");
        GolemLootItem item = GolemLootItem.fromName(normalized);
        if (item == null && count > 0) {
            //The count may have been part of the name, such as a book's level
            item = GolemLootItem.fromName(LEVEL.matcher(plain.toLowerCase(Locale.ROOT)).replaceAll(""));
            if (item != null) count = 0;
        }
        if (item == null) return null;
        return new Drop(item, count > 0 ? count : Math.max(1, stackCount));
    }

    /**
     * Reads a chat line for the shard the golem gives straight to the Hunting Box.
     *
     * @param line one chat line
     * @return how many shards the line announces, 0 if it is another line
     */
    public static int shardsIn(String line) {
        if (line == null) return 0;
        Matcher matcher = SHARD_MESSAGE.matcher(FORMATTING.matcher(line).replaceAll("").trim());
        if (!matcher.find()) return 0;
        int count = matcher.group(1) == null ? 1 : number(matcher.group(1));
        return Math.max(1, count);
    }

    private static int number(String digits) {
        try {
            return Math.min(1_000_000, Integer.parseInt(digits.replace(",", "")));
        } catch (NumberFormatException exception) {
            return 0;
        }
    }
}
