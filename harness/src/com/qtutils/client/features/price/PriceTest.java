package com.qtutils.client.features.price;

import com.qtutils.client.server.PriceNews;

import java.util.List;
import java.util.Map;

/**
 * Checks the item keys, the odd price rules, the age of the price list and when it is downloaded.
 */
public final class PriceTest {

    private static int passed;
    private static int failed;

    private PriceTest() {
    }

    public static void main(String[] args) {
        keys();
        verdicts();
        listing();
        sign();
        bazaar();
        age();
        lastSeen();
        sacks();
        timer();
        System.out.println((passed + failed) + " checks, " + failed + " failed");
        if (failed > 0) System.exit(1);
    }

    private static void keys() {
        check("pet", "PET;BEE;EPIC".equals(PriceKey.pet("{\"type\":\"BEE\",\"active\":false,\"exp\":1.5,\"tier\":\"EPIC\"}")));
        check("pet with spaces and another order",
                "PET;ENDER_DRAGON;LEGENDARY".equals(PriceKey.pet("{\"tier\" : \"LEGENDARY\", \"type\" : \"ENDER_DRAGON\"}")));
        check("held item is not the type",
                "PET;WOLF;RARE".equals(PriceKey.pet("{\"heldItem\":\"PET_ITEM_TIER_BOOST\",\"type\":\"WOLF\",\"tier\":\"RARE\"}")));
        check("no pet data", PriceKey.pet("") == null);
        check("book", "ENCHANTED_BOOK;sharpness:6".equals(PriceKey.withLevels("ENCHANTED_BOOK", Map.of("sharpness", 6))));
        check("book with two, in order", "ENCHANTED_BOOK;growth:5,protection:5"
                .equals(PriceKey.withLevels("ENCHANTED_BOOK", Map.of("protection", 5, "growth", 5))));
        check("rune", "RUNE;BLOOD_2:3".equals(PriceKey.withLevels("RUNE", Map.of("BLOOD_2", 3))));
        check("potion", "POTION;speed;8".equals(PriceKey.potion("speed", 8)));
    }

    private static void verdicts() {
        check("usual", verdict(100, 105, 110, 42) == Price.Verdict.NORMAL);
        check("exactly half is fine", verdict(50, 60, 100, 42) == Price.Verdict.NORMAL);
        check("exactly double is fine", verdict(200, 210, 100, 42) == Price.Verdict.NORMAL);
        check("one listing too low", verdict(10, 95, 100, 42) == Price.Verdict.ONE_LOW);
        check("two listings too low", verdict(10, 12, 100, 42) == Price.Verdict.BELOW);
        check("only listing too low", verdict(10, 0, 100, 42) == Price.Verdict.BELOW);
        check("too high", verdict(201, 300, 100, 42) == Price.Verdict.ABOVE);
        check("few sales say nothing", verdict(10, 95, 100, 9) == Price.Verdict.NORMAL);
        check("ten sales are enough", verdict(10, 95, 100, 10) == Price.Verdict.ONE_LOW);
        check("never sold", verdict(10, 95, 0, 0) == Price.Verdict.NORMAL);
    }

    private static void listing() {
        Price price = new Price(1_500, 0, 0, 0, 0);
        check("one coin below", price.listingPrice(1, -1) == 1_499);
        check("whole stack, offset taken once", price.listingPrice(64, -1) == 95_999);
        check("offset too big, one below the lowest", price.listingPrice(1, -250_000) == price.low() - 1);
        check("which is said", !price.offsetFits(1, -250_000));
        check("offset of a tenth", price.listingPrice(1, -150) == 1_350);
        check("offset of more than a tenth", price.listingPrice(1, -151) == 1_499);
        check("a stack is worth more", price.listingPrice(64, -9_600) == 86_400);
        check("just over the offset", new Price(260_000, 0, 0, 0, 0).listingPrice(1, -250_000) == 259_999);
        check("one coin off a cheap item is no reason to warn", new Price(5, 0, 0, 0, 0).offsetFits(1, -1));
        check("an offset that fits", price.offsetFits(64, -1));
        check("never below a coin", new Price(1, 0, 0, 0, 0).listingPrice(1, -1) == 1);
        check("billions", new Price(2_000_000_000L, 0, 0, 0, 0).listingPrice(64, -250_000) == 127_999_750_000L);
    }

    private static void sign() {
        check("one low listing is far below", new Price(10, 95, 100, 42, 24).isFarBelowUsual());
        check("overpriced is not far below", !new Price(300, 310, 100, 42, 24).isFarBelowUsual());
        String line = "^^^^^^^^^^^^^^^";
        check("price sign", AuctionMenu.isPriceSign(new String[]{"", line, "Your auction", "starting bid"}));
        check("another sign", !AuctionMenu.isPriceSign(new String[]{"", line, "Enter query", ""}));
        check("the player's own sign", !AuctionMenu.isPriceSign(new String[]{"", "", "", ""}));
    }

    private static void bazaar() {
        check("a decimal is kept", BazaarPrice.coins(346.6).equals("346.6"));
        check("no needless decimal", BazaarPrice.coins(1_234.0).equals("1,234"));
        check("rounded to a tenth", BazaarPrice.coins(0.04 + 2.7).equals("2.7"));
        check("rounded up to a whole", BazaarPrice.coins(999.96).equals("1,000"));
        check("billions", BazaarPrice.coins(1_250_000_000.5).equals("1,250,000,000.5"));
    }

