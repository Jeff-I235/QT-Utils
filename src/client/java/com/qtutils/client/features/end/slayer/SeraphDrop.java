package com.qtutils.client.features.end.slayer;

import com.qtutils.client.features.end.Rarity;
import java.util.Locale;

/**
 * Something a Voidgloom Seraph can drop, with the lowest tier that drops it and the color its name has in the game. No game
 * code.
 */
public enum SeraphDrop {
    NULL_SPHERE("Null Sphere", 1, Rarity.UNCOMMON),
    TWILIGHT_ARROW_POISON("Twilight Arrow Poison", 2, Rarity.UNCOMMON),
    SUMMONING_EYE("Summoning Eye", 2, Rarity.EPIC),
    NULL_ATOM("Null Atom", 3, Rarity.RARE),
    MANA_STEAL("Mana Steal I", 3, Rarity.RARE, "BOOK_MANA_STEAL"),
    TRANSMISSION_TUNER("Transmission Tuner", 3, Rarity.EPIC),
    HAZMAT_ENDERMAN("Hazmat Enderman", 3, Rarity.LEGENDARY),
    BIG_BRAIN("Big Brain III", 3, Rarity.RARE, "BOOK_BIG_BRAIN"),
    SMARTY_PANTS("Smarty Pants I", 4, Rarity.RARE, "BOOK_SMARTY_PANTS"),
    ETHERWARP_MERGER("Etherwarp Merger", 4, Rarity.EPIC),
    POCKET_ESPRESSO_MACHINE("Pocket Espresso Machine", 4, Rarity.COMMON),
    HANDY_BLOOD_CHALICE("Handy Blood Chalice", 4, Rarity.COMMON),
    SINFUL_DICE("Sinful Dice", 4, Rarity.EPIC),
    ARTIFACT_UPGRADER("Ender Artifact Upgrader", 4, Rarity.LEGENDARY, "EXCEEDINGLY_RARE_ENDER_ARTIFACT_UPGRADER"),
    ENDERMAN_SKIN("Void Conqueror Skin", 4, Rarity.EPIC, "PET_SKIN_ENDERMAN_SLAYER"),
    JUDGEMENT_CORE("Judgement Core", 4, Rarity.LEGENDARY),
    END_STONE_IDOL("End Stone Idol", 4, Rarity.LEGENDARY, "ENDSTONE_IDOL"),
    ENDERSNAKE_RUNE("Endersnake Rune", 2, Rarity.LEGENDARY, "RUNE_ENDERSNAKE"),
    END_RUNE("End Rune", 4, Rarity.EPIC, "RUNE_DRAGON"),
    ENCHANT_RUNE("Enchant Rune", 4, Rarity.LEGENDARY, "RUNE_ENCHANT"),
    BYZANTIUM_DYE("Byzantium Dye", 1, Rarity.LEGENDARY, "DYE_BYZANTIUM");

    private final String display;
    private final int minTier;
    private final Rarity rarity;
    private final String itemId;

    SeraphDrop(String display, int minTier, Rarity rarity) {
        this.display = display;
        this.minTier = minTier;
        this.rarity = rarity;
        this.itemId = name();
    }

    SeraphDrop(String display, int minTier, Rarity rarity, String itemId) {
        this.display = display;
        this.minTier = minTier;
        this.rarity = rarity;
        this.itemId = itemId;
    }

    /**
     * Finds the drop an item is.
     *
     * @param id   the item's SkyBlock id
     * @param kind for a book its enchantment and for a rune its rune, else empty
     * @return the drop, or {@code null} if a Seraph does not drop it
     */
    public static SeraphDrop of(String id, String kind) {
        String wanted = switch (id) {
            case "ENCHANTED_BOOK" -> "BOOK_" + kind.toUpperCase(Locale.ROOT);
            case "RUNE" -> "RUNE_" + kind.toUpperCase(Locale.ROOT);
            default -> id;
        };
        for (SeraphDrop drop : values()) {
            if (drop.itemId.equals(wanted)) return drop;
        }
        return null;
    }

    public String display() {
        return display;
    }

    public int rgb() {
        return rarity.rgb();
    }

    //Whether a tier can drop it
    public boolean dropsIn(int tier) {
        return tier >= minTier;
    }
}
