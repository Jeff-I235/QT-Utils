package com.qtutils.client.features.price;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.qtutils.QTUtils;
import com.qtutils.client.server.Backoff;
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

    private final String path;
    private final Function<JsonObject, T> reader;
    private final Backoff backoff = new Backoff(REFRESH_MS, MOST_WAIT);
    private volatile PriceTable<T> table;
    private volatile String etag;
    private volatile boolean fetching;
    private volatile long nextFetch = Long.MIN_VALUE;

    /**
     * Creates an empty list.
     *
     * @param path   where the server has it
     * @param reader reads what it says about one item
     */
    PriceList(String path, Function<JsonObject, T> reader) {
        this.path = path;
        this.reader = reader;
    }

    //The auction house
    static PriceList<Price> auctions() {
        return new PriceList<>("/v1/lowestbin", PriceList::price);
    }

    static PriceList<BazaarPrice> bazaar() {
        return new PriceList<>("/v1/bazaar", item -> new BazaarPrice(number(item, "buy"), number(item, "sell")));
    }

    private static Price price(JsonObject item) {
        return new Price((long) number(item, "low"), (long) number(item, "second"),
                (long) number(item, "median"), (int) number(item, "sales"), (int) number(item, "hours"));
    }

    //The latest prices, or null before the first download
    PriceTable<T> table() {
        return table;
    }

    boolean isDue(long now) {
        return !fetching && now >= nextFetch;
    }

    //Starts a download. Only called from the game thread
    void fetch() {
        fetching = true;
        HttpRequest.Builder request = QtServer.request(path).header("Accept-Encoding", "gzip");
        if (etag != null) request.header("If-None-Match", etag);
        QtServer.send(request.build())
                .thenAccept(this::accept)
                .whenComplete((done, error) -> finish(error));
    }

    private void finish(Throwable error) {
        long wait = REFRESH_MS;
        if (error == null) {
            backoff.succeeded();
        } else {
            if (backoff.isWorking()) QTUtils.LOGGER.warn("Could not download {}: {}", path, error.toString());
            wait = backoff.failed();
        }
        nextFetch = QtServer.now() + wait;
        fetching = false;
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
        long updated = Math.min(serverTime, root.get("updated").getAsLong());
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
