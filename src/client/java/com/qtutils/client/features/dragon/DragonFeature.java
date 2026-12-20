package com.qtutils.client.features.dragon;

import com.qtutils.client.chat.QtChat;
import com.qtutils.client.featuremanager.core.Category;
import com.qtutils.client.featuremanager.core.Feature;
import com.qtutils.client.featuremanager.settings.BooleanSetting;
import com.qtutils.client.featuremanager.settings.Setting;
import com.qtutils.client.features.golem.FightClock;
import com.qtutils.client.features.golem.LootLabels;
import com.qtutils.client.features.golem.ProtectorDeathReader;
import com.qtutils.client.features.highlight.HighlightMode;
import com.qtutils.client.features.highlight.HighlightSettings;
import com.qtutils.client.features.highlight.HighlightStyle;
import com.qtutils.client.features.highlight.Highlights;
import com.qtutils.client.features.util.ServerClock;
import com.qtutils.client.features.util.TickCountdown;
import com.qtutils.client.gui.model.GuiTheme;
import com.qtutils.client.hud.HudText;
import com.qtutils.client.hud.HudWidget;
import com.qtutils.client.hud.RareDropAlert;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * Follows the Ender Dragon fights in The End. Helper GUIs shows a countdown from the eighth
 * Summoning Eye to the spawn. Utilities prints your loot quality, with the drops it reaches for
 * that dragon, and the fight time with your damage per second after the dragon dies, highlights
 * the dragon, and shows a rare drop notice when an Ender Dragon pet drops for you. Everything is
 * read from chat, the world and the server's ticks; nothing is sent.
 */
public final class DragonFeature extends Feature {

    private static final String SPAWN_ID = "dragon_spawn";
    private static final long NANOS_PER_MILLI = 1_000_000L;
    //How long after a kill the loot labels are read, and how far from the player
    private static final int LOOT_WINDOW_TICKS = 300;
    private static final double LOOT_RADIUS = 30.0;

    private final Part helperGuis;
    private final Part utilities;
    private final BooleanSetting showSpawn;
    private final BooleanSetting lootQuality;
    private final BooleanSetting fightStats;
    private final HighlightSettings highlight;
    private final BooleanSetting rareDropAlert;

    private final DragonTracker tracker = new DragonTracker();
    private final ProtectorDeathReader deathReader = ProtectorDeathReader.forDragons();
    private final TickCountdown countdown = new TickCountdown(ServerClock.shared());
    private final FightClock fightClock = new FightClock();
    //Pets already shown for this kill
    private final Set<DragonLoot.Pet> petsShown = EnumSet.noneOf(DragonLoot.Pet.class);

    private ClientLevel lastLevel;
    private Report pendingReport;
    private int lootTicks;

    /**
     * A finished fight, printed on the next tick so it comes after the leaderboard.
     *
     * @param result  what the leaderboard said
     * @param type    the dragon, or {@code null} if its spawn was not seen
     * @param eyes    the eyes you placed
     * @param elapsed how long the fight took in milliseconds, counted in server ticks
     * @param timed   whether the spawn was seen, so the fight was timed
     */
    private record Report(ProtectorDeathReader.Result result, DragonType type, int eyes, long elapsed, boolean timed) {}

    /**
     * Creates the feature, its two pages and its countdown element.
     */
    public DragonFeature() {
        super("Dragon Tools",
                "Shows the dragon spawn countdown, highlights the dragon, and prints its loot quality and your DPS.",
                Category.END, true);
        this.helperGuis = startPart("Helper GUIs", "The on-screen elements: the countdown from the eighth eye to the spawn.");
        this.showSpawn = registerSetting(new BooleanSetting("Show Spawn Timer",
                "Show the Dragon Spawn element.", true));

        this.utilities = startPart("Utilities",
                "Loot quality and fight results in chat, a highlight on the dragon, and rare drop notices.");
        this.lootQuality = registerSetting(new BooleanSetting("Loot Quality",
                "Print your loot quality when the dragon dies, with the drops it reaches.", true));
        this.fightStats = registerSetting(new BooleanSetting("Fight Time & DPS",
                "Print the fight time and your DPS when the dragon dies.", true));
        this.highlight = new HighlightSettings("the dragon", GuiTheme.current()::accent, HighlightMode.OFF);
        for (Setting<?> setting : highlight.all()) registerSetting(setting);
        Highlights.entities().register(this::highlightFor);
        this.rareDropAlert = registerSetting(new BooleanSetting("Rare Drop Alert",
                "Show a notice and play a sound when an Epic or Legendary Ender Dragon pet drops for you.", true));
        registerHudWidget(new SpawnCard());
    }

