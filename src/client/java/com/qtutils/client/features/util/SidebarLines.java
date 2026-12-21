package com.qtutils.client.features.util;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerScoreEntry;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * Reads the scoreboard on the right of the screen and the tab list as plain text lines.
 */
public final class SidebarLines {

    private SidebarLines() {
    }

    /**
     * Reads the sidebar rows as plain text. Only the team prefix and suffix are used where a team
     * exists, which keeps filler characters in the entry name out of the text.
     *
     * @param client the active Minecraft client instance
     * @return the sidebar rows, or an empty list
     */
    public static List<String> read(Minecraft client) {
        List<String> lines = new ArrayList<>();
        if (client.level == null) return lines;

        Scoreboard scoreboard = client.level.getScoreboard();
        Objective sidebar = scoreboard.getDisplayObjective(DisplaySlot.SIDEBAR);
        if (sidebar == null) return lines;

        Collection<PlayerScoreEntry> entries = scoreboard.listPlayerScores(sidebar);
        for (PlayerScoreEntry entry : entries) {
            String owner = entry.owner();
            PlayerTeam team = scoreboard.getPlayersTeam(owner);
            String middle = (team == null) ? owner : "";
            Component formatted = PlayerTeam.formatNameForTeam(team, Component.literal(middle));
            lines.add(plain(formatted));
        }
        return lines;
    }

    /**
     * Reads the tab list's display names as plain text.
     *
     * @param client the active Minecraft client instance
     * @return the lines, or an empty list
     */
    public static List<String> tab(Minecraft client) {
        List<String> lines = new ArrayList<>();
        ClientPacketListener connection = client.getConnection();
        if (connection == null) return lines;
        for (PlayerInfo entry : connection.getListedOnlinePlayers()) {
            Component name = entry.getTabListDisplayName();
            if (name != null) lines.add(plain(name));
        }
        return lines;
    }

    private static String plain(Component component) {
        String stripped = ChatFormatting.stripFormatting(component.getString());
        return stripped == null ? "" : stripped;
    }
}
