package com.qtutils.client.hud;

import net.minecraft.world.item.ItemStack;

import java.util.function.Supplier;

/**
 * An item that gets the rare drop notice, with how it looks there.
 *
 * @param id     its id, which players who share drops send, so it must not change
 * @param name   the item's name
 * @param rgb    its rarity's color
 * @param chroma whether its name is a moving rainbow, as the game shows Protection VII
 * @param icon   makes the item the totem animation shows
 */
public record RareDrop(String id, String name, int rgb, boolean chroma, Supplier<ItemStack> icon) {}
