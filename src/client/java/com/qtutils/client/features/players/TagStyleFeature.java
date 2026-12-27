package com.qtutils.client.features.players;

import com.qtutils.client.featuremanager.core.Category;
import com.qtutils.client.featuremanager.core.Feature;
import com.qtutils.client.featuremanager.settings.BooleanSetting;
import com.qtutils.client.featuremanager.settings.ColorSetting;
import com.qtutils.client.featuremanager.settings.IntSetting;

/**
 * More ways for the player's own QT to look than one color: a second color it fades to, or a
 * rainbow. A secret page.
 */
public final class TagStyleFeature extends Feature {

    private static final int RGB = 0xFFFFFF;

    private final ColorSetting secondaryColor;
    private final BooleanSetting chroma;
    private final IntSetting chromaSpeed;

    /**
     * Creates the feature.
     *
     * @param players the feature whose tag it styles
     */
    public TagStyleFeature(PlayersFeature players) {
        super("QT Tag Style", "Changes how your own QT and glow look.", Category.GENERAL, false);
        this.secondaryColor = registerSetting(new ColorSetting("Secondary Color",
                "Your QT fades between this and your QT Color.", players::color));
        this.chroma = registerSetting(new BooleanSetting("Chroma", "Makes your QT a moving rainbow.", false));
        this.chromaSpeed = registerSetting(new IntSetting("Chroma Speed", "Also sets the speed of the fade.",
                PlayerLook.NORMAL_SPEED, PlayerLook.MIN_SPEED, PlayerLook.MAX_SPEED, 10, "%"));
        players.styleWith(this::style);
    }

    @Override
    public boolean isSecret() {
        return true;
    }

    //These settings were on the QTUtils Players page before
    @Override
    public String getLegacyConfigKey() {
        return "qtutils_players";
    }

    private PlayerLook style(PlayerLook plain) {
        if (!isEnabled()) return plain;
        return new PlayerLook(plain.rgb(), secondaryColor.getValue() & RGB, chroma.getValue(), chromaSpeed.getValue());
    }
}
