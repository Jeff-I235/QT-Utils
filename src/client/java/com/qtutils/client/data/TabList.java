package com.qtutils.client.data;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * The tab list's display names as plain text, shared by everything that reads them.
 */
public final class TabList {

    /**
     * One row of the tab list.
     *
     * @param entry the game's entry, which stays the same object while the row does
     * @param text  the display name without formatting, trimmed
     */
    public record Line(PlayerInfo entry, String text) {}

    private static final String AREA_PREFIX = "Area:";

    private final TickValue<List<Line>> lines = new TickValue<>(TabList::read);
    private final TickValue<List<String>> texts = new TickValue<>(() -> lines().stream().map(Line::text).toList());

    TabList() {
    }

    //Every row that has a display name
    public List<Line> lines() {
        return lines.get();
    }

    //The text of every row
    public List<String> texts() {
        return texts.get();
    }

    //The row that names the area, or null if there is none
    public Line areaLine() {
        for (Line line : lines()) {
            if (line.text().startsWith(AREA_PREFIX)) return line;
        }
        return null;
    }

    //The area the tab list names, such as "The End", or null
    public String area() {
        Line line = areaLine();
        return line == null ? null : areaName(line);
    }

    /**
     * Returns the area named by a row from {@link #areaLine}.
     *
     * @param line the area row
     * @return the area's name
     */
    public static String areaName(Line line) {
        return line.text().substring(AREA_PREFIX.length()).trim();
    }

    //Whether there is a server connection to have a tab list
    public boolean connected() {
        return Minecraft.getInstance().getConnection() != null;
    }

    //Forgets this tick's rows, for a reader that needs the list as it is right now
    public void expire() {
        lines.expire();
        texts.expire();
    }

    private static List<Line> read() {
        ClientPacketListener connection = Minecraft.getInstance().getConnection();
        List<Line> found = new ArrayList<>();
        if (connection == null) return found;
        for (PlayerInfo entry : connection.getListedOnlinePlayers()) {
            Component name = entry.getTabListDisplayName();
            if (name == null) continue;
            String text = ChatFormatting.stripFormatting(name.getString());
            found.add(new Line(entry, text == null ? "" : text.trim()));
        }
        return found;
    }
}
