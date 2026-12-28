package com.qtutils.client.server;

import com.qtutils.QTUtils;

import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.concurrent.Flow;

/**
 * A connection to the QTUtils server that stays open, over which it tells what is new. Without it everything still
 * works, only later, because the mod asks from time to time. The game thread opens and closes it; what it hears arrives
 * on other threads.
 */
public final class LiveConnection {

    //Everything here is called on other threads than the game's
    public interface Listener {

        //One event of the server's
        void onEvent(String name, String data);

        //The connection opened or ended. Not called when it is closed on purpose
        void onChange(boolean open);

        //The server does not know this login any more
        void onLoginEnded(String token);
    }

    private static final String PATH = "/v1/events";
    private static final int OK = 200;
    private static final int LOGIN_ENDED = 401;
    private static final int MISSING = 404;
    private static final int NO_ROOM = 503;

    private final Listener listener;
    private final LiveTimer timer = new LiveTimer(Math::random);
    private volatile Attempt current;

    public LiveConnection(Listener listener) {
        this.listener = listener;
    }

    //Whether news arrive by themselves right now
    public boolean isLive(long now) {
        return current != null && timer.isLive(now);
    }

    /**
     * Opens the connection if it is due, and drops one that is dead or for something else. Called every tick.
     *
     * @param token  the player's login, or null for no connection
     * @param prices whether to hear about new prices
     * @param now    the time
     */
    public void keep(String token, boolean prices, long now) {
        Attempt attempt = current;
        if (attempt != null && !attempt.isFor(token, prices)) {
            close();
        } else if (attempt != null && timer.isSilent(now)) {
            attempt.end(null);
        }
        if (token == null || current != null || !timer.mayOpen(now)) return;
        timer.opening(now);
        current = new Attempt(token, prices);
        current.start();
    }

    //Closes it, if it is open
    public void close() {
        Attempt attempt;
        synchronized (this) {
            attempt = current;
            current = null;
            timer.closed();
        }
        if (attempt != null) attempt.client.shutdownNow();
    }

    private final class Attempt implements Flow.Subscriber<String> {

        private final String token;
        private final boolean prices;
        //One of its own: a network change that breaks it then breaks no other request, and closing it leaves nothing behind
        private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
        private final EventReader reader = new EventReader(this::event);

        private volatile boolean opened;

        private Attempt(String token, boolean prices) {
            this.token = token;
            this.prices = prices;
        }

        private boolean isFor(String token, boolean prices) {
            return this.token.equals(token) && this.prices == prices;
        }

        private void start() {
            //No timeout: it is meant to stay open, and the timer notices when it is silent
            HttpRequest request = QtServer.openRequest(prices ? PATH + "?prices=1" : PATH)
                    .header("Authorization", "Bearer " + token).header("Accept", "text/event-stream").build();
            client.sendAsync(request, this::receive).whenComplete((response, error) -> {
                if (error != null) end(error);
                else if (response.statusCode() != OK) refused(response);
                else end(null);
            });
        }

        private HttpResponse.BodySubscriber<Void> receive(HttpResponse.ResponseInfo info) {
            if (info.statusCode() != OK) return HttpResponse.BodySubscribers.replacing(null);
            synchronized (LiveConnection.this) {
                if (current == this) timer.opened(QtServer.now());
            }
            opened = true;
            if (current == this) listener.onChange(true);
            return HttpResponse.BodySubscribers.fromLineSubscriber(this);
        }

        //Null if the server ended it or it was silent. One that never opened is no news: the check-ins say when the server is down
        private void end(Throwable error) {
            if (!drop(() -> timer.broke(QtServer.now())) || !opened) return;
            QTUtils.LOGGER.info("The live connection to the QTUtils server ended{}", error == null ? "" : ": " + error);
            listener.onChange(false);
        }

        private void refused(HttpResponse<Void> response) {
            long now = QtServer.now();
            int status = response.statusCode();
            boolean dropped = drop(() -> {
                switch (status) {
                    //Tried again right after the next login
                    case LOGIN_ENDED -> timer.closed();
                    case MISSING -> timer.missing(now);
                    case NO_ROOM -> timer.refused(now, response.headers().firstValueAsLong("Retry-After").orElse(0) * 1000);
                    default -> timer.broke(now);
                }
            });
            if (!dropped) return;
            QTUtils.LOGGER.info("No live connection to the QTUtils server: HTTP {}", status);
            if (status == LOGIN_ENDED) listener.onLoginEnded(token);
        }

        //False if it was closed on purpose or ended already
        private boolean drop(Runnable note) {
            synchronized (LiveConnection.this) {
                if (current != this) return false;
                note.run();
                current = null;
            }
            client.shutdownNow();
            return true;
        }

        private void event(String name, String data) {
            if (current != this) return;
            try {
                listener.onEvent(name, data);
            } catch (RuntimeException e) {
                QTUtils.LOGGER.warn("Could not read what the server said about {}: {}", name, e.toString());
            }
        }

        @Override
        public void onSubscribe(Flow.Subscription subscription) {
            subscription.request(Long.MAX_VALUE);
        }

        @Override
        public void onNext(String line) {
            if (current != this) return;
            timer.heard(QtServer.now());
            reader.line(line);
        }

        //The request itself says how it ended
        @Override
        public void onError(Throwable error) {
        }

        @Override
        public void onComplete() {
        }
    }
}
