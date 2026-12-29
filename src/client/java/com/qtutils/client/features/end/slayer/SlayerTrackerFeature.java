package com.qtutils.client.features.end.slayer;

import com.mojang.brigadier.CommandDispatcher;
import com.qtutils.client.chat.QtChat;
import com.qtutils.client.config.ConfigFolder;
import com.qtutils.client.config.PropertiesFile;
import com.qtutils.client.config.DebugMode;
import com.qtutils.client.featuremanager.core.Category;
import com.qtutils.client.featuremanager.core.Feature;
import com.qtutils.client.featuremanager.settings.BooleanSetting;
import com.qtutils.client.featuremanager.settings.HeadingSetting;
import com.qtutils.client.features.util.MenuWatcher;
import com.qtutils.client.gui.model.GuiTheme;
import com.qtutils.client.hud.HudText;
import com.qtutils.client.hud.HudWidget;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.Set;

/**
 * Keeps the Voidgloom Seraph totals over every session: kills, average kill time and drops, for each tier apart. The element
 * shows the tier killed last; /qt slayerstats lists them all. A kill counts when the player's own boss dies in sight, and its
 * drops are the items that appear where it died. It also shows the level and XP of the slayer the player does.
 */
public final class SlayerTrackerFeature extends Feature {

    private static final String WIDGET_ID = "slayer_tracker";
    private static final String LEVEL_ID = "slayer_level";
    //The titles of Maddox's menus that show the levels
    private static final Set<String> LEVEL_MENUS = levelMenus();
    private static final String[] ROMAN = {"", "I", "II", "III", "IV"};
    private static final int SAVE_DELAY_TICKS = 100;
    private static final int DROP_RATE_COLOR = 0x555555;
    private static final String AREA_THE_END = "The End";

    private final PropertiesFile file = new PropertiesFile(ConfigFolder.file("qtutils-slayer-tracker.properties"), "QTUtils Slayer Tracker");
    private final SeraphTally tally = new SeraphTally();
    private final SeraphLootWindow window = new SeraphLootWindow();
    private final SlayerLevels levels = new SlayerLevels();
    private final MenuWatcher menus = new MenuWatcher();
    private final BooleanSetting endOnly;
    private final BooleanSetting questOnly;
    private final BooleanSetting showKills;
    private final BooleanSetting showTime;
    private final BooleanSetting showDropRate;
    private final Map<SeraphDrop, BooleanSetting> dropShown = new EnumMap<>(SeraphDrop.class);

    private Iterable<Entity> nearby = List.of();
    private boolean inTheEnd;
    private ClientLevel lastLevel;
    private Vec3 diedAt = Vec3.ZERO;
    private boolean dirty;
    private int dirtyTicks;

    /**
     * Creates the feature and its element, and loads the saved totals.
     *
     * @param watch tells it when the player's boss dies
     */
    public SlayerTrackerFeature(SeraphWatch watch) {
        super("Slayer Tracker",
                "Shows your Voidgloom Seraph kills, average time and drops, for the tier you killed last. See every tier with /qt slayerstats.",
                Category.SLAYER, false);
        watch.onKill(guard().consumer(this::onKill));
        observeTabList(tab -> inTheEnd = AREA_THE_END.equals(tab.area()));
        observeSidebar(sidebar -> {
            if (levels.onSidebar(sidebar.lines())) markDirty();
        });
        observeEntities(entities -> nearby = entities);
        //Also while the line is hidden by Hide Messages
        observeChat((text, now, hidden) -> onChat(text));
        observeHiddenChat((text, now, hidden) -> onChat(text));
        menus.add((title, items, now) -> {
            if (levels.onMenu(items)) markDirty();
        });
        this.endOnly = registerSetting(new BooleanSetting("Only in The End", "", false));
        this.questOnly = registerSetting(new BooleanSetting("Only During a Slayer Quest",
                "The stats and loot need a Voidgloom Seraph quest, the level any quest.", false));
        registerSetting(new HeadingSetting("Stats"));
        this.showKills = registerSetting(new BooleanSetting("Bosses Killed", "", false));
        this.showTime = registerSetting(new BooleanSetting("Average Kill Time", "", false));
        registerSetting(new HeadingSetting("Loot"));
        this.showDropRate = registerSetting(new BooleanSetting("Show Droprate", "", false));
        for (SeraphDrop drop : SeraphDrop.values()) {
            dropShown.put(drop, registerSetting(new BooleanSetting(drop.display(), "", false)));
        }
        registerSetting(new HeadingSetting("Slayer Level"));
        BooleanSetting showLevel = registerSetting(new BooleanSetting("Show Slayer Level",
                "For the slayer you did last. Open Maddox's Slayer menu once to load your XP.", false));
        registerHudWidget(new TrackerCard());
        registerHudWidget(new LevelCard(showLevel), showLevel);
        load();
    }

