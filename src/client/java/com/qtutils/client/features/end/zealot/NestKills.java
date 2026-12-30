package com.qtutils.client.features.end.zealot;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Tells which mobs the player killed in Dragon's Nest and the Bruiser Hideout. The kill ding of the player's own kill sounds
 * within a few milliseconds of the mob's death, so each ding is paired with the mob that died then,
 * the nearer one if there are several. Other players' kills make no ding for this player, so they are
 * left unpaired. No game code: it is given the deaths and the ding times.
 */
final class NestKills {

    //How far apart in time a ding and a death can be and still belong together, in ms
    private static final long PAIR_WINDOW_MS = 120L;
    //A ding with no death this long after it had none, in ms
    private static final long GIVE_UP_MS = 200L;
    //Each block away counts like this many milliseconds when choosing between deaths
    private static final double DISTANCE_WEIGHT = 10;
    private static final long MEMORY_MS = 30_000L;
    private static final int MOST_KNOWN = 400;

    private record Death(long time, double distance, ZealotNestSolver.Mob mob, double maxHealth,
                         boolean special) {
    }

    //A kill ding and the death it was paired with
    private static final class Ding {
        private final long time;
        private Death death;
        private boolean settled;
        //Counted as a runic mob, or covered by a Runecrafting message
        private boolean runicDone;

        private Ding(long time) {
            this.time = time;
        }
    }

    private final List<Death> deaths = new ArrayList<>();
    private final List<Ding> dings = new ArrayList<>();
    private final Set<Integer> known = new LinkedHashSet<>();
    private int specialKills;

    //Creates one with nothing seen
    NestKills() {
    }

    //Forgets everything
    void reset() {
        deaths.clear();
        dings.clear();
        known.clear();
        specialKills = 0;
    }

    /**
     * Notes a mob in its death animation, which lasts about a second. Only the first sight counts.
     *
     * @param now       the current time
     * @param id        the entity id
     * @param distance  how far the mob is from the player
     * @param mob       what it was, {@code null} if not a mob of the Nest
     * @param maxHealth its maximum health, {@code 0} if not known
     * @param special   whether it was a Special Zealot
     */
    void onDeath(long now, int id, double distance, ZealotNestSolver.Mob mob, double maxHealth, boolean special) {
        if (mob == null && !ZealotKind.isBruiserHealth(maxHealth)) return;
        if (!known.add(id)) return;
        if (known.size() > MOST_KNOWN) known.remove(known.iterator().next());
        deaths.add(new Death(now, distance, mob, maxHealth, special));
    }

    //Notes a kill ding
    void onDing(long now) {
        dings.add(new Ding(now));
    }

    /**
     * Counts the mobs of the Nest the dings in a period were paired with.
     *
     * @param from the start of the period, exclusive
     * @param to   the end of the period, inclusive
     * @param now  the current time
     * @return how many of each mob, by its ordinal
     */
    int[] killsIn(long from, long to, long now) {
        pair(now);
        int[] counts = new int[ZealotNestSolver.Mob.values().length];
        for (Ding ding : dings) {
            if (ding.death == null || ding.death.mob() == null) continue;
            if (ding.time > from && ding.time <= to) counts[ding.death.mob().ordinal()]++;
        }
        return counts;
    }

    /**
     * Counts the Bruisers that gave Combat XP, so not the runic ones.
     *
     * @param from the start of the period, exclusive
     * @param now  the current time
     * @return how many the dings since then were paired with
     */
    int bruisersSince(long from, long now) {
        pair(now);
        int count = 0;
        for (Ding ding : dings) {
            if (ding.death == null || ding.time <= from) continue;
            double health = ding.death.maxHealth();
            if (ZealotKind.isBruiserHealth(health) && !ZealotKind.isRunicZealotHealth(health)) count++;
        }
        return count;
    }

    /**
     * Counts the runic Zealots and Bruisers no Runecrafting message came for. Each is counted once.
     *
     * @param until the latest kill to count
     * @param now   the current time
     * @return how many
     */
    int takeRunic(long until, long now) {
        //Newer dings wait, as the death that belongs to one can still show
        pair(until, now);
        int count = 0;
        for (Ding ding : dings) {
            if (ding.runicDone || ding.death == null || ding.time > until) continue;
            ding.runicDone = true;
            if (ZealotKind.isRunicZealotHealth(ding.death.maxHealth())) count++;
        }
        return count;
    }

    //Notes a Runecrafting message, whose total covers every runic mob killed so far
    void onRunicMessage() {
        for (Ding ding : dings) ding.runicDone = true;
    }

    /**
     * Returns how many Special Zealots the player killed. Hypixel's pity widget leaves these kills
     * out, though the Bestiary counts them.
     *
     * @return the Special Zealot kills since the last reset
     */
    int specialKills() {
        return specialKills;
    }

    private void pair(long now) {
        pair(now, now);
    }

    private void pair(long until, long now) {
        for (Ding ding : dings) {
            if (ding.settled || ding.time > until) continue;
            ding.death = closest(ding.time);
            ding.settled = ding.death != null || now - ding.time >= GIVE_UP_MS;
            if (ding.death == null) continue;
            deaths.remove(ding.death);
            if (ding.death.special()) specialKills++;
        }
        dings.removeIf(ding -> now - ding.time > MEMORY_MS);
        deaths.removeIf(death -> now - death.time() > MEMORY_MS);
    }

    private Death closest(long time) {
        Death best = null;
        double bestScore = Double.MAX_VALUE;
        for (Death death : deaths) {
            long apart = Math.abs(death.time() - time);
            if (apart > PAIR_WINDOW_MS) continue;
            double score = apart + death.distance() * DISTANCE_WEIGHT;
            if (score >= bestScore) continue;
            bestScore = score;
            best = death;
        }
        return best;
    }
}
