package com.qtutils.client.features.render;

import com.qtutils.client.features.render.HudCacheMath.Decision;

/**
 * Checks the HUD FPS Limit decisions. Run with harness/hud-cache-test.sh.
 */
public final class HudCacheMathTest {

    private static final long MS = 1_000_000L;
    private static int checks;
    private static int failed;

    public static void main(String[] args) {
        intervals();
        decisions();
        span();
        System.out.println(checks + " checks, " + failed + " failed");
        if (failed > 0) System.exit(1);
    }

    private static void intervals() {
        check(HudCacheMath.intervalNanos(60) == 1_000_000_000L / 60, "60 fps interval");
        check(HudCacheMath.intervalNanos(20) == 50 * MS, "20 fps is 50 ms");
        check(HudCacheMath.intervalNanos(1) == 50 * MS, "below the lowest value uses the lowest");
        check(HudCacheMath.intervalNanos(-5) == 50 * MS, "a negative value uses the lowest");
        check(HudCacheMath.intervalNanos(HudCacheMath.UNLIMITED_FPS) == 0L, "the top value is no limit");
        check(HudCacheMath.intervalNanos(HudCacheMath.UNLIMITED_FPS + 100) == 0L, "above the top value is no limit");
    }

    private static void decisions() {
        long interval = 16 * MS;
        long now = 1_000 * MS;
        check(HudCacheMath.decide(true, false, now, now - 5 * MS, now - 3 * MS, 0L) == Decision.BYPASS,
                "no limit means the normal path");
        check(HudCacheMath.decide(false, false, now, now - 5 * MS, now - 3 * MS, interval) == Decision.REFRESH,
                "no picture yet means draw one");
        check(HudCacheMath.decide(true, false, now, now - 5 * MS, now - 3 * MS, interval) == Decision.REUSE,
                "a young picture is reused");
        check(HudCacheMath.decide(true, false, now, now - 16 * MS, now - 3 * MS, interval) == Decision.REFRESH,
                "an old picture is redrawn");
        check(HudCacheMath.decide(true, false, now, now - 40 * MS, now - 3 * MS, interval) == Decision.REFRESH,
                "a very old picture is redrawn");
        check(HudCacheMath.decide(true, true, now, now - 1 * MS, now - 3 * MS, interval) == Decision.REFRESH,
                "an undrawn refresh is repeated");
        check(HudCacheMath.decide(true, false, now, now - 5 * MS, now - 20 * MS, interval) == Decision.BYPASS,
                "frames slower than the limit use the normal path");
        check(HudCacheMath.decide(true, false, now, now - 5 * MS, now - 16 * MS, interval) == Decision.BYPASS,
                "a frame exactly as long as the interval uses the normal path");
        check(HudCacheMath.decide(false, false, now, 0L, 0L, interval) == Decision.REFRESH,
                "the first frame draws a picture");
    }

    private static void span() {
        check(near(HudCacheMath.textureSpan(640, 3, 1920), 1f), "an exact fit spans the whole texture");
        check(near(HudCacheMath.textureSpan(854, 3, 2560), 2562f / 2560f), "a rounded-up GUI width reaches past the edge");
        check(near(HudCacheMath.textureSpan(100, 2, 0), 1f), "an empty texture gives 1");
    }

    private static boolean near(float a, float b) {
        return Math.abs(a - b) < 0.00001f;
    }

    private static void check(boolean ok, String what) {
        checks++;
        if (!ok) {
            failed++;
            System.out.println("FAIL: " + what);
        }
    }
}
