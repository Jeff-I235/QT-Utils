package com.qtutils.client.features.end.zealot;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.EnderMan;

/**
 * Tells Zealots from the other endermen in the world.
 */
final class Zealots {

    private Zealots() {
    }

    /**
     * Tells whether an enderman is a Zealot or a Bruiser, dying ones included.
     *
     * @param enderman the enderman
     * @return {@code true} if it is one
     */
    static boolean isZealot(EnderMan enderman) {
        //The base value, because the game caps the maximum health itself at 1,024
        if (ZealotKind.isZealotHealth(enderman.getAttributeBaseValue(Attributes.MAX_HEALTH))) return true;
        Entity tag = enderman.level().getEntity(enderman.getId() + ZealotKind.TAG_OFFSET);
        Component name = tag == null ? null : tag.getCustomName();
        return name != null && ZealotKind.isZealotTag(name.getString());
    }
}
