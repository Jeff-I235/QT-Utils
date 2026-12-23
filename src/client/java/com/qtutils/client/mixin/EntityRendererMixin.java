package com.qtutils.client.mixin;

import com.qtutils.client.features.highlight.HighlightStyle;
import com.qtutils.client.features.highlight.Highlights;
import com.qtutils.client.visibility.EntityVisibility;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Gives a glowing highlighted entity the highlight's color instead of its team color, and leaves out
 * hidden floating names.
 */
@Mixin(EntityRenderer.class)
public class EntityRendererMixin {

    /**
     * Replaces the outline color, and drops a hidden name, once the game has filled in the entity's render state.
     *
     * @param entity      the entity being drawn
     * @param state       its render state
     * @param partialTick the fraction of a tick since the last one
     * @param ci          the callback info
     */
    @Inject(method = "extractRenderState", at = @At("TAIL"))
    private void qtutils$adjustState(Entity entity, EntityRenderState state, float partialTick, CallbackInfo ci) {
        HighlightStyle style = Highlights.entities().styleFor(entity);
        if (style != null && style.glows()) state.outlineColor = style.argb();
        if (state.nameTag != null && EntityVisibility.shared().hidesNameTag(entity)) state.nameTag = null;
    }
}
