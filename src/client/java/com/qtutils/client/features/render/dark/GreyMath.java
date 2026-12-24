package com.qtutils.client.features.render.dark;

/**
 * The color math of Dark Mode. Colors are ARGB, and brightness runs from 0 to 255.
 */
public final class GreyMath {

    private static final int WHITE = 255;
    //How bright each color looks to the eye, in thousandths (Rec. 601)
    private static final int RED_WEIGHT = 299;
    private static final int GREEN_WEIGHT = 587;
    private static final int BLUE_WEIGHT = 114;

    /**
     * Averages the brightness of the pixels it is given. A see-through pixel counts for less, and an
     * invisible one for nothing.
     */
    public static final class Average {
        private long sum;
        private long weight;

        //Counts one pixel
        public void add(int argb) {
            int alpha = argb >>> 24;
            sum += (long) brightness(argb) * alpha;
            weight += alpha;
        }

        //The average so far, or 0 without a visible pixel
        public int get() {
            return weight == 0 ? 0 : (int) Math.round((double) sum / weight);
        }
    }

    private GreyMath() {
    }

    //How bright a color looks
    public static int brightness(int argb) {
        int red = argb >> 16 & 0xFF;
        int green = argb >> 8 & 0xFF;
        int blue = argb & 0xFF;
        return (red * RED_WEIGHT + green * GREEN_WEIGHT + blue * BLUE_WEIGHT + 500) / 1000;
    }

    //The same color without its hue; it stays as see-through as it was
    public static int grey(int argb) {
        int level = brightness(argb);
        return argb & 0xFF000000 | level << 16 | level << 8 | level;
    }

    /**
     * Returns the color to multiply a texture with so its average brightness comes down to a level.
     * A texture that is already darker is left alone.
     *
     * @param average the texture's average brightness
     * @param target  the brightness wanted
     * @return an opaque grey
     */
    public static int shade(int average, int target) {
        int level = average <= target ? WHITE : Math.round((float) WHITE * target / average);
        return 0xFF000000 | level << 16 | level << 8 | level;
    }

    //A percentage as a brightness
    public static int fromPercent(int percent) {
        return Math.round(WHITE * percent / 100F);
    }

    /**
     * Moves a texture coordinate from one place in the atlas to the same spot in another.
     *
     * @param value    the coordinate
     * @param fromLow  where the first texture starts
     * @param fromHigh where the first texture ends
     * @param toLow    where the second texture starts
     * @param toHigh   where the second texture ends
     * @return the moved coordinate
     */
    public static float move(float value, float fromLow, float fromHigh, float toLow, float toHigh) {
        return toLow + (value - fromLow) / (fromHigh - fromLow) * (toHigh - toLow);
    }
}
