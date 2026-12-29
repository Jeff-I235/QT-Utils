package com.qtutils.client.features.render;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Remembers the last skin that could be drawn for each of many heads, and gives it while a new one
 * can't be. No game code.
 *
 * @param <K> the heads
 * @param <V> the skins
 */
final class LastReady<K, V> {

    /**
     * How far a skin is.
     */
    enum State {
        //It can be drawn
        READY,
        //It will be ready soon
        LOADING,
        //There is no skin. Hypixel sends that for a moment before some skins, but it can also be a plain head
        BLANK
    }

    //A head without a skin for longer than this really has none
    static final long BLANK_MS = 500;

    private static final class Last<V> {
        private V value;
        private long at;
    }

    private final Map<K, Last<V>> heads;

    private LastReady(Map<K, Last<V>> heads) {
        this.heads = heads;
    }

    /**
     * Creates it on a map, which decides how heads are told apart and how long they are kept.
     *
     * @param map an empty map
     * @param <K> the heads
     * @param <V> the skins
     * @return the new object
     */
    @SuppressWarnings("unchecked")
    static <K, V> LastReady<K, V> on(Map<K, ?> map) {
        return new LastReady<>((Map<K, Last<V>>) map);
    }

    //A map that keeps only the ones used most recently
    static <K, V> Map<K, V> recent(int size) {
        return new LinkedHashMap<>(16, 0.75f, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<K, V> eldest) {
                return size() > size;
            }
        };
    }

    /**
     * Returns the skin to draw.
     *
     * @param head   the head
     * @param wanted its skin now, may be {@code null}
     * @param state  how far that is
     * @param now    the time in milliseconds
     * @return {@code wanted}, or the last ready one in its place
     */
    V choose(K head, V wanted, State state, long now) {
        Last<V> last = heads.get(head);
        if (state == State.READY) {
            if (last == null) heads.put(head, last = new Last<>());
            last.value = wanted;
            last.at = now;
            return wanted;
        }
        if (last == null) return wanted;
        if (state == State.BLANK) return now - last.at < BLANK_MS ? last.value : wanted;
        last.at = now;
        return last.value;
    }

    void clear() {
        heads.clear();
    }
}
