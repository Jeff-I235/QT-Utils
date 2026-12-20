package com.qtutils.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.qtutils.client.features.render.CustomHandHooks;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Lets the Custom Hand feature move and turn each hand drawn in first person, and add the old
 * sword blocking pose after the arm swings. A pose is pushed at the start of every hand and
 * popped at every exit, so the pose stack always stays balanced.
 */
@Mixin(ItemInHandRenderer.class)
public class ItemInHandRendererMixin {

    /**
     * Starts the extra pose for a hand.
     *
     * @param player        the player
     * @param frameInterp   the frame interpolation
     * @param xRot          the player's pitch
     * @param hand          the hand being drawn
     * @param attackAnim    the swing progress
     * @param stack         what the hand holds
     * @param inverseArmHeight how far the hand is lowered
     * @param poseStack     the pose stack
     * @param collector     where the parts are submitted
     * @param lightCoords   the light
     * @param ci            the callback info
     */
    @Inject(method = "submitArmWithItem", at = @At("HEAD"))
    private void qtutils$handStart(AbstractClientPlayer player, float frameInterp, float xRot, InteractionHand hand,
                                   float attackAnim, ItemStack stack, float inverseArmHeight, PoseStack poseStack,
                                   SubmitNodeCollector collector, int lightCoords, CallbackInfo ci) {
        poseStack.pushPose();
        CustomHandHooks.beginHand(poseStack, player, hand, stack);
    }

    /**
     * Ends the extra pose for a hand, on every way out of the method.
     *
     * @param player        the player
     * @param frameInterp   the frame interpolation
     * @param xRot          the player's pitch
     * @param hand          the hand being drawn
     * @param attackAnim    the swing progress
     * @param stack         what the hand holds
     * @param inverseArmHeight how far the hand is lowered
     * @param poseStack     the pose stack
     * @param collector     where the parts are submitted
     * @param lightCoords   the light
     * @param ci            the callback info
     */
    @Inject(method = "submitArmWithItem", at = @At("RETURN"))
    private void qtutils$handEnd(AbstractClientPlayer player, float frameInterp, float xRot, InteractionHand hand,
                                 float attackAnim, ItemStack stack, float inverseArmHeight, PoseStack poseStack,
                                 SubmitNodeCollector collector, int lightCoords, CallbackInfo ci) {
        CustomHandHooks.endHand();
        poseStack.popPose();
    }

    /**
     * Adds the blocking pose once the arm has swung.
     *
     * @param swingProcess the swing progress
     * @param poseStack    the pose stack
     * @param side         1 for the right arm, -1 for the left
     * @param arm          the arm
     * @param ci           the callback info
     */
    @Inject(method = "swingArm", at = @At("RETURN"))
    private void qtutils$afterSwing(float swingProcess, PoseStack poseStack, int side, HumanoidArm arm, CallbackInfo ci) {
        CustomHandHooks.applySwingPose(poseStack, side);
    }

    /**
     * Runs the first-person swing faster or slower. Only the picture of your own hand changes.
     *
     * @param player       the local player
     * @param partialTicks the frame interpolation
     * @return the swing progress to draw
     */
    @Redirect(method = "submitHandsWithItems",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;getAttackAnim(F)F"))
    private float qtutils$swingProgress(LocalPlayer player, float partialTicks) {
        return CustomHandHooks.swingProgress(player.getAttackAnim(partialTicks));
    }
}