    /**
     * Returns the name the settings window lists the tracker under.
     *
     * @return the page title
     */
    @Override
    public String getPageTitle() {
        return "Stats Tracker";
    }

    /**
     * Keeps counting while the tracker is switched off, so the totals are complete when it is turned on.
     *
     * @return {@code true}
     */
    @Override
    public boolean tracksWhileDisabled() {
        return true;
    }

    /**
     * Reads the boss's drops and writes the totals a little after they change.
     *
     * @param client the client
     */
    @Override
    public void onClientTick(Minecraft client) {
        levels.tick();
        if (dirty && ++dirtyTicks >= SAVE_DELAY_TICKS) save();
        Screen open = client.gui.screen();
        if (open != null && LEVEL_MENUS.contains(open.getTitle().getString())) menus.poll(client, System.currentTimeMillis());
        if (client.level != lastLevel) {
            lastLevel = client.level;
            window.close();
        }
        if (client.level == null || client.player == null) return;
        if (window.isOpen()) readDrops();
        window.tick();
    }

    private static Set<String> levelMenus() {
        Set<String> titles = new HashSet<>(Set.of("Slayer"));
        for (Slayer slayer : Slayer.values()) titles.add(slayer.boss());
        return titles;
    }

    private void onChat(String text) {
        if (levels.onChat(text)) markDirty();
    }

    private void onKill(SeraphWatch.Kill kill) {
        tally.recordKill(kill.tier(), kill.seconds());
        markDirty();
        diedAt = kill.place();
        window.open();
    }

    private void readDrops() {
        for (Entity entity : nearby) {
            //What an item is can come a moment after the item
            if (!(entity instanceof ItemEntity item) || item.getItem().isEmpty()) continue;
            if (!window.take(item.getId(), item.tickCount, item.position().distanceTo(diedAt))) continue;
            SeraphDrop drop = dropOf(item.getItem());
            if (DebugMode.isEnabled()) {
                QtChat.detail("Slayer drop: " + item.getItem().getHoverName().getString() + " x" + item.getItem().getCount()
                        + (drop == null ? " (not a known drop)" : ""));
            }
            if (drop == null) continue;
            tally.add(drop, item.getItem().getCount());
            markDirty();
        }
    }

