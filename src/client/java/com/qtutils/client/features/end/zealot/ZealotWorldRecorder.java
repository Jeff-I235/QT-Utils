package com.qtutils.client.features.end.zealot;

import net.minecraft.ChatFormatting;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.StringJoiner;

/**
 * Adds two possible sources of kill information to a recording, so they can be studied before the
 * tracker relies on them: the SkyBlock data of the hotbar items, which holds weapon counters, and
 * the health name tags of nearby mobs. It only reads what the client already has.
 */
final class ZealotWorldRecorder {

    private static final int HOTBAR_SIZE = 9;
    //Armor and the off hand, which the inventory numbers after the main slots
    private static final int FIRST_EXTRA_SLOT = 36;
    private static final int LAST_EXTRA_SLOT = 40;
    private static final int TRACKED_SLOTS = LAST_EXTRA_SLOT + 1;
    private static final String HEALTH_MARK = "❤";
    //A health tag floats straight above its mob, within this many blocks sideways and up
    private static final double TAG_REACH = 1.0;
    private static final double TAG_HEIGHT = 4.0;

    private final String[] itemData = new String[TRACKED_SLOTS];
    private final Map<Integer, Tag> tags = new HashMap<>();
    //Mobs already logged as dying, and the health tag last seen above each living mob
    private final Set<Integer> loggedDeaths = new HashSet<>();
    private final Map<Integer, String> tagAbove = new HashMap<>();
    //Where and when each living mob was first seen, and how far it has moved since
    private final Map<Integer, Track> tracks = new HashMap<>();

    /**
     * What is known of a mob's life as the client saw it.
     *
     * @param firstAt   when it was first seen, in milliseconds
     * @param first     where it was first seen
     * @param lastX     where it was last seen
     * @param lastY     where it was last seen
     * @param lastZ     where it was last seen
     * @param travelled how far it has moved since it was first seen
     */
    private record Track(long firstAt, String first, double lastX, double lastY, double lastZ,
                         double travelled) {
    }

    /**
     * A health name tag as last seen.
     *
     * @param text     the tag text
     * @param position the coordinates
     */
    private record Tag(String text, String position) {
    }

    //Creates an empty recorder
    ZealotWorldRecorder() {
    }

    //Forgets what was seen, so that everything is written again
    void reset() {
        for (int slot = 0; slot < TRACKED_SLOTS; slot++) {
            itemData[slot] = null;
        }
        tags.clear();
        loggedDeaths.clear();
        tagAbove.clear();
        tracks.clear();
    }

    /**
     * Writes whatever changed since the last tick.
     *
     * @param entities the entities to look through
     * @param level    the world
     * @param player   the player
     * @param recorder the running recording
     * @param now      the current time
     */
    void capture(Iterable<Entity> entities, ClientLevel level, LocalPlayer player, ZealotRecorder recorder, long now) {
        captureItems(player, recorder, now);
        captureTags(entities, player, recorder, now);
        captureDeaths(entities, level, player, recorder, now);
    }

    /**
     * Logs each mob that starts its death animation (it tips over and turns red), with its entity
     * type, distance and the health tag last seen above it. The server sends the death of any mob
     * the client can see, even beyond the range where its name tag still updates, so this may count
     * kills the tags miss. The counting reads the same deaths through NestTagScanner.
     *
     * @param entities the entities to look through
     * @param level    the client world
     * @param player   the local player
     * @param recorder the recording
     * @param now      the current time
     */
    private void captureDeaths(Iterable<Entity> entities, ClientLevel level, LocalPlayer player, ZealotRecorder recorder, long now) {
        Set<Integer> present = new HashSet<>();
        for (Entity entity : entities) {
            if (!(entity instanceof LivingEntity living)) continue;
            if (entity instanceof Player || entity instanceof ArmorStand) continue;
            int id = entity.getId();
            present.add(id);
            if (!living.isDeadOrDying()) {
                String tag = tagNear(level, entity);
                if (tag != null) tagAbove.put(id, tag);
                follow(entity, now);
                continue;
            }
            if (!loggedDeaths.add(id)) continue;
            String type = String.valueOf(EntityType.getKey(entity.getType()));
            String range = String.format(Locale.ROOT, "%.1f", entity.distanceTo(player));
            String position = position(entity.getX(), entity.getY(), entity.getZ());
            String tag = tagAbove.getOrDefault(id, "");
            recorder.log(now, "DEATH", singleLine("id=" + id + " type=" + type + " dist=" + range
                    + " at=" + position + " tag=" + tag));
            recorder.log(now, "DEATHINFO", singleLine("id=" + id + " " + describeBody(living, now)));
        }
        loggedDeaths.retainAll(present);
        tagAbove.keySet().retainAll(present);
        tracks.keySet().retainAll(present);
    }

