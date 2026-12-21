package com.qtutils.client.mixin;

import com.qtutils.client.features.highlight.WorldGizmos;
import net.minecraft.client.renderer.extract.LevelExtractor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Adds the shapes features draw in the world, such as highlight boxes and waypoints, to the
 * shapes the game draws each frame.
 */
@Mixin(LevelExtractor.class)
public class LevelExtractorMixin {

    /**
     * Adds the shapes just before the game gathers its shapes for the frame.
     *
     * @param ci the callback info
     */
    @Inject(method = "extractGizmos", at = @At("HEAD"))
    private void qtutils$highlightBoxes(CallbackInfo ci) {
        WorldGizmos.emit((LevelExtractor) (Object) this);
    }
}
