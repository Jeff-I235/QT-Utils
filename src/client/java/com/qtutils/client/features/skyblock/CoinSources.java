package com.qtutils.client.features.skyblock;

import com.qtutils.client.features.domain.ItemSnapshot;
import com.qtutils.client.features.util.ChatObserver;
import com.qtutils.client.features.util.MenuObserver;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Remembers what is known about the player's coin sources, learned from menus the player opens, the
 * worn armor, the held item and chat. It holds no game code: the caller passes plain text, so the
 * parsing can be tested alone, and {@link CoinEngine} turns the result into coins.
 *
 * <p>What it learns:
 * <ul>
 *   <li>Bestiary: every family's coin bonus, read from the "+N% coin gain" line of its menu item.</li>
 *   <li>Accessory Bag: which Scavenger accessory is owned, kept per page since the bag has several.</li>
 *   <li>Pets menu: each combat pet's level and whether it is maxed, and which pet is out.</li>
 *   <li>Attribute Menu: the Midas Touch coins per kill, if the attribute is enabled.</li>
 *   <li>Chat: pet summons and despawns, loadout changes (which may change the pet unseen) and the
 *       Grandma Wolf kill combo.</li>
 *   <li>Armor: Mercenary and Eleanor's pieces and Bank enchants.</li>
 * </ul>
 * What has been read is saved as text, so the next session starts with it.
 */
final class CoinSources implements MenuObserver, ChatObserver {

    /**
     * A pet seen in the Pets menu.
     *
     * @param type  the pet type, such as {@code GOLDEN_DRAGON}
     * @param level the highest level seen
     * @param maxed {@code true} if it was at its maximum level
     * @param skill the skill the pet belongs to, such as {@code Combat}
     * @param tier  the rarity, such as {@code LEGENDARY}
     */
    record Pet(String type, int level, boolean maxed, String skill, String tier) {
    }

    private static final String GOLDEN_DRAGON = "GOLDEN_DRAGON";
    private static final String HOUND = "HOUND";
    private static final int GOLDEN_DRAGON_LEVEL = 200;
    private static final Set<String> HOUND_TIERS = Set.of("EPIC", "LEGENDARY", "MYTHIC");
    private static final Map<String, Double> ACCESSORIES = Map.of(
            "SCAVENGER_TALISMAN", 0.5,
            "SCAVENGER_RING", 0.6,
            "SCAVENGER_ARTIFACT", 0.75);
    private static final Pattern FORMATTING = Pattern.compile("§.");
    private static final Pattern FAMILY = Pattern.compile("^(.*?)(?:\\s+[IVXLC]+)?$");
    private static final Pattern COIN_GAIN = Pattern.compile("\\+(\\d+)%\\s+coin gain");
    private static final Pattern PET_LEVEL = Pattern.compile("\\[Lvl\\s*(\\d+)\\]");
    private static final Pattern PET_SKILL = Pattern.compile("^(\\w+) (?:Pet|Morph|Mount)\\b");
    private static final Pattern PET_TYPE = Pattern.compile("\"type\"\\s*:\\s*\"([A-Z0-9_]+)\"");
    private static final Pattern PET_TIER = Pattern.compile("\"tier\"\\s*:\\s*\"([A-Z]+)\"");
    private static final Pattern PET_ACTIVE = Pattern.compile("\"active\"\\s*:\\s*true");
    private static final Pattern SUMMONED = Pattern.compile(
            "^You summoned your (?:\\[Lvl\\s*(\\d+)\\]\\s*)?(.+?)[!]?$");
    private static final Pattern AUTOPET = Pattern.compile(
            "^Autopet equipped your (?:\\[Lvl\\s*(\\d+)\\]\\s*)?(.+?)!");
    private static final Pattern MIDAS_COINS = Pattern.compile("Grants \\+(\\d+) Coins per kill");
    private static final Pattern COMBO_MILESTONE = Pattern.compile("^\\+(\\d+) Kill Combo");
    private static final Pattern COMBO_COINS = Pattern.compile("\\+(\\d+)\\s+(?:extra\\s+)?[Cc]oins?");
    //Paged menus are titled like "(2/6) Accessory Bag" or "(1/3) Pets"
    private static final Pattern PAGE = Pattern.compile("^\\((\\d+)/(\\d+)\\)");
    private static final Pattern COMBO_WISDOM = Pattern.compile("\\+(\\d+)\\s*\u262F?\\s*Combat Wisdom");
    //Grandma Wolf Kill Combo bonus per tier by rarity, COMMON to LEGENDARY. Coins come from the
    //wiki tables; wisdom tiers since the October 2026 rework: COMMON 1, UNCOMMON 2 and LEGENDARY 5
    //are on the wiki, RARE 3 and EPIC 4 follow the same steps. The chat values replace these.
    private static final List<String> RARITIES = List.of("COMMON", "UNCOMMON", "RARE", "EPIC", "LEGENDARY");
    private static final int[] GRANDMA_COMBO_COINS = {2, 4, 6, 8, 10};
    private static final int[] GRANDMA_COMBO_WISDOM = {1, 2, 3, 4, 5};
    private static final String GRANDMA_WOLF = "GRANDMA_WOLF";
    private static final String ENDERMAN = "ENDERMAN";
    //Enderman Slayer, a MYTHIC-only perk: +0.5 Combat Wisdom towards Endermen per pet level
    private static final double ENDERMAN_WISDOM_PER_LEVEL = 0.5;
    //Assumed before the Pets menu has been read: a maxed MYTHIC Enderman and LEGENDARY Grandma Wolf
    private static final double DEFAULT_ENDERMAN_WISDOM = 50;
    private static final Pattern COMBO_EXPIRED = Pattern.compile("Your Kill Combo has expired");
    private static final Pattern DESPAWNED = Pattern.compile("^You despawned your ");

