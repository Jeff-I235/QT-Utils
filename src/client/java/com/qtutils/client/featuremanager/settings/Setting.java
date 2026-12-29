package com.qtutils.client.featuremanager.settings;

import java.util.Locale;

/**
 * A named, saved value a feature exposes in the settings screen.
 *
 * @param <T> the value type
 */
public abstract class Setting<T> {

    private final String name;
    private final String description;
    private final T defaultValue;
    private T value;
    private String keyOverride;
    private boolean ayor;
    private boolean hidden;

    /**
     * Constructs a new configurable setting with a default value.
     *
     * @param name         the display name shown in the GUI
     * @param description  a short explanation of what the setting controls
     * @param defaultValue the initial and reset value for this setting
     */
    protected Setting(String name, String description, T defaultValue) {
        this.name = name;
        this.description = description;
        this.defaultValue = defaultValue;
        this.value = defaultValue;
    }

    /**
     * Returns the display name of this setting.
     *
     * @return the setting name
     */
    public String getName() {
        return name;
    }

    /**
     * Returns the description of this setting.
     *
     * @return the setting description
     */
    public String getDescription() {
        return description;
    }

    /**
     * Returns the default value of this setting.
     *
     * @return the default value
     */
    public T getDefaultValue() {
        return defaultValue;
    }

    /**
     * Returns the current value of this setting.
     *
     * @return the current value
     */
    public T getValue() {
        return value;
    }

    /**
     * Updates the current value of this setting.
     *
     * @param value the new value to assign
     */
    public void setValue(T value) {
        this.value = value;
    }

    /**
     * Marks this setting as use at your own risk: it automates something or shows things through
     * walls. The settings window adds a dark blue [AYOR] tag to its name.
     */
    public void markAyor() {
        this.ayor = true;
    }

    /**
     * Tells whether this setting is marked use at your own risk.
     *
     * @return {@code true} if the settings window tags it
     */
    public boolean isAyor() {
        return ayor;
    }

    //Keeps the value in the config without a row in the settings window, for one the mod finds out itself
    public void hide() {
        this.hidden = true;
    }

    public boolean isHidden() {
        return hidden;
    }

    /**
     * Restores this setting to its default value.
     */
    public void reset() {
        this.value = defaultValue;
    }

    /**
     * Generates a snake_case key from the setting name for JSON serialization.
     *
     * @return the normalized configuration key
     */
    public String getKey() {
        if (keyOverride != null) return keyOverride;
        String lowerName = name.toLowerCase(Locale.ROOT);
        String underscored = lowerName.replaceAll("[^a-z0-9]+", "_");
        return underscored.replaceAll("^_|_$", "");
    }

    /**
     * Fixes the config key, so a setting keeps its saved value when its display name changes.
     *
     * @param key the config key to use instead of one derived from the name
     */
    protected void setKeyOverride(String key) {
        this.keyOverride = key;
    }
}
