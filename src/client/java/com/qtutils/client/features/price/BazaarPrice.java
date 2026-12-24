package com.qtutils.client.features.price;

import java.util.Locale;

/**
 * What one unit of an item costs on the bazaar right now, without placing an order.
 *
 * @param buy  the price to buy one, {@code 0} if nobody is selling
 * @param sell what you get for selling one, {@code 0} if nobody is buying
 */
public record BazaarPrice(double buy, double sell) {

    //Coins with a decimal only if there is one: 1,234.5 but 1,234
    public static String coins(double amount) {
        long tenths = Math.round(amount * 10);
        if (tenths % 10 == 0) return String.format(Locale.ROOT, "%,d", tenths / 10);
        return String.format(Locale.ROOT, "%,.1f", tenths / 10.0);
    }
}
