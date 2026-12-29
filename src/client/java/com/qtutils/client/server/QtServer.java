package com.qtutils.client.server;

import com.qtutils.client.ModInfo;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;

/**
 * The connection to the QTUtils server, shared by everything that uses it. Answers arrive on the
 * HTTP client's own threads, never on the game thread.
 */
public final class QtServer {

    //Start the game with -Dqtutils.server=http://localhost:8080 to use a server of your own
    private static final String ADDRESS = System.getProperty("qtutils.server", "https://api.qtutils.win");

    //Made on first use, so nothing is created while every feature that needs it is off
    private static HttpClient client;

    private QtServer() {
    }

    //The clock every time about the server is on, which changing the computer's time does not move
    public static long now() {
        return System.nanoTime() / 1_000_000;
    }

    /**
     * Starts a request to the server.
     *
     * @param path the path, with its leading slash
     * @return the request, ready for its method and headers
     */
    public static HttpRequest.Builder request(String path) {
        return openRequest(path).timeout(Duration.ofSeconds(20));
    }

    //The same without a time limit, for an answer that goes on
    static HttpRequest.Builder openRequest(String path) {
        return HttpRequest.newBuilder(URI.create(ADDRESS + path))
                .header("User-Agent", ModInfo.ID + "/" + ModInfo.version());
    }

    public static synchronized CompletableFuture<HttpResponse<byte[]>> send(HttpRequest request) {
        if (client == null) client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
        return client.sendAsync(request, HttpResponse.BodyHandlers.ofByteArray());
    }
}
