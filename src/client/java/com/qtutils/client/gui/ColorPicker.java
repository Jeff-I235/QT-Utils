package com.qtutils.client.gui;

import com.qtutils.client.gui.model.GuiTheme;
import com.qtutils.client.gui.model.Hsv;
import com.qtutils.client.gui.model.Rect;
import com.qtutils.client.gui.model.ThemeColor;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;

import java.util.function.BooleanSupplier;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

/**
 * The part of a popup that picks a color: a square for saturation and brightness, a bar for the hue, a box to type the color
 * and a Reset button. {@link ColorPopup} and {@link LookPopup} put it on their panels.
 */
final class ColorPicker {

    private static final int SQUARE_WIDTH = 120;
    private static final int SQUARE_HEIGHT = 64;
    private static final int HUE_WIDTH = 12;
    private static final int HUE_GAP = 8;
    //How far beside the hue bar a press still counts
    private static final int HUE_REACH = 4;
    private static final int ROW_GAP = 8;
    private static final int FIELD_WIDTH = 68;
    private static final int FIELD_HEIGHT = 16;
    private static final int SWATCH = 14;
    private static final int RESET_WIDTH = 42;
    private static final int GAP = 6;
    private static final int MARKER_LIGHT = 0xFFFFFFFF;
    private static final int MARKER_DARK = 0xFF000000;

    static final int WIDTH = SQUARE_WIDTH + HUE_GAP + HUE_WIDTH;
    static final int HEIGHT = SQUARE_HEIGHT + ROW_GAP + FIELD_HEIGHT;

    private enum Drag { NONE, SQUARE, HUE }

    private final UiContext ui;
    private final TextField field;
    private IntSupplier getter = () -> 0;
    private IntConsumer setter = color -> { };
    private BooleanSupplier changed = () -> false;
    private Runnable resetAction = () -> { };
    private float hue;
    private float saturation;
    private float value;
    private int lastColor;
    private Drag drag = Drag.NONE;
    private Rect square = Rect.EMPTY;
    private Rect hueBar = Rect.EMPTY;
    private Rect swatch = Rect.EMPTY;
    private Rect reset = Rect.EMPTY;

    ColorPicker(UiContext ui) {
        this.ui = ui;
        this.field = new TextField(ui, 9, this::commitTyped);
    }

    /**
     * Sets the color to edit.
     *
     * @param getter      reads the color
     * @param setter      writes the color
     * @param changed     tells whether there is something to put back, which enables Reset
     * @param resetAction puts the color back
     */
    void edit(IntSupplier getter, IntConsumer setter, BooleanSupplier changed, Runnable resetAction) {
        this.getter = getter;
        this.setter = setter;
        this.changed = changed;
        this.resetAction = resetAction;
    }

    //Puts the picker on a panel and shows the color
    void place(int x, int y) {
        square = new Rect(x, y, SQUARE_WIDTH, SQUARE_HEIGHT);
        hueBar = new Rect(square.right() + HUE_GAP, y, HUE_WIDTH, SQUARE_HEIGHT);
        int rowTop = square.bottom() + ROW_GAP;
        swatch = new Rect(x, rowTop + 1, SWATCH, SWATCH);
        field.setBounds(new Rect(swatch.right() + GAP, rowTop, FIELD_WIDTH, FIELD_HEIGHT));
        reset = new Rect(field.bounds().right() + GAP, rowTop, RESET_WIDTH, FIELD_HEIGHT);
        drag = Drag.NONE;
        reload();
    }

    //Shows the color as it is now, after something else changed it
    void reload() {
        syncFromColor(true);
        field.setText(GuiTheme.toHex(getter.getAsInt()));
    }

    TextField field() {
        return field;
    }

    //Whether the square or the hue bar is being dragged
    boolean isDragging() {
        return drag != Drag.NONE;
    }

    void stopDragging() {
        drag = Drag.NONE;
    }

    //Takes hue, saturation and value from the color, unless it looks unchanged
    private void syncFromColor(boolean force) {
        int color = getter.getAsInt();
        if (!force && color == lastColor) return;
        Hsv hsv = Hsv.fromRgb(color);
        //A gray or black has no hue of its own, so keep the one the player was on
        if (hsv.s() > 0f && hsv.v() > 0f) hue = hsv.h();
        saturation = hsv.s();
        value = hsv.v();
        lastColor = color;
    }

