package com.qtutils.client.mixin;

import com.qtutils.client.features.render.HudCacheHooks;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Lets the HUD FPS Limit feature stand in for the HUD on frames where the kept picture is shown.
 * It runs before other mods' hooks on the same method, so they are skipped on those frames too.
 */
@Mixin(value = Hud.class, priority = 100)
public class HudCacheMixin {

    /**
     * Skips gathering the HUD when the kept picture is used.
     *
     * @param graphics the graphics
     * @param tracker  the delta tracker
     * @param ci       the callback info
     */
    @Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
    private void qtutils$cached(GuiGraphicsExtractor graphics, DeltaTracker tracker, CallbackInfo ci) {
        if (HudCacheHooks.tryCachedExtract((Hud) (Object) this, tracker)) ci.cancel();
    }
}
