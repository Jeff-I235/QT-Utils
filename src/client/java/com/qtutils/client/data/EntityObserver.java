package com.qtutils.client.data;

//Something that wants the entities each tick
@FunctionalInterface
public interface EntityObserver {

    /**
     * Called once a tick, before the subscribing feature's own tick.
     *
     * @param entities this tick's entities, read only if asked for
     */
    void onEntities(Entities entities);
}
