package com.qtutils.client.features.end.zealot;

import com.qtutils.client.data.ChatObserver;
import com.qtutils.client.features.util.ItemSnapshot;
import com.qtutils.client.features.util.MenuObserver;

import java.io.IOException;
import java.io.StringReader;
import java.io.StringWriter;
import java.util.HashSet;
import java.util.List;
import java.util.Properties;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Remembers the Combat Wisdom the player's pets give: the Enderman pet against Endermen and Zealots,
 * and each Kill Combo step of the Grandma Wolf. Read from the Pets menu and the combo messages, and
 * saved as text for the next session. No game code.
 */
final class PetBonuses implements MenuObserver, ChatObserver {

    private static final Pattern FORMATTING = Pattern.compile("§.");
    private static final Pattern PET_LEVEL = Pattern.compile("\\[Lvl\\s*(\\d+)\\]");
    private static final Pattern PET_TYPE = Pattern.compile("\"type\"\\s*:\\s*\"([A-Z0-9_]+)\"");
    private static final Pattern PET_TIER = Pattern.compile("\"tier\"\\s*:\\s*\"([A-Z]+)\"");
    private static final Pattern TITLE = Pattern.compile("(?:\\(\\d+/\\d+\\) )?Pets");
    //Paged menus are titled like "(1/3) Pets"
    private static final Pattern PAGE = Pattern.compile("^\\((\\d+)/(\\d+)\\)");
    private static final Pattern COMBO = Pattern.compile("^\\+\\d+ Kill Combo.*?\\+(\\d+)\\s*\u262F?\\s*Combat Wisdom");
    private static final String ENDERMAN = "ENDERMAN";
    private static final String GRANDMA_WOLF = "GRANDMA_WOLF";
    //Enderman Slayer, a MYTHIC-only perk: +0.5 Combat Wisdom towards Endermen per pet level
    private static final double ENDERMAN_WISDOM_PER_LEVEL = 0.5;
    //Grandma Wolf wisdom per combo step, by rarity, since the October 2026 rework. COMMON 1, UNCOMMON 2
    //and LEGENDARY 5 are on the wiki; RARE 3 and EPIC 4 follow the same steps. The chat value replaces these.
    private static final List<String> RARITIES = List.of("COMMON", "UNCOMMON", "RARE", "EPIC", "LEGENDARY");
    //Assumed until the Pets menu has been read: a maxed MYTHIC Enderman and a LEGENDARY Grandma Wolf
    private static final double DEFAULT_ENDERMAN_WISDOM = 50;
    private static final int DEFAULT_COMBO_WISDOM = 5;
    private static final int UNKNOWN = -1;

    private double endermanWisdom = UNKNOWN;
    private int grandmaWisdom = UNKNOWN;
    private int comboWisdomSeen = UNKNOWN;
    //Pets menu pages seen this session, and whether every page has been read at least once
    private final Set<Integer> pagesSeen = new HashSet<>();
    private boolean complete;
    private boolean dirty;

    //Creates one that knows nothing yet
    PetBonuses() {
    }

    /**
     * Reads the Pets menu.
     *
     * @param title the menu title
     * @param items the menu's own items, without the player's inventory
     * @param now   the current time, not used
     */
    @Override
    public void onMenu(String title, List<ItemSnapshot> items, long now) {
        String plain = clean(title);
        //Pets in other menus, such as the Auction House, are not the player's
        if (!TITLE.matcher(plain).matches()) return;
        boolean loaded = false;
        for (ItemSnapshot item : items) {
            //The Close button shows that a page with no pets has loaded too
            if (!item.petInfo().isEmpty() || clean(item.name()).equals("Close")) loaded = true;
            readPet(item);
        }
        if (loaded) notePage(plain);
    }

    private void readPet(ItemSnapshot item) {
        String type = first(PET_TYPE, item.petInfo());
        String tier = first(PET_TIER, item.petInfo());
        double enderman = endermanWisdom;
        int grandma = grandmaWisdom;
        //The best one counts when there are several
        if (type.equals(ENDERMAN)) {
            String level = first(PET_LEVEL, clean(item.name()));
            boolean perk = tier.equals("MYTHIC") && !level.isEmpty();
            enderman = Math.max(enderman, perk ? Integer.parseInt(level) * ENDERMAN_WISDOM_PER_LEVEL : 0);
        } else if (type.equals(GRANDMA_WOLF)) {
            int rarity = RARITIES.indexOf(tier);
            grandma = Math.max(grandma, rarity < 0 ? DEFAULT_COMBO_WISDOM : rarity + 1);
        }
        if (enderman == endermanWisdom && grandma == grandmaWisdom) return;
        endermanWisdom = enderman;
        grandmaWisdom = grandma;
        dirty = true;
    }

