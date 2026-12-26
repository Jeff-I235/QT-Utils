package com.qtutils.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.qtutils.client.features.highlight.VisibleGlow;
import net.minecraft.client.renderer.SubmitNodeCollection;
import net.minecraft.client.renderer.rendertype.RenderType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Lets a glow be hidden by blocks. The game asks here how to draw the outline of each part of a
 * glowing entity.
 */
@Mixin(SubmitNodeCollection.class)
public class SubmitNodeCollectionMixin {

    /**
     * Chooses the outline of an entity's body.
     *
     * @param outline the game's outline type, or {@code null}
     * @param color   the outline color
     * @return the type to use
     */
    @ModifyExpressionValue(method = "submitModel", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/SubmitNodeCollection;getOutlineRenderType(Lnet/minecraft/client/renderer/rendertype/RenderType;)Lnet/minecraft/client/renderer/rendertype/RenderType;"))
    private RenderType qtutils$bodyOutline(RenderType outline, @Local(argsOnly = true, ordinal = 3) int color) {
        return VisibleGlow.typeFor(outline, color);
    }

    /**
     * Chooses the outline of a block an entity holds.
     *
     * @param outline the game's outline type, or {@code null}
     * @param color   the outline color
     * @return the type to use
     */
    @ModifyExpressionValue(method = "submitBlockModel", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/SubmitNodeCollection;getOutlineRenderType(Lnet/minecraft/client/renderer/rendertype/RenderType;)Lnet/minecraft/client/renderer/rendertype/RenderType;"))
    private RenderType qtutils$heldBlockOutline(RenderType outline, @Local(argsOnly = true, ordinal = 2) int color) {
        return VisibleGlow.typeFor(outline, color);
    }
}
