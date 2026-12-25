package com.qtutils.client.features.price;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * How many of an item are in a sack, from its description there: {@code Stored: 1,136/20.4k}. No game code.
 *
 * @param count how many
 * @param exact whether it was written out, and not shortened like {@code 1.2M}
 */
record SackAmount(long count, boolean exact) {

    private static final Pattern STORED = Pattern.compile("^\\s*Stored: ([\\d,]+(?:\\.\\d+)?)([kKmMbB]?)/\\S+\\s*$");

    //Null for an item that is not in a sack, or of which there are none
    static SackAmount find(Iterable<String> description) {
        for (String line : description) {
            Matcher stored = STORED.matcher(line);
            if (!stored.matches()) continue;
            double number = Double.parseDouble(stored.group(1).replace(",", ""));
            long unit = switch (stored.group(2).toLowerCase(Locale.ROOT)) {
                case "k" -> 1_000;
                case "m" -> 1_000_000;
                case "b" -> 1_000_000_000;
                default -> 1;
            };
            long count = Math.round(number * unit);
            return count == 0 ? null : new SackAmount(count, unit == 1);
        }
        return null;
    }
}
