package com.qtutils.client.record;

import com.qtutils.client.data.GameData;
import com.qtutils.client.data.ArrowVolleys;
import com.qtutils.client.mixin.BossHealthOverlayAccessor;
import com.qtutils.client.visibility.EntityVisibility;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.LerpingBossEvent;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.StringJoiner;

/**
 * Writes what the client is showing, once a tick: entities, positions, the tab list, sidebar, boss
 * bars, screens and inventory, each only when it changes. Chat is written as it arrives.
 */
public final class ViewRecorder {

    //Positions are written twice a second
    private static final int POSITION_TICKS = 10;
    //The blocks around the player are counted at most every 2 seconds, and only after moving this far
    private static final int SURVEY_TICKS = 40;
    private static final double SURVEY_DISTANCE = 15;
    //How many of the nearest players are listed for a new projectile
    private static final int NEAR_PLAYERS = 3;

    private final Map<Integer, Seen> seen = new HashMap<>();
    private final Map<Integer, String> slots = new HashMap<>();
    private BlockPos surveyed;
    private ClientLevel level;
    private String tabText = "";
    private String sidebarText = "";
    private String bossText = "";
    private String menuText = "";
    private int ticks;

    //An entity as last written
    private record Seen(String state, String at) {}

    //Listens for chat, which is written as it arrives
    public void register() {
        ClientReceiveMessageEvents.GAME.register((message, overlay) -> chat(message, overlay, false));
        ClientReceiveMessageEvents.GAME_CANCELED.register((message, overlay) -> chat(message, overlay, true));
    }

    private void chat(Component message, boolean overlay, boolean hidden) {
        Recorder recorder = Recorder.shared();
        if (!recorder.isOn(RecordSource.CHAT_SHOWN)) return;
        String tag = overlay ? "VIEWBAR" : hidden ? "VIEWHIDDEN" : "VIEWCHAT";
        recorder.log(Recorder.now(), tag, message.getString());
    }

    //Writes whatever changed since the last tick
    public void tick(Minecraft client) {
        Recorder recorder = Recorder.shared();
        if (!recorder.isRecording()) {
            forget();
            return;
        }
        LocalPlayer player = client.player;
        if (client.level == null || player == null) return;
        if (client.level != level) {
            forget();
            level = client.level;
            recorder.log(Recorder.now(), "WORLD", "dimension=" + level.dimension().identifier() + " you=" + player.getId());
        }
        ticks++;
        if (recorder.isOn(RecordSource.ENTITIES)) entities(recorder, player);
        if (recorder.isOn(RecordSource.POSITIONS) && ticks % POSITION_TICKS == 0) positions(recorder, player);
        if (recorder.isOn(RecordSource.TAB_TEXT)) {
            String now = String.join(" | ", GameData.shared().tabList().texts());
            if (!now.equals(tabText)) recorder.log(Recorder.now(), "VIEWTAB", tabText = now);
        }
        if (recorder.isOn(RecordSource.SIDEBAR)) {
            String now = GameData.shared().sidebar().title() + " | " + String.join(" | ", GameData.shared().sidebar().lines());
            if (!now.equals(sidebarText)) recorder.log(Recorder.now(), "VIEWSIDE", sidebarText = now);
        }
        if (recorder.isOn(RecordSource.BOSS_BARS)) bossBars(recorder, client);
        if (recorder.isOn(RecordSource.MENUS)) screen(recorder, client.gui.screen());
        if (recorder.isOn(RecordSource.INVENTORY)) inventory(recorder, player);
        if (recorder.isOn(RecordSource.BLOCKS_AROUND) && ticks % SURVEY_TICKS == 0) blocks(recorder, player);
    }

    private void forget() {
        level = null;
        surveyed = null;
        seen.clear();
        slots.clear();
        tabText = "";
        sidebarText = "";
        bossText = "";
        menuText = "";
    }

    //New and changed entities, and the ones that went. Projectiles also say who shot them
    private void entities(Recorder recorder, LocalPlayer player) {
        Map<Integer, Entity> present = new HashMap<>();
        for (Entity entity : GameData.shared().entities()) {
            present.put(entity.getId(), entity);
            String state = state(entity, player);
            Seen before = seen.get(entity.getId());
            seen.put(entity.getId(), new Seen(state, at(entity)));
            if (before != null && before.state().equals(state)) continue;
            String line = "id=" + entity.getId() + " " + state + " at=" + at(entity) + " you=" + at(player);
            if (before == null) line += " new" + (entity instanceof Projectile ? " " + launch(entity, player) : "");
            recorder.log(Recorder.now(), entity instanceof Projectile ? "PROJ" : "ENT", line);
        }
        for (Iterator<Map.Entry<Integer, Seen>> it = seen.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<Integer, Seen> entry = it.next();
            if (present.containsKey(entry.getKey())) continue;
            recorder.log(Recorder.now(), "ENTGONE", "id=" + entry.getKey() + " at=" + entry.getValue().at()
                    + " " + entry.getValue().state());
            it.remove();
        }
    }

