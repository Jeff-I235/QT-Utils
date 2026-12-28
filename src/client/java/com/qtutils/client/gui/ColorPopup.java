package com.qtutils.client.gui;

import com.qtutils.client.gui.model.EditorGeometry;
import com.qtutils.client.gui.model.Rect;
import com.qtutils.client.gui.model.ThemeColor;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;

import java.util.function.BooleanSupplier;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

/**
 * The color picker that opens beside a color row's swatch: a square for saturation and
 * brightness, a bar for the hue, a box to type the color and a Reset button. It edits whatever
 * color it was opened for through the getter and setter it was given.
 */
final class ColorPopup {

    private static final int PADDING = 8;
    private static final int WIDTH = ColorPicker.WIDTH + PADDING * 2;
    private static final int TITLE_GAP = 4;

    private final UiContext ui;
    private final ColorPicker picker;
    private boolean open;
    private String title = "";
    private Rect panel = Rect.EMPTY;

    /**
     * Creates the closed popup.
     *
     * @param ui the shared window state
     */
    ColorPopup(UiContext ui) {
        this.ui = ui;
        this.picker = new ColorPicker(ui);
    }

    /**
     * Opens the popup for a color, beside the swatch that was clicked.
     *
     * @param title       the name of the color
     * @param getter      reads the color
     * @param setter      writes the color
     * @param changed     tells whether the player picked a color, which enables Reset
     * @param resetAction puts the color back
     * @param anchor      the swatch in window pixels
     * @param screenW     the window's width
     * @param screenH     the window's height
     */
    void open(String title, IntSupplier getter, IntConsumer setter, BooleanSupplier changed, Runnable resetAction,
              Rect anchor, int screenW, int screenH) {
        close();
        this.title = title;
        int height = PADDING + ui.font.lineHeight + TITLE_GAP + ColorPicker.HEIGHT + PADDING;
        panel = EditorGeometry.panel(anchor, WIDTH, height, screenW, screenH);
        picker.edit(getter, setter, changed, resetAction);
        picker.place(panel.x() + PADDING, panel.y() + PADDING + ui.font.lineHeight + TITLE_GAP);
        open = true;
    }

    /**
     * Closes the popup, finishing any typing in its box.
     */
    void close() {
        if (!open) return;
        ui.clearFocus();
        open = false;
        picker.stopDragging();
    }

    /**
     * Tells whether the popup is showing.
     *
     * @return {@code true} if open
     */
    boolean isOpen() {
        return open;
    }

    /**
     * Returns where the popup is.
     *
     * @return the panel in window pixels, or an empty rectangle while closed
     */
    Rect panel() {
        return open ? panel : Rect.EMPTY;
    }

    /**
     * Tells whether the square or the hue bar is being dragged.
     *
     * @return {@code true} while dragging
     */
    boolean isDragging() {
        return open && picker.isDragging();
    }

    /**
     * Draws the popup.
     *
     * @param graphics the graphics
     * @param mouseX   the cursor x in window pixels
     * @param mouseY   the cursor y in window pixels
     */
    void render(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        if (!open) return;
        int border = ui.color(ThemeColor.BORDER);
        ui.box(graphics, panel, ui.color(ThemeColor.FIELD), border);
        graphics.text(ui.font, title, panel.x() + PADDING, panel.y() + PADDING, ui.color(ThemeColor.TEXT_DIM), false);

        picker.render(graphics, mouseX, mouseY);
    }

    /**
     * Handles a press inside the popup.
     *
     * @param event       the press in window pixels
     * @param doubleClick whether it is a double click
     * @return {@code true} if the popup used it
     */
    boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (!open || !panel.contains(event.x(), event.y())) return false;
        if (picker.field().mouseClicked(event, doubleClick)) return true;
        ui.clearFocus();
        if (event.button() != 0) return true;
        picker.press(event.x(), event.y());
        return true;
    }

    /**
     * Handles the mouse moving with a button held.
     *
     * @param event the position in window pixels
     */
    void mouseDragged(MouseButtonEvent event) {
        if (open) picker.mouseDragged(event);
    }

    /**
     * Handles the mouse button coming up, saving what was picked.
     */
    void mouseReleased() {
        picker.mouseReleased();
    }
}
