package com.qtutils.client.data;

/**
 * What the game is showing this tick. Features subscribe in their constructors with
 * {@code observeTabList}, {@code observeSidebar}, {@code observeEntities} or {@code observeChat};
 * anything that needs a value at another moment can ask here. Each source is read at most once per
 * tick, and not at all if nothing asks. Chat is passed on as each message arrives.
 */
public final class GameData {

    private static final GameData SHARED = new GameData();

    private final TabList tabList = new TabList();
    private final Sidebar sidebar = new Sidebar();
    private final Entities entities = new Entities();
    private final Chat chat = new Chat();
    private final ArrowOwners arrows = new ArrowOwners();

    private GameData() {
    }

    //The one instance the game uses
    public static GameData shared() {
        return SHARED;
    }

    //The tab list
    public TabList tabList() {
        return tabList;
    }

    //The sidebar
    public Sidebar sidebar() {
        return sidebar;
    }

    //The entities
    public Entities entities() {
        return entities;
    }

    //Incoming chat
    public Chat chat() {
        return chat;
    }

    //Whose each arrow is
    public ArrowOwners arrows() {
        return arrows;
    }

    //Called at the start of each client tick
    public void newTick() {
        tabList.expire();
        sidebar.expire();
        entities.expire();
    }
}
