package com.qtutils.client.hud;

import com.qtutils.client.gui.model.ChromaMath;
import com.qtutils.client.gui.model.HudAlign;
import com.qtutils.client.gui.model.HudLayout;
import com.qtutils.client.gui.model.Rect;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import java.util.List;

/**
 * One thing a feature draws on the game screen. The widget only draws itself at the origin at 100%;
 * where it sits and how big it is comes from {@link HudLayout}, which the GUI editor changes. A
 * widget is shown in the editor whether or not its feature is on.
 */
public abstract class HudWidget {

    /**
     * A widget's size at 100%.
     *
     * @param w the width in pixels
     * @param h the height in pixels
     */
    public record Size(int w, int h) {}

    protected static final int CARD_PADDING = 6;
    protected static final int CARD_LINE_HEIGHT = 11;
    private static final int CARD_BACKGROUND = 0x88181825;

    private final String id;
    private final String title;

    /**
     * Creates a widget and gives it its built-in place. Its colors follow the theme until the
     * player picks its own in the GUI editor.
     *
     * @param id       a short unique id, saved in the config
     * @param title    the name shown in the GUI editor
     * @param defaultX the built-in left edge as a share of the screen width, 0 to 1
     * @param defaultY the built-in top edge as a share of the screen height, 0 to 1
     */
    protected HudWidget(String id, String title, double defaultX, double defaultY) {
        this.id = id;
        this.title = title;
        HudLayout.current().register(id, defaultX, defaultY);
    }

    /**
     * Returns the widget's primary color, for its title and the keys before its values. It follows
     * the theme's primary color until the player picks one in the GUI editor. In the layout and the
     * config it is still stored as the element's accent.
     *
     * @return the color as opaque ARGB
     */
    protected final int primaryColor() {
        return HudLayout.current().accent(id);
    }

    /**
     * Returns the widget's secondary color, for its values; any text without a color of its own
     * takes it. It follows the theme's secondary color until the player picks one in the GUI
     * editor. In the layout and the config it is still stored as the element's primary.
     *
     * @return the color as opaque ARGB
     */
    protected final int secondaryColor() {
        return HudLayout.current().primary(id);
    }

    /**
     * Returns the width the player gave the widget in the GUI editor, for a widget that can be
     * widened or narrowed.
     *
     * @param fallback the width to use when the player gave none
     * @return the width in pixels at 100%
     */
    protected final int customWidth(int fallback) {
        int width = HudLayout.current().width(id);
        return width > 0 ? width : fallback;
    }

    /**
     * Returns the height the player gave the widget in the GUI editor, for a widget that can be
     * made taller or shorter.
     *
     * @param fallback the height to use when the player gave none
     * @return the height in pixels at 100%
     */
    protected final int customHeight(int fallback) {
        int height = HudLayout.current().height(id);
        return height > 0 ? height : fallback;
    }

    /**
     * Tells whether the GUI editor lets the player widen and narrow part of this widget with
     * handles on its sides. Only some widgets can be resized this way. A widget that says yes
     * reads its width with {@link #customWidth} and returns the part in {@link #resizeBox()}.
     *
     * @return {@code true} if it can
     */
    public boolean resizableWidth() {
        return false;
    }

    /**
     * Tells whether the GUI editor lets the player make part of this widget taller and shorter. A
     * widget that says yes reads its height with {@link #customHeight} and returns the part in
     * {@link #resizeBox()}.
     *
     * @return {@code true} if it can
     */
    public boolean resizableHeight() {
        return false;
    }

    /**
     * Tells whether the GUI editor only moves this widget, for a place marker whose size and colors
     * are the game's own.
     *
     * @return {@code true} to leave out its scale and look
     */
    public boolean onlyMoves() {
        return false;
    }

    /**
     * Returns the part of the widget the resize handles sit on, as measured last, at 100% and
     * relative to the widget's top-left corner. Empty for a widget that cannot be resized.
     *
     * @return the rectangle
     */
    public Rect resizeBox() {
        return Rect.EMPTY;
    }

    /**
     * Returns the narrowest the resizable part can be made.
     *
     * @return the width in pixels at 100%
     */
    public int minWidth() {
        return 40;
    }

    /**
     * Returns the widest the resizable part can be made.
     *
     * @return the width in pixels at 100%
     */
    public int maxWidth() {
        return 400;
    }

