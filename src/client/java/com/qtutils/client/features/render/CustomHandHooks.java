package com.qtutils.client.features.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * What the mixins call. While the Custom Hand feature is off every method does nothing and returns
 * Minecraft's own value.
 */
public final class CustomHandHooks {

    //Where Minecraft rests a hand in first person; the hand is turned around this point
    private static final float REST_X = 0.56f;
    private static final float REST_Y = -0.52f;
    private static final float REST_Z = -0.72f;
    private static final float CM_TO_BLOCKS = 0.01f;

    //Minecraft's own pose for blocking with something that is not a shield
    private static final float BLOCK_X = -0.14142136f;
    private static final float BLOCK_Y = 0.08f;
    private static final float BLOCK_Z = 0.14142136f;
    private static final float BLOCK_ROT_X = -102.25f;
    private static final float BLOCK_ROT_Y = 13.365f;
    private static final float BLOCK_ROT_Z = 78.05f;

    //Whether the hand being drawn right now shows the blocking pose
    private static boolean blockPose;

    //The swing lengths seen on the last tick, to work out how far to speed the picture up
    private static int lastVanillaTicks = 6;
    private static int lastActualTicks = 6;

    private CustomHandHooks() {}

    private static CustomHandFeature active() {
        CustomHandFeature feature = CustomHandFeature.get();
        return feature != null && feature.isEnabled() ? feature : null;
    }

    /**
     * Starts drawing a hand: moves and turns it as the player set, and works out whether it shows
     * the blocking pose. The caller has already pushed the pose stack.
     *
     * @param poseStack the pose stack
     * @param player    the player
     * @param hand      the hand being drawn
     * @param stack     what the hand holds
     */
    public static void beginHand(PoseStack poseStack, Player player, InteractionHand hand, ItemStack stack) {
        blockPose = false;
        CustomHandFeature feature = active();
        if (feature != null) feature.guard().run(() -> pose(feature, poseStack, player, hand, stack));
    }

    private static void pose(CustomHandFeature feature, PoseStack poseStack, Player player, InteractionHand hand, ItemStack stack) {
        boolean mainHand = hand == InteractionHand.MAIN_HAND;
        HumanoidArm arm = mainHand ? player.getMainArm() : player.getMainArm().getOpposite();
        float side = HandMath.side(arm == HumanoidArm.RIGHT);

        if (HandMath.appliesTo(feature.onlyWithItem(), stack.isEmpty(), mainHand, feature.affectOffHand())) {
            poseStack.translate(feature.positionX() * CM_TO_BLOCKS * side,
                    feature.positionY() * CM_TO_BLOCKS,
                    -feature.positionZ() * CM_TO_BLOCKS);
            poseStack.translate(REST_X * side, REST_Y, REST_Z);
            poseStack.mulPose(Axis.XP.rotationDegrees(feature.rotationX()));
            poseStack.mulPose(Axis.YP.rotationDegrees(feature.rotationY() * side));
            poseStack.mulPose(Axis.ZP.rotationDegrees(feature.rotationZ() * side));
            float scale = HandMath.scaleFactor(feature.handScale());
            poseStack.scale(scale, scale, scale);
            poseStack.translate(-REST_X * side, -REST_Y, -REST_Z);
        }

        Minecraft client = Minecraft.getInstance();
        blockPose = HandMath.blockHit(feature.blockHit(), mainHand, stack.is(ItemTags.SWORDS),
                client.options.keyUse.isDown(), player.isUsingItem(), client.gui.screen() != null);
    }

    /**
     * Finishes drawing a hand.
     */
    public static void endHand() {
        blockPose = false;
    }

    /**
     * Adds the old blocking pose after the arm has swung, when the hand being drawn shows it.
     *
     * @param poseStack the pose stack
     * @param side      1 for the right arm, -1 for the left
     */
    public static void applySwingPose(PoseStack poseStack, int side) {
        if (!blockPose) return;
        poseStack.translate(side * BLOCK_X, BLOCK_Y, BLOCK_Z);
        poseStack.mulPose(Axis.XP.rotationDegrees(BLOCK_ROT_X));
        poseStack.mulPose(Axis.YP.rotationDegrees(side * BLOCK_ROT_Y));
        poseStack.mulPose(Axis.ZP.rotationDegrees(side * BLOCK_ROT_Z));
    }

    /**
     * Returns how long the local player's swing lasts. Only slower speeds change it.
     *
     * @param vanillaTicks Minecraft's swing length
     * @return the length to use
     */
    public static int swingDuration(int vanillaTicks) {
        CustomHandFeature feature = active();
        if (feature == null) return vanillaTicks;
        int ticks = HandMath.swingDuration(vanillaTicks, feature.swingSpeed());
        lastVanillaTicks = vanillaTicks;
        lastActualTicks = ticks;
        return ticks;
    }

    /**
     * Returns the swing progress to draw in first person, run faster or slower to match the
     * Swing Speed setting.
     *
     * @param progress Minecraft's swing progress, 0 to 1
     * @return the progress to draw
     */
    public static float swingProgress(float progress) {
        CustomHandFeature feature = active();
        if (feature == null || feature.swingSpeed() == HandMath.NORMAL_SPEED) return progress;
        float scale = HandMath.progressScale(lastVanillaTicks, lastActualTicks, feature.swingSpeed());
        return HandMath.swingProgress(progress, scale);
    }
}
