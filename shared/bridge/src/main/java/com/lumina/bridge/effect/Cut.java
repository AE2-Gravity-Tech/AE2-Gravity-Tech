package com.lumina.bridge.effect;

import org.jetbrains.annotations.Nullable;

/** Which part of the screen something covers. */
public final class Cut {
    private static final float NEAR = 0.05f, MARGIN = 1.05f;
    private static final int PIXELS = 2;

    private Cut() {
    }

    /**
     * Of a ball: x and y of the lower left pixel, width and height, a little more than needed; null when it is beside the screen.
     *
     * @param turn       from the world's axes to the eye's, column by column, without the way to there
     * @param projection as that
     */
    public static int @Nullable [] of(float[] turn, float[] projection, float x, float y, float z, float radius, int width, int height) {
        int[] all = {0, 0, width, height};
        double far = Math.sqrt(x * x + y * y + z * z);
        if (far <= radius * 1.2)
            return all;
        float half = (float) (radius * far / Math.sqrt(far * far - radius * radius) * MARGIN), ex = turn[0] * x + turn[4] * y + turn[8] * z,
                ey = turn[1] * x + turn[5] * y + turn[9] * z, ez = turn[2] * x + turn[6] * y + turn[10] * z;
        if (ez > half)
            return null;        // behind
        float x0 = Float.MAX_VALUE, y0 = Float.MAX_VALUE, x1 = -Float.MAX_VALUE, y1 = -Float.MAX_VALUE;
        for (int k = 0; k < 4; k++) {
            float px = ex + (k % 2 == 0 ? -half : half), py = ey + (k < 2 ? -half : half);
            float w = projection[3] * px + projection[7] * py + projection[11] * ez + projection[15];
            if (w < NEAR)
                return all;
            float cx = (projection[0] * px + projection[4] * py + projection[8] * ez + projection[12]) / w, cy = (projection[1] * px + projection[5] * py + projection[9] * ez + projection[13]) / w;
            x0 = Math.min(x0, cx);
            x1 = Math.max(x1, cx);
            y0 = Math.min(y0, cy);
            y1 = Math.max(y1, cy);
        }
        int left = Math.max(0, (int) ((x0 * 0.5f + 0.5f) * width) - PIXELS), low = Math.max(0, (int) ((y0 * 0.5f + 0.5f) * height) - PIXELS);
        int right = Math.min(width, (int) ((x1 * 0.5f + 0.5f) * width) + PIXELS), high = Math.min(height, (int) ((y1 * 0.5f + 0.5f) * height) + PIXELS);
        return right > left && high > low ? new int[]{left, low, right - left, high - low} : null;
    }
}
