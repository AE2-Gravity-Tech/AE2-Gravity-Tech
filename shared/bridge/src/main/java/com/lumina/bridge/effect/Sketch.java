package com.lumina.bridge.effect;

import java.util.Arrays;

/** What does not move, worked out once and drawn every frame. */
public final class Sketch implements Brush {
    private static final int FLOATS = 8, WHOLE = 4;
    private float[] floats = new float[FLOATS * 1024];
    private int[] whole = new int[WHOLE * 1024];
    private int corners;

    @Override
    public void corner(float x, float y, float z, int rgb, int alpha, float u, float v, int mode, int value, float nx, float ny, float nz) {
        int f = corners * FLOATS, w = corners * WHOLE;
        if (f == floats.length) {
            floats = Arrays.copyOf(floats, f * 2);
            whole = Arrays.copyOf(whole, w * 2);
        }
        floats[f] = x;
        floats[f + 1] = y;
        floats[f + 2] = z;
        floats[f + 3] = u;
        floats[f + 4] = v;
        floats[f + 5] = nx;
        floats[f + 6] = ny;
        floats[f + 7] = nz;
        whole[w] = rgb;
        whole[w + 1] = alpha;
        whole[w + 2] = mode;
        whole[w + 3] = value;
        corners++;
    }

    public void draw(Brush to) {
        for (int i = 0; i < corners; i++) {
            int f = i * FLOATS, w = i * WHOLE;
            to.corner(floats[f], floats[f + 1], floats[f + 2], whole[w], whole[w + 1], floats[f + 3], floats[f + 4], whole[w + 2], whole[w + 3],
                    floats[f + 5], floats[f + 6], floats[f + 7]);
        }
    }
}
