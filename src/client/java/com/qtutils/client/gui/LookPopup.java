package com.qtutils.client.gui;

import com.qtutils.client.gui.model.EditorGeometry;
import com.qtutils.client.gui.model.HudLayout;
import com.qtutils.client.gui.model.Rect;
import com.qtutils.client.gui.model.ThemeColor;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;

/**
 * The small panel the GUI editor opens beside an element to change how it looks: a square to pick
 * saturation and brightness, a bar to pick the hue, a box to type the color in, and buttons for the
 * text alignment, the background and chroma, which is set for whichever of the two colors is selected.
 * Every change is applied to the element at once.
 */
final class LookPopup {

    private static final int PADDING = 8;
    private static final int WIDTH = ColorPicker.WIDTH + PADDING * 2;
    private static final int TITLE_GAP = 4;
    private static final int GAP = 6;
    private static final int OPTION_HEIGHT = 16;
    private static final int OPTIONS_GAP = 8;
    private static final int OPTION_GAP = 4;
    private static final int OPTION_BUTTON_WIDTH = 64;

    private final UiContext ui;
    private final ColorPicker picker;
    private boolean open;
    private String title = "";
    private String id = "";
    //Which of the element's two colors the picker is changing
    private boolean primary;
    private Rect panel = Rect.EMPTY;
    private Rect accentTab = Rect.EMPTY;
    private Rect primaryTab = Rect.EMPTY;
    private Rect alignButton = Rect.EMPTY;
    private Rect backgroundButton = Rect.EMPTY;
    private Rect chromaButton = Rect.EMPTY;

    /**
     * Creates the panel, closed.
     *
     * @param ui the shared window state
     */
    LookPopup(UiContext ui) {
        this.ui = ui;
        this.picker = new ColorPicker(ui);
        picker.edit(this::selectedColor, this::setColor, () -> !HudLayout.current().isLookDefault(id), () -> HudLayout.current().resetLook(id));
    }

    /**
     * Opens the panel beside a color square.
     *
     * @param title   the name shown at the top
     * @param id      the element's id in the layout
     * @param anchor  the color square it belongs to
     * @param screenW the screen width
     * @param screenH the screen height
     */
    void open(String title, String id, Rect anchor, int screenW, int screenH) {
        close();
        this.title = title;
        this.id = id;
        this.primary = false;
        int options = OPTION_HEIGHT * 3 + OPTION_GAP * 2;
        int height = PADDING + ui.font.lineHeight + TITLE_GAP + OPTION_HEIGHT + TITLE_GAP + ColorPicker.HEIGHT + OPTIONS_GAP
                + options + PADDING;
        panel = EditorGeometry.panel(anchor, WIDTH, height, screenW, screenH);
        int tabTop = panel.y() + PADDING + ui.font.lineHeight + TITLE_GAP;
        int tabWidth = (WIDTH - PADDING * 2 - GAP) / 2;
        accentTab = new Rect(panel.x() + PADDING, tabTop, tabWidth, OPTION_HEIGHT);
        primaryTab = new Rect(accentTab.right() + GAP, tabTop, tabWidth, OPTION_HEIGHT);
        int pickerTop = tabTop + OPTION_HEIGHT + TITLE_GAP;
        picker.place(panel.x() + PADDING, pickerTop);
        int optionTop = pickerTop + ColorPicker.HEIGHT + OPTIONS_GAP;
        int buttonX = panel.right() - PADDING - OPTION_BUTTON_WIDTH;
        alignButton = new Rect(buttonX, optionTop, OPTION_BUTTON_WIDTH, OPTION_HEIGHT);
        backgroundButton = new Rect(buttonX, optionTop + OPTION_HEIGHT + OPTION_GAP, OPTION_BUTTON_WIDTH, OPTION_HEIGHT);
        chromaButton = new Rect(buttonX, optionTop + (OPTION_HEIGHT + OPTION_GAP) * 2, OPTION_BUTTON_WIDTH, OPTION_HEIGHT);
        open = true;
    }

    /**
     * Closes the panel. A color still being typed is taken first.
     */
    void close() {
        if (!open) return;
        ui.clearFocus();
        open = false;
        picker.stopDragging();
    }

    /**
     * Tells whether the panel is showing.
     *
     * @return {@code true} if open
     */
    boolean isOpen() {
        return open;
    }

    /**
     * Returns the panel's rectangle.
     *
     * @return the rectangle, empty while closed
     */
    Rect panel() {
        return open ? panel : Rect.EMPTY;
    }

    /**
     * Tells whether a square or bar is being dragged.
     *
     * @return {@code true} while dragging
     */
    boolean isDragging() {
        return open && picker.isDragging();
    }

