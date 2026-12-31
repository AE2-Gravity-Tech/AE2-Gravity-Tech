package com.lumina.bridge.screen;

import com.lumina.bridge.key.Key;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * What our open screen drew in its last frame that is in no slot, and where: a recipe viewer asks here what is under the mouse, so that its keys work there
 * as on a slot. Drawing a thing is enough to be in it.
 */
public final class Hovers {
    /** In the window's own units. */
    public record Hit(Key key, int left, int top, int width, int height) {
    }

    /** A screen that is closed draws nothing any more. */
    private static final long LASTS = 500_000_000L;
    private static final List<Hit> HITS = new ArrayList<>();
    private static long drawn;
    private static double left, top;
    /** Keys are letters just now. */
    public static boolean typing;

    private Hovers() {
    }

    /** A new frame, whose places are from there. */
    static void begin(double fromLeft, double fromTop) {
        HITS.clear();
        drawn = System.nanoTime();
        from(fromLeft, fromTop);
    }

    /** What comes after it is placed from there. */
    public static void from(double fromLeft, double fromTop) {
        left = fromLeft;
        top = fromTop;
    }

    /** By whatever draws it. */
    public static void add(Key key, double x, double y, double size) {
        if (HITS.size() < 4096)
            HITS.add(new Hit(key, (int) (left + x), (int) (top + y), (int) Math.ceil(size), (int) Math.ceil(size)));
    }

    /** The one on top; null for none. */
    public static @Nullable Hit at(double x, double y) {
        if (typing || System.nanoTime() - drawn > LASTS)
            return null;
        for (int i = HITS.size() - 1; i >= 0; i--) {
            Hit hit = HITS.get(i);
            if (x >= hit.left && x < hit.left + hit.width && y >= hit.top && y < hit.top + hit.height)
                return hit;
        }
        return null;
    }
}
