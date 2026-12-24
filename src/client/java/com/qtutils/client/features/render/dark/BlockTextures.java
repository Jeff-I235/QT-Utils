package com.qtutils.client.features.render.dark;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/**
 * Finds which textures a block uses, by following its block state file to its models and their
 * parents. It reads whatever the player's resource packs have in place, so a pack that gives a block
 * other models or textures is followed too.
 */
public final class BlockTextures {

    private static final String DEFAULT_NAMESPACE = "minecraft:";

    private final Function<String, JsonElement> blockStates;
    private final Function<String, JsonElement> models;
    private final Set<String> readModels = new HashSet<>();
    private final Set<String> textures = new LinkedHashSet<>();

    /**
     * Creates the finder. Both readers take an id with its namespace and return {@code null} for a
     * file that is missing or broken.
     *
     * @param blockStates reads a block state file
     * @param models      reads a model file
     */
    public BlockTextures(Function<String, JsonElement> blockStates, Function<String, JsonElement> models) {
        this.blockStates = blockStates;
        this.models = models;
    }

    //Adds the textures of a block, such as "end_stone"
    public void addBlock(String block) {
        findModels(blockStates.apply(withNamespace(block)));
    }

    //The textures found so far, with their namespaces
    public Set<String> textures() {
        return textures;
    }

    //Every "model" anywhere in the file: variants, random choices and multipart all name them so
    private void findModels(JsonElement json) {
        if (json == null) return;
        if (json.isJsonArray()) {
            json.getAsJsonArray().forEach(this::findModels);
        } else if (json.isJsonObject()) {
            for (Map.Entry<String, JsonElement> entry : json.getAsJsonObject().entrySet()) {
                if (entry.getKey().equals("model") && isText(entry.getValue())) {
                    readModel(entry.getValue().getAsString());
                } else {
                    findModels(entry.getValue());
                }
            }
        }
    }

    private void readModel(String name) {
        String id = withNamespace(name);
        if (!readModels.add(id)) return;
        JsonElement json = models.apply(id);
        if (json == null || !json.isJsonObject()) return;
        JsonObject model = json.getAsJsonObject();
        JsonElement own = model.get("textures");
        if (own != null && own.isJsonObject()) {
            for (Map.Entry<String, JsonElement> entry : own.getAsJsonObject().entrySet()) addTexture(entry.getValue());
        }
        if (isText(model.get("parent"))) readModel(model.get("parent").getAsString());
    }

    //A texture is a name, or an object with the name under "sprite"
    private void addTexture(JsonElement value) {
        JsonElement name = value.isJsonObject() ? value.getAsJsonObject().get("sprite") : value;
        if (!isText(name)) return;
        String texture = name.getAsString();
        //A # points at another texture of the same model
        if (!texture.startsWith("#")) textures.add(withNamespace(texture));
    }

    private static boolean isText(JsonElement json) {
        return json != null && json.isJsonPrimitive() && json.getAsJsonPrimitive().isString();
    }

    private static String withNamespace(String id) {
        return id.indexOf(':') < 0 ? DEFAULT_NAMESPACE + id : id;
    }
}
