package adris.altoclef.util;

/**
 * Minecraft 26.3 removed net.minecraft.util.Tuple. Local stand-in with the
 * same constructor/accessor shape as the old class.
 */
public record Tuple<A, B>(A a, B b) {
    public A getA() {
        return a;
    }

    public B getB() {
        return b;
    }
}
