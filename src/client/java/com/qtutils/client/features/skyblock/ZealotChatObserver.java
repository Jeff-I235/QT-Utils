package com.qtutils.client.features.skyblock;

import com.qtutils.client.features.util.ChatObserver;

import java.util.regex.Pattern;

/** Passes the chat messages the Zealot tracker cares about to the kill engine. */
final class ZealotChatObserver implements ChatObserver {

    //A dragon (YOUNG, STRONG, SUPERIOR...) or End Stone Protector death message
    private static final Pattern BOSS_DOWN = Pattern.compile("^[A-Z ]*(?:DRAGON|PROTECTOR) DOWN!$");

    private final ZealotKillEngine engine;

    /**
     * Creates the observer.
     *
     * @param engine the engine to tell
     */
    ZealotChatObserver(ZealotKillEngine engine) {
        this.engine = engine;
    }

    /**
     * Reacts to Special Zealot, charm, Runecrafting, Summoning Eye, boss, loadout and pet messages.
     *
     * @param text   the message without formatting
     * @param now    the current time in milliseconds
     * @param hidden {@code true} if another mod cancelled the message
     */
    @Override
    public void onChat(String text, long now, boolean hidden) {
        String trimmed = text.trim();
        if (trimmed.startsWith("A special Zealot has spawned nearby!")) {
            engine.onSpecial();
        } else if (trimmed.startsWith("Runecrafting: +")) {
            engine.onRuneNotice(now);
        } else if (trimmed.startsWith("RARE DROP!") && trimmed.contains("Summoning Eye")) {
            engine.onEye();
        } else if (trimmed.startsWith("CHARM! You charmed the Special Zealot")) {
            engine.onSpecialCharmed();
        } else if (BOSS_DOWN.matcher(trimmed).matches()) {
            engine.onBossDown(now);
        } else if (changesSetup(trimmed)) {
            engine.onSetupChanged(now);
        }
    }

    /**
     * Tells whether a message means the loadout or pet changed, which changes the XP bonus.
     *
     * @param text the trimmed message
     * @return {@code true} for a loadout, summon, despawn or Autopet message
     */
    private static boolean changesSetup(String text) {
        return text.startsWith("You equipped Loadout")
                || text.startsWith("You summoned your")
                || text.startsWith("You despawned your")
                || text.startsWith("Autopet equipped your");
    }
}
