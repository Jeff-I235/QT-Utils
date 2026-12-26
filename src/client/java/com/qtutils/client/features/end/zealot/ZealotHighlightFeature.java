package com.qtutils.client.features.end.zealot;

import com.qtutils.client.featuremanager.core.Category;
import com.qtutils.client.featuremanager.core.Feature;
import com.qtutils.client.featuremanager.settings.BooleanSetting;
import com.qtutils.client.featuremanager.settings.ChoiceSetting;
import com.qtutils.client.featuremanager.settings.ColorSetting;
import com.qtutils.client.features.highlight.HighlightMode;
import com.qtutils.client.features.highlight.HighlightStyle;
import com.qtutils.client.features.highlight.Highlights;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.Attributes;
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
 * drawing only looks it up.
 */
public final class ZealotHighlightFeature extends Feature {

    private static final int REGULAR_PURPLE = 0xFFAA55FF;
    private static final int CHEST_AQUA = 0xFF33E6CC;
    private static final int SPECIAL_GOLD = 0xFFFFC61A;

    private record Look(BooleanSetting on, ColorSetting color) {}

    private final ChoiceSetting style;
    private final BooleanSetting throughWalls;
    private final Map<ZealotKind, Look> looks = new EnumMap<>(ZealotKind.class);
    //The Zealots in view by entity id
    private final Map<Integer, ZealotKind> kinds = new HashMap<>();

    /**
     * Creates the feature. It starts off.
     */
    public ZealotHighlightFeature() {
        super("Zealot Highlight", "", Category.END, false);
        List<ChoiceSetting.Option> styles = List.of(option(HighlightMode.HITBOX), option(HighlightMode.GLOW),
                option(HighlightMode.BOTH));
        this.style = registerSetting(new ChoiceSetting("Style", "Glow always shows through walls.",
                styles, HighlightMode.HITBOX.id()));
        this.throughWalls = registerSetting(new BooleanSetting("Hitbox Through Walls", "", false));
        addLook(ZealotKind.REGULAR, "Regular Zealots", "Normal Zealots and Bruisers.", "Regular Color", REGULAR_PURPLE);
        addLook(ZealotKind.ENDER_CHEST, "Ender Chest Zealots", "Zealots and Bruisers holding an Ender Chest.",
                "Ender Chest Color", CHEST_AQUA);
        addLook(ZealotKind.SPECIAL, "Special Zealots", "", "Special Color", SPECIAL_GOLD);

        observeEntities(this::sort);
        Highlights.add(EnderMan.class, () -> isEnabled() && anyOn(), this::styleFor);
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
        kinds.clear();
    }

    private boolean anyOn() {
        for (Look look : looks.values()) {
            if (look.on().getValue()) return true;
        }
        return false;
    }

    private void sort(Iterable<Entity> entities) {
        kinds.clear();
        if (!anyOn()) return;
        for (Entity entity : entities) {
            if (!(entity instanceof EnderMan enderman) || enderman.isDeadOrDying() || !isZealot(enderman)) continue;
            BlockState held = enderman.getCarriedBlock();
            kinds.put(enderman.getId(), ZealotKind.holding(held != null && held.is(Blocks.ENDER_CHEST),
                    held != null && held.is(Blocks.END_PORTAL_FRAME)));
        }
    }

    //The base value, because the game caps the maximum health itself at 1,024
    private static boolean isZealot(EnderMan enderman) {
        if (ZealotKind.isZealotHealth(enderman.getAttributeBaseValue(Attributes.MAX_HEALTH))) return true;
        Entity tag = enderman.level().getEntity(enderman.getId() + ZealotKind.TAG_OFFSET);
        Component name = tag == null ? null : tag.getCustomName();
        return name != null && ZealotKind.isZealotTag(name.getString());
    }

    private HighlightStyle styleFor(EnderMan enderman) {
        ZealotKind kind = kinds.get(enderman.getId());
        if (kind == null) return null;
        Look look = looks.get(kind);
        if (!look.on().getValue()) return null;
        return new HighlightStyle(HighlightMode.fromId(style.getValue()), look.color().getValue(), throughWalls.getValue());
    }
}
