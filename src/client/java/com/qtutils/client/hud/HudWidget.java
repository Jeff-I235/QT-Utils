package com.qtutils.client.hud;

import com.qtutils.client.gui.model.HudLayout;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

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

    private final String id;
    private final String title;

    /**
     * Creates a widget and gives it its built-in place.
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
