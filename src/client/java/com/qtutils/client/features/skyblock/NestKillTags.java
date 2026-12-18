package com.qtutils.client.features.skyblock;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Tells which mobs the player killed from the health name tags above the mobs. A mob's tag shows
 * zero health when it dies, and the kill ding of the player's own kill sounds within a few
 * milliseconds of it, so each ding can be paired with the tag of the mob that just died. Other
 * players' kills also show zero-health tags, but they make no ding for this player, so they are left
 * unpaired. Mob bodies in their death animation are used the same way, and first: they tell the
 * kind of mob even when its tag is too far away to have loaded, and a tag that died with the body
 * then tells which Enderman it was. It has no game code: it is given the tags' text, the bodies'
 * entity types and the ding times.
 */
final class NestKillTags {

    /** How far apart in time a ding and a death tag can be and still belong together, in ms. */
    private static final long PAIR_WINDOW_MS = 120L;
    /** A ding is paired once it is this old, so that the tag of the same kill has arrived. */
    private static final long SETTLE_MS = 200L;
    /** Each metre away counts like this many milliseconds when choosing between tags. */
    private static final double DISTANCE_WEIGHT = 10;
    private static final long MEMORY_MS = 30_000L;
    //A tag floats above its mob, so its distance differs a little from the body's
    private static final double TAG_DISTANCE_SLACK = 3.0;
    private static final String SPECIAL_NAME = "Special Zealot";
    private static final Pattern TAG = Pattern.compile(
            "\\[Lv(\\d+)\\]\\s+(.+?)\\s+([0-9,]+)/([0-9,]+)\\s*❤");

    /**
     * What a health name tag says.
     *
     * @param level the mob's level
     * @param name  the mob's name without symbols
     * @param dead  {@code true} if its health is zero
     */
    record Reading(int level, String name, boolean dead) {
    }

    /**
     * A mob seen dying.
     *
     * @param id       the entity number
     * @param time     when its tag first showed zero health
     * @param distance how far it was from the player
     * @param mob      what it was, {@code null} if not a mob of the Nest solver
     */
    private record Death(int id, long time, double distance, ZealotNestSolver.Mob mob, boolean special) {
    }

    /** A kill ding and the mob it was paired with. */
    private static final class Ding {
        private final long time;
        private ZealotNestSolver.Mob mob;
        private boolean paired;
        private boolean settled;

        private Ding(long time) {
            this.time = time;
        }
    }

    private final List<Death> deaths = new ArrayList<>();
    //Mob bodies seen dying; these cover far kills whose name tags never loaded
    private final List<Death> bodies = new ArrayList<>();
    private final List<Integer> knownDead = new ArrayList<>();
    private final List<Integer> knownBodies = new ArrayList<>();
    private int specialKills;
    private final List<Ding> dings = new ArrayList<>();
    private final List<Integer> usedIds = new ArrayList<>();

    /** Creates an empty set of tags. */
    NestKillTags() {
    }

    /** Forgets everything. */
    void reset() {
        deaths.clear();
        bodies.clear();
        knownBodies.clear();
        knownDead.clear();
        dings.clear();
        usedIds.clear();
        specialKills = 0;
    }

    /**
     * Reads a health name tag.
     *
     * @param text the tag text without formatting
     * @return what it says, or {@code null} if it is not a health tag
     */
    static Reading read(String text) {
        Matcher matcher = TAG.matcher(text);
        if (!matcher.find()) return null;
        int level = Integer.parseInt(matcher.group(1));
        String name = matcher.group(2).replaceAll("[^\\x20-\\x7e]", "").trim();
        boolean dead = matcher.group(3).replace(",", "").equals("0");
        return new Reading(level, name, dead);
    }

