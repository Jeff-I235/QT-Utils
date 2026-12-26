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
import net.minecraft.network.chat.MutableComponent;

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
        super("Performance HUD", "", Category.VISUALS, false);
        add("hud_fps", "FPS", "", 0.02, List.of("FPS"),
                () -> List.of(String.valueOf(Minecraft.getInstance().getFps())), List.of("120"));
        add("hud_coords", "Coordinates", "", 0.09, List.of("X", "Y", "Z"),
                HudInfoFeature::coordinates, List.of("-640", "9", "-270"));
        add("hud_tps", "Server TPS", "20 is full speed.", 0.16, List.of("TPS"),
                HudInfoFeature::serverTps, List.of("20.0"));
        add("hud_day", "Server Day", "", 0.23, List.of("Day"),
                HudInfoFeature::serverDay, List.of("12"));
    }

    @Override
    public String getSubgroup() {
        return "HUD";
    }

    //The config keeps the feature's own name
    @Override
    public String getPageTitle() {
        return "Info Display";
    }

    //Registers one readout: its switch and its element. Each key is shown with the value at the same place
    private void add(String id, String label, String description, double y, List<String> keys,
                     Supplier<List<String>> values, List<String> sample) {
        BooleanSetting shown = registerSetting(new BooleanSetting(label, description, false));
        registerHudWidget(new Readout(id, label, y, shown, keys, values, sample), shown);
    }

    @Override
    public void onClientTick(Minecraft client) {
        if (client.level != lastLevel) {
            lastLevel = client.level;
            TpsMeter.shared().reset();
        }
    }

    private static List<String> coordinates() {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null) return null;
        BlockPos pos = client.player.blockPosition();
        return List.of(String.valueOf(pos.getX()), String.valueOf(pos.getY()), String.valueOf(pos.getZ()));
    }

    private static List<String> serverTps() {
        double tps = TpsMeter.shared().tps(System.nanoTime());
        return List.of(tps < 0 ? "..." : String.format(Locale.ROOT, "%.1f", tps));
    }

    private static List<String> serverDay() {
        ClientLevel level = Minecraft.getInstance().level;
        return level == null ? null : List.of(String.format(Locale.ROOT, "%,d", level.getOverworldClockTime() / TICKS_PER_DAY));
    }

    //One card with a single line of keys and values
    private final class Readout extends HudWidget {

        private final BooleanSetting shown;
        private final List<String> keys;
        private final Supplier<List<String>> values;
        private final List<String> sample;
        private List<Component> lines = List.of();
        private Size size = new Size(0, 0);

        Readout(String id, String label, double y, BooleanSetting shown, List<String> keys,
                Supplier<List<String>> values, List<String> sample) {
            super(id, label, 0.85, y);
            this.shown = shown;
            this.keys = keys;
            this.values = values;
            this.sample = sample;
        }

        @Override
        public boolean isShown() {
            return isSwitchedOn() && values.get() != null;
        }

        @Override
        public boolean isSwitchedOn() {
            return isEnabled() && shown.getValue();
        }

        @Override
        public Size measure(Font font) {
            List<String> now = values.get();
            if (now == null) now = sample;
            MutableComponent line = Component.empty();
            for (int i = 0; i < keys.size(); i++) {
                if (i > 0) line.append(" ");
                line.append(HudText.keyValue(id(), keys.get(i), Component.literal(now.get(i))));
            }
            lines = List.of(line);
            size = measureCard(font, lines);
            return size;
        }

        @Override
        public void draw(GuiGraphicsExtractor graphics, Font font) {
            drawCard(graphics, font, lines, size);
        }
    }
}
