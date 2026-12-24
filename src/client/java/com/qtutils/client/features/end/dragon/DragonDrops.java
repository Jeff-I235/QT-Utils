package com.qtutils.client.features.end.dragon;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Every item a dragon can drop, and how to read one from the floating loot label it shows, such as
 * {@code §5Old Dragon Fragment §8x12}. No game code.
 */
public final class DragonDrops {

    /**
     * The groups /qt dragonstats lists the items under.
     */
    public enum Group { PET, RARE, ARMOR, OTHER }

    /**
     * One kind of item.
     *
     * @param key     the key it is saved under
     * @param display its name
     * @param group   the group it is listed under
     * @param type    the dragon it belongs to, for fragments and armor, else {@code null}
     */
    public record Item(String key, String display, Group group, DragonType type) {}

    /**
     * One drop read from a label.
     *
     * @param item  what it is
     * @param count how many
     */
    public record Drop(Item item, int count) {}

    public static final Item EPIC_PET = new Item("epic_ender_dragon_pet", DragonLoot.Pet.EPIC.display(), Group.PET, null);
    public static final Item LEGENDARY_PET = new Item("legendary_ender_dragon_pet", DragonLoot.Pet.LEGENDARY.display(), Group.PET, null);
    public static final Item POWER_VII = new Item("power_vii", "Power VII Book", Group.RARE, null);
    public static final Item PEARLESCENT_DYE = new Item("pearlescent_dye", "Pearlescent Dye", Group.RARE, null);

    private static final String[] ARMOR_PIECES = {"Fragment", "Helmet", "Chestplate", "Leggings", "Boots"};
    private static final List<Item> ITEMS;
    private static final Map<String, Item> BY_NAME = new HashMap<>();
    private static final Map<String, Item> BY_KEY = new HashMap<>();

    static {
        List<Item> items = new ArrayList<>();
        items.add(EPIC_PET);
        items.add(LEGENDARY_PET);
        items.add(new Item("aspect_of_the_dragons", "Aspect of the Dragons", Group.RARE, null));
        items.add(new Item("dragon_claw", "Dragon Claw", Group.RARE, null));
        items.add(new Item("dragon_horn", "Dragon Horn", Group.RARE, null));
        items.add(new Item("dragon_scale", "Dragon Scale", Group.RARE, null));
        items.add(new Item("travel_scroll", "Travel Scroll to Dragon's Nest", Group.RARE, null));
        items.add(POWER_VII);
        items.add(PEARLESCENT_DYE);
        for (DragonType type : DragonType.values()) {
            for (String piece : ARMOR_PIECES) {
                String key = type.name().toLowerCase(Locale.ROOT) + "_" + piece.toLowerCase(Locale.ROOT);
                items.add(new Item(key, type.display() + " Dragon " + piece, Group.ARMOR, type));
            }
        }
        items.add(new Item("ender_pearl", "Ender Pearl", Group.OTHER, null));
        items.add(new Item("enchanted_ender_pearl", "Enchanted Ender Pearl", Group.OTHER, null));
        ITEMS = Collections.unmodifiableList(items);
        for (Item item : ITEMS) {
            BY_KEY.put(item.key(), item);
            if (item.group() != Group.PET) BY_NAME.put(item.display().toLowerCase(Locale.ROOT), item);
        }
        //The other names a label may use
        BY_NAME.put("travel scroll to the dragon's nest", BY_KEY.get("travel_scroll"));
        BY_NAME.put("enchanted book", POWER_VII);
        BY_NAME.put("power vii", POWER_VII);
    }

    private static final Pattern FORMATTING = Pattern.compile("\u00A7.");
    //A count behind the name: "Ender Pearl x3", "Ender Pearl (3)"
    private static final Pattern COUNT_LAST = Pattern.compile("^(.+?)\\s*(?:x\\s*(\\d[\\d,]*)|\\((\\d[\\d,]*)\\))$");
    //A count in front of the name: "3x Ender Pearl"
    private static final Pattern COUNT_FIRST = Pattern.compile("^(\\d[\\d,]*)\\s*x\\s+(.+)$");

    private DragonDrops() {
    }

    /**
     * Returns every item, in the order /qt dragonstats lists them.
     *
     * @return the items
     */
    public static List<Item> items() {
        return ITEMS;
    }

    /**
     * Finds an item by the key it is saved under.
     *
     * @param key the key
     * @return the item, or {@code null}
     */
    public static Item byKey(String key) {
        return BY_KEY.get(key);
    }

    /**
     * Reads one loot label.
     *
     * @param label the label with its legacy color codes
     * @return the drop, or {@code null} if it is not dragon loot
     */
    public static Drop parse(String label) {
        if (label == null) return null;
        DragonLoot.Pet pet = DragonLoot.petIn(label);
        if (pet != null) return new Drop(pet == DragonLoot.Pet.LEGENDARY ? LEGENDARY_PET : EPIC_PET, 1);
        String plain = FORMATTING.matcher(label).replaceAll("").trim();
        int count = 1;
        String name = plain;
        Matcher last = COUNT_LAST.matcher(plain);
        Matcher first = COUNT_FIRST.matcher(plain);
        if (last.matches()) {
            name = last.group(1);
            count = number(last.group(2) != null ? last.group(2) : last.group(3));
        } else if (first.matches()) {
            count = number(first.group(1));
            name = first.group(2);
        }
        Item item = BY_NAME.get(name.trim().toLowerCase(Locale.ROOT));
        if (item == null || count <= 0) return null;
        return new Drop(item, count);
    }

    private static int number(String digits) {
        try {
            return Math.min(1_000_000, Integer.parseInt(digits.replace(",", "")));
        } catch (NumberFormatException exception) {
            return 0;
        }
    }
}
