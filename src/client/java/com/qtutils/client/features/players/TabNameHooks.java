package com.qtutils.client.features.players;

import net.minecraft.network.chat.Component;

//The calls the tab list mixin makes, static because a mixin can't be handed the feature
public final class TabNameHooks {

    private static PlayersFeature feature;

    private TabNameHooks() {
    }

    static void bind(PlayersFeature instance) {
        feature = instance;
    }

    //The row to draw in the game's own tab list instead of the given one, or the same one
    public static Component decorate(Component row) {
        return feature == null ? row : feature.decorate(row, false);
    }

    //The same for anything else that asks for the row, in one of Minecraft's 16 colors
    public static Component decorateForMods(Component row) {
        return feature == null ? row : feature.decorate(row, true);
    }
}