    private final Map<String, Integer> bestiary = new TreeMap<>();
    private final Map<String, Set<String>> accessoryPages = new TreeMap<>();
    private final Map<String, Pet> pets = new TreeMap<>();
    //Pets menu pages seen this session, and whether every page has been read at least once
    private final Set<Integer> petPagesSeen = new HashSet<>();
    private boolean petsComplete;
    private String activeType = "";
    private int activeLevel;
    private String activeTier = "";
    private boolean activeKnown;
    private int mercenaryPieces;
    private int eleanorPieces;
    private double bankCoins;
    private int midasCoins;
    private boolean midasKnown;
    private int comboMilestone;
    private int comboCoinsSeen = -1;
    private int comboWisdomSeen = -1;
    private boolean dirty;

    /** Creates an empty cache. */
    CoinSources() {
    }

    /**
     * Reads an open menu.
     *
     * @param title the menu title
     * @param items the menu's own items, without the player's inventory
     * @param now   the current time, not used
     */
    @Override
    public void onMenu(String title, List<ItemSnapshot> items, long now) {
        readMenu(title, items);
    }

    /**
     * Reads an open menu. Anything that is not a menu with coin information is ignored.
     *
     * @param title the menu title
     * @param items the menu's own items, without the player's inventory
     */
    void readMenu(String title, List<ItemSnapshot> items) {
        readBestiary(items);
        readMidas(items);
        String plain = clean(title);
        if (plain.contains("Accessory Bag")) readAccessories(plain, items);
        readPets(items);
        if (plain.contains("Pets") && pageLoaded(items)) notePetPage(plain);
    }

    /**
     * Tells whether a Pets page has loaded: it shows a pet, or its bottom row with the Close button,
     * so a page with no pets still counts once seen.
     *
     * @param items the menu items
     * @return {@code true} if the page has loaded
     */
    private static boolean pageLoaded(List<ItemSnapshot> items) {
        for (ItemSnapshot item : items) {
            if (!item.petInfo().isEmpty() || clean(item.name()).trim().equals("Close")) return true;
        }
        return false;
    }

    /**
     * Notes that a page of the Pets menu was read; the pets are complete once every page was.
     *
     * @param title the menu title, such as {@code (2/3) Pets}
     */
    private void notePetPage(String title) {
        if (petsComplete) return;
        Matcher page = PAGE.matcher(title);
        if (!page.find()) {
            petsComplete = true;
        } else {
            petPagesSeen.add(Integer.parseInt(page.group(1)));
            petsComplete = petPagesSeen.size() >= Integer.parseInt(page.group(2));
        }
        if (petsComplete) dirty = true;
    }

