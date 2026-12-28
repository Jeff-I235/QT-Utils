package com.qtutils.client.features.chat;

/**
 * Checks which of Hypixel's messages can be hidden. The wordings are from Jeff's logs and recordings.
 */
public final class ServerMessagesTest {

    private static int checks;
    private static int failed;

    private ServerMessagesTest() {
    }

    //Each message is one kind or none: P power orb, F flare, H healing, Q quest, R meter
    private static void check(String expected, String text) {
        checks++;
        String got = (ServerMessages.isPowerOrb(text) ? "P" : "") + (ServerMessages.isFlare(text) ? "F" : "") + (ServerMessages.isSlayerHealing(text) ? "H" : "")
                + (ServerMessages.isSlayerQuest(text) ? "Q" : "") + (ServerMessages.isRngMeter(text) ? "R" : "");
        if (got.equals(expected)) return;
        failed++;
        System.out.println("FAILED: expected '" + expected + "' but got '" + got + "' for " + text);
    }

    public static void main(String[] args) {
        check("P", "Your previous Plasmaflux Power Orb was removed!");
        check("P", "Your Plasmaflux Power Orb despawned.");
        check("P", "Your Mana Flux Power Orb despawned.");
        check("F", "Your previous SOS Flare was removed!");
        check("F", "Your previous Warning Flare was removed!");
        check("F", "Your previous Alert Flare was removed!");
        check("F", "Your flare disappeared because you were too far away!");
        check("", "You retrieved your SOS Flare from the Museum!");
        check("", "Your previous Personal Best was 4,120.");
        check("H", "Your Slayer Kill gave you 160 HP healing for 10 seconds!");
        check("H", "Your Slayer Kill gave you 1,250.5HP healing for 1 second!");
        check("Q", "SLAYER QUEST COMPLETE!");
        check("Q", "SLAYER QUEST STARTED!");
        check("Q", "Enderman Slayer LVL 9 - LVL MAXED OUT!");
        check("Q", "Zombie Slayer LVL 7 - Next LVL in 12,500 XP!");
        check("Q", "\u00BB Slay 22,000 Combat XP worth of Endermen.");
        check("Q", "\u00BB Slay 2,400 Combat XP worth of Zombies.");
        check("R", "RNG Meter - 609,475 Stored XP");
        //What the player still wants to know
        check("", "SLAYER QUEST FAILED!");
        check("", "NICE! SLAYER BOSS SLAIN!");
        check("", "\u00BB Talk to Maddox to claim your Enderman Slayer XP!");
        check("", "SLAYER BOSS! The Voidgloom Seraph IV spawned!");
        check("", "Your Slayer Quest has been cancelled!");
        check("", "You received kill credit for assisting on a slayer miniboss!");
        check("", "[Skyblocker] Slayer has been killed in 27.46s!");
        //Players repeating them
        check("", "Party > Someone: SLAYER QUEST COMPLETE!");
        check("", "[MVP+] Someone: Your Plasmaflux Power Orb despawned.");
        check("", "Someone: RNG Meter - 5 Stored XP");
        check("", "");
        System.out.println(checks + " checks, " + failed + " failed");
        if (failed > 0) System.exit(1);
    }
}
