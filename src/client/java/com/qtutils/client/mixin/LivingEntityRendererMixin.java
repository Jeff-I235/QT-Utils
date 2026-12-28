package com.qtutils.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.qtutils.client.features.highlight.BodyColors;
import com.qtutils.client.features.render.SmoothSkinsFeature;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.SkullBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

//Lets Smooth Animated Skins keep the last skin of a head someone wears, and colors the body of a mob a feature gave a color
@Mixin(LivingEntityRenderer.class)
public class LivingEntityRendererMixin {

    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;F)V",
            at = @At("TAIL"))
    private void qtutils$keepSkin(LivingEntity entity, LivingEntityRenderState state, float partialTick, CallbackInfo ci) {
        if (state.wornHeadType != SkullBlock.Types.PLAYER) return;
        state.wornHeadProfile = SmoothSkinsFeature.onWearer(entity, state.wornHeadProfile);
    }

    //Where the tint is used, not inside getModelTint: SkyblockAddons ends that early for every enderman, even with its recolor off
    @ModifyExpressionValue(method = "submit(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/entity/LivingEntityRenderer;getModelTint(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;)I"))
    private int qtutils$bodyColor(int tint, @Local(argsOnly = true) LivingEntityRenderState state) {
        Integer color = state.getData(BodyColors.KEY);
        return color == null ? tint : color;
    }
}