    private static void age() {
        PriceTable<Price> table = new PriceTable<>(Map.of("A", new Price(1, 0, 0, 0, 0)), Map.of(), -5_000);
        check("finds a price", table.get("A").low() == 1);
        check("unknown item", table.get("B") == null);
        check("new prices", table.minutesOld(0) == 0);
        check("just under ten minutes", table.minutesOld(594_999) == 0);
        check("ten minutes", table.minutesOld(595_000) == 10);
    }

    private static void sacks() {
        check("in a sack", new SackAmount(1_136, true).equals(SackAmount.find(
                List.of("Enchanted Combat Sack", "", "Stored: 1,136/20.4k", "", "Right-Click for stack!"))));
        check("one", new SackAmount(1, true).equals(SackAmount.find(List.of("Stored: 1/640"))));
        check("a full one", new SackAmount(1_234_567, true).equals(SackAmount.find(List.of("Stored: 1,234,567/1,500,000"))));
        check("shortened", new SackAmount(1_200_000, false).equals(SackAmount.find(List.of("Stored: 1.2M/2M"))));
        check("shortened thousands", new SackAmount(20_400, false).equals(SackAmount.find(List.of("Stored: 20.4k/20.4k"))));
        check("empty", SackAmount.find(List.of("Stored: 0/20.4k")) == null);
        check("not in a sack", SackAmount.find(List.of("Stored: Diamonds", "Stored 5/10", "")) == null && SackAmount.find(List.of()) == null);
    }

    private static void lastSeen() {
        check("small prices stay whole", LastSeen.shortCoins(999).equals("999"));
        check("thousands", LastSeen.shortCoins(1_000).equals("1.00k"));
        check("cut off, not rounded", LastSeen.shortCoins(999_999).equals("999.99k"));
        check("millions", LastSeen.shortCoins(1_239_999).equals("1.23m"));
        check("a zero after the point is kept", LastSeen.shortCoins(4_050_000).equals("4.05m"));
        check("billions", LastSeen.shortCoins(127_999_750_000L).equals("127.99b"));
        check("just now", LastSeen.age(59_999).equals("0m"));
        check("under an hour", LastSeen.age(3_599_999).equals("59m"));
        check("an hour", LastSeen.age(3_600_000).equals("1h 0m"));
        check("under a day", LastSeen.age((23 * 60 + 59) * 60_000L).equals("23h 59m"));
        check("a day", LastSeen.age((24 * 60 + 5) * 60_000L).equals("1d 0h 5m"));
        check("days, hours and minutes", LastSeen.age(((2 * 24 + 23) * 60 + 5) * 60_000L).equals("2d 23h 5m"));
        check("clock ahead", LastSeen.age(-5_000).equals("0m"));
        LastSeen last = new LastSeen(1_000, -60_000, new Price(0, 0, 0, 0, 0));
        check("one", last.text(1, 60_000).equals("Last seen 1.00k, 2m ago"));
        check("whole stack", last.text(64, 60_000).equals("Last seen 64.00k, 2m ago"));
        PriceTable<Price> table = new PriceTable<>(Map.of(), Map.of("A", last), 0);
        check("not for sale", table.get("A") == null && table.lastSeen("A") == last);
        check("never seen", table.lastSeen("B") == null);
    }

    private static void timer() {
        PriceTimer timer = new PriceTimer();
        check("due at first, far below zero too", timer.isDue(null, false, -9_000_000_000L));
        timer.started();
        check("one at a time", !timer.isDue(null, true, 0));
        timer.finished(100, 1_000);
        check("asked every minute without news", !timer.isDue(null, true, 60_999) && timer.isDue(null, false, 61_000));
        PriceNews.Version same = new PriceNews.Version(100, 0);
        PriceNews.Version next = new PriceNews.Version(120, 31_000);
        check("nothing new, nothing downloaded", !timer.isDue(same, true, 900_000));
        check("a new one once it is needed", !timer.isDue(next, false, 40_000) && timer.isDue(next, true, 40_000));
        check("but not all players at once", !timer.isDue(next, true, 30_999) && timer.isDue(next, true, 31_000));
        check("never far behind", !timer.isDue(next, false, 300_999) && timer.isDue(next, false, 301_000));
        timer.started();
        timer.failed(400_000, 60_000);
        check("waits after a failure, needed or not", !timer.isDue(next, true, 459_999) && !timer.isDue(null, true, 459_999) && timer.isDue(next, true, 460_000));
        timer.started();
        timer.finished(140, 461_000);
        check("got a newer one than asked for", !timer.isDue(next, true, 900_000) && !timer.isDue(new PriceNews.Version(140, 0), true, 900_000));
        PriceTimer fresh = new PriceTimer();
        check("the first download waits for nothing", fresh.isDue(same, false, 0));
    }

    private static Price.Verdict verdict(long low, long second, long median, int sales) {
        return new Price(low, second, median, sales, 24).verdict();
    }

    private static void check(String name, boolean ok) {
        if (ok) passed++;
        else {
            failed++;
            System.out.println("FAILED: " + name);
        }
    }
}
