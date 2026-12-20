package com.qtutils.client.features.golem;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

import java.util.Optional;
import java.util.function.BiConsumer;

/**
 * Reads the floating labels a boss's loot shows where it lies, for the golem and the dragons.
 */
public final class LootLabels {

    private LootLabels() {
    }

    /**
     * Passes on each named entity near a place that appeared around or after a kill, with its
     * name written in legacy color codes.
     *
     * @param level          the world
     * @param x              the place's x
     * @param y              the place's y
     * @param z              the place's z
     * @param radius         how far from the place, in blocks
     * @param ticksSinceKill how many ticks ago the kill was
     * @param action         gets each entity and its label
     */
    public static void forEachNew(ClientLevel level, double x, double y, double z, double radius,
                                  int ticksSinceKill, BiConsumer<Entity, String> action) {
        for (Entity entity : level.entitiesForRendering()) {
            if (entity instanceof Player) continue;
            Component name = entity.getCustomName();
            if (name == null || entity.distanceToSqr(x, y, z) > radius * radius) continue;
            if (!GolemLootWindow.isNew(entity.tickCount, ticksSinceKill)) continue;
            action.accept(entity, legacy(name));
        }
    }

    /**
     * Writes a name with the legacy color code in front of each colored part, as Hypixel's labels
     * are made, so a parser can tell an Epic pet from a Legendary one.
     *
     * @param name the name
     * @return the name with color codes
     */
    public static String legacy(Component name) {
        StringBuilder out = new StringBuilder();
        name.visit((style, text) -> {
            TextColor color = style.getColor();
            char code = color == null ? 0 : GolemLootParser.legacyCode(color.getValue());
            if (code != 0) out.append('\u00A7').append(code);
            out.append(text);
            return Optional.empty();
        }, Style.EMPTY);
        return out.toString();
    }
}
