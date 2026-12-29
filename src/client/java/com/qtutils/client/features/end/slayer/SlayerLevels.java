package com.qtutils.client.features.end.slayer;

import com.qtutils.client.features.util.ItemSnapshot;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;

/**
 * The level and XP of every slayer, and the quest the player is on, from the sidebar. No game code.
 */
final class SlayerLevels {

    //Between two quests the sidebar is without one for about 2 seconds (client ticks)
    static final int LINGER_TICKS = 100;

    private static final String QUEST_LINE = "Slayer Quest";
    private static final List<String> ROMAN = List.of("", "I", "II", "III", "IV", "V");
    private static final String CURRENT = "current_slayer";

    private final Map<Slayer, SlayerLevel> levels = new EnumMap<>(Slayer.class);
    //The slayer of the last quest, and its tier, or 0 while that is not known
    private Slayer current = Slayer.ENDERMAN;
    private int tier;
    private boolean onQuest;
    private int linger;

    SlayerLevels() {
        for (Slayer slayer : Slayer.values()) levels.put(slayer, new SlayerLevel(slayer));
    }

    /**
     * Reads the quest.
     *
     * @param lines the sidebar's lines
     * @return whether the slayer changed
     */
    boolean onSidebar(List<String> lines) {
        onQuest = false;
        boolean quest = false;
        for (String line : lines) quest |= line.contains(QUEST_LINE);
        if (!quest) return false;
        for (String line : lines) {
            for (Slayer slayer : Slayer.values()) {
                int at = line.indexOf(slayer.boss());
                if (at < 0) continue;
                boolean changed = slayer != current;
                current = slayer;
                tier = Math.max(0, ROMAN.indexOf(line.substring(at + slayer.boss().length()).trim()));
                onQuest = true;
                linger = LINGER_TICKS;
                return changed;
            }
        }
        return false;
    }

    void tick() {
        if (!onQuest && linger > 0) linger--;
    }

    boolean onChat(String text) {
        boolean changed = false;
        for (Map.Entry<Slayer, SlayerLevel> entry : levels.entrySet()) {
            changed |= entry.getValue().onChat(text, entry.getKey() == current ? tier : 0);
        }
        return changed;
    }

    boolean onMenu(List<ItemSnapshot> items) {
        boolean changed = false;
        for (SlayerLevel level : levels.values()) changed |= level.onMenu(items);
        return changed;
    }

    //The level of the slayer the player does now, or did last
    SlayerLevel current() {
        return levels.get(current);
    }

    //Whether the player is on a quest, or was a moment ago
    boolean hasQuest() {
        return linger > 0;
    }

    boolean hasQuest(Slayer slayer) {
        return hasQuest() && current == slayer;
    }

    void save(Properties properties) {
        properties.setProperty(CURRENT, current.name());
        for (SlayerLevel level : levels.values()) level.save(properties);
    }

    void load(Properties properties) {
        for (Slayer slayer : Slayer.values()) {
            if (slayer.name().equals(properties.getProperty(CURRENT))) current = slayer;
            levels.get(slayer).load(properties);
        }
    }
}
