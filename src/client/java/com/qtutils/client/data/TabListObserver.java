package com.qtutils.client.data;

//Something that wants the tab list each tick
@FunctionalInterface
public interface TabListObserver {

    /**
     * Called once a tick, before the subscribing feature's own tick.
     *
     * @param tabList this tick's tab list, read only if asked for
     */
    void onTabList(TabList tabList);
}
