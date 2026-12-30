package com.qtutils.client.features.util;

import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;

import java.util.ArrayList;
import java.util.List;

//Turns game items into ItemSnapshots. It only reads what the client already has.
public final class ItemReader {

    //Not used: every method is static
    private ItemReader() {
    }

    /**
     * Converts an item to its plain data.
     *
     * @param stack the item
     * @return its name, lore, SkyBlock id and pet data
     */
    public static ItemSnapshot snapshot(ItemStack stack) {
        Component hoverName = stack.getHoverName();
        String name = hoverName.getString();
        List<String> lines = new ArrayList<>();
        ItemLore lore = stack.get(DataComponents.LORE);
        if (lore != null) {
            for (Component line : lore.lines()) {
                lines.add(line.getString());
            }
        }
        String id = "";
        String petInfo = "";
        CustomData customData = stack.get(DataComponents.CUSTOM_DATA);
        if (customData != null) {
            CompoundTag tag = customData.copyTag();
            id = tag.getStringOr("id", "");
            petInfo = tag.getStringOr("petInfo", "");
        }
        return new ItemSnapshot(name, lines, id, petInfo);
    }
}