    private static int opaque(int argb) {
        return 0xFF000000 | (argb & 0xFFFFFF);
    }

    private void setColor(int rgb) {
        int color = opaque(rgb);
        if (primary) HudLayout.current().setPrimary(id, color);
        else HudLayout.current().setAccent(id, color);
    }

    private int selectedColor() {
        return opaque(primary ? HudLayout.current().primary(id) : HudLayout.current().accent(id));
    }

    private void select(boolean primaryColor) {
        primary = primaryColor;
        picker.reload();
    }

    private void drawTab(GuiGraphicsExtractor graphics, Rect tab, String label, boolean selected, int mouseX, int mouseY) {
        if (selected) {
            ui.box(graphics, tab, ui.color(ThemeColor.ACCENT), ui.color(ThemeColor.BORDER));
            int textY = tab.y() + (tab.h() - ui.font.lineHeight) / 2 + 1;
            graphics.centeredText(ui.font, label, tab.x() + tab.w() / 2, textY, ui.color(ThemeColor.TEXT));
        } else {
            ui.button(graphics, tab, label, tab.contains(mouseX, mouseY), true);
        }
    }

    /**
     * Draws the panel.
     *
     * @param graphics the graphics
     * @param mouseX   the cursor x
     * @param mouseY   the cursor y
     */
    void render(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        if (!open) return;
        HudLayout layout = HudLayout.current();
        int border = ui.color(ThemeColor.BORDER);
        ui.box(graphics, panel, ui.color(ThemeColor.FIELD), border);
        graphics.text(ui.font, title, panel.x() + PADDING, panel.y() + PADDING, ui.color(ThemeColor.TEXT_DIM), false);

        drawTab(graphics, accentTab, "Primary", !primary, mouseX, mouseY);
        drawTab(graphics, primaryTab, "Secondary", primary, mouseX, mouseY);

        picker.render(graphics, mouseX, mouseY);

        drawOption(graphics, "Align", alignButton, layout.align(id).label(), mouseX, mouseY);
        drawOption(graphics, "Background", backgroundButton, layout.background(id) ? "On" : "Off", mouseX, mouseY);
        //The button follows the color the picker is changing
        boolean chromaOn = primary ? layout.chromaSecondary(id) : layout.chroma(id);
        drawOption(graphics, "Chroma", chromaButton, chromaOn ? "On" : "Off", mouseX, mouseY);
    }

    private void drawOption(GuiGraphicsExtractor graphics, String label, Rect button, String text, int mouseX, int mouseY) {
        int textY = button.y() + (button.h() - ui.font.lineHeight) / 2 + 1;
        graphics.text(ui.font, label, panel.x() + PADDING, textY, ui.color(ThemeColor.TEXT), false);
        ui.button(graphics, button, text, button.contains(mouseX, mouseY), true);
    }

    /**
     * Handles a mouse press inside the panel.
     *
     * @param event       the press
     * @param doubleClick whether it is a double click
     * @return {@code true} if the press was inside the panel
     */
    boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (!open || !panel.contains(event.x(), event.y())) return false;
        if (picker.field().mouseClicked(event, doubleClick)) return true;
        ui.clearFocus();
        if (event.button() != 0) return true;
        double x = event.x();
        double y = event.y();
        HudLayout layout = HudLayout.current();
        if (picker.press(x, y)) return true;
        if (accentTab.contains(x, y)) {
            if (primary) select(false);
        } else if (primaryTab.contains(x, y)) {
            if (!primary) select(true);
        } else if (alignButton.contains(x, y)) {
            layout.setAlign(id, layout.align(id).next());
        } else if (backgroundButton.contains(x, y)) {
            layout.setBackground(id, !layout.background(id));
        } else if (chromaButton.contains(x, y)) {
            if (primary) layout.setChromaSecondary(id, !layout.chromaSecondary(id));
            else layout.setChroma(id, !layout.chroma(id));
        }
        return true;
    }

    /**
     * Moves the color while the square or bar is being dragged.
     *
     * @param event the mouse event
     */
    void mouseDragged(MouseButtonEvent event) {
        if (open) picker.mouseDragged(event);
    }

    /**
     * Ends a drag.
     */
    void mouseReleased() {
        picker.mouseReleased();
    }

    /**
     * Passes a key to the hex box while it has the keyboard.
     *
     * @param event the key
     * @return {@code true} if it was used
     */
    boolean keyPressed(KeyEvent event) {
        return open && picker.field().keyPressed(event);
    }

    /**
     * Passes a typed character to the hex box while it has the keyboard.
     *
     * @param event the character
     * @return {@code true} if it was used
     */
    boolean charTyped(CharacterEvent event) {
        return open && picker.field().charTyped(event);
    }
}
