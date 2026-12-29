package com.qtutils.client.config;

import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Path;

//Where the mod's files are
public final class ConfigFolder {

    private ConfigFolder() {
    }

    public static Path file(String name) {
        return FabricLoader.getInstance().getConfigDir().resolve(name);
    }
}
