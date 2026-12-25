package com.qtutils.client.mixin;

import com.qtutils.client.features.render.SmoothSkinsFeature;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.SkullBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

//Lets Smooth Animated Skins keep the last skin of a head someone wears
@Mixin(LivingEntityRenderer.class)
public class LivingEntityRendererMixin {

    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;F)V",
            at = @At("TAIL"))
    private void qtutils$keepSkin(LivingEntity entity, LivingEntityRenderState state, float partialTick, CallbackInfo ci) {
        if (state.wornHeadType != SkullBlock.Types.PLAYER) return;
        state.wornHeadProfile = SmoothSkinsFeature.onWearer(entity, state.wornHeadProfile);
    }
}
