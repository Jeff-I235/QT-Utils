package com.qtutils.client.featuremanager.settings;

import java.util.function.IntSupplier;

/**
 * A setting that is a solid color. Until the player picks one it follows another color, such as
 * the theme's accent, so it changes with it; resetting goes back to following. The value is an
 * ARGB int that is always fully opaque.
 */
public class ColorSetting extends Setting<Integer> {

    private static final int OPAQUE = 0xFF000000;

    private final IntSupplier fallback;
    private Integer custom;
    //A color older versions saved as the fixed default; read back, it means "follow" again
    private Integer legacyDefault;

    /**
     * Creates the setting.
     *
     * @param name        the name shown in the GUI
     * @param description what it colors
     * @param fallback    the color it follows until the player picks one
     */
    public ColorSetting(String name, String description, IntSupplier fallback) {
        super(name, description, fallback.getAsInt() | OPAQUE);
        this.fallback = fallback;
    }

    @Override
    public Integer getValue() {
        return custom != null ? custom : fallback.getAsInt() | OPAQUE;
    }

    @Override
    public Integer getDefaultValue() {
        return fallback.getAsInt() | OPAQUE;
    }

    @Override
    public void setValue(Integer color) {
        if (color == null) return;
        custom = color | OPAQUE;
    }

    @Override
    public void reset() {
        custom = null;
    }

    /**
     * Restores a color read from the config. The old fixed default, which earlier versions saved
     * even when the player never changed it, is taken as following instead.
     *
     * @param color the saved color
     */
    public void loadSaved(int color) {
        if (legacyDefault != null && (color | OPAQUE) == legacyDefault) {
            custom = null;
        } else {
            setValue(color);
        }
    }

    /**
     * Names the fixed default older versions saved, so a config from before the color followed
     * the theme is read as following.
     *
     * @param color the old default
     * @return this setting
     */
    public ColorSetting legacyDefault(int color) {
        legacyDefault = color | OPAQUE;
        return this;
    }

    /**
     * Tells whether the player picked a color, so it must be saved.
     *
     * @return {@code false} while it follows the fallback
     */
    public boolean isCustom() {
        return custom != null;
    }

    /**
     * Sets the config key instead of the one made from the name.
     *
     * @param key the key
     * @return this setting
     */
    public ColorSetting key(String key) {
        setKeyOverride(key);
        return this;
    }
}
