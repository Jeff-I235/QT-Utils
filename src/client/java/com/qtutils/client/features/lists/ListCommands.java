package com.qtutils.client.features.lists;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.qtutils.client.chat.QtChat;
import com.qtutils.client.gui.ListsScreen;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;

/**
 * The commands of the lists, under {@code /qt}: they open a tab, add a waypoint, or open the Players tab with a player added.
 */
public final class ListCommands {

    private static final String INPUT = "waypoint";
    private static final String NAME = "name";

    private ListCommands() {
    }

    /**
     * Adds the commands under {@code /qt} or {@code /qtutils}.
     *
     * @param root the command
     */
    public static void addTo(LiteralArgumentBuilder<FabricClientCommandSource> root) {
        for (String name : new String[] {"binds", "keybinds"}) {
            root.then(ClientCommands.literal(name).executes(context -> open(new ListsScreen(null, ListsScreen.Tab.KEYBINDS))));
        }
        for (String name : new String[] {"wp", "waypoint"}) {
            root.then(ClientCommands.literal(name)
                    .executes(context -> open(new ListsScreen(null, ListsScreen.Tab.WAYPOINTS)))
                    .then(ClientCommands.literal("add")
                            .executes(context -> addWaypoint(""))
                            .then(ClientCommands.argument(INPUT, StringArgumentType.greedyString())
                                    .executes(context -> addWaypoint(StringArgumentType.getString(context, INPUT))))));
        }
        root.then(ClientCommands.literal("players")
                .executes(context -> open(new ListsScreen(null, ListsScreen.Tab.PLAYERS)))
                .then(ClientCommands.literal("add")
                        .then(ClientCommands.argument(NAME, StringArgumentType.word()).executes(ListCommands::addPlayer))));
    }

    public static void showHelp() {
        QtChat.commandHelp("/qt keybinds", "Edit your keybinds (same as /qt binds)");
        QtChat.commandHelp("/qt wp", "Edit your waypoints (same as /qt waypoint)");
        QtChat.commandHelp("/qt wp add [x y z] [name] [name=on|off] [beam=on|off]", "Add a waypoint, where you stand unless you give a place");
        QtChat.commandHelp("/qt players", "Edit the players you get told about");
        QtChat.commandHelp("/qt players add <name>", "Add a player and open the list");
    }

    //The chat closes after the command, so the window opens after that
    private static int open(ListsScreen screen) {
        Minecraft client = Minecraft.getInstance();
        client.execute(() -> client.gui.setScreen(screen));
        return 1;
    }

    private static int addWaypoint(String text) {
        WaypointInput input = WaypointInput.read(text);
        if (input.error() != null) {
            QtChat.info(input.error());
            return 0;
        }
        String island = Waypoints.currentIsland();
        Minecraft client = Minecraft.getInstance();
        if (island == null || client.player == null) {
            QtChat.info("Can't add a waypoint: the tab list does not say which island this is.");
            return 0;
        }
        int[] place = input.place();
        Waypoint waypoint = Waypoints.add(island, place == null ? client.player.getOnPos() : new BlockPos(place[0], place[1], place[2]));
        if (!input.name().isEmpty()) waypoint.name = input.name();
        waypoint.showName = input.showName();
        waypoint.beam = input.beam();
        ListStore.shared().save();
        QtChat.info("Added " + waypoint.name + " at " + waypoint.x + ", " + waypoint.y + ", " + waypoint.z + ".");
        return 1;
    }

    private static int addPlayer(CommandContext<FabricClientCommandSource> context) {
        String name = StringArgumentType.getString(context, NAME);
        if (!WatchedPlayer.isName(name)) {
            QtChat.info("That is not a Minecraft name.");
            return 0;
        }
        WatchedPlayer player = WatchedPlayer.find(ListStore.shared().players(), name);
        if (player == null) {
            player = new WatchedPlayer();
            player.name = name;
            ListStore.shared().players().add(player);
            ListStore.shared().save();
        }
        return open(ListsScreen.forEntry(ListsScreen.Tab.PLAYERS, player));
    }
}
