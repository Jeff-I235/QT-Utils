package com.qtutils.client.hud;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/**
 * The large alert text in the upper part of the screen.
 */
public final class Banner {

    private static final int SCALE = 4;
    //How far down the screen its middle is
    private static final float HEIGHT = 0.22f;
    private static final int WHITE = 0xFFFFFFFF;

    private Banner() {
    }

    public static void draw(GuiGraphicsExtractor graphics, Component text) {
        Font font = Minecraft.getInstance().font;
        graphics.pose().pushMatrix();
        graphics.pose().translate(graphics.guiWidth() / 2f, graphics.guiHeight() * HEIGHT);
        graphics.pose().scale(SCALE, SCALE);
        graphics.centeredText(font, text, 0, -font.lineHeight / 2, WHITE);
        graphics.pose().popMatrix();
    }
}
