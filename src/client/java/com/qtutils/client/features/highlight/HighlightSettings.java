package com.qtutils.client.features.highlight;

import com.qtutils.client.featuremanager.settings.BooleanSetting;
import com.qtutils.client.featuremanager.settings.ChoiceSetting;
import com.qtutils.client.featuremanager.settings.ColorSetting;
import com.qtutils.client.featuremanager.settings.Setting;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntSupplier;

/**
 * The three settings every highlight has: the mode drop-down, the color and whether the box shows
 * through walls. A feature that highlights something creates one of these, registers
 * {@link #all()} as its settings and answers its rule with {@link #style()}.
 */
public final class HighlightSettings {

    private final ChoiceSetting mode;
    private final ColorSetting color;
    private final BooleanSetting throughWalls;

    /**
     * Creates the settings.
     *
     * @param subject      what is highlighted, in words that fit "how ... is highlighted"
     * @param followColor  the color it follows until the player picks one
     * @param defaultMode  the mode at first
     */
    public HighlightSettings(String subject, IntSupplier followColor, HighlightMode defaultMode) {
        List<ChoiceSetting.Option> options = new ArrayList<>();
        for (HighlightMode each : HighlightMode.values()) {
            options.add(new ChoiceSetting.Option(each.id(), each.label()));
        }
        this.mode = new ChoiceSetting("Highlight",
                "How " + subject + " is highlighted.",
                options, defaultMode.id());
        this.color = new ColorSetting("Highlight Color",
                "The color of the hitbox and the glow.",
                followColor);
        this.throughWalls = new BooleanSetting("Hitbox Through Walls",
                "Show the hitbox through blocks.", true);
    }

    /**
     * Names the fixed color older versions saved, so an old config follows the theme.
     *
     * @param oldDefault the old default color
     * @return this bundle
     */
    public HighlightSettings legacyColor(int oldDefault) {
        color.legacyDefault(oldDefault);
        return this;
    }

    /**
     * Returns the settings in the order they are shown.
     *
     * @return the mode, the color and the through-walls switch
     */
    public List<Setting<?>> all() {
        return List.of(mode, color, throughWalls);
    }

    /**
     * Returns the highlight as it is set now.
     *
     * @return the style, whose mode is off when nothing is to be drawn
     */
    public HighlightStyle style() {
        return new HighlightStyle(HighlightMode.fromId(mode.getValue()), color.getValue(), throughWalls.getValue());
    }
}
