package com.qtutils.client.gui;

import com.qtutils.client.gui.model.GuiTheme;
import com.qtutils.client.gui.model.Rect;
import com.qtutils.client.gui.model.ScreenLayout;
import com.qtutils.client.gui.model.ThemeColor;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * Draws what is behind the sidebar and the page. The solid fill is the only one for now. A
 * background image is another implementation of this interface, set with
 * {@link QTUtilsConfigScreen#setBackground}, with the sidebar and page colors made see-through.
 */
@FunctionalInterface
public interface PanelBackground {

    /** Fills the sidebar and the page with their theme colors. */
    PanelBackground SOLID = (graphics, layout, theme) -> {
        Rect sidebar = layout.sidebar();
        Rect page = layout.page();
        graphics.fill(sidebar.x(), sidebar.y(), sidebar.right(), sidebar.bottom(), theme.get(ThemeColor.SIDEBAR));
        graphics.fill(page.x(), page.y(), page.right(), page.bottom(), theme.get(ThemeColor.PAGE));
    };

    /**
     * Draws the background below the top bar.
     *
     * @param graphics the graphics to draw with
     * @param layout   where the parts of the window are
     * @param theme    the colors
     */
    void draw(GuiGraphicsExtractor graphics, ScreenLayout layout, GuiTheme theme);
}
