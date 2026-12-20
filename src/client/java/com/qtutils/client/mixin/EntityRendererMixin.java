package com.qtutils.client.mixin;

import com.qtutils.client.features.highlight.HighlightStyle;
import com.qtutils.client.features.highlight.Highlights;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Gives a glowing highlighted entity the highlight's color instead of its team color.
 */
@Mixin(EntityRenderer.class)
public class EntityRendererMixin {

    /**
     * Replaces the outline color once the game has filled in the entity's render state.
     *
     * @param entity      the entity being drawn
     * @param state       its render state
     * @param partialTick the fraction of a tick since the last one
     * @param ci          the callback info
     */
    @Inject(method = "extractRenderState", at = @At("TAIL"))
    private void qtutils$outlineColor(Entity entity, EntityRenderState state, float partialTick, CallbackInfo ci) {
        HighlightStyle style = Highlights.entities().styleFor(entity);
        if (style != null && style.glows()) state.outlineColor = style.argb();
    }
}
