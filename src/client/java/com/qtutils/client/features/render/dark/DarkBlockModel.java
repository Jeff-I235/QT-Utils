package com.qtutils.client.features.render.dark;

import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelModifier;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.MutableQuadView;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadEmitter;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;
import java.util.function.Predicate;

/**
 * A block's model that is drawn with the grey copies of its textures while Dark Mode covers the block,
 * and is the original model otherwise. Only blocks in the world use it: items have models of their own.
 * Sodium and the game's own renderer both draw blocks through {@link #emitQuads}.
 */
final class DarkBlockModel implements BlockStateModel {

    //What a texture without a grey copy is taken to be, such as one another mod swaps in
    private static final int UNKNOWN_AVERAGE = 150;
    private static final int VERTICES = 4;
    private static final int NO_TINT = -1;

    //What tells two shades of the same block apart
    private record Key(Object model, int brightness) {}

    private final String block;
    private final BlockStateModel model;
    private final GreySprites.Palette palette;

    private DarkBlockModel(String block, BlockStateModel model, GreySprites.Palette palette) {
        this.block = block;
        this.model = model;
        this.palette = palette;
    }

    //Wraps the covered blocks' models each time the game loads its models, after every other mod
    static void register() {
        ModelLoadingPlugin.register(context -> context.modifyBlockModelAfterBake().register(
                ModelModifier.WRAP_LAST_PHASE, DarkBlockModel::wrap));
    }

    private static BlockStateModel wrap(BlockStateModel model, ModelModifier.AfterBakeBlock.Context context) {
        Identifier block = BuiltInRegistries.BLOCK.getKey(context.state().getBlock());
        if (!block.getNamespace().equals(Identifier.DEFAULT_NAMESPACE)) return model;
        if (!DarkArea.allBlocks().contains(block.getPath())) return model;
        GreySprites.Palette palette = GreySprites.palette(context.baker().materials());
        return palette == null ? model : new DarkBlockModel(block.getPath(), model, palette);
    }

    @Override
    public void emitQuads(QuadEmitter emitter, BlockAndTintGetter level, BlockPos pos, BlockState state,
                          RandomSource random, Predicate<Direction> cullTest) {
        int brightness = DarkBlocks.brightness(block);
        if (brightness == DarkBlocks.OFF) {
            model.emitQuads(emitter, level, pos, state, random, cullTest);
            return;
        }
        emitter.pushTransform(quad -> {
            paint(quad, brightness);
            return true;
        });
        model.emitQuads(emitter, level, pos, state, random, cullTest);
        emitter.popTransform();
    }

    //Points a face at the grey copy of its texture and darkens it
    private void paint(MutableQuadView quad, int brightness) {
        TextureAtlasSprite from = palette.finder().find(quad);
        GreySprites.Grey grey = palette.greys().get(from.contents().name());
        if (grey == null) {
            quad.multiplyColor(GreyMath.shade(UNKNOWN_AVERAGE, brightness));
            return;
        }
        TextureAtlasSprite to = grey.sprite();
        for (int i = 0; i < VERTICES; i++) {
            quad.uv(i, GreyMath.move(quad.u(i), from.getU0(), from.getU1(), to.getU0(), to.getU1()),
                    GreyMath.move(quad.v(i), from.getV0(), from.getV1(), to.getV0(), to.getV1()));
        }
        //The biome's color would tint the grey
        quad.tintIndex(NO_TINT);
        quad.multiplyColor(GreyMath.shade(grey.average(), brightness));
    }

    @Override
    public Object createGeometryKey(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random) {
        Object key = model.createGeometryKey(level, pos, state, random);
        int brightness = DarkBlocks.brightness(block);
        return key == null || brightness == DarkBlocks.OFF ? key : new Key(key, brightness);
    }

    @Override
    public void collectParts(RandomSource random, List<BlockStateModelPart> parts) {
        model.collectParts(random, parts);
    }

    @Override
    public Material.Baked particleMaterial() {
        return model.particleMaterial();
    }

    @Override
    public Material.Baked particleMaterial(BlockAndTintGetter level, BlockPos pos, BlockState state) {
        return model.particleMaterial(level, pos, state);
    }

    @Override
    public int materialFlags() {
        return model.materialFlags();
    }

    @Override
    public int materialFlags(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random) {
        return model.materialFlags(level, pos, state, random);
    }
}
