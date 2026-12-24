package com.qtutils.client.features.render.dark;

import com.qtutils.client.featuremanager.core.Category;
import com.qtutils.client.featuremanager.core.Feature;
import com.qtutils.client.featuremanager.settings.IntSetting;
import net.minecraft.client.Minecraft;

/**
 * Draws the blocks of The End in dark grey while the player is there. Each block keeps its texture,
 * from any resource pack, without the color. Items look the same as always.
 */
public final class DarkModeFeature extends Feature {

    private static final String AREA_THE_END = "The End";
    //How long the slider must stand still before the world is drawn again (20 ticks = 1 second)
    private static final int SETTLE_TICKS = 10;

    private final IntSetting brightness;
    private final ShadeSwitch shade = new ShadeSwitch(SETTLE_TICKS);
    private boolean inTheEnd;
    private boolean reloadAsked;

    /**
     * Creates the feature. It starts off.
     */
    public DarkModeFeature() {
        super("Dark Mode", "Turns the blocks in The End dark grey.", Category.VISUALS, false);
        this.brightness = registerSetting(new IntSetting("Brightness", "", 30, 10, 60, 5, "%"));
        observeTabList(tab -> {
            //Between two lobbies the tab list names no area; the last one is kept, so the world is not drawn twice
            String area = tab.area();
            if (area != null) inTheEnd = AREA_THE_END.equals(area);
            else if (!tab.connected()) inTheEnd = false;
        });
        GreySprites.register();
        DarkBlockModel.register();
    }

    @Override
    protected void onEnable() {
        GreySprites.setWanted(true);
        reloadAsked = false;
    }

    @Override
    protected void onDisable() {
        GreySprites.setWanted(false);
        show(Minecraft.getInstance(), ShadeSwitch.OFF);
    }

    @Override
    public void onClientTick(Minecraft client) {
        //The grey textures are only made while the feature is on, so turning it on loads them once
        if (GreySprites.areMissing() && !reloadAsked) {
            reloadAsked = true;
            client.reloadResourcePacks();
        }
        show(client, inTheEnd ? GreyMath.fromPercent(brightness.getValue()) : ShadeSwitch.OFF);
    }

    private void show(Minecraft client, int wanted) {
        if (!shade.update(wanted)) return;
        DarkBlocks.setBrightness(wanted);
        client.levelExtractor.allChanged();
    }
}
