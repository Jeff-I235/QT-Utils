package com.qtutils.client.features.players;

import com.qtutils.client.featuremanager.settings.ChoiceSetting;

import java.util.List;

/**
 * Whose glow the player chose to see. No game code.
 */
public final class PlayerGlow {

    private static final String NONE = "none";
    private static final String EVERYONE = "everyone";
    private static final String OTHERS = "others";
    private static final String SELF = "self";

    private PlayerGlow() {
    }

    //The dropdown on the settings page
    public static ChoiceSetting setting(String description) {
        return new ChoiceSetting("Player Glow", description, List.of(
                new ChoiceSetting.Option(NONE, "None"), new ChoiceSetting.Option(EVERYONE, "Everyone"),
                new ChoiceSetting.Option(OTHERS, "Everyone but Me"), new ChoiceSetting.Option(SELF, "Only Me")), EVERYONE);
    }

    /**
     * Tells whether a player may glow.
     *
     * @param choice what is chosen in the dropdown
     * @param self   whether it is the player themselves
     * @return {@code true} if so
     */
    public static boolean includes(String choice, boolean self) {
        return switch (choice) {
            case EVERYONE -> true;
            case OTHERS -> !self;
            case SELF -> self;
            default -> false;
        };
    }

    //Whether nobody glows
    public static boolean isOff(String choice) {
        return NONE.equals(choice);
    }
}
