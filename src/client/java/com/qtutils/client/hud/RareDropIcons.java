package com.qtutils.client.hud;

import com.google.common.collect.ImmutableMultimap;
import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import com.mojang.authlib.properties.PropertyMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ResolvableProfile;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.UUID;

/**
 * The items the rare drop alert shows in its totem animation: a red dye for the Tier Boost Core,
 * an enchanted book for the books, and the heads SkyBlock uses for the Ender Dragon pet and the
 * dyes. A head is an ordinary player head whose skin is read from the game's texture server by its
 * hash, the same hashes the SkyBlock item repository lists. Nothing is sent but that skin lookup
 * the game does for any head.
 */
public final class RareDropIcons {

    //The skin hashes of the Ender Dragon pet head and the Pearlescent Dye head, from the item repository
    private static final String DRAGON_PET_SKIN = "aec3ff563290b13ff3bcc36898af7eaa988b6cc18dc254147f58374afe9b21b9";
    private static final String DYE_SKIN = "5396ecd3b0f9f2d64397f9c0cea4e30e278aea77bd887236302843879aa4645d";
    private static final String SKIN_URL = "http://textures.minecraft.net/texture/";

    private RareDropIcons() {
    }

    /**
     * Returns the icon for the Tier Boost Core.
     *
     * @return a red dye
     */
    public static ItemStack redDye() {
        return new ItemStack(Items.DYE.red());
    }

    /**
     * Returns the icon for an enchantment book.
     *
     * @return an enchanted book
     */
    public static ItemStack enchantedBook() {
        return new ItemStack(Items.ENCHANTED_BOOK);
    }

    /**
     * Returns the icon for an Ender Dragon pet.
     *
     * @return the pet's head
     */
    public static ItemStack dragonPet() {
        return head(DRAGON_PET_SKIN);
    }

    /**
     * Returns the icon for a dye.
     *
     * @return the dye's head
     */
    public static ItemStack dye() {
        return head(DYE_SKIN);
    }

    /**
     * Builds the player head with a skin.
     *
     * @param hash the skin's hash on the texture server
     * @return the head
     */
    static ItemStack head(String hash) {
        ItemStack stack = new ItemStack(Items.PLAYER_HEAD);
        stack.set(DataComponents.PROFILE, ResolvableProfile.createResolved(profile(hash)));
        return stack;
    }

    /**
     * Builds the profile that carries a skin: the one property the game reads a head's skin from.
     *
     * @param hash the skin's hash on the texture server
     * @return the profile
     */
    static GameProfile profile(String hash) {
        String json = "{\"textures\":{\"SKIN\":{\"url\":\"" + SKIN_URL + hash + "\"}}}";
        String value = Base64.getEncoder().encodeToString(json.getBytes(StandardCharsets.UTF_8));
        UUID id = UUID.nameUUIDFromBytes(hash.getBytes(StandardCharsets.UTF_8));
        PropertyMap properties = new PropertyMap(ImmutableMultimap.of("textures", new Property("textures", value)));
        return new GameProfile(id, "QTUtils", properties);
    }
}
