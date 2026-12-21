package com.qtutils.client.features.end.golem;

import java.util.Locale;

/**
 * Something the End Stone Protector can drop, with the color its name has in the game. No game code.
 */
public enum GolemLootItem {
    //Enchanted End Stone, Crystal Fragments and the shard come with nearly every kill, so a drop rate says nothing
    ENCHANTED_END_STONE("Enchanted End Stone", Rarity.UNCOMMON, true, true, false),
    CRYSTAL_FRAGMENT("Crystal Fragment", Rarity.EPIC, true, true, false),
    TIER_BOOST_CORE("Tier Boost Core", Rarity.LEGENDARY, false, true, true),
    PROTECTION_VII("Protection VII Book", Rarity.CHROMA, false, true, true),
    PROTECTOR_SHARD("End Stone Protector Shard", Rarity.LEGENDARY, false, true, false),
    PEARLESCENT_DYE("Pearlescent Dye", Rarity.LEGENDARY, false, true, true),
    //Not in the current loot pool, but kept so older drops can still be counted and shown
    END_STONE_ROSE("End Stone Rose", Rarity.RARE, false, false, true),
    EPIC_GOLEM_PET("Epic Golem Pet", Rarity.EPIC, false, false, true),
    LEGENDARY_GOLEM_PET("Legendary Golem Pet", Rarity.LEGENDARY, false, false, true);

    /**
     * The color an item's name has in the game.
     */
    public enum Rarity {
        UNCOMMON(0x55FF55),
        RARE(0x5555FF),
        EPIC(0xAA00AA),
        LEGENDARY(0xFFAA00),
        //Drawn as a moving rainbow, as the game shows the Protection VII drop
        CHROMA(0xFF55FF);

        private final int rgb;

        Rarity(int rgb) {
            this.rgb = rgb;
        }

        /**
         * Returns the color, or the color to use where a rainbow cannot be drawn.
         *
         * @return the color as RGB
         */
        public int rgb() {
            return rgb;
        }
    }

    private final String display;
    private final Rarity rarity;
    private final boolean stacks;
    private final boolean shownByDefault;
    private final boolean showsDropRate;

    GolemLootItem(String display, Rarity rarity, boolean stacks, boolean shownByDefault, boolean showsDropRate) {
        this.display = display;
        this.rarity = rarity;
        this.stacks = stacks;
        this.shownByDefault = shownByDefault;
        this.showsDropRate = showsDropRate;
    }

    /**
     * Tells whether the item is a rare drop that gets the rare drop notice.
     *
     * @return {@code true} for the Tier Boost Core, Protection VII and the Pearlescent Dye
     */
    public boolean isRare() {
        return this == TIER_BOOST_CORE || this == PROTECTION_VII || this == PEARLESCENT_DYE;
    }

    /**
     * Tells whether Show Droprate puts a drop rate beside the item. Drops that come with nearly
     * every kill have none.
     *
     * @return {@code false} for Enchanted End Stone, Crystal Fragments and the shard
     */
    public boolean showsDropRate() {
        return showsDropRate;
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
     * Returns the color of the item's name in the game.
     *
     * @return the rarity
     */
    public Rarity rarity() {
        return rarity;
    }

    /**
     * Tells whether one kill can give several of the item, so its count says nothing about how
     * many kills it dropped in.
     *
     * @return {@code true} for Enchanted End Stone and Crystal Fragments
     */
    public boolean stacks() {
        return stacks;
    }

    /**
     * Tells whether the tracker shows the item until the player turns it off.
     *
     * @return {@code true} for the current loot pool
     */
    public boolean shownByDefault() {
        return shownByDefault;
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
