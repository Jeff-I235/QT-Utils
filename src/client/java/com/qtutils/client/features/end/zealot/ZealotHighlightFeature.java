package com.qtutils.client.features.end.zealot;

import com.qtutils.client.featuremanager.core.Category;
import com.qtutils.client.featuremanager.core.Feature;
import com.qtutils.client.featuremanager.settings.BooleanSetting;
import com.qtutils.client.featuremanager.settings.ChoiceSetting;
import com.qtutils.client.featuremanager.settings.ColorSetting;
import com.qtutils.client.features.highlight.HighlightMode;
import com.qtutils.client.features.highlight.HighlightStyle;
import com.qtutils.client.features.highlight.Highlights;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Highlights Zealots and Bruisers, with a switch and a color for each kind: regular ones, those
 * holding an Ender Chest and Special Zealots. Which enderman is which is worked out once a tick, so
 * drawing only looks it up. Nothing shows through walls: blocks hide the box, and the
 * glow covers only the part of a Zealot that is in sight.
 */
public final class ZealotHighlightFeature extends Feature {

    private static final int REGULAR_PURPLE = 0xFFAA55FF;
    private static final int CHEST_AQUA = 0xFF33E6CC;
    private static final int SPECIAL_GOLD = 0xFFFFC61A;

    private record Look(BooleanSetting on, ColorSetting color) {}

    private final ChoiceSetting style;
    private final Map<ZealotKind, Look> looks = new EnumMap<>(ZealotKind.class);
    //How to highlight the Zealots in view, by entity id
    private final Map<Integer, HighlightStyle> highlights = new HashMap<>();

    /**
     * Creates the feature. It starts off.
     */
    public ZealotHighlightFeature() {
        super("Zealot Highlight", "", Category.END, false);
        List<ChoiceSetting.Option> styles = List.of(option(HighlightMode.HITBOX), option(HighlightMode.GLOW),
                option(HighlightMode.BOTH));
        this.style = registerSetting(new ChoiceSetting("Style", "",
                styles, HighlightMode.HITBOX.id()));
        addLook(ZealotKind.REGULAR, "Regular Zealots", "Normal Zealots and Bruisers.", "Regular Color", REGULAR_PURPLE);
        addLook(ZealotKind.ENDER_CHEST, "Ender Chest Zealots", "Zealots and Bruisers holding an Ender Chest.",
                "Ender Chest Color", CHEST_AQUA);
        addLook(ZealotKind.SPECIAL, "Special Zealots", "", "Special Color", SPECIAL_GOLD);

        observeEntities(this::sort);
        Highlights.add(guard(), EnderMan.class, () -> isEnabled() && anyOn(),
                enderman -> highlights.get(enderman.getId()));
    }

    private static ChoiceSetting.Option option(HighlightMode mode) {
        return new ChoiceSetting.Option(mode.id(), mode.label());
    }

    private void addLook(ZealotKind kind, String name, String description, String colorName, int color) {
        BooleanSetting on = registerSetting(new BooleanSetting(name, description, false));
        looks.put(kind, new Look(on, registerSetting(new ColorSetting(colorName, "", () -> color))));
    }

    @Override
    public String getSubgroup() {
        return "Zealot";
    }

    @Override
    public String getPageTitle() {
        return "Highlight";
    }

    @Override
    protected void onDisable() {
        highlights.clear();
    }

    private boolean anyOn() {
        for (Look look : looks.values()) {
            if (look.on().getValue()) return true;
        }
        return false;
    }

    private void sort(Iterable<Entity> entities) {
        highlights.clear();
        if (!anyOn()) return;
        //One style for each kind that is on, shared by its Zealots
        HighlightMode mode = HighlightMode.fromId(style.getValue());
        Map<ZealotKind, HighlightStyle> styles = new EnumMap<>(ZealotKind.class);
        looks.forEach((kind, look) -> {
            if (look.on().getValue()) styles.put(kind, new HighlightStyle(mode, look.color().getValue(), false, false));
        });
        for (Entity entity : entities) {
            if (!(entity instanceof EnderMan enderman) || enderman.isDeadOrDying() || !Zealots.isZealot(enderman)) continue;
            BlockState held = enderman.getCarriedBlock();
            ZealotKind kind = ZealotKind.holding(held != null && held.is(Blocks.ENDER_CHEST),
                    held != null && held.is(Blocks.END_PORTAL_FRAME));
            HighlightStyle found = styles.get(kind);
            if (found != null) highlights.put(enderman.getId(), found);
        }
    }
}
