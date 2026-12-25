package com.qtutils.client.features.render;

import com.qtutils.client.features.render.LastReady.State;

import java.util.HashMap;
import java.util.Map;

/**
 * Checks which skin is drawn while the next one loads, and how items are told apart.
 */
public final class SkinsTest {

    private static int passed;
    private static int failed;

    private SkinsTest() {
    }

    public static void main(String[] args) {
        LastReady<String, String> skins = LastReady.on(new HashMap<>());
        check("nothing before the first", skins.choose("helmet", "a", State.LOADING, 0).equals("a"));
        check("loaded", skins.choose("helmet", "a", State.READY, 0).equals("a"));
        check("keeps the last while the next loads", skins.choose("helmet", "b", State.LOADING, 50).equals("a"));
        check("however long it takes", skins.choose("helmet", "c", State.LOADING, 9_000).equals("a"));
        check("then the next", skins.choose("helmet", "c", State.READY, 9_050).equals("c"));
        check("another item has its own", skins.choose("pet", "b", State.LOADING, 9_050).equals("b"));
        check("never had one", skins.choose("pet", null, State.BLANK, 9_050) == null);

        //As recorded: every step comes without a skin first, and with it a tick later
        boolean flickered = false;
        for (int step = 0; step < 28; step++) {
            long time = 10_000 + step * 100;
            if (step > 0) flickered |= skins.choose("dragon", null, State.BLANK, time) == null;
            flickered |= skins.choose("dragon", "step" + step, State.READY, time + 50) == null;
        }
        check("no skin for a tick", !flickered);
        check("not for long", skins.choose("dragon", null, State.BLANK, 12_750 + 499) != null
                && skins.choose("dragon", null, State.BLANK, 12_750 + 500) == null);
        check("loading in between counts", skins.choose("dragon", "x", State.LOADING, 20_000).equals("step27")
                && skins.choose("dragon", "steve", State.BLANK, 20_100).equals("step27"));
        skins.clear();
        check("cleared", skins.choose("helmet", "e", State.LOADING, 20_100).equals("e"));

        Map<Integer, String> recent = LastReady.recent(2);
        recent.put(1, "one");
        recent.put(2, "two");
        recent.get(1);
        recent.put(3, "three");
        check("keeps the ones in use", recent.containsKey(1) && recent.containsKey(3) && !recent.containsKey(2));

        check("item", HeadItemKey.of("abc", "").equals("abc"));
        check("pet", HeadItemKey.of("abc", "{\"type\":\"BEE\",\"uuid\":\"x\",\"uniqueId\":\"p-1\",\"active\":true}").equals("p-1"));
        check("pet without one", HeadItemKey.of("abc", "{\"type\":\"BEE\"}").equals("abc"));
        check("neither", HeadItemKey.of("", "").isEmpty());
        System.out.println((passed + failed) + " checks, " + failed + " failed");
        if (failed > 0) System.exit(1);
    }

    private static void check(String name, boolean ok) {
        if (ok) passed++;
        else {
            failed++;
            System.out.println("FAILED: " + name);
        }
    }
}
