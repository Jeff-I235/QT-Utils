package com.qtutils.client.featuremanager.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * Keeps an error in one part of the mod from reaching the game. Everything the game or another part calls goes through the
 * guard of its owner. The first error stops that owner until the game restarts: from then on its guard runs nothing and gives the
 * answer that changes nothing. No game code.
 */
public final class Guard {

    private static final Queue<String> UNTOLD = new ConcurrentLinkedQueue<>();
    private static volatile BiConsumer<String, Throwable> log = (name, error) -> { };

    private final String name;
    private volatile boolean stopped;

    /**
     * Creates the guard of one part of the mod.
     *
     * @param name what the player knows it as
     */
    public Guard(String name) {
        this.name = name;
    }

    //Where errors are written, with the name of what had them
    public static void logTo(BiConsumer<String, Throwable> target) {
        log = target;
    }

    //The names of what stopped since the last call, to tell the player
    public static List<String> takeUntold() {
        List<String> names = new ArrayList<>();
        for (String next = UNTOLD.poll(); next != null; next = UNTOLD.poll()) names.add(next);
        return names;
    }

    public boolean isStopped() {
        return stopped;
    }

    //Stops the owner for an error that was already caught
    public void stop(Throwable error) {
        log.accept(name, error);
        if (stopped) return;
        stopped = true;
        UNTOLD.add(name);
    }

    //Does something, unless the owner is stopped
    public void run(Runnable action) {
        if (!stopped) attempt(action);
    }

    //Does something even if the owner is stopped, such as saving at the end
    public void attempt(Runnable action) {
        try {
            action.run();
        } catch (RuntimeException | LinkageError | StackOverflowError error) {
            stop(error);
        }
    }

    /**
     * Asks for something.
     *
     * @param otherwise the answer if the owner is stopped or has an error now
     * @param question  gives the answer
     * @return the answer
     */
    public <T> T ask(T otherwise, Supplier<? extends T> question) {
        if (stopped) return otherwise;
        try {
            return question.get();
        } catch (RuntimeException | LinkageError | StackOverflowError error) {
            stop(error);
            return otherwise;
        }
    }

    //Asks a yes or no question, no while stopped
    public boolean test(BooleanSupplier question) {
        if (stopped) return false;
        try {
            return question.getAsBoolean();
        } catch (RuntimeException | LinkageError | StackOverflowError error) {
            stop(error);
            return false;
        }
    }

    //The same consumer behind this guard, for subscribing to something shared
    public <T> Consumer<T> consumer(Consumer<? super T> consumer) {
        return value -> run(() -> consumer.accept(value));
    }

    //The same condition behind this guard, false while stopped
    public BooleanSupplier condition(BooleanSupplier condition) {
        return () -> test(condition);
    }

    //The same predicate behind this guard, false while stopped
    public <T> Predicate<T> predicate(Predicate<? super T> predicate) {
        return value -> test(() -> predicate.test(value));
    }

    //The same function behind this guard, null while stopped
    public <T, R> Function<T, R> function(Function<? super T, ? extends R> function) {
        return value -> ask(null, () -> function.apply(value));
    }
}
