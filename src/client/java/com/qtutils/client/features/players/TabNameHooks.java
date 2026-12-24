package com.qtutils.client.features.players;

import net.minecraft.network.chat.Component;

//The call the tab list mixin makes, static because a mixin can't be handed the feature
public final class TabNameHooks {

    private static PlayersFeature feature;

    private TabNameHooks() {
    }

    static void bind(PlayersFeature instance) {
        feature = instance;
    }

    //The row to draw instead of the game's own, or the same one
    public static Component decorate(Component row) {
        return feature == null ? row : feature.decorate(row);
    }
}
