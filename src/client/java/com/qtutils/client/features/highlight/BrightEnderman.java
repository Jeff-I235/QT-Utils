package com.qtutils.client.features.highlight;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.ReloadableTexture;
import net.minecraft.client.renderer.texture.TextureContents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;

import java.io.IOException;

/**
 * A light grey copy of the enderman texture, so a color shows on it. Made from the resource pack's own, again after each reload.
 */
public final class BrightEnderman extends ReloadableTexture {

    private static final Identifier ORIGINAL = Identifier.withDefaultNamespace("textures/entity/enderman/enderman.png");
    private static final Identifier COPY = Identifier.fromNamespaceAndPath("qtutils", "bright_enderman");
    //The darkest a pixel gets, and how much of the original's light and dark is kept
    private static final int DARKEST = 175;
    private static final int CONTRAST = 3;

    private static boolean registered;

    private BrightEnderman() {
        super(COPY);
    }

    //The texture's name; the first call loads it. Only on the render thread
    public static Identifier texture() {
        if (!registered) {
            registered = true;
            Minecraft.getInstance().getTextureManager().registerAndLoad(COPY, new BrightEnderman());
        }
        return COPY;
    }

    @Override
    public TextureContents loadContents(ResourceManager resources) throws IOException {
        TextureContents contents = TextureContents.load(resources, ORIGINAL);
        NativeImage image = contents.image();
        for (int x = 0; x < image.getWidth(); x++) {
            for (int y = 0; y < image.getHeight(); y++) image.setPixel(x, y, brighten(image.getPixel(x, y)));
        }
        return contents;
    }

    private static int brighten(int argb) {
        int light = Math.max(argb >> 16 & 0xFF, Math.max(argb >> 8 & 0xFF, argb & 0xFF));
        int grey = Math.min(255, DARKEST + light * CONTRAST);
        return argb & 0xFF000000 | grey << 16 | grey << 8 | grey;
    }
}
