package com.qtutils.client.features.highlight;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Function;

/**
 * The rules that decide what is highlighted. A feature adds a rule that answers, for a thing,
 * how to highlight it or {@code null} for not at all. The first rule that wants a thing wins, so
 * features never need to know about each other.
 *
 * @param <T> the kind of thing that is highlighted
 */
public final class HighlightRegistry<T> {

    private final List<Function<T, HighlightStyle>> rules = new CopyOnWriteArrayList<>();

    /**
     * Adds a rule.
     *
     * @param rule gives the style of a thing, or {@code null} to leave it alone
     */
    public void register(Function<T, HighlightStyle> rule) {
        if (rule != null) rules.add(rule);
    }

    /**
     * Removes a rule.
     *
     * @param rule the rule that was added
     */
    public void unregister(Function<T, HighlightStyle> rule) {
        rules.remove(rule);
    }

    /**
     * Tells whether no rule exists, so a caller can skip looking at every thing.
     *
     * @return {@code true} if there are no rules
     */
    public boolean isEmpty() {
        return rules.isEmpty();
    }

    /**
     * Finds how a thing is highlighted.
     *
     * @param thing the thing
     * @return the style of the first rule that wants it, or {@code null} if none does
     */
    public HighlightStyle styleFor(T thing) {
        for (Function<T, HighlightStyle> rule : rules) {
            HighlightStyle style = rule.apply(thing);
            if (style != null && style.active()) return style;
        }
        return null;
    }
}
