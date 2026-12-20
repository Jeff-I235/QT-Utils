package com.qtutils.client.features.highlight;

import com.qtutils.client.featuremanager.settings.BooleanSetting;
import com.qtutils.client.featuremanager.settings.ChoiceSetting;
import com.qtutils.client.featuremanager.settings.ColorSetting;
import com.qtutils.client.featuremanager.settings.Setting;

import java.util.List;

/**
 * Checks the highlight modes, rules and settings. Run with harness/highlight-test.sh.
 */
public final class HighlightTest {

    private static int checks;
    private static int failed;

    public static void main(String[] args) {
        modes();
        styles();
        registry();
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

    private static void registry() {
        HighlightRegistry<String> registry = new HighlightRegistry<>();
        check(registry.isEmpty(), "starts empty");
        check(registry.styleFor("a") == null, "no rule leaves a thing alone");
        HighlightStyle red = new HighlightStyle(HighlightMode.GLOW, 0xFF0000, true);
        HighlightStyle blue = new HighlightStyle(HighlightMode.HITBOX, 0x0000FF, false);
        java.util.function.Function<String, HighlightStyle> redRule = thing -> thing.equals("golem") ? red : null;
        java.util.function.Function<String, HighlightStyle> blueRule = thing -> blue;
        registry.register(redRule);
        registry.register(blueRule);
        check(!registry.isEmpty(), "a rule makes it non-empty");
        check(registry.styleFor("golem") == red, "the first rule that wants a thing wins");
        check(registry.styleFor("other") == blue, "a later rule takes what the first leaves");
        registry.unregister(blueRule);
        check(registry.styleFor("other") == null, "a removed rule no longer applies");
        HighlightRegistry<String> off = new HighlightRegistry<>();
        off.register(thing -> new HighlightStyle(HighlightMode.OFF, 0, true));
        off.register(thing -> blue);
        check(off.styleFor("x") == blue, "an off style does not block a later rule");
        off.register(null);
        check(off.styleFor("x") == blue, "a null rule is ignored");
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
        HighlightSettings bundle = new HighlightSettings("the golem", () -> 0xFFFF5555, HighlightMode.OFF);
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
        check(all.get(0).getDescription().contains("the golem"), "the description names the subject");
        HighlightSettings glow = new HighlightSettings("x", () -> 0, HighlightMode.GLOW);
        check(glow.style().mode() == HighlightMode.GLOW, "the default mode is kept");
    }

    private static void check(boolean condition, String what) {
        checks++;
        if (!condition) {
            failed++;
            System.out.println("FAILED: " + what);
        }
    }
}
