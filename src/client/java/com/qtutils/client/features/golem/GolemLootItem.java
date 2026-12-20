package com.qtutils.client.features.golem;

import java.util.List;
import java.util.Locale;

/**
 * Something the End Stone Protector can drop, and the names it goes by on the armor stands that
 * show the loot. No game code.
 */
public enum GolemLootItem {
    ENCHANTED_END_STONE("Enchanted End Stone", true, "enchanted end stone"),
    CRYSTAL_FRAGMENT("Crystal Fragment", true, "crystal fragment"),
    TIER_BOOST_CORE("Tier Boost Core", true, "tier boost core"),
    PROTECTION_VII("Protection VII Book", true, "protection vii", "protection 7"),
    PROTECTOR_SHARD("End Stone Protector Shard", true, "end stone protector shard", "endstone protector shard"),
    PEARLESCENT_DYE("Pearlescent Dye", true, "pearlescent dye"),
    //Left out of the loot pool since, but kept for the player's older counts
    END_STONE_ROSE("End Stone Rose", false, "end stone rose"),
    GOLEM_PET("Golem Pet", false, "golem pet");

    private final String display;
    private final boolean alwaysShown;
    private final List<String> names;

    GolemLootItem(String display, boolean alwaysShown, String... names) {
        this.display = display;
        this.alwaysShown = alwaysShown;
        this.names = List.of(names);
    }

    /**
     * Returns the name shown to the player.
     *
     * @return the name
     */
    public String display() {
        return display;
    }

    /**
     * Tells whether the tracker lists the item even when none was found.
     *
     * @return {@code true} for the current loot pool
     */
    public boolean alwaysShown() {
        return alwaysShown;
    }

    /**
     * Returns the key the item is saved under.
     *
     * @return a lower case key
     */
    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }

    /**
     * Finds the item a plain, lower case name stands for.
     *
     * @param normalized the name without formatting, in lower case
     * @return the item, or {@code null} if it is not golem loot
     */
    public static GolemLootItem fromName(String normalized) {
        for (GolemLootItem item : values()) {
            for (String name : item.names) {
                if (normalized.contains(name)) return item;
            }
        }
        return null;
    }

    /**
     * Finds the item with a saved key.
     *
     * @param key the key
     * @return the item, or {@code null}
     */
    public static GolemLootItem fromKey(String key) {
        for (GolemLootItem item : values()) {
            if (item.key().equals(key)) return item;
        }
        return null;
    }
}
