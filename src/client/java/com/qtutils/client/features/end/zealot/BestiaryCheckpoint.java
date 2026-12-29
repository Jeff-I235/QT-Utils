package com.qtutils.client.features.end.zealot;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Collects Bestiary kill counts from the menus the player opens, and compares them with the tracker.
 *
 * <p>A checkpoint needs three menus: The End and the family menus of Endermite and Zealot. An
 * Enderman menu is still read if it is opened, but it is not needed.
 * The family menus list every mob of the family with its own kill count, so the Zealot menu shows
 * the Zealots, Zealot Bruisers and Special Zealots apart. The first finished checkpoint is the
 * start; every later one is compared against it. This class holds only text and numbers, so
 * it can be tested without the game.
 */
final class BestiaryCheckpoint {

    //The menus that matter
    enum Page {
        NONE(""),
        ROOT("Bestiary"),
        THE_END("The End"),
        ENDERMAN("Enderman"),
        ENDERMITE("Endermite"),
        ZEALOT("Zealot");

        private final String label;

        /**
         * Defines a menu.
         *
         * @param label the display name, also the item that leads to it
         */
        Page(String label) {
            this.label = label;
        }

        /**
         * Returns the display name.
         *
         * @return the name
         */
        String label() {
            return label;
        }

        /**
         * Indicates whether a checkpoint needs this menu.
         *
         * @return {@code true} if it must be read
         */
        boolean required() {
            return this == THE_END || this == ENDERMITE || this == ZEALOT;
        }
    }

    /**
     * One menu item as plain text.
     *
     * @param slot the slot number in the menu
     * @param name the item name
     * @param lore the lore lines
     */
    record Entry(int slot, String name, List<String> lore) {
    }

    /**
     * A finished checkpoint.
     *
     * @param kills   kill counts keyed by menu and item
     * @param tracked the tracker's kill total when it finished
     */
    private record Snapshot(Map<String, Long> kills, int tracked) {
    }

    private static final Pattern FORMATTING = Pattern.compile("§.");
    private static final Pattern KILLS = Pattern.compile("^Kills:\\s*([0-9][0-9,]*)$");
    private static final Pattern TIER_SUFFIX = Pattern.compile("(?<!Lv)\\s+(?:[IVXL]+|[0-9]+)$");
    private static final Pattern MOB_LEVEL = Pattern.compile("Lv\\.?\\s*([0-9]+)");
    //The counter that totals every Zealot of the family, as named on The End menu
    private static final String FAMILY_PREFIX = "The End > Zealot";
    //Menus sometimes arrive over two updates; in the recordings the rest always came within 61 ms
    private static final long STABLE_MS = 150;
    private static final long REARM_MS = 3_000;
    private static final long PARTIAL_EXPIRY_MS = 20_000;

    private final Map<Page, Map<String, Long>> pages = new LinkedHashMap<>();
    private Snapshot start;
    private boolean finished;
    private Page waitingPage = Page.NONE;
    private Map<String, Long> waitingKills = Map.of();
    private long waitingSince;
    private long lastMenuMillis;
    //How many counters each page showed when read in full, so a full page is taken at once next time
    private final Map<Page, Integer> fullCounts = new EnumMap<>(Page.class);

    //Creates an empty checkpoint
    BestiaryCheckpoint() {
    }

    //Forgets the start checkpoint and any menus read so far
    void reset() {
        pages.clear();
        start = null;
        finished = false;
        waitingPage = Page.NONE;
    }

    /**
     * Indicates whether a start checkpoint exists.
     *
     * @return {@code true} once the first checkpoint finished
     */
    boolean hasStart() {
        return start != null;
    }

    /**
     * Indicates whether a menu has been read for the current checkpoint.
     *
     * @param page the menu
     * @return {@code true} if it has been read
     */
    boolean isRecorded(Page page) {
        return pages.containsKey(page);
    }

    /**
     * Indicates whether the current checkpoint has every menu it needs.
     *
     * @return {@code true} if finished
     */
    boolean isFinished() {
        return finished;
    }

