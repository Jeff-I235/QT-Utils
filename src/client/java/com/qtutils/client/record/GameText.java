package com.qtutils.client.record;

import com.mojang.authlib.properties.Property;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.StringJoiner;

/**
 * The wording of game types in a recording: names and ids instead of the objects' insides.
 */
public final class GameText {

    private GameText() {}

    //Describes any game object as one line
    static String of(Object value) {
        return ObjectDump.describe(value, GameText::special);
    }

    //The text of one type that needs its own wording, or null to walk its fields
    private static String special(Object value) {
        if (value instanceof Component component) return "\"" + component.getString() + "\"";
        if (value instanceof ItemStack stack) return item(stack);
        if (value instanceof Holder<?> holder) return holder.getRegisteredName();
        if (value instanceof Identifier || value instanceof BlockState || value instanceof Tag) return value.toString();
        if (value instanceof ResourceKey<?> key) return key.identifier().toString();
        if (value instanceof EntityType<?> type) return String.valueOf(BuiltInRegistries.ENTITY_TYPE.getKey(type));
        if (value instanceof Item item) return String.valueOf(BuiltInRegistries.ITEM.getKey(item));
        if (value instanceof Block block) return String.valueOf(BuiltInRegistries.BLOCK.getKey(block));
        if (value instanceof ParticleOptions options) {
            String kind = String.valueOf(BuiltInRegistries.PARTICLE_TYPE.getKey(options.getType()));
            //A plain particle is its own type and has nothing more to say
            if (options == options.getType()) return kind;
            return kind + " " + ObjectDump.describe(options, inner -> inner == options ? null : special(inner));
        }
        if (value instanceof SynchedEntityData.DataValue<?> data) return data.id() + "=" + of(data.value());
        if (value instanceof ByteBuf buffer) return "bytes(" + buffer.readableBytes() + ")";
        return null;
    }

    //An item with what SkyBlock puts on it
    static String item(ItemStack stack) {
        if (stack.isEmpty()) return "empty";
        StringBuilder out = new StringBuilder();
        out.append(BuiltInRegistries.ITEM.getKey(stack.getItem())).append(" x").append(stack.getCount());
        out.append(" name=\"").append(stack.getHoverName().getString()).append('"');
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (data != null) out.append(" data=").append(data.copyTag());
        if (stack.is(Items.PLAYER_HEAD)) out.append(" skin=").append(skin(stack.get(DataComponents.PROFILE)));
        ItemLore lore = stack.get(DataComponents.LORE);
        if (lore != null) {
            StringJoiner lines = new StringJoiner(" | ");
            for (Component line : lore.lines()) lines.add(line.getString());
            out.append(" lore=[").append(lines).append(']');
        }
        return out.toString();
    }

    //The start of the hash of a head's texture, or "none"
    public static String skin(ResolvableProfile profile) {
        if (profile == null) return "none";
        for (Property textures : profile.partialProfile().properties().get("textures")) return SkinText.of(textures.value());
        return "none";
    }
}
