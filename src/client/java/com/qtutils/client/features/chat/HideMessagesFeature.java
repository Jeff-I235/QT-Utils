package com.qtutils.client.features.chat;

import com.qtutils.client.featuremanager.core.Category;
import com.qtutils.client.featuremanager.core.Feature;
import com.qtutils.client.featuremanager.settings.BooleanSetting;

/**
 * Hide Messages: keeps messages the player picked out of the chat. Other features and mods still read them.
 */
public final class HideMessagesFeature extends Feature {

    private final BooleanSetting powerOrbs;
    private final BooleanSetting flares;
    private final BooleanSetting slayerHealing;
    private final BooleanSetting slayerQuests;
    private final BooleanSetting rngMeter;

    public HideMessagesFeature() {
        super("Hide Messages", "Hides the messages you pick from chat.", Category.GENERAL, false);
        this.powerOrbs = registerSetting(new BooleanSetting("Hide Power Orb Messages", "When one despawns or is removed.", false));
        this.flares = registerSetting(new BooleanSetting("Hide Flare Messages", "When one is removed or disappears.", false));
        this.slayerHealing = registerSetting(new BooleanSetting("Hide Slayer Healing Message", "", false));
        this.slayerQuests = registerSetting(new BooleanSetting("Hide Slayer Quest Messages",
                "Quest complete, your Slayer level, quest started and what to kill.", false));
        this.rngMeter = registerSetting(new BooleanSetting("Hide RNG Meter Message", "", false));
    }

    @Override
    public String getSubgroup() {
        return ChatHistoryFeature.SUBGROUP;
    }

    @Override
    public boolean hidesChat(String text) {
        return powerOrbs.getValue() && ServerMessages.isPowerOrb(text)
                || flares.getValue() && ServerMessages.isFlare(text)
                || slayerHealing.getValue() && ServerMessages.isSlayerHealing(text)
                || slayerQuests.getValue() && ServerMessages.isSlayerQuest(text)
                || rngMeter.getValue() && ServerMessages.isRngMeter(text);
    }
}
