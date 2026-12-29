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
import com.qtutils.client.features.players.OnlineFeature;
import com.qtutils.client.gui.model.GuiTheme;
import com.qtutils.client.mixin.AbstractSignEditScreenAccessor;
import com.qtutils.client.server.PriceNews;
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
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;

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
    private final Part auctionHouse;
    private final Part bazaarPage;
    private final PriceNews news;

    //The item in the auction menu that was just open, or empty
    private ItemStack forSale = ItemStack.EMPTY;

    //The last item a key was worked out for. A tooltip asks again every frame
    private volatile KeyedItem lastItem = new KeyedItem(null, null);

    private record KeyedItem(CustomData data, String key) {}

    //The same for how many are in the sack
    private volatile SackItem lastSack = new SackItem(null, null);

    private record SackItem(ItemLore description, SackAmount amount) {}

    /**
     * Creates the feature.
     *
     * @param online hears of new prices while it is on; without it they are asked for every minute
     */
    public PriceFeature(OnlineFeature online) {
        super("Item Prices", "", Category.ITEMS, false);
        //Shared by both pages
        registerSetting(new HeadingSetting("Colors"));
        this.labelColor = registerSetting(new ColorSetting("Label Color", "", GuiTheme.current()::accent));
        this.valueColor = registerSetting(new ColorSetting("Value Color", "", () -> LIGHT_GRAY));

        this.auctionHouse = startPart("Auction House", "Shows the lowest BIN in item tooltips.");
        this.usualPrice = registerSetting(new BooleanSetting("Usual Price",
                "Shows the middle price of recent sales.", true));
        this.oddPrices = registerSetting(new BooleanSetting("Odd Price Warning",
                "Warns you when the lowest BIN is far from the usual price.", true));
        registerSetting(new HeadingSetting("Creating a BIN"));
        this.copyLowest = registerSetting(new BooleanSetting("Copy Lowest BIN",
                "Copies the item's lowest BIN when you open the price sign.", false));
        this.fillSign = registerSetting(new BooleanSetting("Auto Paste Price",
                "Types the price on the sign for you. You still confirm it.", false));
        this.copyOffset = registerSetting(new IntSetting("Copy Offset",
                "How far to undercut the lowest BIN, up to 10% of the price.", -1, -250_000, -1, 1, " coins"));

        this.bazaarPage = startPart("Bazaar", "Show buy and sell prices on bazaar sellable items.");
        bazaarPage.on().key("bazaar_prices");
        fillSign.markAyor();
        this.news = online.priceNews(() -> isPartOn(auctionHouse) || isPartOn(bazaarPage));
        observeSidebar(this::refresh);
        ItemTooltipCallback.EVENT.register((stack, context, flag, lines) -> guard().run(() -> addPrice(stack, lines)));
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (screen instanceof AbstractContainerScreen<?> menu) ScreenEvents.remove(screen).register(closed -> guard().run(() -> leaveMenu(menu)));
            if (screen instanceof AbstractSignEditScreen) guard().run(() -> openSign((AbstractSignEditScreenAccessor) screen));
        });
    }

    @Override
    public String getSubgroup() {
        return "Prices";
    }

    //Remembers the item being sold when its menu makes way for the price sign
    private void leaveMenu(AbstractContainerScreen<?> screen) {
        forSale = ItemStack.EMPTY;
        if (!isPartOn(auctionHouse) || !screen.getTitle().getString().equals(AuctionMenu.TITLE)) return;
        List<Slot> slots = screen.getMenu().slots;
        if (slots.size() > AuctionMenu.ITEM_SLOT) forSale = slots.get(AuctionMenu.ITEM_SLOT).getItem().copy();
    }

    private void openSign(AbstractSignEditScreenAccessor sign) {
        ItemStack stack = forSale;
        //Used once, because resizing the window opens the same sign again
        forSale = ItemStack.EMPTY;
        if (stack.isEmpty() || !isPartOn(auctionHouse) || !(copyLowest.getValue() || fillSign.getValue())) return;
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
        MutableComponent line = QtChat.line(text);
        if (!price.offsetFits(count, copyOffset.getValue())) {
            line.append(warning(" Copy Offset not used: it is more than 10% of the price."));
        }
        QtChat.send(line);
    }

    private void refresh(Sidebar sidebar) {
        //In a menu the mouse can be on an item any moment
        boolean inMenu = Minecraft.getInstance().gui.screen() instanceof AbstractContainerScreen<?>;
        boolean auctionsDue = isPartOn(auctionHouse) && auctions.isDue(news, inMenu);
        boolean bazaarDue = isPartOn(bazaarPage) && bazaar.isDue(news, inMenu);
        if (!(auctionsDue || bazaarDue) || !sidebar.isSkyBlock()) return;
        if (auctionsDue) auctions.fetch(news);
        if (bazaarDue) bazaar.fetch(news);
    }

    private void addPrice(ItemStack stack, List<Component> lines) {
        if (!isEnabled()) return;
        String key = keyOf(stack.get(DataComponents.CUSTOM_DATA));
        if (key == null) return;
        if (DebugMode.isEnabled()) lines.add(Component.literal("Price key: " + key).withStyle(ChatFormatting.DARK_GRAY));
        long minutesOld = Math.max(addAuction(key, stack.getCount(), lines), addBazaar(key, stack, lines));
        if (minutesOld > 0) lines.add(warning("Prices are " + minutesOld + " minutes old"));
    }

    //Adds the auction house lines, if the item is there. Returns how many minutes old they are if that is worth a warning
    private long addAuction(String key, int count, List<Component> lines) {
        PriceTable<Price> table = isPartOn(auctionHouse) ? auctions.table() : null;
        if (table == null) return 0;
        Price price = table.get(key);
        if (price == null) return addLastSeen(table, table.lastSeen(key), count, lines);
        lines.add(priceLine("Lowest BIN", price.low(), count, ""));
        if (usualPrice.getValue() && price.median() > 0) lines.add(usualLine(price, count));
        if (oddPrices.getValue()) addWarning(price, count, lines);
        return table.minutesOld(QtServer.now());
    }

    //The same for an item nobody is selling. A price from back then is no reason for a warning
    private long addLastSeen(PriceTable<Price> table, LastSeen last, int count, List<Component> lines) {
        if (last == null) return 0;
        long now = QtServer.now();
        lines.add(line("Lowest BIN", "None", " (" + last.text(count, now) + ")"));
        if (usualPrice.getValue() && last.usual().median() > 0) lines.add(usualLine(last.usual(), count));
        return table.minutesOld(now);
    }

    //The same for the bazaar. An item in a sack counts as many as are stored
    private long addBazaar(String key, ItemStack stack, List<Component> lines) {
        PriceTable<BazaarPrice> table = isPartOn(bazaarPage) ? bazaar.table() : null;
        BazaarPrice price = table == null ? null : table.get(key);
        if (price == null) return 0;
        SackAmount stored = storedIn(stack.get(DataComponents.LORE));
        long count = stored == null ? stack.getCount() : stored.count();
        String mark = stored == null || stored.exact() ? "" : "~";
        if (price.buy() > 0) lines.add(priceLine("Bazaar Buy Price", price.buy(), count, mark));
        if (price.sell() > 0) lines.add(priceLine("Bazaar Sell Price", price.sell(), count, mark));
        return table.minutesOld(QtServer.now());
    }

    //Null for an item that is not in a sack, or of which there are none
    private SackAmount storedIn(ItemLore description) {
        if (description == null) return null;
        SackItem last = lastSack;
        if (last.description() == description) return last.amount();
        SackAmount amount = SackAmount.find(description.lines().stream().map(Component::getString).toList());
        lastSack = new SackItem(description, amount);
        return amount;
    }

    //The price of all of them, then of one: 505.6 Coins (7.9 each). The mark is a ~ if the count is not exact
    private Component priceLine(String label, double each, long count, String mark) {
        return line(label, mark + BazaarPrice.coins(each * count) + " Coins",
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
