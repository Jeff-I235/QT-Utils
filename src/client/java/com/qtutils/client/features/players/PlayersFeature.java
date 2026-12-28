package com.qtutils.client.features.players;

import com.qtutils.client.data.Sidebar;
import com.qtutils.client.featuremanager.core.Category;
import com.qtutils.client.featuremanager.core.Feature;
import com.qtutils.client.featuremanager.settings.ChoiceSetting;
import com.qtutils.client.featuremanager.settings.ColorSetting;
import com.qtutils.client.features.highlight.HighlightMode;
import com.qtutils.client.features.highlight.HighlightStyle;
import com.qtutils.client.features.highlight.Highlights;
import com.qtutils.client.gui.model.ChromaMath;
import com.qtutils.client.gui.model.GuiTheme;
import com.qtutils.client.server.QtServer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;

import java.util.Optional;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;

/**
 * Puts a QT tag behind the names of QTUtils players in the tab list, in the colors each of them
 * chose, and a glow in the same colors around them. Who they are comes from {@link OnlineFeature}. The player's own look is sent and seen by
 * the others even while this is off.
 */
public final class PlayersFeature extends Feature {

    private static final int RGB = 0xFFFFFF;

    private final ColorSetting color = registerSetting(new ColorSetting("QT Color",
            "The color others see for your QT and your glow.", GuiTheme.current()::accent).key("name_color"));

    //Blocks hide the glow, and invisible players have none, so it never shows more than can be seen without it
    private final ChoiceSetting glow = registerSetting(PlayerGlow.setting(
            "Puts a glow in the color of their QT around QTUtils players."));

    private final OnlineFeature online;
    private final SavedRows savedRows = new SavedRows();
    //Changes the plain one-color look before it is used
    private UnaryOperator<PlayerLook> style = UnaryOperator.identity();
    private Sidebar sidebar;

    /**
     * Creates the feature.
     *
     * @param online knows who is there, and sends the player's own look
     */
    public PlayersFeature(OnlineFeature online) {
        super("QTUtils Players",
                "Shows a QT behind the names of QTUtils players in the tab list. They see yours either way.", Category.API, true);
        this.online = online;
        online.sendLook(this::ownLook);
        TabNameHooks.bind(this);
        observeSidebar(shown -> sidebar = shown);
        Highlights.addMoving(guard(), AbstractClientPlayer.class, this::isGlowOn, this::glowFor);
    }

    @Override
    public String getSwitchName() {
        return "Show Online Players";
    }

    @Override
    public Feature getRequirement() {
        return online;
    }

    //The player's own color, as RGB
    int color() {
        return color.getValue() & RGB;
    }

    void styleWith(UnaryOperator<PlayerLook> style) {
        this.style = style;
    }

    private PlayerLook ownLook() {
        return style.apply(new PlayerLook(color(), color(), false, PlayerLook.NORMAL_SPEED));
    }

    /**
     * Puts the tag behind the name in a tab list row if that player uses the mod, the way that
     * player chose. The player's own name counts.
     *
     * @param row      the row as the game would draw it
     * @param standard whether to use the closest of Minecraft's 16 colors, without movement
     * @return the row to draw
     */
    Component decorate(Component row, boolean standard) {
        if (!isEnabled()) return row;
        PlayerRow.Found found = PlayerRow.find(row.getString());
        if (found == null) return row;
        PlayerLook look = lookOf(found.name());
        return look == null ? row : withTag(row, found.end(), look, standard);
    }

    //Draws the tag another mod's saved row already has in its color of this moment
    Component recolor(Component row) {
        if (!isEnabled()) return row;
        SavedRows.Row saved = savedRows.get(row);
        if (saved == null) return row;
        PlayerLook look = lookOf(saved.name());
        if (look == null) return row;
        MutableComponent rebuilt = Component.empty().append(saved.before());
        appendTag(rebuilt, look, false);
        return rebuilt.append(saved.after());
    }

    private boolean isGlowOn() {
        return isEnabled() && !PlayerGlow.isOff(glow.getValue()) && sidebar != null && sidebar.isSkyBlock();
    }

    //The glow moves along with the tag's first letter
    private Supplier<HighlightStyle> glowFor(AbstractClientPlayer player) {
        //A glow the server gives a player means something else, so it stays as it is
        if (player.isInvisible() || player.isCurrentlyGlowing()) return null;
        if (!PlayerGlow.includes(glow.getValue(), player == Minecraft.getInstance().player)) return null;
        PlayerLook look = lookOf(player.getScoreboardName());
        if (look == null) return null;
        if (look.moves()) return () -> glowOf(look);
        HighlightStyle still = glowOf(look);
        return () -> still;
    }

    private static HighlightStyle glowOf(PlayerLook look) {
        return new HighlightStyle(HighlightMode.GLOW, exactColor(look, 0, System.currentTimeMillis()), false, false);
    }

    //How a player's tag looks, or null if they are not known to use the mod
    private PlayerLook lookOf(String name) {
        boolean self = name.equalsIgnoreCase(Minecraft.getInstance().getUser().getName());
        return self ? ownLook() : online.known().lookOf(name, QtServer.now());
    }

    //Rebuilds a row with the tag at a place in its text. The rest keeps its look
    private static Component withTag(Component row, int place, PlayerLook look, boolean standard) {
        MutableComponent rebuilt = Component.empty();
        //How much of the text is still before the tag, negative once it is in
        int[] before = {place};
        row.visit((style, text) -> {
            if (before[0] < 0 || before[0] > text.length()) {
                append(rebuilt, text, style);
                before[0] -= text.length();
                return Optional.empty();
            }
            append(rebuilt, text.substring(0, before[0]), style);
            appendTag(rebuilt, look, standard);
            append(rebuilt, text.substring(before[0]), style);
            before[0] = -1;
            return Optional.empty();
        }, Style.EMPTY);
        return rebuilt;
    }

    private static void appendTag(MutableComponent line, PlayerLook look, boolean standard) {
        append(line, " ", Style.EMPTY);
        long millis = System.currentTimeMillis();
        for (int i = 0; i < PlayerRow.TAG.length(); i++) {
            int color = (standard ? standardColor(look, i) : exactColor(look, i, millis)) & RGB;
            append(line, PlayerRow.TAG.substring(i, i + 1), Style.EMPTY.withColor(color).withBold(true));
        }
    }

    private static int exactColor(PlayerLook look, int index, long millis) {
        if (look.isUnknown()) return GuiTheme.current().accent();
        if (look.chroma()) return ChromaMath.color(millis, index, look.speed());
        return ChromaMath.gradient(look.rgb(), look.secondary(), millis, index, look.speed());
    }

    //One letter in each color, since these do not move
    private static int standardColor(PlayerLook look, int index) {
        if (look.isUnknown()) return StandardColor.nearest(GuiTheme.current().accent());
        return StandardColor.nearest(index == 0 ? look.rgb() : look.secondary());
    }

    private static void append(MutableComponent line, String text, Style style) {
        if (!text.isEmpty()) line.append(Component.literal(text).setStyle(style));
    }
}
