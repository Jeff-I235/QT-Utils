package com.qtutils.client.data;

import java.util.HashMap;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Works out whose the extra arrows of a shot are. For a shot of several arrows Hypixel names the
 * shooter of the first one only. The rest appear just after it, at the same spot across the ground
 * and at the same height or half a block lower, which is what ties them to it.
 */
public final class ArrowVolleys {

    //Whose arrow it is
    public enum Owner { YOU, OTHER, MOB }

    //How long after a named arrow the rest of its shot can still appear
    static final long WINDOW_MS = 1000;
    //How far below the named arrow the rest can appear
    private static final double MAX_DROP = 0.5;
    //What a Minecraft account can be called
    private static final Pattern ACCOUNT_NAME = Pattern.compile("[A-Za-z0-9_]{1,16}");

    private record Spot(double x, double z) {}

    private record Named(Owner owner, double y, long at) {}

    private final Map<Spot, Named> named = new HashMap<>();
    private final Map<Integer, Owner> owners = new HashMap<>();

    //Hypixel's mobs built as players have version 2 ids, or names no account could have, like "Deadgehog "
    static boolean isRealPlayer(int uuidVersion, String name) {
        return uuidVersion != 2 && ACCOUNT_NAME.matcher(name).matches();
    }

    /**
     * Takes in an arrow as it appears.
     *
     * @param id    its entity id
     * @param owner whose it is, or null if the game does not say
     * @param now   the time in milliseconds
     */
    public void add(int id, Owner owner, double x, double y, double z, long now) {
        named.values().removeIf(first -> now - first.at() > WINDOW_MS);
        Spot spot = new Spot(x, z);
        if (owner != null) {
            named.put(spot, new Named(owner, y, now));
        } else {
            Named first = named.get(spot);
            if (first == null || y > first.y() || first.y() - y > MAX_DROP) return;
            owner = first.owner();
        }
        owners.put(id, owner);
    }

    //Whose this arrow is, or null if that was never worked out
    public Owner ownerOf(int id) {
        return owners.get(id);
    }

    public void remove(int id) {
        owners.remove(id);
    }

    public void clear() {
        named.clear();
        owners.clear();
    }
}
