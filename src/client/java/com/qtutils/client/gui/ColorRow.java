package com.qtutils.client.gui;

import com.qtutils.client.gui.model.GuiTheme;
import com.qtutils.client.gui.model.Rect;
import com.qtutils.client.gui.model.ThemeColor;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;

import java.util.function.BooleanSupplier;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

/**
 * A color row: the name and description with a small swatch of the color on the right. Clicking
 * the swatch opens a {@link ColorPopup} to pick the color, so the row stays as short as any other.
 * The Theme page uses it for the primary and secondary colors (the whole window changes color as
 * the primary color is dragged) and a feature page for each
 * {@link com.qtutils.client.featuremanager.settings.ColorSetting}.
 */
final class ColorRow extends LabeledRow {

    private static final int SWATCH_WIDTH = 34;
    private static final int SWATCH_HEIGHT = 16;

    private final IntSupplier getter;
    private final IntConsumer setter;
    private final BooleanSupplier changed;
    private final Runnable resetAction;
    private Rect swatch = Rect.EMPTY;

    /**
     * Creates the primary color row of the Theme page.
     *
     * @param ui    the shared window state
     * @param theme the theme whose primary color it edits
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
    }

    @Override
    protected int controlReserve() {
        return SWATCH_WIDTH;
    }

    @Override
    void layout(Rect area) {
        super.layout(area);
        swatch = new Rect(area.right() - SWATCH_WIDTH, nameTop() - 3, SWATCH_WIDTH, SWATCH_HEIGHT);
    }

    @Override
    void render(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        drawLabel(graphics);
        int border = swatch.contains(mouseX, mouseY) ? ui.color(ThemeColor.ACCENT) : ui.color(ThemeColor.BORDER);
        ui.box(graphics, swatch, 0xFF000000 | getter.getAsInt(), border);
    }

    @Override
    boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() != 0 || !swatch.contains(event.x(), event.y())) return false;
        ui.clearFocus();
        ui.openColor(name(), getter, setter, changed, resetAction, swatch);
        return true;
    }
}
