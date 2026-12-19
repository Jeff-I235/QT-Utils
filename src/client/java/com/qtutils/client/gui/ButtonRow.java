package com.qtutils.client.gui;

import com.qtutils.client.gui.model.Rect;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;

/**
 * A row holding one button.
 */
final class ButtonRow extends Row {

    private static final int HEIGHT = 30;
    private static final int BUTTON_HEIGHT = 18;

    private final String label;
    private final Runnable action;
    private Rect button = Rect.EMPTY;

    /**
     * Creates the row.
     *
     * @param ui     the shared window state
     * @param label  the button's text
     * @param action what pressing it does
     */
    ButtonRow(UiContext ui, String label, Runnable action) {
        super(ui);
        this.label = label;
        this.action = action;
    }

    @Override
    String name() {
        return label;
    }

    @Override
    int measure(int width) {
        return HEIGHT;
    }

    @Override
    void layout(Rect area) {
        super.layout(area);
        int width = ui.font.width(label) + 20;
        button = new Rect(area.x(), area.y() + (area.h() - BUTTON_HEIGHT) / 2, width, BUTTON_HEIGHT);
    }

    @Override
    void render(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        ui.button(graphics, button, label, button.contains(mouseX, mouseY), true);
    }

    @Override
    boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() != 0 || !button.contains(event.x(), event.y())) return false;
        action.run();
        return true;
    }
}
