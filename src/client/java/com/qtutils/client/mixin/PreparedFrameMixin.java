package com.qtutils.client.mixin;

import com.qtutils.client.features.highlight.VisibleGlow;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Hands the glows the depth of the world just before they are drawn, when the blocks and entities
 * already are.
 */
@Mixin(FeatureRenderDispatcher.PreparedFrame.class)
public class PreparedFrameMixin {

    @Inject(method = "executeOutline", at = @At("HEAD"))
    private void qtutils$copyDepth(CallbackInfo ci) {
        VisibleGlow.copyWorldDepth();
    }
}
