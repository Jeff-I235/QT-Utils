package com.qtutils.client.features.highlight;

import net.minecraft.world.entity.Entity;

/**
 * Where features say which entities to highlight. The glow comes from the game's own outline
 * drawing and the box from its debug shapes, both hooked by mixins that ask this registry, so a
 * feature only adds a rule.
 */
public final class Highlights {

    private static final HighlightRegistry<Entity> ENTITIES = new HighlightRegistry<>();

    private Highlights() {
    }

    /**
     * Returns the rules for entities.
     *
     * @return the registry
     */
    public static HighlightRegistry<Entity> entities() {
        return ENTITIES;
    }
}
