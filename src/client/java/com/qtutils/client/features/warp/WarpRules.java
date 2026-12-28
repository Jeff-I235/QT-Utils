package com.qtutils.client.features.warp;

import com.qtutils.client.featuremanager.core.Guard;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * The warp rules features have added, asked in the order they were added. The warp code goes
 * through this and never names a feature, so a new boss with its own warp rule needs no change
 * here or in the Warp Cooldown. No game code.
 */
public final class WarpRules {

    private record Entry(Guard guard, WarpRule rule) {}

    private static final List<Entry> RULES = new CopyOnWriteArrayList<>();

    private WarpRules() {
    }

    /**
     * Adds a rule.
     *
     * @param guard the guard of whatever adds it
     * @param rule  the rule
     */
    public static void register(Guard guard, WarpRule rule) {
        RULES.add(new Entry(guard, rule));
    }

    /**
     * Takes a rule away.
     *
     * @param rule the rule
     */
    public static void unregister(WarpRule rule) {
        RULES.removeIf(entry -> entry.rule() == rule);
    }

    /**
     * Asks the rules in order whether a warp must be held back; the first to say yes decides.
     *
     * @param command the warp, with or without its slash
     * @return {@code true} to drop it instead of sending it
     */
    public static boolean holdsBack(String command) {
        for (Entry entry : RULES) {
            if (entry.guard().test(() -> entry.rule().holdsBack(command))) return true;
        }
        return false;
    }

    /**
     * Starts a watch on a warp that was just queued, from every rule that wants one.
     *
     * @return the watches, possibly none
     */
    public static List<WarpRule.QueuedWatch> watchQueued() {
        List<WarpRule.QueuedWatch> watches = new ArrayList<>();
        for (Entry entry : RULES) {
            WarpRule.QueuedWatch watch = entry.guard().ask(null, entry.rule()::watchQueued);
            if (watch != null) watches.add(() -> entry.guard().ask(null, watch::cancelReason));
        }
        return watches;
    }

    /**
     * Asks the watches whether the queued warp should be dropped.
     *
     * @param watches the watches started when it was queued
     * @return the first reason given, or {@code null} to keep the warp
     */
    public static String cancelReason(List<WarpRule.QueuedWatch> watches) {
        for (WarpRule.QueuedWatch watch : watches) {
            String reason = watch.cancelReason();
            if (reason != null) return reason;
        }
        return null;
    }
}
