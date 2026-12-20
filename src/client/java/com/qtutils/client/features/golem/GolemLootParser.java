package com.qtutils.client.features.golem;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reads the floating loot labels the golem leaves where it died, and the chat line for the shard
 * that goes straight to the Hunting Box. A label is given with its legacy color codes, such as
 * {@code §5Crystal Fragment §8x2}, since the color tells an Epic Golem pet from a Legendary one.
 * No game code.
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
    //A count behind the name: "Crystal Fragment x2", "Crystal Fragment (2)"
    private static final Pattern COUNT_LAST = Pattern.compile("^(.+?)\\s*(?:x\\s*(\\d[\\d,]*)|\\((\\d[\\d,]*)\\))$");
    //A count in front of the name: "2x Crystal Fragment"
    private static final Pattern COUNT_FIRST = Pattern.compile("^(\\d[\\d,]*)\\s*x\\s+(.+)$");
    //A pet label: "[Lvl 1] Golem"
    private static final Pattern PET = Pattern.compile("(?i)^\\[lvl \\d+]\\s*golem$");
    private static final String EPIC_CODE = "\u00A75";
    private static final String LEGENDARY_CODE = "\u00A76";
    //Hypixel's message for a shard that went straight into the Hunting Box
    private static final Pattern SHARD_MESSAGE = Pattern.compile(
            "(?i)^SHARD!\\s*Your contribution earned you the (?:(\\d+)x?\\s+)?End\\s?Stone Protector Shards?!?");

    //Minecraft's 16 chat colors, in the order of their legacy codes 0 to f
    private static final int[] LEGACY_COLORS = {
            0x000000, 0x0000AA, 0x00AA00, 0x00AAAA, 0xAA0000, 0xAA00AA, 0xFFAA00, 0xAAAAAA,
            0x555555, 0x5555FF, 0x55FF55, 0x55FFFF, 0xFF5555, 0xFF55FF, 0xFFFF55, 0xFFFFFF};
    private static final String LEGACY_CODES = "0123456789abcdef";

    private GolemLootParser() {
    }

    /**
     * Finds the legacy code of one of Minecraft's 16 chat colors, so a label can be written as
     * {@code §5Crystal Fragment}.
     *
     * @param rgb the color
     * @return the code letter, or 0 for any other color
     */
    public static char legacyCode(int rgb) {
        int plain = rgb & 0xFFFFFF;
        for (int i = 0; i < LEGACY_COLORS.length; i++) {
            if (LEGACY_COLORS[i] == plain) return LEGACY_CODES.charAt(i);
        }
        return 0;
    }

    /**
     * Reads one loot label.
     *
     * @param label the label with its color codes, or plain text
     * @return the drop, or {@code null} if the label is not golem loot
     */
    public static Drop parse(String label) {
        if (label == null) return null;
        String plain = FORMATTING.matcher(label).replaceAll("").trim();
        if (plain.isEmpty()) return null;
        int count = 1;
        String name = plain;
        Matcher last = COUNT_LAST.matcher(plain);
        Matcher first = COUNT_FIRST.matcher(plain);
        if (last.matches()) {
            name = last.group(1);
            count = number(last.group(2) != null ? last.group(2) : last.group(3));
        } else if (first.matches()) {
            count = number(first.group(1));
            name = first.group(2);
        }
        GolemLootItem item = itemFor(name.trim(), label);
        if (item == null || count <= 0) return null;
        return new Drop(item, count);
    }

    //The item a plain name stands for; the color only matters for the pet
    private static GolemLootItem itemFor(String name, String label) {
        String lower = name.toLowerCase(Locale.ROOT);
        if (PET.matcher(name).matches()) {
            if (label.contains(LEGENDARY_CODE + "Golem")) return GolemLootItem.LEGENDARY_GOLEM_PET;
            if (label.contains(EPIC_CODE + "Golem")) return GolemLootItem.EPIC_GOLEM_PET;
            return null;
        }
        //The golem's own name tag, such as "[Lv310] End Stone Protector 5M/5M", is not loot
        if (lower.contains("protector") && !lower.contains("shard")) return null;
        if (lower.equals("enchanted end stone")) return GolemLootItem.ENCHANTED_END_STONE;
        if (lower.equals("crystal fragment")) return GolemLootItem.CRYSTAL_FRAGMENT;
        if (lower.equals("tier boost core")) return GolemLootItem.TIER_BOOST_CORE;
        //The golem drops no other book
        if (lower.contains("protection vii") || lower.equals("enchanted book")) return GolemLootItem.PROTECTION_VII;
        if (lower.equals("pearlescent dye")) return GolemLootItem.PEARLESCENT_DYE;
        if (lower.equals("end stone rose")) return GolemLootItem.END_STONE_ROSE;
        if (lower.contains("end stone protector shard") || lower.contains("endstone protector shard")) {
            return GolemLootItem.PROTECTOR_SHARD;
        }
        return null;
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
        return matcher.group(1) == null ? 1 : Math.max(1, number(matcher.group(1)));
    }

    private static int number(String digits) {
        try {
            return Math.min(1_000_000, Integer.parseInt(digits.replace(",", "")));
        } catch (NumberFormatException exception) {
            return 0;
        }
    }
}
