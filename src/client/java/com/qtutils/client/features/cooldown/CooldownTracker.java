package com.qtutils.client.features.cooldown;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Keeps which abilities are cooling down. A cooldown starts with the click, because the server says
 * nothing when an ability works. What it says when one does not work puts the cooldown right.
 */
public final class CooldownTracker {

    /**
     * A running cooldown.
     *
     * @param label the ability's name, or the item's if it has none
     * @param start when it started, in milliseconds
     * @param end   when it is over
     */
    public record Running(String label, long start, long end) {

        //The time left, in milliseconds
        public long left(long now) {
            return Math.max(0, end - now);
        }

        //How much of the cooldown is left, from 1 to 0
        public double share(long now) {
            return end <= start ? 0 : Math.min(1, (double) left(now) / (end - start));
        }
    }

    private record Click(String key, String label, long millis, long at, boolean started) {}

    //How long after a click the server's answer still belongs to it
    private static final long ANSWER_MILLIS = 1500;
    private static final long MILLIS_PER_SECOND = 1000;
    private static final long SECONDS_PER_MINUTE = 60;
    private static final long MILLIS_PER_TENTH = 100;
    //Below 10 seconds, tenths are shown
    private static final long MOST_TENTHS = 99;
    //The server names whole seconds, rounded up, so half a second either way is no difference
    private static final long ROUNDING = 500;

    private final Map<String, Running> running = new HashMap<>();
    private Click lastClick;

    //Forgets every cooldown, as for a new lobby
    public void reset() {
        running.clear();
        lastClick = null;
    }

    /**
     * Starts the cooldown of the ability a click uses, unless it is still cooling down.
     *
     * @param itemId    the item's SkyBlock id
     * @param itemName  the item's name
     * @param abilities the item's abilities
     * @param button    the button clicked
     * @param sneaking  whether the player sneaks
     * @param now       the time in milliseconds
     */
    public void click(String itemId, String itemName, List<ItemAbility> abilities, ItemAbility.Button button,
                      boolean sneaking, long now) {
        ItemAbility ability = used(abilities, button, sneaking);
        if (ability == null) return;
        String key = ability.key(itemId);
        String label = ability.name().isEmpty() ? itemName : ability.name();
        boolean ready = get(key, now) == null;
        if (ready) running.put(key, new Running(label, now, now + ability.millis()));
        lastClick = new Click(key, label, ability.millis(), now, ready);
    }

    //The ability did not go off for lack of mana, so it is not cooling down
    public void notEnoughMana(long now) {
        if (lastClick == null || !lastClick.started() || now - lastClick.at() > ANSWER_MILLIS) return;
        running.remove(lastClick.key());
        lastClick = null;
    }

    /**
     * Takes the server's word for how long the ability just clicked still needs.
     *
     * @param seconds the seconds it named
     * @param now     the time in milliseconds
     */
    public void stillCooling(int seconds, long now) {
        if (lastClick == null || now - lastClick.at() > ANSWER_MILLIS) return;
        long most = seconds * MILLIS_PER_SECOND;
        Running known = get(lastClick.key(), now);
        long left = known == null ? 0 : known.left(now);
        if (left >= most - MILLIS_PER_SECOND - ROUNDING && left <= most + ROUNDING && left > 0) return;
        left = Math.max(ROUNDING, most - ROUNDING);
        long end = now + left;
        running.put(lastClick.key(), new Running(lastClick.label(), end - Math.max(left, lastClick.millis()), end));
    }

    /**
     * Finds the longest cooldown an item still has.
     *
     * @param itemId    the item's SkyBlock id
     * @param abilities the item's abilities
     * @param now       the time in milliseconds
     * @return the cooldown, or {@code null} if the item is ready
     */
    public Running longest(String itemId, List<ItemAbility> abilities, long now) {
        Running longest = null;
        for (ItemAbility ability : abilities) {
            Running one = get(ability.key(itemId), now);
            if (one != null && (longest == null || one.end() > longest.end())) longest = one;
        }
        return longest;
    }

    //Every running cooldown, the one that is over first on top
    public List<Running> all(long now) {
        if (running.isEmpty()) return List.of();
        running.values().removeIf(one -> one.end() <= now);
        return running.values().stream().sorted(Comparator.comparingLong(Running::end)).toList();
    }

    //Whether any might be running, to skip looking at items when none is
    public boolean isIdle() {
        return running.isEmpty();
    }

    //The time left in seconds, such as "65s", "12s" or "3.4s". Rounded up, so it never says 0 too early
    public static String shortText(long millis) {
        long tenths = roundUp(millis, MILLIS_PER_TENTH);
        if (tenths <= MOST_TENTHS) return tenths / 10 + "." + tenths % 10 + "s";
        return roundUp(millis, MILLIS_PER_SECOND) + "s";
    }

    //The same with minutes from 60 seconds on, such as "1m 5s"
    public static String text(long millis) {
        long seconds = roundUp(millis, MILLIS_PER_SECOND);
        if (seconds < SECONDS_PER_MINUTE) return shortText(millis);
        return seconds / SECONDS_PER_MINUTE + "m " + seconds % SECONDS_PER_MINUTE + "s";
    }

    private static long roundUp(long millis, long unit) {
        return (millis + unit - 1) / unit;
    }

    private Running get(String key, long now) {
        Running one = running.get(key);
        if (one == null || one.end() > now) return one;
        running.remove(key);
        return null;
    }

    //While sneaking, an ability made for it goes first
    private static ItemAbility used(List<ItemAbility> abilities, ItemAbility.Button button, boolean sneaking) {
        ItemAbility plain = null;
        for (ItemAbility ability : abilities) {
            if (ability.button() != button) continue;
            if (ability.sneaking()) {
                if (sneaking) return ability;
            } else if (plain == null) {
                plain = ability;
            }
        }
        return plain;
    }
}
