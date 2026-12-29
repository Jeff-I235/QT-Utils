package com.qtutils.client.features.warp;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Knows which island each warp leads to, and which island the tab list's Area line names, so a
 * warp to a place on the island the player is already on can be told apart from one that moves
 * them to another server. Taken from the SkyBlock wiki's Fast Travel page and SkyHanni's warp
 * list; a warp the two disagree on is left out, and so counts as a move. No game code.
 */
public final class WarpIslands {

    /**
     * One island.
     *
     * @param areas the names the tab list's Area line gives it, without a leading "The"
     * @param warps the warps that lead to it, every alias included
     */
    private record Island(List<String> areas, List<String> warps) {}

    //The Private Island and the Garden are left out: the same Area line shows on someone else's,
    //where /is or /warp garden does move the player
    private static final List<Island> ISLANDS = List.of(
            new Island(List.of("hub"), List.of("hub", "village", "museum", "da", "castle", "crypt", "crypts",
                    "carnival", "wizard", "wiz", "tower", "wizard_tower", "elizabeth", "stonks", "taylor")),
            new Island(List.of("dungeon hub"), List.of("dungeon_hub", "dungeons", "dhub", "dh")),
            new Island(List.of("farming islands"), List.of("barn", "farming", "desert", "trapper", "trap",
                    "glowing", "moby")),
            new Island(List.of("park"), List.of("park", "trees", "foraging", "howl", "howling_cave",
                    "wolf_cave", "jungle", "spirit", "soul")),
            new Island(List.of("gold mine", "golemforge"), List.of("gold", "golem", "golemforge")),
            new Island(List.of("deep caverns"), List.of("deep")),
            new Island(List.of("dwarven mines"), List.of("mines", "dwarves", "dmines", "forge", "basecamp",
                    "base", "camp", "glacite", "tunnel", "tunnels", "gt")),
            new Island(List.of("crystal hollows"), List.of("crystals", "hollows", "ch", "nucleus", "cn", "nuc",
                    "crystal_nucleus")),
            new Island(List.of("spider's den"), List.of("spider", "spiders", "mound", "top", "nest", "arachne",
                    "sanctuary")),
            new Island(List.of("end"), List.of("end", "drag", "dragon", "dragons", "void", "sepulture")),
            new Island(List.of("crimson isle"), List.of("isle", "crimson", "nether", "ci", "skull", "kuudra",
                    "smoldering", "smold", "smoldering_tomb", "wasteland", "dragontail", "scarleton")),
            new Island(List.of("jerry's workshop"), List.of("jerry", "winter", "workshop")),
            new Island(List.of("rift"), List.of("rift", "the_rift")),
            new Island(List.of("backwater bayou"), List.of("bayou", "backwater")),
            new Island(List.of("galatea", "moonglade marsh"), List.of("moonglade", "galatea", "marsh", "murkwater",
                    "murk", "murkwater_loch", "loch", "restless")),
            new Island(List.of("torrhus canyon"), List.of("torrhus", "canyon", "torrhus_canyon", "springs", "spring",
                    "torrhus_springs")),
            new Island(List.of("lotus atoll"), List.of("lotus", "atoll")));

    //The player's own island and garden, known only by the warp that led there
    private static final Island OWN_ISLAND = new Island(List.of("private island"), List.of("island", "is", "home"));
    private static final Island OWN_GARDEN = new Island(List.of("garden"), List.of("garden"));

    private static final Map<String, Island> BY_WARP = new HashMap<>();
    private static final Map<String, Island> BY_AREA = new HashMap<>();

    static {
        for (Island island : ISLANDS) {
            for (String warp : island.warps()) BY_WARP.put(warp, island);
            for (String area : island.areas()) BY_AREA.put(area, island);
        }
    }

    private WarpIslands() {
    }

    /**
     * Returns the islands of SkyBlock as the tab list's Area line writes them, for a list to pick from.
     *
     * @return their names
     */
    public static List<String> names() {
        return List.of("Hub", "Dungeon Hub", "Private Island", "Garden", "The Farming Islands", "The Park", "Gold Mine", "Deep Caverns",
                "Dwarven Mines", "Crystal Hollows", "Spider's Den", "The End", "Crimson Isle", "Jerry's Workshop", "The Rift",
                "Backwater Bayou", "Galatea", "Torrhus Canyon", "Lotus Atoll");
    }

    /**
     * Tells whether a warp keeps the player on the island the tab list says they are on.
     *
     * @param command the command, with or without its slash, such as {@code /warp drag} or {@code /hub}
     * @param area    the tab list's Area line without "Area:", or {@code null} if it is not known
     * @return {@code true} if the warp leads to a place on that island
     */
    public static boolean staysOnIsland(String command, String area) {
        Island target = BY_WARP.get(destination(command));
        return target != null && target == BY_AREA.get(areaKey(area));
    }

    /**
     * Tells whether a warp leads to the island the player just came to by another warp. Needed until the tab list names
     * the island, and for the player's own island and garden, which it can't tell from someone else's.
     *
     * @param command   the command, with or without its slash
     * @param arrivedBy the warp that led to this lobby, or {@code null} if none did
     * @param area      the tab list's Area line without "Area:", or {@code null} if it is not known
     * @return {@code true} if both lead to the same island and the tab list does not name another one
     */
    public static boolean leadsBack(String command, String arrivedBy, String area) {
        Island target = anyIsland(destination(command));
        return target != null && target == anyIsland(destination(arrivedBy))
                && (area == null || target.areas().contains(areaKey(area)));
    }

    private static Island anyIsland(String warp) {
        if (OWN_ISLAND.warps().contains(warp)) return OWN_ISLAND;
        return OWN_GARDEN.warps().contains(warp) ? OWN_GARDEN : BY_WARP.get(warp);
    }

    //The place a warp names: "drag" for "/warp drag", "hub" for "/hub"
    private static String destination(String command) {
        if (command == null) return "";
        String text = command.trim().toLowerCase(Locale.ROOT);
        if (text.startsWith("/")) text = text.substring(1);
        String[] words = text.split("\\s+");
        if (words.length == 1) return List.of("hub", "is", "island").contains(words[0]) ? words[0] : "";
        return words.length == 2 && words[0].equals("warp") ? words[1] : "";
    }

    //One spelling for each area: "The End" and "the end" both become "end"
    public static String areaKey(String area) {
        if (area == null) return "";
        String text = area.trim().toLowerCase(Locale.ROOT).replace('\u2019', '\'');
        return text.startsWith("the ") ? text.substring(4) : text;
    }
}