    //Everything about an entity that is worth a new line when it changes, so no positions
    private static String state(Entity entity, LocalPlayer player) {
        StringBuilder out = new StringBuilder();
        out.append("type=").append(BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()));
        out.append(" class=").append(entity.getClass().getSimpleName());
        if (entity == player) out.append(" (you)");
        if (entity.getCustomName() != null) out.append(" name=\"").append(entity.getCustomName().getString()).append('"');
        if (entity instanceof Player other) {
            //The id version tells a real player from a mob built as one
            out.append(" player=").append(other.getScoreboardName()).append(" uuid=v").append(other.getUUID().version());
        }
        if (entity.isInvisible()) out.append(" invisible");
        if (entity instanceof LivingEntity living) {
            if (living.isDeadOrDying()) out.append(" dying");
            StringJoiner worn = new StringJoiner(", ");
            for (EquipmentSlot slot : EquipmentSlot.values()) {
                ItemStack stack = living.getItemBySlot(slot);
                if (!stack.isEmpty()) worn.add(slot.getName() + ":" + BuiltInRegistries.ITEM.getKey(stack.getItem()));
            }
            if (worn.length() > 0) out.append(" equip=[").append(worn).append(']');
        }
        if (entity instanceof Projectile projectile) {
            out.append(" shooter=").append(shooter(projectile.getOwner(), player));
            //Whose the mod worked it out to be, when the game does not say
            ArrowVolleys.Owner owner = GameData.shared().arrows().ownerOf(entity);
            if (projectile.getOwner() == null && owner != null) {
                out.append(" belongs=").append(owner.name().toLowerCase(Locale.ROOT));
            }
        }
        //Whether the mod is leaving it out of the drawing
        if (EntityVisibility.shared().hidesEntity(entity)) out.append(" hidden");
        return out.toString();
    }

    private static String shooter(Entity owner, LocalPlayer player) {
        if (owner == null) return "unknown";
        if (owner == player) return "you";
        if (owner instanceof Player other) return "player:" + other.getScoreboardName() + "#" + owner.getId();
        return BuiltInRegistries.ENTITY_TYPE.getKey(owner.getType()) + "#" + owner.getId();
    }

    //Where a new projectile is heading and which players are closest to it, to tell who shot it if the game does not
    private static String launch(Entity projectile, LocalPlayer player) {
        List<Player> players = new ArrayList<>();
        for (Entity entity : GameData.shared().entities()) {
            if (entity instanceof Player other) players.add(other);
        }
        players.sort((a, b) -> Double.compare(a.distanceToSqr(projectile), b.distanceToSqr(projectile)));
        StringJoiner near = new StringJoiner(", ");
        for (Player other : players.subList(0, Math.min(NEAR_PLAYERS, players.size()))) {
            near.add(String.format(Locale.ROOT, "%s#%d %.1f look=%.1f,%.1f", other == player ? "you" : other.getScoreboardName(),
                    other.getId(), Math.sqrt(other.distanceToSqr(projectile)), other.getYRot(), other.getXRot()));
        }
        return String.format(Locale.ROOT, "motion=%.2f,%.2f,%.2f near=[%s]", projectile.getDeltaMovement().x,
                projectile.getDeltaMovement().y, projectile.getDeltaMovement().z, near);
    }

    private static void positions(Recorder recorder, LocalPlayer player) {
        StringJoiner others = new StringJoiner(";");
        for (Entity entity : GameData.shared().entities()) {
            if (entity != player) others.add(entity.getId() + "@" + at(entity));
        }
        recorder.log(Recorder.now(), "POS", String.format(Locale.ROOT, "you=%s look=%.1f,%.1f %s", at(player),
                player.getYRot(), player.getXRot(), others));
    }

    private static String at(Entity entity) {
        return String.format(Locale.ROOT, "%.1f,%.1f,%.1f", entity.getX(), entity.getY(), entity.getZ());
    }

    //What the place is built from, with the area it is in
    private void blocks(Recorder recorder, LocalPlayer player) {
        BlockPos here = player.blockPosition();
        if (surveyed != null && surveyed.closerThan(here, SURVEY_DISTANCE)) return;
        surveyed = here;
        recorder.log(Recorder.now(), "VIEWBLOCKS", "area=\"" + GameData.shared().tabList().area() + "\" at=" + at(player)
                + " " + BlockSurvey.around(level, here));
    }

    private void bossBars(Recorder recorder, Minecraft client) {
        Map<?, LerpingBossEvent> events =
                ((BossHealthOverlayAccessor) client.gui.hud.getBossOverlay()).qtutils$getEvents();
        StringJoiner bars = new StringJoiner(" | ");
        for (LerpingBossEvent event : events.values()) {
            bars.add(event.getName().getString() + " " + Math.round(event.getProgress() * 1000f) / 10f + "%");
        }
        String now = bars.toString();
        if (!now.equals(bossText)) recorder.log(Recorder.now(), "VIEWBOSS", bossText = now);
    }

    //The open screen, and a menu's items again whenever one changes
    private void screen(Recorder recorder, Screen screen) {
        StringBuilder out = new StringBuilder();
        List<String> items = new ArrayList<>();
        if (screen != null) {
            out.append(screen.getClass().getSimpleName()).append(" \"").append(screen.getTitle().getString()).append('"');
            if (screen instanceof AbstractContainerScreen<?> menu) {
                for (Slot slot : menu.getMenu().slots) {
                    if (slot.hasItem()) items.add("slot=" + slot.index + " " + GameText.item(slot.getItem()));
                }
            }
        }
        String now = out + String.join("\n", items);
        if (now.equals(menuText)) return;
        menuText = now;
        recorder.log(Recorder.now(), "VIEWSCREEN", screen == null ? "closed" : out.toString());
        for (String item : items) recorder.log(Recorder.now(), "VIEWSLOT", item);
    }

    private void inventory(Recorder recorder, LocalPlayer player) {
        int size = player.getInventory().getContainerSize();
        for (int slot = 0; slot < size; slot++) {
            String item = GameText.item(player.getInventory().getItem(slot));
            String before = slots.put(slot, item);
            if (item.equals(before) || before == null && item.equals("empty")) continue;
            recorder.log(Recorder.now(), "VIEWITEM", "slot=" + slot + " " + item);
        }
        String held = String.valueOf(player.getInventory().getSelectedSlot());
        if (!held.equals(slots.put(-1, held))) recorder.log(Recorder.now(), "VIEWHELD", "slot=" + held);
    }
}
