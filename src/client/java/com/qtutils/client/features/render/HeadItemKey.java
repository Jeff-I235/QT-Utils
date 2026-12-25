package com.qtutils.client.features.render;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Tells one SkyBlock item from every other, so it is known as the same one after Hypixel changed its
 * skin. No game code.
 */
final class HeadItemKey {

    private static final Pattern PET_ID = Pattern.compile("\"uniqueId\"\\s*:\\s*\"([^\"]+)\"");

    private HeadItemKey() {
    }

    /**
     * Returns the item's own id.
     *
     * @param uuid    the item's uuid, or an empty string
     * @param petInfo the data of a pet, or an empty string
     * @return the id, or an empty string if it has none
     */
    static String of(String uuid, String petInfo) {
        Matcher pet = PET_ID.matcher(petInfo);
        return pet.find() ? pet.group(1) : uuid;
    }
}
