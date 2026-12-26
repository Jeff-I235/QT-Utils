package com.qtutils.client.gui.model;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Where each on-screen element sits and how big it is. A position is the element's top-left corner
 * as a share of the screen (0 to 1), so an element keeps its place when the window or the GUI
 * scale changes; a scale is a percent. Ids that were never registered are ignored. No game code.
 */
public final class HudLayout {

    //Smallest scale, in percent
    public static final int MIN_SCALE = 20;
    //Largest scale, in percent
    public static final int MAX_SCALE = 300;
    //The step one scroll notch changes the scale by, in percent
    public static final int SCALE_STEP = 5;
    //The scale of a new element, in percent
    public static final int DEFAULT_SCALE = 100;
    //The largest width or height an element can be given, in its own pixels at 100%
    public static final int MAX_SIZE = 2000;

    /**
     * One element's place and size.
     *
     * @param x     the left edge as a share of the screen width, 0 to 1
     * @param y     the top edge as a share of the screen height, 0 to 1
     * @param scale the size in percent
     */
    public record Placement(double x, double y, int scale) {}

    /**
     * Every element's place, size and look at one moment, to go back to. See {@link #state()}.
     */
    public record State(Map<String, Placement> placements, Map<String, Integer> accents, Map<String, Integer> primaries,
                        Map<String, HudAlign> aligns, Map<String, Boolean> backgrounds, Map<String, Boolean> chromas,
                        Map<String, Boolean> secondaryChromas, Map<String, List<Integer>> sizes) {}

    private static final HudLayout CURRENT = new HudLayout();

