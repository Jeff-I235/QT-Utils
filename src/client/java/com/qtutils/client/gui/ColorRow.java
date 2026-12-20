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
 * A color row: a square to pick saturation and brightness, a bar to pick the hue, a box to type
 * the color in, and a Reset button. The Theme page uses it for the accent and secondary colors
 * (the whole window changes color as the accent is dragged) and a feature page for each
 * {@link com.qtutils.client.featuremanager.settings.ColorSetting}.
 */
final class ColorRow extends LabeledRow {

    private static final int SQUARE_WIDTH = 120;
    private static final int SQUARE_HEIGHT = 64;
    private static final int HUE_WIDTH = 12;
    private static final int FIELD_WIDTH = 74;
    private static final int FIELD_HEIGHT = 16;
    private static final int SWATCH = 14;
    private static final int RESET_WIDTH = 42;
    private static final int MARKER_LIGHT = 0xFFFFFFFF;
    private static final int MARKER_DARK = 0xFF000000;

    private enum Drag { NONE, SQUARE, HUE }

    private final IntSupplier getter;
    private final IntConsumer setter;
    private final BooleanSupplier changed;
    private final Runnable resetAction;
    private final TextField field;
    private float hue;
    private float saturation;
    private float value;
    private int lastColor;
    private Drag drag = Drag.NONE;
    private int labelHeight;
    private Rect square = Rect.EMPTY;
    private Rect hueBar = Rect.EMPTY;
    private Rect swatch = Rect.EMPTY;
    private Rect reset = Rect.EMPTY;

    /**
     * Creates the accent color row of the Theme page.
     *
     * @param ui    the shared window state
     * @param theme the theme whose accent it edits
     */
    ColorRow(UiContext ui, GuiTheme theme) {
        this(ui, "Primary Color",
                "The window's bar, switches and sliders, and the titles and keys of HUD elements.",
                theme::accent, theme::setAccent, GuiTheme.DEFAULT_ACCENT);
    }

    /**
     * Creates a row that edits any color.
     *
     * @param ui           the shared window state
     * @param name         the row's name
     * @param description  what the color is for
     * @param getter       reads the color
     * @param setter       writes the color
     * @param defaultColor the color the Reset button puts back
     */
    ColorRow(UiContext ui, String name, String description, IntSupplier getter, IntConsumer setter, int defaultColor) {
        this(ui, name, description, getter, setter, () -> getter.getAsInt() != defaultColor,
                () -> setter.accept(defaultColor));
    }

    /**
     * Creates a row for a color that follows another color until the player picks one.
     *
     * @param ui          the shared window state
     * @param name        the row's name
     * @param description what the color is for
     * @param getter      reads the color
     * @param setter      writes the color
     * @param changed     tells whether the player picked a color, which enables the Reset button
     * @param resetAction makes it follow again
     */
    ColorRow(UiContext ui, String name, String description, IntSupplier getter, IntConsumer setter,
             BooleanSupplier changed, Runnable resetAction) {
        super(ui, name, description);
        this.getter = getter;
        this.setter = setter;
        this.changed = changed;
        this.resetAction = resetAction;
        this.field = new TextField(ui, 9, this::commitTyped);
        syncFromTheme(true);
        this.field.setText(GuiTheme.toHex(getter.getAsInt()));
    }

    @Override
    protected int controlReserve() {
        return 0;
    }

    @Override
    int measure(int width) {
        labelHeight = super.measure(width);
        return labelHeight - 3 + SQUARE_HEIGHT + 10;
    }

    @Override
    void layout(Rect area) {
        super.layout(area);
        int top = area.y() + labelHeight - 3;
        square = new Rect(area.x(), top, SQUARE_WIDTH, SQUARE_HEIGHT);
        hueBar = new Rect(square.right() + 8, top, HUE_WIDTH, SQUARE_HEIGHT);
        int sideX = hueBar.right() + 18;
        swatch = new Rect(sideX, top + 1, SWATCH, SWATCH);
        field.setBounds(new Rect(swatch.right() + 6, top, FIELD_WIDTH, FIELD_HEIGHT));
        reset = new Rect(sideX, top + FIELD_HEIGHT + 8, RESET_WIDTH, FIELD_HEIGHT);
    }

    /**
     * Takes the hue, saturation and value from the color when something other than this row's
     * own dragging changed it, such as the typed hex, the Reset button or a theme change it follows.
     *
     * @param force take them even if the color looks unchanged
     */
    private void syncFromTheme(boolean force) {
        if (!force && getter.getAsInt() == lastColor) return;
        Hsv hsv = Hsv.fromRgb(getter.getAsInt());
        //A gray or black has no hue of its own, so keep the one the player was on
        if (hsv.s() > 0f && hsv.v() > 0f) hue = hsv.h();
        saturation = hsv.s();
        value = hsv.v();
        lastColor = getter.getAsInt();
    }

    @Override
    void render(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        drawLabel(graphics);
        if (drag == Drag.NONE) syncFromTheme(false);

        for (int column = 0; column < square.w(); column++) {
            float s = column / (float) (square.w() - 1);
            int top = new Hsv(hue, s, 1f).toRgb();
            graphics.fillGradient(square.x() + column, square.y(), square.x() + column + 1, square.bottom(), top, MARKER_DARK);
        }
        for (int row = 0; row < hueBar.h(); row++) {
            int color = new Hsv(row / (float) (hueBar.h() - 1), 1f, 1f).toRgb();
            graphics.fill(hueBar.x(), hueBar.y() + row, hueBar.right(), hueBar.y() + row + 1, color);
        }
        int border = ui.color(ThemeColor.BORDER);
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

    @Override
    boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (field.mouseClicked(event, doubleClick)) return true;
        if (event.button() != 0) return false;
        double x = event.x();
        double y = event.y();
        if (reset.contains(x, y)) {
            if (changed.getAsBoolean()) {
                resetAction.run();
                syncFromTheme(true);
                field.setText(GuiTheme.toHex(getter.getAsInt()));
                ui.save();
            }
            return true;
        }
        if (square.contains(x, y)) {
            ui.clearFocus();
            drag = Drag.SQUARE;
            pick(x, y);
            return true;
        }
        if (new Rect(hueBar.x() - 4, hueBar.y(), hueBar.w() + 8, hueBar.h()).contains(x, y)) {
            ui.clearFocus();
            drag = Drag.HUE;
            pick(x, y);
            return true;
        }
        return false;
    }

    @Override
    void mouseDragged(MouseButtonEvent event) {
        if (drag != Drag.NONE) pick(event.x(), event.y());
    }

    @Override
    void mouseReleased(MouseButtonEvent event) {
        if (drag == Drag.NONE) return;
        drag = Drag.NONE;
        ui.save();
    }

    /**
     * Moves the color to where the mouse is, and sets it.
     *
     * @param mouseX the mouse x in content coordinates
     * @param mouseY the mouse y in content coordinates
     */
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

    /**
     * Takes the color the player typed. Text that is not a color puts the old one back.
     *
     * @param text the typed text
     */
    private void commitTyped(String text) {
        Integer typed = GuiTheme.parseHex(text);
        if (typed != null) {
            setter.accept(typed);
            syncFromTheme(true);
            ui.save();
        }
        field.setText(GuiTheme.toHex(getter.getAsInt()));
    }
}
