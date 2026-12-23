package com.qtutils.client.features.highlight;

import com.qtutils.client.rules.TypeRules;
import net.minecraft.world.entity.Entity;

import java.util.function.BooleanSupplier;
import java.util.function.Function;

/**
 * Where features say which entities to highlight. The glow comes from the game's own outline
 * drawing and the box from its debug shapes, both hooked by mixins that ask here, so a feature only
 * adds a rule for its type of entity.
 */
public final class Highlights {

    private static final TypeRules<Entity, HighlightStyle> RULES = new TypeRules<>();

    private Highlights() {
    }

    /**
     * Adds a rule. The first rule that wants an entity wins.
     *
     * @param type  the type of entity it is for
     * @param on    whether it applies at the moment, looked at once a tick
     * @param style gives an entity's style, or {@code null} to leave it alone, asked every frame
     */
    public static <T extends Entity> void add(Class<T> type, BooleanSupplier on,
                                              Function<? super T, HighlightStyle> style) {
        RULES.add(type, on, entity -> {
            HighlightStyle found = style.apply(entity);
            return found != null && found.active() ? found : null;
        });
    }

    //How an entity is highlighted, or null if it is not
    public static HighlightStyle styleFor(Entity entity) {
        return RULES.answerFor(entity);
    }

    //Whether nothing is highlighted at the moment, so there is no need to look at the entities
    public static boolean isIdle() {
        return RULES.isIdle();
    }

    //Called at the end of each client tick, after the features
    public static void refresh() {
        RULES.refresh();
    }
}
