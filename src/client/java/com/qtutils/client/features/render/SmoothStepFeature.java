package com.qtutils.client.features.render;

import com.qtutils.client.featuremanager.core.Category;
import com.qtutils.client.featuremanager.core.Feature;
import com.qtutils.client.featuremanager.settings.IntSetting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.player.LocalPlayer;

/**
 * Lets the first person camera glide up when the Autostep Talisman steps the player up a block.
 * Only the camera is drawn lower for a moment: the player, what they aim at and what is sent to
 * the server stay as they are.
 */
public final class SmoothStepFeature extends Feature {

    private static final double MS_PER_TICK = 50.0;

    private static SmoothStepFeature instance;

    private final IntSetting time = registerSetting(new IntSetting("Smoothing Time",
            "How long the camera takes to glide up one block.", 150, 100, 400, 10, " ms"));
    private final StepSmoother smoother = new StepSmoother();
    //Whose steps are being smoothed, a new object after every world change
    private LocalPlayer stepping;

    public SmoothStepFeature() {
        super("Smooth Autostep", "Smooths the first person camera when the Autostep Talisman walks you up a block.",
                Category.VISUALS, false);
        instance = this;
    }

    /**
     * Called after the player moved on their own. Being moved by the server does not come through here.
     *
     * @param player       the player
     * @param groundBefore whether they stood on the ground before the move
     * @param rise         how far up they went
     */
    public static void moved(LocalPlayer player, boolean groundBefore, double rise) {
        SmoothStepFeature feature = instance;
        if (feature == null || !feature.isEnabled()) return;
        if (!StepSmoother.isAutostep(groundBefore, player.onGround(), rise)) return;
        if (feature.stepping != player) feature.smoother.clear();
        feature.stepping = player;
        feature.smoother.add(rise, player.tickCount);
    }

    /**
     * Returns how far to lower the first person camera in this frame.
     *
     * @param partialTick how much of the tick has passed
     * @return the distance in blocks, 0 when there is nothing to smooth
     */
    public static double cameraBelow(float partialTick) {
        SmoothStepFeature feature = instance;
        return feature == null || !feature.smoother.isActive() ? 0 : feature.below(partialTick);
    }

    private double below(float partialTick) {
        Minecraft client = Minecraft.getInstance();
        if (!isEnabled() || client.player != stepping || isClicking(client.options)) {
            smoother.clear();
            return 0;
        }
        return smoother.below(stepping.tickCount, partialTick, time.getValue() / MS_PER_TICK);
    }

    //The game aims from the player's real eyes, so the camera has to be there when a click counts
    private static boolean isClicking(Options options) {
        return options.keyAttack.isDown() || options.keyUse.isDown();
    }
}
