package com.lumina.bridge.screen;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/** Cuts the picture of one block out of the sheet that all of them are on, where the game keeps it only on the graphics card. */
public final class Sheet {
    private static final int SIDE = 16;

    /** What is asked of the card. */
    public interface Gl {
        /** Width and height. */
        int[] size(int texture);

        /** Red, green, blue and alpha, a byte each. */
        void read(int texture, int x, int y, int width, int height, ByteBuffer to);
    }

    private Sheet() {
    }

    /** @param at u, v of one corner, and of the other; 16 by 16 pixels, ARGB */
    public static int[] cut(float[] at, int texture, Gl gl) {
        int[] size = gl.size(texture);
        int x = Math.round(at[0] * size[0]), y = Math.round(at[1] * size[1]), width = Math.max(1, Math.round(at[2] * size[0]) - x), height = Math.max(1, Math.round(at[3] * size[1]) - y);
        ByteBuffer bytes = ByteBuffer.allocateDirect(width * height * 4).order(ByteOrder.LITTLE_ENDIAN);
        gl.read(texture, x, y, width, height, bytes);
        int[] out = new int[SIDE * SIDE];
        for (int i = 0; i < out.length; i++) {
            int from = (i / SIDE * height / SIDE * width + i % SIDE * width / SIDE) * 4;
            out[i] = (bytes.get(from + 3) & 255) << 24 | (bytes.get(from) & 255) << 16 | (bytes.get(from + 1) & 255) << 8 | bytes.get(from + 2) & 255;
        }
        return out;
    }
}
