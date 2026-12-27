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
import com.qtutils.client.featuremanager.settings.ChoiceSetting;
import com.qtutils.client.featuremanager.settings.ColorSetting;
import com.qtutils.client.featuremanager.settings.IntSetting;
import com.qtutils.client.featuremanager.settings.Setting;
import com.qtutils.client.gui.model.EditorOptions;
import com.qtutils.client.gui.model.FoldState;
import com.qtutils.client.gui.model.GuiTheme;
import com.qtutils.client.gui.model.HudAlign;
import com.qtutils.client.gui.model.HudLayout;
import com.qtutils.client.record.RecordSource;
import com.qtutils.client.record.Recorder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Loads and saves {@code config/qtutils.json}: every feature's on/off state and settings, the Theme
 * page, the GUI editor's places and looks, the folds of the settings window, the dismissed prompts and debug mode. Only values that
 * differ from the built-in ones are written for the HUD and colors. A file that cannot be read is
 * kept as {@code qtutils.json.unreadable} before the defaults are written.
 */
public final class ConfigManager {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path CONFIG_PATH = FabricLoader.getInstance()
            .getConfigDir()
            .resolve("qtutils.json");

    //Top-level key of the prompt ids the player asked not to see again
    private static final String DISMISSED_PROMPTS_KEY = "dismissed_prompts";
    //Top-level key of the Theme page: accent and secondary colors, background opacity and text size
    private static final String THEME_KEY = "theme";
    //Top-level key of the on-screen elements whose place, size or look was changed in the GUI editor
    private static final String HUD_KEY = "hud";
    //Top-level key of what the GUI editor shows
    private static final String EDITOR_KEY = "gui_editor";
    //Top-level key of what is folded in the settings window's sidebar
    private static final String FOLDED_KEY = "folded";
    //Top-level key of the global debug mode switched with /qt debug
    private static final String DEBUG_MODE_KEY = "debug_mode";
    //Top-level key of the sources chosen on the recorder page
    private static final String RECORD_SOURCES_KEY = "record_sources";

    //Private constructor to prevent instantiation of this utility class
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
                    loadEditor(root);
                    loadFolds(root);
                    loadRecordSources(root);
                    if (root.has(DEBUG_MODE_KEY) && root.get(DEBUG_MODE_KEY).isJsonPrimitive()) {
                        DebugMode.setEnabled(root.get(DEBUG_MODE_KEY).getAsBoolean());
                    }

