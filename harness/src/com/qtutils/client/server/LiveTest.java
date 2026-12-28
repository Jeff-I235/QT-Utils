package com.qtutils.client.server;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.Executors;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

/**
 * Checks reading events, when the live connection is opened again, which price versions are known, and the connection
 * itself against a small server.
 */
public final class LiveTest {

    private static final int PORT = 18099;
    private static final long FAR = Long.MIN_VALUE / 4;

    private static int passed;
    private static int failed;

    //What the small server answers with, and the streams it holds open
    private static volatile int status = 200;
    private static final BlockingQueue<HttpExchange> streams = new LinkedBlockingQueue<>();
    private static final BlockingQueue<String> heard = new LinkedBlockingQueue<>();

    private LiveTest() {
    }

    public static void main(String[] args) throws Exception {
        reader();
        timer();
        prices();
        connection();
        System.out.println((passed + failed) + " checks, " + failed + " failed");
        System.exit(failed > 0 ? 1 : 0);
    }

    private static void reader() {
        List<String> events = new ArrayList<>();
        EventReader reader = new EventReader((name, data) -> events.add(name + "=" + data));
        for (String line : new String[]{":", "", "event: lobby", "data: {\"a\":1}", "", ":", "", "data: 1", "data:2", "", "event: empty", "", "data: 3", ""}) {
            reader.line(line);
        }
        check("events, signs of life and one without data", events.equals(List.of("lobby={\"a\":1}", "=1\n2", "=3")));
    }

    private static void timer() {
        double[] random = {0};
        LiveTimer timer = new LiveTimer(() -> random[0]);
        check("may open at once, far below zero too", timer.mayOpen(FAR));
        timer.opening(0);
        check("not live before the server accepts it", !timer.isLive(1));
        check("gives up on a server that does not answer", !timer.isSilent(49_999) && timer.isSilent(50_000));
        timer.opened(1_000);
        check("live", timer.isLive(1_000));
        timer.heard(40_000);
        check("a sign of life counts", timer.isLive(89_999) && !timer.isLive(90_000) && timer.isSilent(90_000));
        timer.broke(100_000);
        check("back soon after it worked", !timer.isLive(100_000) && !timer.mayOpen(101_999) && timer.mayOpen(102_000));
        timer.opening(102_000);
        timer.broke(102_000);
        check("then waits longer", !timer.mayOpen(131_999) && timer.mayOpen(132_000));
        random[0] = 1;
        timer.opening(200_000);
        timer.broke(200_000);
        check("not everyone at once", !timer.mayOpen(289_999) && timer.mayOpen(290_000));
        timer.opened(400_000);
        timer.broke(401_000);
        check("one that breaks right away did not work", !timer.mayOpen(535_999) && timer.mayOpen(536_000));
        timer.opened(600_000);
        timer.broke(700_000);
        check("one that held starts over", !timer.mayOpen(711_999) && timer.mayOpen(712_000));
        random[0] = 0;
        timer.refused(800_000, 300_000);
        check("comes back when the server says", !timer.mayOpen(1_099_999) && timer.mayOpen(1_100_000));
        timer.refused(800_000, 0);
        check("but not at once", !timer.mayOpen(829_999));
        timer.missing(2_000_000);
        check("leaves an older server alone", !timer.mayOpen(3_799_999) && timer.mayOpen(3_800_000));
        LiveTimer closed = new LiveTimer(() -> 0);
        closed.opened(0);
        closed.closed();
        check("closed on purpose, opened again at once", !closed.isLive(1) && closed.mayOpen(1));
    }

    private static void prices() {
        PriceNews news = new PriceNews(() -> 0.5);
        check("nothing known", news.of("bazaar") == null);
        news.heard("bazaar", 100, 0);
        check("a new version, a little later", news.of("bazaar").equals(new PriceNews.Version(100, 1_000)));
        news.heard("bazaar", 100, 5_000);
        check("the same one does not wait again", news.of("bazaar").from() == 1_000);
        news.heard("bazaar", 120, 20_000);
        news.heard("lowestbin", 7, 20_000);
        check("the next one", news.of("bazaar").number() == 120 && news.of("bazaar").from() == 21_000 && news.of("lowestbin").number() == 7);
        news.forget();
        check("forgotten", news.of("bazaar") == null && news.of("lowestbin") == null);
    }

    private static void connection() throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", PORT), 0);
        server.createContext("/v1/events", LiveTest::serve);
        server.setExecutor(Executors.newCachedThreadPool(task -> {
            Thread thread = new Thread(task);
            thread.setDaemon(true);
            return thread;
        }));
        server.start();
        LiveConnection live = connect();
        live.keep(null, true, QtServer.now());
        check("needs a login", streams.poll(200, TimeUnit.MILLISECONDS) == null);

