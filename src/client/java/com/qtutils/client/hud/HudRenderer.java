package com.qtutils.client.hud;

import com.qtutils.client.gui.model.HudLayout;
import com.qtutils.client.gui.model.Rect;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.util.List;

/**
 * Draws {@link HudWidget}s where {@link HudLayout} says they are, in the game and in the editor.
 */
public final class HudRenderer {

    private static boolean editing;

    private HudRenderer() {}

    /**
     * Tells the renderer that the GUI editor is open and draws the widgets itself, so the game
     * draws none.
     *
     * @param value {@code true} while the editor is open
     */
    public static void setEditing(boolean value) {
        editing = value;
    }

    /**
     * Tells whether the GUI editor is open.
     *
     * @return {@code true} while it is
     */
    public static boolean isEditing() {
        return editing;
    }

    /**
     * Draws the widgets that should be visible in the game right now.
     *
     * @param graphics the graphics
     * @param widgets  one feature's widgets
     */
    public static void drawInGame(GuiGraphicsExtractor graphics, List<HudWidget> widgets) {
        if (editing || widgets.isEmpty()) return;
        Minecraft client = Minecraft.getInstance();
        if (client.player == null) return;
        Font font = client.font;
        for (HudWidget widget : widgets) {
            if (!widget.isShown()) continue;
            Rect bounds = measure(widget, font, graphics.guiWidth(), graphics.guiHeight());
            draw(graphics, font, widget, bounds);
        }
    }

    /**
     * Works out a widget's content and where it is on the screen.
     *
     * @param widget  the widget
     * @param font    the font
     * @param screenW the screen width
     * @param screenH the screen height
     * @return its rectangle on the screen, in scaled size
     */
    public static Rect measure(HudWidget widget, Font font, int screenW, int screenH) {
        HudWidget.Size size = widget.measure(font);
        return HudLayout.bounds(HudLayout.current().get(widget.id()), screenW, screenH, size.w(), size.h());
    }

    /**
     * Draws a widget that was just measured.
     *
     * @param graphics the graphics
     * @param font     the font
     * @param widget   the widget
     * @param bounds   the rectangle from {@link #measure}
     */
    public static void draw(GuiGraphicsExtractor graphics, Font font, HudWidget widget, Rect bounds) {
        float scale = HudLayout.current().get(widget.id()).scale() / 100f;
        graphics.pose().pushMatrix();
        try {
            graphics.pose().translate(bounds.x(), bounds.y());
            graphics.pose().scale(scale, scale);
            widget.draw(graphics, font);
        } finally {
            graphics.pose().popMatrix();
        }
    }
}