    private final Map<String, Placement> defaults = new LinkedHashMap<>();
    private final Map<String, Placement> placements = new LinkedHashMap<>();
    private final Map<String, Integer> accents = new LinkedHashMap<>();
    private final Map<String, Integer> primaries = new LinkedHashMap<>();
    private final Map<String, HudAlign> aligns = new LinkedHashMap<>();
    private final Map<String, Boolean> backgrounds = new LinkedHashMap<>();
    private final Map<String, Boolean> chromas = new LinkedHashMap<>();
    private final Map<String, Boolean> secondaryChromas = new LinkedHashMap<>();
    //The width and height of the elements that can be resized on their own, 0 for the element's own size
    private final Map<String, int[]> sizes = new LinkedHashMap<>();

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
     * Adds an element with its built-in place. The first registration of an id wins. Its colors
     * follow the theme until the player picks its own.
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
        aligns.put(id, HudAlign.LEFT);
        backgrounds.put(id, Boolean.FALSE);
        chromas.put(id, Boolean.FALSE);
        secondaryChromas.put(id, Boolean.FALSE);
    }

    /**
     * Copies how everything is now. Two copies are equal if nothing changed between them.
     *
     * @return the copy, which later changes do not touch
     */
    public State state() {
        Map<String, List<Integer>> sizeCopy = new LinkedHashMap<>();
        sizes.forEach((id, size) -> sizeCopy.put(id, List.of(size[0], size[1])));
        return new State(new LinkedHashMap<>(placements), new LinkedHashMap<>(accents), new LinkedHashMap<>(primaries),
                new LinkedHashMap<>(aligns), new LinkedHashMap<>(backgrounds), new LinkedHashMap<>(chromas),
                new LinkedHashMap<>(secondaryChromas), sizeCopy);
    }

    /**
     * Puts everything back to how it was.
     *
     * @param state what {@link #state()} returned then
     */
    public void restore(State state) {
        //Every element has these, so an element added since keeps its own
        placements.putAll(state.placements());
        aligns.putAll(state.aligns());
        backgrounds.putAll(state.backgrounds());
        chromas.putAll(state.chromas());
        secondaryChromas.putAll(state.secondaryChromas());
        //Only elements that were changed have these
        accents.clear();
        accents.putAll(state.accents());
        primaries.clear();
        primaries.putAll(state.primaries());
        sizes.clear();
        state.sizes().forEach((id, size) -> sizes.put(id, new int[]{size.get(0), size.get(1)}));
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
     * Puts one element back to its built-in place and size. Its accent color is not changed.
     *
     * @param id the element id
     */
    public void reset(String id) {
        Placement place = defaults.get(id);
        if (place != null) placements.put(id, place);
        sizes.remove(id);
    }

    /**
     * Returns the width an element was given, for the elements that can be widened or narrowed.
     * It is in the element's own pixels at 100%, before the scale.
     *
     * @param id the element id
     * @return the width, or 0 for the element's own width
     */
    public int width(String id) {
        int[] size = sizes.get(id);
        return size == null ? 0 : size[0];
    }

    /**
     * Returns the height an element was given, for the elements that can be made taller or shorter.
     * It is in the element's own pixels at 100%, before the scale.
     *
     * @param id the element id
     * @return the height, or 0 for the element's own height
     */
    public int height(String id) {
        int[] size = sizes.get(id);
        return size == null ? 0 : size[1];
    }

    /**
     * Gives a registered element a width and height of its own. Whether the element uses them is up
     * to the element: only some can be resized. A value of 0 or less leaves that side at the
     * element's own size.
     *
     * @param id     the element id
     * @param width  the width in pixels at 100%, or 0
     * @param height the height in pixels at 100%, or 0
     */
    public void setSize(String id, int width, int height) {
        if (!defaults.containsKey(id)) return;
        int safeWidth = Math.max(0, Math.min(MAX_SIZE, width));
        int safeHeight = Math.max(0, Math.min(MAX_SIZE, height));
        if (safeWidth == 0 && safeHeight == 0) sizes.remove(id);
        else sizes.put(id, new int[] {safeWidth, safeHeight});
    }

    /**
     * Tells whether an element has its own size on neither side.
     *
     * @param id the element id
     * @return {@code true} if it has none
     */
    public boolean isSizeDefault(String id) {
        return !sizes.containsKey(id);
    }

    /**
     * Restores one saved size. An id nobody registered is ignored.
     *
     * @param id     the element id
     * @param width  the saved width, or 0
     * @param height the saved height, or 0
     */
    public void loadSize(String id, int width, int height) {
        setSize(id, width, height);
    }

    /**
     * Returns an element's accent color: its own if the player picked one, else the theme's accent.
     *
     * @param id the element id
     * @return the color as opaque ARGB
     */
    public int accent(String id) {
        Integer color = accents.get(id);
        return color != null ? color : GuiTheme.current().accent();
    }

    /**
     * Gives a registered element an accent color of its own. The color is made fully opaque.
     *
     * @param id    the element id
     * @param color the new color
     */
    public void setAccent(String id, int color) {
        if (!defaults.containsKey(id)) return;
        accents.put(id, opaque(color));
    }

    /**
     * Makes one element's accent color follow the theme again.
     *
     * @param id the element id
     */
    public void resetAccent(String id) {
        accents.remove(id);
    }

    /**
     * Tells whether an element's accent color follows the theme.
     *
     * @param id the element id
     * @return {@code true} if it has no color of its own
     */
    public boolean isAccentDefault(String id) {
        return !accents.containsKey(id);
    }

    /**
     * Returns the elements that have an accent color of their own, for saving.
     *
     * @return id to color, in the order they were set
     */
    public Map<String, Integer> savedAccents() {
        return new LinkedHashMap<>(accents);
    }

    /**
     * Restores one saved accent color. An id nobody registered is ignored.
     *
     * @param id    the element id
     * @param color the saved color
     */
    public void loadAccent(String id, int color) {
        setAccent(id, color);
    }

    /**
     * Returns an element's primary color, the color of its main text such as its labels: its own
     * if the player picked one, else the theme's secondary color.
     *
     * @param id the element id
     * @return the color as opaque ARGB
     */
    public int primary(String id) {
        Integer color = primaries.get(id);
        return color != null ? color : GuiTheme.current().secondary();
    }

    /**
     * Gives a registered element a primary color of its own. The color is made fully opaque.
     *
     * @param id    the element id
     * @param color the color
     */
    public void setPrimary(String id, int color) {
        if (defaults.containsKey(id)) primaries.put(id, opaque(color));
    }

    /**
     * Makes one element's primary color follow the theme again.
     *
     * @param id the element id
     */
    public void resetPrimary(String id) {
        primaries.remove(id);
    }

    /**
     * Tells whether an element's primary color follows the theme.
     *
     * @param id the element id
     * @return {@code true} if it has no color of its own
     */
    public boolean isPrimaryDefault(String id) {
        return !primaries.containsKey(id);
    }

    /**
     * Restores one saved primary color. An id nobody registered is ignored.
     *
     * @param id    the element id
     * @param color the saved color
     */
    public void loadPrimary(String id, int color) {
        setPrimary(id, color);
    }

    /**
     * Returns how an element's lines sit inside it.
     *
     * @param id the element id
     * @return the alignment, left for an unknown id
     */
    public HudAlign align(String id) {
        HudAlign align = aligns.get(id);
        return align == null ? HudAlign.LEFT : align;
    }

    /**
     * Changes how a registered element's lines sit inside it.
     *
     * @param id    the element id
     * @param align the alignment
     */
    public void setAlign(String id, HudAlign align) {
        if (aligns.containsKey(id) && align != null) aligns.put(id, align);
    }

    /**
     * Tells whether an element has a background behind its text.
     *
     * @param id the element id
     * @return {@code true} if it has, {@code false} for an unknown id
     */
    public boolean background(String id) {
        Boolean on = backgrounds.get(id);
        return on != null && on;
    }

    /**
     * Turns a registered element's background on or off.
     *
     * @param id the element id
     * @param on {@code true} for a background
     */
    public void setBackground(String id, boolean on) {
        if (backgrounds.containsKey(id)) backgrounds.put(id, on);
    }

    /**
     * Tells whether an element's accent-colored text is drawn in chroma (a moving rainbow).
     *
     * @param id the element id
     * @return {@code true} for chroma
     */
    public boolean chroma(String id) {
        Boolean on = chromas.get(id);
        return on != null && on;
    }

    /**
     * Turns chroma on or off for a registered element.
     *
     * @param id the element id
     * @param on {@code true} for chroma
     */
    public void setChroma(String id, boolean on) {
        if (chromas.containsKey(id)) chromas.put(id, on);
    }

    /**
     * Tells whether an element's secondary-colored text, such as its values, is drawn in chroma.
     *
     * @param id the element id
     * @return {@code true} for chroma
     */
    public boolean chromaSecondary(String id) {
        Boolean on = secondaryChromas.get(id);
        return on != null && on;
    }

    /**
     * Turns chroma on or off for a registered element's secondary color.
     *
     * @param id the element id
     * @param on {@code true} for chroma
     */
    public void setChromaSecondary(String id, boolean on) {
        if (secondaryChromas.containsKey(id)) secondaryChromas.put(id, on);
    }

    /**
     * Tells whether an element has its built-in look: theme colors, alignment,
     * background and chroma.
     *
     * @param id the element id
     * @return {@code true} if none was changed
     */
    public boolean isLookDefault(String id) {
        return isAccentDefault(id) && isPrimaryDefault(id) && align(id) == HudAlign.LEFT && !background(id) && !chroma(id)
                && !chromaSecondary(id);
    }

    /**
     * Puts one element's look back to the built-in one. Its place and size are not changed.
     *
     * @param id the element id
     */
    public void resetLook(String id) {
        resetAccent(id);
        resetPrimary(id);
        if (aligns.containsKey(id)) aligns.put(id, HudAlign.LEFT);
        if (backgrounds.containsKey(id)) backgrounds.put(id, Boolean.FALSE);
        if (chromas.containsKey(id)) chromas.put(id, Boolean.FALSE);
        if (secondaryChromas.containsKey(id)) secondaryChromas.put(id, Boolean.FALSE);
    }

    /**
     * Returns the elements whose look differs from the built-in one, for saving.
     *
     * @return the ids, in registration order
     */
    public Set<String> changedLooks() {
        Set<String> changed = new LinkedHashSet<>();
        for (String id : defaults.keySet()) {
            if (!isLookDefault(id)) changed.add(id);
        }
        return changed;
    }

    /**
     * Restores one saved look. An id nobody registered is ignored, and a part that was not saved
     * (given as {@code null}) keeps its built-in value.
     *
     * @param id         the element id
     * @param align      the saved alignment, or {@code null}
     * @param background the saved background setting, or {@code null}
     * @param chroma     the saved chroma setting, or {@code null}
     */
    public void loadLook(String id, HudAlign align, Boolean background, Boolean chroma) {
        loadLook(id, align, background, chroma, null);
    }

    /**
     * Restores one saved look, including the chroma of the secondary color. An id nobody registered
     * is ignored, and a part that was not saved (given as {@code null}) keeps its built-in value.
     *
     * @param id              the element id
     * @param align           the saved alignment, or {@code null}
     * @param background      the saved background setting, or {@code null}
     * @param chroma          the saved chroma setting of the primary color, or {@code null}
     * @param secondaryChroma the saved chroma setting of the secondary color, or {@code null}
     */
    public void loadLook(String id, HudAlign align, Boolean background, Boolean chroma, Boolean secondaryChroma) {
        if (!defaults.containsKey(id)) return;
        if (align != null) aligns.put(id, align);
        if (background != null) backgrounds.put(id, background);
        if (chroma != null) chromas.put(id, chroma);
        if (secondaryChroma != null) secondaryChromas.put(id, secondaryChroma);
    }

    /**
     * Puts every element back to its built-in place, size and look.
     */
    public void resetAll() {
        placements.putAll(defaults);
        sizes.clear();
        for (String id : defaults.keySet()) {
            resetLook(id);
        }
    }

    /**
     * Tells whether an element is at its built-in place and size.
     *
     * @param id the element id
     * @return {@code true} if unchanged
     */
    public boolean isDefault(String id) {
        Placement place = placements.get(id);
        return (place == null || place.equals(defaults.get(id))) && isSizeDefault(id);
    }

    /**
     * Returns the elements that differ from their built-in place, for saving.
     *
     * @return id to placement, in registration order
     */
    public Map<String, Placement> saved() {
        Map<String, Placement> changed = new LinkedHashMap<>();
        for (Map.Entry<String, Placement> entry : placements.entrySet()) {
            if (!isDefault(entry.getKey())) changed.put(entry.getKey(), entry.getValue());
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

    private static int opaque(int color) {
        return 0xFF000000 | (color & 0xFFFFFF);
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
