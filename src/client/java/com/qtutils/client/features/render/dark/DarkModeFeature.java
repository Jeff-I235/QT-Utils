package com.qtutils.client.features.render.dark;

import com.qtutils.client.featuremanager.core.Category;
import com.qtutils.client.featuremanager.core.Feature;
import com.qtutils.client.featuremanager.settings.BooleanSetting;
import com.qtutils.client.featuremanager.settings.IntSetting;
import com.qtutils.client.features.warp.WarpIslands;
import net.minecraft.client.Minecraft;

import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;

/**
 * Draws the bright blocks of the chosen areas in dark grey while the player is there. Each block
 * keeps its texture, from any resource pack, without the color. Items look the same as always.
 */
public final class DarkModeFeature extends Feature {

    //How long a slider must stand still before the world is drawn again (20 ticks = 1 second)
    private static final int SETTLE_TICKS = 10;
    private static final int DEFAULT_BRIGHTNESS = 30;

    //The settings of one area
    private record Choice(BooleanSetting on, IntSetting brightness) {}

    private final Map<DarkArea, Choice> choices = new EnumMap<>(DarkArea.class);
    private final ShadeSwitch shade = new ShadeSwitch(SETTLE_TICKS);
    //The island the player is on, as WarpIslands.areaKey writes it
    private String island = "";
    private boolean reloadAsked;

    /**
     * Creates the feature. It starts off.
     */
    public DarkModeFeature() {
        super("Dark Mode", "Turns bright blocks dark grey.", Category.VISUALS, false);
        for (DarkArea area : DarkArea.values()) choices.put(area, addChoice(area));
        observeTabList(tab -> {
            //Between two lobbies the tab list names no area; the last one is kept, so the world is not drawn twice
            String area = tab.area();
            if (area != null) island = WarpIslands.areaKey(area);
            else if (!tab.connected()) island = "";
        });
        GreySprites.register();
        DarkBlockModel.register();
    }

    private Choice addChoice(DarkArea area) {
        boolean first = area == DarkArea.THE_END;
        BooleanSetting on = registerSetting(new BooleanSetting(area.label(), area.description(), first));
        IntSetting brightness = new IntSetting("Brightness", "", DEFAULT_BRIGHTNESS, 10, 60, 5, "%");
        //The End's was saved before there were other areas
        if (!first) brightness.key(area.name().toLowerCase(Locale.ROOT) + "_brightness");
        return new Choice(on, registerSetting(brightness));
    }

    @Override
    protected void onEnable() {
        GreySprites.setWanted(true);
        reloadAsked = false;
    }

    @Override
    protected void onDisable() {
        GreySprites.setWanted(false);
        show(Minecraft.getInstance(), Map.of());
    }

    @Override
    public void onClientTick(Minecraft client) {
        //The grey textures are only made while the feature is on, so turning it on loads them once
        if (GreySprites.areMissing() && !reloadAsked) {
            reloadAsked = true;
            client.reloadResourcePacks();
        }
        show(client, DarkArea.shades(island, this::brightness));
    }

    //An area's brightness, or null while it is switched off
    private Integer brightness(DarkArea area) {
        Choice choice = choices.get(area);
        return choice.on().getValue() ? GreyMath.fromPercent(choice.brightness().getValue()) : null;
    }

    private void show(Minecraft client, Map<String, Integer> shades) {
        if (!shade.update(shades)) return;
        DarkBlocks.setShades(shades);
        client.levelExtractor.allChanged();
    }
}
