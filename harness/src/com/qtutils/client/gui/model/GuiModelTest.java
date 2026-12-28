package com.qtutils.client.gui.model;

import com.qtutils.client.featuremanager.settings.IntSetting;

import java.util.List;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Checks the settings window's plain-Java logic: theme colors, layout, scrolling, search and
 * slider math. No game code. Run with harness/gui-test.sh.
 */
public final class GuiModelTest {

    private static int checks;
    private static int failed;

    public static void main(String[] args) {
        theme();
        hsv();
        layout();
        scroll();
        search();
        slider();
        hud();
        hudColors();
        hudLooks();
        editorGeometry();
        editorButtons();
        editorOptions();
        cancelling();
        konami();
        riskTag();
        settingTexts();
        settingFlags();
        folds();
        System.out.println(checks + " checks, " + failed + " failed");
        if (failed > 0) System.exit(1);
    }

    private static void check(boolean ok, String what) {
        checks++;
        if (!ok) {
            failed++;
            System.out.println("FAIL: " + what);
        }
    }

    private static void theme() {
        check(GuiTheme.parseHex("#3F48CC") == 0xFF3F48CC, "six digits are solid");
        check(GuiTheme.parseHex("3f48cc") == 0xFF3F48CC, "no hash, lower case");
        check(GuiTheme.parseHex("  #3F48CC ") == 0xFF3F48CC, "spaces are trimmed");
        check(GuiTheme.parseHex("#803F48CC") == 0x803F48CC, "eight digits keep the alpha");
        check(GuiTheme.parseHex("#12345") == null, "five digits are refused");
        check(GuiTheme.parseHex("#GGGGGG") == null, "non-hex is refused");
        check(GuiTheme.parseHex("") == null, "empty is refused");
        check(GuiTheme.parseHex(null) == null, "null is refused");
        check(GuiTheme.toHex(0xFF3F48CC).equals("#3F48CC"), "solid prints six digits");
        check(GuiTheme.toHex(0x803F48CC).equals("#803F48CC"), "see-through prints eight");
        check(GuiTheme.toHex(0xFF00000A).equals("#00000A"), "leading zeros are kept");

        GuiTheme theme = new GuiTheme();
        check(theme.accent() == GuiTheme.DEFAULT_ACCENT && theme.isAccentDefault(), "starts with the default accent");
        check(theme.backgroundOpacity().getValue() == 100, "starts fully opaque");
        check(theme.textSize().getValue() == 100 && theme.textScale() == 1.0f, "starts at normal text size");
        check(theme.toMap().isEmpty(), "defaults save nothing");
        check(theme.get(ThemeColor.BAR) == GuiTheme.DEFAULT_ACCENT, "bar is the accent");
        check(theme.get(ThemeColor.ACCENT) == GuiTheme.DEFAULT_ACCENT, "accent role is the accent");
        check(theme.get(ThemeColor.SIDEBAR) == 0xFF050505, "sidebar is opaque at 100%");
        check(theme.get(ThemeColor.PAGE) == 0xFF0B0B0B, "page is opaque at 100%");
        check(theme.get(ThemeColor.TEXT) == ThemeColor.TEXT.defaultColor(), "text is fixed");

        //Changing the accent moves every color that follows it
        theme.setAccent(0xFFFF69B4);
        check(!theme.isAccentDefault(), "a changed accent is not default");
        check(theme.get(ThemeColor.BAR) == 0xFFFF69B4 && theme.get(ThemeColor.ACCENT) == 0xFFFF69B4, "bar and accent follow");
        check(theme.get(ThemeColor.BAR_TAB) == GuiTheme.darken(0xFFFF69B4, 0.35f), "tab is a darker shade of the accent");
        check(theme.get(ThemeColor.BAR_TAB) != 0xFF2B3182, "tab no longer has the blue shade");
        check(theme.get(ThemeColor.FIELD) == ThemeColor.FIELD.defaultColor(), "fixed colors do not move");
        theme.setAccent(0x00112233);
        check(theme.accent() == 0xFF112233, "the accent is always solid");
        theme.setAccent(0xFFFF69B4);

        //Opacity changes only the two backgrounds, and only their alpha
        theme.backgroundOpacity().setValue(50);
        check((theme.get(ThemeColor.SIDEBAR) >>> 24) == 128, "50% is alpha 128 on the sidebar");
        check((theme.get(ThemeColor.PAGE) >>> 24) == 128, "50% is alpha 128 on the page");
        check((theme.get(ThemeColor.PAGE) & 0xFFFFFF) == 0x0B0B0B, "page keeps its color");
        check((theme.get(ThemeColor.BAR) >>> 24) == 0xFF, "bar stays solid");
        check((theme.get(ThemeColor.FIELD) >>> 24) == 0xFF, "boxes stay solid");
        theme.backgroundOpacity().setValue(0);
        check((theme.get(ThemeColor.SIDEBAR) >>> 24) == 0, "0% is fully clear");
        theme.backgroundOpacity().setValue(500);
        check(theme.backgroundOpacity().getValue() == 100, "opacity is capped at 100");
        theme.backgroundOpacity().setValue(50);

        theme.textSize().setValue(125);
        check(theme.textScale() == 1.25f, "text size 125% is a scale of 1.25");
        theme.textSize().setValue(5);
        check(theme.textSize().getValue() == 70, "text size has a smallest value");

        theme.textSize().setValue(125);
        Map<String, String> saved = theme.toMap();
        check(saved.size() == 3, "three changed values are saved");
        check("#FF69B4".equals(saved.get("accent")), "accent is saved as hex");
        check("50".equals(saved.get("background_opacity")), "opacity is saved as a number");
        check("125".equals(saved.get("text_size")), "text size is saved as a number");
        GuiTheme other = new GuiTheme();
        other.load(saved);
        check(other.accent() == 0xFFFF69B4, "the accent loads back");
        check(other.backgroundOpacity().getValue() == 50, "the opacity loads back");
        check(other.textSize().getValue() == 125, "the text size loads back");

        Map<String, String> bad = new LinkedHashMap<>();
        bad.put("accent", "nonsense");
        bad.put("background_opacity", "80");
        bad.put("text_size", "huge");
        bad.put("unknown_key", "#FFFFFF");
        other.load(bad);
        check(other.isAccentDefault(), "an unreadable accent falls back");
        check(other.backgroundOpacity().getValue() == 80, "a readable value next to bad ones loads");
        check(other.textSize().getValue() == 100, "an unreadable size falls back");
        Map<String, String> old = new LinkedHashMap<>();
        old.put("bar", "#FF0000");
        old.put("page", "#101010");
        other.load(old);
        check(other.isAccentDefault() && other.toMap().isEmpty(), "keys from the old theme page are ignored");
        other.load(null);
        check(other.toMap().isEmpty(), "null resets everything");

        theme.resetAll();
        check(theme.toMap().isEmpty() && theme.isAccentDefault(), "reset all restores everything");

        check(GuiTheme.mix(0xFF000000, 0xFFFFFFFF, 0.5f) == 0xFF808080, "half way between black and white");
        check(GuiTheme.mix(0xFF102030, 0xFF405060, 0f) == 0xFF102030, "mix at 0 is the first color");
        check(GuiTheme.mix(0xFF102030, 0xFF405060, 1f) == 0xFF405060, "mix at 1 is the second color");
        check(GuiTheme.withAlpha(0xFF3F48CC, 0x55) == 0x553F48CC, "alpha is replaced");
        check(GuiTheme.withAlpha(0xFF3F48CC, 999) == 0xFF3F48CC, "alpha is capped");
        check((GuiTheme.lighten(0x803F48CC, 0.2f) >>> 24) == 0x80, "lighten keeps the alpha");
        check((GuiTheme.darken(0x803F48CC, 0.2f) >>> 24) == 0x80, "darken keeps the alpha");
    }

