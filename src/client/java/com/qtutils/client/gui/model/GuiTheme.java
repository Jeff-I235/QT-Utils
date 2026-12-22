package com.qtutils.client.gui.model;

import com.qtutils.client.featuremanager.settings.IntSetting;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * The theme: the accent color, the secondary color, the background opacity, the text size and the
 * chroma speed.
 * Every color of the settings window follows from these, and nothing else in the window holds a
 * color value, so a new theme option or a background image only has to change this. On-screen
 * elements and feature colors such as the golem highlight follow the accent and secondary colors
 * until the player gives them their own. No game code.
 */
public final class GuiTheme {

    //The accent color the window starts with
    public static final int DEFAULT_ACCENT = 0xFF4048CF;
    //The secondary color at first: white, the color of the main text of HUD elements
    public static final int DEFAULT_SECONDARY = 0xFFFFFFFF;

    //Saved keys
    private static final String ACCENT_KEY = "accent";
    private static final String SECONDARY_KEY = "secondary";
    private static final String OPACITY_KEY = "background_opacity";
    private static final String TEXT_SIZE_KEY = "text_size";
    private static final String CHROMA_SPEED_KEY = "chroma_speed";

    private static final GuiTheme CURRENT = new GuiTheme();

    private int accent = DEFAULT_ACCENT;
    private int secondary = DEFAULT_SECONDARY;
    private final IntSetting backgroundOpacity = new IntSetting("Background Opacity",
            "How solid the sidebar and page backgrounds are.",
            100, 0, 100, 5, "%");
    private final IntSetting textSize = new IntSetting("Text Size",
            "The size of the text and controls in this window.",
            100, 70, 150, 5, "%");

    /**
     * Returns the theme the window uses.
     *
     * @return the shared theme
     */
    public static GuiTheme current() {
        return CURRENT;
    }

    /**
     * Returns the accent color, from which the bar, switches, sliders and highlights take their
     * shades.
     *
     * @return the accent as solid ARGB
     */
    public int accent() {
        return accent;
    }

    /**
     * Sets the accent color. Any alpha is ignored, the accent is always solid.
     *
     * @param argb the new accent
     */
    public void setAccent(int argb) {
        accent = 0xFF000000 | (argb & 0xFFFFFF);
    }

    /**
     * Tells whether the accent is still the built-in one.
     *
     * @return {@code true} if unchanged
     */
    public boolean isAccentDefault() {
        return accent == DEFAULT_ACCENT;
    }

    /**
     * Returns the secondary color, which HUD elements use for their main text unless they have a
     * color of their own.
     *
     * @return the color as opaque ARGB
     */
    public int secondary() {
        return secondary;
    }

    /**
     * Sets the secondary color. It is made fully opaque.
     *
     * @param argb the new color
     */
    public void setSecondary(int argb) {
        secondary = 0xFF000000 | (argb & 0xFFFFFF);
    }

    /**
     * Tells whether the secondary color is the standard one.
     *
     * @return {@code true} if it is
     */
    public boolean isSecondaryDefault() {
        return secondary == DEFAULT_SECONDARY;
    }

    private final IntSetting chromaSpeed = new IntSetting("Chroma Speed",
            "How fast chroma colors move.",
            100, 25, 400, 25, "%");

    /**
     * Returns the background opacity setting, a slider from 0 to 100 percent.
     *
     * @return the setting
     */
    public IntSetting backgroundOpacity() {
        return backgroundOpacity;
    }

    /**
     * Returns the text size setting, a slider in percent.
     *
     * @return the setting
     */
    public IntSetting textSize() {
        return textSize;
    }

    /**
     * Returns the chroma speed setting, a slider in percent. 100 is the normal speed.
     *
     * @return the setting
     */
    public IntSetting chromaSpeed() {
        return chromaSpeed;
    }

    /**
     * Returns how much the window's text and controls are scaled.
     *
     * @return 1.0 for the normal size
     */
    public float textScale() {
        return textSize.getValue() / 100f;
    }

    /**
     * Returns a color of the window. The accent and the colors that follow it come from the
     * accent, the two backgrounds take their alpha from the opacity, and the rest are fixed.
     *
     * @param color the color wanted
     * @return the ARGB value
     */
    public int get(ThemeColor color) {
        return switch (color) {
            case BAR, ACCENT -> accent;
            case BAR_TAB -> darken(accent, 0.35f);
            case SIDEBAR, PAGE -> withAlpha(color.defaultColor(), Math.round(255f * backgroundOpacity.getValue() / 100f));
            default -> color.defaultColor();
        };
    }

    /**
     * Puts the accent, the background opacity and the text size back to their built-in values.
     */
    public void resetAll() {
        accent = DEFAULT_ACCENT;
        secondary = DEFAULT_SECONDARY;
        backgroundOpacity.reset();
        textSize.reset();
        chromaSpeed.reset();
    }

