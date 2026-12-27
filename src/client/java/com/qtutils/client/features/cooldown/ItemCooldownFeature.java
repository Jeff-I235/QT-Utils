package com.qtutils.client.features.cooldown;

import com.qtutils.client.data.SkyBlockPresence;
import com.qtutils.client.featuremanager.core.Category;
import com.qtutils.client.featuremanager.core.Feature;
import com.qtutils.client.featuremanager.settings.BooleanSetting;
import com.qtutils.client.featuremanager.settings.ColorSetting;
import com.qtutils.client.features.util.ItemReader;
import com.qtutils.client.features.util.ItemSnapshot;
import com.qtutils.client.gui.model.GuiTheme;
import com.qtutils.client.hud.HudText;
import com.qtutils.client.hud.HudWidget;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Shows how long item abilities still need: over the item in the hotbar, as a number on it, and as
 * a list on screen. The length comes from the item's lore, so any item with a Cooldown line works.
 */
public final class ItemCooldownFeature extends Feature {

    private static final long NANOS_PER_MILLI = 1_000_000L;
    //SkyHanni can hide this one, so hidden chat is read too
    private static final Pattern ON_COOLDOWN =
            Pattern.compile("(?:This|Your Pickaxe) ability is on cooldown for (\\d{1,5})s\\.");
    private static final String NO_MANA = "NOT ENOUGH MANA";

    private static final int SLOT_SIZE = 16;
    private static final int OVERLAY_ALPHA = 0xA0;
    private static final int WHITE = 0xFFFFFFFF;
    //The countdown's size next to normal text
    private static final float COUNTDOWN_SCALE = 0.65F;

    //What an item's lore says, kept because reading it every frame would be slow
    private record Item(ItemSnapshot snapshot, List<ItemAbility> abilities) {}

    private final BooleanSetting overlay;
    private final ColorSetting overlayColor;
    private final BooleanSetting countdown;
    private final ColorSetting countdownColor;
    private final BooleanSetting list;
    private final SkyBlockPresence presence = new SkyBlockPresence();
    private final CooldownTracker tracker = new CooldownTracker();
    private final Map<ItemStack, Item> items = new WeakHashMap<>();
    private ClientLevel lastLevel;

    /**
     * Creates the feature. It starts off.
     */
    public ItemCooldownFeature() {
        super("Item Cooldowns", "Shows how long until an item's ability is ready.", Category.ITEMS, false);
        this.overlay = registerSetting(new BooleanSetting("Hotbar Overlay", "Fills the item's slot with color, which drains as the cooldown runs out.", false));
        this.overlayColor = registerSetting(new ColorSetting("Overlay Color", "", GuiTheme.current()::accent));
        this.countdown = registerSetting(new BooleanSetting("Hotbar Countdown", "Shows the seconds left on the item.", false));
        this.countdownColor = registerSetting(new ColorSetting("Countdown Color", "", () -> WHITE));
        this.list = registerSetting(new BooleanSetting("Cooldown List", "Shows every active cooldown on screen.", false));
        observeSidebar(sidebar -> presence.update(sidebar.present(), sidebar.isSkyBlock(), now()));
        observeChat((text, now, hidden) -> onChat(text));
        observeHiddenChat((text, now, hidden) -> onChat(text));
        registerHudWidget(new CooldownCard(), list);
        CooldownHooks.bind(this);
    }

    @Override
    protected void onDisable() {
        tracker.reset();
        items.clear();
    }

    //Another lobby is another server, which knows nothing of the cooldowns
    @Override
    public void onClientTick(Minecraft client) {
        if (client.level == lastLevel) return;
        lastLevel = client.level;
        tracker.reset();
    }

    @Override
    public void onActionBarMessage(Component message) {
        if (message.getString().contains(NO_MANA)) tracker.notEnoughMana(now());
    }

    private void onChat(String text) {
        Matcher matcher = ON_COOLDOWN.matcher(text.trim());
        if (matcher.matches()) tracker.stillCooling(Integer.parseInt(matcher.group(1)), now());
    }