    /**
     * Reads the Bestiary coin bonus of every family item in a menu.
     *
     * @param items the menu items
     */
    private void readBestiary(List<ItemSnapshot> items) {
        for (ItemSnapshot item : items) {
            String name = clean(item.name());
            if (name.isEmpty() || name.startsWith("[")) continue;
            String lore = String.join("\n", cleanAll(item.lore()));
            if (!lore.contains("Kills:")) continue;
            Matcher gain = COIN_GAIN.matcher(lore);
            // Items that show kills but no coin bonus (a crest, say) are not families.
            if (!gain.find()) continue;
            int percent = Integer.parseInt(gain.group(1));
            Matcher family = FAMILY.matcher(name);
            if (!family.matches()) continue;
            String key = family.group(1).trim();
            Integer before = bestiary.put(key, percent);
            if (before == null || before != percent) dirty = true;
        }
    }

    /**
     * Reads the Midas Touch coins from the Attribute Menu. A disabled attribute pays nothing.
     *
     * @param items the menu items
     */
    private void readMidas(List<ItemSnapshot> items) {
        for (ItemSnapshot item : items) {
            String name = clean(item.name());
            if (!name.startsWith("Midas Touch")) continue;
            String lore = String.join("\n", cleanAll(item.lore()));
            Matcher grants = MIDAS_COINS.matcher(lore);
            if (!grants.find()) continue;
            int coins = Integer.parseInt(grants.group(1));
            boolean enabled = !lore.contains("Enabled: No");
            int value = enabled ? coins : 0;
            if (!midasKnown || value != midasCoins) dirty = true;
            midasCoins = value;
            midasKnown = true;
        }
    }

    /**
     * Records which Scavenger accessories are on an Accessory Bag page.
     *
     * @param page  the page title
     * @param items the page's items
     */
    private void readAccessories(String page, List<ItemSnapshot> items) {
        Set<String> found = new HashSet<>();
        for (ItemSnapshot item : items) {
            if (ACCESSORIES.containsKey(item.id())) found.add(item.id());
        }
        Set<String> before = accessoryPages.put(page, found);
        if (!found.equals(before)) dirty = true;
    }

    /**
     * Records the pets in a menu and which one is out.
     *
     * @param items the menu items
     */
    private void readPets(List<ItemSnapshot> items) {
        for (ItemSnapshot item : items) {
            if (item.petInfo().isEmpty()) continue;
            Matcher typeMatch = PET_TYPE.matcher(item.petInfo());
            if (!typeMatch.find()) continue;
            String type = typeMatch.group(1);
            String name = clean(item.name());
            Matcher levelMatch = PET_LEVEL.matcher(name);
            int level = levelMatch.find() ? Integer.parseInt(levelMatch.group(1)) : 0;
            List<String> lore = cleanAll(item.lore());
            boolean maxed = false;
            boolean despawnable = false;
            String skill = "";
            for (String line : lore) {
                if (line.contains("MAX LEVEL")) maxed = true;
                if (line.toLowerCase(Locale.ROOT).contains("despawn")) despawnable = true;
                Matcher skillMatch = PET_SKILL.matcher(line.trim());
                if (skill.isEmpty() && skillMatch.find()) skill = skillMatch.group(1);
            }
            Matcher tierMatch = PET_TIER.matcher(item.petInfo());
            String tier = tierMatch.find() ? tierMatch.group(1) : "";
            remember(new Pet(type, level, maxed, skill, tier));
            boolean active = despawnable || PET_ACTIVE.matcher(item.petInfo()).find();
            if (active) setActive(type, level, tier);
        }
    }

    /**
     * Stores a pet, keeping the best of what has been seen for its type.
     *
     * @param seen the pet just read
     */
    private void remember(Pet seen) {
        Pet old = pets.get(seen.type());
        Pet merged = seen;
        if (old != null) {
            int level = Math.max(old.level(), seen.level());
            boolean maxed = old.maxed() || seen.maxed();
            String skill = seen.skill().isEmpty() ? old.skill() : seen.skill();
            String tier = seen.tier().isEmpty() ? old.tier() : seen.tier();
            merged = new Pet(seen.type(), level, maxed, skill, tier);
        }
        if (!merged.equals(old)) dirty = true;
        pets.put(seen.type(), merged);
    }

