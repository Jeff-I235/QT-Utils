package com.qtutils.client.features.end.boss;

import com.mojang.logging.LogUtils;
import com.qtutils.client.config.DebugMode;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.arrow.ThrownTrident;
import org.slf4j.Logger;

/**
 * Tells another player's arrow from the rest, by who shot it. An arrow whose shooter is not known
 * counts as not theirs, so your own arrows are never hidden by mistake.
 */
public final class OtherArrows {

    private static final Logger LOGGER = LogUtils.getLogger();

    private OtherArrows() {}

    /**
     * Tells whether this is an arrow another player shot.
     *
     * @param entity the entity about to be drawn
     * @return {@code true} if it is
     */
    public static boolean is(Entity entity) {
        return "other".equals(shooter(entity));
    }

    //Temporary, in debug mode: writes who shot each new arrow to the game log, to check the server says
    public static void logNew(Iterable<Entity> entities) {
        if (!DebugMode.isEnabled()) return;
        for (Entity entity : entities) {
            String shooter = entity.tickCount == 1 ? shooter(entity) : null;
            if (shooter != null) LOGGER.info("[arrow] shooter={}", shooter);
        }
    }

    //Who shot it: "you", "other", "mob" or "unknown", or null for anything that is not an arrow
    private static String shooter(Entity entity) {
        if (!(entity instanceof AbstractArrow arrow) || entity instanceof ThrownTrident) return null;
        Entity owner = arrow.getOwner();
        if (owner == null) return "unknown";
        if (owner == Minecraft.getInstance().player) return "you";
        return owner instanceof Player ? "other" : "mob";
    }
}
