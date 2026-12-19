package com.qtutils.client.gui;

import com.qtutils.client.gui.model.GuiTheme;
import com.qtutils.client.gui.model.Rect;
import com.qtutils.client.gui.model.ThemeColor;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/**
 * An on and off switch with a sliding knob. It holds no value of its own: it reads and writes
 * through the functions it is given.
 */
final class ToggleSwitch {

    static final int WIDTH = 38;
    static final int HEIGHT = 14;
    private static final float MILLIS_TO_SLIDE = 110f;

    private final UiContext ui;
    private final BooleanSupplier getter;
    private final Consumer<Boolean> setter;
    private Rect bounds = Rect.EMPTY;
    private float position = -1f;
    private long lastNanos;

    /**
     * Creates a switch.
     *
     * @param ui     the shared window state
     * @param getter reads the value
     * @param setter writes the value
     */
    ToggleSwitch(UiContext ui, BooleanSupplier getter, Consumer<Boolean> setter) {
        this.ui = ui;
        this.getter = getter;
        this.setter = setter;
    }

    /**
     * Places the switch.
     *
     * @param left the left edge
     * @param top  the top edge
     */
    void place(int left, int top) {
        this.bounds = new Rect(left, top, WIDTH, HEIGHT);
    }

    /**
     * Draws the switch and moves the knob toward its place.
     *
     * @param graphics the graphics
     * @param mouseX   the cursor x
     * @param mouseY   the cursor y
     */
    void render(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        boolean on = getter.getAsBoolean();
        float target = on ? 1f : 0f;
        long now = System.nanoTime();
        if (position < 0f) {
            position = target;
        } else {
            float step = (now - lastNanos) / 1_000_000f / MILLIS_TO_SLIDE;
            if (position < target) position = Math.min(target, position + step);
            else position = Math.max(target, position - step);
        }
        lastNanos = now;

        boolean hovered = bounds.contains(mouseX, mouseY);
        int accent = ui.color(ThemeColor.ACCENT);
        int track = GuiTheme.mix(ui.color(ThemeColor.TRACK), accent, position * 0.55f);
        ui.box(graphics, bounds, track, ui.color(ThemeColor.BORDER));

        String label = on ? "on" : "off";
        int labelWidth = ui.font.width(label);
        int labelX = on ? bounds.x() + 5 : bounds.right() - 5 - labelWidth;
        int labelY = bounds.y() + (bounds.h() - ui.font.lineHeight) / 2 + 1;
        graphics.text(ui.font, label, labelX, labelY, ui.color(ThemeColor.TEXT_DIM), false);

        int knobWidth = 10;
        int knobHeight = bounds.h() + 4;
        int knobX = bounds.x() - 1 + Math.round((bounds.w() - knobWidth + 2) * position);
        int knobY = bounds.y() - 2;
        int knobFill = hovered ? GuiTheme.lighten(accent, 0.15f) : accent;
        graphics.fill(knobX, knobY, knobX + knobWidth, knobY + knobHeight, GuiTheme.lighten(accent, 0.40f));
        graphics.fill(knobX + 1, knobY + 1, knobX + knobWidth - 1, knobY + knobHeight - 1, knobFill);
    }

    /**
     * Flips the switch if the press landed on it.
     *
     * @param mouseX the press x
     * @param mouseY the press y
     * @param button the mouse button
     * @return {@code true} if it was used
     */
    boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0 || !bounds.contains(mouseX, mouseY)) return false;
        setter.accept(!getter.getAsBoolean());
        return true;
    }
}