    private static void hsv() {
        int[] colors = {0xFFFF0000, 0xFF00FF00, 0xFF0000FF, 0xFFFFFF00, 0xFF00FFFF, 0xFFFF00FF, 0xFF4048CF,
                0xFFFF69B4, 0xFF808080, 0xFF000000, 0xFFFFFFFF, 0xFF123456, 0xFFABCDEF};
        for (int color : colors) {
            check(Hsv.fromRgb(color).toRgb() == color, "round trip " + GuiTheme.toHex(color));
        }
        check(Hsv.fromRgb(0xFFFF0000).h() == 0f, "red has hue 0");
        check(Math.abs(Hsv.fromRgb(0xFF00FF00).h() - 1f / 3f) < 0.001f, "green has hue a third");
        check(Math.abs(Hsv.fromRgb(0xFF0000FF).h() - 2f / 3f) < 0.001f, "blue has hue two thirds");
        check(Hsv.fromRgb(0xFF808080).s() == 0f, "gray has no saturation");
        check(Hsv.fromRgb(0xFF000000).v() == 0f, "black has no value");
        check(new Hsv(0.5f, 1f, 1f).toRgb() == 0xFF00FFFF, "hue 0.5 is cyan");
        check(new Hsv(1.0f, 1f, 1f).toRgb() == 0xFFFF0000, "hue 1 wraps to red");
        check(new Hsv(0f, 2f, 2f).toRgb() == 0xFFFF0000, "out of range values are capped");
        check(new Hsv(0.3f, 0.7f, 0f).toRgb() == 0xFF000000, "no value is black whatever the hue");
    }

    private static void layout() {
        int[][] sizes = {{854, 480}, {1920, 1080}, {640, 360}, {427, 240}, {320, 240}, {3840, 2160}};
        for (int[] size : sizes) {
            ScreenLayout l = ScreenLayout.of(size[0], size[1], 120);
            String at = size[0] + "x" + size[1];
            check(l.panel().x() >= 0 && l.panel().right() <= size[0], "panel fits across at " + at);
            check(l.panel().y() >= 0 && l.panel().bottom() <= size[1], "panel fits down at " + at);
            check(Math.abs((l.panel().x() + l.panel().right()) - size[0]) <= 1, "panel is centered across at " + at);
            check(Math.abs((l.panel().y() + l.panel().bottom()) - size[1]) <= 1, "panel is centered down at " + at);
            check(l.sidebar().w() + l.page().w() == l.panel().w(), "sidebar and page fill the width at " + at);
            check(l.sidebar().h() == l.page().h() && l.sidebar().h() == l.panel().h() - ScreenLayout.BAR_HEIGHT,
                    "sidebar and page fill the height at " + at);
            check(l.search().x() >= l.tab().right() - ScreenLayout.TAB_SLANT, "search clears the title tab at " + at);
            check(l.search().right() <= l.bar().right() && l.search().bottom() <= l.bar().bottom(),
                    "search is inside the bar at " + at);
            Rect content = l.content(40);
            check(content.w() > 0 && content.h() > 0, "content has room at " + at);
            check(content.x() >= l.page().x() && content.right() <= l.page().right(), "content is inside the page at " + at);
        }
        ScreenLayout big = ScreenLayout.of(3840, 2160, 120);
        check(big.panel().w() == 760 && big.panel().h() == 520, "window stops growing at its largest size");
        ScreenLayout mid = ScreenLayout.of(1000, 600, 120);
        check(mid.panel().w() == 600 && mid.panel().h() == 390, "window is 60% by 65% in between");
        check(ScreenLayout.of(1000, 600, 10).sidebar().w() == 100, "sidebar has a smallest width");
        check(ScreenLayout.of(1000, 600, 170).sidebar().w() == 170, "sidebar grows for a long entry");
        check(ScreenLayout.of(1000, 600, 900).sidebar().w() == 240, "sidebar stops growing at 240 or two fifths of the window");
        check(ScreenLayout.of(500, 400, 900).sidebar().w() <= ScreenLayout.of(500, 400, 900).panel().w() * 2 / 5,
                "sidebar never takes more than two fifths of a small window");
        Rect r = new Rect(10, 20, 30, 40);
        check(r.contains(10, 20) && !r.contains(40, 20) && !r.contains(10, 60), "contains includes the top left only");
        check(r.inset(50, 0, 0, 0).w() == 0, "inset never goes negative");
    }

    private static void scroll() {
        ScrollState s = new ScrollState();
        s.setSizes(100, 200);
        check(!s.isScrollable() && s.max() == 0, "a short list does not scroll");
        check(s.thumbHeight(50) == 50, "thumb fills the track when nothing scrolls");
        s.scrollBy(30);
        check(s.offset() == 0, "cannot scroll a short list");
        s.setSizes(1000, 200);
        check(s.isScrollable() && s.max() == 800, "tall list scrolls by the difference");
        s.scrollBy(300);
        check(s.offset() == 300, "scroll down");
        s.scrollBy(-1000);
        check(s.offset() == 0, "scroll stops at the top");
        s.scrollBy(5000);
        check(s.offset() == 800, "scroll stops at the bottom");
        s.setSizes(500, 200);
        check(s.offset() == 300, "offset is pulled back when the list shrinks");
        s.scrollTo(-5);
        check(s.offset() == 0, "scrollTo is clamped");
        s.setSizes(1000, 200);
        check(s.thumbHeight(100) == 20, "thumb is the view's share of the track");
        check(s.thumbHeight(40) == 16, "thumb has a minimum height");
        s.scrollTo(0);
        check(s.thumbTop(100) == 0, "thumb at the top");
        s.scrollTo(800);
        check(s.thumbTop(100) == 80, "thumb at the bottom");
        s.scrollToThumb(40, 100);
        check(s.offset() == 400, "dragging the thumb half way scrolls half way");
        s.scrollToThumb(500, 100);
        check(s.offset() == 800, "dragging past the end stops at the bottom");
        s.scrollToThumb(-9, 100);
        check(s.offset() == 0, "dragging past the start stops at the top");
        s.setSizes(0, 0);
        check(s.thumbHeight(10) == 10 && s.thumbTop(10) == 0, "empty list does not divide by zero");
    }