    //Starts the held item's cooldown
    void onClick(ItemAbility.Button button) {
        Minecraft client = Minecraft.getInstance();
        if (!isEnabled() || !presence.isOnSkyBlock() || client.player == null) return;
        ItemStack stack = client.player.getMainHandItem();
        if (stack.isEmpty()) return;
        Item item = read(stack);
        tracker.click(item.snapshot().id(), item.snapshot().name(), item.abilities(), button,
                client.player.isShiftKeyDown(), now());
    }

    void drawSlot(GuiGraphicsExtractor graphics, int x, int y, ItemStack stack) {
        if (!isEnabled() || tracker.isIdle() || stack.isEmpty()) return;
        if (!overlay.getValue() && !countdown.getValue()) return;
        Item item = read(stack);
        long now = now();
        CooldownTracker.Running running = tracker.longest(item.snapshot().id(), item.abilities(), now);
        if (running == null) return;
        if (overlay.getValue()) {
            int height = (int) Math.ceil(SLOT_SIZE * running.share(now));
            graphics.fill(x, y + SLOT_SIZE - height, x + SLOT_SIZE, y + SLOT_SIZE,
                    GuiTheme.withAlpha(overlayColor.getValue(), OVERLAY_ALPHA));
        }
        if (countdown.getValue()) drawCountdown(graphics, x, y, CooldownTracker.shortText(running.left(now)));
    }

    //Small text in the item's top left corner
    private void drawCountdown(GuiGraphicsExtractor graphics, int x, int y, String text) {
        Minecraft client = Minecraft.getInstance();
        //Whole screen pixels per font pixel, or the letters come out uneven
        int guiScale = Math.max(1, client.getWindow().getGuiScale());
        float scale = Math.max(1, Math.round(guiScale * COUNTDOWN_SCALE)) / (float) guiScale;
        graphics.pose().pushMatrix();
        graphics.pose().translate(x, y);
        graphics.pose().scale(scale, scale);
        graphics.text(client.font, text, 0, 0, countdownColor.getValue(), true);
        graphics.pose().popMatrix();
    }

    private Item read(ItemStack stack) {
        return items.computeIfAbsent(stack, key -> {
            ItemSnapshot raw = ItemReader.snapshot(key);
            List<String> lore = raw.lore().stream().map(ItemCooldownFeature::plain).toList();
            ItemSnapshot clean = new ItemSnapshot(plain(raw.name()), lore, raw.id(), raw.petInfo(), raw.bank());
            return new Item(clean, ItemAbility.read(lore));
        });
    }

    private static String plain(String text) {
        String stripped = ChatFormatting.stripFormatting(text);
        return stripped == null ? "" : stripped;
    }

    private static long now() {
        return System.nanoTime() / NANOS_PER_MILLI;
    }

    //The list of running cooldowns; it is gone while there are none
    private final class CooldownCard extends HudWidget {

        private static final List<CooldownTracker.Running> SAMPLE = List.of(
                new CooldownTracker.Running("Ragnarock", 0, 12_000));

        private List<Component> lines = List.of();
        private Size size = new Size(0, 0);

        CooldownCard() {
            super("item_cooldowns", "Item Cooldowns", 0.02, 0.5);
        }

        @Override
        public boolean isShown() {
            return isSwitchedOn() && !tracker.all(now()).isEmpty();
        }

        @Override
        public boolean isSwitchedOn() {
            return isEnabled() && list.getValue();
        }

        @Override
        public Size measure(Font font) {
            long now = now();
            List<CooldownTracker.Running> running = tracker.all(now);
            if (running.isEmpty()) {
                running = SAMPLE;
                now = 0;
            }
            lines = new ArrayList<>();
            for (CooldownTracker.Running one : running) {
                Component left = Component.literal(CooldownTracker.text(one.left(now)));
                lines.add(HudText.keyValue(id(), one.label(), left));
            }
            size = measureCard(font, lines);
            return size;
        }

        @Override
        public void draw(GuiGraphicsExtractor graphics, Font font) {
            drawCard(graphics, font, lines, size);
        }
    }
}
