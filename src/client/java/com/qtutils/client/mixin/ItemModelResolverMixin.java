package com.qtutils.client.mixin;

import com.qtutils.client.features.render.SmoothSkinsFeature;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

//Tells Smooth Animated Skins who holds a head, for heads that have no id of their own, such as pets
@Mixin(ItemModelResolver.class)
public class ItemModelResolverMixin {

    @Inject(method = "updateForLiving", at = @At("HEAD"))
    private void qtutils$livingHolds(ItemStackRenderState state, ItemStack stack, ItemDisplayContext hand, LivingEntity entity, CallbackInfo ci) {
        SmoothSkinsFeature.holding(entity, hand);
    }

    @Inject(method = "updateForNonLiving", at = @At("HEAD"))
    private void qtutils$entityHolds(ItemStackRenderState state, ItemStack stack, ItemDisplayContext hand, Entity entity, CallbackInfo ci) {
        SmoothSkinsFeature.holding(entity, hand);
    }

    @Inject(method = {"updateForLiving", "updateForNonLiving"}, at = @At("RETURN"))
    private void qtutils$done(CallbackInfo ci) {
        SmoothSkinsFeature.doneHolding();
    }
}
