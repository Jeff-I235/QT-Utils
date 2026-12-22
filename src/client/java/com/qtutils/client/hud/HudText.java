package com.qtutils.client.hud;

import com.qtutils.client.gui.model.ChromaMath;
import com.qtutils.client.gui.model.HudLayout;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;

import java.util.Optional;

/**
 * Builds the text of an element that is drawn in its primary color (its title and keys): one color,
 * or a moving rainbow when the player turned chroma on for that element.
 */
public final class HudText {

    private HudText() {}

    /**
     * Makes text in an element's primary color.
     *
     * @param id   the element id
     * @param text the text
     * @param bold {@code true} for bold text
     * @return the colored text
     */
    public static MutableComponent primary(String id, String text, boolean bold) {
        Boolean boldValue = bold ? Boolean.TRUE : null;
        if (!HudLayout.current().chroma(id)) {
            int color = HudLayout.current().accent(id) & 0xFFFFFF;
            return Component.literal(text).withStyle(style -> style.withColor(color).withBold(boldValue));
        }
        return chroma(text, bold);
    }

    /**
     * Makes a key and its value, such as {@code Kills: 1,000}: the key in the element's primary
     * color, the value with no color of its own, so the card draws it in the secondary color. The
     * two sit side by side under an empty parent; a value appended to the key itself would take
     * the key's color.
     *
     * @param id    the element's id
     * @param key   the key, without the colon
     * @param value the value
     * @return the line
     */
    public static MutableComponent keyValue(String id, String key, Component value) {
        return Component.empty().append(primary(id, key + ": ", false)).append(value);
    }

    /**
     * Puts a moving rainbow on the parts of a line that have no color of their own, which are the
     * parts drawn in an element's secondary color. Parts with a color, such as the keys, stay as
     * they are.
     *
     * @param line the line
     * @return the line with its uncolored text in chroma
     */
    public static Component secondaryChroma(Component line) {
        long now = System.currentTimeMillis();
        MutableComponent root = Component.empty();
        int[] index = {0};
        line.visit((Style style, String text) -> {
            if (style.getColor() != null) {
                root.append(Component.literal(text).withStyle(style));
                return Optional.<Object>empty();
            }
            for (int offset = 0; offset < text.length(); ) {
                int codePoint = text.codePointAt(offset);
                offset += Character.charCount(codePoint);
                int color = ChromaMath.color(now, index[0]++) & 0xFFFFFF;
                root.append(Component.literal(new String(Character.toChars(codePoint))).withStyle(style.withColor(color)));
            }
            return Optional.<Object>empty();
        }, Style.EMPTY);
        return root;
    }

    /**
     * Makes text in a moving rainbow, whatever the element's own setting.
     *
     * @param text the text
     * @param bold {@code true} for bold text
     * @return the colored text
     */
    public static MutableComponent chroma(String text, boolean bold) {
        Boolean boldValue = bold ? Boolean.TRUE : null;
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
