package com.qtutils.client.features.end;

import com.qtutils.client.features.end.dragon.DragonDrops;
import com.qtutils.client.features.end.dragon.DragonLoot;
import com.qtutils.client.features.end.golem.GolemLootItem;
import com.qtutils.client.hud.RareDrop;
import com.qtutils.client.hud.RareDropIcons;
import net.minecraft.world.item.ItemStack;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * The golem's and the dragons' drops that get the rare drop notice.
 */
public final class RareDrops {

    private static final Map<String, RareDrop> BY_ID = new LinkedHashMap<>();

    static {
        add(golem(GolemLootItem.TIER_BOOST_CORE, RareDropIcons::redDye));
        add(golem(GolemLootItem.PROTECTION_VII, RareDropIcons::enchantedBook));
        //Dragons drop it too
        add(golem(GolemLootItem.PEARLESCENT_DYE, RareDropIcons::dye));
        //The same rainbow as the golem's Protection VII book
        add(new RareDrop(DragonDrops.POWER_VII.key(), DragonDrops.POWER_VII.display(), Rarity.CHROMA.rgb(), true,
                RareDropIcons::enchantedBook));
        add(pet(DragonDrops.EPIC_PET, DragonLoot.Pet.EPIC));
        add(pet(DragonDrops.LEGENDARY_PET, DragonLoot.Pet.LEGENDARY));
    }

    private RareDrops() {
    }

    private static RareDrop golem(GolemLootItem item, Supplier<ItemStack> icon) {
        return new RareDrop(item.key(), item.display(), item.rarity().rgb(), item.rarity() == Rarity.CHROMA, icon);
    }

    private static RareDrop pet(DragonDrops.Item item, DragonLoot.Pet pet) {
        return new RareDrop(item.key(), item.display(), pet.rgb(), false, RareDropIcons::dragonPet);
    }

    private static void add(RareDrop drop) {
        BY_ID.put(drop.id(), drop);
    }

    //The rare drop with an id, the key the trackers save the item under too, or null for any other
    public static RareDrop byId(String id) {
        return BY_ID.get(id);
    }

    public static List<String> ids() {
        return List.copyOf(BY_ID.keySet());
    }
}