    /**
     * Notes which pet is out.
     *
     * @param type  the pet type
     * @param level the pet level, {@code 0} if not shown
     * @param tier  the rarity, empty if not shown
     */
    private void setActive(String type, int level, String tier) {
        Pet known = pets.get(type);
        int shownLevel = (level > 0) ? level : (known == null ? 0 : known.level());
        String shownTier = !tier.isEmpty() ? tier : (known == null ? "" : known.tier());
        boolean changed = !type.equals(activeType) || shownLevel != activeLevel || !activeKnown;
        activeType = type;
        activeLevel = shownLevel;
        activeTier = shownTier;
        activeKnown = true;
        if (changed) dirty = true;
    }

    /**
     * Follows a chat message.
     *
     * @param text   the message without formatting
     * @param now    the current time, not used
     * @param hidden whether another mod hid the message, not used
     */
    @Override
    public void onChat(String text, long now, boolean hidden) {
        followChat(text);
    }

    /**
     * Follows a chat message that changes the pet or may change it unseen, or reports the combo.
     *
     * @param text the message without formatting
     */
    void followChat(String text) {
        String plain = clean(text).trim();
        if (followCombo(plain)) return;
        Matcher summoned = SUMMONED.matcher(plain);
        if (summoned.matches() && plain.startsWith("You summoned your")) {
            setActive(petType(summoned.group(2)), levelOf(summoned.group(1)), "");
            return;
        }
        Matcher autopet = AUTOPET.matcher(plain);
        if (autopet.find()) {
            setActive(petType(autopet.group(2)), levelOf(autopet.group(1)), "");
            return;
        }
        if (DESPAWNED.matcher(plain).find()) {
            activeType = "";
            activeLevel = 0;
            activeTier = "";
            activeKnown = true;
            dirty = true;
            return;
        }
        // A loadout can bring out another pet without saying so.
        if (plain.startsWith("You equipped Loadout")) activeKnown = false;
    }

    /**
     * Follows Grandma Wolf kill combo messages.
     *
     * @param plain the message without formatting
     * @return {@code true} if it was a combo message
     */
    private boolean followCombo(String plain) {
        if (COMBO_EXPIRED.matcher(plain).find()) {
            comboMilestone = 0;
            return true;
        }
        Matcher milestone = COMBO_MILESTONE.matcher(plain);
        if (!milestone.find()) return false;
        comboMilestone = Integer.parseInt(milestone.group(1));
        Matcher coins = COMBO_COINS.matcher(plain);
        if (coins.find()) {
            int seen = Integer.parseInt(coins.group(1));
            if (seen != comboCoinsSeen) dirty = true;
            comboCoinsSeen = seen;
        }
        Matcher wisdom = COMBO_WISDOM.matcher(plain);
        if (wisdom.find()) {
            int seen = Integer.parseInt(wisdom.group(1));
            if (seen != comboWisdomSeen) dirty = true;
            comboWisdomSeen = seen;
        }
        return true;
    }

    /**
     * Returns the latest combo milestone announced, {@code 0} after it expired or before any.
     *
     * @return the milestone
     */
    int comboMilestone() {
        return comboMilestone;
    }

    /**
     * Turns a pet's display name into its type.
     *
     * @param name the name, possibly with a trailing icon
     * @return the type, such as {@code GOLDEN_DRAGON}
     */
    private static String petType(String name) {
        StringBuilder letters = new StringBuilder();
        for (char symbol : name.toCharArray()) {
            if (Character.isLetterOrDigit(symbol)) {
                letters.append(Character.toUpperCase(symbol));
            } else if (symbol == ' ' && letters.length() > 0) {
                letters.append('_');
            }
        }
        String text = letters.toString();
        while (text.endsWith("_")) {
            text = text.substring(0, text.length() - 1);
        }
        return text;
    }

    /**
     * Parses a level shown in chat.
     *
     * @param text the digits, or {@code null}
     * @return the level, {@code 0} if there were none
     */
    private static int levelOf(String text) {
        return (text == null) ? 0 : Integer.parseInt(text);
    }

    /**
     * Reads the worn armor.
     *
     * @param pieces the worn pieces, empty ones left out
     */
    void readArmor(List<ItemSnapshot> pieces) {
        int mercenary = 0;
        int eleanor = 0;
        double bank = 0;
        for (ItemSnapshot piece : pieces) {
            String id = piece.id().toUpperCase(Locale.ROOT);
            if (id.contains("MERCENARY")) mercenary++;
            if (id.contains("ELEANOR")) eleanor++;
            bank += CoinEngine.bankCoins(piece.bank());
        }
        mercenaryPieces = mercenary;
        eleanorPieces = eleanor;
        bankCoins = bank;
    }