    /**
     * Removes color codes and outer spaces.
     *
     * @param text the raw text
     * @return the plain text
     */
    static String clean(String text) {
        Matcher matcher = FORMATTING.matcher(text);
        String plain = matcher.replaceAll("");
        return plain.trim();
    }

    /**
     * Returns an item name without its Bestiary tier, so a tier gained mid-session still matches.
     *
     * @param name the item name
     * @return the name, such as {@code Enderman} for {@code Enderman XXV}
     */
    static String familyName(String name) {
        String plain = clean(name);
        Matcher matcher = TIER_SUFFIX.matcher(plain);
        return matcher.replaceFirst("");
    }

    //Whether a title can be that of a menu that leads on to others, for which the items need not be read
    static boolean mayLeadOn(String title) {
        String plain = clean(title);
        return plain.endsWith(Page.THE_END.label) || plain.equals(Page.ROOT.label);
    }

    /**
     * Works out which menu is open.
     *
     * @param title   the menu title
     * @param entries the menu items
     * @return the menu, or {@code NONE}
     */
    static Page pageOf(String title, List<Entry> entries) {
        String plain = clean(title);
        boolean bestiary = plain.contains("Bestiary") || plain.contains("The End");
        boolean hasKills = !readKills(entries).isEmpty();
        //The family menus are checked first because their titles may also name The End
        if (plain.contains(Page.ENDERMITE.label) && hasKills) return Page.ENDERMITE;
        if (plain.contains(Page.ENDERMAN.label) && hasKills) return Page.ENDERMAN;
        if (plain.contains(Page.ZEALOT.label) && hasKills) return Page.ZEALOT;
        if (!bestiary) return Page.NONE;
        if (plain.endsWith(Page.THE_END.label)) return Page.THE_END;
        if (plain.equals(Page.ROOT.label)) return Page.ROOT;
        //A family menu whose title does not name the family is recognized by its mob levels
        for (Entry entry : entries) {
            String name = clean(entry.name());
            if (!MOB_LEVEL.matcher(name).find()) continue;
            if (name.contains(Page.ENDERMITE.label)) return Page.ENDERMITE;
            if (name.contains(Page.ENDERMAN.label)) return Page.ENDERMAN;
            if (name.contains(Page.ZEALOT.label)) return Page.ZEALOT;
        }
        return Page.NONE;
    }

    /**
     * Reads the kill count of every item that shows one.
     *
     * @param entries the menu items
     * @return kill counts keyed by item
     */
    static Map<String, Long> readKills(List<Entry> entries) {
        Map<String, Long> kills = new LinkedHashMap<>();
        for (Entry entry : entries) {
            for (String line : entry.lore()) {
                String plain = clean(line);
                Matcher matcher = KILLS.matcher(plain);
                if (!matcher.matches()) continue;
                String digits = matcher.group(1).replace(",", "");
                long count = Long.parseLong(digits);
                String key = keyFor(entry);
                if (kills.containsKey(key)) key = key + " (slot " + entry.slot() + ")";
                kills.put(key, count);
                break;
            }
        }
        return kills;
    }

    /**
     * Names an item's counter, adding the mob level from the lore if the name has none.
     *
     * @param entry the item
     * @return the name
     */
    private static String keyFor(Entry entry) {
        String name = familyName(entry.name());
        if (MOB_LEVEL.matcher(name).find()) return name;
        for (String line : entry.lore()) {
            Matcher matcher = MOB_LEVEL.matcher(clean(line));
            if (matcher.find()) return name + " Lv" + matcher.group(1);
        }
        return name;
    }

