package com.qtutils.client.features.lists;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Decides which keybind a key press or release sets off. One press never sets off more than one. No game code.
 */
public final class KeyPresses {

    //The keybind each held key is for
    private final Map<String, Keybind> held = new HashMap<>();

    /**
     * Takes in a key going down.
     *
     * @param binds     the list
     * @param key       the key
     * @param modifiers every modifier held
     * @return the keybind to run now, or {@code null}
     */
    public Keybind press(List<Keybind> binds, String key, int modifiers) {
        Keybind found = find(binds, key, Keybind.heldWith(key, modifiers));
        if (found == null) held.remove(key);
        else held.put(key, found);
        return found != null && found.moment == Keybind.Moment.PRESS ? found : null;
    }

    /**
     * Takes in a key coming up.
     *
     * @param key the key
     * @return the keybind to run now, or {@code null}
     */
    public Keybind release(String key) {
        Keybind found = held.remove(key);
        return found != null && found.on && found.moment == Keybind.Moment.RELEASE ? found : null;
    }

    //Modifiers the keybind does not have are fine, so a key still works while sneaking. The one with the most fitting ones wins
    private static Keybind find(List<Keybind> binds, String key, int modifiers) {
        Keybind best = null;
        for (Keybind bind : binds) {
            if (!bind.on || !bind.key.equals(key) || bind.text.isBlank()) continue;
            if ((bind.modifiers & modifiers) != bind.modifiers) continue;
            if (best == null || Integer.bitCount(bind.modifiers) > Integer.bitCount(best.modifiers)) best = bind;
        }
        return best;
    }

    /**
     * Finds another keybind on the same key.
     *
     * @param binds the list
     * @param bind  the keybind
     * @return the other one, or {@code null}
     */
    public static Keybind sameKey(List<Keybind> binds, Keybind bind) {
        if (bind.key.isEmpty()) return null;
        for (Keybind other : binds) {
            if (other != bind && other.on && other.key.equals(bind.key) && other.modifiers == bind.modifiers) return other;
        }
        return null;
    }
}
