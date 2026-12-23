package com.qtutils.client.features.end.boss;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;

import java.util.Optional;

/**
 * Writes the floating labels a boss's loot shows the way the loot parsers read them.
 */
public final class LootLabels {

    private LootLabels() {
    }

    /**
     * Writes a name with the legacy color code in front of each colored part, as Hypixel's labels
     * are made, so a parser can tell an Epic pet from a Legendary one.
     *
     * @param name the name
     * @return the name with color codes
     */
    public static String legacy(Component name) {
        StringBuilder out = new StringBuilder();
        name.visit((style, text) -> {
            TextColor color = style.getColor();
            char code = color == null ? 0 : LabelRules.legacyCode(color.getValue());
            if (code != 0) out.append('\u00A7').append(code);
            out.append(text);
            return Optional.empty();
        }, Style.EMPTY);
        return out.toString();
    }
}
