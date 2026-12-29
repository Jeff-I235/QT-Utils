package com.qtutils.client.features.end.slayer;

import com.qtutils.client.features.util.ItemSnapshot;

import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The player's level and XP of one slayer. Below the last level every finished quest says how much is missing. At the last level the game no
 * longer does, so each finished quest is added to the amount on Maddox's leaderboard. No game code.
 */
public final class SlayerLevel {

    //An XP event can give more than the menu says, but a bigger jump is several quests, seen on another computer
    private static final int MOST_BONUS = 3;

    private static final Pattern LEVEL = Pattern.compile("(\\w+) Slayer LVL (\\d) - (?:LVL MAXED OUT!|Next LVL in ([\\d,]+) XP!?)");
    private static final Pattern METER = Pattern.compile("RNG Meter - ([\\d,]+) Stored XP");
    private static final String REWARDS_ITEM = "Boss Leveling Rewards";
    private static final String BOARD_ITEM = "Slayer Leaderboards";
    private static final String MENU_LEVEL = "Current LVL: ";

    private final Slayer slayer;
    private final Pattern boardLine;
    //-1 while not known
    private int level = -1;
    private long xp = -1;
    private long meter = -1;
    //What the leaderboard said last
    private long board = -1;
    //What was added for the quest whose lines are coming in, or -1 outside of them
    private long justAdded = -1;

    SlayerLevel(Slayer slayer) {
        this.slayer = slayer;
        this.boardLine = Pattern.compile("^" + slayer.boss() + ": ([\\d,]+)");
    }

    /**
     * Reads a chat message.
     *
     * @param text the message without formatting
     * @param tier the tier of the boss killed last, or 0 if that is not known
     * @return whether something changed
     */
    public boolean onChat(String text, int tier) {
        Matcher line = LEVEL.matcher(text);
        if (line.matches()) {
            justAdded = -1;
            return slayer.display().equals(line.group(1)) && onLevel(Integer.parseInt(line.group(2)), line.group(3), tier);
        }
        Matcher stored = METER.matcher(text);
        return stored.matches() && justAdded >= 0 && onMeter(number(stored.group(1)));
    }

    private boolean onLevel(int now, String missing, int tier) {
        if (missing != null) {
            if (now >= slayer.maxLevel()) return false;
            level = now;
            xp = Math.max(0, slayer.needed(now + 1) - number(missing));
            justAdded = 0;
            return true;
        }
        long gives = slayer.gives(tier);
        //Reaching the last level: the amount before it carries on
        level = slayer.maxLevel();
        if (xp >= 0) xp = Math.max(slayer.needed(level), xp + gives);
        justAdded = gives;
        return true;
    }

    //The meter goes up by exactly what the quest gave, so it corrects the amount from the menu
    private boolean onMeter(long stored) {
        long gained = meter < 0 ? 0 : stored - meter;
        long most = (justAdded > 0 ? justAdded : slayer.givesMost()) * MOST_BONUS;
        if (level == slayer.maxLevel() && xp >= 0 && gained > justAdded && gained <= most) xp += gained - justAdded;
        meter = stored;
        justAdded = -1;
        return true;
    }

    /**
     * Reads the level and the XP from Maddox's menus.
     *
     * @param items the menu's items
     * @return whether something changed
     */
    public boolean onMenu(List<ItemSnapshot> items) {
        boolean changed = false;
        for (ItemSnapshot item : items) {
            if (item.name().equals(REWARDS_ITEM)) changed |= onRewards(item.lore());
            if (item.name().equals(BOARD_ITEM)) changed |= onBoard(item.lore());
        }
        return changed;
    }

    private boolean onRewards(List<String> lore) {
        if (lore.isEmpty() || !lore.getFirst().startsWith(slayer.display())) return false;
        for (String line : lore) {
            if (!line.trim().startsWith(MENU_LEVEL)) continue;
            int now = levelIn(line.trim().substring(MENU_LEVEL.length()));
            if (now < 0 || now == level) return false;
            level = now;
            xp = -1;
            return true;
        }
        return false;
    }

    //The leaderboard is minutes behind, so an amount below the counted one is an old one. Only when it is lower than it was
    //itself, the player is on another profile
    private boolean onBoard(List<String> lore) {
        for (String line : lore) {
            Matcher entry = boardLine.matcher(line.trim());
            if (!entry.find()) continue;
            long total = number(entry.group(1));
            boolean otherProfile = total < board;
            boolean takes = otherProfile || total > xp && levelOf(total) >= level;
            if (total == board && !takes) return false;
            board = total;
            if (takes) {
                xp = total;
                level = levelOf(total);
            }
            return true;
        }
        return false;
    }

    private int levelOf(long total) {
        int reached = 0;
        while (reached < slayer.maxLevel() && total >= slayer.needed(reached + 1)) reached++;
        return reached;
    }

    private static int levelIn(String text) {
        return text.length() == 1 && Character.isDigit(text.charAt(0)) ? text.charAt(0) - '0' : -1;
    }

    public boolean isKnown() {
        return level >= 0;
    }

    //Like "Lvl 8"
    public String levelText() {
        return "Lvl " + level;
    }

    //Like "562k / 1m", or "1.34m" at the last level. Empty while the XP is not known
    public String xpText() {
        if (xp < 0) return "";
        return level >= slayer.maxLevel() ? shorten(xp) : shorten(xp) + " / " + shorten(slayer.needed(level + 1));
    }

    //Rounded down, so a level is never shown as reached before it is
    static String shorten(long value) {
        if (value >= 1_000_000) return decimals(value / 10_000, 100) + "m";
        if (value >= 10_000) return value / 1_000 + "k";
        if (value >= 1_000) return decimals(value / 100, 10) + "k";
        return Long.toString(value);
    }

    private static String decimals(long value, int parts) {
        String text = String.format(Locale.ROOT, parts == 100 ? "%d.%02d" : "%d.%d", value / parts, value % parts);
        return text.replaceAll("\\.?0+$", "");
    }

    private static long number(String text) {
        try {
            return Long.parseLong(text.replace(",", ""));
        } catch (NumberFormatException exception) {
            return 0;
        }
    }

    public void save(Properties properties) {
        properties.setProperty(key("slayer_level"), Integer.toString(level));
        properties.setProperty(key("slayer_xp"), Long.toString(xp));
        properties.setProperty(key("rng_meter"), Long.toString(meter));
        properties.setProperty(key("slayer_board"), Long.toString(board));
    }

    //Anything missing or unreadable is not known
    public void load(Properties properties) {
        level = (int) Math.min(slayer.maxLevel(), saved(properties, key("slayer_level")));
        xp = saved(properties, key("slayer_xp"));
        meter = saved(properties, key("rng_meter"));
        board = saved(properties, key("slayer_board"));
    }

    //Enderman came first, and its names stay as they were
    private String key(String name) {
        return slayer == Slayer.ENDERMAN ? name : name + "_" + slayer.display().toLowerCase(Locale.ROOT);
    }

    private static long saved(Properties properties, String key) {
        try {
            return Math.max(-1, Long.parseLong(properties.getProperty(key, "-1")));
        } catch (NumberFormatException exception) {
            return -1;
        }
    }
}
