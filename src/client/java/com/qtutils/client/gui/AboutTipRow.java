package com.qtutils.client.gui;

import com.qtutils.client.gui.model.Rect;
import com.qtutils.client.gui.model.ThemeColor;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.List;

/**
 * The bottom of the About page: a note, and a tip that changes every few seconds or when it is clicked.
 */
final class AboutTipRow extends Row {

    private static final String NOTE = "Turn on features in the list on the left.";
    private static final List<String> TIPS = List.of(
            "Press Ctrl+F to search every setting.",
            "Right-click an element in the GUI editor to open its settings.",
            "/qt wp add saves a waypoint where you are standing.",
            "/qt gui opens the GUI editor.",
            "The + and - beside About open and fold every category.",
            "/qt players add <name> tells you when a player joins your lobby.",
            "A keybind can type a command in the chat without sending it.",
            "/qt help lists every command.");
    private static final long TIP_MILLIS = 8_000;
    private static final int LINE = 11;
    private static final int NOTE_HEIGHT = 18;
    private static final int TIP_HEIGHT = 28;

    //Kept while the game runs, so the page does not open on the same tip each time
    private static int tip;
    private static long shownAt;

    AboutTipRow(UiContext ui) {
        super(ui);
    }

    @Override
    String name() {
        return "Tip";
    }

    @Override
    int measure(int width) {
        return NOTE_HEIGHT + TIP_HEIGHT;
    }

    private Rect box() {
        return new Rect(bounds.x(), bounds.y() + NOTE_HEIGHT, bounds.w(), TIP_HEIGHT);
    }

    @Override
    void render(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        long now = System.currentTimeMillis();
        if (now - shownAt >= TIP_MILLIS) next(now);
        int middle = bounds.x() + bounds.w() / 2;
        graphics.centeredText(ui.font, NOTE, middle, bounds.y() + 5, ui.color(ThemeColor.TEXT_DIM));
        Rect box = box();
        graphics.fill(box.x(), box.y(), box.right(), box.bottom(), ui.color(ThemeColor.FIELD));
        graphics.fill(box.x(), box.y(), box.x() + 2, box.bottom(), ui.color(ThemeColor.ACCENT));
        Component text = Component.empty().append(Component.literal("Tip: ").withStyle(ChatFormatting.BOLD)).append(TIPS.get(tip));
        List<FormattedCharSequence> lines = ui.font.split(text, box.w() - 12);
        int y = box.y() + (box.h() - lines.size() * LINE) / 2 + 2;
        for (FormattedCharSequence line : lines) {
            graphics.centeredText(ui.font, line, middle, y, ui.color(ThemeColor.TEXT));
            y += LINE;
        }
    }

    private static void next(long now) {
        if (shownAt != 0) tip = (tip + 1) % TIPS.size();
        shownAt = now;
    }

    @Override
    boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() != 0 || !box().contains(event.x(), event.y())) return false;
        next(System.currentTimeMillis());
        return true;
    }
}