        live.keep("one", true, QtServer.now());
        HttpExchange stream = streams.poll(5, TimeUnit.SECONDS);
        check("asks with the login, for prices too", stream != null && "/v1/events?prices=1".equals(stream.getRequestURI().toString())
                && "Bearer one".equals(stream.getRequestHeaders().getFirst("Authorization")));
        check("opens before any event", "open".equals(next()) && live.isLive(QtServer.now()));
        long sent = System.nanoTime();
        write(stream, "event: lobby\ndata: {\"players\":[\"Ben\"]}\n\n");
        check("an event arrives at once", "lobby {\"players\":[\"Ben\"]}".equals(next()) && System.nanoTime() - sent < 1_000_000_000L);
        write(stream, "event: pri");
        write(stream, "ces\ndata: {}\n");
        check("half an event is none", heard.poll(300, TimeUnit.MILLISECONDS) == null);
        write(stream, "\nevent: bad\ndata: 1\n\nevent: prices\ndata: 2\n\n");
        check("in pieces, and one the mod can't read stops nothing", "prices {}".equals(next()) && "prices 2".equals(next()));
        live.keep("one", true, QtServer.now());
        check("stays open", streams.poll(200, TimeUnit.MILLISECONDS) == null && live.isLive(QtServer.now()));

        live.keep("one", false, QtServer.now());
        HttpExchange other = streams.poll(5, TimeUnit.SECONDS);
        check("another one when prices are not wanted", other != null && "/v1/events".equals(other.getRequestURI().toString()) && "open".equals(next()));
        check("the server sees the old one end", ends(stream));
        live.keep("two", false, QtServer.now());
        HttpExchange renewed = streams.poll(5, TimeUnit.SECONDS);
        check("and after a new login", renewed != null && "Bearer two".equals(renewed.getRequestHeaders().getFirst("Authorization")) && "open".equals(next()));
        live.close();
        check("closed without a word", heard.poll(300, TimeUnit.MILLISECONDS) == null && !live.isLive(QtServer.now()) && ends(renewed));

        live.keep("two", false, QtServer.now());
        stream = streams.poll(5, TimeUnit.SECONDS);
        next();
        stream.close();
        check("notices the end", "ended".equals(next()) && !live.isLive(QtServer.now()));
        live.keep("two", false, QtServer.now());
        check("waits before it comes back", streams.poll(300, TimeUnit.MILLISECONDS) == null);
        live.keep("two", false, QtServer.now() + 13_000);
        check("then comes back", streams.poll(5, TimeUnit.SECONDS) != null && "open".equals(next()));
        live.keep("two", false, QtServer.now() + 60_000);
        check("a silent one counts as ended", "ended".equals(next()) && !live.isLive(QtServer.now()));
        //By that clock it was time to open it again, which must not mix with what follows
        live.close();
        Thread.sleep(200);
        streams.clear();
        heard.clear();

        refused(401, "login ended one", 0, "waits for the next login only");
        refused(404, null, 1_790_000, "an older server is left alone");
        refused(503, null, 290_000, "a full one says when");
        refused(500, null, 1_500, "a server with an error");
        server.stop(0);
        LiveConnection nobody = connect();
        nobody.keep("one", false, QtServer.now());
        check("no server at all", heard.poll(3, TimeUnit.SECONDS) == null && !nobody.isLive(QtServer.now()));
    }

    private static void refused(int answer, String expected, long waits, String name) throws Exception {
        status = answer;
        LiveConnection live = connect();
        live.keep("one", false, QtServer.now());
        String said = heard.poll(500, TimeUnit.MILLISECONDS);
        status = 200;
        live.keep("one", false, QtServer.now() + waits);
        boolean opened = streams.poll(300, TimeUnit.MILLISECONDS) != null;
        check(name, java.util.Objects.equals(said, expected) && opened == (waits == 0) && !(waits > 0 && live.isLive(QtServer.now())));
        live.close();
        heard.clear();
    }

    private static LiveConnection connect() {
        return new LiveConnection(new LiveConnection.Listener() {
            @Override
            public void onEvent(String name, String data) {
                if (name.equals("bad")) throw new IllegalStateException("unreadable");
                heard.add(name + " " + data);
            }

            @Override
            public void onChange(boolean open) {
                heard.add(open ? "open" : "ended");
            }

            @Override
            public void onLoginEnded(String token) {
                heard.add("login ended " + token);
            }
        });
    }

    private static void serve(HttpExchange exchange) throws IOException {
        if (status != 200) {
            if (status == 503) exchange.getResponseHeaders().set("Retry-After", "300");
            exchange.sendResponseHeaders(status, -1);
            exchange.close();
            return;
        }
        exchange.getResponseHeaders().set("Content-Type", "text/event-stream");
        exchange.sendResponseHeaders(200, 0);
        exchange.getResponseBody().flush();
        streams.add(exchange);
    }

    private static void write(HttpExchange stream, String text) throws IOException {
        stream.getResponseBody().write(text.getBytes(StandardCharsets.UTF_8));
        stream.getResponseBody().flush();
    }

    //Whether writing to it fails soon, as the other side is gone
    private static boolean ends(HttpExchange stream) throws InterruptedException {
        for (int i = 0; i < 30; i++) {
            try {
                write(stream, ":\n\n");
            } catch (IOException e) {
                return true;
            }
            Thread.sleep(50);
        }
        return false;
    }

    private static String next() throws InterruptedException {
        return heard.poll(5, TimeUnit.SECONDS);
    }

    private static void check(String name, boolean ok) {
        if (ok) {
            passed++;
        } else {
            failed++;
            System.out.println("FAILED: " + name);
        }
    }
}
