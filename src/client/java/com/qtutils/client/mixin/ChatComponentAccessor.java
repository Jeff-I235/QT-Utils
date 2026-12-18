package com.qtutils.client.mixin;

import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.List;

/**
 * Gives the chat history feature the list of messages the chat window keeps, newest first, so
 * saved messages can be put behind them.
 */
@Mixin(ChatComponent.class)
public interface ChatComponentAccessor {

    /**
     * Returns the chat window's own list of messages, not a copy.
     *
     * @return the messages, newest first
     */
    @Accessor("allMessages")
    List<GuiMessage> qtutils$getAllMessages();
}
