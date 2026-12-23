package com.qtutils.client.features.price;

import com.qtutils.client.config.DebugMode;
import com.qtutils.client.data.Sidebar;
import com.qtutils.client.featuremanager.core.Category;
import com.qtutils.client.featuremanager.core.Feature;
import com.qtutils.client.featuremanager.settings.BooleanSetting;
import com.qtutils.client.gui.model.GuiTheme;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Adds an item's lowest BIN and usual sale price to its tooltip, from the QTUtils price server.
 */
public final class PriceFeature extends Feature {

    private static final int HOURS_PER_DAY = 24;

    private final PriceService service = new PriceService();
    private final BooleanSetting usualPrice = registerSetting(new BooleanSetting("Usual Price",
            "Show the middle price of recent BIN sales under the lowest BIN.", true));
    private final BooleanSetting oddPrices = registerSetting(new BooleanSetting("Odd Price Warning",
            "Say when the lowest BIN is under half or over double the usual price.", true));

    //The last item a key was worked out for. A tooltip asks again every frame
    private volatile KeyedItem lastItem = new KeyedItem(null, null);

    private record KeyedItem(CustomData data, String key) {}

    public PriceFeature() {
        super("Item Prices", "Show the lowest BIN of an item in its tooltip.", Category.ITEMS, false);
        observeSidebar(this::refresh);
        ItemTooltipCallback.EVENT.register((stack, context, flag, lines) -> addPrice(stack, lines));
    }

    private void refresh(Sidebar sidebar) {
        if (service.isDue(PriceService.now()) && sidebar.isSkyBlock()) service.fetch();
    }

    private void addPrice(ItemStack stack, List<Component> lines) {
        if (!isEnabled()) return;
        PriceTable table = service.table();
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (table == null || data == null) return;
        String key = keyOf(data);
        if (key == null) return;
        if (DebugMode.isEnabled()) lines.add(Component.literal("Price key: " + key).withStyle(ChatFormatting.DARK_GRAY));
        Price price = table.get(key);
        if (price == null) return;

        String lowest = coins(price.low());
        if (stack.getCount() > 1) lowest += " each, " + coins(price.low() * stack.getCount()) + " for " + stack.getCount();
        lines.add(line("Lowest BIN", lowest));
        if (usualPrice.getValue() && price.median() > 0) lines.add(line("Usual price", usual(price)));
        if (oddPrices.getValue()) addWarning(price, lines);
        long minutes = table.minutesOld(PriceService.now());
        if (minutes > 0) lines.add(warning("Prices are " + minutes + " minutes old"));
    }

    private static void addWarning(Price price, List<Component> lines) {
        switch (price.verdict()) {
            case ONE_LOW -> lines.add(warning("Far below usual. Next cheapest: " + coins(price.second())));
            case BELOW -> lines.add(warning("Far below the usual price"));
            case ABOVE -> lines.add(warning("Far above the usual price"));
            case NORMAL -> { }
        }
    }

    //The median and what it is based on, marked ~ when only a few sold
    private static String usual(Price price) {
        String period = price.hours() <= HOURS_PER_DAY ? price.hours() + "h" : price.hours() / HOURS_PER_DAY + "d";
        return (price.isMedianReliable() ? "" : "~") + coins(price.median())
                + " (" + price.sales() + (price.sales() == 1 ? " sale, " : " sales, ") + period + ")";
    }

    private static Component line(String key, String value) {
        GuiTheme theme = GuiTheme.current();
        return Component.empty()
                .append(Component.literal(key + ": ").withColor(theme.accent() & 0xFFFFFF))
                .append(Component.literal(value).withColor(theme.secondary() & 0xFFFFFF));
    }

    private static Component warning(String text) {
        return Component.literal(text).withStyle(ChatFormatting.YELLOW);
    }

    private static String coins(long amount) {
        return String.format(Locale.ROOT, "%,d", amount);
    }

    private String keyOf(CustomData data) {
        KeyedItem last = lastItem;
        if (last.data() == data) return last.key();
        String key = readKey(data.copyTag());
        lastItem = new KeyedItem(data, key);
        return key;
    }

    //Null for an item without a SkyBlock id, such as a menu button
    private static String readKey(CompoundTag tag) {
        String id = tag.getStringOr("id", "");
        return switch (id) {
            case "" -> null;
            case "PET" -> PriceKey.pet(tag.getStringOr("petInfo", ""));
            case "ENCHANTED_BOOK" -> withLevels(id, tag, "enchantments");
            case "RUNE", "UNIQUE_RUNE" -> withLevels(id, tag, "runes");
            case "POTION" -> tag.contains("potion")
                    ? PriceKey.potion(tag.getStringOr("potion", ""), tag.getIntOr("potion_level", 0)) : id;
            default -> id;
        };
    }

    private static String withLevels(String id, CompoundTag tag, String name) {
        if (!tag.contains(name)) return id;
        CompoundTag levels = tag.getCompoundOrEmpty(name);
        Map<String, Integer> found = new HashMap<>();
        for (String key : levels.keySet()) found.put(key, levels.getIntOr(key, 0));
        return PriceKey.withLevels(id, found);
    }
}
