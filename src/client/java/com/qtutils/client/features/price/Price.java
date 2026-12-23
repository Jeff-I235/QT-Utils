package com.qtutils.client.features.price;

/**
 * What the price server knows about one item, all for a single unit.
 *
 * @param low    the cheapest BIN
 * @param second the next cheapest BIN, {@code 0} if there is none
 * @param median the usual BIN sale price, {@code 0} if none sold
 * @param sales  how many sales the median is based on
 * @param hours  how many hours back those sales go
 */
public record Price(long low, long second, long median, int sales, int hours) {

    //Fewer sales than this say too little about the usual price
    private static final int ENOUGH_SALES = 10;
    //How many times above or below the usual price counts as far
    private static final int FAR = 2;

    //How the cheapest BIN compares with the usual price
    public enum Verdict {
        //Close to the usual price, or too few sales to say
        NORMAL,
        //Only the cheapest listing is far below, so it may be a mistake
        ONE_LOW,
        //The next listing is far below too, or there is none
        BELOW,
        ABOVE
    }

    //Whether enough sold for the median to mean something
    public boolean isMedianReliable() {
        return median > 0 && sales >= ENOUGH_SALES;
    }

    /**
     * Returns what to list a stack for to be cheaper than the lowest BIN.
     *
     * @param count  how many are in the stack
     * @param offset how many coins to add to the price of the stack; negative to go below it
     * @return the price of the stack, {@code 0} or less if the offset is more than it is worth
     */
    public long listingPrice(int count, int offset) {
        return low * count + offset;
    }

    //Whether the lowest BIN may be a mistake, or a clean one of an item that mostly sells upgraded
    public boolean isFarBelowUsual() {
        Verdict verdict = verdict();
        return verdict == Verdict.ONE_LOW || verdict == Verdict.BELOW;
    }

    public Verdict verdict() {
        if (!isMedianReliable()) return Verdict.NORMAL;
        if (low > median * FAR) return Verdict.ABOVE;
        if (low * FAR >= median) return Verdict.NORMAL;
        return second * FAR >= median ? Verdict.ONE_LOW : Verdict.BELOW;
    }
}
