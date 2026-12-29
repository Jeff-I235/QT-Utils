package com.qtutils.client.record;

/**
 * Everything the recorder can write, each with its own switch. No game code.
 */
public enum RecordSource {

    ZEALOT(Group.TRACKER, "Zealot Replay Lines", "The lines the replay tool reads. Needs the Zealot Tracker on."),
    LOBBY_ZEALOTS(Group.TRACKER, "Lobby Zealot Lines", "Zealot deaths and where you are, to combine with another player's. Needs Lobby Zealots on."),

    ENTITIES(Group.VIEW, "Entities", "Each entity that appears, changes or goes, and who shot projectiles."),
    POSITIONS(Group.VIEW, "Positions", "Where you and nearby entities are, twice a second."),
    CHAT_SHOWN(Group.VIEW, "Chat", "Game messages and action bar, including ones another mod hides."),
    TAB_TEXT(Group.VIEW, "Tab List", "The tab list's text whenever it changes."),
    SIDEBAR(Group.VIEW, "Sidebar", "The scoreboard whenever it changes."),
    BOSS_BARS(Group.VIEW, "Boss Bars", "Boss bar names and fill."),
    MENUS(Group.VIEW, "Screens & Menus", "Each screen opened, with the items in menus."),
    INVENTORY(Group.VIEW, "Inventory", "Your items and held slot whenever they change."),
    BLOCKS_AROUND(Group.VIEW, "Blocks Around You", "Which blocks you can see near you, as you move."),
    CHUNK_TIMES(Group.VIEW, "Chunk Times", "How fast the world fills in after you join a lobby."),

    ENTITY_SPAWNS(Group.PACKETS, "Entity Spawns", "Entities added, removed and picked up."),
    ENTITY_MOVES(Group.PACKETS, "Entity Movement", "Moves, teleports and velocity. Large."),
    ENTITY_DATA(Group.PACKETS, "Entity Data", "Data, equipment, effects, animations and damage."),
    PARTICLES(Group.PACKETS, "Particles", "Every particle the server sends. Large."),
    SOUNDS(Group.PACKETS, "Sounds", "Every sound the server sends."),
    CHAT(Group.PACKETS, "Chat & Titles", "Chat, action bar, titles and boss bar packets."),
    TAB(Group.PACKETS, "Tab List Packets", "Player list, header and footer."),
    SCOREBOARD(Group.PACKETS, "Scoreboard", "Objectives, scores and teams."),
    CONTAINERS(Group.PACKETS, "Containers", "Menu and inventory packets."),
    BLOCKS(Group.PACKETS, "Blocks", "Block changes, explosions and level events."),
    CHUNKS(Group.PACKETS, "Chunks", "Which chunks load and unload."),
    PLAYER(Group.PACKETS, "Your Player", "Position, health, XP, cooldowns, joins and respawns."),
    SERVER_DATA(Group.PACKETS, "Mod Messages", "Custom payloads, such as the Hypixel Mod API."),
    TIME(Group.PACKETS, "Time & Ping", "Time updates, keep alives and pings."),
    OTHER(Group.PACKETS, "Everything Else", "Any packet not covered above."),

    SENT(Group.SENT, "Your Actions", "Every packet your game sends: clicks, commands, movement and more.");

    /**
     * The headings the sources are listed under.
     */
    public enum Group {
        TRACKER("Tracker"),
        VIEW("What You See"),
        PACKETS("Server Packets"),
        SENT("Sent By You");

        private final String title;

        Group(String title) {
            this.title = title;
        }

        //The heading
        public String title() {
            return title;
        }
    }

    private final Group group;
    private final String label;
    private final String description;

    RecordSource(Group group, String label, String description) {
        this.group = group;
        this.label = label;
        this.description = description;
    }

    //The heading it is listed under
    public Group group() {
        return group;
    }

    //The switch's name
    public String label() {
        return label;
    }

    //The line under the name
    public String description() {
        return description;
    }

    /**
     * Sorts a server packet into its source. A packet nothing here knows goes to {@link #OTHER},
     * so new ones are recorded without any change.
     *
     * @param name the packet's class name without its package, such as
     *             {@code ClientboundMoveEntityPacket$Pos}
     * @return the source
     */
    public static RecordSource forPacket(String name) {
        if (has(name, "Particle")) return PARTICLES;
        if (has(name, "Sound")) return SOUNDS;
        if (has(name, "SystemChat", "PlayerChat", "DisguisedChat", "DeleteChat", "ActionBar", "TitleText",
                "TitlesAnimation", "ClearTitles", "BossEvent")) return CHAT;
        if (has(name, "PlayerInfo", "TabList")) return TAB;
        if (has(name, "Objective", "SetScore", "ResetScore", "PlayerTeam")) return SCOREBOARD;
        if (has(name, "Container", "OpenScreen", "CursorItem", "PlayerInventory", "OpenBook", "OpenSign",
                "MountScreen", "MerchantOffers", "Dialog")) return CONTAINERS;
        if (has(name, "AddEntity", "RemoveEntities", "TakeItemEntity")) return ENTITY_SPAWNS;
        if (has(name, "MoveEntity", "TeleportEntity", "PositionSync", "RotateHead", "EntityMotion",
                "MoveVehicle", "MoveMinecart")) return ENTITY_MOVES;
        if (has(name, "EntityData", "SetEquipment", "Attributes", "MobEffect", "Passengers", "EntityLink",
                "Animate", "HurtAnimation", "EntityEvent", "DamageEvent", "ProjectilePower", "SetCamera")) {
            return ENTITY_DATA;
        }
        if (has(name, "BlockUpdate", "SectionBlocks", "BlockDestruction", "BlockEntityData", "BlockEvent",
                "BlockChangedAck", "LevelEvent", "Explode")) return BLOCKS;
        if (has(name, "Chunk", "LightUpdate", "SimulationDistance")) return CHUNKS;
        if (has(name, "PlayerPosition", "PlayerRotation", "SetHealth", "SetExperience", "PlayerAbilities",
                "HeldSlot", "Cooldown", "ClientboundLogin", "Respawn", "GameEvent", "PlayerCombat", "PlayerLookAt")) {
            return PLAYER;
        }
        if (has(name, "CustomPayload", "ServerData", "ServerLinks", "ReportDetails", "ResourcePack")) {
            return SERVER_DATA;
        }
        if (has(name, "SetTime", "KeepAlive", "Ping", "Pong", "Ticking")) return TIME;
        return OTHER;
    }

    private static boolean has(String name, String... parts) {
        for (String part : parts) {
            if (name.contains(part)) return true;
        }
        return false;
    }
}
