package com.qtutils.client.features.render.dark;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.serialization.MapCodec;
import com.qtutils.QTUtils;
import com.qtutils.client.mixin.SpriteContentsAccessor;
import com.qtutils.client.mixin.SpriteSourcesAccessor;
import net.fabricmc.fabric.api.client.renderer.v1.sprite.SpriteFinder;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.texture.atlas.SpriteResourceLoader;
import net.minecraft.client.renderer.texture.atlas.SpriteSource;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.client.resources.model.sprite.MaterialBaker;
import net.minecraft.data.AtlasIds;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;

import java.io.Reader;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Adds a grey copy of the covered blocks' textures to the block atlas each time the game loads its
 * textures. The originals stay as they are, because items are drawn with them. While Dark Mode is
 * off no copies are made.
 */
public final class GreySprites implements SpriteSource {

    /**
     * A grey copy of a texture.
     *
     * @param sprite  the copy
     * @param average its average brightness
     */
    public record Grey(TextureAtlasSprite sprite, int average) {}

    /**
     * The grey copies of one texture load, ready to be looked up while chunks are built.
     *
     * @param finder tells which texture a face uses
     * @param greys  each original texture's name with its copy
     */
    public record Palette(SpriteFinder finder, Map<Identifier, Grey> greys) {}

    //What one texture load made: each copy's average brightness, by the original's name
    private static final class Batch {
        private final Map<Identifier, Integer> averages = new ConcurrentHashMap<>();
        private Palette palette;
    }

    private static final Identifier TYPE = Identifier.fromNamespaceAndPath("qtutils", "grey_blocks");
    private static final GreySprites INSTANCE = new GreySprites();
    private static final MapCodec<GreySprites> CODEC = MapCodec.unit(INSTANCE);

    private static volatile boolean wanted;
    private static volatile boolean loaded;
    private static volatile Batch batch;

    private GreySprites() {
    }

    //Makes the source known to the game. Call before the first texture load
    static void register() {
        SpriteSourcesAccessor.qtutils$getIdMapper().put(TYPE, CODEC);
    }

    //Whether the next texture load makes the copies
    static void setWanted(boolean value) {
        wanted = value;
    }

    //Whether textures were loaded without the copies
    static boolean areMissing() {
        return loaded && batch == null;
    }

    /**
     * Looks up the copies of the current texture load. The first call after a load collects them.
     *
     * @param materials the game's textures, while it is building block models
     * @return the copies, or {@code null} if none were made
     */
    static Palette palette(MaterialBaker materials) {
        Batch current = batch;
        if (current == null) return null;
        synchronized (current) {
            if (current.palette == null) current.palette = collect(current, materials);
            return current.palette;
        }
    }

    private static Palette collect(Batch current, MaterialBaker materials) {
        Map<Identifier, Grey> greys = new HashMap<>();
        current.averages.forEach((original, average) -> {
            Identifier copy = copyOf(original);
            TextureAtlasSprite sprite = materials.get(new Material(copy), copy::toString).sprite();
            //A copy that did not fit is answered with the missing texture
            if (sprite.contents().name().equals(copy)) greys.put(original, new Grey(sprite, average));
        });
        return new Palette(materials.spriteFinder(AtlasIds.BLOCKS), Map.copyOf(greys));
    }

    @Override
    public void run(ResourceManager resources, Output output) {
        Batch made = null;
        if (wanted) {
            made = new Batch();
            try {
                addCopies(resources, output, made);
            } catch (RuntimeException e) {
                QTUtils.LOGGER.error("Dark Mode could not read the block textures", e);
            }
        }
        batch = made;
        loaded = true;
    }

    @Override
    public MapCodec<? extends SpriteSource> codec() {
        return CODEC;
    }

    private static void addCopies(ResourceManager resources, Output output, Batch made) {
        BlockTextures finder = new BlockTextures(id -> readJson(resources, id, "blockstates/"),
                id -> readJson(resources, id, "models/"));
        for (String block : DarkArea.allBlocks()) finder.addBlock(block);
        for (String texture : finder.textures()) {
            Identifier original = Identifier.tryParse(texture);
            if (original == null) continue;
            Optional<Resource> file = resources.getResource(TEXTURE_ID_CONVERTER.idToFile(original));
            if (file.isEmpty()) continue;
            DiscardableLoader loader = sprites -> load(sprites, original, file.get(), made);
            output.add(copyOf(original), loader);
        }
    }

    //Loads the texture a second time and takes the color out of it, unless it is one that keeps it
    private static SpriteContents load(SpriteResourceLoader sprites, Identifier original, Resource file, Batch made) {
        SpriteContents contents = sprites.loadSprite(copyOf(original), file);
        if (contents == null) return null;
        NativeImage image = ((SpriteContentsAccessor) contents).qtutils$getOriginalImage();
        boolean colored = DarkBlocks.keepsColor(original.getPath());
        GreyMath.Average average = new GreyMath.Average();
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) {
                int pixel = image.getPixel(x, y);
                average.add(pixel);
                if (!colored) image.setPixel(x, y, GreyMath.grey(pixel));
            }
        }
        made.averages.put(original, average.get());
        return contents;
    }

    private static Identifier copyOf(Identifier original) {
        return Identifier.fromNamespaceAndPath("qtutils", "grey/" + original.getNamespace() + "/" + original.getPath());
    }

    private static JsonElement readJson(ResourceManager resources, String name, String folder) {
        Identifier id = Identifier.tryParse(name);
        if (id == null) return null;
        Optional<Resource> file = resources.getResource(id.withPath(path -> folder + path + ".json"));
        if (file.isEmpty()) return null;
        try (Reader reader = file.get().openAsReader()) {
            return JsonParser.parseReader(reader);
        } catch (Exception e) {
            //The game reports a broken file itself
            return null;
        }
    }
}