    /**
     * Lists the dragon's pages under Dragon, in End.
     *
     * @return the subgroup
     */
    @Override
    public String getSubgroup() {
        return "Dragon";
    }

    /**
     * Forgets the lobby when the feature is turned off.
     */
    @Override
    protected void onDisable() {
        resetLobby();
        lastLevel = null;
    }

    private void resetLobby() {
        tracker.reset();
        deathReader.reset();
        countdown.cancel();
        fightClock.reset();
        pendingReport = null;
        lootTicks = 0;
    }

    /**
     * Reads the eye, spawn and leaderboard messages; the messages are left as they are.
     *
     * @param message the incoming message
     * @return the same message
     */
    @Override
    public Component onModifyGameMessage(Component message) {
        for (String line : message.getString().split("\n")) {
            DragonTracker.Event event = tracker.onChat(line);
            if (event == DragonTracker.Event.ALL_EYES) {
                countdown.start(DragonTracker.SPAWN_TICKS);
            } else if (event == DragonTracker.Event.SPAWNED) {
                countdown.cancel();
                fightClock.start(nowMillis(), ServerClock.shared().ticks(), true);
            }
            ProtectorDeathReader.Result result = deathReader.accept(line);
            if (result != null) onDragonDied(result);
        }
        return message;
    }

    //Keeps the result for the next tick and starts looking for a pet
    private void onDragonDied(ProtectorDeathReader.Result result) {
        DragonType type = tracker.type() != null ? tracker.type() : DragonType.fromName(result.boss());
        boolean timed = fightClock.isRunning();
        //Server ticks, so a lagging server does not lower the DPS
        long elapsed = fightClock.elapsed(nowMillis(), ServerClock.shared().ticks(), true);
        pendingReport = new Report(result, type, tracker.yours(), elapsed, timed);
        fightClock.reset();
        countdown.cancel();
        tracker.onDeath();
        if (result.damaged()) {
            lootTicks = LOOT_WINDOW_TICKS;
            petsShown.clear();
        }
    }

    /**
     * Prints the report after a kill, reads pet labels for a while after it, and forgets the
     * lobby when the world changes.
     *
     * @param client the client
     */
    @Override
    public void onClientTick(Minecraft client) {
        printReport();
        if (client.level != lastLevel) {
            lastLevel = client.level;
            resetLobby();
        }
        if (lootTicks <= 0 || client.level == null || client.player == null) return;
        lootTicks--;
        if (!isPartOn(utilities) || !rareDropAlert.getValue()) return;
        LootLabels.forEachNew(client.level, client.player.getX(), client.player.getY(), client.player.getZ(),
                LOOT_RADIUS, LOOT_WINDOW_TICKS - lootTicks, (entity, label) -> {
                    DragonLoot.Pet pet = DragonLoot.petIn(label);
                    if (pet != null && petsShown.add(pet)) RareDropAlert.show(pet.display(), pet.rgb(), false);
                });
    }

    private void printReport() {
        Report report = pendingReport;
        if (report == null) return;
        pendingReport = null;
        if (!report.result().damaged() || !isPartOn(utilities)) return;
        if (lootQuality.getValue()) QtChat.send(DragonReport.qualityLine(report.result(), report.type(), report.eyes()));
        if (fightStats.getValue() && report.timed()) {
            QtChat.send(DragonReport.fightLine(report.result(), report.type(), report.elapsed()));
        }
    }

    //Any Ender Dragon: on Hypixel they only fly in the Dragon's Nest
    private HighlightStyle highlightFor(Entity entity) {
        if (!isPartOn(utilities) || !(entity instanceof EnderDragon)) return null;
        return highlight.style();
    }

    private static long nowMillis() {
        return System.nanoTime() / NANOS_PER_MILLI;
    }

    //The countdown from the eighth eye to the spawn
    private final class SpawnCard extends HudWidget {

        private List<Component> lines = List.of();
        private Size size = new Size(0, 0);

        SpawnCard() {
            super(SPAWN_ID, "Dragon Spawn", 0.02, 0.54);
        }

        @Override
        public boolean isShown() {
            return isSwitchedOn() && countdown.isRunning();
        }

        @Override
        public boolean isSwitchedOn() {
            return isPartOn(helperGuis) && showSpawn.getValue();
        }

        @Override
        public Size measure(Font font) {
            String value = countdown.isRunning() ? countdown.format() : TickCountdown.format(DragonTracker.SPAWN_TICKS);
            lines = List.of(HudText.keyValue(id(), "Dragon Spawn", Component.literal(value)));
            size = measureCard(font, lines);
            return size;
        }

        @Override
        public void draw(GuiGraphicsExtractor graphics, Font font) {
            drawCard(graphics, font, lines, size);
        }
    }
}
