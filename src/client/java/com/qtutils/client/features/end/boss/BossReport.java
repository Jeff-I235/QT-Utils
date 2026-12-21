package com.qtutils.client.features.end.boss;

import com.qtutils.client.gui.model.GuiTheme;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/**
 * The pieces of the golem's and the dragons' chat reports that are alike: the top damagers' damage
 * per second shown over the fight line, a gray label with a white value, and the theme's primary
 * color the weight, quality and DPS values are shown in.
 */
public final class BossReport {

    private BossReport() {
    }

    /**
     * Builds what shows over the fight line: the damage per second of the top three damagers.
     *
     * @param result    what the leaderboard said
     * @param elapsed   how long the fight took in milliseconds
     * @param fromSpawn whether the time starts at the spawn
     * @return the hover text
     */
    public static Component topHover(BossLeaderboardReader.Result result, long elapsed, boolean fromSpawn) {
        MutableComponent hover = Component.empty();
        hover.append(Component.literal("Top Damagers DPS").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        for (BossLeaderboardReader.Damager damager : result.top()) {
            boolean you = damager.place() == result.position();
            double dps = FightClock.dps(damager.damage(), elapsed);
            hover.append(Component.literal("\n" + BossText.ordinal(damager.place()) + " ").withStyle(ChatFormatting.GRAY));
            hover.append(Component.literal(damager.name()).withStyle(you ? ChatFormatting.YELLOW : ChatFormatting.WHITE));
            hover.append(Component.literal(": ").withStyle(ChatFormatting.GRAY));
            hover.append(Component.literal(BossText.dps(dps)).withColor(primary()));
            hover.append(Component.literal(" (" + BossText.commas(damager.damage()) + ")").withStyle(ChatFormatting.DARK_GRAY));
        }
        hover.append(Component.literal("\nTimed in server ticks, 20 a second.").withStyle(ChatFormatting.GRAY));
        if (!fromSpawn) {
            hover.append(Component.literal("\nTimed from when you arrived, so these run high.").withStyle(ChatFormatting.GRAY));
        }
        return hover;
    }

    /**
     * Adds a gray label and a white value on one line of a hover.
     *
     * @param hover the hover text
     * @param label the label
     * @param value the value
     */
    public static void part(MutableComponent hover, String label, String value) {
        hover.append(Component.literal(label).withStyle(ChatFormatting.GRAY));
        hover.append(Component.literal(value + "\n").withStyle(ChatFormatting.WHITE));
    }

    /**
     * Returns the theme's primary color, which weight, quality and DPS values are shown in.
     *
     * @return the color as RGB
     */
    public static int primary() {
        return GuiTheme.current().accent() & 0xFFFFFF;
    }
}
