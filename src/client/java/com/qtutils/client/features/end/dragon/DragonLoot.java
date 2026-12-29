package com.qtutils.client.features.end.dragon;

import com.qtutils.client.features.end.Rarity;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Dragon loot quality and the drops that need it, from the SkyBlock wiki's Ender Dragon page:
 * quality is the base for your damage placement, plus 100 for each Summoning Eye you placed, plus
 * 100 times your damage over first place's. No game code.
 */
public final class DragonLoot {

    //Quality each eye you placed gives, and how many count
    public static final int EYE_QUALITY = 100;
    public static final int MAX_EYES = 8;
    //Quality from damage when you match first place
    public static final double DAMAGE_QUALITY = 100.0;

    /**
     * A drop that needs quality.
     *
     * @param name     its name; %s is replaced by the dragon's name for its armor
     * @param required the quality it needs
     * @param chance   its chance in percent, or per eye placed when {@code perEye}
     * @param perEye   whether the chance is per eye you placed
     * @param only     the dragons it drops from
     */
    public record Drop(String name, double required, double chance, boolean perEye, Set<DragonType> only) {

        /**
         * Returns the name for one dragon, such as Old Dragon Chestplate.
         *
         * @param type the dragon
         * @return the name
         */
        public String nameFor(DragonType type) {
            return name.contains("%s") ? String.format(Locale.ROOT, name, type.display()) : name;
        }

        /**
         * Returns the chance with your eyes, in percent.
         *
         * @param eyes the eyes you placed
         * @return the chance
         */
        public double chanceWith(int eyes) {
            return perEye ? chance * Math.max(0, Math.min(MAX_EYES, eyes)) : chance;
        }
    }

    private static final Set<DragonType> ALL = EnumSet.allOf(DragonType.class);
    private static final Set<DragonType> NOT_SUPERIOR = EnumSet.complementOf(EnumSet.of(DragonType.SUPERIOR));

    //Highest quality first
    public static final List<Drop> DROPS = List.of(
            new Drop("Legendary Ender Dragon Pet", 450, 0.025, true, ALL),
            new Drop("Power VII Book", 450, 1, false, EnumSet.of(DragonType.SUPERIOR)),
            new Drop("Epic Ender Dragon Pet", 449, 0.125, true, ALL),
            new Drop("Dragon Horn", 448, 30, false, EnumSet.of(DragonType.SUPERIOR)),
            new Drop("Aspect of the Dragons", 447, 3, true, NOT_SUPERIOR),
            new Drop("Dragon Claw", 446, 2, true, ALL),
            new Drop("%s Dragon Chestplate", 410, 30, false, ALL),
            new Drop("%s Dragon Leggings", 360, 30, false, ALL),
            new Drop("Dragon Scale", 296, 30, false, EnumSet.of(DragonType.YOUNG)),
            new Drop("%s Dragon Helmet", 295, 30, false, ALL),
            new Drop("%s Dragon Boots", 290, 30, false, ALL),
            new Drop("Travel Scroll to Dragon's Nest", 250, 35, false, EnumSet.of(DragonType.UNSTABLE)));

    /**
     * The rarity of an Ender Dragon pet that dropped.
     */
    public enum Pet {
        EPIC("Epic Ender Dragon Pet", Rarity.EPIC.rgb()),
        LEGENDARY("Legendary Ender Dragon Pet", Rarity.LEGENDARY.rgb());

        private final String display;
        private final int rgb;

        Pet(String display, int rgb) {
            this.display = display;
            this.rgb = rgb;
        }

        /**
         * Returns the name shown in the rare drop alert.
         *
         * @return the name
         */
        public String display() {
            return display;
        }

        /**
         * Returns the color of the pet's rarity.
         *
         * @return the color as RGB
         */
        public int rgb() {
            return rgb;
        }
    }

    private static final Pattern FORMATTING = Pattern.compile("\u00A7.");
    //A dropped pet's label; other players' pets are above level 1
    private static final String PET_LABEL = "[Lvl 1] Ender Dragon";

    private DragonLoot() {
    }

    /**
     * Returns the quality for a damage placement.
     *
     * @param position the placement, 0 if you did no damage
     * @param damage   your damage
     * @return the base quality
     */
    public static int baseQuality(int position, long damage) {
        if (position <= 0) return 0;
        if (position == 1) return 300;
        if (position == 2) return 250;
        if (position == 3) return 200;
        if (position == 4) return 125;
        if (position == 5) return 110;
        if (position <= 8) return 100;
        if (position <= 10) return 90;
        if (position <= 12) return 80;
        return damage >= 1 ? 70 : 10;
    }

    /**
     * Returns the quality from your eyes.
     *
     * @param eyes the eyes you placed
     * @return the quality
     */
    public static int eyeQuality(int eyes) {
        return EYE_QUALITY * Math.max(0, Math.min(MAX_EYES, eyes));
    }

    /**
     * Returns the quality from damage.
     *
     * @param damage      your damage
     * @param firstDamage first place's damage
     * @return the quality, 100 when you are first
     */
    public static double damageQuality(long damage, long firstDamage) {
        if (firstDamage <= 0 || damage <= 0) return 0;
        return DAMAGE_QUALITY * Math.min(1.0, (double) damage / firstDamage);
    }

    /**
     * Returns your loot quality.
     *
     * @param position    your placement
     * @param damage      your damage
     * @param firstDamage first place's damage
     * @param eyes        the eyes you placed
     * @return the quality
     */
    public static double quality(int position, long damage, long firstDamage, int eyes) {
        return baseQuality(position, damage) + eyeQuality(eyes) + damageQuality(damage, firstDamage);
    }

    /**
     * Returns the drops that need quality for one dragon, highest first.
     *
     * @param type the dragon
     * @return the drops
     */
    public static List<Drop> dropsFor(DragonType type) {
        List<Drop> drops = new ArrayList<>();
        for (Drop drop : DROPS) {
            if (type == null || drop.only().contains(type)) drops.add(drop);
        }
        return drops;
    }

    /**
     * Reads a loot label for a dropped Ender Dragon pet.
     *
     * @param label the label with its legacy color codes, such as {@code §7[Lvl 1] §6Ender Dragon}
     * @return the pet's rarity, or {@code null} if the label is not a dropped pet
     */
    public static Pet petIn(String label) {
        if (label == null) return null;
        if (!FORMATTING.matcher(label).replaceAll("").trim().equals(PET_LABEL)) return null;
        if (label.contains("\u00A76Ender Dragon")) return Pet.LEGENDARY;
        if (label.contains("\u00A75Ender Dragon")) return Pet.EPIC;
        return null;
    }

    /**
     * Writes a chance in percent without trailing zeros, such as 0.075% or 30%.
     *
     * @param percent the chance
     * @return the text
     */
    public static String formatChance(double percent) {
        String text = String.format(Locale.ROOT, "%.3f", percent).replaceAll("0+$", "").replaceAll("\\.$", "");
        return text + "%";
    }
}
