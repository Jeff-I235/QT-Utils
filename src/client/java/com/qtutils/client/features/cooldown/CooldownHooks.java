package com.qtutils.client.features.cooldown;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.ItemStack;

/**
 * What the mixins call for Item Cooldowns. Nothing happens while the feature is off.
 */
public final class CooldownHooks {

    private static ItemCooldownFeature feature;

    private CooldownHooks() {
    }

    static void bind(ItemCooldownFeature instance) {
        feature = instance;
    }

    //The player left-clicked with the held item
    public static void leftClick() {
        if (feature != null) feature.guard().run(() -> feature.onClick(ItemAbility.Button.LEFT));
    }

    //The player right-clicked with the held item
    public static void rightClick() {
        if (feature != null) feature.guard().run(() -> feature.onClick(ItemAbility.Button.RIGHT));
    }

    /**
     * Draws an item's cooldown over its hotbar slot.
     *
     * @param graphics the graphics
     * @param x        the item's left edge
     * @param y        the item's top edge
     * @param stack    the item
     */
    public static void drawSlot(GuiGraphicsExtractor graphics, int x, int y, ItemStack stack) {
        if (feature != null) feature.guard().run(() -> feature.drawSlot(graphics, x, y, stack));
    }
}
