package com.qtutils.client.rules;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BooleanSupplier;
import java.util.function.Function;

/**
 * Rules that each answer something about one type of thing, such as whether to hide it or how to
 * highlight it. Which rules are on is only looked at in {@link #refresh}, once a tick, and a thing
 * is only shown to the rules for its own type, so asking about something no rule is for costs next
 * to nothing. No game code.
 *
 * @param <E> what the rules are about
 * @param <A> what a rule answers
 */
public final class TypeRules<E, A> {

    private record Rule<E, A>(Class<?> type, BooleanSupplier on, Function<E, A> answer) {}

    //The rules that are on, and the ones among them for each class asked about so far
    private record Active<E, A>(List<Rule<E, A>> rules, Map<Class<?>, List<Rule<E, A>>> byClass) {}

    private final List<Rule<E, A>> rules = new ArrayList<>();
    private volatile Active<E, A> active = new Active<>(List.of(), Map.of());

    /**
     * Adds a rule.
     *
     * @param type   the type it is for, with everything that extends it
     * @param on     whether it applies at the moment
     * @param answer gives the rule's answer, or {@code null} to leave this one to the other rules
     */
    public <T extends E> void add(Class<T> type, BooleanSupplier on, Function<? super T, ? extends A> answer) {
        rules.add(new Rule<>(type, on, thing -> answer.apply(type.cast(thing))));
    }

    //Looks at which rules are on
    public void refresh() {
        List<Rule<E, A>> on = new ArrayList<>();
        for (Rule<E, A> rule : rules) {
            if (rule.on().getAsBoolean()) on.add(rule);
        }
        if (!on.equals(active.rules())) active = new Active<>(on, new ConcurrentHashMap<>());
    }

    //Whether no rule is on, so there is no need to ask about anything
    public boolean isIdle() {
        return active.rules().isEmpty();
    }

    /**
     * Asks the rules about something.
     *
     * @param thing what to ask about
     * @return the answer of the first rule that has one, or {@code null}
     */
    public A answerFor(E thing) {
        Active<E, A> now = active;
        if (now.rules().isEmpty()) return null;
        List<Rule<E, A>> matching = now.byClass().get(thing.getClass());
        if (matching == null) {
            matching = now.rules().stream().filter(rule -> rule.type().isInstance(thing)).toList();
            now.byClass().put(thing.getClass(), matching);
        }
        for (Rule<E, A> rule : matching) {
            A answer = rule.answer().apply(thing);
            if (answer != null) return answer;
        }
        return null;
    }

    /**
     * Asks the rules about many things at once, for answers that hold until the next tick.
     *
     * @param things what to ask about
     * @return the ones a rule has an answer for, with that answer
     */
    public Map<E, A> answersFor(Iterable<? extends E> things) {
        if (isIdle()) return Map.of();
        Map<E, A> answers = new IdentityHashMap<>();
        for (E thing : things) {
            A answer = answerFor(thing);
            if (answer != null) answers.put(thing, answer);
        }
        return answers;
    }
}