    private static void search() {
        check(SearchMatcher.matches("", "anything"), "empty query matches");
        check(SearchMatcher.matches("   ", "anything"), "blank query matches");
        check(SearchMatcher.matches(null, "anything"), "null query matches");
        check(SearchMatcher.matches("chat", "Chat History"), "word in name");
        check(SearchMatcher.matches("CHAT", "chat history"), "case does not matter");
        check(SearchMatcher.matches("hist chat", "Chat History"), "words in any order");
        check(SearchMatcher.matches("hidden", "Save Hidden Messages", "Saves messages hidden by other mods"), "word in the name");
        check(SearchMatcher.matches("mods", "Save Hidden Messages", "Saves messages hidden by other mods"), "word in the description");
        check(!SearchMatcher.matches("zealot", "Chat History", "Keeps chat"), "missing word fails");
        check(!SearchMatcher.matches("chat zealot", "Chat History", "Keeps chat"), "every word is needed");
        check(SearchMatcher.matches("chat", null, "chat"), "null fields are skipped");
    }

    private static void slider() {
        check(SliderMath.toRatio(5000, 100, 20000) > 0.24 && SliderMath.toRatio(5000, 100, 20000) < 0.25, "ratio of 5000 in 100..20000");
        check(SliderMath.toRatio(5, 5, 5) == 0.0, "no range gives 0");
        check(SliderMath.toRatio(-5, 0, 10) == 0.0 && SliderMath.toRatio(50, 0, 10) == 1.0, "ratio is clamped");
        check(SliderMath.fromRatio(0, 100, 20000, 100) == 100, "left end");
        check(SliderMath.fromRatio(1, 100, 20000, 100) == 20000, "right end");
        check(SliderMath.fromRatio(0.25, 100, 20000, 100) == 5100, "a quarter snaps to the step");
        check(SliderMath.fromRatio(2, 0, 10, 1) == 10 && SliderMath.fromRatio(-2, 0, 10, 1) == 0, "ratio is clamped to the ends");
        check(SliderMath.snap(5049, 100, 20000, 100) == 5000, "snaps down");
        check(SliderMath.snap(5051, 100, 20000, 100) == 5100, "snaps up");
        check(SliderMath.snap(99999, 100, 20000, 100) == 20000, "caps at the top");
        check(SliderMath.snap(-4, 100, 20000, 100) == 100, "raises to the bottom");
        check(SliderMath.snap(7, 0, 10, 0) == 7, "a step of zero counts as one");
        check(SliderMath.snap(Long.MAX_VALUE / 2, 0, 10, 1) == 10, "huge values are capped");
        check(SliderMath.parse("5000") == 5000, "parse a number");
        check(SliderMath.parse(" 42 ") == 42, "parse trims");
        check(SliderMath.parse("-3") == -3, "parse a negative");
        check(SliderMath.parse("12a") == null, "letters are refused");
        check(SliderMath.parse("") == null, "empty is refused");
        check(SliderMath.parse("99999999999") == null, "too long is refused");
        check(SliderMath.parse("2147483648") == null, "overflow is refused");
        check(SliderMath.parse(null) == null, "null is refused");
        check(SliderMath.parse("1.5") == null, "no decimals for a whole number");
        check(SliderMath.parse("1.5", 100) == 150 && SliderMath.parse("2", 100) == 200, "decimals into hundredths");
        check(SliderMath.parse(".5", 100) == 50 && SliderMath.parse("1.", 100) == 100, "half-typed decimals");
        check(SliderMath.parse("1.005", 100) == 101 && SliderMath.parse("-0.25", 100) == -25, "rounded, and below zero");
        check(SliderMath.parse(".", 100) == null && SliderMath.parse("1.2.3", 100) == null
                && SliderMath.parse("1e5", 100) == null && SliderMath.parse("", 100) == null, "not a decimal");
        check(SliderMath.parse("999999999", 100) == null, "too large once in hundredths");
    }

