package com.qtutils.client.features.highlight;

import com.qtutils.client.featuremanager.core.Guard;
import com.qtutils.client.rules.TypeRules;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;

import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Where features say which entities to highlight. The glow comes from the game's own outline
 * drawing and the box from its debug shapes, both hooked by mixins that ask here, so a feature only
 * adds a rule for its type of entity. Which entities are highlighted is worked out once a tick, since
 * the game asks about each one several times a frame.
 */
public final class Highlights {

    private static final TypeRules<Entity, Supplier<HighlightStyle>> RULES = new TypeRules<>();
    //The entities highlighted this tick
    private static volatile Map<Entity, Supplier<HighlightStyle>> highlighted = Map.of();

    private static final HighlightStyle NONE = new HighlightStyle(HighlightMode.OFF, 0, false);

    private Highlights() {
    }

    /**
     * Adds a rule. The first rule that wants an entity wins.
     *
     * @param guard the guard of whatever adds it
     * @param type  the type of entity it is for
     * @param on    whether it applies at the moment, looked at once a tick
     * @param style gives an entity's style, or {@code null} to leave it alone, asked once a tick
     */
    public static <T extends Entity> void add(Guard guard, Class<T> type, BooleanSupplier on,
                                              Function<? super T, HighlightStyle> style) {
        RULES.add(type, guard.condition(on), entity -> {
            HighlightStyle found = guard.ask(null, () -> style.apply(entity));
            return found != null && found.active() ? () -> found : null;
        });
    }

    /**
     * Adds a rule for a color that moves.
     *
     * @param guard the guard of whatever adds it
     * @param type  the type of entity it is for
     * @param on    whether it applies at the moment, looked at once a tick
     * @param style gives what an entity's style is read from every frame, never off, or {@code null}
     *              to leave it alone, asked once a tick
     */
    public static <T extends Entity> void addMoving(Guard guard, Class<T> type, BooleanSupplier on,
                                                    Function<? super T, Supplier<HighlightStyle>> style) {
        RULES.add(type, guard.condition(on), entity -> {
            Supplier<HighlightStyle> found = guard.ask(null, () -> style.apply(entity));
            return found == null ? null : () -> guard.ask(NONE, found);
        });
    }

    //How an entity is highlighted, or null if it is not
    public static HighlightStyle styleFor(Entity entity) {
        Supplier<HighlightStyle> style = highlighted.get(entity);
        return style == null ? null : style.get();
    }

    //Goes over the highlighted entities only
    public static void forEach(BiConsumer<Entity, HighlightStyle> action) {
        highlighted.forEach((entity, style) -> action.accept(entity, style.get()));
    }

    //Called at the end of each client tick, after the features. The world is null outside of one
    public static void refresh(ClientLevel level) {
        RULES.refresh();
        highlighted = level == null ? Map.of() : RULES.answersFor(level.entitiesForRendering());
    }
}
