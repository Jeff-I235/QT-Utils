package com.qtutils.client.gui;

import com.qtutils.client.gui.model.EditorGeometry;
import com.qtutils.client.gui.model.GuiTheme;
import com.qtutils.client.gui.model.Hsv;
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

    private static final int WIDTH = 156;
    private static final int PADDING = 8;
    private static final int TITLE_GAP = 4;
    private static final int SQUARE_WIDTH = 120;
    private static final int SQUARE_HEIGHT = 64;
    private static final int HUE_WIDTH = 12;
    private static final int ROW_GAP = 8;
    private static final int FIELD_WIDTH = 68;
    private static final int FIELD_HEIGHT = 16;
    private static final int SWATCH = 14;
    private static final int RESET_WIDTH = 42;
    private static final int GAP = 6;
    private static final int OPTION_HEIGHT = 16;
    private static final int OPTION_GAP = 4;
    private static final int OPTION_BUTTON_WIDTH = 64;
    private static final int MARKER_LIGHT = 0xFFFFFFFF;
    private static final int MARKER_DARK = 0xFF000000;

    private enum Drag { NONE, SQUARE, HUE }

    private final UiContext ui;
    private final TextField field;
    private boolean open;
    private String title = "";
    private String id = "";
    private int color;
    private float hue;
    private float saturation;
    private float value;
    private Drag drag = Drag.NONE;
    //Which of the element's two colors the picker is changing
    private boolean primary;
    private Rect panel = Rect.EMPTY;
    private Rect accentTab = Rect.EMPTY;
    private Rect primaryTab = Rect.EMPTY;
    private Rect square = Rect.EMPTY;
    private Rect hueBar = Rect.EMPTY;
    private Rect swatch = Rect.EMPTY;
    private Rect reset = Rect.EMPTY;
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
        this.field = new TextField(ui, 9, this::commitTyped);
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
        this.color = opaque(HudLayout.current().accent(id));
        int options = OPTION_HEIGHT * 3 + OPTION_GAP * 2;
        int height = PADDING + ui.font.lineHeight + TITLE_GAP + OPTION_HEIGHT + TITLE_GAP + SQUARE_HEIGHT + ROW_GAP + FIELD_HEIGHT + ROW_GAP
                + options + PADDING;
        panel = EditorGeometry.panel(anchor, WIDTH, height, screenW, screenH);
        int tabTop = panel.y() + PADDING + ui.font.lineHeight + TITLE_GAP;
        int tabWidth = (WIDTH - PADDING * 2 - GAP) / 2;
        accentTab = new Rect(panel.x() + PADDING, tabTop, tabWidth, OPTION_HEIGHT);
        primaryTab = new Rect(accentTab.right() + GAP, tabTop, tabWidth, OPTION_HEIGHT);
        int squareTop = tabTop + OPTION_HEIGHT + TITLE_GAP;
        square = new Rect(panel.x() + PADDING, squareTop, SQUARE_WIDTH, SQUARE_HEIGHT);
        hueBar = new Rect(square.right() + 8, squareTop, HUE_WIDTH, SQUARE_HEIGHT);
        int rowTop = square.bottom() + ROW_GAP;
        swatch = new Rect(panel.x() + PADDING, rowTop + 1, SWATCH, SWATCH);
        field.setBounds(new Rect(swatch.right() + GAP, rowTop, FIELD_WIDTH, FIELD_HEIGHT));
        reset = new Rect(field.bounds().right() + GAP, rowTop, RESET_WIDTH, FIELD_HEIGHT);
        int optionTop = rowTop + FIELD_HEIGHT + ROW_GAP;
        int buttonX = panel.right() - PADDING - OPTION_BUTTON_WIDTH;
        alignButton = new Rect(buttonX, optionTop, OPTION_BUTTON_WIDTH, OPTION_HEIGHT);
        backgroundButton = new Rect(buttonX, optionTop + OPTION_HEIGHT + OPTION_GAP, OPTION_BUTTON_WIDTH, OPTION_HEIGHT);
        chromaButton = new Rect(buttonX, optionTop + (OPTION_HEIGHT + OPTION_GAP) * 2, OPTION_BUTTON_WIDTH, OPTION_HEIGHT);
        syncFromColor();
        field.setText(GuiTheme.toHex(color));
        drag = Drag.NONE;
        open = true;
    }

    /**
     * Closes the panel. A color still being typed is taken first.
     */
    void close() {
        if (!open) return;
        ui.clearFocus();
        open = false;
        drag = Drag.NONE;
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
        return open && drag != Drag.NONE;
    }

    private static int opaque(int argb) {
        return 0xFF000000 | (argb & 0xFFFFFF);
    }

    private void syncFromColor() {
        Hsv hsv = Hsv.fromRgb(color);
        //A gray or black has no hue of its own, so keep the one the player was on
        if (hsv.s() > 0f && hsv.v() > 0f) hue = hsv.h();
        saturation = hsv.s();
        value = hsv.v();
    }

    private void setColor(int rgb) {
        color = opaque(rgb);
        if (primary) HudLayout.current().setPrimary(id, color);
        else HudLayout.current().setAccent(id, color);
    }

    private int selectedColor() {
        return opaque(primary ? HudLayout.current().primary(id) : HudLayout.current().accent(id));
    }

    private void select(boolean primaryColor) {
        primary = primaryColor;
        color = selectedColor();
        syncFromColor();
        field.setText(GuiTheme.toHex(color));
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

        ui.box(graphics, swatch, color, border);
        if (!field.isFocused()) field.setText(GuiTheme.toHex(color));
        field.render(graphics, mouseX, mouseY);
        ui.button(graphics, reset, "Reset", reset.contains(mouseX, mouseY), !layout.isLookDefault(id));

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
        if (field.mouseClicked(event, doubleClick)) return true;
        ui.clearFocus();
        if (event.button() != 0) return true;
        double x = event.x();
        double y = event.y();
        HudLayout layout = HudLayout.current();
        if (reset.contains(x, y)) {
            if (!layout.isLookDefault(id)) {
                layout.resetLook(id);
                color = selectedColor();
                syncFromColor();
                field.setText(GuiTheme.toHex(color));
            }
        } else if (accentTab.contains(x, y)) {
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
        } else if (square.contains(x, y)) {
            drag = Drag.SQUARE;
            pick(x, y);
        } else if (new Rect(hueBar.x() - 4, hueBar.y(), hueBar.w() + 8, hueBar.h()).contains(x, y)) {
            drag = Drag.HUE;
            pick(x, y);
        }
        return true;
    }

    /**
     * Moves the color while the square or bar is being dragged.
     *
     * @param event the mouse event
     */
    void mouseDragged(MouseButtonEvent event) {
        if (isDragging()) pick(event.x(), event.y());
    }

    /**
     * Ends a drag.
     */
    void mouseReleased() {
        drag = Drag.NONE;
    }

    private void pick(double mouseX, double mouseY) {
        if (drag == Drag.SQUARE) {
            saturation = clamp((float) ((mouseX - square.x()) / (square.w() - 1)));
            value = 1f - clamp((float) ((mouseY - square.y()) / (square.h() - 1)));
        } else if (drag == Drag.HUE) {
            hue = clamp((float) ((mouseY - hueBar.y()) / (hueBar.h() - 1)));
        }
        setColor(new Hsv(hue, saturation, value).toRgb());
    }

    private static float clamp(float number) {
        return Math.max(0f, Math.min(1f, number));
    }

    /**
     * Passes a key to the hex box while it has the keyboard.
     *
     * @param event the key
     * @return {@code true} if it was used
     */
    boolean keyPressed(KeyEvent event) {
        return open && field.keyPressed(event);
    }

    /**
     * Passes a typed character to the hex box while it has the keyboard.
     *
     * @param event the character
     * @return {@code true} if it was used
     */
    boolean charTyped(CharacterEvent event) {
        return open && field.charTyped(event);
    }

    private void commitTyped(String text) {
        Integer typed = GuiTheme.parseHex(text);
        if (typed != null) {
            setColor(typed);
            syncFromColor();
        }
        field.setText(GuiTheme.toHex(color));
    }
}