    /**
     * Returns the shortest the resizable part can be made.
     *
     * @return the height in pixels at 100%
     */
    public int minHeight() {
        return 8;
    }

    /**
     * Returns the tallest the resizable part can be made.
     *
     * @return the height in pixels at 100%
     */
    public int maxHeight() {
        return 120;
    }

    /**
     * Returns the widget's secondary color as it is drawn now: the secondary color, or the current
     * color of the rainbow when chroma is on for it. For fills and other things that are not text.
     *
     * @return the color as opaque ARGB
     */
    protected final int secondaryDrawColor() {
        if (!HudLayout.current().chromaSecondary(id)) return secondaryColor();
        return ChromaMath.color(System.currentTimeMillis(), 0) | 0xFF000000;
    }

    /**
     * Makes text in the widget's primary color, or in chroma if the player turned that on. Use it
     * for the title and for keys such as {@code Kills: }.
     *
     * @param text the text
     * @param bold {@code true} for bold text
     * @return the colored text
     */
    protected final MutableComponent primaryText(String text, boolean bold) {
        return HudText.primary(id, text, bold);
    }

    /**
     * Works out the size of a card of text lines, with the standard padding.
     *
     * @param font  the font
     * @param lines the lines
     * @return the size at 100%
     */
    protected static Size measureCard(Font font, List<Component> lines) {
        int widest = 0;
        for (Component line : lines) {
            widest = Math.max(widest, font.width(line));
        }
        return new Size(widest + (CARD_PADDING * 2), (lines.size() * CARD_LINE_HEIGHT) + (CARD_PADDING * 2) - 2);
    }

    /**
     * Draws a card of text lines at the origin, with the background and alignment the player chose
     * for this widget.
     *
     * @param graphics the graphics
     * @param font     the font
     * @param lines    the lines
     * @param size     the size from {@link #measureCard}
     */
    protected final void drawCard(GuiGraphicsExtractor graphics, Font font, List<Component> lines, Size size) {
        boolean background = HudLayout.current().background(id);
        if (background) graphics.fill(0, 0, size.w(), size.h(), CARD_BACKGROUND);
        HudAlign align = HudLayout.current().align(id);
        int contentWidth = size.w() - (CARD_PADDING * 2);
        int textY = CARD_PADDING;
        boolean chroma = HudLayout.current().chromaSecondary(id);
        for (Component line : lines) {
            int textX = CARD_PADDING + align.offset(contentWidth, font.width(line));
            Component drawn = chroma ? HudText.secondaryChroma(line) : line;
            //Without a background the text gets a shadow so it stays readable
            graphics.text(font, drawn, textX, textY, secondaryColor(), !background);
            textY += CARD_LINE_HEIGHT;
        }
    }

    /**
     * Fills the card's background if the element has one switched on.
     *
     * @param graphics the graphics, with the origin at the card's top left
     * @param size     the card's size
     */
    protected final void drawCardBackground(GuiGraphicsExtractor graphics, Size size) {
        if (HudLayout.current().background(id)) graphics.fill(0, 0, size.w(), size.h(), CARD_BACKGROUND);
    }

    /**
     * Returns the id the place is saved under.
     *
     * @return the id
     */
    public String id() {
        return id;
    }

    /**
     * Returns the name shown in the GUI editor.
     *
     * @return the title
     */
    public String title() {
        return title;
    }

    /**
     * Tells whether the widget should be drawn in the game right now. The editor ignores this.
     *
     * @return {@code true} to draw it
     */
    public boolean isShown() {
        return true;
    }

    /**
     * Tells whether the settings that show this widget are on, so the GUI editor can mark one
     * that is switched off. Unlike {@link #isShown()}, it does not depend on what the game shows.
     *
     * @return {@code true} unless a setting hides it
     */
    public boolean isSwitchedOn() {
        return true;
    }

    /**
     * Works out what to draw and how big it is at 100%. Called before every {@link #draw}.
     *
     * @param font the font
     * @return the size
     */
    public abstract Size measure(Font font);

    /**
     * Draws what {@link #measure} last worked out, with its top-left corner at 0,0.
     *
     * @param graphics the graphics
     * @param font     the font
     */
    public abstract void draw(GuiGraphicsExtractor graphics, Font font);
}
