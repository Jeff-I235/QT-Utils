package com.qtutils.client.features.chat;

import com.qtutils.client.chat.QtChat;
import com.qtutils.client.featuremanager.core.Category;
import com.qtutils.client.featuremanager.core.Feature;
import com.qtutils.client.featuremanager.settings.BooleanSetting;
import com.qtutils.client.featuremanager.settings.IntSetting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;

import java.util.Locale;

/**
 * Holds back a {@code /warp <place>} sent too soon after joining a lobby. Hypixel answers such a
 * warp with "Couldn't warp you!" and restarts the wait, so the warp is not sent at all and the
 * player can try again a moment later. It catches every command the game is about to send, so
 * chat macros and keybinds are held back too. It only decides whether the game's own command goes
 * out: it adds no packet of its own.
 */
public final class WarpCooldownFeature extends Feature {

    private static final long NANOS_PER_MILLI = 1_000_000L;
    private static final long MILLIS_PER_SECOND = 1000L;
    //A short gap between lobbies is not leaving SkyBlock; this long without a world is
    private static final int LEFT_TICKS = 200;

    private static WarpCooldownFeature instance;

    private final IntSetting cooldown;
    private final BooleanSetting showMessage;
    private final WarpGate gate = new WarpGate();

    private boolean inSkyBlock;
    private int noWorldTicks;

    /**
     * Creates the feature.
     */
    public WarpCooldownFeature() {
        super("Warp Cooldown",
                "Holds back a /warp sent right after joining a lobby, so Hypixel does not refuse it and restart the wait.",
                Category.CHAT, true);
        this.cooldown = registerSetting(new IntSetting("Wait After Joining",
                "How long after joining a lobby a warp is held back.", 3, 1, 10, 1, " s"));
        this.showMessage = registerSetting(new BooleanSetting("Show Message",
                "Tell you when a warp is held back.", true));
        instance = this;
    }

    /**
     * Tells the feature a lobby was joined. Called when the server logs the player in.
     */
    public static void noteJoin() {
        if (instance != null) instance.gate.onJoin(nowMillis());
    }

    /**
     * Asks whether a command the game is about to send must be held back, and tells the player if so.
     *
     * @param command the command with or without its slash
     * @return {@code true} to drop the command instead of sending it
     */
    public static boolean intercept(String command) {
        WarpCooldownFeature feature = instance;
        if (feature == null || !feature.isEnabled()) return false;
        long now = nowMillis();
        long wait = feature.cooldown.getValue() * MILLIS_PER_SECOND;
        if (!feature.gate.blocks(command, now, wait, feature.inSkyBlock)) return false;
        if (feature.showMessage.getValue()) {
            long left = feature.gate.remaining(now, wait);
            QtChat.detail(String.format(Locale.ROOT, "Warp held back, try again in %.1fs.", left / 1000.0));
        }
        return true;
    }

    /**
     * Keeps track of whether the player is on SkyBlock, which is read from the sidebar title.
     *
     * @param client the client
     */
    @Override
    public void onClientTick(Minecraft client) {
        if (client.level == null || client.player == null) {
            if (++noWorldTicks > LEFT_TICKS) inSkyBlock = false;
            return;
        }
        noWorldTicks = 0;
        Objective sidebar = client.level.getScoreboard().getDisplayObjective(DisplaySlot.SIDEBAR);
        //No sidebar yet means the lobby is still loading, so the last answer stands
        if (sidebar == null) return;
        Component title = sidebar.getDisplayName();
        inSkyBlock = title != null && title.getString().toUpperCase(Locale.ROOT).contains("SKYBLOCK");
    }

    private static long nowMillis() {
        return System.nanoTime() / NANOS_PER_MILLI;
    }
}
