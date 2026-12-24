package com.qtutils.client.featuremanager.settings;

/**
 * An on/off setting shown as a toggle button.
 */
public class BooleanSetting extends Setting<Boolean> {

    private String formerFeature;
    private String formerKey;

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

    /**
     * Names the feature this setting used to be, so the player's switch for it carries over once.
     *
     * @param configKey the feature's config key
     * @return this setting
     */
    public BooleanSetting formerFeature(String configKey) {
        formerFeature = configKey;
        return this;
    }

    /**
     * Names another setting of the same feature this one was split from. Until this one is saved
     * itself, it starts with that one's value.
     *
     * @param key the other setting's config key
     * @return this setting
     */
    public BooleanSetting formerKey(String key) {
        formerKey = key;
        return this;
    }

    //The config key of the setting this one was split from, or null
    public String getFormerKey() {
        return formerKey;
    }

    //The config key of the feature this setting used to be, or null
    public String getFormerFeature() {
        return formerFeature;
    }
}