    /**
     * Takes in the open menu. Call this every tick, also when no Bestiary menu is open.
     *
     * @param page    the open menu
     * @param entries its items
     * @param tracked the tracker's kill total
     * @param now     the current time
     * @return messages to show, empty if nothing was newly recorded
     */
    List<String> update(Page page, List<Entry> entries, int tracked, long now) {
        List<String> messages = new ArrayList<>();
        if (page == Page.NONE) {
            waitingPage = Page.NONE;
            return messages;
        }
        long away = now - lastMenuMillis;
        lastMenuMillis = now;
        //Coming back after closing the menus starts the next checkpoint
        boolean rearm = finished && away > REARM_MS;
        boolean expired = !finished && away > PARTIAL_EXPIRY_MS;
        if (rearm || expired) {
            pages.clear();
            finished = false;
        }
        if (finished || !page.required() || pages.containsKey(page)) return messages;

        Map<String, Long> kills = readKills(entries);
        if (kills.isEmpty()) return messages;
        if (page == Page.THE_END && !hasZealot(kills)) return messages;
        //Menu items can arrive a moment after the menu opens. A page showing as many counters as
        //when it was last read in full is taken at once; otherwise wait until it stops changing.
        if (page != waitingPage || !kills.equals(waitingKills)) {
            waitingPage = page;
            waitingKills = kills;
            waitingSince = now;
        }
        Integer full = fullCounts.get(page);
        boolean complete = full != null && kills.size() >= full;
        if (!complete && now - waitingSince < STABLE_MS) return messages;
        fullCounts.merge(page, kills.size(), Math::max);

        pages.put(page, kills);
        List<String> missing = missingPages();
        if (!missing.isEmpty()) {
            String needed = String.join(", ", missing);
            messages.add("Bestiary: recorded " + page.label + ". Still needed: " + needed);
            return messages;
        }
        finish(tracked, messages);
        return messages;
    }

    /**
     * Returns the menus the current checkpoint still needs.
     *
     * @return their names
     */
    private List<String> missingPages() {
        List<String> missing = new ArrayList<>();
        for (Page page : Page.values()) {
            if (page.required() && !pages.containsKey(page)) missing.add(page.label);
        }
        return missing;
    }

    /**
     * Indicates whether a reading includes a Zealot counter.
     *
     * @param kills the reading
     * @return {@code true} if one is present
     */
    private static boolean hasZealot(Map<String, Long> kills) {
        for (String name : kills.keySet()) {
            if (name.contains("Zealot")) return true;
        }
        return false;
    }

    /**
     * Closes the current checkpoint and describes it.
     *
     * @param tracked  the tracker's kill total
     * @param messages receives the description
     */
    private void finish(int tracked, List<String> messages) {
        finished = true;
        Map<String, Long> all = new LinkedHashMap<>();
        for (Map.Entry<Page, Map<String, Long>> page : pages.entrySet()) {
            for (Map.Entry<String, Long> counter : page.getValue().entrySet()) {
                String key = page.getKey().label + " > " + counter.getKey();
                all.put(key, counter.getValue());
            }
        }
        Snapshot snapshot = new Snapshot(all, tracked);
        if (start == null) {
            start = snapshot;
            messages.add("Bestiary recorded: start checkpoint complete (" + all.size() + " counters).");
            for (Map.Entry<String, Long> counter : all.entrySet()) {
                if (counter.getKey().contains("Zealot")) {
                    messages.add("  " + counter.getKey() + ": " + counter.getValue());
                }
            }
            return;
        }
        messages.add("Bestiary recorded: checkpoint complete. Since the start checkpoint:");
        long zealots = 0;
        for (Map.Entry<String, Long> counter : all.entrySet()) {
            Long before = start.kills().get(counter.getKey());
            if (before == null) continue;
            long change = counter.getValue() - before;
            if (change == 0) continue;
            messages.add("  " + counter.getKey() + ": +" + change);
            if (counter.getKey().startsWith(FAMILY_PREFIX)) zealots += change;
        }
        int trackedChange = snapshot.tracked() - start.tracked();
        long difference = trackedChange - zealots;
        String sign = difference > 0 ? "+" : "";
        messages.add("Zealots: Bestiary " + zealots + ", tracker " + trackedChange
                + ", difference " + sign + difference);
    }
}