    private static void hud() {
        HudLayout layout = HudLayout.create();
        layout.register("zealot", 0.02, 0.03);
        layout.register("zealot", 0.9, 0.9);
        HudLayout.Placement start = layout.get("zealot");
        check(start.x() == 0.02 && start.y() == 0.03 && start.scale() == 100, "a registered element starts at its default");
        check(layout.isDefault("zealot") && layout.saved().isEmpty(), "defaults save nothing");
        check(layout.get("nope").x() == 0 && layout.get("nope").scale() == 100, "an unknown id gives a harmless placement");

        layout.set("nope", new HudLayout.Placement(0.5, 0.5, 100));
        check(layout.saved().isEmpty(), "an unknown id is not stored");
        layout.set("zealot", new HudLayout.Placement(0.5, 0.25, 150));
        check(layout.get("zealot").x() == 0.5 && layout.get("zealot").scale() == 150, "set stores the placement");
        check(!layout.isDefault("zealot") && layout.saved().size() == 1, "a changed element is saved");
        layout.set("zealot", new HudLayout.Placement(2, -1, 999));
        check(layout.get("zealot").x() == 1.0 && layout.get("zealot").y() == 0.0 && layout.get("zealot").scale() == 300, "set keeps values valid");
        layout.set("zealot", new HudLayout.Placement(Double.NaN, 0.5, 100));
        check(layout.get("zealot").x() == 0.0, "NaN becomes zero");
        layout.reset("zealot");
        check(layout.isDefault("zealot"), "reset returns to the default");
        layout.set("zealot", new HudLayout.Placement(0.5, 0.5, 200));
        layout.resetAll();
        check(layout.isDefault("zealot") && layout.saved().isEmpty(), "reset all returns every element");

        layout.load("zealot", 0.4, 0.6, 120);
        check(layout.get("zealot").x() == 0.4 && layout.get("zealot").y() == 0.6 && layout.get("zealot").scale() == 120, "load restores a saved element");
        layout.load("zealot", Double.NaN, Double.POSITIVE_INFINITY, 7);
        check(layout.get("zealot").x() == 0.02 && layout.get("zealot").y() == 0.03 && layout.get("zealot").scale() == 20, "bad saved numbers fall back");
        layout.load("ghost", 0.4, 0.6, 120);
        check(!layout.saved().containsKey("ghost"), "a saved id nobody registered is ignored");

        check(HudLayout.clampScale(100) == 100 && HudLayout.clampScale(103) == 105 && HudLayout.clampScale(102) == 100, "scale snaps to the step");
        check(HudLayout.clampScale(10) == 20 && HudLayout.clampScale(9000) == 300, "scale is kept in range");
        check(HudLayout.clampScale(20) == 20 && HudLayout.clampScale(25) == 25, "20 percent is allowed");
        check(HudLayout.stepScale(100, 1) == 105 && HudLayout.stepScale(100, -3) == 95, "a scroll steps the scale");
        check(HudLayout.stepScale(300, 1) == 300 && HudLayout.stepScale(20, -1) == 20 && HudLayout.stepScale(25, -1) == 20, "stepping stops at the ends");
        check(HudLayout.stepScale(100, 0) == 100, "no scroll no change");

        HudLayout.Placement mid = new HudLayout.Placement(0.5, 0.5, 100);
        Rect box = HudLayout.bounds(mid, 400, 200, 80, 40);
        check(box.x() == 200 && box.y() == 100 && box.w() == 80 && box.h() == 40, "bounds at 100%");
        Rect big = HudLayout.bounds(new HudLayout.Placement(0.5, 0.5, 200), 400, 200, 80, 40);
        check(big.w() == 160 && big.h() == 80, "bounds grow with the scale");
        Rect odd = HudLayout.bounds(new HudLayout.Placement(0, 0, 150), 400, 200, 81, 41);
        check(odd.w() == 122 && odd.h() == 62, "scaled size rounds up so the whole box is inside");
        Rect right = HudLayout.bounds(new HudLayout.Placement(1.0, 1.0, 100), 400, 200, 80, 40);
        check(right.x() == 320 && right.y() == 160, "an element at the far corner stays on screen");
        Rect tiny = HudLayout.bounds(mid, 50, 20, 80, 40);
        check(tiny.x() == 0 && tiny.y() == 0, "an element bigger than the screen sits at the corner");
        check(HudLayout.bounds(mid, 0, 0, 80, 40).x() == 0, "a zero-size screen does not break");

        HudLayout.Placement moved = HudLayout.placeAt(mid, 100, 50, 400, 200, 80, 40);
        check(moved.x() == 0.25 && moved.y() == 0.25 && moved.scale() == 100, "placeAt converts pixels to shares");
        HudLayout.Placement pushed = HudLayout.placeAt(mid, -30, 999, 400, 200, 80, 40);
        Rect pushedBox = HudLayout.bounds(pushed, 400, 200, 80, 40);
        check(pushedBox.x() == 0 && pushedBox.y() == 160, "placeAt keeps the element on screen");
        HudLayout.Placement back = HudLayout.placeAt(mid, 137, 61, 427, 240, 80, 40);
        Rect backBox = HudLayout.bounds(back, 427, 240, 80, 40);
        check(backBox.x() == 137 && backBox.y() == 61, "a position survives the round trip to a share");
        Rect otherSize = HudLayout.bounds(back, 854, 480, 80, 40);
        check(Math.abs(otherSize.x() - 274) <= 1 && Math.abs(otherSize.y() - 122) <= 1, "the same share lands proportionally on another screen");

        HudLayout.Placement grown = HudLayout.rescaled(new HudLayout.Placement(0.25, 0.25, 100), 200, 400, 200, 80, 40);
        Rect grownBox = HudLayout.bounds(grown, 400, 200, 80, 40);
        check(grown.scale() == 200 && grownBox.x() == 100 && grownBox.y() == 50, "rescaling keeps the top-left corner");
        HudLayout.Placement cornered = HudLayout.rescaled(new HudLayout.Placement(0.8, 0.8, 100), 300, 400, 200, 80, 40);
        Rect corneredBox = HudLayout.bounds(cornered, 400, 200, 80, 40);
        check(cornered.scale() == 300 && corneredBox.right() <= 400 && corneredBox.bottom() <= 200, "growing at the edge pushes the element back in");
        check(HudLayout.rescaled(mid, 7, 400, 200, 80, 40).scale() == 20, "rescaling keeps the scale valid");
    }

    private static boolean feed(KonamiTracker tracker, int... keys) {
        boolean done = false;
        for (int key : keys) done = tracker.accept(key);
        return done;
    }

    private static void hudColors() {
        HudLayout layout = HudLayout.create();
        layout.register("a", 0.1, 0.1);
        layout.register("b", 0.2, 0.2);
        GuiTheme themeNow = GuiTheme.current();
        check(layout.accent("a") == themeNow.accent() && layout.accent("b") == themeNow.accent(), "elements follow the theme accent");
        check(layout.isAccentDefault("a"), "no custom accent at first");
        check(layout.accent("ghost") == themeNow.accent(), "an unknown id gives the theme accent");
        check(layout.state().accents().isEmpty(), "following the theme saves nothing");
        int oldAccent = themeNow.accent();
        themeNow.setAccent(0xFF123456);
        check(layout.accent("a") == 0xFF123456 && layout.primary("a") == themeNow.secondary(), "a theme change shows at once");
        themeNow.setSecondary(0xFFABCDEF);
        check(layout.primary("a") == 0xFFABCDEF, "elements follow the theme secondary");
        themeNow.setAccent(oldAccent);
        themeNow.setSecondary(GuiTheme.DEFAULT_SECONDARY);

        layout.setAccent("a", 0xFF112233);
        check(layout.accent("a") == 0xFF112233 && !layout.isAccentDefault("a"), "set changes the accent");
        check(layout.isDefault("a"), "a color change leaves the place alone");
        check(layout.state().accents().size() == 1 && layout.state().accents().get("a") == 0xFF112233, "a changed accent is saved");
        layout.setAccent("a", 0x00ABCDEF);
        check(layout.accent("a") == 0xFFABCDEF, "an accent is made opaque");
        layout.setAccent("ghost", 0xFF000000);
        check(layout.state().accents().size() == 1 && layout.accent("ghost") == GuiTheme.current().accent(), "an unknown id is not stored");
        layout.resetAccent("a");
        check(layout.isAccentDefault("a") && layout.state().accents().isEmpty() && layout.accent("a") == themeNow.accent(), "reset follows the theme again");

        layout.setAccent("b", 0xFF0000FF);
        layout.reset("b");
        check(layout.accent("b") == 0xFF0000FF, "putting the place back keeps the color");
        layout.resetAccent("b");
        check(layout.accent("b") == GuiTheme.current().accent(), "reset accent follows the theme");
        layout.setAccent("a", 0xFF010203);
        layout.setAccent("b", 0xFF040506);
        layout.set("a", new HudLayout.Placement(0.5, 0.5, 150));
        layout.resetAll();
        check(layout.isAccentDefault("a") && layout.isAccentDefault("b") && layout.isDefault("a"), "reset all returns places and colors");

        layout.loadAccent("a", 0xFF778899);
        check(layout.accent("a") == 0xFF778899, "load restores a saved accent");
        layout.loadAccent("ghost", 0xFF778899);
        check(layout.state().accents().size() == 1, "a saved accent for an unknown id is ignored");
    }