    //Notes where a living mob is, and adds the distance it moved since the last tick
    private void follow(Entity entity, long now) {
        Track track = tracks.get(entity.getId());
        if (track == null) {
            tracks.put(entity.getId(), new Track(now, position(entity.getX(), entity.getY(), entity.getZ()),
                    entity.getX(), entity.getY(), entity.getZ(), 0));
            return;
        }
        double dx = entity.getX() - track.lastX();
        double dy = entity.getY() - track.lastY();
        double dz = entity.getZ() - track.lastZ();
        double moved = track.travelled() + Math.sqrt(dx * dx + dy * dy + dz * dz);
        tracks.put(entity.getId(), new Track(track.firstAt(), track.first(),
                entity.getX(), entity.getY(), entity.getZ(), moved));
    }

    /**
     * Describes a dying mob's body, to find out whether zealots, Voidlings and plain Endermen can be
     * told apart without their name tags: its size, health, equipment, every entity data value the
     * server set away from the default (such as the carried block), and how long and how far it was
     * seen alive.
     *
     * @param living the dying mob
     * @param now    the current time
     * @return the {@code DEATHINFO} fields
     */
    private String describeBody(LivingEntity living, long now) {
        StringBuilder out = new StringBuilder();
        out.append(String.format(Locale.ROOT, "w=%.2f h=%.2f scale=%.2f eye=%.2f hp=%.1f maxhp=%.1f speed=%.3f",
                living.getBbWidth(), living.getBbHeight(), living.getScale(), living.getEyeHeight(),
                living.getHealth(), living.getMaxHealth(), living.getSpeed()));
        out.append(" baby=").append(living.isBaby()).append(" invisible=").append(living.isInvisible());
        out.append(" pose=").append(living.getPose()).append(" age=").append(living.tickCount);
        Track track = tracks.get(living.getId());
        if (track != null) {
            out.append(" seen=").append(now - track.firstAt()).append(" first=").append(track.first());
            out.append(String.format(Locale.ROOT, " travelled=%.1f", track.travelled()));
        }
        StringJoiner equipment = new StringJoiner(",");
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            ItemStack stack = living.getItemBySlot(slot);
            if (stack.isEmpty()) continue;
            equipment.add(slot.getName() + ":" + stack.getItem());
        }
        out.append(" equip=[").append(equipment).append("]");
        StringJoiner data = new StringJoiner(",");
        for (SynchedEntityData.DataValue<?> value : living.getEntityData().getNonDefaultValues()) {
            data.add(value.id() + "=" + value.value());
        }
        out.append(" data=[").append(data).append("]");
        return out.toString();
    }

    /**
     * Finds the health tag floating above a mob: a named entity with the heart mark straight above
     * it, within a few blocks.
     *
     * @param level the client world
     * @param mob   the mob
     * @return the tag text, or {@code null} if none is above it
     */
    private String tagNear(ClientLevel level, Entity mob) {
        String best = null;
        double bestGap = Double.MAX_VALUE;
        for (Map.Entry<Integer, Tag> entry : tags.entrySet()) {
            Entity stand = level.getEntity(entry.getKey());
            if (stand == null) continue;
            double dx = stand.getX() - mob.getX();
            double dz = stand.getZ() - mob.getZ();
            double dy = stand.getY() - mob.getY();
            if (Math.abs(dx) > TAG_REACH || Math.abs(dz) > TAG_REACH || dy < 0 || dy > TAG_HEIGHT) continue;
            double gap = dx * dx + dz * dz;
            if (gap < bestGap) {
                bestGap = gap;
                best = entry.getValue().text();
            }
        }
        return best;
    }

    /**
     * Writes an {@code ITEM} line for each hotbar, armor and off hand slot whose data changed.
     *
     * @param player   the player
     * @param recorder the running recording
     * @param now      the current time
     */
    private void captureItems(LocalPlayer player, ZealotRecorder recorder, long now) {
        for (int slot = 0; slot < TRACKED_SLOTS; slot++) {
            boolean tracked = slot < HOTBAR_SIZE || slot >= FIRST_EXTRA_SLOT;
            if (!tracked) continue;
            ItemStack stack = player.getInventory().getItem(slot);
            CustomData customData = stack.get(DataComponents.CUSTOM_DATA);
            if (customData == null) continue;
            CompoundTag tag = customData.copyTag();
            Component hoverName = stack.getHoverName();
            String name = plainText(hoverName);
            String line = "slot=" + slot + " name=" + name + " data=" + tag;
            if (line.equals(itemData[slot])) continue;
            itemData[slot] = line;
            recorder.log(now, "ITEM", singleLine(line));
        }
    }

    /**
     * Writes a {@code TAG} line when a health name tag appears or changes, and a {@code TAGGONE}
     * line when it disappears. Distances show whether a mob was killed or merely went out of range.
     *
     * @param entities the entities to look through
     * @param player   the player
     * @param recorder the running recording
     * @param now      the current time
     */
    private void captureTags(Iterable<Entity> entities, LocalPlayer player, ZealotRecorder recorder,
                             long now) {
        Set<Integer> present = new HashSet<>();
        for (Entity entity : entities) {
            Component customName = entity.getCustomName();
            if (customName == null) continue;
            String text = plainText(customName);
            if (!text.contains(HEALTH_MARK)) continue;
            int id = entity.getId();
            present.add(id);
            String position = position(entity.getX(), entity.getY(), entity.getZ());
            Tag previous = tags.put(id, new Tag(text, position));
            if (previous != null && previous.text().equals(text)) continue;
            double distance = entity.distanceTo(player);
            recorder.log(now, "TAG", singleLine(describe(id, distance, position, player, text)));
        }

        Iterator<Map.Entry<Integer, Tag>> iterator = tags.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<Integer, Tag> entry = iterator.next();
            if (present.contains(entry.getKey())) continue;
            Tag last = entry.getValue();
            String details = "id=" + entry.getKey() + " at=" + last.position()
                    + " player=" + position(player.getX(), player.getY(), player.getZ())
                    + " text=" + last.text();
            recorder.log(now, "TAGGONE", singleLine(details));
            iterator.remove();
        }
    }

    /**
     * Formats a name tag with where the player was standing and looking.
     *
     * @param id       the entity number
     * @param distance the distance from the player
     * @param position the tag coordinates
     * @param player   the player
     * @param text     the tag text
     * @return the line
     */
    private static String describe(int id, double distance, String position, LocalPlayer player,
                                   String text) {
        String own = position(player.getX(), player.getY(), player.getZ());
        String look = String.format(Locale.ROOT, "%.1f,%.1f", player.getYRot(), player.getXRot());
        String range = String.format(Locale.ROOT, "%.1f", distance);
        return "id=" + id + " dist=" + range + " at=" + position + " player=" + own
                + " look=" + look + " text=" + text;
    }

    /**
     * Formats coordinates.
     *
     * @param x x coordinate
     * @param y y coordinate
     * @param z z coordinate
     * @return the text
     */
    private static String position(double x, double y, double z) {
        return String.format(Locale.ROOT, "%.1f,%.1f,%.1f", x, y, z);
    }

    /**
     * Returns a component's text with legacy formatting codes removed.
     *
     * @param component the component
     * @return the plain text, never {@code null}
     */
    private static String plainText(Component component) {
        String raw = component.getString();
        String stripped = ChatFormatting.stripFormatting(raw);
        return (stripped == null) ? "" : stripped;
    }

    /**
     * Keeps an event on one line of the recording.
     *
     * @param text the text
     * @return the text without line breaks or tabs
     */
    private static String singleLine(String text) {
        String withoutBreaks = text.replace('\n', ' ');
        String withoutReturns = withoutBreaks.replace('\r', ' ');
        return withoutReturns.replace('\t', ' ');
    }
}
