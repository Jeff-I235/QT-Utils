package com.qtutils.client.visibility;

import net.minecraft.world.entity.Entity;

import java.util.function.BooleanSupplier;
import java.util.function.Predicate;

/**
 * Which entities, and which floating names, are not drawn. Anything that hides some adds a rule for
 * their type. A hidden entity stays in the world as normal.
 */
public final class EntityVisibility {

    private static final EntityVisibility SHARED = new EntityVisibility();

    private final HideRules<Entity> entities = new HideRules<>();
    private final HideRules<Entity> nameTags = new HideRules<>();

    private EntityVisibility() {
    }

    //The one instance the game uses
    public static EntityVisibility shared() {
        return SHARED;
    }

    /**
     * Adds a rule that hides entities.
     *
     * @param type  the type of entity it is for
     * @param on    whether it applies at the moment, looked at once a tick
     * @param hides whether it hides this one, asked each time one is about to be drawn
     */
    public <T extends Entity> void hideEntities(Class<T> type, BooleanSupplier on, Predicate<? super T> hides) {
        entities.add(type, on, hides);
    }

    //Adds a rule that hides floating names, in the same way
    public <T extends Entity> void hideNameTags(Class<T> type, BooleanSupplier on, Predicate<? super T> hides) {
        nameTags.add(type, on, hides);
    }

    //Whether an entity is left out of the drawing
    public boolean hidesEntity(Entity entity) {
        return entities.hides(entity);
    }

    //Whether an entity's floating name is left out of the drawing
    public boolean hidesNameTag(Entity entity) {
        return nameTags.hides(entity);
    }

    //Called at the end of each client tick, after the features
    public void refresh() {
        entities.refresh();
        nameTags.refresh();
    }
}
