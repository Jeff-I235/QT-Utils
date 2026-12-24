package com.qtutils.client.features.util;

import com.qtutils.client.features.end.dragon.DragonDrops;
import com.qtutils.client.features.end.dragon.DragonLoot;
import com.qtutils.client.features.end.golem.GolemFeature;
import com.qtutils.client.features.end.golem.GolemLootItem;
import com.qtutils.client.hud.RareDropAlert;
import com.qtutils.client.hud.RareDropIcons;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Shows the rare drop notice for a chosen item without a kill, for {@code /qt raredroptest}. It
 * uses the same name, color, rainbow and totem item as the real notice for that drop, and does
 * not depend on the Rare Drop Alert setting, so the look can be checked at any time.
 */
public final class RareDropTest {

    private static final String EPIC_PET = "epic_dragon_pet";
    private static final String LEGENDARY_PET = "legendary_dragon_pet";
    private static final int DYE_RGB = 0xFFAA00;

    private RareDropTest() {
    }

    /**
     * Lists the items that can be shown.
     *
     * @return the ids, such as {@code tier_boost_core}
     */
    public static List<String> ids() {
        List<String> ids = new ArrayList<>();
        for (GolemLootItem item : GolemLootItem.values()) {
            if (item.isRare()) ids.add(item.name().toLowerCase(Locale.ROOT));
        }
        ids.add(DragonDrops.POWER_VII.key());
        ids.add(EPIC_PET);
        ids.add(LEGENDARY_PET);
        return ids;
    }

    /**
     * Shows the notice for an item.
     *
     * @param id the item's id; case, spaces and dashes do not matter
     * @return {@code true} if the item is known and its notice was shown
     */
    public static boolean show(String id) {
        if (id == null) return false;
        String key = id.trim().toLowerCase(Locale.ROOT).replace('-', '_').replace(' ', '_');
        if (key.equals(EPIC_PET)) return pet(DragonLoot.Pet.EPIC);
        if (key.equals(LEGENDARY_PET)) return pet(DragonLoot.Pet.LEGENDARY);
        if (key.equals(DragonDrops.POWER_VII.key())) {
            RareDropAlert.show(DragonDrops.POWER_VII.display(), GolemLootItem.Rarity.CHROMA.rgb(), true, RareDropIcons.enchantedBook(), false);
            return true;
        }
        for (GolemLootItem item : GolemLootItem.values()) {
            if (!item.isRare() || !item.name().toLowerCase(Locale.ROOT).equals(key)) continue;
            int rgb = item == GolemLootItem.PEARLESCENT_DYE ? DYE_RGB : item.rarity().rgb();
            ItemStack icon = GolemFeature.iconFor(item);
            RareDropAlert.show(item.display(), rgb, item.rarity() == GolemLootItem.Rarity.CHROMA, icon, false);
            return true;
        }
        return false;
    }

    private static boolean pet(DragonLoot.Pet pet) {
        RareDropAlert.show(pet.display(), pet.rgb(), false, RareDropIcons.dragonPet(), false);
        return true;
    }
}
