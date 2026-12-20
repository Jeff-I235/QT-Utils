package com.qtutils.client.featuremanager.settings;

import java.util.Locale;

/**
 * A whole-number setting shown as a slider, with bounds, a step and a unit.
 */
public class IntSetting extends Setting<Integer> {

    //Minecraft runs 20 game ticks per second
    private static final double TICKS_PER_SECOND = 20.0;

    private final int min;
    private final int max;
    private final int step;
    private final String suffix;
    private boolean showSeconds;
    private int displayDivisor = 1;
    private boolean unlimitedAtMax;

    /**
     * Constructs a bounded integer sub-setting suitable for GUI sliders.
     *
     * @param name         the display name shown in the GUI
     * @param description  a short explanation of what the value controls
     * @param defaultValue the initial integer value
     * @param min          the minimum allowed value (inclusive)
     * @param max          the maximum allowed value (inclusive)
     * @param step         the step increment used when snapping slider values
     * @param suffix       an optional unit label appended in the UI (e.g., {@code " ticks"})
     */
    public IntSetting(String name, String description, int defaultValue, int min, int max, int step, String suffix) {
        super(name, description, defaultValue);
        this.min = min;
        this.max = max;
        this.step = Math.max(1, step);
        this.suffix = (suffix == null) ? "" : suffix;
    }

    /**
     * Returns the minimum allowed value.
     *
     * @return the minimum bound
     */
    public int getMin() {
        return min;
    }

    /**
     * Returns the maximum allowed value.
     *
     * @return the maximum bound
     */
    public int getMax() {
        return max;
    }

    /**
     * Returns the step increment for this setting.
     *
     * @return the step size
     */
    public int getStep() {
        return step;
    }

    /**
     * Returns the display unit suffix for this setting.
     *
     * @return the unit suffix string
     */
    public String getSuffix() {
        return suffix;
    }

    /**
     * Clamps the incoming integer to {@code [min, max]} before storing it.
     *
     * @param value the requested integer value
     */
    @Override
    public void setValue(Integer value) {
        if (value == null) return;
        int clamped = Math.max(min, Math.min(max, value));
        super.setValue(clamped);
    }

    /**
     * Fixes the config key, so the setting keeps its saved value when its display name changes.
     *
     * @param key the config key
     * @return this setting
     */
    public IntSetting key(String key) {
        setKeyOverride(key);
        return this;
    }

    /**
     * Marks the value as a number of game ticks, so the UI also shows it in seconds.
     *
     * @return this setting
     */
    public IntSetting showSeconds() {
        this.showSeconds = true;
        return this;
    }

    /**
     * Shows the value divided by a number with two decimals, so a whole number stored in hundredths
     * reads as {@code 1.50}. Only the display changes; the stored value stays a whole number.
     *
     * @param divisor what the stored value is divided by when shown
     * @return this setting
     */
    public IntSetting decimal(int divisor) {
        this.displayDivisor = Math.max(1, divisor);
        return this;
    }

    /**
     * Shows the word Unlimited when the value is at its top. Only the display changes.
     *
     * @return this setting
     */
    public IntSetting unlimitedAtMax() {
        this.unlimitedAtMax = true;
        return this;
    }

    /**
     * Formats the current value for display, with its unit and, for tick values, the seconds.
     *
     * @return the display text, such as {@code "25 ticks (1.25s)"} or {@code "8 px"}
     */
    public String formatValue() {
        int current = getValue();
        if (unlimitedAtMax && current >= max) return "Unlimited";
        String text = displayDivisor > 1
                ? String.format(Locale.ROOT, "%.2f", current / (double) displayDivisor) + suffix
                : current + suffix;
        if (!showSeconds) return text;
        return text + String.format(Locale.ROOT, " (%.2fs)", current / TICKS_PER_SECOND);
    }
}