    private static void hudLooks() {
        HudLayout layout = HudLayout.create();
        layout.register("a", 0.1, 0.1);
        layout.register("b", 0.2, 0.2);
        check(layout.align("a") == HudAlign.LEFT && !layout.background("a") && !layout.chroma("a"), "a new element has the plain look, with no background");
        check(layout.isLookDefault("a") && layout.changedLooks().isEmpty(), "the plain look saves nothing");
        check(layout.align("ghost") == HudAlign.LEFT && !layout.background("ghost") && !layout.chroma("ghost"), "an unknown id has the plain look");

        layout.setAlign("a", HudAlign.RIGHT);
        check(layout.align("a") == HudAlign.RIGHT && !layout.isLookDefault("a"), "alignment changes");
        check(layout.changedLooks().contains("a") && layout.changedLooks().size() == 1, "a changed alignment is saved");
        check(layout.isDefault("a") && layout.isAccentDefault("a"), "alignment leaves place and color alone");
        layout.setAlign("a", HudAlign.LEFT);
        check(layout.isLookDefault("a"), "alignment back to left is the plain look");
        layout.setBackground("a", true);
        check(layout.background("a") && !layout.isLookDefault("a"), "background turns on");
        layout.setChroma("a", true);
        check(layout.chroma("a"), "chroma turns on");
        layout.setAccent("b", 0xFF00FF00);
        check(layout.changedLooks().size() == 2, "a color change counts as a look change");
        layout.setAlign("ghost", HudAlign.CENTER);
        layout.setBackground("ghost", true);
        layout.setChroma("ghost", true);
        check(layout.changedLooks().size() == 2 && !layout.background("ghost") && !layout.chroma("ghost"), "an unknown id is not stored");
        layout.setAlign("a", null);
        check(layout.align("a") == HudAlign.LEFT, "a null alignment is ignored");

        layout.setAlign("a", HudAlign.CENTER);
        layout.resetLook("a");
        check(layout.isLookDefault("a") && layout.align("a") == HudAlign.LEFT && !layout.background("a") && !layout.chroma("a"), "reset look returns the plain look, background off");
        layout.setAlign("b", HudAlign.CENTER);
        layout.set("b", new HudLayout.Placement(0.5, 0.5, 150));
        layout.reset("b");
        check(layout.align("b") == HudAlign.CENTER && layout.accent("b") == 0xFF00FF00, "putting the place back keeps the look");
        layout.set("b", new HudLayout.Placement(0.5, 0.5, 150));
        layout.resetLook("b");
        check(layout.accent("b") == GuiTheme.current().accent() && layout.align("b") == HudAlign.LEFT, "reset look includes the color");
        check(!layout.isDefault("b"), "reset look leaves the place alone");
        layout.reset("b");

        layout.setBackground("a", true);
        layout.setChroma("b", true);
        layout.resetAll();
        check(!layout.background("a"), "reset all turns the background off");
        check(layout.changedLooks().isEmpty() && layout.isDefault("b"), "reset all returns places and looks");

        layout.loadLook("a", HudAlign.CENTER, true, true);
        check(layout.align("a") == HudAlign.CENTER && layout.background("a") && layout.chroma("a"), "load restores a saved look");
        layout.loadLook("b", null, null, true);
        check(layout.align("b") == HudAlign.LEFT && !layout.background("b") && layout.chroma("b"), "a part that was not saved keeps its built-in value");
        layout.loadLook("ghost", HudAlign.RIGHT, false, true);
        check(layout.changedLooks().size() == 2, "a saved look for an unknown id is ignored");

        layout.resetAll();
        check(!layout.chromaSecondary("a") && !layout.chromaSecondary("ghost"), "secondary chroma starts off");
        layout.setChromaSecondary("a", true);
        check(layout.chromaSecondary("a") && !layout.chroma("a") && !layout.isLookDefault("a"), "secondary chroma is its own switch and counts as a look change");
        layout.setChromaSecondary("ghost", true);
        check(!layout.chromaSecondary("ghost") && layout.changedLooks().size() == 1, "an unknown id has no secondary chroma");
        layout.resetLook("a");
        check(!layout.chromaSecondary("a") && layout.isLookDefault("a"), "reset look turns secondary chroma off");
        layout.loadLook("a", null, null, null, true);
        check(layout.chromaSecondary("a") && !layout.chroma("a"), "load restores secondary chroma on its own");
        layout.loadLook("a", null, null, true, null);
        check(layout.chromaSecondary("a") && layout.chroma("a"), "a part that was not saved keeps secondary chroma");
        layout.resetAll();
        check(!layout.chromaSecondary("a"), "reset all turns secondary chroma off");

        check(layout.width("a") == 0 && layout.height("a") == 0 && layout.isSizeDefault("a"), "a new element has no size of its own");
        layout.setSize("a", 180, 0);
        check(layout.width("a") == 180 && layout.height("a") == 0 && !layout.isSizeDefault("a"), "a width is stored on its own");
        check(!layout.isDefault("a") && layout.saved().containsKey("a"), "a size change is saved even with the place unchanged");
        layout.setSize("a", 180, 14);
        check(layout.height("a") == 14 && layout.width("a") == 180, "a height is stored beside the width");
        layout.setSize("a", -5, 99999);
        check(layout.width("a") == 0 && layout.height("a") == HudLayout.MAX_SIZE, "sizes are kept in range");
        layout.setSize("a", 0, 0);
        check(layout.isSizeDefault("a") && layout.isDefault("a") && layout.saved().isEmpty(), "no size on either side is the plain size");
        layout.setSize("ghost", 100, 100);
        check(layout.width("ghost") == 0 && layout.saved().isEmpty(), "an unknown id has no size");
        layout.setSize("a", 150, 0);
        layout.reset("a");
        check(layout.width("a") == 0 && layout.isDefault("a"), "putting the place back also puts the size back");
        layout.setSize("b", 0, 20);
        layout.set("b", new HudLayout.Placement(0.5, 0.5, 150));
        layout.resetAll();
        check(layout.height("b") == 0 && layout.isDefault("b"), "reset all puts every size back");
        layout.loadSize("a", 200, 12);
        check(layout.width("a") == 200 && layout.height("a") == 12, "load restores a saved size");
        layout.loadSize("ghost", 200, 12);
        check(layout.saved().size() == 1, "a saved size for an unknown id is ignored");
        layout.resetAll();

        //Primary color
        HudLayout colors = HudLayout.create();
        colors.register("p", 0.1, 0.1);
        check(colors.primary("p") == GuiTheme.current().secondary() && colors.primary("ghost") == GuiTheme.current().secondary(), "primary follows the theme secondary");
        check(colors.isLookDefault("p") && colors.changedLooks().isEmpty(), "white primary saves nothing");
        colors.setPrimary("p", 0x00AA5500);
        check(colors.primary("p") == 0xFFAA5500 && !colors.isLookDefault("p"), "primary is changed and made opaque");
        check(colors.accent("p") == GuiTheme.current().accent(), "primary leaves the accent alone");
        check(colors.changedLooks().contains("p") && colors.isDefault("p"), "a changed primary is saved, the place is not");
        colors.setPrimary("ghost", 0xFF000000);
        check(colors.primary("ghost") == GuiTheme.current().secondary() && colors.changedLooks().size() == 1, "an unknown id has no primary stored");
        colors.setAccent("p", 0xFF445566);
        colors.resetLook("p");
        check(colors.primary("p") == GuiTheme.current().secondary() && colors.accent("p") == GuiTheme.current().accent() && colors.isLookDefault("p"), "reset look returns both colors");
        colors.setPrimary("p", 0xFF010203);
        colors.resetAll();
        check(colors.primary("p") == GuiTheme.current().secondary(), "reset all returns the primary");
        colors.loadPrimary("p", 0xFF778899);
        colors.loadPrimary("ghost", 0xFF778899);
        check(colors.primary("p") == 0xFF778899 && colors.changedLooks().size() == 1, "load restores a saved primary and ignores unknown ids");
        colors.resetPrimary("p");
        check(colors.isLookDefault("p"), "resetting the primary is the plain look");

        check(HudAlign.LEFT.next() == HudAlign.CENTER && HudAlign.CENTER.next() == HudAlign.RIGHT && HudAlign.RIGHT.next() == HudAlign.LEFT, "alignment goes round");
        check(HudAlign.fromId("center") == HudAlign.CENTER && HudAlign.fromId("nope") == null && HudAlign.fromId(null) == null, "alignment by saved name");
        check(HudAlign.LEFT.offset(100, 40) == 0 && HudAlign.CENTER.offset(100, 40) == 30 && HudAlign.RIGHT.offset(100, 40) == 60, "line offsets");
        check(HudAlign.CENTER.offset(100, 41) == 29, "the middle rounds down");
        check(HudAlign.RIGHT.offset(30, 40) == 0 && HudAlign.CENTER.offset(30, 40) == 0, "a line wider than the area starts at the edge");

        check(ChromaMath.color(0, 0) == new Hsv(0f, ChromaMath.SATURATION, 1f).toRgb(), "chroma starts at red");
        check(ChromaMath.color(0, 0) == ChromaMath.color(ChromaMath.PERIOD_MS, 0), "chroma repeats every period");
        check(ChromaMath.color(0, 0) == ChromaMath.color(ChromaMath.PERIOD_MS * 7, 0), "chroma repeats after many periods");
        check(ChromaMath.color(0, 0) != ChromaMath.color(ChromaMath.PERIOD_MS / 3, 0), "chroma moves with time");
        check(ChromaMath.color(1000, 0) != ChromaMath.color(1000, 5), "characters get different colors");
        check(ChromaMath.color(1000, 3, 200) == ChromaMath.color(2000, 3, 100), "a rainbow with its own speed");
        check(ChromaMath.gradient(0x102030, 0xFFFFFF, 0, 0, 100) == 0xFF102030, "a gradient starts with the first color");
        check(ChromaMath.gradient(0x102030, 0xFFEEDD, 2000, 0, 100) == 0xFFFFEEDD, "and reaches the second halfway");
        check(ChromaMath.gradient(0x102030, 0xFFEEDD, 4000, 0, 100) == 0xFF102030, "and comes back");
        check(ChromaMath.gradient(0x102030, 0xFFEEDD, 1000, 0, 200) == 0xFFFFEEDD, "a gradient twice as fast");
        check(ChromaMath.gradient(0, 0xFFFFFF, 500, 0, 100) != ChromaMath.gradient(0, 0xFFFFFF, 500, 1, 100), "its letters differ");
        check(ChromaMath.gradient(0x4300FF, 0x4300FF, 1234, 1, 70) == 0xFF4300FF, "one color stays still");
        check(ChromaMath.color(1000, 3) == ChromaMath.color(1000 - (long) (ChromaMath.PERIOD_MS * 3 * ChromaMath.STEP), 0), "later characters are the same wave, behind");
        check((ChromaMath.color(123456789L, 42) >>> 24) == 0xFF, "chroma is opaque");
        check(ChromaMath.color(-500, 2) == ChromaMath.color(ChromaMath.PERIOD_MS - 500, 2), "negative time wraps");

        GuiTheme theme = GuiTheme.current();
        check(theme.chromaSpeed().getValue() == 100, "chroma speed starts at normal");
        theme.chromaSpeed().setValue(200);
        long start = 10_000L;
        int atStart = ChromaMath.color(start, 0);
        check(atStart == ChromaMath.color(start, 0), "the same moment gives the same color");
        long later = start + 500L;
        long expected = start + 1000L;
        check(ChromaMath.color(later, 0) == new Hsv((expected % ChromaMath.PERIOD_MS) / (float) ChromaMath.PERIOD_MS, ChromaMath.SATURATION, 1f).toRgb(), "double speed moves twice as far");
        int before = ChromaMath.color(20_000L, 3);
        theme.chromaSpeed().setValue(50);
        check(ChromaMath.color(20_000L, 3) == before, "changing the speed does not make the colors jump");
        long half = 20_000L + 1000L;
        //The rainbow clock stood at 30000 when the speed changed, and now runs at half speed
        long scaled = 30_000L + 500L;
        check(ChromaMath.color(half, 0) == new Hsv((scaled % ChromaMath.PERIOD_MS) / (float) ChromaMath.PERIOD_MS, ChromaMath.SATURATION, 1f).toRgb(), "half speed runs the clock slower");
        theme.chromaSpeed().setValue(100);
        ChromaMath.color(30_000L, 0);
        Map<String, String> chromaSaved = new LinkedHashMap<>();
        theme.chromaSpeed().setValue(150);
        chromaSaved.putAll(theme.toMap());
        check("150".equals(chromaSaved.get("chroma_speed")), "chroma speed is saved");
        GuiTheme chromaLoaded = GuiTheme.current();
        chromaLoaded.load(chromaSaved);
        check(chromaLoaded.chromaSpeed().getValue() == 150, "chroma speed loads back");
        theme.chromaSpeed().setValue(5);
        check(theme.chromaSpeed().getValue() == 25, "chroma speed has a slowest value");
        theme.chromaSpeed().setValue(900);
        check(theme.chromaSpeed().getValue() == 400, "chroma speed has a fastest value");
        theme.resetAll();
        check(theme.chromaSpeed().getValue() == 100 && theme.toMap().isEmpty(), "reset all restores the chroma speed");
        ChromaMath.color(40_000L, 0);
        check(ChromaMath.color(50_000L, 0) == ChromaMath.color(50_000L + ChromaMath.PERIOD_MS, 0), "back at normal speed the rainbow repeats every period");

        check(TextContrast.onColor(0xFFFFFFFF) == 0xFF000000, "white text would vanish on white, so black");
        check(TextContrast.onColor(0xFFFFFF55) == 0xFF000000 && TextContrast.onColor(0xFFFFAA00) == 0xFF000000, "yellow and orange get black text");
        check(TextContrast.onColor(0xFF4048CF) == 0xFFFFFFFF && TextContrast.onColor(0xFFAA0000) == 0xFFFFFFFF, "the default blue and a dark red get white text");
        check(TextContrast.onColor(0xFF000000) == 0xFFFFFFFF && TextContrast.onColor(0xFFFF0000) == 0xFFFFFFFF, "black and pure red get white text");
        check(TextContrast.onColor(0x00FFFFFF) == 0xFF000000, "the alpha is ignored");
        check(TextContrast.brightness(0xFFFFFFFF) == 255 && TextContrast.brightness(0xFF000000) == 0, "brightness runs from 0 to 255");
    }

