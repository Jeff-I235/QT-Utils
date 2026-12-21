package com.qtutils.client.mixin;

import net.minecraft.client.gui.components.BossHealthOverlay;
import net.minecraft.client.gui.components.LerpingBossEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.Map;
import java.util.UUID;

/**
 * Gives Dragon Tools the boss bars the screen is showing, so a bar left over from a dragon that
 * is gone can be found and removed.
 */
@Mixin(BossHealthOverlay.class)
public interface BossHealthOverlayAccessor {

    /**
     * Returns the overlay's own map of the boss bars it shows, not a copy.
     *
     * @return the bars by id
     */
    @Accessor("events")
    Map<UUID, LerpingBossEvent> qtutils$getEvents();
}