    private void notePage(String title) {
        if (complete) return;
        Matcher page = PAGE.matcher(title);
        if (page.find()) {
            pagesSeen.add(Integer.parseInt(page.group(1)));
            complete = pagesSeen.size() >= Integer.parseInt(page.group(2));
        } else {
            complete = true;
        }
        if (complete) dirty = true;
    }

    /**
     * Reads the wisdom a Kill Combo message names.
     *
     * @param text   the message without formatting
     * @param now    the current time, not used
     * @param hidden whether another mod hid the message, not used
     */
    @Override
    public void onChat(String text, long now, boolean hidden) {
        String wisdom = first(COMBO, clean(text));
        if (wisdom.isEmpty()) return;
        int seen = Integer.parseInt(wisdom);
        if (seen != comboWisdomSeen) dirty = true;
        comboWisdomSeen = seen;
    }

    /**
     * Returns the Combat Wisdom the Enderman pet adds against Endermen and Zealots.
     *
     * @return the wisdom, {@code 0} without a MYTHIC Enderman pet
     */
    double endermanWisdom() {
        if (endermanWisdom >= 0) return endermanWisdom;
        return complete ? 0 : DEFAULT_ENDERMAN_WISDOM;
    }

    /**
     * Returns the Combat Wisdom each Grandma Wolf Kill Combo step adds.
     *
     * @return the wisdom, {@code 0} without a Grandma Wolf
     */
    int comboWisdom() {
        if (comboWisdomSeen >= 0) return comboWisdomSeen;
        if (grandmaWisdom >= 0) return grandmaWisdom;
        return complete ? 0 : DEFAULT_COMBO_WISDOM;
    }

    //Whether every page of the Pets menu has been read
    boolean isComplete() {
        return complete;
    }

    //Whether something changed since the last call, so there is something new to save
    boolean takeDirty() {
        boolean was = dirty;
        dirty = false;
        return was;
    }

    //What is known in one line, for recordings
    String describe() {
        return "Enderman wisdom " + endermanWisdom() + ", combo wisdom " + comboWisdom()
                + (complete ? "" : ", Pets menu not read");
    }

    //What is known as text, in properties format
    String save() {
        Properties properties = new Properties();
        properties.setProperty("enderman_wisdom", String.valueOf(endermanWisdom));
        properties.setProperty("grandma_wisdom", String.valueOf(grandmaWisdom));
        properties.setProperty("combo_wisdom", String.valueOf(comboWisdomSeen));
        properties.setProperty("complete", String.valueOf(complete));
        StringWriter writer = new StringWriter();
        try {
            properties.store(writer, "QTUtils pet bonuses");
        } catch (IOException exception) {
            return "";
        }
        return writer.toString();
    }

    /**
     * Loads text written by {@link #save()}. If it is damaged, the Pets menu has to be read again.
     *
     * @param text the saved text
     */
    void load(String text) {
        Properties properties = new Properties();
        try {
            properties.load(new StringReader(text));
            double enderman = Double.parseDouble(properties.getProperty("enderman_wisdom", "-1"));
            int grandma = Integer.parseInt(properties.getProperty("grandma_wisdom", "-1"));
            int combo = Integer.parseInt(properties.getProperty("combo_wisdom", "-1"));
            endermanWisdom = enderman;
            grandmaWisdom = grandma;
            comboWisdomSeen = combo;
            complete = Boolean.parseBoolean(properties.getProperty("complete"));
        } catch (IOException | IllegalArgumentException exception) {
            complete = false;
        }
        dirty = false;
    }

    private static String clean(String text) {
        return FORMATTING.matcher(text).replaceAll("").trim();
    }

    private static String first(Pattern pattern, String text) {
        Matcher matcher = pattern.matcher(text);
        return matcher.find() ? matcher.group(1) : "";
    }
}
