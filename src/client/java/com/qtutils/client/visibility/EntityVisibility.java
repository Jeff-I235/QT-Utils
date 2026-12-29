package com.qtutils.client.visibility;

import com.qtutils.client.featuremanager.core.Guard;
import com.qtutils.client.rules.TypeRules;
import net.minecraft.world.entity.Entity;

import java.util.function.BooleanSupplier;
import java.util.function.Predicate;

/**
 * Which entities, and which floating names, are not drawn. Anything that hides some adds a rule for
 * their type. A hidden entity stays in the world as normal.
 */
public final class EntityVisibility {

    private static final EntityVisibility SHARED = new EntityVisibility();

    private final TypeRules<Entity, Boolean> entities = new TypeRules<>();
    private final TypeRules<Entity, Boolean> nameTags = new TypeRules<>();

    private EntityVisibility() {
    }

    //The one instance the game uses
    public static EntityVisibility shared() {
        return SHARED;
    }

    /**
     * Adds a rule that hides entities.
     *
     * @param guard the guard of whatever adds it
     * @param type  the type of entity it is for
     * @param on    whether it applies at the moment, looked at once a tick
     * @param hides whether it hides this one, asked each time one is about to be drawn
     */
    public <T extends Entity> void hideEntities(Guard guard, Class<T> type, BooleanSupplier on, Predicate<? super T> hides) {
        entities.add(type, guard.condition(on), entity -> guard.test(() -> hides.test(entity)) ? true : null);
    }

    //Adds a rule that hides floating names, in the same way
    public <T extends Entity> void hideNameTags(Guard guard, Class<T> type, BooleanSupplier on, Predicate<? super T> hides) {
        nameTags.add(type, guard.condition(on), entity -> guard.test(() -> hides.test(entity)) ? true : null);
    }

    //Whether an entity is left out of the drawing
    public boolean hidesEntity(Entity entity) {
        return entities.answerFor(entity) != null;
    }

    //Whether an entity's floating name is left out of the drawing
    public boolean hidesNameTag(Entity entity) {
        return nameTags.answerFor(entity) != null;
    }

    //Called at the end of each client tick, after the features
    public void refresh() {
        entities.refresh();
        nameTags.refresh();
    }
}
