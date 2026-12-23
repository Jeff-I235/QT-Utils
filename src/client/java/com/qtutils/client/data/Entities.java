package com.qtutils.client.data;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * The entities the client knows about, listed once per tick and shared by everything that reads them.
 */
public final class Entities implements Iterable<Entity> {

    private final TickValue<List<Entity>> entities = new TickValue<>(Entities::read);

    Entities() {
    }

    @Override
    public Iterator<Entity> iterator() {
        return entities.get().iterator();
    }

    void expire() {
        entities.expire();
    }

    private static List<Entity> read() {
        ClientLevel level = Minecraft.getInstance().level;
        List<Entity> found = new ArrayList<>();
        if (level == null) return found;
        for (Entity entity : level.entitiesForRendering()) found.add(entity);
        return found;
    }
}