    /**
     * Works out which Nest solver mob a tag belongs to.
     *
     * @param reading the tag
     * @return the mob, or {@code null} if it is another kind
     */
    static ZealotNestSolver.Mob mobOf(Reading reading) {
        String name = reading.name();
        int level = reading.level();
        if (name.equals("Zealot") && level == 73) return ZealotNestSolver.Mob.ZEALOT;
        if (name.equals("Seer") && level == 55) return ZealotNestSolver.Mob.SEER;
        if (name.equals("Obsidian Defender") && level == 44) return ZealotNestSolver.Mob.DEFENDER;
        if (name.equals("Endermite")) {
            if (level == 37) return ZealotNestSolver.Mob.ENDERMITE_37;
            if (level == 34) return ZealotNestSolver.Mob.ENDERMITE_34;
        }
        if (name.equals("Enderman")) {
            if (level == 59) return ZealotNestSolver.Mob.ENDERMAN_59;
            if (level == 51) return ZealotNestSolver.Mob.ENDERMAN_51;
            if (level == 45) return ZealotNestSolver.Mob.ENDERMAN_45;
        }
        return null;
    }

    /**
     * Notes a tag seen. Only the first time a mob shows zero health counts as its death.
     *
     * @param now      the current time
     * @param id       the entity number
     * @param distance how far the mob is from the player
     * @param text     the tag text without formatting
     */
    void onTag(long now, int id, double distance, String text) {
        Reading reading = read(text);
        if (reading == null || !reading.dead()) return;
        if (knownDead.contains(id)) return;
        knownDead.add(id);
        while (knownDead.size() > 400) knownDead.remove(0);
        deaths.add(new Death(id, now, distance, mobOf(reading), reading.name().equals(SPECIAL_NAME)));
    }

    /**
     * Notes a mob body that started its death animation. Its entity type tells the mob kind, though
     * not which Enderman: a tag of the same death, when one loaded, tells that.
     *
     * @param now      the current time
     * @param id       the entity number
     * @param distance how far the mob is from the player
     * @param type     the entity type, such as {@code minecraft:enderman}
     */
    void onDeath(long now, int id, double distance, String type) {
        ZealotNestSolver.Mob mob = mobOfType(type);
        if (mob == null) return;
        //A body stays in its death animation for about a second; only the first sight counts
        if (knownBodies.contains(id)) return;
        knownBodies.add(id);
        while (knownBodies.size() > 400) knownBodies.remove(0);
        bodies.add(new Death(id, now, distance, mob, false));
    }

    /**
     * Tells which solver mob an entity type is, taking the common mob of the kind.
     *
     * @param type the entity type
     * @return the mob, or {@code null} if no Nest mob has this type
     */
    static ZealotNestSolver.Mob mobOfType(String type) {
        return switch (type) {
            case "minecraft:enderman" -> ZealotNestSolver.Mob.ZEALOT;
            case "minecraft:skeleton" -> ZealotNestSolver.Mob.SEER;
            case "minecraft:wither_skeleton" -> ZealotNestSolver.Mob.DEFENDER;
            case "minecraft:endermite" -> ZealotNestSolver.Mob.ENDERMITE_37;
            default -> null;
        };
    }

    /**
     * Notes a kill ding.
     *
     * @param now the current time
     */
    void onDing(long now) {
        dings.add(new Ding(now));
    }

    /**
     * Counts the mobs the dings in a period were paired with.
     *
     * @param from the start of the period, exclusive
     * @param to   the end of the period, inclusive
     * @param now  the current time
     * @return how many of each kind, indexed by the solver mob's ordinal, followed by the number of
     *         dings with no mob and then the number of dings counted
     */
    int[] kindsIn(long from, long to, long now) {
        pair(now);
        int kinds = ZealotNestSolver.Mob.values().length;
        int[] counts = new int[kinds + 2];
        for (Ding ding : dings) {
            if (ding.time <= from || ding.time > to) continue;
            counts[kinds + 1]++;
            if (!ding.settled || !ding.paired || ding.mob == null) {
                counts[kinds]++;
                continue;
            }
            counts[ding.mob.ordinal()]++;
        }
        return counts;
    }

