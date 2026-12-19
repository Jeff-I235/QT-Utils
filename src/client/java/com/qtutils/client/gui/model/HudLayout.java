package com.qtutils.client.gui.model;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Where each on-screen element sits and how big it is. A position is the element's top-left corner
 * as a share of the screen (0 to 1), so an element keeps its place when the window or the GUI
 * scale changes; a scale is a percent. Ids that were never registered are ignored. No game code.
 */
public final class HudLayout {

    /** Smallest scale, in percent. */
    public static final int MIN_SCALE = 20;
    /** Largest scale, in percent. */
    public static final int MAX_SCALE = 300;
    /** The step one scroll notch changes the scale by, in percent. */
    public static final int SCALE_STEP = 5;
    /** The scale of a new element, in percent. */
    public static final int DEFAULT_SCALE = 100;

    /**
     * One element's place and size.
     *
     * @param x     the left edge as a share of the screen width, 0 to 1
     * @param y     the top edge as a share of the screen height, 0 to 1
     * @param scale the size in percent
     */
    public record Placement(double x, double y, int scale) {}

    private static final HudLayout CURRENT = new HudLayout();

    private final Map<String, Placement> defaults = new LinkedHashMap<>();
    private final Map<String, Placement> placements = new LinkedHashMap<>();

    private HudLayout() {}

    /**
     * Returns the layout the game uses.
     *
     * @return the shared layout
     */
    public static HudLayout current() {
        return CURRENT;
    }

    /**
     * Makes a fresh layout, for tests.
     *
     * @return an empty layout
     */
    public static HudLayout create() {
        return new HudLayout();
    }

    /**
     * Adds an element with its built-in place. The first registration of an id wins.
     *
     * @param id the element id
     * @param x  the built-in left edge as a share of the screen width
     * @param y  the built-in top edge as a share of the screen height
     */
    public void register(String id, double x, double y) {
        if (defaults.containsKey(id)) return;
        Placement place = sanitize(new Placement(x, y, DEFAULT_SCALE));
        defaults.put(id, place);
        placements.put(id, place);
    }

    /**
     * Tells whether an id was registered.
     *
     * @param id the element id
     * @return {@code true} if known
     */
    public boolean isRegistered(String id) {
        return defaults.containsKey(id);
    }

    /**
     * Returns an element's current place and size.
     *
     * @param id the element id
     * @return its placement, or the built-in default placement at the top-left if the id is unknown
     */
    public Placement get(String id) {
        Placement place = placements.get(id);
        return place != null ? place : new Placement(0, 0, DEFAULT_SCALE);
    }

    /**
     * Moves or resizes a registered element. Values are made valid first.
     *
     * @param id    the element id
     * @param place the new placement
     */
    public void set(String id, Placement place) {
        if (!defaults.containsKey(id) || place == null) return;
        placements.put(id, sanitize(place));
    }

    /**
     * Puts one element back to its built-in place and size.
     *
     * @param id the element id
     */
    public void reset(String id) {
        Placement place = defaults.get(id);
        if (place != null) placements.put(id, place);
    }

    /** Puts every element back to its built-in place and size. */
    public void resetAll() {
        placements.putAll(defaults);
    }

    /**
     * Tells whether an element is at its built-in place and size.
     *
     * @param id the element id
     * @return {@code true} if unchanged
     */
    public boolean isDefault(String id) {
        Placement place = placements.get(id);
        return place == null || place.equals(defaults.get(id));
    }

    /**
     * Returns the elements that differ from their built-in place, for saving.
     *
     * @return id to placement, in registration order
     */
    public Map<String, Placement> saved() {
        Map<String, Placement> changed = new LinkedHashMap<>();
        for (Map.Entry<String, Placement> entry : placements.entrySet()) {
            if (!entry.getValue().equals(defaults.get(entry.getKey()))) changed.put(entry.getKey(), entry.getValue());
        }
        return changed;
    }

    /**
     * Restores one saved element. A value that is not a number keeps the built-in one.
     *
     * @param id    the element id
     * @param x     the saved left edge
     * @param y     the saved top edge
     * @param scale the saved scale
     */
    public void load(String id, double x, double y, int scale) {
        Placement fallback = defaults.get(id);
        if (fallback == null) return;
        double safeX = Double.isFinite(x) ? x : fallback.x();
        double safeY = Double.isFinite(y) ? y : fallback.y();
        placements.put(id, sanitize(new Placement(safeX, safeY, scale)));
    }