    /**
     * Returns the best Scavenger accessory coins per mob level over every bag page seen.
     *
     * @return the coins per level, {@code 0} if none was seen
     */
    double accessoryPerLevel() {
        double best = 0;
        for (Set<String> ids : accessoryPages.values()) {
            for (String id : ids) {
                best = Math.max(best, ACCESSORIES.get(id));
            }
        }
        return best;
    }

    /**
     * Counts the unique combat pets at their maximum level. The Golden Dragon counts itself: the
     * wiki says "every other", but recorded payments (+100 with 19 other maxed combat pets) show
     * it is included. A Combat Morph pet such as the Rat counts as a combat pet.
     *
     * @return the number
     */
    int maxedCombatPets() {
        int count = 0;
        for (Pet pet : pets.values()) {
            if (pet.maxed() && pet.skill().equals("Combat")) count++;
        }
        return count;
    }

    /**
     * Returns the coins the pet that is out adds, or zero while it is not known which pet is out.
     *
     * @return the coins
     */
    int petCoins() {
        if (!activeKnown) return 0;
        if (activeType.equals(GOLDEN_DRAGON) && activeLevel >= GOLDEN_DRAGON_LEVEL) {
            return CoinEngine.goldenDragonCoins(maxedCombatPets());
        }
        boolean hound = activeType.equals(HOUND) && HOUND_TIERS.contains(activeTier);
        return hound ? CoinEngine.houndCoins(activeLevel) : 0;
    }

    /**
     * Returns the pet coins that are possible while it is not known which pet is out. A loadout can
     * bring out a coin pet unseen, so each coin pet the player owns is a possibility.
     *
     * @return the possible coins, empty while the pet is known
     */
    int[] possiblePetCoins() {
        if (activeKnown) return new int[0];
        List<Integer> options = new ArrayList<>();
        Pet golden = pets.get(GOLDEN_DRAGON);
        if (golden != null && golden.level() >= GOLDEN_DRAGON_LEVEL) {
            options.add(CoinEngine.goldenDragonCoins(maxedCombatPets()));
        }
        Pet hound = pets.get(HOUND);
        if (hound != null && HOUND_TIERS.contains(hound.tier())) {
            options.add(CoinEngine.houndCoins(hound.level()));
        }
        int[] result = new int[options.size()];
        for (int index = 0; index < result.length; index++) {
            result[index] = options.get(index);
        }
        return result;
    }

    /**
     * Builds the sources for {@link CoinEngine}.
     *
     * @return the sources
     */
    CoinEngine.Sources sources() {
        int comboCoins = comboCoinsPerTier();
        double eleanor = CoinEngine.eleanorMultiplier(eleanorPieces);
        return new CoinEngine.Sources(accessoryPerLevel(), mercenaryPieces >= 4, eleanor,
                midasCoins, bankCoins, petCoins(), comboCoins,
                Collections.unmodifiableMap(new TreeMap<>(bestiary)));
    }

    /**
     * Tells whether something changed since the last call, so the caller knows to save.
     *
     * @return {@code true} if there is something new to save
     */
    boolean takeDirty() {
        boolean was = dirty;
        dirty = false;
        return was;
    }

    /**
     * Returns the coins per kill each Grandma Wolf Kill Combo coin tier adds: the value last seen
     * in a combo message, else the pet's rarity from the Pets menu, else a LEGENDARY pet.
     *
     * @return the coins per tier, {@code 0} if the player has no Grandma Wolf
     */
    int comboCoinsPerTier() {
        if (comboCoinsSeen >= 0) return comboCoinsSeen;
        return grandmaWolfValue(GRANDMA_COMBO_COINS);
    }

    /**
     * Returns the Combat Wisdom each Grandma Wolf Kill Combo wisdom tier adds: the value last seen
     * in a combo message, else the pet's rarity from the Pets menu, else a LEGENDARY pet.
     *
     * @return the wisdom per tier, {@code 0} if the player has no Grandma Wolf
     */
    int comboWisdomPerTier() {
        if (comboWisdomSeen >= 0) return comboWisdomSeen;
        return grandmaWolfValue(GRANDMA_COMBO_WISDOM);
    }