    private static SeraphDrop dropOf(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null) return null;
        CompoundTag tag = data.copyTag();
        String id = tag.getStringOr("id", "");
        String kind = switch (id) {
            case "ENCHANTED_BOOK" -> firstKey(tag.getCompoundOrEmpty("enchantments"));
            case "RUNE" -> firstKey(tag.getCompoundOrEmpty("runes"));
            default -> "";
        };
        return SeraphDrop.of(id, kind);
    }

    private static String firstKey(CompoundTag tag) {
        return tag.keySet().stream().findFirst().orElse("");
    }

    private void markDirty() {
        dirty = true;
        dirtyTicks = 0;
    }

    /**
     * Writes the totals when the game closes.
     */
    @Override
    public void onShutdown() {
        if (dirty) save();
    }

    /**
     * Gives the page its reset button.
     *
     * @return the button
     */
    @Override
    public Map<String, Runnable> getPageActions() {
        return Map.of("Reset Slayer Stats", () -> {
            tally.reset();
            save();
        });
    }

    /**
     * Adds {@code /qt slayerstats} to the main command.
     *
     * @param dispatcher the client command dispatcher
     */
    @Override
    public void registerCommands(CommandDispatcher<FabricClientCommandSource> dispatcher) {
        for (String root : new String[]{"qt", "qtutils"}) {
            dispatcher.register(ClientCommands.literal(root).then(ClientCommands.literal("slayerstats").executes(context -> {
                printStats();
                return 1;
            })));
        }
    }

    /**
     * Lists the command for {@code /qt help}.
     *
     * @return the command and what it does
     */
    @Override
    public Map<String, String> getCommandHelp() {
        return Map.of("/qt slayerstats", "List your Voidgloom Seraph kills and drops of every tier");
    }

    //Every tier that was killed: its kills, average time and what it dropped
    private void printStats() {
        boolean any = false;
        for (int at = SeraphTally.TIERS; at >= 1; at--) {
            if (tally.kills(at) == 0) continue;
            any = true;
            QtChat.send(QtChat.line(SeraphFinder.BOSS_NAME + " " + ROMAN[at] + ": ").append(count(tally.kills(at)))
                    .append(Component.literal(" kills, average ")).append(Component.literal(averageTime(at))));
            MutableComponent line = Component.literal("  ");
            boolean first = true;
            for (SeraphDrop drop : SeraphDrop.values()) {
                if (tally.count(at, drop) == 0) continue;
                if (!first) line.append(Component.literal(", ").withStyle(ChatFormatting.DARK_GRAY));
                first = false;
                line.append(Component.literal(drop.display() + " ").withColor(drop.rgb())).append(count(tally.count(at, drop)))
                        .append(Component.literal(rate(at, drop)).withColor(DROP_RATE_COLOR));
            }
            if (!first) QtChat.send(line);
        }
        if (!any) QtChat.send(QtChat.line("No Voidgloom Seraph kills tracked yet."));
    }

    private static MutableComponent count(long value) {
        return Component.literal(number(value)).withColor(GuiTheme.current().accent() & 0xFFFFFF);
    }

    private static String number(long value) {
        return String.format(Locale.ROOT, "%,d", value);
    }

    private String averageTime(int at) {
        double seconds = tally.averageSeconds(at);
        return seconds < 0 ? "-" : KillBests.text(seconds);
    }

    private String rate(int at, SeraphDrop drop) {
        return String.format(Locale.ROOT, " (%.2f%%)", tally.dropRate(at, drop));
    }

    //The element: a title with the tier, the stats, a gap, then the drops that tier can give
    private final class TrackerCard extends HudWidget {

        private List<Component> lines = List.of();
        private Size size = new Size(0, 0);

        TrackerCard() {
            super(WIDGET_ID, "Slayer Tracker", 0.65, 0.25);
        }

        @Override
        public boolean isShown() {
            if (endOnly.getValue() && !inTheEnd) return false;
            if (questOnly.getValue() && !levels.hasQuest(Slayer.ENDERMAN)) return false;
            return isSwitchedOn();
        }

        @Override
        public boolean isSwitchedOn() {
            if (showKills.getValue() || showTime.getValue()) return true;
            for (BooleanSetting shown : dropShown.values()) {
                if (shown.getValue()) return true;
            }
            return false;
        }

        @Override
        public Size measure(Font font) {
            //Before the first kill it looks as it will for tier 4
            int at = tally.lastTier() == 0 ? SeraphTally.TIERS : tally.lastTier();
            List<Component> built = new ArrayList<>();
            built.add(primaryText("Voidgloom " + ROMAN[at] + " Tracker", true));
            if (showKills.getValue()) {
                built.add(HudText.keyValue(id(), "Bosses Killed", Component.literal(number(tally.kills(at)))));
            }
            if (showTime.getValue()) {
                built.add(HudText.keyValue(id(), "Average Kill Time", Component.literal(averageTime(at))));
            }
            boolean gap = built.size() > 1;
            for (Map.Entry<SeraphDrop, BooleanSetting> entry : dropShown.entrySet()) {
                SeraphDrop drop = entry.getKey();
                if (!entry.getValue().getValue() || !drop.dropsIn(at)) continue;
                if (gap) built.add(Component.empty());
                gap = false;
                MutableComponent line = Component.empty().append(Component.literal(drop.display()).withColor(drop.rgb()))
                        .append(Component.literal(": " + number(tally.count(at, drop))));
                if (showDropRate.getValue()) line.append(Component.literal(rate(at, drop)).withColor(DROP_RATE_COLOR));
                built.add(line);
            }
            lines = built;
            size = measureCard(font, lines);
            return size;
        }

        @Override
        public void draw(GuiGraphicsExtractor graphics, Font font) {
            drawCard(graphics, font, lines, size);
        }
    }

    //The level and XP on one line
    private final class LevelCard extends HudWidget {

        private final BooleanSetting shown;
        private List<Component> lines = List.of();
        private Size size = new Size(0, 0);

        LevelCard(BooleanSetting shown) {
            super(LEVEL_ID, "Slayer Level", 0.65, 0.2);
            this.shown = shown;
        }

        @Override
        public boolean isShown() {
            if (endOnly.getValue() && !inTheEnd) return false;
            if (questOnly.getValue() && !levels.hasQuest()) return false;
            return levels.current().isKnown() && isSwitchedOn();
        }

        @Override
        public boolean isSwitchedOn() {
            return shown.getValue();
        }

        @Override
        public Size measure(Font font) {
            //The GUI editor shows it before the level is known
            SlayerLevel level = levels.current();
            String words = level.isKnown() ? level.levelText() : "Lvl 8";
            String amount = level.isKnown() ? level.xpText() : "562k / 1m";
            MutableComponent line = Component.empty().append(primaryText(words, true));
            if (!amount.isEmpty()) line.append(Component.literal(" " + amount));
            lines = List.of(line);
            size = measureCard(font, lines);
            return size;
        }

        @Override
        public void draw(GuiGraphicsExtractor graphics, Font font) {
            drawCard(graphics, font, lines, size);
        }
    }

    private void load() {
        file.load(properties -> {
            tally.load(properties);
            levels.load(properties);
        });
    }

    private void save() {
        Properties properties = new Properties();
        tally.save(properties);
        levels.save(properties);
        //Totals that could not be written are tried again
        dirty = !file.save(properties);
        dirtyTicks = 0;
    }
}
