package com.qtutils.client.features.players;

import net.minecraft.network.chat.Component;

//The calls the tab list mixin makes, static because a mixin can't be handed the feature
public final class TabNameHooks {

    private static PlayersFeature feature;
    //The last row asked for, before and after the tag, so the tag is not added twice
    private static Component original;
    private static Component tagged;

    private TabNameHooks() {
    }

    static void bind(PlayersFeature instance) {
        feature = instance;
    }

    /**
     * Adds the tag for everything that asks for a row, in Minecraft's 16 colors.
     *
     * @param row the row
     * @return the row with the tag, or the same one
     */
    public static Component decorateForMods(Component row) {
        original = row;
        tagged = feature == null ? row : feature.guard().ask(row, () -> feature.decorate(row, true));
        return tagged;
    }

    /**
     * Gives the tag its exact colors, right after {@link #decorateForMods} added it.
     *
     * @param row the row the game got
     * @return the row to draw
     */
    public static Component decorate(Component row) {
        //Untagged, or changed by another mod since: either way it stays as it is
        if (tagged == original || row != tagged) return row;
        Component plain = original;
        return feature.guard().ask(plain, () -> feature.decorate(plain, false));
    }

    /**
     * Gives the tag its exact colors in a row another mod saved with it.
     *
     * @param row the row the mod is about to draw
     * @return the row to draw
     */
    public static Component recolor(Component row) {
        return feature == null || row == null ? row : feature.guard().ask(row, () -> feature.recolor(row));
    }
}
