package com.qtutils.client.features.golem;

import com.qtutils.client.chat.QtChat;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;

/**
 * Builds the chat lines printed after the golem dies: the loot weight, with the drops it reaches
 * on hover, and the fight time with the player's damage per second.
 */
final class GolemReport {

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
     * @param damage    the player's damage
     * @param elapsed   how long the fight took in milliseconds
     * @param fromSpawn whether the time starts at the spawn
     * @return the line
     */
    static Component fightLine(long damage, long elapsed, boolean fromSpawn) {
        long dps = Math.round(FightClock.dps(damage, elapsed));
        String hoverText = (fromSpawn ? "From the golem rising to its death, in real seconds."
                : "From when you got there to the golem's death, in real seconds.\nYou arrived after it rose, so the whole fight was longer.")
                + "\nYour damage: " + ProtectorLoot.commas(damage)
                + "\nDPS = your damage / seconds";
        MutableComponent line = QtChat.line("Golem Fight: ");
        line.append(Component.literal(FightClock.format(elapsed)).withStyle(ChatFormatting.GOLD));
        if (!fromSpawn) line.append(Component.literal(" (since you arrived)").withStyle(ChatFormatting.GRAY));
        line.append(Component.literal("  Your DPS: ").withStyle(ChatFormatting.WHITE));
        line.append(Component.literal(ProtectorLoot.commas(dps)).withStyle(ChatFormatting.GOLD));
        line.setStyle(line.getStyle().withHoverEvent(new HoverEvent.ShowText(
                Component.literal(hoverText).withStyle(ChatFormatting.WHITE))));
        return line;
    }

    //A gray label and a white value on one line of the hover
    private static void part(MutableComponent hover, String label, String value) {
        hover.append(Component.literal(label).withStyle(ChatFormatting.GRAY));
        hover.append(Component.literal(value + "\n").withStyle(ChatFormatting.WHITE));
    }
}
