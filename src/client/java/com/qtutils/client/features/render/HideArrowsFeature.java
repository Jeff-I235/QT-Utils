package com.qtutils.client.features.render;

import com.qtutils.client.data.GameData;
import com.qtutils.client.featuremanager.core.Category;
import com.qtutils.client.featuremanager.core.Feature;
import com.qtutils.client.visibility.EntityVisibility;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;

/**
 * Leaves other players' arrows out of the drawing at all times, not only during the fights. They
 * stay in the world as normal.
 */
public class HideArrowsFeature extends Feature {

    /**
     * Creates the feature. It starts off.
     */
    public HideArrowsFeature() {
        super("Hide Other Players' Arrows",
                "Hides them everywhere, not only in boss fights.",
                Category.VISUALS, false);
        EntityVisibility.shared().hideEntities(guard(), AbstractArrow.class, this::isEnabled,
                GameData.shared().arrows()::isOtherPlayers);
    }
}
