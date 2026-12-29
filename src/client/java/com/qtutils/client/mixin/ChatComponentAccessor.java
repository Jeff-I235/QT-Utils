package com.qtutils.client.mixin;

import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.List;

/**
 * Gives the chat features the messages the chat window keeps, newest first, so saved messages can be
 * put behind them, and the wrapped lines it shows of them.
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

    //The wrapped lines, newest first, also not a copy
    @Accessor("trimmedMessages")
    List<GuiMessage.Line> qtutils$getLines();
}
