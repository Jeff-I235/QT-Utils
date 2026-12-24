package com.qtutils.client.mixin;

import net.minecraft.client.gui.font.TextFieldHelper;
import net.minecraft.client.gui.screens.inventory.AbstractSignEditScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

//Gives Item Prices the text of an open sign
@Mixin(AbstractSignEditScreen.class)
public interface AbstractSignEditScreenAccessor {

    //The four lines, the screen's own array
    @Accessor("messages")
    String[] qtutils$getMessages();

    //What typing goes through, on the selected line
    @Accessor("signField")
    TextFieldHelper qtutils$getSignField();
}
