package com.qtutils.client.features.players;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.qtutils.QTUtils;
import com.qtutils.client.server.Backoff;
import com.qtutils.client.server.QtServer;

import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.function.Consumer;

/**
 * Logs in to the QTUtils server and checks in with it. The login proves who the player is the way
 * joining a Minecraft server does: through Mojang, so the server never sees the player's account.
 */
final class PlayerService {

    private static final long RETRY_MS = 60_000;
    private static final int MOST_WAIT = 10;
    //The wait after the server says a check-in came too soon or the login ran out
    private static final long SHORT_WAIT_MS = 10_000;

    //Tells Mojang that the player joins a server with this id. Blocks until Mojang answers
    interface Joiner {
        void join(String serverId) throws Exception;
    }

    private final Backoff backoff = new Backoff(RETRY_MS, MOST_WAIT);
    private volatile String token;
    private volatile boolean busy;
    private volatile long notBefore = Long.MIN_VALUE;

    boolean isReady(long now) {
        return !busy && now >= notBefore;
    }

    /**
     * Marks the player online and asks which of the names are too, logging in first if needed.
     *
     * @param player the player's name
     * @param joiner confirms the player with Mojang
     * @param names  the names to ask about
     * @param answer gets the ones that are online with the mod, on another thread; not called on a failure
     */
    void checkIn(String player, Joiner joiner, List<String> names, Consumer<List<String>> answer) {
        busy = true;
        String known = token;
        CompletableFuture<String> login = known != null ? CompletableFuture.completedFuture(known) : login(player, joiner);
        login.thenCompose(current -> QtServer.send(checkInRequest(current, names)))
                .thenAccept(response -> accept(response, answer))
                .whenComplete((done, error) -> finish(error));
    }

    //Tells the server the player is gone, instead of letting it find out. Does not matter if it fails
    void leave() {
        String known = token;
        if (known != null) QtServer.send(authorized(known).DELETE().build());
    }

    private void accept(HttpResponse<byte[]> response, Consumer<List<String>> answer) {
        switch (response.statusCode()) {
            case 200 -> answer.accept(online(response));
            case 204 -> answer.accept(List.of());
            case 401 -> {
                //A day has passed or the server restarted; the next check-in logs in again
                token = null;
                notBefore = QtServer.now() + SHORT_WAIT_MS;
            }
            case 429 -> notBefore = QtServer.now() + SHORT_WAIT_MS;
            default -> throw new IllegalStateException("check-in: HTTP " + response.statusCode());
        }
    }

    private void finish(Throwable error) {
        if (error == null) {
            backoff.succeeded();
        } else {
            Throwable cause = error instanceof CompletionException && error.getCause() != null ? error.getCause() : error;
            if (backoff.isWorking()) QTUtils.LOGGER.warn("Could not check in with the QTUtils server: {}", cause.toString());
            notBefore = QtServer.now() + backoff.failed();
        }
        busy = false;
    }

    private CompletableFuture<String> login(String player, Joiner joiner) {
        HttpRequest start = QtServer.request("/v1/login/start").POST(HttpRequest.BodyPublishers.noBody()).build();
        return QtServer.send(start).thenApply(response -> {
            String challenge = text(response, "login start", "challenge");
            join(joiner, serverId(challenge));
            return challenge;
        }).thenCompose(challenge -> {
            JsonObject body = new JsonObject();
            body.addProperty("name", player);
            body.addProperty("challenge", challenge);
            return QtServer.send(QtServer.request("/v1/login").POST(json(body)).build());
        }).thenApply(response -> {
            String received = text(response, "login", "token");
            token = received;
            return received;
        });
    }

    private static void join(Joiner joiner, String serverId) {
        try {
            joiner.join(serverId);
        } catch (Exception e) {
            throw new CompletionException(e);
        }
    }

    /**
     * Turns the server's challenge into the id to join with. The server does the same. Because the
     * id is made here, the QTUtils server can never have the player join another server's id.
     *
     * @param challenge what the server sent
     * @return the id
     */
    static String serverId(String challenge) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-1").digest(("qtutils:" + challenge).getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static HttpRequest checkInRequest(String token, List<String> names) {
        JsonArray array = new JsonArray();
        names.forEach(array::add);
        JsonObject body = new JsonObject();
        body.add("names", array);
        return authorized(token).POST(json(body)).build();
    }

    private static HttpRequest.Builder authorized(String token) {
        return QtServer.request("/v1/players").header("Authorization", "Bearer " + token);
    }

    private static HttpRequest.BodyPublisher json(JsonObject body) {
        return HttpRequest.BodyPublishers.ofString(body.toString());
    }

    private static List<String> online(HttpResponse<byte[]> response) {
        List<String> names = new ArrayList<>();
        for (JsonElement name : object(response).getAsJsonArray("players")) names.add(name.getAsString());
        return names;
    }

    private static String text(HttpResponse<byte[]> response, String step, String name) {
        if (response.statusCode() != 200) throw new IllegalStateException(step + ": HTTP " + response.statusCode());
        return object(response).get(name).getAsString();
    }

    private static JsonObject object(HttpResponse<byte[]> response) {
        return JsonParser.parseString(new String(response.body(), StandardCharsets.UTF_8)).getAsJsonObject();
    }
}