    private static void editorGeometry() {
        Rect element = new Rect(100, 50, 80, 40);
        Rect right = EditorGeometry.swatch(element, 400, 10, 4);
        check(right.x() == 184 && right.y() == 50 && right.w() == 10 && right.h() == 10, "the square goes right of the element");
        Rect left = EditorGeometry.swatch(new Rect(330, 50, 60, 40), 400, 10, 4);
        check(left.x() == 316 && left.y() == 50, "with no room on the right it goes left");
        Rect inside = EditorGeometry.swatch(new Rect(0, 20, 400, 40), 400, 10, 4);
        check(inside.x() == 388 && inside.y() == 22, "with no room either side it goes inside the corner");
        check(EditorGeometry.swatch(new Rect(100, -5, 80, 40), 400, 10, 4).y() == 0, "the square stays on the screen at the top");
        Rect exact = EditorGeometry.swatch(new Rect(100, 50, 286, 40), 400, 10, 4);
        check(exact.x() == 390, "a square that just fits stays on the right");

        Rect anchor = new Rect(184, 50, 10, 10);
        Rect panel = EditorGeometry.panel(anchor, 156, 117, 400, 300);
        check(panel.x() == 198 && panel.y() == 50 && panel.w() == 156 && panel.h() == 117, "the panel opens right of its square");
        Rect flipped = EditorGeometry.panel(new Rect(300, 50, 10, 10), 156, 117, 400, 300);
        check(flipped.x() == 140, "with no room on the right the panel opens on the left");
        Rect low = EditorGeometry.panel(anchor, 156, 117, 400, 120);
        check(low.y() == 3 && low.bottom() == 120, "the panel is moved up to fit");
        Rect tight = EditorGeometry.panel(new Rect(5, 5, 10, 10), 156, 117, 100, 100);
        check(tight.x() == 0 && tight.y() == 0, "a screen smaller than the panel gives the top-left");
    }

