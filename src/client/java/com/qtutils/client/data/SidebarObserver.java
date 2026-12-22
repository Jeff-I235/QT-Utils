package com.qtutils.client.data;

//Something that wants the sidebar each tick
@FunctionalInterface
public interface SidebarObserver {

    /**
     * Called once a tick, before the subscribing feature's own tick.
     *
     * @param sidebar this tick's sidebar, read only if asked for
     */
    void onSidebar(Sidebar sidebar);
}
