package com.qtutils.client.gui.model;

/**
 * A color as hue, saturation and value, which is how a color picker moves around the colors. No
 * game code.
 *
 * @param h hue, 0 to 1 (the full circle)
 * @param s saturation, 0 to 1
 * @param v value (brightness), 0 to 1
 */
public record Hsv(float h, float s, float v) {

    /**
     * Converts an RGB color. The alpha is ignored.
     *
     * @param rgb the color
     * @return the same color as hue, saturation and value
     */
    public static Hsv fromRgb(int rgb) {
        float r = ((rgb >> 16) & 0xFF) / 255f;
        float g = ((rgb >> 8) & 0xFF) / 255f;
        float b = (rgb & 0xFF) / 255f;
        float max = Math.max(r, Math.max(g, b));
        float min = Math.min(r, Math.min(g, b));
        float delta = max - min;
        float hue;
        if (delta == 0f) hue = 0f;
        else if (max == r) hue = (((g - b) / delta) % 6f) / 6f;
        else if (max == g) hue = (((b - r) / delta) + 2f) / 6f;
        else hue = (((r - g) / delta) + 4f) / 6f;
        if (hue < 0f) hue += 1f;
        float saturation = max == 0f ? 0f : delta / max;
        return new Hsv(hue, saturation, max);
    }

    /**
     * Converts to a solid ARGB color.
     *
     * @return the color with alpha 255
     */
    public int toRgb() {
        float hue = (h - (float) Math.floor(h)) * 6f;
        float sat = clamp(s);
        float val = clamp(v);
        int sector = (int) hue;
        float fraction = hue - sector;
        float p = val * (1f - sat);
        float q = val * (1f - sat * fraction);
        float t = val * (1f - sat * (1f - fraction));
        float r;
        float g;
        float b;
        switch (sector % 6) {
            case 0 -> { r = val; g = t; b = p; }
            case 1 -> { r = q; g = val; b = p; }
            case 2 -> { r = p; g = val; b = t; }
            case 3 -> { r = p; g = q; b = val; }
            case 4 -> { r = t; g = p; b = val; }
            default -> { r = val; g = p; b = q; }
        }
        return 0xFF000000 | (channel(r) << 16) | (channel(g) << 8) | channel(b);
    }

    private static float clamp(float value) {
        return Math.max(0f, Math.min(1f, value));
    }

    private static int channel(float value) {
        return Math.round(clamp(value) * 255f);
    }
}