    private static void editorButtons() {
        List<Rect> wide = EditorGeometry.buttons(5, 86, 18, 8, 14, 640, 360);
        check(wide.stream().allMatch(button -> button.y() == 328 && button.w() == 86 && button.h() == 18), "five buttons share one row on a wide screen");
        check(wide.get(0).x() == 640 - wide.get(4).right(), "the row is centered");
        check(wide.get(1).x() - wide.get(0).right() == 8, "the gap is between the buttons");
        check(EditorGeometry.buttons(5, 86, 18, 8, 14, 480, 270).get(4).y() == 238, "they still fit in one row at 480");
        List<Rect> narrow = EditorGeometry.buttons(5, 86, 18, 8, 14, 320, 240);
        check(narrow.get(2).y() == 182 && narrow.get(3).y() == 208, "a narrow screen gets a second row, the last one at the bottom");
        check(narrow.stream().allMatch(button -> button.x() >= 0 && button.right() <= 320), "every button stays on a narrow screen");
        check(narrow.get(3).x() == 320 - narrow.get(4).right(), "a shorter last row is centered too");
    }

    //What the editor's Cancel does
    private static void cancelling() {
        HudLayout layout = HudLayout.create();
        layout.register("a", 0.1, 0.1);
        layout.register("b", 0.2, 0.2);
        layout.set("a", new HudLayout.Placement(0.4, 0.4, 150));
        layout.setAccent("a", 0xFF112233);
        layout.setSize("a", 120, 0);
        HudLayout.State before = layout.state();
        check(layout.state().equals(before), "nothing changed, so there is nothing to cancel");
        layout.set("a", new HudLayout.Placement(0.9, 0.1, 50));
        check(!layout.state().equals(before), "a move is a change");
        layout.setSize("a", 200, 30);
        layout.setAccent("a", 0xFFFFFFFF);
        layout.setPrimary("b", 0xFF445566);
        layout.setAccent("b", 0xFF778899);
        layout.setSize("b", 80, 0);
        layout.setAlign("b", HudAlign.RIGHT);
        layout.setBackground("b", true);
        layout.setChroma("a", true);
        layout.setChromaSecondary("a", true);
        layout.restore(before);
        check(layout.state().equals(before), "cancel puts all of it back");
        check(layout.get("a").equals(new HudLayout.Placement(0.4, 0.4, 150)) && layout.width("a") == 120 && layout.height("a") == 0
                && layout.accent("a") == 0xFF112233, "to how it was, not to the built-in look");
        check(layout.isDefault("b") && layout.isLookDefault("b") && layout.isAccentDefault("b") && layout.isPrimaryDefault("b"),
                "an element that was never changed is plain again");
        layout.resetAll();
        layout.restore(before);
        check(layout.state().equals(before), "a reset can be cancelled, and cancel works twice");
        layout.setSize("a", 120, 0);
        check(layout.state().equals(before), "a change that was undone by hand is none");
    }

