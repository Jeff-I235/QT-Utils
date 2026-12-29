package com.qtutils.client.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import com.qtutils.client.features.highlight.VisibleGlow;
import net.minecraft.client.renderer.feature.ItemFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * Lets the glow of a held or worn item be hidden by blocks, like {@link SubmitNodeCollectionMixin} does for bodies.
 */
@Mixin(ItemFeatureRenderer.class)
public class ItemFeatureRendererMixin {

    /**
     * Chooses the outline of a part of an item.
     *
     * @param outline the game's outline type
     * @param submit  the item, with its outline color
     * @return the type to use
     */
    @ModifyArg(method = "prepareOutlineSubmit", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/feature/ItemFeatureRenderer;getVertexBuilder(Lnet/minecraft/client/renderer/rendertype/RenderType;)Lcom/mojang/blaze3d/vertex/VertexConsumer;"))
    private RenderType qtutils$itemOutline(RenderType outline, @Local(argsOnly = true) ItemFeatureRenderer.Submit submit) {
        return VisibleGlow.typeFor(outline, submit.outlineColor());
    }
}
