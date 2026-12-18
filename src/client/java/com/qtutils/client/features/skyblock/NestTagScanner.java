package com.qtutils.client.features.skyblock;

import net.minecraft.ChatFormatting;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;

/**
 * Reads the health name tags above the mobs around the player, and the mobs that start dying, and
 * passes them to the kill engine, which pairs the dying mobs with the kill dings. It only reads what the client already
 * has: it sends nothing and changes nothing in the world.
 */
final class NestTagScanner {

    private static final String HEALTH_MARK = "❤";

    /** Not used: every method is static. */
    private NestTagScanner() {
    }

    /**
     * Passes every health name tag in view, and every mob in its death animation, to the engine.
     * The server sends a mob's death even beyond the range where its tag still updates.
     *
     * @param level  the world
     * @param player the player
     * @param engine the kill engine
     * @param now    the current time
     */
    static void scan(ClientLevel level, LocalPlayer player, ZealotKillEngine engine, long now) {
        for (Entity entity : level.entitiesForRendering()) {
            if (entity instanceof LivingEntity living && !(entity instanceof Player)
                    && !(entity instanceof ArmorStand) && living.isDeadOrDying()) {
                String type = String.valueOf(EntityType.getKey(entity.getType()));
                engine.onDeath(now, entity.getId(), entity.distanceTo(player), type);
                continue;
            }
            Component customName = entity.getCustomName();
            if (customName == null) continue;
            String stripped = ChatFormatting.stripFormatting(customName.getString());
            if (stripped == null || !stripped.contains(HEALTH_MARK)) continue;
            engine.onNameTag(now, entity.getId(), entity.distanceTo(player), stripped);
        }
    }
}