    private static void editorOptions() {
        EditorOptions options = new EditorOptions();
        check(!options.showAll() && options.showTips() && options.island() == null, "it starts with what is on, the tips and every island");
        check(options.shows(true, null) && options.shows(true, "The End"), "an element that is on shows");
        check(!options.shows(false, null) && !options.shows(false, "The End"), "one that is off does not");
        options.setShowAll(true);
        check(options.shows(false, "The End"), "Show All shows one that is off");
        List<String> islands = Arrays.asList(null, "The End", "The End", "Garden", null);
        options.nextIsland(islands);
        check("The End".equals(options.island()), "the first island comes after all of them");
        check(options.shows(true, "The End") && !options.shows(true, "Garden"), "only that island's elements show");
        check(options.shows(true, null), "an element of no island shows on each of them");
        options.setShowAll(false);
        check(!options.shows(false, "The End"), "an island does not show what is off");
        options.nextIsland(islands);
        check("Garden".equals(options.island()), "an island with two elements comes once");
        options.nextIsland(islands);
        check(options.island() == null, "after the last island come all of them");
        options.nextIsland(Arrays.asList(null, null));
        check(options.island() == null, "with no islands there is nothing to go to");
    }

    private static void konami() {
        int up = KonamiTracker.KEY_UP, down = KonamiTracker.KEY_DOWN, left = KonamiTracker.KEY_LEFT;
        int right = KonamiTracker.KEY_RIGHT, b = KonamiTracker.KEY_B, a = KonamiTracker.KEY_A;
        check(feed(new KonamiTracker(), up, up, down, down, left, right, left, right, b, a), "the Konami Code completes");
        KonamiTracker tracker = new KonamiTracker();
        check(!feed(tracker, up, up, down, down, left, right, left, right, b), "nine keys are not enough");
        check(tracker.accept(a), "the last key completes it");
        check(!feed(tracker, up, up, down, down, left, right, left, right, b), "it starts over after completing");
        check(tracker.accept(a), "and can be entered again");
        check(!feed(new KonamiTracker(), up, up, down, down, left, right, left, left, b, a), "a wrong key breaks it");
        check(!feed(new KonamiTracker(), down, down, up, up, left, right, left, right, b, a), "the order matters");
        check(feed(new KonamiTracker(), left, b, up, up, up, down, down, left, right, left, right, b, a), "stray keys before the code are fine");
        check(feed(new KonamiTracker(), up, up, down, down, left, right, left, right, b, 340, 344, a), "shift and control are ignored");
        check(feed(new KonamiTracker(), up, up, down, down, left, right, left, right, b, 280, a), "caps lock is ignored");
        KonamiTracker reset = new KonamiTracker();
        feed(reset, up, up, down, down, left);
        reset.reset();
        check(!feed(reset, right, left, right, b, a), "reset forgets the keys so far");
        check(!new KonamiTracker().accept(0), "a lone key does nothing");
    }

    private static void riskTag() {
        Rect tag = RiskTag.area(10, 60, 4, 20, 30, 9);
        check(tag.x() == 74 && tag.y() == 20 && tag.w() == 30 && tag.h() == 9, "the tag sits after the name and a gap");
        check(tag.contains(74, 20) && tag.contains(103, 28), "the tag's corners are over it");
        check(!tag.contains(73, 24) && !tag.contains(104, 24), "the gap and the space after the tag are not");
        check(!tag.contains(80, 19) && !tag.contains(80, 29), "the lines above and below are not");
        check(RiskTag.area(0, 0, 0, 0, 5, 5).x() == 0, "an empty name puts the tag at the left edge");
        check(RiskTag.TEXT.equals("[AYOR]") && RiskTag.COLOR == 0xFF0000AA, "the tag reads [AYOR] in dark blue");
        check(RiskTag.TIP.equals("Use at your own risk"), "hovering says use at your own risk");
    }

    private static void settingTexts() {
        IntSetting scale = new IntSetting("Scale", "", 100, 10, 200, 5, "x").decimal(100);
        check(scale.valueText().equals("1.00") && scale.unitText().equals("x"), "hundredths read as a decimal");
        scale.setValue(SliderMath.parse("1.5", scale.getDisplayDivisor()));
        check(scale.getValue() == 150 && scale.valueText().equals("1.50"), "and are typed as one");
        IntSetting fps = new IntSetting("FPS", "", 60, 20, 240, 10, " fps").unlimitedAtMax();
        check(fps.valueText().equals("60") && fps.unitText().equals("fps") && !fps.isUnlimited(), "a limit");
        fps.setValue(240);
        check(fps.valueText().equals("Unlimited") && fps.numberText().equals("240") && fps.isUnlimited(), "no limit at the top");
        IntSetting delay = new IntSetting("Delay", "", 25, 0, 100, 1, " ticks").showSeconds();
        check(delay.valueText().equals("25") && delay.unitText().equals("ticks (1.25s)"), "ticks and seconds");
        IntSetting offset = new IntSetting("Offset", "", -1, -250_000, -1, 1, " coins");
        check(offset.valueText().equals("-1") && !offset.isUnlimited(), "only a setting that says so is unlimited at the top");
    }

    private static void settingFlags() {
        IntSetting plain = new IntSetting("Plain", "d", 1, 0, 10, 1, "");
        check(!plain.isAyor(), "a setting is not marked at first");
        plain.markAyor();
        check(plain.isAyor(), "a setting can be marked");
        plain.reset();
        check(plain.isAyor(), "resetting the value keeps the mark");
    }

    private static void folds() {
        FoldState folds = new FoldState();
        String end = FoldState.groupKey("End");
        String golem = FoldState.subgroupKey("End", "Golem");
        check(!folds.isFolded(end) && !folds.isFolded(golem), "nothing is folded at first");
        folds.toggle(golem);
        check(folds.isFolded(golem) && !folds.isFolded(end), "a click folds a subgroup and leaves its group");
        folds.toggle(golem);
        check(!folds.isFolded(golem), "another click opens it");
        folds.toggle(end);
        check(folds.isFolded(end), "a group folds too");
        check(!FoldState.subgroupKey("End", "Golem").equals(FoldState.subgroupKey("General", "Golem")), "the same subgroup name in two groups is two keys");
        check(!FoldState.groupKey("End").equals(FoldState.subgroupKey("End", "End")), "a group and a subgroup never share a key");
        folds.collapseAll(java.util.List.of(end, golem, FoldState.groupKey("General")));
        check(folds.isFolded(end) && folds.isFolded(golem) && folds.isFolded(FoldState.groupKey("General")), "minus folds everything");
        folds.expand(golem);
        check(!folds.isFolded(golem) && folds.isFolded(end), "one can be opened without the rest");
        folds.expandAll();
        check(!folds.isFolded(end) && !folds.isFolded(golem), "plus opens everything");
        folds.toggle(golem);
        folds.toggle(end);
        FoldState restarted = new FoldState();
        restarted.toggle(FoldState.groupKey("General"));
        restarted.load(folds.saved());
        check(restarted.isFolded(end) && restarted.isFolded(golem), "what was folded is folded again after a restart");
        check(!restarted.isFolded(FoldState.groupKey("General")), "loading replaces what was folded");
        folds.expandAll();
        restarted.load(folds.saved());
        check(!restarted.isFolded(end) && !restarted.isFolded(golem), "what was opened stays open after a restart");
    }
}
