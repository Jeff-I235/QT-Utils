package com.qtutils.client.features.util;

import com.qtutils.client.features.domain.ItemSnapshot;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;

import java.util.ArrayList;
import java.util.List;

/** Turns game items into {@link ItemSnapshot}s. It only reads what the client already has. */
public final class ItemReader {

    private static final int FIRST_ARMOR_SLOT = 36;
    private static final int ARMOR_SLOTS = 4;

    /** Not used: every method is static. */
    private ItemReader() {
    }

    /**
     * Reads the four armor slots.
     *
     * @param player the player
     * @return the worn pieces, empty slots left out
     */
    public static List<ItemSnapshot> wornArmor(LocalPlayer player) {
        List<ItemSnapshot> pieces = new ArrayList<>();
        Inventory inventory = player.getInventory();
        for (int slot = FIRST_ARMOR_SLOT; slot < FIRST_ARMOR_SLOT + ARMOR_SLOTS; slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (stack.isEmpty()) continue;
            pieces.add(snapshot(stack));
        }
        return pieces;
    }

    /**
     * Converts an item to its plain data.
     *
     * @param stack the item
     * @return its name, lore, SkyBlock id, pet data and Bank level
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
        int bank = 0;
        CustomData customData = stack.get(DataComponents.CUSTOM_DATA);
        if (customData != null) {
            CompoundTag tag = customData.copyTag();
            id = tag.getStringOr("id", "");
            petInfo = tag.getStringOr("petInfo", "");
            CompoundTag enchantments = tag.getCompoundOrEmpty("enchantments");
            // Bank is an Ultimate enchant, stored as ultimate_bank.
            bank = enchantments.getIntOr("ultimate_bank", enchantments.getIntOr("bank", 0));
        }
        return new ItemSnapshot(name, lines, id, petInfo, bank);
    }
}
