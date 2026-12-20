package com.qtutils.client.features.render;

/**
 * The decisions of the HUD FPS Limit feature that need no game code: how long a HUD picture may
 * be kept, and whether a frame draws the HUD fresh, reuses the kept picture, or skips the idea.
 */
public final class HudCacheMath {

    //What to do with the HUD in one frame
    public enum Decision {
        //Draw the HUD the normal way, with nothing kept
        BYPASS,
        //Draw the HUD fresh and keep the picture
        REFRESH,
        //Show the kept picture
        REUSE
    }

    //The lowest HUD frame rate the slider offers
    public static final int MIN_FPS = 20;
    //The slider's top value, which means no limit
    public static final int UNLIMITED_FPS = 240;
    private static final long NANOS_PER_SECOND = 1_000_000_000L;

    private HudCacheMath() {}

    /**
     * Returns how long a kept HUD picture may be shown before it is drawn again.
     *
     * @param fps the wanted HUD frame rate
     * @return nanoseconds, or 0 when there is no limit
     */
    public static long intervalNanos(int fps) {
        if (fps >= UNLIMITED_FPS) return 0L;
        int safe = Math.max(MIN_FPS, fps);
        return NANOS_PER_SECOND / safe;
    }

    /**
     * Decides what a frame does with the HUD. When frames already come slower than the limit
     * every frame would redraw the HUD anyway, so nothing is kept and the normal path is used.
     *
     * @param pictureValid   whether the kept picture holds a drawn HUD
     * @param refreshPending whether a fresh HUD was gathered but not drawn into the picture yet
     * @param now            the time of this frame in nanoseconds
     * @param lastRefresh    when the picture was last redrawn
     * @param lastFrame      when the previous frame was, or 0 if there was none
     * @param interval       the value from {@link #intervalNanos}
     * @return what to do
     */
    public static Decision decide(boolean pictureValid, boolean refreshPending, long now, long lastRefresh,
                                  long lastFrame, long interval) {
        if (interval <= 0L) return Decision.BYPASS;
        if (lastFrame != 0L && now - lastFrame >= interval) return Decision.BYPASS;
        if (!pictureValid || refreshPending || now - lastRefresh >= interval) return Decision.REFRESH;
        return Decision.REUSE;
    }

    /**
     * Works out how far the kept picture's texture coordinates reach, so each texel lands on the
     * screen pixel it was drawn for even when the scaled GUI width is not a whole number of
     * pixels.
     *
     * @param guiSize     the scaled GUI size, rounded up
     * @param guiScale    the GUI scale
     * @param textureSize the size of the picture in pixels
     * @return how much of the texture the GUI area spans; 1 when they match exactly
     */
    public static float textureSpan(int guiSize, int guiScale, int textureSize) {
        if (textureSize <= 0) return 1f;
        return guiSize * (float) guiScale / textureSize;
    }
}
