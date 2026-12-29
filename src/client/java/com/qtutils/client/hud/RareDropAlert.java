package com.qtutils.client.hud;

import com.qtutils.client.chat.QtChat;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.sounds.SoundEvents;

/**
 * The big notice for a rare drop: the item's name in bold in its rarity's color, between two
 * runs of scrambled characters in the same color, for a few seconds, with the challenge-complete
 * sound, a line in the player's own chat and the totem of undying animation
 * with that item in its place. A second rare drop soon after another, or on two kills in a row, adds
 * the Ender Dragon's death sound. The golem and the dragons share it.
 */
public final class RareDropAlert {

    private static final long SHOW_MILLIS = 3_500L;
    //Rare drops this close together get the dragon's death sound
    private static final long COMBO_MILLIS = 10_000L;
    //The largest the text gets; long names shrink to stay within MAX_WIDTH of the screen
    private static final float SCALE = 4.0f;
    private static final float MAX_WIDTH = 0.92f;
    //Scrambled characters on each side; the game redraws them as random letters every frame
    private static final String SCRAMBLE = "iiii";
    //The totem's own particles, as many as the game makes when a totem pops
    private static final int TOTEM_PARTICLES = 30;

    //The one on screen, or null
    private static RareDrop shown;
    private static long shownAt = Long.MIN_VALUE;
    private static boolean slowTotem;
    //When the last notice was, far enough back at first that nothing is close to it
    private static long lastDropAt = Long.MIN_VALUE / 2;

    private RareDropAlert() {
    }

    /**
     * Shows the notice, prints the chat line, plays the sound and runs the totem animation with an item.
     *
     * @param drop   the item
     * @param streak whether the kill before this one had a rare drop too
     */
    public static void show(RareDrop drop, boolean streak) {
        shown = drop;
        shownAt = System.currentTimeMillis();
        boolean combo = shownAt - lastDropAt <= COMBO_MILLIS;
        lastDropAt = shownAt;
        Minecraft client = Minecraft.getInstance();
        announce(client.getUser().getName(), drop);
        client.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1.0f, 1.0f));
        if (combo || streak) client.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.ENDER_DRAGON_DEATH, 1.0f, 1.0f));
        if (client.player != null) {
            //The same two calls the game makes when a totem of undying pops
            slowTotem = true;
            client.gameRenderer.displayItemActivation(drop.icon().get());
            slowTotem = false;
            client.particleEngine.createTrackingEmitter(client.player, ParticleTypes.TOTEM_OF_UNDYING, TOTEM_PARTICLES);
        }
    }

    //Prints who got a rare drop, in the player's own chat only
    public static void announce(String player, RareDrop drop) {
        QtChat.send(QtChat.line(player + " has obtained ").append(part(drop.name(), drop))
                .append(Component.literal("!").withStyle(QtChat.TEXT_COLOR)));
    }

    /**
     * Tells the totem animation mixin whether the call it is starting is this notice's. Read by the
     * mixin that slows it.
     *
     * @return whether the animation being started should be slowed
     */
    public static boolean isSlowingTotem() {
        return slowTotem;
    }

    /**
     * Draws the notice while it lasts. Called once per frame for the whole mod.
     *
     * @param graphics the graphics
     */
    public static void draw(GuiGraphicsExtractor graphics) {
        if (shown == null || HudRenderer.isEditing()) return;
        if (System.currentTimeMillis() - shownAt > SHOW_MILLIS) {
            shown = null;
            return;
        }
        Font font = Minecraft.getInstance().font;
        MutableComponent text = Component.empty()
                .append(part(SCRAMBLE, shown).withStyle(ChatFormatting.OBFUSCATED))
                .append(Component.literal(" "))
                .append(part(shown.name(), shown))
                .append(Component.literal(" "))
                .append(part(SCRAMBLE, shown).withStyle(ChatFormatting.OBFUSCATED));
        graphics.pose().pushMatrix();
        graphics.pose().translate(graphics.guiWidth() / 2f, graphics.guiHeight() * 0.32f);
        float scale = Math.min(SCALE, graphics.guiWidth() * MAX_WIDTH / Math.max(1, font.width(text)));
        graphics.pose().scale(scale, scale);
        graphics.centeredText(font, text, 0, -font.lineHeight / 2, 0xFF000000 | shown.rgb());
        graphics.pose().popMatrix();
    }

    //Bold text in the rarity's color, or a bold rainbow
    private static MutableComponent part(String text, RareDrop drop) {
        if (drop.chroma()) return HudText.chroma(text, true);
        return Component.literal(text).withStyle(style -> style.withColor(drop.rgb()).withBold(true));
    }
}
