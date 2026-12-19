package com.qtutils.client;

import net.fabricmc.loader.api.FabricLoader;

/**
 * What the mod says about itself, shown on the settings home page.
 */
public final class ModInfo {

    /** The mod's id. */
    public static final String ID = "qtutils";
    /** The mod's name. */
    public static final String NAME = "QTUtils";
    /** Who made it. */
    public static final String AUTHOR = "JeffQT";
    /** What it is, in a sentence or two. Keep the same text in fabric.mod.json. */
    public static final String DESCRIPTION =
            "A Utility mod for Hypixel Skyblock. Various features that provide helpful information and improvements for different tasks.";

    private ModInfo() {}

    /**
     * Returns the installed version.
     *
     * @return the version, or {@code dev} when it cannot be read
     */
    public static String version() {
        return FabricLoader.getInstance().getModContainer(ID)
                .map(mod -> mod.getMetadata().getVersion().getFriendlyString())
                .orElse("dev");
    }
}
