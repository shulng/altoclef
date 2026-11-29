package adris.altoclef.util;

/**
 * 26.3 removed net.minecraft.util.FastColor. Local stand-in for the
 * ARGB32 color helpers altoclef used.
 */
public final class FastColor {
    private FastColor() {
    }

    public static final class ARGB32 {
        public static int getArgb(int alpha, int red, int green, int blue) {
            return (alpha & 0xFF) << 24 | (red & 0xFF) << 16 | (green & 0xFF) << 8 | (blue & 0xFF);
        }

        public static int getAlpha(int argb) {
            return (argb >> 24) & 0xFF;
        }

        public static int getRed(int argb) {
            return (argb >> 16) & 0xFF;
        }

        public static int getGreen(int argb) {
            return (argb >> 8) & 0xFF;
        }

        public static int getBlue(int argb) {
            return argb & 0xFF;
        }

        public static int color(int red, int green, int blue) {
            return 0xFF000000 | ((red & 0xFF) << 16) | ((green & 0xFF) << 8) | (blue & 0xFF);
        }
    }
}