    /**
     * Returns the Combat Wisdom the Enderman pet's Enderman Slayer perk adds against Endermen and
     * Zealots, from the player's Enderman pet in the Pets menu.
     *
     * @return the wisdom, {@code 0} without a MYTHIC Enderman pet
     */
    double endermanPetWisdom() {
        if (pets.isEmpty()) return DEFAULT_ENDERMAN_WISDOM;
        Pet enderman = pets.get(ENDERMAN);
        if (enderman == null || !"MYTHIC".equals(enderman.tier())) return 0;
        return enderman.level() * ENDERMAN_WISDOM_PER_LEVEL;
    }

    /**
     * Looks up a Grandma Wolf Kill Combo value by the pet's rarity.
     *
     * @param byRarity the values from COMMON to LEGENDARY
     * @return the value, the LEGENDARY one before the Pets menu is read, {@code 0} without the pet
     */
    private int grandmaWolfValue(int[] byRarity) {
        int legendary = byRarity[byRarity.length - 1];
        if (pets.isEmpty()) return legendary;
        Pet grandma = pets.get(GRANDMA_WOLF);
        if (grandma == null) return 0;
        int index = RARITIES.indexOf(grandma.tier());
        return (index < 0) ? legendary : byRarity[index];
    }

    /**
     * Tells whether the Zealot family's Bestiary coin bonus has been read.
     *
     * @return {@code true} once The End page of the Bestiary was opened
     */
    boolean knowsBestiary() {
        return bestiary.containsKey("Zealot");
    }

    /**
     * Tells whether the Pets menu has been read.
     *
     * @return {@code true} once every page of the Pets menu has been read
     */
    boolean knowsPets() {
        return petsComplete;
    }

    /**
     * Tells whether the Accessory Bag has been read.
     *
     * @return {@code true} once every Accessory Bag page has been opened
     */
    boolean knowsAccessories() {
        if (accessoryPages.isEmpty()) return false;
        int total = 0;
        Set<Integer> seen = new HashSet<>();
        for (String title : accessoryPages.keySet()) {
            Matcher page = PAGE.matcher(title);
            if (!page.find()) continue;
            seen.add(Integer.parseInt(page.group(1)));
            total = Math.max(total, Integer.parseInt(page.group(2)));
        }
        //A bag with one page has no page numbers; otherwise every page must have been opened
        return total == 0 || seen.size() >= total;
    }

    /**
     * Tells whether the Midas Touch attribute has been read from the Attribute Menu.
     *
     * @return {@code true} once its coins per kill are known
     */
    boolean knowsMidas() {
        return midasKnown;
    }

    /**
     * Describes what is known, for the debug command.
     *
     * @return the report lines
     */
    List<String> describe() {
        List<String> lines = new ArrayList<>();
        lines.add("Coin data - Bestiary families read: " + bestiary.size()
                + (bestiary.isEmpty() ? " (open /be)" : ""));
        String accessory = accessoryPages.isEmpty() ? " (open the Accessory Bag)"
                : ": " + accessoryPerLevel() + " coins per level";
        lines.add("Coin data - Accessory pages read: " + accessoryPages.size() + accessory);
        lines.add("Coin data - Pets read: " + pets.size() + ", maxed combat pets: "
                + maxedCombatPets() + (pets.isEmpty() ? " (open /pets)" : ""));
        String active = activeKnown
                ? (activeType.isEmpty() ? "none" : activeType + " level " + activeLevel)
                : "unknown since the last loadout change";
        lines.add("Coin data - Pet out: " + active + ", pet coins " + petCoins());
        String midas = midasKnown ? midasCoins + " coins per kill"
                : "not read (open /attributes)";
        lines.add("Coin data - Midas Touch: " + midas);
        String combo = (comboMilestone == 0) ? "none" : String.valueOf(comboMilestone);
        lines.add("Coin data - Kill Combo milestone: " + combo
                + (comboCoinsSeen >= 0 ? ", coins per step from chat " + comboCoinsSeen : ""));
        lines.add("Pet bonuses - Grandma Wolf per tier: " + comboWisdomPerTier() + " wisdom, "
                + comboCoinsPerTier() + " coins" + (comboWisdomSeen >= 0 ? " (wisdom from chat)" : "")
                + "; Enderman pet wisdom: " + endermanPetWisdom());
        lines.add("Coin data - Armor: Mercenary " + mercenaryPieces + "/4, Eleanor " + eleanorPieces
                + "/4, Bank coins " + bankCoins);
        return lines;
    }

