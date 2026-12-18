package com.qtutils.client.mixin;

import com.qtutils.client.features.chat.ChatHistoryHooks;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Raises the three limits of 100 in the chat window and reports saved and sent messages to the
 * chat history feature. While that feature is off every hook returns Minecraft's own value.
 */
@Mixin(ChatComponent.class)
public class ChatComponentMixin {

    /**
     * Reports a message the chat window is about to keep.
     *
     * @param message the message
     * @param ci      the callback info
     */
    @Inject(method = "addMessageToQueue", at = @At("HEAD"))
    private void qtutils$onMessageStored(GuiMessage message, CallbackInfo ci) {
        ChatHistoryHooks.messageStored(message);
    }

    /**
     * Raises how many messages the chat window keeps.
     *
     * @param vanilla Minecraft's limit of 100
     * @return the limit to use
     */
    @ModifyConstant(method = "addMessageToQueue", constant = @Constant(intValue = 100))
    private int qtutils$messageLimit(int vanilla) {
        return ChatHistoryHooks.messageLimit(vanilla);
    }

    /**
     * Raises how many wrapped lines the chat window keeps.
     *
     * @param vanilla Minecraft's limit of 100
     * @return the limit to use
     */
    @ModifyConstant(method = "addMessageToDisplayQueue", constant = @Constant(intValue = 100))
    private int qtutils$lineLimit(int vanilla) {
        return ChatHistoryHooks.lineLimit(vanilla);
    }

    /**
     * Reports a line the player sent.
     *
     * @param text the line
     * @param ci   the callback info
     */
    @Inject(method = "addRecentChat", at = @At("HEAD"))
    private void qtutils$onSent(String text, CallbackInfo ci) {
        ChatHistoryHooks.sentMessage(text);
    }

    /**
     * Raises how many sent lines the up-arrow history keeps.
     *
     * @param vanilla Minecraft's limit of 100
     * @return the limit to use
     */
    @ModifyConstant(method = "addRecentChat", constant = @Constant(intValue = 100))
    private int qtutils$sentLimit(int vanilla) {
        return ChatHistoryHooks.sentLimit(vanilla);
    }
}
