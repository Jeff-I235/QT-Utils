package com.qtutils.client.features.render;

import com.google.common.collect.MapMaker;
import com.qtutils.client.featuremanager.core.Category;
import com.qtutils.client.featuremanager.core.Feature;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.PlayerSkinRenderCache.RenderInfo;
import net.minecraft.core.ClientAsset;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ResolvableProfile;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/**
 * Stops animated heads from flickering. Hypixel animates a skin by giving the head another texture
 * every few ticks. The game draws the default player head until a texture is loaded, and also when
 * Hypixel sends the head without one for a tick, as it does the first time around. This keeps
 * drawing the skin before until then. Everything runs on the render thread.
 */
public final class SmoothSkinsFeature extends Feature {

    private static final int MAX_ITEMS = 256;
    private static final int MAX_SKINS = 1_024;

    private static SmoothSkinsFeature instance;

    //Who holds the item that is being prepared for drawing, or null
    private static HeldBy holder;

    //A hand of one entity. The number is the object's own, since entity ids are used again in the next lobby
    private record HeldBy(int entity, ItemDisplayContext hand) {}

    //Every skin that was loaded. The game forgets them after 5 minutes, though their textures stay
    private final Map<ResolvableProfile, RenderInfo> loaded = LastReady.recent(MAX_SKINS);
    //By the item's own id, or by the hand that holds one without an id
    private final LastReady<Object, ResolvableProfile> onItems = LastReady.on(LastReady.recent(MAX_ITEMS));
    private final LastReady<LivingEntity, ResolvableProfile> worn = LastReady.on(new MapMaker().weakKeys().makeMap());
    //Every change of an item is a new stack, so its data is read only once
    private final Map<ItemStack, String> keys = new MapMaker().weakKeys().makeMap();

    public SmoothSkinsFeature() {
        super("Smooth Animated Skins", "Stops helmets, pets and other animated heads from flickering.",
                Category.VISUALS, false);
        instance = this;
    }

    private static SmoothSkinsFeature active() {
        SmoothSkinsFeature feature = instance;
        return feature != null && feature.isEnabled() ? feature : null;
    }

    //Called around preparing the item an entity holds. A pet is a head held by an invisible one
    public static void holding(Entity entity, ItemDisplayContext hand) {
        holder = active() == null ? null : new HeldBy(System.identityHashCode(entity), hand);
    }

    public static void doneHolding() {
        holder = null;
    }

    /**
     * Returns the skin to draw on a head item.
     *
     * @param stack the item
     * @param skin  its skin now, or {@code null}
     * @return the skin, or the item's last one
     */
    public static ResolvableProfile onItem(ItemStack stack, ResolvableProfile skin) {
        SmoothSkinsFeature feature = active();
        return feature == null ? skin : feature.guard().ask(skin, () -> feature.chooseFor(stack, skin));
    }

    /**
     * Returns the skin to draw on a player head someone wears.
     *
     * @param wearer who wears it
     * @param skin   its skin now, or {@code null}
     * @return the skin, or the last one they wore
     */
    public static ResolvableProfile onWearer(LivingEntity wearer, ResolvableProfile skin) {
        SmoothSkinsFeature feature = active();
        return feature == null ? skin
                : feature.guard().ask(skin, () -> feature.worn.choose(wearer, skin, feature.stateOf(skin), now()));
    }

    /**
     * Returns how to draw a skin.
     *
     * @param skin the skin
     * @param game what the game would draw, which is the default head while it loads
     * @return how to draw it, also if the game has to load it again
     */
    public static RenderInfo drawn(ResolvableProfile skin, RenderInfo game) {
        SmoothSkinsFeature feature = active();
        return feature == null ? game : feature.guard().ask(game, () -> feature.lastLoaded(skin, game));
    }

    private ResolvableProfile chooseFor(ItemStack stack, ResolvableProfile skin) {
        String id = keys.computeIfAbsent(stack, SmoothSkinsFeature::keyOf);
        Object key = id.isEmpty() ? holder : id;
        return key == null ? skin : onItems.choose(key, skin, stateOf(skin), now());
    }

    private RenderInfo lastLoaded(ResolvableProfile skin, RenderInfo game) {
        if (hasTexture(skin, game)) {
            loaded.put(skin, game);
            return game;
        }
        RenderInfo before = loaded.get(skin);
        return before == null ? game : before;
    }

    //Asking also makes the game load it
    private LastReady.State stateOf(ResolvableProfile skin) {
        if (skin == null) return LastReady.State.BLANK;
        CompletableFuture<Optional<RenderInfo>> loading = Minecraft.getInstance().playerSkinRenderCache().lookup(skin);
        if (loaded.containsKey(skin)) return LastReady.State.READY;
        if (!loading.isDone()) return LastReady.State.LOADING;
        RenderInfo info = loading.isCompletedExceptionally() ? null : loading.join().orElse(null);
        return hasTexture(skin, info) ? LastReady.State.READY : LastReady.State.BLANK;
    }

    //Whether this is the head's own texture, and not one of the default players the game falls back to
    private static boolean hasTexture(ResolvableProfile skin, RenderInfo info) {
        if (info == null) return false;
        return info.playerSkin().body() instanceof ClientAsset.DownloadedTexture || skin.skinPatch().body().isPresent();
    }

    private static long now() {
        return System.nanoTime() / 1_000_000;
    }

    private static String keyOf(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null) return "";
        CompoundTag tag = data.copyTag();
        return HeadItemKey.of(tag.getStringOr("uuid", ""), tag.getStringOr("petInfo", ""));
    }

    @Override
    protected void onDisable() {
        loaded.clear();
        onItems.clear();
        worn.clear();
        keys.clear();
    }
}
