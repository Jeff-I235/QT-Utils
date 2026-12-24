package com.qtutils.client.features.price;

import com.qtutils.client.chat.QtChat;
import com.qtutils.client.config.DebugMode;
import com.qtutils.client.data.Sidebar;
import com.qtutils.client.featuremanager.core.Category;
import com.qtutils.client.featuremanager.core.Feature;
import com.qtutils.client.featuremanager.settings.BooleanSetting;
import com.qtutils.client.featuremanager.settings.ColorSetting;
import com.qtutils.client.featuremanager.settings.HeadingSetting;
import com.qtutils.client.featuremanager.settings.IntSetting;
import com.qtutils.client.gui.model.GuiTheme;
import com.qtutils.client.mixin.AbstractSignEditScreenAccessor;
import com.qtutils.client.server.QtServer;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.AbstractSignEditScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Adds an item's lowest BIN, usual sale price and bazaar prices to its tooltip, from the QTUtils server.
 */
public final class PriceFeature extends Feature {

    private static final int HOURS_PER_DAY = 24;
    private static final int LIGHT_GRAY = 0xFFD3D3D3;
    private static final int RGB = 0xFFFFFF;

    private final PriceList<Price> auctions = PriceList.auctions();
    private final PriceList<BazaarPrice> bazaar = PriceList.bazaar();
    private final ColorSetting labelColor;
    private final ColorSetting valueColor;
    private final BooleanSetting usualPrice;
    private final BooleanSetting oddPrices;
    private final BooleanSetting copyLowest;
    private final BooleanSetting fillSign;
    private final IntSetting copyOffset;
    private final BooleanSetting bazaarPrices;

    //The item in the auction menu that was just open, or empty
    private ItemStack forSale = ItemStack.EMPTY;

    //The last item a key was worked out for. A tooltip asks again every frame
    private volatile KeyedItem lastItem = new KeyedItem(null, null);

    private record KeyedItem(CustomData data, String key) {}

