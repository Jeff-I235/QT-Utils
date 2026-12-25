package com.qtutils.client.features.end.golem;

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
 * Builds the chat lines printed after the golem dies: the loot weight, with the drops it reaches
 * on hover, and the fight time with the player's damage per second, with the top three damagers'
 * damage per second on hover.
 */
public final class GolemReport {

    private static final String MET = "\u2714 ";
    private static final String MISSED = "\u2718 ";

    private GolemReport() {
    }

    /**
     * Builds the loot weight line.
     *
     * @param result what the leaderboard said
     * @return the line
     */
    static Component weightLine(BossLeaderboardReader.Result result) {
        MutableComponent value = Component.literal(BossText.formatWeight(ProtectorLoot.weight(result)));
        value.setStyle(Style.EMPTY.withColor(BossReport.primary()).withBold(true)
                .withHoverEvent(new HoverEvent.ShowText(weightHover(result))));
        return QtChat.line("Golem Loot Weight: ").append(value);
    }

    /**
     * Builds what shows over the weight: how it adds up, and the drops that need weight with
     * whether it was enough.
     *
     * @param result what the leaderboard said
     * @return the hover text
     */
    static Component weightHover(BossLeaderboardReader.Result result) {
        int position = result.position();
        double weight = ProtectorLoot.weight(result);
        String place = BossText.ordinal(position);
        MutableComponent hover = Component.empty();
        hover.append(Component.literal("Loot Weight " + BossText.formatWeight(weight) + "\n")
                .withStyle(style -> style.withColor(BossReport.primary()).withBold(true)));
        BossReport.part(hover, "Base, " + place + " place: ", String.valueOf(ProtectorLoot.baseWeight(position, result.damage())));
        BossReport.part(hover, "Zealots: ", String.valueOf(ProtectorLoot.countedZealots(result.zealots())));
        BossReport.part(hover, "Damage: 50 \u00D7 " + BossText.commas(result.damage()) + " / "
                        + BossText.commas(result.firstDamage()) + " = ",
                BossText.formatWeight(ProtectorLoot.damageWeight(result.damage(), result.firstDamage())));

        hover.append(Component.literal("\nDrops that need weight\n").withStyle(ChatFormatting.YELLOW));
        for (ProtectorLoot.WeightDrop drop : ProtectorLoot.WEIGHT_DROPS) {
            boolean met = weight >= drop.required();
            hover.append(Component.literal(met ? MET : MISSED).withStyle(met ? ChatFormatting.GREEN : ChatFormatting.RED));
            hover.append(Component.literal(drop.name()).withStyle(ChatFormatting.WHITE));
            hover.append(Component.literal("  " + Math.round(drop.required()) + " weight, " + drop.chance())
                    .withStyle(ChatFormatting.GRAY));
            if (!met) {
                hover.append(Component.literal("  (" + BossText.formatWeight(drop.required() - weight) + " short)")
                        .withStyle(ChatFormatting.RED));
            }
            hover.append(drop == ProtectorLoot.WEIGHT_DROPS.get(ProtectorLoot.WEIGHT_DROPS.size() - 1) ? "" : "\n");
        }
        return hover;
    }

    /**
     * Builds the fight line.
     *
     * @param result    what the leaderboard said
     * @param elapsed   how long the fight took in milliseconds
     * @param fromSpawn whether the time starts at the spawn
     * @return the line
     */
    static Component fightLine(BossLeaderboardReader.Result result, long elapsed, boolean fromSpawn) {
        double dps = FightClock.dps(result.damage(), elapsed);
        MutableComponent line = QtChat.line("Golem Fight: ");
        line.append(Component.literal(FightClock.format(elapsed)).withStyle(ChatFormatting.GOLD));
        if (!fromSpawn) line.append(Component.literal(" (since you arrived)").withStyle(ChatFormatting.GRAY));
        line.append(Component.literal("  Your DPS: ").withStyle(ChatFormatting.WHITE));
        line.append(Component.literal(BossText.dps(dps)).withColor(BossReport.primary()));
        line.setStyle(line.getStyle().withHoverEvent(new HoverEvent.ShowText(BossReport.topHover(result, elapsed, fromSpawn))));
        return line;
    }

    /**
     * Builds the line that says how long stage 4 took.
     *
     * @param millis    the time from stage 4 to stage 5
     * @param fromStart whether stage 4 was seen from its start, rather than from joining the lobby
     * @param shared    whether the time came from another player
     * @return the line
     */
    static Component s4Line(long millis, boolean fromStart, boolean shared) {
        MutableComponent line = QtChat.line("S4 took ");
        line.append(Component.literal(FightClock.formatMinutes(millis)).withStyle(ChatFormatting.GOLD));
        if (!fromStart) {
            String since = shared ? " (since another player joined)" : " (since you joined)";
            line.append(Component.literal(since).withStyle(ChatFormatting.GRAY));
        }
        return line;
    }

}
