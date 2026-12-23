package com.qtutils.client.features.end.boss;

import java.util.HashSet;
import java.util.Set;
import java.util.function.Function;

/**
 * The time after a kill in which loot labels are read. The game can show a drop with more than one
 * label, and labels can be sent again, so each kind of item counts once per window: the first label
 * read for it. No game code.
 *
 * @param <D> a drop
 */
public final class LootWindow<D> {

    //What was done with a label
    public enum Verdict {
        COUNTED,
        //Another label already counted for this kind of item
        REPEAT,
        //This label was counted before
        CLAIMED,
        //Not loot
        UNKNOWN,
        //It was there before the window opened
        OLD
    }

    /**
     * A label that was read.
     *
     * @param verdict what was done with it
     * @param drop    the drop, or {@code null} if it is not loot or was claimed
     */
    public record Reading<D>(Verdict verdict, D drop) {}

    private final int length;
    private final Function<String, D> parser;
    private final Function<D, Object> kind;
    //The ids of the labels already counted, kept over kills so one still lying there is not counted again
    private final Set<Integer> claimed = new HashSet<>();
    private final Set<Object> found = new HashSet<>();
    private boolean open;
    private int age;

    /**
     * Creates a closed window.
     *
     * @param length how many ticks it stays open
     * @param parser reads a label, giving {@code null} for one that is not loot
     * @param kind   what makes two drops the same kind
     */
    public LootWindow(int length, Function<String, D> parser, Function<D, Object> kind) {
        this.length = length;
        this.parser = parser;
        this.kind = kind;
    }

    //Opens it for new loot
    public void open() {
        open = true;
        age = 0;
        found.clear();
    }

    //Closes it for a change of lobby, whose labels are all new
    public void close() {
        open = false;
        claimed.clear();
    }

    public boolean isOpen() {
        return open && age < length;
    }

    /**
     * Moves on by a tick.
     *
     * @return how many ticks ago it opened
     */
    public int advance() {
        return ++age;
    }

    /**
     * Reads a label.
     *
     * @param id    the id of the entity showing it
     * @param label the label with its legacy color codes
     * @return what was done with it
     */
    public Reading<D> read(int id, String label) {
        if (claimed.contains(id)) return new Reading<>(Verdict.CLAIMED, null);
        D drop = parser.apply(label);
        if (drop == null) return new Reading<>(Verdict.UNKNOWN, null);
        if (!found.add(kind.apply(drop))) return new Reading<>(Verdict.REPEAT, drop);
        claimed.add(id);
        return new Reading<>(Verdict.COUNTED, drop);
    }
}
