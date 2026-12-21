package com.qtutils.client.features.end.dragon;

import com.qtutils.client.chat.QtChat;
import com.qtutils.client.features.end.boss.BossLeaderboardReader;
import com.qtutils.client.features.end.boss.BossReport;
import com.qtutils.client.features.end.boss.BossText;
import com.qtutils.client.features.end.boss.FightClock;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;

/**
 * Builds the chat lines printed after a dragon dies: the loot quality, with the drops it reaches
 * for that dragon on hover, and the fight time with the player's damage per second, with the top
 * three damagers' on hover.
 */
final class DragonReport {

    private static final String MET = "\u2714 ";
    private static final String MISSED = "\u2718 ";

    private DragonReport() {
    }

    /**
     * Builds the loot quality line.
     *
     * @param result what the leaderboard said
     * @param type   the dragon, or {@code null} if its spawn was not seen
     * @param eyes   the eyes you placed
     * @return the line
     */
    static Component qualityLine(BossLeaderboardReader.Result result, DragonType type, int eyes) {
        double quality = DragonLoot.quality(result.position(), result.damage(), result.firstDamage(), eyes);
        MutableComponent value = Component.literal(BossText.formatWeight(quality));
        value.setStyle(Style.EMPTY.withColor(BossReport.primary()).withBold(true)
                .withHoverEvent(new HoverEvent.ShowText(qualityHover(result, type, eyes, quality))));
        return QtChat.line(name(type) + " Loot Quality: ").append(value);
    }

    /**
     * Builds what shows over the quality: how it adds up, and the drops that need quality with
     * whether it was enough and your chance.
     *
     * @param result  what the leaderboard said
     * @param type    the dragon, or {@code null}
     * @param eyes    the eyes you placed
     * @param quality the quality
     * @return the hover text
     */
    static Component qualityHover(BossLeaderboardReader.Result result, DragonType type, int eyes, double quality) {
        int position = result.position();
        MutableComponent hover = Component.empty();
        hover.append(Component.literal("Loot Quality " + BossText.formatWeight(quality) + "\n")
                .withStyle(style -> style.withColor(BossReport.primary()).withBold(true)));
        BossReport.part(hover, "Base, " + BossText.ordinal(position) + " place: ",
                String.valueOf(DragonLoot.baseQuality(position, result.damage())));
        BossReport.part(hover, "Eyes: " + eyes + " \u00D7 " + DragonLoot.EYE_QUALITY + " = ", String.valueOf(DragonLoot.eyeQuality(eyes)));
        BossReport.part(hover, "Damage: 100 \u00D7 " + BossText.commas(result.damage()) + " / "
                        + BossText.commas(result.firstDamage()) + " = ",
                BossText.formatWeight(DragonLoot.damageQuality(result.damage(), result.firstDamage())));

        hover.append(Component.literal("\nDrops that need quality" + (type == null ? "" : ", " + type.display() + " Dragon"))
                .withStyle(ChatFormatting.YELLOW));
        for (DragonLoot.Drop drop : DragonLoot.dropsFor(type)) {
            boolean met = quality >= drop.required();
            hover.append(Component.literal("\n" + (met ? MET : MISSED)).withStyle(met ? ChatFormatting.GREEN : ChatFormatting.RED));
            hover.append(Component.literal(type == null ? drop.name().replace("%s ", "") : drop.nameFor(type))
                    .withStyle(ChatFormatting.WHITE));
            hover.append(Component.literal("  " + Math.round(drop.required()) + ", "
                    + DragonLoot.formatChance(drop.chanceWith(eyes))).withStyle(ChatFormatting.GRAY));
        }
        return hover;
    }

    /**
     * Builds the fight line.
     *
     * @param result  what the leaderboard said
     * @param type    the dragon, or {@code null}
     * @param elapsed how long the fight took in milliseconds
     * @return the line
     */
    static Component fightLine(BossLeaderboardReader.Result result, DragonType type, long elapsed) {
        double dps = FightClock.dps(result.damage(), elapsed);
        MutableComponent line = QtChat.line(name(type) + " Fight: ");
        line.append(Component.literal(FightClock.format(elapsed)).withStyle(ChatFormatting.GOLD));
        line.append(Component.literal("  Your DPS: ").withStyle(ChatFormatting.WHITE));
        line.append(Component.literal(BossText.dps(dps)).withColor(BossReport.primary()));
        line.setStyle(line.getStyle().withHoverEvent(new HoverEvent.ShowText(BossReport.topHover(result, elapsed, true))));
        return line;
    }

    //"Old Dragon", or "Dragon" when the spawn was not seen
    private static String name(DragonType type) {
        return type == null ? "Dragon" : type.display() + " Dragon";
    }

}
