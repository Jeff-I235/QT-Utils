package com.qtutils.client.features.price;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.qtutils.QTUtils;
import com.qtutils.client.server.Backoff;
import com.qtutils.client.server.PriceNews;
import com.qtutils.client.server.QtServer;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.DateTimeException;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;
import java.util.zip.GZIPInputStream;

/**
 * Keeps a copy of one of the server's price lists. Downloading and reading happen off the game
 * thread, and a failed download keeps the prices there were.
 *
 * @param <T> what the list says about each item
 */
final class PriceList<T> {

    private static final long REFRESH_MS = 60_000;
    private static final int MOST_WAIT = 5;
    private static final long IN_USE_MS = 5_000;

    private final String name;
    private final String path;
    private final Function<JsonObject, T> reader;
    private final Backoff backoff = new Backoff(REFRESH_MS, MOST_WAIT);
    private volatile PriceTable<T> table;
    private volatile String etag;
    //The version of the prices there are, or 0
    private volatile long received;
    private final PriceTimer timer = new PriceTimer();
    //When a price was last looked up
    private volatile long usedAt = Long.MIN_VALUE / 2;

    /**
     * Creates an empty list.
     *
     * @param name   what the server calls it
     * @param reader reads what it says about one item
     */
    PriceList(String name, Function<JsonObject, T> reader) {
        this.name = name;
        this.path = "/v1/" + name;
        this.reader = reader;
    }

    //The auction house
    static PriceList<Price> auctions() {
        return new PriceList<>("lowestbin", PriceList::price);
    }

    static PriceList<BazaarPrice> bazaar() {
        return new PriceList<>("bazaar", item -> new BazaarPrice(number(item, "buy"), number(item, "sell")));
    }

    private static Price price(JsonObject item) {
        return new Price((long) number(item, "low"), (long) number(item, "second"),
                (long) number(item, "median"), (int) number(item, "sales"), (int) number(item, "hours"));
    }

    //The latest prices, or null before the first download
    PriceTable<T> table() {
        usedAt = QtServer.now();
        return table;
    }

    /**
     * Tells whether to download the list now.
     *
     * @param news   knows the latest version while the server tells
     * @param needed whether prices may be looked up any moment
     * @return {@code true} to call {@link #fetch}
     */
    boolean isDue(PriceNews news, boolean needed) {
        long now = QtServer.now();
        return timer.isDue(news.of(name), needed || now - usedAt < IN_USE_MS, now);
    }

    //Starts a download. Only called from the game thread
    void fetch(PriceNews news) {
        PriceNews.Version version = news.of(name);
        timer.started();
        long asked = version == null ? 0 : version.number();
        HttpRequest.Builder request = QtServer.request(version == null ? path : path + "?v=" + asked).header("Accept-Encoding", "gzip");
        if (etag != null) request.header("If-None-Match", etag);
        QtServer.send(request.build())
                .thenAccept(this::accept)
                .whenComplete((done, error) -> finish(asked, error));
    }

    private void finish(long asked, Throwable error) {
        if (error == null) {
            backoff.succeeded();
            timer.finished(Math.max(asked, received), QtServer.now());
            return;
        }
        if (backoff.isWorking()) QTUtils.LOGGER.warn("Could not download {}: {}", path, error.toString());
        timer.failed(QtServer.now(), backoff.failed());
    }

    private void accept(HttpResponse<byte[]> response) {
        //Nothing changed since the last download
        if (response.statusCode() == 304) return;
        if (response.statusCode() != 200) throw new IllegalStateException("HTTP " + response.statusCode());
        boolean gzip = response.headers().firstValue("Content-Encoding").orElse("").equalsIgnoreCase("gzip");
        try (InputStream body = new ByteArrayInputStream(response.body());
             InputStream plain = gzip ? new GZIPInputStream(body) : body) {
            table = read(plain, serverTime(response));
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        //A proxy that recompresses marks the tag as weak, which the server would not recognize
        etag = response.headers().firstValue("ETag").map(tag -> tag.replaceFirst("^W/", "")).orElse(null);
    }

    private PriceTable<T> read(InputStream body, long serverTime) {
        JsonObject root = JsonParser.parseReader(new InputStreamReader(body, StandardCharsets.UTF_8)).getAsJsonObject();
        Map<String, T> prices = new HashMap<>();
        for (Map.Entry<String, JsonElement> entry : root.getAsJsonObject("items").entrySet()) {
            prices.put(entry.getKey(), reader.apply(entry.getValue().getAsJsonObject()));
        }
        if (prices.isEmpty()) throw new IllegalStateException("the price list is empty");
        //Added to one of the server's times, gives the same time on our own clock
        long offset = QtServer.now() - serverTime;
        received = root.get("updated").getAsLong();
        long updated = Math.min(serverTime, received);
        return new PriceTable<>(prices, lastSeen(root.getAsJsonObject("gone"), offset), updated + offset);
    }

    //The bazaar list has none
    private static Map<String, LastSeen> lastSeen(JsonObject items, long offset) {
        Map<String, LastSeen> gone = new HashMap<>();
        if (items == null) return gone;
        for (Map.Entry<String, JsonElement> entry : items.entrySet()) {
            JsonObject item = entry.getValue().getAsJsonObject();
            gone.put(entry.getKey(), new LastSeen((long) number(item, "last"), (long) number(item, "seen") + offset, price(item)));
        }
        return gone;
    }

    //0 for a value the server left out
    private static double number(JsonObject item, String name) {
        JsonElement value = item.get(name);
        return value == null ? 0 : value.getAsDouble();
    }

    //The server's clock, because the player's may be wrong
    private static long serverTime(HttpResponse<?> response) {
        try {
            String date = response.headers().firstValue("Date").orElse("");
            return ZonedDateTime.parse(date, DateTimeFormatter.RFC_1123_DATE_TIME).toInstant().toEpochMilli();
        } catch (DateTimeException e) {
            return System.currentTimeMillis();
        }
    }
}