    /**
     * Draws the picker.
     *
     * @param graphics the graphics
     * @param mouseX   the cursor x in window pixels
     * @param mouseY   the cursor y in window pixels
     */
    void render(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        if (drag == Drag.NONE) syncFromColor(false);
        int border = ui.color(ThemeColor.BORDER);
        for (int column = 0; column < square.w(); column++) {
            float s = column / (float) (square.w() - 1);
            int top = new Hsv(hue, s, 1f).toRgb();
            graphics.fillGradient(square.x() + column, square.y(), square.x() + column + 1, square.bottom(), top, MARKER_DARK);
        }
        for (int row = 0; row < hueBar.h(); row++) {
            int rowColor = new Hsv(row / (float) (hueBar.h() - 1), 1f, 1f).toRgb();
            graphics.fill(hueBar.x(), hueBar.y() + row, hueBar.right(), hueBar.y() + row + 1, rowColor);
        }
        graphics.outline(square.x() - 1, square.y() - 1, square.w() + 2, square.h() + 2, border);
        graphics.outline(hueBar.x() - 1, hueBar.y() - 1, hueBar.w() + 2, hueBar.h() + 2, border);

        int markerX = square.x() + Math.round(saturation * (square.w() - 1));
        int markerY = square.y() + Math.round((1f - value) * (square.h() - 1));
        graphics.outline(markerX - 3, markerY - 3, 7, 7, MARKER_DARK);
        graphics.outline(markerX - 2, markerY - 2, 5, 5, MARKER_LIGHT);
        int hueY = hueBar.y() + Math.round(hue * (hueBar.h() - 1));
        graphics.fill(hueBar.x() - 3, hueY - 2, hueBar.right() + 3, hueY + 3, MARKER_DARK);
        graphics.fill(hueBar.x() - 2, hueY - 1, hueBar.right() + 2, hueY + 2, MARKER_LIGHT);

        ui.box(graphics, swatch, getter.getAsInt(), border);
        if (!field.isFocused()) field.setText(GuiTheme.toHex(getter.getAsInt()));
        field.render(graphics, mouseX, mouseY);
        ui.button(graphics, reset, "Reset", reset.contains(mouseX, mouseY), changed.getAsBoolean());
    }

    /**
     * Handles a left press that was not on the box.
     *
     * @param x the press's x in window pixels
     * @param y the press's y in window pixels
     * @return {@code true} if it was on the picker
     */
    boolean press(double x, double y) {
        if (reset.contains(x, y)) {
            if (changed.getAsBoolean()) {
                resetAction.run();
                reload();
                ui.save();
            }
        } else if (square.contains(x, y)) {
            drag = Drag.SQUARE;
            pick(x, y);
        } else if (new Rect(hueBar.x() - HUE_REACH, hueBar.y(), hueBar.w() + HUE_REACH * 2, hueBar.h()).contains(x, y)) {
            drag = Drag.HUE;
            pick(x, y);
        } else {
            return false;
        }
        return true;
    }

    //Handles the mouse moving with a button held
    void mouseDragged(MouseButtonEvent event) {
        if (isDragging()) pick(event.x(), event.y());
    }

    //Handles the mouse button coming up, saving what was picked
    void mouseReleased() {
        if (drag == Drag.NONE) return;
        drag = Drag.NONE;
        ui.save();
    }

    //Moves the color to where the mouse is, and sets it
    private void pick(double mouseX, double mouseY) {
        if (drag == Drag.SQUARE) {
            saturation = clamp((float) ((mouseX - square.x()) / (square.w() - 1)));
            value = 1f - clamp((float) ((mouseY - square.y()) / (square.h() - 1)));
        } else if (drag == Drag.HUE) {
            hue = clamp((float) ((mouseY - hueBar.y()) / (hueBar.h() - 1)));
        }
        setter.accept(new Hsv(hue, saturation, value).toRgb());
        lastColor = getter.getAsInt();
    }

    private static float clamp(float number) {
        return Math.max(0f, Math.min(1f, number));
    }

    //Takes the color the player typed; text that is not a color puts the old one back
    private void commitTyped(String text) {
        Integer typed = GuiTheme.parseHex(text);
        if (typed != null) {
            setter.accept(typed);
            syncFromColor(true);
            ui.save();
        }
        field.setText(GuiTheme.toHex(getter.getAsInt()));
    }
}
