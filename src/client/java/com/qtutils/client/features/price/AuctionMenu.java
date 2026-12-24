package com.qtutils.client.features.price;

/**
 * How Hypixel lays out the menu that creates a BIN auction, and the sign its price is typed on.
 */
public final class AuctionMenu {

    public static final String TITLE = "Create BIN Auction";
    //Where the menu shows the item being sold: second row, middle
    public static final int ITEM_SLOT = 13;

    private static final int SIGN_LINES = 4;

    private AuctionMenu() {
    }

    //Whether a sign asks for an auction's price. The first line is the player's, the second is an underline
    public static boolean isPriceSign(String[] lines) {
        return lines.length == SIGN_LINES && lines[2].trim().equals("Your auction")
                && lines[3].trim().equals("starting bid");
    }
}
