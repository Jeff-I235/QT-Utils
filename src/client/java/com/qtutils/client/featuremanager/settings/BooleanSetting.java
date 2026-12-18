package com.qtutils.client.featuremanager.settings;

/**
 * An on/off setting shown as a toggle button.
 */
public class BooleanSetting extends Setting<Boolean> {

    /**
     * Constructs a boolean toggle sub-setting.
     *
     * @param name         the display name shown in the GUI
     * @param description  a short explanation of what the toggle controls
     * @param defaultValue the initial boolean state
     */
    public BooleanSetting(String name, String description, boolean defaultValue) {
        super(name, description, defaultValue);
    }

    /**
     * Flips the current boolean value between {@code true} and {@code false}.
     */
    public void toggle() {
        boolean current = getValue();
        setValue(!current);
    }

    /**
     * Fixes the config key, so the setting keeps its saved value when its display name changes.
     *
     * @param key the config key
     * @return this setting
     */
    public BooleanSetting key(String key) {
        setKeyOverride(key);
        return this;
    }
}
