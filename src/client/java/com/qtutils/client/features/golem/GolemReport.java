package com.qtutils.client.features.golem;

import com.qtutils.client.chat.QtChat;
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
    static Component weightLine(ProtectorDeathReader.Result result) {
        MutableComponent value = Component.literal(ProtectorLoot.formatWeight(result.weight()));
        value.setStyle(Style.EMPTY.withColor(ChatFormatting.GOLD).withBold(true)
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
    static Component weightHover(ProtectorDeathReader.Result result) {
        int position = result.position();
        double weight = result.weight();
        String place = ProtectorLoot.ordinal(position);
        MutableComponent hover = Component.empty();
        hover.append(Component.literal("Loot Weight " + ProtectorLoot.formatWeight(weight) + "\n")
                .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        part(hover, "Base, " + place + " place: ", String.valueOf(ProtectorLoot.baseWeight(position, result.damage())));
        part(hover, "Zealots: ", String.valueOf(ProtectorLoot.countedZealots(result.zealots())));
        part(hover, "Damage: 50 \u00D7 " + ProtectorLoot.commas(result.damage()) + " / "
                        + ProtectorLoot.commas(result.firstDamage()) + " = ",
                ProtectorLoot.formatWeight(ProtectorLoot.damageWeight(result.damage(), result.firstDamage())));

        hover.append(Component.literal("\nDrops that need weight\n").withStyle(ChatFormatting.YELLOW));
        for (ProtectorLoot.WeightDrop drop : ProtectorLoot.WEIGHT_DROPS) {
            boolean met = weight >= drop.required();
            hover.append(Component.literal(met ? MET : MISSED).withStyle(met ? ChatFormatting.GREEN : ChatFormatting.RED));
            hover.append(Component.literal(drop.name()).withStyle(ChatFormatting.WHITE));
            hover.append(Component.literal("  " + Math.round(drop.required()) + " weight, " + drop.chance())
                    .withStyle(ChatFormatting.GRAY));
            if (!met) {
                hover.append(Component.literal("  (" + ProtectorLoot.formatWeight(drop.required() - weight) + " short)")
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
    static Component fightLine(ProtectorDeathReader.Result result, long elapsed, boolean fromSpawn) {
        long dps = Math.round(FightClock.dps(result.damage(), elapsed));
        MutableComponent line = QtChat.line("Golem Fight: ");
        line.append(Component.literal(FightClock.format(elapsed)).withStyle(ChatFormatting.GOLD));
        if (!fromSpawn) line.append(Component.literal(" (since you arrived)").withStyle(ChatFormatting.GRAY));
        line.append(Component.literal("  Your DPS: ").withStyle(ChatFormatting.WHITE));
        line.append(Component.literal(ProtectorLoot.commas(dps)).withStyle(ChatFormatting.GOLD));
        line.setStyle(line.getStyle().withHoverEvent(new HoverEvent.ShowText(topHover(result, elapsed, fromSpawn))));
        return line;
    }

    /**
     * Builds what shows over the fight line: the damage per second of the top three damagers.
     *
     * @param result    what the leaderboard said
     * @param elapsed   how long the fight took in milliseconds
     * @param fromSpawn whether the time starts at the spawn
     * @return the hover text
     */
    public static Component topHover(ProtectorDeathReader.Result result, long elapsed, boolean fromSpawn) {
        MutableComponent hover = Component.empty();
        hover.append(Component.literal("Top Damagers DPS").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        for (ProtectorDeathReader.Damager damager : result.top()) {
            boolean you = damager.place() == result.position();
            long dps = Math.round(FightClock.dps(damager.damage(), elapsed));
            hover.append(Component.literal("\n" + ProtectorLoot.ordinal(damager.place()) + " ").withStyle(ChatFormatting.GRAY));
            hover.append(Component.literal(damager.name()).withStyle(you ? ChatFormatting.YELLOW : ChatFormatting.WHITE));
            hover.append(Component.literal(": ").withStyle(ChatFormatting.GRAY));
            hover.append(Component.literal(ProtectorLoot.commas(dps)).withStyle(ChatFormatting.GOLD));
            hover.append(Component.literal(" (" + ProtectorLoot.commas(damager.damage()) + ")").withStyle(ChatFormatting.DARK_GRAY));
        }
        hover.append(Component.literal("\nTimed in server ticks, 20 a second.").withStyle(ChatFormatting.GRAY));
        if (!fromSpawn) {
            hover.append(Component.literal("\nTimed from when you arrived, so these run high.").withStyle(ChatFormatting.GRAY));
        }
        return hover;
    }

    /**
     * Builds the line that says how long stage 4 took.
     *
     * @param millis    the time from stage 4 to stage 5
     * @param fromStart whether stage 4 was seen from its start, rather than from joining the lobby
     * @return the line
     */
    static Component s4Line(long millis, boolean fromStart) {
        MutableComponent line = QtChat.line("S4 took ");
        line.append(Component.literal(FightClock.formatMinutes(millis)).withStyle(ChatFormatting.GOLD));
        if (!fromStart) line.append(Component.literal(" (since you joined)").withStyle(ChatFormatting.GRAY));
        return line;
    }

    //A gray label and a white value on one line of the hover
    private static void part(MutableComponent hover, String label, String value) {
        hover.append(Component.literal(label).withStyle(ChatFormatting.GRAY));
        hover.append(Component.literal(value + "\n").withStyle(ChatFormatting.WHITE));
    }
}
