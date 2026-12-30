package com.qtutils.client.features.end.zealot;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

//Finds the mobs that are dying and tells the kill engine what they were, at any distance the server shows them
final class NestDeathScanner {

    //Not used: every method is static
    private NestDeathScanner() {
    }

    /**
     * Passes every mob in its death animation to the engine.
     *
     * @param entities the entities to look through
     * @param player   the player
     * @param engine   the kill engine
     * @param now      the current time
     */
    static void scan(Iterable<Entity> entities, LocalPlayer player, ZealotKillEngine engine, long now) {
        for (Entity entity : entities) {
            if (!(entity instanceof LivingEntity living) || !living.isDeadOrDying()) continue;
            if (entity instanceof Player || entity instanceof ArmorStand) continue;
            double health = healthOf(living);
            ZealotNestSolver.Mob mob = ZealotNestSolver.Mob.of(typeOf(living), health);
            engine.onDeath(now, entity.getId(), entity.distanceTo(player), mob, health, isSpecial(living));
        }
    }

    //The entity type without its namespace, such as enderman
    static String typeOf(Entity entity) {
        return EntityType.getKey(entity.getType()).getPath();
    }

    //The base value, because the game caps the maximum health itself at 1,024
    static double healthOf(LivingEntity living) {
        return living.getAttributeBaseValue(Attributes.MAX_HEALTH);
    }

    //Whether an enderman holds the end portal frame only Special Zealots do
    static boolean isSpecial(LivingEntity living) {
        if (!(living instanceof EnderMan enderman)) return false;
        BlockState held = enderman.getCarriedBlock();
        return held != null && held.is(Blocks.END_PORTAL_FRAME);
    }
}
