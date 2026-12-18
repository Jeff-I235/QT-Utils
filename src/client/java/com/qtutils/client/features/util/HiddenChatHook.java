package com.qtutils.client.features.util;

import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.ChatFormatting;

import java.util.function.BooleanSupplier;
import java.util.function.LongSupplier;

/**
 * Lets chat observers also see game messages that another mod cancelled, such as the Grandma Wolf
 * combo messages a chat cleaner removes. Fabric tells listeners about cancelled messages after the
 * fact; nothing is changed, shown or restored.
 */
public final class HiddenChatHook {

    /** Not used: every method is static. */
    private HiddenChatHook() {
    }

    /**
     * Registers the hook. Call once.
     *
     * @param dispatcher where the cancelled messages go
     * @param enabled    tells whether the feature is on
     * @param clock      the millisecond clock the observers use
     */
    public static void register(ChatDispatcher dispatcher, BooleanSupplier enabled, LongSupplier clock) {
        ClientReceiveMessageEvents.GAME_CANCELED.register((message, overlay) -> {
            if (overlay || !enabled.getAsBoolean()) return;
            String raw = message.getString();
            String stripped = ChatFormatting.stripFormatting(raw);
            String text = (stripped == null) ? "" : stripped;
            dispatcher.dispatch(text, clock.getAsLong(), true);
        });
    }
}
