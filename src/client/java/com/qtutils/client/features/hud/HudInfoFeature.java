package com.qtutils.client.features.hud;

import com.qtutils.client.featuremanager.core.Category;
import com.qtutils.client.featuremanager.core.Feature;
import com.qtutils.client.featuremanager.settings.BooleanSetting;
import com.qtutils.client.features.util.TpsMeter;
import com.qtutils.client.hud.HudText;
import com.qtutils.client.hud.HudWidget;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;

/**
 * Small on-screen readouts: frames per second, coordinates, the server's ticks per second and the
 * server's day. Each is its own element in the GUI editor.
 */
public final class HudInfoFeature extends Feature {

    private static final long TICKS_PER_DAY = 24_000L;

    private ClientLevel lastLevel;

    public HudInfoFeature() {
        super("HUD", "Show your FPS, coordinates, server TPS and server day.", Category.RENDER, false);
        add("hud_fps", "FPS", "Show your frames per second.", 0.02,
                () -> String.valueOf(Minecraft.getInstance().getFps()), "120");
        add("hud_coords", "Coordinates", "Show the block you are standing in.", 0.09,
                HudInfoFeature::coordinates, "-640, 9, -270");
        add("hud_tps", "Server TPS", "Show how fast the server is ticking; 20 is full speed.", 0.16,
                HudInfoFeature::serverTps, "20.0");
        add("hud_day", "Server Day", "Show how many in-game days old the server is.", 0.23,
                HudInfoFeature::serverDay, "12");
    }

    //Registers one readout: its switch and its element
    private void add(String id, String label, String description, double y, Supplier<String> value, String sample) {
        BooleanSetting shown = registerSetting(new BooleanSetting(label, description, false));
        registerHudWidget(new Readout(id, label, y, shown, value, sample));
    }

    @Override
    public void onClientTick(Minecraft client) {
        if (client.level != lastLevel) {
            lastLevel = client.level;
            TpsMeter.shared().reset();
        }
    }

    private static String coordinates() {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null) return null;
        BlockPos pos = client.player.blockPosition();
        return pos.getX() + ", " + pos.getY() + ", " + pos.getZ();
    }

    private static String serverTps() {
        double tps = TpsMeter.shared().tps(System.nanoTime());
        return tps < 0 ? "..." : String.format(Locale.ROOT, "%.1f", tps);
    }

    private static String serverDay() {
        ClientLevel level = Minecraft.getInstance().level;
        return level == null ? null : String.format(Locale.ROOT, "%,d", level.getOverworldClockTime() / TICKS_PER_DAY);
    }

    //One card with a label and a value
    private final class Readout extends HudWidget {

        private final String label;
        private final BooleanSetting shown;
        private final Supplier<String> value;
        private final String sample;
        private List<Component> lines = List.of();
        private Size size = new Size(0, 0);

        Readout(String id, String label, double y, BooleanSetting shown, Supplier<String> value, String sample) {
            super(id, label, 0.85, y);
            this.label = label;
            this.shown = shown;
            this.value = value;
            this.sample = sample;
        }

        @Override
        public boolean isShown() {
            return isSwitchedOn() && value.get() != null;
        }

        @Override
        public boolean isSwitchedOn() {
            return isEnabled() && shown.getValue();
        }

        @Override
        public Size measure(Font font) {
            String now = value.get();
            lines = List.of(HudText.keyValue(id(), label, Component.literal(now == null ? sample : now)));
            size = measureCard(font, lines);
            return size;
        }

        @Override
        public void draw(GuiGraphicsExtractor graphics, Font font) {
            drawCard(graphics, font, lines, size);
        }
    }
}
