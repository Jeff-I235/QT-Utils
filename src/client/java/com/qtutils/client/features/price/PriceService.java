package com.qtutils.client.features.price;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.qtutils.QTUtils;
import com.qtutils.client.ModInfo;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.DateTimeException;
import java.time.Duration;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Map;
import java.util.zip.GZIPInputStream;

/**
 * Keeps a copy of the price list from the QTUtils server. Downloads and reading happen on the HTTP
 * client's own threads. A failed download keeps the prices there were.
 */
final class PriceService {

    private static final URI ADDRESS = URI.create("https://api.qtutils.win/v1/lowestbin");
    private static final long REFRESH_MS = 60_000;
    //The wait grows with each failure in a row, up to this many refreshes
    private static final int MAX_WAIT = 5;

    private final URI address;
    private HttpClient client;
    private volatile PriceTable table;
    private volatile String etag;
    private volatile boolean fetching;
    private volatile int failures;
    private volatile long nextFetch = Long.MIN_VALUE;

    PriceService() {
        this(ADDRESS);
    }

    PriceService(URI address) {
        this.address = address;
    }

    //The clock every time here is on, which changing the computer's time does not move
    static long now() {
        return System.nanoTime() / 1_000_000;
    }

    //The latest prices, or null before the first download
    PriceTable table() {
        return table;
    }

    boolean isDue(long now) {
        return !fetching && now >= nextFetch;
    }

    //Starts a download. Only called from the game thread
    void fetch() {
        fetching = true;
        if (client == null) client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
        HttpRequest.Builder request = HttpRequest.newBuilder(address)
                .timeout(Duration.ofSeconds(20))
                .header("Accept-Encoding", "gzip")
                .header("User-Agent", ModInfo.ID + "/" + ModInfo.version());
        if (etag != null) request.header("If-None-Match", etag);
        client.sendAsync(request.build(), HttpResponse.BodyHandlers.ofByteArray())
                .thenAccept(this::accept)
                .whenComplete((done, error) -> finish(error));
    }

    private void finish(Throwable error) {
        if (error == null) {
            failures = 0;
        } else {
            //Once per outage, so a server that is down does not fill the log
            if (failures == 0) QTUtils.LOGGER.warn("Could not download prices: {}", error.toString());
            failures = Math.min(failures + 1, MAX_WAIT);
        }
        nextFetch = now() + REFRESH_MS * Math.max(1, failures);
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

    private static PriceTable read(InputStream body, long serverTime) {
        JsonObject root = JsonParser.parseReader(new InputStreamReader(body, StandardCharsets.UTF_8)).getAsJsonObject();
        Map<String, Price> prices = new HashMap<>();
        for (Map.Entry<String, JsonElement> entry : root.getAsJsonObject("items").entrySet()) {
            JsonObject item = entry.getValue().getAsJsonObject();
            prices.put(entry.getKey(), new Price(number(item, "low"), number(item, "second"),
                    number(item, "median"), (int) number(item, "sales"), (int) number(item, "hours")));
        }
        if (prices.isEmpty()) throw new IllegalStateException("the price list is empty");
        long age = Math.max(0, serverTime - root.get("updated").getAsLong());
        return new PriceTable(prices, now() - age);
    }

    //0 for a value the server left out
    private static long number(JsonObject item, String name) {
        JsonElement value = item.get(name);
        return value == null ? 0 : value.getAsLong();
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