    /**
     * Returns what differs from the built-in values, as saved text.
     *
     * @return key to text, in a fixed order; empty when nothing was changed
     */
    public Map<String, String> toMap() {
        Map<String, String> saved = new LinkedHashMap<>();
        if (!isAccentDefault()) saved.put(ACCENT_KEY, toHex(accent));
        if (!isSecondaryDefault()) saved.put(SECONDARY_KEY, toHex(secondary));
        if (backgroundOpacity.getValue() != backgroundOpacity.getDefaultValue()) {
            saved.put(OPACITY_KEY, String.valueOf(backgroundOpacity.getValue()));
        }
        if (textSize.getValue() != textSize.getDefaultValue()) {
            saved.put(TEXT_SIZE_KEY, String.valueOf(textSize.getValue()));
        }
        if (chromaSpeed.getValue() != chromaSpeed.getDefaultValue()) {
            saved.put(CHROMA_SPEED_KEY, String.valueOf(chromaSpeed.getValue()));
        }
        return saved;
    }

    /**
     * Loads saved values. Anything missing or unreadable keeps its built-in value.
     *
     * @param saved key to text, as written by {@link #toMap()}
     */
    public void load(Map<String, String> saved) {
        resetAll();
        if (saved == null) return;
        Integer color = parseHex(saved.get(ACCENT_KEY));
        if (color != null) setAccent(color);
        Integer second = parseHex(saved.get(SECONDARY_KEY));
        if (second != null) setSecondary(second);
        Integer opacity = SliderMath.parse(saved.get(OPACITY_KEY));
        if (opacity != null) backgroundOpacity.setValue(opacity);
        Integer size = SliderMath.parse(saved.get(TEXT_SIZE_KEY));
        if (size != null) textSize.setValue(size);
        Integer chroma = SliderMath.parse(saved.get(CHROMA_SPEED_KEY));
        if (chroma != null) chromaSpeed.setValue(chroma);
    }

    /**
     * Reads a color typed as hex, with or without a leading {@code #}.
     *
     * @param text six digits for a solid color or eight with the alpha first
     * @return the ARGB value, or {@code null} if the text is not a color
     */
    public static Integer parseHex(String text) {
        if (text == null) return null;
        String digits = text.trim();
        if (digits.startsWith("#")) digits = digits.substring(1);
        if (digits.length() != 6 && digits.length() != 8) return null;
        for (int i = 0; i < digits.length(); i++) {
            if (Character.digit(digits.charAt(i), 16) < 0) return null;
        }
        long value = Long.parseLong(digits, 16);
        if (digits.length() == 6) value |= 0xFF000000L;
        return (int) value;
    }

    /**
     * Writes a color as hex. A solid color has six digits, a see-through one eight.
     *
     * @param argb the color
     * @return the text, such as {@code #3F48CC}
     */
    public static String toHex(int argb) {
        if ((argb >>> 24) == 0xFF) return String.format(Locale.ROOT, "#%06X", argb & 0xFFFFFF);
        return String.format(Locale.ROOT, "#%08X", argb);
    }

    /**
     * Returns a color with another alpha.
     *
     * @param argb  the color
     * @param alpha the new alpha, 0 to 255
     * @return the color with that alpha
     */
    public static int withAlpha(int argb, int alpha) {
        return (Math.max(0, Math.min(255, alpha)) << 24) | (argb & 0xFFFFFF);
    }

    /**
     * Blends two colors.
     *
     * @param from the color at 0
     * @param to   the color at 1
     * @param t    how far toward {@code to}, 0 to 1
     * @return the blend, with the alpha blended too
     */
    public static int mix(int from, int to, float t) {
        float clamped = Math.max(0f, Math.min(1f, t));
        int result = 0;
        for (int shift = 0; shift <= 24; shift += 8) {
            int a = (from >>> shift) & 0xFF;
            int b = (to >>> shift) & 0xFF;
            int channel = Math.round(a + (b - a) * clamped);
            result |= channel << shift;
        }
        return result;
    }

    /**
     * Makes a color lighter, keeping its alpha.
     *
     * @param argb   the color
     * @param amount how much white to add, 0 to 1
     * @return the lighter color
     */
    public static int lighten(int argb, float amount) {
        return withAlpha(mix(argb | 0xFF000000, 0xFFFFFFFF, amount), argb >>> 24);
    }

    /**
     * Makes a color darker, keeping its alpha.
     *
     * @param argb   the color
     * @param amount how much black to add, 0 to 1
     * @return the darker color
     */
    public static int darken(int argb, float amount) {
        return withAlpha(mix(argb | 0xFF000000, 0xFF000000, amount), argb >>> 24);
    }
}
