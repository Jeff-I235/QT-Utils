package com.qtutils.client.gui;

import com.qtutils.client.QTUtilsClient;
import com.qtutils.client.config.ConfigManager;
import com.qtutils.client.gui.model.GuiTheme;
import com.qtutils.client.gui.model.Rect;
import com.qtutils.client.gui.model.ThemeColor;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.util.function.BooleanSupplier;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

/**
 * What the parts of the settings window share: the font, the theme, which text field has the
 * keyboard, saving, and the few shapes every part draws.
 */
final class UiContext {

    final Font font;
    private final GuiTheme theme = GuiTheme.current();
    private final Runnable onThemeCommitted;
    private final Runnable onLayoutChanged;
    private final Runnable saver;
    private TextField focused;
    private ColorHost colorHost;

    /**
     * Whatever shows the color popup for a row. The settings window is the only one.
     */
    interface ColorHost {

        /**
         * Opens the popup for a color.
         *
         * @param title       the name of the color
         * @param getter      reads the color
         * @param setter      writes the color
         * @param changed     tells whether the player picked a color
         * @param resetAction puts the color back
         * @param anchor      the swatch in content coordinates
         */
        void open(String title, IntSupplier getter, IntConsumer setter, BooleanSupplier changed, Runnable resetAction,
                  Rect anchor);
    }

    /**
     * Creates the shared state.
     *
     * @param font             the font
     * @param onThemeCommitted called when a theme value is final, so the window can lay itself out again
     * @param onLayoutChanged  called when a row changed its own height, such as an opened drop-down
     */
    UiContext(Font font, Runnable onThemeCommitted, Runnable onLayoutChanged) {
        this(font, onThemeCommitted, onLayoutChanged, () -> ConfigManager.save(QTUtilsClient.FEATURES));
    }

    /**
     * Creates the shared state for a window that saves something other than the settings.
     *
     * @param font             the font
     * @param onThemeCommitted called when a theme value is final
     * @param onLayoutChanged  called when a row changed its own height
     * @param saver            saves what the window edits
     */
    UiContext(Font font, Runnable onThemeCommitted, Runnable onLayoutChanged, Runnable saver) {
        this.saver = saver;
        this.font = font;
        this.onThemeCommitted = onThemeCommitted;
        this.onLayoutChanged = onLayoutChanged;
    }

    /**
     * Returns a theme color.
     *
     * @param color the color
     * @return the ARGB value
     */
    int color(ThemeColor color) {
        return theme.get(color);
    }

    /**
     * Gives the keyboard to a field. The field that had it finishes its edit.
     *
     * @param field the field to focus
     */
    void focus(TextField field) {
        TextField previous = focused;
        focused = field;
        if (previous != null && previous != field) previous.blur();
    }

    /**
     * Returns the field that has the keyboard.
     *
     * @return the field, or {@code null}
     */
    TextField focused() {
        return focused;
    }

    /**
     * Takes the keyboard from the focused field, which finishes its edit.
     */
    void clearFocus() {
        TextField previous = focused;
        focused = null;
        if (previous != null) previous.blur();
    }

    /**
     * Forgets a field that gave up the keyboard on its own.
     *
     * @param field the field
     */
    void released(TextField field) {
        if (focused == field) focused = null;
    }

    /**
     * Tells the window a theme value is final, for example the text size after its slider is let go.
     */
    void themeCommitted() {
        onThemeCommitted.run();
    }

    /**
     * Sets who shows the color popup.
     *
     * @param host the window that does
     */
    void setColorHost(ColorHost host) {
        this.colorHost = host;
    }

    /**
     * Asks for the color popup beside a swatch.
     *
     * @param title       the name of the color
     * @param getter      reads the color
     * @param setter      writes the color
     * @param changed     tells whether the player picked a color
     * @param resetAction puts the color back
     * @param anchor      the swatch in content coordinates
     */
    void openColor(String title, IntSupplier getter, IntConsumer setter, BooleanSupplier changed, Runnable resetAction,
                   Rect anchor) {
        if (colorHost != null) colorHost.open(title, getter, setter, changed, resetAction, anchor);
    }

    /**
     * Tells the window a row changed its height, so the page is laid out again.
     */
    void relayout() {
        onLayoutChanged.run();
    }

    /**
     * Saves what the window edits: every feature and setting, or the lists.
     */
    void save() {
        saver.run();
    }

    /**
     * Draws a filled rectangle with a one pixel border.
     *
     * @param graphics the graphics
     * @param area     the rectangle
     * @param fill     the fill color
     * @param border   the border color
     */
    void box(GuiGraphicsExtractor graphics, Rect area, int fill, int border) {
        graphics.fill(area.x(), area.y(), area.right(), area.bottom(), fill);
        graphics.outline(area.x(), area.y(), area.w(), area.h(), border);
    }

    /**
     * Draws a text button.
     *
     * @param graphics the graphics
     * @param area     the button
     * @param label    its text
     * @param hovered  whether the mouse is over it
     * @param enabled  whether it can be pressed
     */
    void button(GuiGraphicsExtractor graphics, Rect area, String label, boolean hovered, boolean enabled) {
        int accent = color(ThemeColor.ACCENT);
        int fill = enabled && hovered ? GuiTheme.mix(color(ThemeColor.FIELD), accent, 0.45f) : color(ThemeColor.FIELD);
        int border = enabled && hovered ? accent : color(ThemeColor.BORDER);
        box(graphics, area, fill, border);
        int textColor = enabled ? color(ThemeColor.TEXT) : color(ThemeColor.TEXT_DIM);
        int textX = area.x() + (area.w() - font.width(label)) / 2;
        int textY = area.y() + (area.h() - font.lineHeight) / 2 + 1;
        graphics.text(font, label, textX, textY, textColor, false);
    }
}
