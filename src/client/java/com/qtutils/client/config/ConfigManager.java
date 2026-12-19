package com.qtutils.client.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.qtutils.QTUtils;
import com.qtutils.client.chat.QtChat;
import com.qtutils.client.featuremanager.core.Feature;
import com.qtutils.client.featuremanager.core.FeatureManager;
import com.qtutils.client.featuremanager.settings.BooleanSetting;
import com.qtutils.client.featuremanager.settings.IntSetting;
import com.qtutils.client.featuremanager.settings.Setting;
import com.qtutils.client.gui.model.GuiTheme;
import com.qtutils.client.gui.model.HudLayout;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class ConfigManager {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path CONFIG_PATH = FabricLoader.getInstance()
            .getConfigDir()
            .resolve("qtutils.json");

    //Top-level key of the prompt ids the player asked not to see again
    private static final String DISMISSED_PROMPTS_KEY = "dismissed_prompts";
    //Top-level key of the settings window colors that differ from the built-in ones
    private static final String THEME_KEY = "theme";
    //Top-level key of the on-screen elements that were moved or resized in the GUI editor
    private static final String HUD_KEY = "hud";
    //Top-level key of the global debug mode switched with /qt debug
    private static final String DEBUG_MODE_KEY = "debug_mode";

    /** Private constructor to prevent instantiation of this utility class. */
    private ConfigManager() {}

    /**
     * Loads enabled states and sub-setting values for all registered features from {@code config/qtutils.json}.
     *
     * @param manager the feature manager holding registered features
     */
    public static void load(FeatureManager manager) {
        if (Files.exists(CONFIG_PATH)) {
            try (Reader reader = Files.newBufferedReader(CONFIG_PATH)) {
                JsonElement parsed = JsonParser.parseReader(reader);
                if (parsed != null && parsed.isJsonObject()) {
                    JsonObject root = parsed.getAsJsonObject();
                    loadDismissedPrompts(root);
                    loadTheme(root);
                    loadHud(root);
                    if (root.has(DEBUG_MODE_KEY) && root.get(DEBUG_MODE_KEY).isJsonPrimitive()) {
                        DebugMode.setEnabled(root.get(DEBUG_MODE_KEY).getAsBoolean());
                    }

                    for (Feature feature : manager.getFeatures()) {
                        String featureKey = toKey(feature);
                        if (!root.has(featureKey)) continue;

                        JsonElement entry = root.get(featureKey);
                        if (entry.isJsonPrimitive()) {
                            // Backward compatibility with legacy boolean-only config format
                            boolean enabled = entry.getAsBoolean();
                            feature.setEnabled(enabled);
                        } else if (entry.isJsonObject()) {
                            JsonObject featureObj = entry.getAsJsonObject();
                            if (featureObj.has("enabled")) {
                                boolean enabled = featureObj.get("enabled").getAsBoolean();
                                feature.setEnabled(enabled);
                            }
                            if (featureObj.has("settings") && featureObj.get("settings").isJsonObject()) {
                                JsonObject settingsObj = featureObj.getAsJsonObject("settings");
                                loadFeatureSettings(feature, settingsObj);
                            }
                        }
                    }
                }
            } catch (IOException | RuntimeException e) {
                QTUtils.LOGGER.warn("Failed to load config, using defaults: {}", e.getMessage());
            }
        }
        save(manager);
    }

    /**
     * Populates a feature's registered sub-settings from its JSON settings object.
     *
     * @param feature     the feature whose settings are being loaded
     * @param settingsObj the JSON object mapping setting keys to saved values
     */
    private static void loadFeatureSettings(Feature feature, JsonObject settingsObj) {
        for (Setting<?> setting : feature.getSettings()) {
            String settingKey = setting.getKey();
            if (!settingsObj.has(settingKey)) continue;

            JsonElement valElement = settingsObj.get(settingKey);
            if (setting instanceof BooleanSetting boolSetting && valElement.isJsonPrimitive()) {
                boolSetting.setValue(valElement.getAsBoolean());
            } else if (setting instanceof IntSetting intSetting && valElement.isJsonPrimitive()) {
                intSetting.setValue(valElement.getAsInt());
            }
        }
    }

    /**
     * Serializes all feature enabled states and sub-settings to {@code config/qtutils.json}.
     *
     * @param manager the feature manager holding registered features
     */
    public static void save(FeatureManager manager) {
        JsonObject root = new JsonObject();

        for (Feature feature : manager.getFeatures()) {
            JsonObject featureObj = new JsonObject();
            featureObj.addProperty("enabled", feature.isEnabled());

            if (feature.hasSettings()) {
                JsonObject settingsObj = new JsonObject();
                for (Setting<?> setting : feature.getSettings()) {
                    String settingKey = setting.getKey();
                    if (setting instanceof BooleanSetting boolSetting) {
                        settingsObj.addProperty(settingKey, boolSetting.getValue());
                    } else if (setting instanceof IntSetting intSetting) {
                        settingsObj.addProperty(settingKey, intSetting.getValue());
                    }
                }
                featureObj.add("settings", settingsObj);
            }

            String featureKey = toKey(feature);
            root.add(featureKey, featureObj);
        }

        JsonArray dismissed = new JsonArray();
        for (String id : QtChat.dismissedPrompts()) {
            dismissed.add(id);
        }
        root.add(DISMISSED_PROMPTS_KEY, dismissed);
        JsonObject theme = new JsonObject();
        for (Map.Entry<String, String> color : GuiTheme.current().toMap().entrySet()) {
            theme.addProperty(color.getKey(), color.getValue());
        }
        root.add(THEME_KEY, theme);
        JsonObject hud = new JsonObject();
        for (Map.Entry<String, HudLayout.Placement> element : HudLayout.current().saved().entrySet()) {
            JsonObject place = new JsonObject();
            place.addProperty("x", element.getValue().x());
            place.addProperty("y", element.getValue().y());
            place.addProperty("scale", element.getValue().scale());
            hud.add(element.getKey(), place);
        }
        root.add(HUD_KEY, hud);
        root.addProperty(DEBUG_MODE_KEY, DebugMode.isEnabled());

        try {
            Files.createDirectories(CONFIG_PATH.getParent());
            try (Writer writer = Files.newBufferedWriter(CONFIG_PATH)) {
                GSON.toJson(root, writer);
            }
        } catch (IOException e) {
            QTUtils.LOGGER.warn("Failed to save config: {}", e.getMessage());
        }
    }

    /**
     * Restores the settings window colors. Anything missing keeps its built-in color.
     *
     * @param root the parsed config root
     */
    private static void loadTheme(JsonObject root) {
        Map<String, String> saved = new HashMap<>();
        if (root.has(THEME_KEY) && root.get(THEME_KEY).isJsonObject()) {
            for (Map.Entry<String, JsonElement> color : root.getAsJsonObject(THEME_KEY).entrySet()) {
                if (color.getValue().isJsonPrimitive()) saved.put(color.getKey(), color.getValue().getAsString());
            }
        }
        GuiTheme.current().load(saved);
    }

    /**
     * Restores where the on-screen elements sit. Anything missing or unreadable keeps its built-in place.
     *
     * @param root the parsed config root
     */
    private static void loadHud(JsonObject root) {
        if (!root.has(HUD_KEY) || !root.get(HUD_KEY).isJsonObject()) return;
        for (Map.Entry<String, JsonElement> element : root.getAsJsonObject(HUD_KEY).entrySet()) {
            if (!element.getValue().isJsonObject()) continue;
            JsonObject place = element.getValue().getAsJsonObject();
            HudLayout.current().load(element.getKey(),
                    readNumber(place, "x", Double.NaN),
                    readNumber(place, "y", Double.NaN),
                    (int) readNumber(place, "scale", HudLayout.DEFAULT_SCALE));
        }
    }

    /**
     * Reads a number from a JSON object.
     *
     * @param object   the object
     * @param key      the key
     * @param fallback the value when the key is missing or not a number
     * @return the number
     */
    private static double readNumber(JsonObject object, String key, double fallback) {
        if (!object.has(key) || !object.get(key).isJsonPrimitive() || !object.get(key).getAsJsonPrimitive().isNumber()) {
            return fallback;
        }
        return object.get(key).getAsDouble();
    }

    /**
     * Restores the prompts the player asked not to see again.
     *
     * @param root the parsed config root
     */
    private static void loadDismissedPrompts(JsonObject root) {
        if (!root.has(DISMISSED_PROMPTS_KEY) || !root.get(DISMISSED_PROMPTS_KEY).isJsonArray()) return;
        List<String> ids = new ArrayList<>();
        for (JsonElement element : root.getAsJsonArray(DISMISSED_PROMPTS_KEY)) {
            if (element.isJsonPrimitive()) ids.add(element.getAsString());
        }
        QtChat.loadDismissedPrompts(ids);
    }

    /**
     * Converts a feature's display name into a normalized snake_case configuration key.
     *
     * @param feature the feature to generate a key for
     * @return the normalized JSON key
     */
    private static String toKey(Feature feature) {
        String lowerName = feature.getName().toLowerCase(Locale.ROOT);
        String underscored = lowerName.replaceAll("[^a-z0-9]+", "_");
        return underscored.replaceAll("^_|_$", "");
    }
}
