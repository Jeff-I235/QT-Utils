package com.qtutils.client.features.players;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.util.StringDecomposer;

import java.util.IdentityHashMap;
import java.util.Map;

/**
 * Rows another mod saved with the tag in them. The same rows are drawn again every frame, so each is
 * only taken apart once.
 */
final class SavedRows {

    //A tab list has about 100 rows; old ones are dropped once this many are remembered
    private static final int MOST_ROWS = 400;

    /**
     * A row taken apart around its tag.
     *
     * @param name   the player's name
     * @param before everything up to the end of the name
     * @param after  everything behind the tag
     */
    record Row(String name, Component before, Component after) {}

    private static final Row NO_TAG = new Row("", Component.empty(), Component.empty());

    private final Map<Component, Row> rows = new IdentityHashMap<>();

    //The row taken apart, or null if it has no tag
    Row get(Component row) {
        Row known = rows.get(row);
        if (known == null) {
            if (rows.size() >= MOST_ROWS) rows.clear();
            known = takeApart(row);
            rows.put(row, known);
        }
        return known == NO_TAG ? null : known;
    }

    private static Row takeApart(Component row) {
        //Colors can be written into the text as codes, so it is read the way the game draws it
        PlayerRow.Tag tag = PlayerRow.findTag(StringDecomposer.getPlainText(row));
        if (tag == null) return NO_TAG;
        return new Row(tag.name(), part(row, 0, tag.nameEnd()), part(row, tag.end(), Integer.MAX_VALUE));
    }

    //The visible text between two places, with its look
    private static Component part(Component row, int from, int to) {
        MutableComponent part = Component.empty();
        StringBuilder run = new StringBuilder();
        Style[] look = {Style.EMPTY};
        int[] place = {0};
        StringDecomposer.iterateFormatted(row, Style.EMPTY, (index, style, codePoint) -> {
            int at = place[0];
            place[0] += Character.charCount(codePoint);
            if (at < from || at >= to) return true;
            if (!style.equals(look[0])) {
                append(part, run, look[0]);
                look[0] = style;
            }
            run.appendCodePoint(codePoint);
            return true;
        });
        append(part, run, look[0]);
        return part;
    }

    private static void append(MutableComponent part, StringBuilder run, Style style) {
        if (run.isEmpty()) return;
        part.append(Component.literal(run.toString()).setStyle(style));
        run.setLength(0);
    }
}
