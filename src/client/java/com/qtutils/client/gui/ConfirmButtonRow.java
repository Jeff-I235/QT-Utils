package com.qtutils.client.gui;

import com.qtutils.client.gui.model.Rect;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;

/**
 * A row holding one button for something that cannot be undone, such as wiping saved totals. The
 * first click only asks; a second click within a few seconds does it.
 */
final class ConfirmButtonRow extends Row {

    private static final int HEIGHT = 30;
    private static final int BUTTON_HEIGHT = 18;
    //How long the button waits for the second click
    private static final long CONFIRM_WINDOW_MS = 4_000L;
    private static final String CONFIRM_LABEL = "Click again to confirm";

    private final String label;
    private final Runnable action;
    private Rect button = Rect.EMPTY;
    //When the first click came, or -1 when the button is not waiting for a second one
    private long armedAt = -1;

    /**
     * Creates the row.
     *
     * @param ui     the shared window state
     * @param label  the button's text
     * @param action what the second click does
     */
    ConfirmButtonRow(UiContext ui, String label, Runnable action) {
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
        int width = Math.max(ui.font.width(label), ui.font.width(CONFIRM_LABEL)) + 20;
        button = new Rect(area.x(), area.y() + (area.h() - BUTTON_HEIGHT) / 2, width, BUTTON_HEIGHT);
    }

    @Override
    void render(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        ui.button(graphics, button, armed() ? CONFIRM_LABEL : label, button.contains(mouseX, mouseY), true);
    }

    @Override
    boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() != 0 || !button.contains(event.x(), event.y())) return false;
        if (armed()) {
            armedAt = -1;
            action.run();
        } else {
            armedAt = System.currentTimeMillis();
        }
        return true;
    }

    private boolean armed() {
        return armedAt >= 0 && System.currentTimeMillis() - armedAt < CONFIRM_WINDOW_MS;
    }
}
