package com.qtutils.client.data;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerScoreEntry;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The scoreboard on the right of the screen as plain text, shared by everything that reads it.
 */
public final class Sidebar {

    private final TickValue<Objective> objective = new TickValue<>(Sidebar::readObjective);
    private final TickValue<List<String>> lines = new TickValue<>(this::readLines);

    Sidebar() {
    }

    //Whether a sidebar is showing
    public boolean present() {
        return objective.get() != null;
    }

    //The sidebar's title, or an empty string
    public String title() {
        Objective sidebar = objective.get();
        return sidebar == null ? "" : plain(sidebar.getDisplayName());
    }

    //Whether the title says this is SkyBlock; false while no sidebar is showing
    public boolean isSkyBlock() {
        return title().toUpperCase(Locale.ROOT).contains("SKYBLOCK");
    }

    //The sidebar's rows
    public List<String> lines() {
        return lines.get();
    }

    void expire() {
        objective.expire();
        lines.expire();
    }

    private static Objective readObjective() {
        Minecraft client = Minecraft.getInstance();
        if (client.level == null) return null;
        return client.level.getScoreboard().getDisplayObjective(DisplaySlot.SIDEBAR);
    }

    //Only the team prefix and suffix are used where a team exists, which keeps filler characters in the entry name out of the text
    private List<String> readLines() {
        List<String> found = new ArrayList<>();
        Objective sidebar = objective.get();
        if (sidebar == null) return found;
        Scoreboard scoreboard = sidebar.getScoreboard();
        for (PlayerScoreEntry entry : scoreboard.listPlayerScores(sidebar)) {
            String owner = entry.owner();
            PlayerTeam team = scoreboard.getPlayersTeam(owner);
            String middle = team == null ? owner : "";
            found.add(plain(PlayerTeam.formatNameForTeam(team, Component.literal(middle))));
        }
        return found;
    }

    private static String plain(Component component) {
        String stripped = ChatFormatting.stripFormatting(component.getString());
        return stripped == null ? "" : stripped;
    }
}