                    for (Feature feature : manager.getFeatures()) {
                        loadFormerFeatures(root, feature);
                        loadFeature(root, feature);
                    }
                } else {
                    keepUnreadable();
                }
            } catch (IOException | RuntimeException e) {
                QTUtils.LOGGER.warn("Failed to load config, using defaults: {}", e.getMessage());
                keepUnreadable();
            }
        }
        manager.settleRequirements();
        save(manager);
    }

    /**
     * Restores one feature's on/off state and settings. A value that cannot be read is skipped, so
     * one bad entry does not cost the rest of the file.
     *
     * @param root    the parsed config root
     * @param feature the feature
     */
    private static void loadFeature(JsonObject root, Feature feature) {
        String featureKey = toKey(feature);
        //A renamed feature reads what it was saved under before; once saved, its new key is used
        if (!root.has(featureKey) && feature.getLegacyConfigKey() != null) featureKey = feature.getLegacyConfigKey();
        if (!root.has(featureKey)) return;
        JsonElement entry = root.get(featureKey);
        try {
            if (entry.isJsonPrimitive()) {
                //The oldest format saved only the on/off state
                feature.setEnabled(entry.getAsBoolean());
            } else if (entry.isJsonObject()) {
                JsonObject featureObj = entry.getAsJsonObject();
                Boolean enabled = readFlag(featureObj, "enabled");
                if (enabled != null) feature.setEnabled(enabled);
                if (featureObj.has("settings") && featureObj.get("settings").isJsonObject()) {
                    loadFeatureSettings(feature, featureObj.getAsJsonObject("settings"));
                }
            }
        } catch (RuntimeException e) {
            QTUtils.LOGGER.warn("Skipped the saved state of {}: {}", feature.getName(), e.getMessage());
        }
    }

    //Gives a setting that used to be a feature that feature's switch. Its own saved value, read after this, wins
    private static void loadFormerFeatures(JsonObject root, Feature feature) {
        for (Setting<?> setting : feature.getSettings()) {
            if (!(setting instanceof BooleanSetting flag) || flag.getFormerFeature() == null) continue;
            JsonElement former = root.get(flag.getFormerFeature());
            Boolean enabled = former != null && former.isJsonObject() ? readFlag(former.getAsJsonObject(), "enabled") : null;
            if (enabled != null) flag.setValue(enabled);
        }
    }

    /**
     * Copies a config file that could not be read next to it, before it is written over with the
     * defaults, so a hand edit that went wrong can be fixed and put back.
     */
    private static void keepUnreadable() {
        Path copy = CONFIG_PATH.resolveSibling("qtutils.json.unreadable");
        try {
            Files.copy(CONFIG_PATH, copy, StandardCopyOption.REPLACE_EXISTING);
            QTUtils.LOGGER.warn("The unreadable config was kept as {}", copy.getFileName());
        } catch (IOException e) {
            QTUtils.LOGGER.warn("Could not keep the unreadable config: {}", e.getMessage());
        }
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
            if (!settingsObj.has(settingKey) && setting instanceof BooleanSetting flag && flag.getFormerKey() != null) {
                settingKey = flag.getFormerKey();
            }
            if (!settingsObj.has(settingKey)) continue;

            JsonElement valElement = settingsObj.get(settingKey);
            try {
                loadSetting(setting, valElement);
            } catch (RuntimeException e) {
                //A value of the wrong type keeps the setting's default
                QTUtils.LOGGER.warn("Skipped the saved value of {}: {}", settingKey, e.getMessage());
            }
        }
    }

    /**
     * Restores one setting from its saved value.
     *
     * @param setting    the setting
     * @param valElement the saved value
     */
    private static void loadSetting(Setting<?> setting, JsonElement valElement) {
        if (!valElement.isJsonPrimitive()) return;
        if (setting instanceof BooleanSetting boolSetting) {
            boolSetting.setValue(valElement.getAsBoolean());
        } else if (setting instanceof IntSetting intSetting) {
            intSetting.setValue(valElement.getAsInt());
        } else if (setting instanceof ChoiceSetting choice) {
            choice.setValue(valElement.getAsString());
        } else if (setting instanceof ColorSetting colorSetting) {
            Integer color = GuiTheme.parseHex(valElement.getAsString());
            if (color != null) colorSetting.loadSaved(color);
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
                    } else if (setting instanceof ChoiceSetting choice) {
                        settingsObj.addProperty(settingKey, choice.getValue());
                    } else if (setting instanceof ColorSetting colorSetting) {
                        if (colorSetting.isCustom()) settingsObj.addProperty(settingKey, GuiTheme.toHex(colorSetting.getValue()));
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
        Set<String> changed = new LinkedHashSet<>(HudLayout.current().saved().keySet());
        changed.addAll(HudLayout.current().changedLooks());
        for (String id : changed) {
            HudLayout.Placement placement = HudLayout.current().get(id);
            JsonObject place = new JsonObject();
            place.addProperty("x", placement.x());
            place.addProperty("y", placement.y());
            place.addProperty("scale", placement.scale());
            if (HudLayout.current().width(id) > 0) place.addProperty("width", HudLayout.current().width(id));
            if (HudLayout.current().height(id) > 0) place.addProperty("height", HudLayout.current().height(id));
            if (!HudLayout.current().isAccentDefault(id)) {
                place.addProperty("accent", GuiTheme.toHex(HudLayout.current().accent(id)));
            }
            if (!HudLayout.current().isPrimaryDefault(id)) {
                place.addProperty("primary", GuiTheme.toHex(HudLayout.current().primary(id)));
            }
            if (HudLayout.current().align(id) != HudAlign.LEFT) {
                place.addProperty("align", HudLayout.current().align(id).id());
            }
            if (HudLayout.current().background(id)) place.addProperty("background", true);
            if (HudLayout.current().chroma(id)) place.addProperty("chroma", true);
            if (HudLayout.current().chromaSecondary(id)) place.addProperty("chroma_secondary", true);
            hud.add(id, place);
        }
        root.add(HUD_KEY, hud);
        JsonObject editor = new JsonObject();
        editor.addProperty("show_all", EditorOptions.current().showAll());
        editor.addProperty("show_tips", EditorOptions.current().showTips());
        root.add(EDITOR_KEY, editor);
        JsonArray folded = new JsonArray();
        for (String key : FoldState.current().saved()) folded.add(key);
        root.add(FOLDED_KEY, folded);
        root.addProperty(DEBUG_MODE_KEY, DebugMode.isEnabled());
        JsonArray sources = new JsonArray();
        for (RecordSource source : Recorder.shared().selected()) sources.add(source.name());
        if (!sources.isEmpty()) root.add(RECORD_SOURCES_KEY, sources);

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
            HudLayout.current().loadSize(element.getKey(),
                    (int) readNumber(place, "width", 0), (int) readNumber(place, "height", 0));
            if (place.has("accent") && place.get("accent").isJsonPrimitive()) {
                Integer accent = GuiTheme.parseHex(place.get("accent").getAsString());
                if (accent != null) HudLayout.current().loadAccent(element.getKey(), accent);
            }
            if (place.has("primary") && place.get("primary").isJsonPrimitive()) {
                Integer primary = GuiTheme.parseHex(place.get("primary").getAsString());
                if (primary != null) HudLayout.current().loadPrimary(element.getKey(), primary);
            }
            HudAlign align = place.has("align") && place.get("align").isJsonPrimitive()
                    ? HudAlign.fromId(place.get("align").getAsString()) : null;
            Boolean background = readFlag(place, "background");
            Boolean chroma = readFlag(place, "chroma");
            Boolean secondaryChroma = readFlag(place, "chroma_secondary");
            HudLayout.current().loadLook(element.getKey(), align, background, chroma, secondaryChroma);
        }
    }

    //Restores whether the GUI editor shows every element and its tips
    private static void loadEditor(JsonObject root) {
        if (!root.has(EDITOR_KEY) || !root.get(EDITOR_KEY).isJsonObject()) return;
        JsonObject editor = root.getAsJsonObject(EDITOR_KEY);
        Boolean showAll = readFlag(editor, "show_all");
        Boolean showTips = readFlag(editor, "show_tips");
        if (showAll != null) EditorOptions.current().setShowAll(showAll);
        if (showTips != null) EditorOptions.current().setShowTips(showTips);
    }

    //Restores what was folded in the settings window's sidebar
    private static void loadFolds(JsonObject root) {
        if (!root.has(FOLDED_KEY) || !root.get(FOLDED_KEY).isJsonArray()) return;
        List<String> keys = new ArrayList<>();
        for (JsonElement element : root.getAsJsonArray(FOLDED_KEY)) {
            if (element.isJsonPrimitive()) keys.add(element.getAsString());
        }
        FoldState.current().load(keys);
    }

    /**
     * Reads a true or false value from a JSON object.
     *
     * @param object the object
     * @param key    the key
     * @return the value, or {@code null} if missing or not a boolean
     */
    private static Boolean readFlag(JsonObject object, String key) {
        if (!object.has(key) || !object.get(key).isJsonPrimitive()) return null;
        if (!object.get(key).getAsJsonPrimitive().isBoolean()) return null;
        return object.get(key).getAsBoolean();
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

    //Restores the sources chosen on the recorder page; a name no longer known is skipped
    private static void loadRecordSources(JsonObject root) {
        if (!root.has(RECORD_SOURCES_KEY) || !root.get(RECORD_SOURCES_KEY).isJsonArray()) return;
        for (JsonElement element : root.getAsJsonArray(RECORD_SOURCES_KEY)) {
            for (RecordSource source : RecordSource.values()) {
                if (element.isJsonPrimitive() && source.name().equals(element.getAsString())) {
                    Recorder.shared().setSelected(source, true);
                }
            }
        }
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
