package com.qtutils.client.mixin;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.qtutils.client.features.render.HudCacheHooks;
import net.minecraft.client.gui.render.GuiRenderer;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Lets the HUD FPS Limit feature draw the HUD into its own picture, once per refresh, just before
 * the game draws the rest of the GUI.
 */
@Mixin(value = GuiRenderer.class, priority = 100)
public class GuiRendererCacheMixin {

    /**
     * Draws a freshly gathered HUD into the kept picture.
     *
     * @param ci the callback info
     */
    @Inject(method = "render", at = @At("HEAD"))
    private void qtutils$hudPass(CallbackInfo ci) {
        HudCacheHooks.renderHudPass((GuiRenderer) (Object) this);
    }

    /**
     * Points the GUI draw at the kept picture during the HUD pass.
     *
     * @param renderer the game renderer
     * @return the target to draw into
     */
    @Redirect(method = "draw",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/GameRenderer;mainRenderTarget()Lcom/mojang/blaze3d/pipeline/RenderTarget;"))
    private RenderTarget qtutils$target(GameRenderer renderer) {
        return HudCacheHooks.targetFor(renderer.mainRenderTarget());
    }
}