    public PriceFeature() {
        super("Item Prices", "Show the lowest BIN and bazaar prices of an item in its tooltip.", Category.ITEMS, false);
        this.labelColor = registerSetting(new ColorSetting("Label Color",
                "The color of the labels, such as Lowest BIN.", GuiTheme.current()::accent));
        this.valueColor = registerSetting(new ColorSetting("Value Color",
                "The color of the prices.", () -> LIGHT_GRAY));
        registerSetting(new HeadingSetting("Auction House"));
        this.usualPrice = registerSetting(new BooleanSetting("Usual Price",
                "Show the middle price of recent BIN sales under the lowest BIN.", true));
        this.oddPrices = registerSetting(new BooleanSetting("Odd Price Warning",
                "Say when the lowest BIN is under half or over double the usual price.", true));
        this.copyLowest = registerSetting(new BooleanSetting("Copy Lowest BIN",
                "Copy the item's lowest BIN when you open the price sign of a BIN auction.", false));
        this.fillSign = registerSetting(new BooleanSetting("Auto Paste Price",
                "Type the price on the sign for you. You still confirm the sign and the auction.", false));
        this.copyOffset = registerSetting(new IntSetting("Copy Offset",
                "How many coins below the lowest BIN your price is.", -1, -250_000, -1, 1, " coins"));
        registerSetting(new HeadingSetting("Bazaar"));
        this.bazaarPrices = registerSetting(new BooleanSetting("Bazaar Prices",
                "Show what a bazaar item costs to buy and gives when sold, right away.", true));
        fillSign.markAyor();
        observeSidebar(this::refresh);
        ItemTooltipCallback.EVENT.register((stack, context, flag, lines) -> addPrice(stack, lines));
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (screen instanceof AbstractContainerScreen<?> menu) ScreenEvents.remove(screen).register(closed -> leaveMenu(menu));
            if (screen instanceof AbstractSignEditScreen) openSign((AbstractSignEditScreenAccessor) screen);
        });
    }

    //Remembers the item being sold when its menu makes way for the price sign
    private void leaveMenu(AbstractContainerScreen<?> screen) {
        forSale = ItemStack.EMPTY;
        if (!isEnabled() || !screen.getTitle().getString().equals(AuctionMenu.TITLE)) return;
        List<Slot> slots = screen.getMenu().slots;
        if (slots.size() > AuctionMenu.ITEM_SLOT) forSale = slots.get(AuctionMenu.ITEM_SLOT).getItem().copy();
    }

    private void openSign(AbstractSignEditScreenAccessor sign) {
        ItemStack stack = forSale;
        //Used once, because resizing the window opens the same sign again
        forSale = ItemStack.EMPTY;
        if (stack.isEmpty() || !isEnabled() || !(copyLowest.getValue() || fillSign.getValue())) return;
        if (!AuctionMenu.isPriceSign(sign.qtutils$getMessages())) return;
        PriceTable<Price> table = auctions.table();
        String key = keyOf(stack.get(DataComponents.CUSTOM_DATA));
        Price price = table == null || key == null ? null : table.get(key);
        if (price == null) {
            QtChat.info("No lowest BIN is known for this item.");
            return;
        }
        offerPrice(sign, price, stack.getCount(), table.minutesOld(QtServer.now()));
    }

    //Copies the price and types it on the sign, whichever is on. The player still confirms the sign
    private void offerPrice(AbstractSignEditScreenAccessor sign, Price price, int count, long minutesOld) {
        String lowest = coins(price.low() * count);
        long listing = price.listingPrice(count, copyOffset.getValue());
        if (listing <= 0) {
            QtChat.info("No price set: the lowest BIN is " + lowest + ", not more than your Copy Offset.");
            return;
        }
        //Digits only, which the sign accepts
        String digits = String.valueOf(listing);
        boolean copied = copyLowest.getValue();
        if (copied) Minecraft.getInstance().keyboardHandler.setClipboard(digits);
        boolean low = price.isFarBelowUsual();
        //A price that may be a mistake is left for the player to type
        boolean filled = fillSign.getValue() && !low && sign.qtutils$getMessages()[0].isBlank();
        if (filled) sign.qtutils$getSignField().insertText(digits);

        String done = filled ? "Filled in " : copied ? "Copied " : "Not filled in: ";
        String text = done + coins(listing) + " (lowest BIN " + lowest + ").";
        if (low) text += " Careful: that is far below the usual " + coins(price.median() * count) + ".";
        if (minutesOld > 0) text += " Prices are " + minutesOld + " minutes old.";
        QtChat.info(text);
    }

    private void refresh(Sidebar sidebar) {
        long now = QtServer.now();
        boolean auctionsDue = auctions.isDue(now);
        boolean bazaarDue = bazaarPrices.getValue() && bazaar.isDue(now);
        if (!(auctionsDue || bazaarDue) || !sidebar.isSkyBlock()) return;
        if (auctionsDue) auctions.fetch();
        if (bazaarDue) bazaar.fetch();
    }

    private void addPrice(ItemStack stack, List<Component> lines) {
        if (!isEnabled()) return;
        String key = keyOf(stack.get(DataComponents.CUSTOM_DATA));
        if (key == null) return;
        if (DebugMode.isEnabled()) lines.add(Component.literal("Price key: " + key).withStyle(ChatFormatting.DARK_GRAY));
        long minutesOld = Math.max(addAuction(key, stack.getCount(), lines), addBazaar(key, stack.getCount(), lines));
        if (minutesOld > 0) lines.add(warning("Prices are " + minutesOld + " minutes old"));
    }

    //Adds the auction house lines, if the item is there. Returns how many minutes old they are if that is worth a warning
    private long addAuction(String key, int count, List<Component> lines) {
        PriceTable<Price> table = auctions.table();
        Price price = table == null ? null : table.get(key);
        if (price == null) return 0;
        lines.add(priceLine("Lowest BIN", price.low(), count));
        if (usualPrice.getValue() && price.median() > 0) lines.add(usualLine(price, count));
        if (oddPrices.getValue()) addWarning(price, count, lines);
        return table.minutesOld(QtServer.now());
    }

    //The same for the bazaar
    private long addBazaar(String key, int count, List<Component> lines) {
        PriceTable<BazaarPrice> table = bazaarPrices.getValue() ? bazaar.table() : null;
        BazaarPrice price = table == null ? null : table.get(key);
        if (price == null) return 0;
        if (price.buy() > 0) lines.add(priceLine("Bazaar Buy Price", price.buy(), count));
        if (price.sell() > 0) lines.add(priceLine("Bazaar Sell Price", price.sell(), count));
        return table.minutesOld(QtServer.now());
    }

    //The price of the whole stack, then of one: 505.6 Coins (7.9 each)
    private Component priceLine(String label, double each, int count) {
        return line(label, BazaarPrice.coins(each * count) + " Coins",
                count == 1 ? "" : " (" + BazaarPrice.coins(each) + " each)");
    }

    private static void addWarning(Price price, int count, List<Component> lines) {
        switch (price.verdict()) {
            case ONE_LOW -> lines.add(warning("Far below usual. Next cheapest: " + coins(price.second()) + (count == 1 ? "" : " each")));
            case BELOW -> lines.add(warning("Far below the usual price"));
            case ABOVE -> lines.add(warning("Far above the usual price"));
            case NORMAL -> { }
        }
    }

    //The median and what it is based on, marked ~ when only a few sold
    private Component usualLine(Price price, int count) {
        String period = price.hours() <= HOURS_PER_DAY ? price.hours() + "h" : price.hours() / HOURS_PER_DAY + "d";
        return line("Usual Price", (price.isMedianReliable() ? "" : "~") + coins(price.median() * count) + " Coins",
                " (" + (count == 1 ? "" : coins(price.median()) + " each, ")
                        + price.sales() + (price.sales() == 1 ? " sale, " : " sales, ") + period + ")");
    }

    //The note is in gray behind the value
    private Component line(String label, String value, String note) {
        return Component.empty()
                .append(Component.literal(label + ": ").withColor(labelColor.getValue() & RGB))
                .append(Component.literal(value).withColor(valueColor.getValue() & RGB))
                .append(Component.literal(note).withStyle(ChatFormatting.GRAY));
    }

    private static Component warning(String text) {
        return Component.literal(text).withStyle(ChatFormatting.YELLOW);
    }

    private static String coins(long amount) {
        return String.format(Locale.ROOT, "%,d", amount);
    }

    //Null for an item without SkyBlock data
    private String keyOf(CustomData data) {
        if (data == null) return null;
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
