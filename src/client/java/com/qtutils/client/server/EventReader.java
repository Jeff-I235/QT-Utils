package com.qtutils.client.server;

import java.util.function.BiConsumer;

/**
 * Puts the lines of a Server-Sent Events stream together into events. No game code.
 */
public final class EventReader {

    private static final String EVENT = "event:";
    private static final String DATA = "data:";

    private final BiConsumer<String, String> events;
    private String name = "";
    private final StringBuilder data = new StringBuilder();

    /**
     * Creates the reader.
     *
     * @param events gets the name and the data of each event
     */
    public EventReader(BiConsumer<String, String> events) {
        this.events = events;
    }

    //Takes in the next line, without its line break. An empty one ends an event
    public void line(String line) {
        if (line.isEmpty()) {
            String finished = data.toString();
            String of = name;
            name = "";
            data.setLength(0);
            if (!finished.isEmpty()) events.accept(of, finished);
        } else if (line.startsWith(EVENT)) {
            name = line.substring(EVENT.length()).strip();
        } else if (line.startsWith(DATA)) {
            if (!data.isEmpty()) data.append('\n');
            data.append(line.substring(DATA.length()).strip());
        }
        //Anything else, such as the server's sign of life, means nothing
    }
}
