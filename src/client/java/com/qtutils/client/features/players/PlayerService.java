package com.qtutils.client.features.players;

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
import java.util.HashMap;
import java.util.HexFormat;
import java.util.Map;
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

    boolean isLoggedIn() {
        return token != null;
    }

    //The login the server knows the player by, or null
    String token() {
        return token;
    }

    //The server does not know this login any more; the next check-in logs in again
    void loginEnded(String ended) {
        if (ended.equals(token)) token = null;
    }

    /**
     * Logs in. Until that is done the service is not ready, and a failure makes it wait.
     *
     * @param player the player's name
     * @param joiner confirms the player with Mojang
     */
    void logIn(String player, Joiner joiner) {
        busy = true;
        login(player, joiner).whenComplete((done, error) -> finish(error));
    }

    /**
     * Marks the player online in their lobby. Only after logging in.
     *
     * @param body   the lobby and everything else to tell
     * @param answer gets the server's answer, on another thread; not called on a failure
     * @param failed called instead if it did not count, on another thread
     */
    void checkIn(JsonObject body, Consumer<Answer> answer, Runnable failed) {
        busy = true;
        QtServer.send(authorized(token).POST(json(body)).build())
                .thenAccept(response -> accept(response, answer, failed))
                .whenComplete((done, error) -> {
                    finish(error);
                    if (error != null) failed.run();
                });
    }

    /**
     * What the server knows about the lobby.
     *
     * @param online the other players in it with the mod, and their looks
     * @param body   the whole answer
     */
    record Answer(Map<String, PlayerLook> online, JsonObject body) {

        //Reads an answer to a check-in, or what the server says by itself
        static Answer read(JsonObject body) {
            return new Answer(players(body), body);
        }
    }

    //Tells the server the player is gone, instead of letting it find out. Does not matter if it fails
    void leave() {
        String known = token;
        if (known != null) QtServer.send(authorized(known).DELETE().build());
    }

    private void accept(HttpResponse<byte[]> response, Consumer<Answer> answer, Runnable failed) {
        switch (response.statusCode()) {
            case 200 -> answer.accept(Answer.read(object(response)));
            //Nobody else is there
            case 204 -> answer.accept(new Answer(Map.of(), new JsonObject()));
            case 401 -> {
                //A day has passed or the server restarted; the next check-in logs in again
                token = null;
                retrySoon(failed);
            }
            case 429 -> retrySoon(failed);
            default -> throw new IllegalStateException("check-in: HTTP " + response.statusCode());
        }
    }

    private void retrySoon(Runnable failed) {
        notBefore = QtServer.now() + SHORT_WAIT_MS;
        failed.run();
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

    private CompletableFuture<Void> login(String player, Joiner joiner) {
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
        }).thenAccept(response -> token = text(response, "login", "token"));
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

    private static HttpRequest.Builder authorized(String token) {
        return QtServer.request("/v1/players").header("Authorization", "Bearer " + token);
    }

    private static HttpRequest.BodyPublisher json(JsonObject body) {
        return HttpRequest.BodyPublishers.ofString(body.toString());
    }

    private static Map<String, PlayerLook> players(JsonObject body) {
        JsonObject looks = body.has("looks") ? body.getAsJsonObject("looks") : new JsonObject();
        Map<String, PlayerLook> online = new HashMap<>();
        for (JsonElement player : body.getAsJsonArray("players")) {
            String name = player.getAsString();
            JsonObject look = looks.getAsJsonObject(name);
            online.put(name, look == null ? PlayerLook.UNKNOWN : look(look));
        }
        return online;
    }

    private static PlayerLook look(JsonObject look) {
        int speed = look.has("speed") ? look.get("speed").getAsInt() : PlayerLook.NORMAL_SPEED;
        String secondary = look.has("secondary") ? look.get("secondary").getAsString() : null;
        return PlayerLook.of(look.get("color").getAsString(), secondary, look.get("chroma").getAsBoolean(), speed);
    }

    private static String text(HttpResponse<byte[]> response, String step, String name) {
        if (response.statusCode() != 200) throw new IllegalStateException(step + ": HTTP " + response.statusCode());
        return object(response).get(name).getAsString();
    }

    private static JsonObject object(HttpResponse<byte[]> response) {
        return JsonParser.parseString(new String(response.body(), StandardCharsets.UTF_8)).getAsJsonObject();
    }
}
