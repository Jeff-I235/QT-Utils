package com.qtutils.client.features.chat;

import java.util.regex.Pattern;

/**
 * Tells which of Hypixel's messages the player may want hidden. Each has to match from start to end, since players can
 * type look-alikes.
 */
final class ServerMessages {

    private static final Pattern POWER_ORB = Pattern.compile("Your (?:previous .+ Power Orb was removed!|.+ Power Orb despawned\\.)");
    //Every kind: Warning, Alert and SOS
    private static final Pattern FLARE = Pattern.compile("Your (?:previous \\w+ Flare was removed!|flare disappeared because you were too far away!)");
    private static final Pattern SLAYER_HEALING = Pattern.compile("Your Slayer Kill gave you [\\d,.]+ ?HP healing for [\\d,.]+ seconds?!");
    //The headings, the level under the first and the task under the second
    private static final Pattern SLAYER_QUEST = Pattern.compile("SLAYER QUEST (?:COMPLETE|STARTED)!"
            + "|\\w+ Slayer LVL \\d+ - .+"
            + "|\u00BB Slay [\\d,.]+ Combat XP worth of .+");
    private static final Pattern RNG_METER = Pattern.compile("RNG Meter - [\\d,.]+ Stored XP");

    private ServerMessages() {
    }

    //All of them take a message without formatting or spaces around it
    static boolean isPowerOrb(String text) {
        return POWER_ORB.matcher(text).matches();
    }

    static boolean isFlare(String text) {
        return FLARE.matcher(text).matches();
    }

    static boolean isSlayerHealing(String text) {
        return SLAYER_HEALING.matcher(text).matches();
    }

    static boolean isSlayerQuest(String text) {
        return SLAYER_QUEST.matcher(text).matches();
    }

    static boolean isRngMeter(String text) {
        return RNG_METER.matcher(text).matches();
    }
}
