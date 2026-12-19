package com.qtutils.client.gui;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/**
 * A row with an on and off switch: a feature's own switch, or a yes or no setting.
 */
final class ToggleRow extends LabeledRow {

    private final ToggleSwitch toggle;

    /**
     * Creates the row.
     *
     * @param ui          the shared window state
     * @param name        the row's name
     * @param description what the switch does
     * @param getter      reads the value
     * @param setter      writes the value
     */
    ToggleRow(UiContext ui, String name, String description, BooleanSupplier getter, Consumer<Boolean> setter) {
        super(ui, name, description);
        this.toggle = new ToggleSwitch(ui, getter, setter);
    }

    @Override
    protected int controlReserve() {
        return ToggleSwitch.WIDTH;
    }

    @Override
    void render(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        drawLabel(graphics);
        toggle.place(bounds.right() - ToggleSwitch.WIDTH, nameTop() - 3);
        toggle.render(graphics, mouseX, mouseY);
    }

    @Override
    boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        toggle.place(bounds.right() - ToggleSwitch.WIDTH, nameTop() - 3);
        return toggle.mouseClicked(event.x(), event.y(), event.button());
    }
}
