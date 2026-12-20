package com.qtutils.client.hud;

import com.qtutils.client.gui.model.ChromaMath;
import com.qtutils.client.gui.model.HudLayout;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/**
 * Builds the text of an element that is drawn in its accent color: one color, or a moving rainbow
 * when the player turned chroma on for that element.
 */
public final class HudText {

    private HudText() {}

    /**
     * Makes accent-colored text for an element.
     *
     * @param id   the element id
     * @param text the text
     * @param bold {@code true} for bold text
     * @return the colored text
     */
    public static MutableComponent accent(String id, String text, boolean bold) {
        Boolean boldValue = bold ? Boolean.TRUE : null;
        if (!HudLayout.current().chroma(id)) {
            int color = HudLayout.current().accent(id) & 0xFFFFFF;
            return Component.literal(text).withStyle(style -> style.withColor(color).withBold(boldValue));
        }
        long now = System.currentTimeMillis();
        MutableComponent root = Component.empty();
        int index = 0;
        for (int offset = 0; offset < text.length(); ) {
            int codePoint = text.codePointAt(offset);
            offset += Character.charCount(codePoint);
            int color = ChromaMath.color(now, index++) & 0xFFFFFF;
            root.append(Component.literal(new String(Character.toChars(codePoint)))
                    .withStyle(style -> style.withColor(color).withBold(boldValue)));
        }
        return root;
    }
}
