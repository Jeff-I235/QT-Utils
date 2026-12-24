package com.qtutils.client.mixin.skyhanni;

import com.qtutils.client.features.players.TabNameHooks;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * Lets the QT tags move in SkyHanni's compact tab list, which draws rows it saved as text. Optional:
 * without SkyHanni, or with a version that draws them another way, the tags keep their fixed color.
 */
@Pseudo
@Mixin(targets = "at.hannibal2.skyhanni.features.misc.compacttablist.TabListRenderer", remap = false)
public class CompactTabListMixin {

    /**
     * Gives the tag in a row its color of this moment.
     *
     * @param row the row SkyHanni is about to draw
     * @return the row to draw
     */
    @ModifyArg(method = "drawColumns", at = @At(value = "INVOKE", remap = false,
            target = "Lat/hannibal2/skyhanni/utils/GuiRenderUtils;drawString$default(Lat/hannibal2/skyhanni/utils/GuiRenderUtils;Lnet/minecraft/network/chat/Component;FFIZILjava/lang/Object;)V"),
            index = 1, remap = false, require = 0)
    private Component qtutils$liveTag(Component row) {
        return TabNameHooks.recolor(row);
    }
}
