package com.qtutils.client.features.render;

import com.qtutils.client.featuremanager.core.Category;
import com.qtutils.client.featuremanager.core.Feature;
import com.qtutils.client.featuremanager.settings.BooleanSetting;
import com.qtutils.client.featuremanager.settings.IntSetting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.player.LocalPlayer;

/**
 * Lets the first person camera glide up when the player steps up a block with the Autostep Talisman,
 * or up slabs and stairs. Going down and jumping stay as they are.
 * Only the camera is drawn lower for a moment: the player, what they aim at and what is sent to
 * the server stay as they are.
 */
public final class SmoothStepFeature extends Feature {

    private static final double MS_PER_TICK = 50.0;

    private static SmoothStepFeature instance;

    private final BooleanSetting autostep = registerSetting(new BooleanSetting("Autostep Talisman",
            "Smooths the full blocks the talisman walks you up.", true));
    private final BooleanSetting slabs = registerSetting(new BooleanSetting("Slabs & Stairs",
            "Smooths walking up slabs and stairs.", false));
    private final IntSetting time = registerSetting(new IntSetting("Smoothing Time",
            "How long the camera takes to glide up one step.", 150, 100, 400, 10, " ms"));
    private final StepSmoother smoother = new StepSmoother();
    //Whose steps are being smoothed, a new object after every world change
    private LocalPlayer stepping;

    public SmoothStepFeature() {
        super("Smooth Steps", "Smooths the first person camera when you walk up blocks without jumping.",
                Category.VISUALS, false);
        instance = this;
    }

    @Override
    public String getLegacyConfigKey() {
        return "smooth_autostep";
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
        feature.guard().run(() -> feature.add(player, groundBefore, rise));
    }

    private void add(LocalPlayer player, boolean groundBefore, double rise) {
        if (!smooths(StepSmoother.kindOf(groundBefore, player.onGround(), rise))) return;
        if (stepping != player) smoother.clear();
        stepping = player;
        smoother.add(rise, player.tickCount);
    }

    /**
     * Returns how far to lower the first person camera in this frame.
     *
     * @param partialTick how much of the tick has passed
     * @return the distance in blocks, 0 when there is nothing to smooth
     */
    public static double cameraBelow(float partialTick) {
        SmoothStepFeature feature = instance;
        return feature == null || !feature.smoother.isActive() ? 0 : feature.guard().ask(0.0, () -> feature.below(partialTick));
    }

    private boolean smooths(StepSmoother.Kind kind) {
        return switch (kind) {
            case FULL -> autostep.getValue();
            case HALF -> slabs.getValue();
            case NONE -> false;
        };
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
