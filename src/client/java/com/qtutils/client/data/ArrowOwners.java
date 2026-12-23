package com.qtutils.client.data;

import com.qtutils.client.data.ArrowVolleys.Owner;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientEntityEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.arrow.ThrownTrident;

/**
 * Whose each arrow is, worked out as it appears. An arrow whose shooter cannot be worked out counts
 * as not another player's, so your own arrows are never hidden by mistake.
 */
public final class ArrowOwners {

    private final ArrowVolleys volleys = new ArrowVolleys();
    private ClientLevel world;

    ArrowOwners() {
    }

    //Watches arrows appear, as the extra arrows of a shot can only be matched up then. Call once
    public void register() {
        ClientEntityEvents.ENTITY_LOAD.register((entity, level) -> {
            if (level != world) {
                volleys.clear();
                world = level;
            }
            if (!isArrow(entity)) return;
            volleys.add(entity.getId(), named((AbstractArrow) entity), entity.getX(), entity.getY(), entity.getZ(),
                    System.nanoTime() / 1_000_000);
        });
        ClientEntityEvents.ENTITY_UNLOAD.register((entity, level) -> volleys.remove(entity.getId()));
    }

    /**
     * Tells whether this is an arrow another player shot.
     *
     * @param entity the entity
     * @return {@code true} if it is
     */
    public boolean isOtherPlayers(Entity entity) {
        return ownerOf(entity) == Owner.OTHER;
    }

    //Whose arrow this is, or null if it is not an arrow or that is not known
    public Owner ownerOf(Entity entity) {
        if (!isArrow(entity)) return null;
        Owner owner = volleys.ownerOf(entity.getId());
        return owner != null ? owner : named((AbstractArrow) entity);
    }

    private static boolean isArrow(Entity entity) {
        return entity instanceof AbstractArrow && !(entity instanceof ThrownTrident);
    }

    //Who the game says shot it, or null if it does not
    private static Owner named(AbstractArrow arrow) {
        Entity owner = arrow.getOwner();
        if (owner == null) return null;
        if (owner == Minecraft.getInstance().player) return Owner.YOU;
        boolean player = owner instanceof Player other
                && ArrowVolleys.isRealPlayer(other.getUUID().version(), other.getScoreboardName());
        return player ? Owner.OTHER : Owner.MOB;
    }
}
