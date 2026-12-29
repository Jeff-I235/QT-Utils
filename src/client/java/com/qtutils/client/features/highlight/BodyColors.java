package com.qtutils.client.features.highlight;

import com.qtutils.client.featuremanager.core.Guard;
import com.qtutils.client.rules.TypeRules;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.world.entity.monster.EnderMan;

import java.util.function.BooleanSupplier;
import java.util.function.Function;

/**
 * Where features say which endermen to draw in another color. Their texture is nearly black, so a colored one is drawn
 * with a bright copy of it, {@link BrightEnderman}.
 */
public final class BodyColors {

    //Carries the color from the enderman to where it is drawn
    public static final RenderStateDataKey<Integer> KEY = RenderStateDataKey.create(() -> "qtutils body color");

    private static final TypeRules<EnderMan, Integer> RULES = new TypeRules<>();

    private BodyColors() {
    }

    /**
     * Adds a rule. The first rule that wants an enderman wins.
     *
     * @param guard the guard of whatever adds it
     * @param on    whether it applies at the moment, looked at once a tick
     * @param color gives the color, whose alpha is ignored, or {@code null} to leave one alone
     */
    public static void add(Guard guard, BooleanSupplier on, Function<EnderMan, Integer> color) {
        RULES.add(EnderMan.class, guard.condition(on), guard.function(color));
    }

    //The color to draw an enderman in, or null for its own
    public static Integer colorOf(EnderMan enderman) {
        Integer color = RULES.answerFor(enderman);
        return color == null ? null : color | 0xFF000000;
    }

    //Called at the end of each client tick, after the features
    public static void refresh() {
        RULES.refresh();
    }
}