    /**
     * Saves what is known as text.
     *
     * @return the text, in properties format
     */
    String save() {
        Properties properties = new Properties();
        for (Map.Entry<String, Integer> entry : bestiary.entrySet()) {
            properties.setProperty("bestiary." + entry.getKey(), String.valueOf(entry.getValue()));
        }
        for (Map.Entry<String, Set<String>> entry : accessoryPages.entrySet()) {
            List<String> sorted = new ArrayList<>(new java.util.TreeSet<>(entry.getValue()));
            String ids = String.join(",", sorted);
            properties.setProperty("accessories." + entry.getKey(), ids);
        }
        for (Pet pet : pets.values()) {
            String value = pet.level() + "," + pet.maxed() + "," + pet.skill() + "," + pet.tier();
            properties.setProperty("pet." + pet.type(), value);
        }
        properties.setProperty("pets_complete", String.valueOf(petsComplete));
        if (midasKnown) properties.setProperty("midas", String.valueOf(midasCoins));
        if (comboCoinsSeen >= 0) properties.setProperty("combo", String.valueOf(comboCoinsSeen));
        if (comboWisdomSeen >= 0) properties.setProperty("combo_wisdom", String.valueOf(comboWisdomSeen));
        properties.setProperty("active", activeType + "," + activeLevel + "," + activeTier);
        java.io.StringWriter writer = new java.io.StringWriter();
        try {
            properties.store(writer, "QTUtils coin data");
        } catch (java.io.IOException exception) {
            return "";
        }
        return writer.toString();
    }

    /**
     * Loads text written by {@link #save()}. Lines that cannot be read are skipped.
     *
     * @param text the saved text
     */
    void load(String text) {
        Properties properties = new Properties();
        try {
            properties.load(new java.io.StringReader(text));
        } catch (java.io.IOException exception) {
            return;
        }
        for (String key : properties.stringPropertyNames()) {
            String value = properties.getProperty(key);
            try {
                loadEntry(key, value);
            } catch (RuntimeException exception) {
                // A damaged line is skipped; the menus will teach it again.
            }
        }
        //Data saved before pages were tracked has no flag; pets read then count as complete
        String complete = properties.getProperty("pets_complete");
        petsComplete = (complete != null) ? Boolean.parseBoolean(complete) : !pets.isEmpty();
        dirty = false;
    }

    /**
     * Loads one saved entry.
     *
     * @param key   the property key
     * @param value the property value
     */
    private void loadEntry(String key, String value) {
        if (key.startsWith("bestiary.")) {
            bestiary.put(key.substring("bestiary.".length()), Integer.parseInt(value));
        } else if (key.startsWith("accessories.")) {
            Set<String> ids = new HashSet<>();
            for (String id : value.split(",")) {
                if (ACCESSORIES.containsKey(id)) ids.add(id);
            }
            accessoryPages.put(key.substring("accessories.".length()), ids);
        } else if (key.startsWith("pet.")) {
            String[] parts = value.split(",", -1);
            String type = key.substring("pet.".length());
            pets.put(type, new Pet(type, Integer.parseInt(parts[0]), Boolean.parseBoolean(parts[1]),
                    parts[2], parts[3]));
        } else if (key.equals("combo")) {
            comboCoinsSeen = Integer.parseInt(value);
        } else if (key.equals("combo_wisdom")) {
            comboWisdomSeen = Integer.parseInt(value);
        } else if (key.equals("midas")) {
            midasCoins = Integer.parseInt(value);
            midasKnown = true;
        } else if (key.equals("active")) {
            String[] parts = value.split(",", -1);
            activeType = parts[0];
            activeLevel = Integer.parseInt(parts[1]);
            activeTier = parts[2];
            // The pet may have changed while the game was closed.
            activeKnown = false;
        }
    }

    /**
     * Removes formatting codes.
     *
     * @param text the text
     * @return the plain text
     */
    private static String clean(String text) {
        return FORMATTING.matcher(text).replaceAll("").trim();
    }

    /**
     * Removes formatting codes from every line.
     *
     * @param lines the lines
     * @return the plain lines
     */
    private static List<String> cleanAll(List<String> lines) {
        List<String> plain = new ArrayList<>();
        for (String line : lines) {
            plain.add(clean(line));
        }
        return plain;
    }
}
