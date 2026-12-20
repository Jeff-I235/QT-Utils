package com.qtutils.client.features.render;

/**
 * Checks the Custom Hand decisions that need no game code. Run with harness/hand-test.sh.
 */
public final class HandMathTest {

    private static int checks;
    private static int failed;

    public static void main(String[] args) {
        swing();
        applies();
        block();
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

    private static void swing() {
        check(HandMath.swingDuration(6, 100) == 6, "normal speed keeps the length");
        check(HandMath.swingDuration(6, 200) == 6, "faster speeds keep the tick length");
        check(HandMath.swingDuration(6, 300) == 6, "the fastest speed keeps the tick length");
        check(HandMath.swingDuration(6, 50) == 12, "half speed doubles it");
        check(HandMath.swingDuration(6, 80) == 8, "a mild slowdown is felt");
        check(HandMath.swingDuration(6, 10) == 60, "a tenth of the speed");
        check(HandMath.swingDuration(6, 1) == 60, "speed has a floor");
        check(HandMath.swingDuration(6, -50) == 60, "a negative speed uses the floor");
        check(HandMath.swingDuration(9, 100) == 9, "other lengths stay as they are at normal speed");
        check(HandMath.swingDuration(0, 50) == 1, "a zero length still gives one tick");
        check(near(HandMath.progressScale(6, 6, 100), 1f), "normal speed does not scale");
        check(near(HandMath.progressScale(6, 6, 200), 2f), "twice as fast runs the picture twice as fast");
        check(near(HandMath.progressScale(6, 6, 300), 3f), "three times as fast");
        check(near(HandMath.progressScale(6, 6, 10000), 3f), "speed is capped");
        check(near(HandMath.progressScale(6, 8, 80), 8 * 0.8f / 6f), "rounded slow ticks are corrected");
        check(near(HandMath.progressScale(0, 6, 200), 1f), "no vanilla length means no scaling");
        check(near(HandMath.swingProgress(0.25f, 2f), 0.5f), "progress is scaled");
        check(near(HandMath.swingProgress(0.8f, 2f), 1f), "a finished swing stays at the end");
        check(near(HandMath.swingProgress(-0.1f, 2f), 0f), "progress never goes below zero");
        check(near(HandMath.scaleFactor(100), 1f), "normal hand size");
        check(near(HandMath.scaleFactor(10), 0.1f), "smallest hand size");
        check(near(HandMath.scaleFactor(200), 2f), "largest hand size");
        check(near(HandMath.scaleFactor(5000), 2f), "hand size is capped");
        check(near(HandMath.scaleFactor(0), 0.1f), "hand size has a floor");
    }

    private static boolean near(float a, float b) {
        return Math.abs(a - b) < 0.0001f;
    }

    private static void applies() {
        check(HandMath.appliesTo(false, true, true, true), "empty main hand, no condition");
        check(!HandMath.appliesTo(true, true, true, true), "empty hand with only-with-item");
        check(HandMath.appliesTo(true, false, true, true), "item in hand with only-with-item");
        check(HandMath.appliesTo(false, false, false, true), "off hand included");
        check(!HandMath.appliesTo(false, false, false, false), "off hand left out");
        check(HandMath.appliesTo(false, false, true, false), "main hand always counts");
        check(!HandMath.appliesTo(true, true, false, true), "empty off hand with only-with-item");
        check(HandMath.side(true) == 1f && HandMath.side(false) == -1f, "arm sides");
    }

    private static void block() {
        check(HandMath.blockHit(true, true, true, true, false, false), "sword, use key, nothing else");
        check(!HandMath.blockHit(false, true, true, true, false, false), "off when not enabled");
        check(!HandMath.blockHit(true, false, true, true, false, false), "off hand never blocks");
        check(!HandMath.blockHit(true, true, false, true, false, false), "needs a sword");
        check(!HandMath.blockHit(true, true, true, false, false, false), "needs the use key");
        check(!HandMath.blockHit(true, true, true, true, true, false), "not while using an item");
        check(!HandMath.blockHit(true, true, true, true, false, true), "not in a menu");
    }
}