    /**
     * Makes a placement valid: the position inside the screen and rounded to five decimals, the
     * scale in range and on a step.
     *
     * @param place the placement
     * @return the valid placement
     */
    public static Placement sanitize(Placement place) {
        return new Placement(round(clamp01(place.x())), round(clamp01(place.y())), clampScale(place.scale()));
    }

    /**
     * Snaps a scale to the nearest step and keeps it in range.
     *
     * @param scale the scale in percent
     * @return the valid scale
     */
    public static int clampScale(int scale) {
        int snapped = Math.round((float) scale / SCALE_STEP) * SCALE_STEP;
        return Math.max(MIN_SCALE, Math.min(MAX_SCALE, snapped));
    }

    /**
     * Returns the scale one scroll step away.
     *
     * @param scale     the current scale
     * @param direction positive for bigger, negative for smaller, zero for no change
     * @return the new scale, kept in range
     */
    public static int stepScale(int scale, int direction) {
        int step = Integer.signum(direction) * SCALE_STEP;
        return clampScale(clampScale(scale) + step);
    }

    /**
     * Returns where an element is on the screen: its top-left corner and its size once scaled. The
     * element is kept fully on the screen when it fits.
     *
     * @param place   the placement
     * @param screenW the screen width
     * @param screenH the screen height
     * @param boxW    the element's width at 100%
     * @param boxH    the element's height at 100%
     * @return the rectangle in screen pixels
     */
    public static Rect bounds(Placement place, int screenW, int screenH, int boxW, int boxH) {
        int w = scaled(boxW, place.scale());
        int h = scaled(boxH, place.scale());
        int left = clampPixel((int) Math.round(place.x() * screenW), screenW, w);
        int top = clampPixel((int) Math.round(place.y() * screenH), screenH, h);
        return new Rect(left, top, w, h);
    }

    /**
     * Returns a placement with the top-left corner at a screen pixel, moved inside the screen.
     *
     * @param place   the placement to move, which keeps its scale
     * @param left    the wanted left edge in pixels
     * @param top     the wanted top edge in pixels
     * @param screenW the screen width
     * @param screenH the screen height
     * @param boxW    the element's width at 100%
     * @param boxH    the element's height at 100%
     * @return the moved placement
     */
    public static Placement placeAt(Placement place, int left, int top, int screenW, int screenH, int boxW, int boxH) {
        int w = scaled(boxW, place.scale());
        int h = scaled(boxH, place.scale());
        int safeLeft = clampPixel(left, screenW, w);
        int safeTop = clampPixel(top, screenH, h);
        double x = screenW > 0 ? (double) safeLeft / screenW : 0;
        double y = screenH > 0 ? (double) safeTop / screenH : 0;
        return sanitize(new Placement(x, y, place.scale()));
    }

    /**
     * Returns a placement with a new scale and the top-left corner kept where it is on screen,
     * moved inside the screen if the bigger size would leave it.
     *
     * @param place    the placement to resize
     * @param newScale the wanted scale
     * @param screenW  the screen width
     * @param screenH  the screen height
     * @param boxW     the element's width at 100%
     * @param boxH     the element's height at 100%
     * @return the resized placement
     */
    public static Placement rescaled(Placement place, int newScale, int screenW, int screenH, int boxW, int boxH) {
        Rect now = bounds(place, screenW, screenH, boxW, boxH);
        Placement resized = new Placement(place.x(), place.y(), clampScale(newScale));
        return placeAt(resized, now.x(), now.y(), screenW, screenH, boxW, boxH);
    }

    private static int scaled(int size, int scalePercent) {
        return (int) Math.ceil(size * scalePercent / 100.0);
    }

    private static int clampPixel(int value, int screenSize, int size) {
        return Math.max(0, Math.min(value, Math.max(0, screenSize - size)));
    }

    private static double clamp01(double value) {
        if (Double.isNaN(value)) return 0.0;
        return Math.max(0.0, Math.min(1.0, value));
    }

    private static double round(double value) {
        return Math.round(value * 100000.0) / 100000.0;
    }
}
