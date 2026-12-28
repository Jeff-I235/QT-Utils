package com.qtutils.client.features.end.slayer;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.EnderMan;

import java.util.List;

/**
 * Finds the player's own Voidgloom Seraph among the entities.
 */
final class SeraphFinder {

    static final String BOSS_NAME = "Voidgloom Seraph";
    //The scoreboard says this from just before the boss spawns until it is dead
    private static final String BOSS_IS_UP = "Slay the boss!";

    private SeraphFinder() {}

    static boolean saysBossIsUp(List<String> lines) {
        boolean up = false;
        boolean voidgloom = false;
        for (String line : lines) {
            up |= line.contains(BOSS_IS_UP);
            voidgloom |= line.contains(BOSS_NAME);
        }
        return up && voidgloom;
    }

    //The living boss with this player's name over it, or null. Its owner tag has an id a little above its own
    static EnderMan find(ClientLevel level, Iterable<Entity> nearby, String player) {
        for (Entity entity : nearby) {
            if (!(entity instanceof ArmorStand) || !player.equals(VoidgloomTag.owner(nameOf(entity)))) continue;
            for (int offset = 1; offset <= VoidgloomTag.MAX_OWNER_OFFSET; offset++) {
                int id = entity.getId() - offset;
                if (!(level.getEntity(id) instanceof EnderMan boss)) continue;
                String name = nameOf(level.getEntity(id + VoidgloomTag.NAME_OFFSET));
                if (VoidgloomTag.tier(name) > 0 && !boss.isDeadOrDying()) return boss;
            }
        }
        return null;
    }

    static String nameOf(Entity entity) {
        Component name = entity == null ? null : entity.getCustomName();
        return name == null ? "" : name.getString();
    }
}
