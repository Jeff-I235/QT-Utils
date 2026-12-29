package com.qtutils.client.features.render.dark;

import com.qtutils.client.data.TabList;
import com.qtutils.client.featuremanager.core.Category;
import com.qtutils.client.featuremanager.core.Feature;
import com.qtutils.client.featuremanager.settings.BooleanSetting;
import com.qtutils.client.featuremanager.settings.IntSetting;
import com.qtutils.client.features.warp.WarpIslands;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;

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
    //After this long in a world, an area row that never changed is taken to be about this one
    private static final int STALE_TICKS = 60;

    //The settings of one area
    private record Choice(BooleanSetting on, IntSetting brightness) {}

    private final Map<DarkArea, Choice> choices = new EnumMap<>(DarkArea.class);
    private final ShadeSwitch shade = new ShadeSwitch(SETTLE_TICKS);
    private final IslandWatch islands = new IslandWatch();
    private ClientLevel lastLevel;
    private int ticksInLevel;
    //The tab list's area row now, the last one there was, and the one left over from the world before
    private TabList.Line areaLine;
    private TabList.Line lastAreaLine;
    private TabList.Line staleAreaLine;
    private boolean reloadAsked;

    /**
     * Creates the feature. It starts off.
     */
    public DarkModeFeature() {
        super("Dark Mode", "Turns bright blocks dark grey.", Category.VISUALS, false);
        for (DarkArea area : DarkArea.values()) choices.put(area, addChoice(area));
        observeTabList(tab -> areaLine = tab.areaLine());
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
        //Between two worlds nothing changes, or the one that is still on screen would
        if (client.level == null || client.player == null) return;
        show(client, DarkArea.shades(island(client), this::brightness));
    }

    //The island the player is on, as WarpIslands.areaKey writes it
    private String island(Minecraft client) {
        if (client.level != lastLevel) {
            lastLevel = client.level;
            ticksInLevel = 0;
            staleAreaLine = lastAreaLine;
            islands.newWorld();
        }
        ticksInLevel++;
        if (areaLine != null) lastAreaLine = areaLine;
        boolean known = areaLine != null && (!areaLine.equals(staleAreaLine) || ticksInLevel > STALE_TICKS);
        BlockPos pos = client.player.blockPosition();
        return islands.update(new IslandWatch.Spot(pos.getX(), pos.getY(), pos.getZ()),
                known ? WarpIslands.areaKey(TabList.areaName(areaLine)) : null);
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
