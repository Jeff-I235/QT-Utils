package com.qtutils.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.qtutils.client.features.highlight.BodyColors;
import com.qtutils.client.features.highlight.BrightEnderman;
import net.minecraft.client.renderer.entity.EndermanRenderer;
import net.minecraft.client.renderer.entity.state.EndermanRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.monster.EnderMan;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

//Draws an enderman in the color a feature gave it. LivingEntityRendererMixin puts the color on
@Mixin(EndermanRenderer.class)
public class EndermanRendererMixin {

    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/monster/EnderMan;Lnet/minecraft/client/renderer/entity/state/EndermanRenderState;F)V",
            at = @At("TAIL"))
    private void qtutils$takeColor(EnderMan enderman, EndermanRenderState state, float partialTick, CallbackInfo ci) {
        //The game uses a state again for the next enderman, so no color is noted too
        state.setData(BodyColors.KEY, BodyColors.colorOf(enderman));
    }

    @ModifyReturnValue(method = "getTextureLocation(Lnet/minecraft/client/renderer/entity/state/EndermanRenderState;)Lnet/minecraft/resources/Identifier;",
            at = @At("RETURN"))
    private Identifier qtutils$brightTexture(Identifier texture, EndermanRenderState state) {
        return state.getData(BodyColors.KEY) == null ? texture : BrightEnderman.texture();
    }
}
