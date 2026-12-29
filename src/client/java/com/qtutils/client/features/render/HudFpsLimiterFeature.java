package com.qtutils.client.features.render;

import com.qtutils.client.featuremanager.core.Category;
import com.qtutils.client.featuremanager.core.Feature;
import com.qtutils.client.featuremanager.settings.IntSetting;

/**
 * Draws the HUD only a few times a second and shows the kept picture on the frames in between,
 * which saves the work of gathering and drawing it every frame. Menus are not affected: while one
 * is open the HUD is drawn the normal way. The work is done by {@link HudCacheHooks}.
 */
public class HudFpsLimiterFeature extends Feature {

    private static final int FPS_STEP = 5;
    private static final int DEFAULT_FPS = 60;

    private static HudFpsLimiterFeature instance;

    private final IntSetting hudFps;

    /**
     * Creates the feature. It starts off.
     */
    public HudFpsLimiterFeature() {
        super("HUD FPS Limit",
                "Redraws the HUD less often for better performance.",
                Category.VISUALS, false);
        this.hudFps = registerSetting(new IntSetting("HUD FPS",
                "How many times a second the HUD updates.",
                DEFAULT_FPS, HudCacheMath.MIN_FPS, HudCacheMath.UNLIMITED_FPS, FPS_STEP, " fps").unlimitedAtMax());
        instance = this;
    }

    @Override
    public String getSubgroup() {
        return "HUD";
    }

    /**
     * Returns the feature, once the mod has started.
     *
     * @return the feature, or {@code null} before it is created
     */
    public static HudFpsLimiterFeature get() {
        return instance;
    }

    /**
     * Returns how often the HUD is redrawn.
     *
     * @return frames per second; the top value means no limit
     */
    public int hudFps() {
        return hudFps.getValue();
    }

    /**
     * Frees the kept picture.
     */
    @Override
    protected void onDisable() {
        HudCacheHooks.release();
    }
}
