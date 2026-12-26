package com.qtutils.client.features.highlight;

import com.qtutils.client.featuremanager.settings.BooleanSetting;
import com.qtutils.client.featuremanager.settings.ChoiceSetting;
import com.qtutils.client.featuremanager.settings.ColorSetting;
import com.qtutils.client.featuremanager.settings.Setting;

import java.util.List;

/**
 * Checks the highlight modes and settings. Run with harness/highlight-test.sh.
 */
public final class HighlightTest {

    private static int checks;
    private static int failed;

    public static void main(String[] args) {
        modes();
        styles();
        choice();
        color();
        bundle();
        System.out.println(checks + " checks, " + failed + " failed");
        if (failed > 0) System.exit(1);
    }

    private static void modes() {
        check(!HighlightMode.OFF.glows() && !HighlightMode.OFF.boxes(), "off draws nothing");
        check(HighlightMode.HITBOX.boxes() && !HighlightMode.HITBOX.glows(), "hitbox draws only the box");
        check(HighlightMode.GLOW.glows() && !HighlightMode.GLOW.boxes(), "glow draws only the outline");
        check(HighlightMode.BOTH.glows() && HighlightMode.BOTH.boxes(), "both draws both");
        check(HighlightMode.fromId("GLOW") == HighlightMode.GLOW, "ids ignore letter case");
        check(HighlightMode.fromId(" both ") == HighlightMode.BOTH, "ids ignore spaces");
        check(HighlightMode.fromId("nonsense") == HighlightMode.OFF, "an unknown id is off");
        check(HighlightMode.fromId(null) == HighlightMode.OFF, "no id is off");
        for (HighlightMode mode : HighlightMode.values()) {
            check(HighlightMode.fromId(mode.id()) == mode, "id round trip " + mode);
        }
    }

    private static void styles() {
        HighlightStyle style = new HighlightStyle(HighlightMode.BOTH, 0x00FF5555, true);
        check(style.active() && style.glows() && style.boxes(), "a both style is active");
        check(style.argb() == 0xFFFF5555, "the color is made opaque");
        check(!new HighlightStyle(HighlightMode.OFF, 0xFF0000, true).active(), "an off style is not active");
    }

    private static void choice() {
        List<ChoiceSetting.Option> options = List.of(
                new ChoiceSetting.Option("a", "Alpha"),
                new ChoiceSetting.Option("b", "Beta"),
                new ChoiceSetting.Option("c", "Gamma"));
        ChoiceSetting setting = new ChoiceSetting("Pick", "d", options, "b");
        check("b".equals(setting.getValue()) && setting.index() == 1, "starts on the default");
        check("Beta".equals(setting.label()), "shows the label");
        setting.select(2);
        check("c".equals(setting.getValue()) && "Gamma".equals(setting.label()), "select by place");
        setting.select(9);
        setting.select(-1);
        check("c".equals(setting.getValue()), "a place outside the list changes nothing");
        setting.setValue("a");
        check(setting.index() == 0, "set by id");
        setting.setValue("zzz");
        setting.setValue(null);
        check("a".equals(setting.getValue()), "an unknown id changes nothing");
        setting.reset();
        check("b".equals(setting.getValue()), "reset goes back to the default");
        check("a".equals(new ChoiceSetting("P", "d", options, "nope").getValue()), "an unknown default is the first option");
        boolean threw = false;
        try {
            new ChoiceSetting("P", "d", List.of(), "a");
        } catch (IllegalArgumentException expected) {
            threw = true;
        }
        check(threw, "a choice with no options is refused");
        check("pick".equals(setting.getKey()), "the key comes from the name");
    }

    private static int followed = 0xFFFF5555;

    private static void color() {
        ColorSetting setting = new ColorSetting("Highlight Color", "d", () -> followed);
        check(setting.getDefaultValue() == 0xFFFF5555 && !setting.isCustom(), "it follows the other color, made opaque");
        followed = 0xFF00AA00;
        check(setting.getValue() == 0xFF00AA00, "it changes with the color it follows");
        setting.setValue(0x10112233);
        check(setting.getValue() == 0xFF112233, "a set color is made opaque");
        setting.setValue(null);
        check(setting.getValue() == 0xFF112233, "null changes nothing");
        setting.reset();
        check(setting.getValue() == 0xFF00AA00 && !setting.isCustom(), "reset follows again");
        check("highlight_color".equals(setting.getKey()), "the key comes from the name");
        ColorSetting old = new ColorSetting("Old", "d", () -> 0xFF123456).legacyDefault(0xFFFF5555);
        old.loadSaved(0xFFFF5555);
        check(!old.isCustom() && old.getValue() == 0xFF123456, "the old fixed default loads as following");
        old.loadSaved(0x00ABCDEF);
        check(old.isCustom() && old.getValue() == 0xFFABCDEF, "any other saved color loads as picked");
        ColorSetting plain = new ColorSetting("Plain", "d", () -> 0xFF123456);
        plain.loadSaved(0xFFFF5555);
        check(plain.isCustom(), "without an old default every saved color is picked");
    }

    private static void bundle() {
        HighlightSettings bundle = new HighlightSettings(() -> 0xFFFF5555, HighlightMode.OFF);
        List<Setting<?>> all = bundle.all();
        check(all.size() == 3, "three settings");
        check(all.get(0) instanceof ChoiceSetting && all.get(1) instanceof ColorSetting && all.get(2) instanceof BooleanSetting,
                "mode, color, through walls in that order");
        check(!bundle.style().active(), "starts off");
        ((ChoiceSetting) all.get(0)).setValue("both");
        ((ColorSetting) all.get(1)).setValue(0x336699);
        ((BooleanSetting) all.get(2)).setValue(false);
        HighlightStyle style = bundle.style();
        check(style.mode() == HighlightMode.BOTH && style.argb() == 0xFF336699 && !style.throughWalls(), "the style follows the settings");
        HighlightSettings glow = new HighlightSettings(() -> 0, HighlightMode.GLOW);
        check(glow.style().mode() == HighlightMode.GLOW, "the default mode is kept");
        HighlightStyle hidden = new HighlightStyle(HighlightMode.GLOW, 0x00336699, false, false);
        check(HighlightStyle.isOnlyInSight(hidden.outlineColor()) && (hidden.outlineColor() & 0xFFFFFF) == 0x336699,
                "a glow blocks hide is marked and keeps its color");
        check(glow.style().outlineColor() == glow.style().argb() && !HighlightStyle.isOnlyInSight(glow.style().outlineColor()),
                "any other glow is not marked");
    }

    private static void check(boolean condition, String what) {
        checks++;
        if (!condition) {
            failed++;
            System.out.println("FAILED: " + what);
        }
    }
}
