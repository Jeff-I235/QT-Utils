package com.qtutils.client.features.price;

import java.util.Map;
import java.util.StringJoiner;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Names an item the way the price server does. The rules must stay the same as in the server's
 * {@code Item.java}, or an item gets no price or another item's.
 */
public final class PriceKey {

    private static final Pattern PET_TYPE = Pattern.compile("\"type\"\\s*:\\s*\"([^\"]+)\"");
    private static final Pattern PET_TIER = Pattern.compile("\"tier\"\\s*:\\s*\"([^\"]+)\"");

    private PriceKey() {
    }

    //A pet by type and rarity; its level is not part of the key. Null if the pet data can't be read
    public static String pet(String petInfo) {
        Matcher type = PET_TYPE.matcher(petInfo);
        Matcher tier = PET_TIER.matcher(petInfo);
        if (!type.find() || !tier.find()) return null;
        return "PET;" + type.group(1) + ";" + tier.group(1);
    }

    //A potion by effect and level
    public static String potion(String effect, int level) {
        return "POTION;" + effect + ";" + level;
    }

    /**
     * Names an item that is told apart by what is on it: an enchanted book or a rune.
     *
     * @param id     the SkyBlock id
     * @param levels each enchantment or rune with its level
     * @return the key, with the names in alphabetical order
     */
    public static String withLevels(String id, Map<String, Integer> levels) {
        StringJoiner joined = new StringJoiner(",");
        new TreeMap<>(levels).forEach((name, level) -> joined.add(name + ":" + level));
        return id + ";" + joined;
    }
}
