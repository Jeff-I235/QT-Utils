package com.qtutils.client.visibility;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;

/**
 * Rules for what to leave out, each for one type of thing. Which rules are on is only looked at in
 * {@link #refresh}, once a tick, and a thing is only checked against the rules for its own type, so
 * asking about something no rule is for costs next to nothing. No game code.
 *
 * @param <E> what the rules are about
 */
public final class HideRules<E> {

    private record Rule<E>(Class<?> type, BooleanSupplier on, Predicate<E> hides) {}

    //The rules that are on, and the ones among them for each class asked about so far
    private record Active<E>(List<Rule<E>> rules, Map<Class<?>, List<Rule<E>>> byClass) {}

    private final List<Rule<E>> rules = new ArrayList<>();
    private volatile Active<E> active = new Active<>(List.of(), Map.of());

    /**
     * Adds a rule.
     *
     * @param type  the type it is for, with everything that extends it
     * @param on    whether it applies at the moment
     * @param hides whether it hides this one
     */
    public <T extends E> void add(Class<T> type, BooleanSupplier on, Predicate<? super T> hides) {
        rules.add(new Rule<>(type, on, thing -> hides.test(type.cast(thing))));
    }

    //Looks at which rules are on
    public void refresh() {
        List<Rule<E>> on = new ArrayList<>();
        for (Rule<E> rule : rules) {
            if (rule.on().getAsBoolean()) on.add(rule);
        }
        if (!on.equals(active.rules())) active = new Active<>(on, new ConcurrentHashMap<>());
    }

    /**
     * Asks whether something is left out.
     *
     * @param thing what to ask about
     * @return {@code true} if a rule that is on hides it
     */
    public boolean hides(E thing) {
        Active<E> now = active;
        if (now.rules().isEmpty()) return false;
        List<Rule<E>> matching = now.byClass().get(thing.getClass());
        if (matching == null) {
            matching = now.rules().stream().filter(rule -> rule.type().isInstance(thing)).toList();
            now.byClass().put(thing.getClass(), matching);
        }
        for (Rule<E> rule : matching) {
            if (rule.hides().test(thing)) return true;
        }
        return false;
    }
}