    /**
     * Pairs every settled ding with the closest unused death.
     *
     * @param now the current time
     */
    private void pair(long now) {
        for (Ding ding : dings) {
            if (ding.settled || now - ding.time < SETTLE_MS) continue;
            ding.settled = true;
            Death body = closest(bodies, ding.time);
            if (body != null) {
                bodies.remove(body);
                ding.paired = true;
                ding.mob = refine(body);
                if (specialTagWith(body)) specialKills++;
                continue;
            }
            Death best = null;
            double bestScore = Double.MAX_VALUE;
            for (Death death : deaths) {
                long apart = Math.abs(death.time() - ding.time);
                if (apart > PAIR_WINDOW_MS || isTaken(death)) continue;
                double score = apart + death.distance() * DISTANCE_WEIGHT;
                if (score < bestScore) {
                    bestScore = score;
                    best = death;
                }
            }
            if (best == null) continue;
            ding.paired = true;
            ding.mob = best.mob();
            usedIds.add(best.id());
            if (best.special()) specialKills++;
        }
        dings.removeIf(ding -> now - ding.time > MEMORY_MS);
        deaths.removeIf(death -> now - death.time() > MEMORY_MS);
        bodies.removeIf(death -> now - death.time() > MEMORY_MS);
        usedIds.removeIf(id -> deaths.stream().noneMatch(death -> death.id() == id));
    }

    /**
     * Finds the body death closest to a ding, counting distance like time.
     *
     * @param list the deaths
     * @param time the ding time
     * @return the closest death in the window, or {@code null}
     */
    private static Death closest(List<Death> list, long time) {
        Death best = null;
        double bestScore = Double.MAX_VALUE;
        for (Death death : list) {
            long apart = Math.abs(death.time() - time);
            if (apart > PAIR_WINDOW_MS) continue;
            double score = apart + death.distance() * DISTANCE_WEIGHT;
            if (score < bestScore) {
                bestScore = score;
                best = death;
            }
        }
        return best;
    }

    /**
     * Tells which Enderman or Endermite a body was from a tag that died with it: the closest unused
     * tag of the same kind, at about the same time and distance.
     *
     * @param body the body death
     * @return the refined mob, or the body's own if no tag matches
     */
    private ZealotNestSolver.Mob refine(Death body) {
        Death match = null;
        double bestScore = Double.MAX_VALUE;
        for (Death death : deaths) {
            if (death.mob() == null || isTaken(death)) continue;
            if (death.mob().isEnderman() != body.mob().isEnderman()) continue;
            if (mobOfKind(death.mob()) != body.mob()) continue;
            long apart = Math.abs(death.time() - body.time());
            double away = Math.abs(death.distance() - body.distance());
            if (apart > PAIR_WINDOW_MS || away > TAG_DISTANCE_SLACK) continue;
            double score = apart + away * DISTANCE_WEIGHT;
            if (score < bestScore) {
                bestScore = score;
                match = death;
            }
        }
        if (match == null) return body.mob();
        usedIds.add(match.id());
        return match.mob();
    }

    /**
     * Returns the common mob of a mob's kind, as an entity type would tell it.
     *
     * @param mob the mob
     * @return the Zealot for any Enderman, Endermite 37 for any Endermite, else the mob itself
     */
    private static ZealotNestSolver.Mob mobOfKind(ZealotNestSolver.Mob mob) {
        if (mob.isEnderman()) return ZealotNestSolver.Mob.ZEALOT;
        if (mob == ZealotNestSolver.Mob.ENDERMITE_34) return ZealotNestSolver.Mob.ENDERMITE_37;
        return mob;
    }

    /**
     * Tells whether a death has already been paired.
     *
     * @param death the death
     * @return {@code true} if a ding took it
     */
    /**
     * Tells whether a Special Zealot's tag died with a body, at about the same time and distance,
     * and takes the tag.
     *
     * @param body the body death
     * @return {@code true} if the body was a Special Zealot
     */
    private boolean specialTagWith(Death body) {
        for (Death death : deaths) {
            if (!death.special() || isTaken(death)) continue;
            if (Math.abs(death.time() - body.time()) > PAIR_WINDOW_MS) continue;
            if (Math.abs(death.distance() - body.distance()) > TAG_DISTANCE_SLACK) continue;
            usedIds.add(death.id());
            return true;
        }
        return false;
    }

    /**
     * Returns how many Special Zealots were paired with the player's kill dings. Hypixel's pity
     * widget leaves these kills out, though the Bestiary counts them.
     *
     * @return the Special Zealot kills since the last reset
     */
    int specialKills() {
        return specialKills;
    }

    private boolean isTaken(Death death) {
        return usedIds.contains(death.id());
    }
}
