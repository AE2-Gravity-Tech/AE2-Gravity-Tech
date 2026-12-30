package com.lumina.ae2_gvt.factory;

import com.lumina.ae2_gvt.hole.Hole;
import com.lumina.ae2_gvt.hole.Turn;
import com.lumina.bridge.effect.Brush;
import com.lumina.bridge.effect.Effect;
import com.lumina.bridge.effect.EffectSpec;

import java.util.Random;

/**
 * The black hole in a complete large gravity factory: as large as one in the world, with an amber disc, and matter spiralling in while the machine works. What is behind
 * it is not bent: that would warp the machine round the hole.
 */
final class LargeEffect implements Effect {
    static final EffectSpec SPEC = new EffectSpec("factory_hole", 3, LargeStructure.HEIGHT, new LargeEffect());

    /** What factory_hole.fsh is to draw. */
    private static final int BALL = 0, RINGS = 1, DISC = 2, GRAIN = 3;
    private static final int LATITUDES = 16, LONGITUDES = 22, DISC_PARTS = 48, FULL = 255, WHITE = 0xFFFFFF;
    private static final float RADIUS = (float) Hole.RADIUS;
    /** Its place, from the controller's middle: the middle of the machine, between the two cores. */
    private static final float Y = LargeStructure.HEIGHT / 2f - 0.5f, Z = -1;
    /** In radii of the hole; factory_hole.fsh has the disc's, too. */
    private static final float PANE = 2.4f, DISC_IN = 1.25f, DISC_OUT = 3.03f;
    /** How far the disc leans, in degrees: to the machine's right, and towards its front. */
    private static final double LEAN = 14, LEAN_TURN = -56.5;

    private static final int GRAINS = 26;
    /** Seconds a grain takes to fall in. */
    private static final double FALL = 4;
    /** Each grain and the two fading ones behind it: how far back in its fall, and how opaque. */
    private static final double[][] TRAIL = {{0, 1}, {0.018, 0.6}, {0.036, 0.3}};
    /** Per grain: the angle it starts at, its start within the fall, and its height over the disc. */
    private static final double[][] SEEDS = new double[GRAINS][];
    private static final Turn TO = new Turn(0, 1, 0, Math.toRadians(-LEAN_TURN)), LEANS = new Turn(0, 0, 1, Math.toRadians(-LEAN)), BACK = new Turn(0, 1, 0, Math.toRadians(LEAN_TURN));

    static {
        Random random = new Random(3);
        for (int i = 0; i < GRAINS; i++)
            SEEDS[i] = new double[]{random.nextDouble() * 2 * Math.PI, (i + random.nextDouble() * 0.6) / GRAINS, (random.nextDouble() - 0.5) * 0.25};
    }

    @Override
    public void draw(Layer layer, Frame frame, Brush to) {
        if (layer == Layer.SOLID) {
            ball(to);
        } else if (layer == Layer.OVER) {
            // two ways that are square to where it is seen from
            float ex = frame.x(), ey = frame.y() - Y, ez = frame.z() - Z, flat = (float) Math.max(1e-4, Math.sqrt(ex * ex + ez * ez)), far = (float) Math.sqrt(flat * flat + ey * ey);
            float[] right = {ez / flat, 0, -ex / flat}, up = {-ex * ey / (flat * far), flat / far, -ez * ey / (flat * far)};
            square(to, right, up, new float[3], PANE * RADIUS, PANE, FULL, RINGS);
            disc(to);
            if (frame.working())
                grains(to, right, up, frame.seconds() / FALL);
        }
    }

    private static float[] tilted(double x, double y, double z) {
        return BACK.of(LEANS.of(TO.of(new float[]{(float) x, (float) y, (float) z})));
    }

    private static void ball(Brush to) {
        for (int i = 0; i < LATITUDES; i++)
            for (int j = 0; j < LONGITUDES; j++)
                for (int k = 0; k < 4; k++) {
                    double down = Math.PI * (i + (k < 2 ? 0 : 1)) / LATITUDES, round = 2 * Math.PI * (j + (k == 1 || k == 2 ? 1 : 0)) / LONGITUDES;
                    float nx = (float) (Math.sin(down) * Math.cos(round)), ny = (float) Math.cos(down), nz = (float) (Math.sin(down) * Math.sin(round));
                    to.corner(nx * RADIUS, Y + ny * RADIUS, Z + nz * RADIUS, WHITE, FULL, 0, 0, BALL, 0, nx, ny, nz);
                }
    }

    /** @param reads what the shader reads at its edge */
    private static void square(Brush to, float[] right, float[] up, float[] at, float half, float reads, int alpha, int mode) {
        for (int k = 0; k < 4; k++) {
            int a = k == 1 || k == 2 ? 1 : -1, b = k < 2 ? -1 : 1;
            to.corner(at[0] + (right[0] * a + up[0] * b) * half, Y + at[1] + (right[1] * a + up[1] * b) * half, Z + at[2] + (right[2] * a + up[2] * b) * half,
                    WHITE, alpha, a * reads, b * reads, mode, 0, 0, 1, 0);
        }
    }

    private static void disc(Brush to) {
        float[] n = tilted(0, 1, 0);
        for (int i = 0; i < DISC_PARTS; i++)
            for (int k = 0; k < 4; k++) {
                double angle = 2 * Math.PI * (i + (k < 2 ? 0 : 1)) / DISC_PARTS;
                float out = k == 0 || k == 3 ? DISC_IN : DISC_OUT, u = (float) (out * Math.cos(angle)), v = (float) (out * Math.sin(angle));
                float[] p = tilted(u * RADIUS, 0, v * RADIUS);
                to.corner(p[0], Y + p[1], Z + p[2], WHITE, FULL, u, v, DISC, 0, n[0], n[1], n[2]);
            }
    }

    /** Small squares falling in, faster and turning more the closer they get; the last ones are paler. */
    private static void grains(Brush to, float[] right, float[] up, double falls) {
        for (double[] seed : SEEDS) {
            double now = (seed[1] + falls) % 1;
            for (double[] trail : TRAIL) {
                double e = now - trail[0];
                if (e < 0)
                    continue;       // it has only just appeared
                double distance = 1.2 * Math.pow(1 - e, 0.75) + DISC_IN * RADIUS * 0.75 * e * e, angle = seed[0] - (2.2 * e + 5.5 * e * e * e);
                boolean head = trail[0] == 0;
                square(to, right, up, tilted(distance * Math.cos(angle), seed[2] * (1 - e), distance * Math.sin(angle)), head ? 0.034f : 0.027f, head && e > 0.55 ? 1 : 0,
                        (int) (trail[1] * FULL), GRAIN);
            }
        }
    }
}
