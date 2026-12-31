package com.lumina.ae2_gvt.hole;

import com.lumina.bridge.effect.Brush;

/** A hole in a guide's picture: a ball and a flat ring, tilted a little. A dark ball in a bright ring or a bright one in a dark ring, so that more than the colour differs. */
final class HoleStill {
    private static final int ACROSS = 12, AROUND = 20, RING = 32;
    private static final float INNER = 1.25f, OUTER = 2.7f, TILT = (float) Math.toRadians(20);

    private HoleStill() {
    }

    static void draw(Brush to, float radius, boolean white) {
        int ball = grey(white ? 0.95f : 0.02f), near = grey(white ? 0.05f : 1), far = grey(white ? 0.35f : 0.25f);
        for (int i = 0; i < ACROSS; i++)
            for (int j = 0; j < AROUND; j++) {
                ball(to, radius, i, j, ball);
                ball(to, radius, i + 1, j, ball);
                ball(to, radius, i + 1, j + 1, ball);
                ball(to, radius, i, j + 1, ball);
            }
        for (int i = 0; i < RING; i++) {
            ring(to, radius * INNER, i, near);
            ring(to, radius * OUTER, i, far);
            ring(to, radius * OUTER, i + 1, far);
            ring(to, radius * INNER, i + 1, near);
        }
    }

    private static int grey(float shade) {
        return Math.round(shade * 255) * 0x10101;
    }

    private static void ball(Brush to, float radius, int across, int around, int rgb) {
        double down = Math.PI * across / ACROSS, turn = 2 * Math.PI * around / AROUND;
        corner(to, (float) (radius * Math.sin(down) * Math.cos(turn)), (float) (radius * Math.cos(down)), (float) (radius * Math.sin(down) * Math.sin(turn)), rgb);
    }

    private static void ring(Brush to, float radius, int around, int rgb) {
        double turn = 2 * Math.PI * around / RING;
        float z = (float) (radius * Math.sin(turn));
        corner(to, (float) (radius * Math.cos(turn)), (float) (z * Math.sin(TILT)), (float) (z * Math.cos(TILT)), rgb);
    }

    private static void corner(Brush to, float x, float y, float z, int rgb) {
        to.corner(x, y, z, rgb, 255, 0, 0, 0, 0, 0, 1, 0);
    }
}
