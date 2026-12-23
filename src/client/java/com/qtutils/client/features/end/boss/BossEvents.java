package com.qtutils.client.features.end.boss;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.LongConsumer;
import java.util.function.Supplier;

/**
 * Tells everything that subscribed when a golem or a dragon dies, with what the leaderboard said,
 * and how long a golem took to spawn. It reads the leaderboards itself, so kills are announced
 * whichever features are on. No game code.
 */
public final class BossEvents {

    //The bosses that have a leaderboard
    public enum Boss { GOLEM, DRAGON }

    /**
     * How a fight went, from whatever timed it.
     *
     * @param elapsedMillis how long it took
     * @param timed         whether it was timed at all
     * @param fromSpawn     whether the time starts at the spawn rather than when the player arrived
     * @param x             where the boss died, or {@code NaN} if that is not known
     * @param y             where the boss died
     * @param z             where the boss died
     */
    public record Fight(long elapsedMillis, boolean timed, boolean fromSpawn, double x, double y, double z) {

        //Whether the place of death is known
        public boolean hasPlace() {
            return !Double.isNaN(x) && !Double.isNaN(y) && !Double.isNaN(z);
        }
    }

    /**
     * A boss's death.
     *
     * @param result what the leaderboard said
     * @param fight  how the fight went, or {@code null} if nothing was following it
     */
    public record Death(BossLeaderboardReader.Result result, Fight fight) {}

    private final Map<Boss, BossLeaderboardReader> readers = new EnumMap<>(Boss.class);
    private final Map<Boss, Supplier<Fight>> timers = new EnumMap<>(Boss.class);
    private final Map<Boss, List<Consumer<Death>>> deathListeners = new EnumMap<>(Boss.class);
    private final List<LongConsumer> spawnListeners = new ArrayList<>();

    public BossEvents() {
        readers.put(Boss.GOLEM, new BossLeaderboardReader());
        readers.put(Boss.DRAGON, BossLeaderboardReader.forDragons());
        for (Boss boss : Boss.values()) deathListeners.put(boss, new ArrayList<>());
    }

    //Subscribes to a boss's deaths, told in the order of subscribing
    public void onDeath(Boss boss, Consumer<Death> listener) {
        deathListeners.get(boss).add(listener);
    }

    /**
     * Sets what follows a boss's fights. It is asked at each death, before anything is told of it.
     *
     * @param boss  the boss
     * @param timer gives the fight that just ended, or {@code null} while it is not following
     */
    public void timeWith(Boss boss, Supplier<Fight> timer) {
        timers.put(boss, timer);
    }

    //Subscribes to how long each golem took from stage 4 to stage 5, in milliseconds
    public void onGolemSpawnWait(LongConsumer listener) {
        spawnListeners.add(listener);
    }

    //Announces how long a golem took from stage 4 to stage 5
    public void golemSpawnWaited(long millis) {
        for (LongConsumer listener : spawnListeners) listener.accept(millis);
    }

    //Whether a boss's leaderboard has been opened and not closed yet
    public boolean isReading(Boss boss) {
        return readers.get(boss).isReading();
    }

    //Reads a chat message
    public void onChat(String text) {
        for (String line : text.split("\n")) {
            for (Boss boss : Boss.values()) {
                BossLeaderboardReader.Result result = readers.get(boss).accept(line);
                if (result != null) announce(boss, result);
            }
        }
    }

    //Forgets a leaderboard that was being read, for a change of lobby
    public void reset() {
        for (BossLeaderboardReader reader : readers.values()) reader.reset();
    }

    private void announce(Boss boss, BossLeaderboardReader.Result result) {
        Supplier<Fight> timer = timers.get(boss);
        Death death = new Death(result, timer == null ? null : timer.get());
        for (Consumer<Death> listener : deathListeners.get(boss)) listener.accept(death);
    }
}
