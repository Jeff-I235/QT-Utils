package com.qtutils.client.mixin;

import com.mojang.serialization.MapCodec;
import net.minecraft.client.renderer.texture.atlas.SpriteSource;
import net.minecraft.client.renderer.texture.atlas.SpriteSources;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ExtraCodecs;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * Lets Dark Mode add its own kind of texture source, which the mod's {@code atlases/blocks.json}
 * names.
 */
@Mixin(SpriteSources.class)
public interface SpriteSourcesAccessor {

    /**
     * Returns the table of texture source kinds.
     *
     * @return the table
     */
    @Accessor("ID_MAPPER")
    static ExtraCodecs.LateBoundIdMapper<Identifier, MapCodec<? extends SpriteSource>> qtutils$getIdMapper() {
        throw new AssertionError();
    }
}
