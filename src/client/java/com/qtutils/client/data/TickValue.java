package com.qtutils.client.data;

import java.util.function.Supplier;

//A value read at most once per tick, and only when something asks for it. No game code.
public final class TickValue<T> {

    private final Supplier<T> reader;
    private T value;
    private boolean read;

    /**
     * Creates the value.
     *
     * @param reader how to read it
     */
    public TickValue(Supplier<T> reader) {
        this.reader = reader;
    }

    /**
     * Returns the value, reading it if nothing has asked since it last expired.
     *
     * @return the value
     */
    public T get() {
        if (!read) {
            value = reader.get();
            read = true;
        }
        return value;
    }

    //Forgets the value, so the next request reads it again
    public void expire() {
        value = null;
        read = false;
    }
}
