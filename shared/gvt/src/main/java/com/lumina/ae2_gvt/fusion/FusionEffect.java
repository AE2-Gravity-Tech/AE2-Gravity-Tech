package com.lumina.ae2_gvt.fusion;

import com.lumina.ae2_gvt.Options;
import com.lumina.bridge.effect.Brush;
import com.lumina.bridge.effect.Effect;
import com.lumina.bridge.effect.EffectSpec;

/**
 * What floats between the towers of a complete fusion generator: a star, whose colour is that of its temperature, and the three rings that hold it. The star is all the
 * shader's work, fusion_plasma.fsh, on one square through its middle that faces the eye: what stands before the middle hides it, what is behind is seen through its light.
 */
final class FusionEffect implements Effect {
    /** It looks the same from all sides, and the shader is told where the eye is. */
    static final EffectSpec SPEC = new EffectSpec("fusion_plasma", 12, 40, new FusionEffect(), false);

    /** For the shader. */
    private static final int RING = 0, DISC = 1, LIGHT = 2, FULL = 255;
    /** The star's radius, and how far its light reaches in such; fusion_plasma.fsh has both. */
    private static final float RADIUS = 5.06f, REACH = 1.95f;
    /** The most of the square in such that is needed: more does not fit on the screen. */
    private static final double MOST = 6;
    /** Its middle, from that of the controller. */
    private static final float UP = (float) (TowerShape.STAR_Y - TowerShape.CTRL_Y - 0.5);

    /** To the middle of a ring's band, half its thickness and height, half the height of the light in it, and how far it leans. */
    private static final float ROUND = 9.35f, THICK = 0.225f, HIGH = 0.41f, GLOW = 0.155f;
    private static final double LEAN = 0.62, DRIFT = 0.12;
    private static final int RINGS = 3, PARTS = 72, STEEL = 0xE0E6ED, LAMP = 0x82E8FF;
    private static final float[] SUN = unit(0.55f, 0.75f, 0.35f);
    /** A ring cut through, side by side: from (out, up) to (out, up), which way it looks as that, and whether it shines. */
    private static final float[][] CUT = cut();

    private static float[][] cut() {
        float[][] out = new float[8][];
        for (int side = 0; side < 2; side++) {
            float to = side == 0 ? 1 : -1, r = ROUND + to * THICK;
            out[side * 3] = new float[]{r, -HIGH, r, -GLOW, to, 0, 0};
            out[side * 3 + 1] = new float[]{r, -GLOW, r, GLOW, to, 0, 1};
            out[side * 3 + 2] = new float[]{r, GLOW, r, HIGH, to, 0, 0};
            out[6 + side] = new float[]{ROUND - THICK, to * HIGH, ROUND + THICK, to * HIGH, 0, to, 0};
        }
        return out;
    }

    @Override
    public boolean isOn() {
        return Options.fusion();
    }

    @Override
    public void draw(Layer layer, Frame frame, Brush to) {
        int colour = Plasma.colour(frame.shown());
        if (layer == Layer.SOLID) {
            star(to, frame, colour, DISC);
            for (int i = 0; i < RINGS; i++)
                ring(to, colour, 2 * Math.PI * i / RINGS + frame.seconds() * DRIFT);
        } else if (layer == Layer.OVER) {
            star(to, frame, colour, LIGHT);
        }
    }

    private static float[] unit(float x, float y, float z) {
        float l = (float) Math.sqrt(x * x + y * y + z * z);
        return new float[]{x / l, y / l, z / l};
    }

    private static float dot(float[] a, float[] b) {
        return a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
    }

    private static float[] cross(float[] a, float[] b) {
        return new float[]{a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]};
    }

    /** The shader is told which way the eye is, by the two of its coordinates; how far, it sees itself, as the square goes through the middle. */
    private static void star(Brush to, Frame frame, int colour, int mode) {
        float ex = frame.x() / RADIUS, ey = (frame.y() - UP) / RADIUS, ez = frame.z() / RADIUS;
        double far = Math.max(1e-3, Math.sqrt(ex * ex + ey * ey + ez * ez));
        // what the ball of light covers in that plane
        double half = far > REACH * 1.05 ? Math.min(MOST, REACH * far / Math.sqrt(far * far - REACH * REACH) * 1.01) : MOST;
        float[] eye = unit(ex, ey, ez), right = Math.abs(eye[1]) < 0.99 ? cross(new float[]{0, 1, 0}, eye) : cross(new float[]{1, 0, 0}, eye);
        right = unit(right[0], right[1], right[2]);
        float[] up = cross(eye, right);
        // the two on a square instead of a ball: no height is lost, and it is read back without a sign
        float sum = Math.abs(eye[0]) + Math.abs(eye[1]) + Math.abs(eye[2]), u = eye[0] / sum, v = eye[2] / sum;
        if (eye[1] < 0) {
            float a = (1 - Math.abs(v)) * (u < 0 ? -1 : 1);
            v = (1 - Math.abs(u)) * (v < 0 ? -1 : 1);
            u = a;
        }
        for (int k = 0; k < 4; k++) {
            double a = (k == 1 || k == 2 ? half : -half) * RADIUS, b = (k < 2 ? -half : half) * RADIUS;
            to.corner((float) (right[0] * a + up[0] * b), (float) (UP + right[1] * a + up[1] * b), (float) (right[2] * a + up[2] * b), colour, FULL, u, v, mode, 0, 0, 1, 0);
        }
    }

    /** A steel band with a line of light round both sides, and warm on the inside from the star. */
    private static void ring(Brush to, int star, double turn) {
        float[] axis = {(float) (Math.sin(LEAN) * Math.cos(turn)), (float) Math.cos(LEAN), (float) (Math.sin(LEAN) * Math.sin(turn))};
        float[] a = cross(axis, new float[]{0, 0, 1});
        a = unit(a[0], a[1], a[2]);
        float[] b = cross(axis, a);
        float[][] out = new float[PARTS + 1][];
        for (int i = 0; i <= PARTS; i++) {
            float c = (float) Math.cos(2 * Math.PI * i / PARTS), s = (float) Math.sin(2 * Math.PI * i / PARTS);
            out[i] = new float[]{a[0] * c + b[0] * s, a[1] * c + b[1] * s, a[2] * c + b[2] * s};
        }
        for (float[] side : CUT)
            for (int i = 0; i < PARTS; i++) {
                int from = shade(side, out[i], axis, star), next = shade(side, out[i + 1], axis, star);
                point(to, out[i], axis, side[0], side[1], from);
                point(to, out[i + 1], axis, side[0], side[1], next);
                point(to, out[i + 1], axis, side[2], side[3], next);
                point(to, out[i], axis, side[2], side[3], from);
            }
    }

    private static int shade(float[] side, float[] out, float[] axis, int star) {
        if (side[6] > 0)
            return LAMP;
        float day = 0.4f + 0.55f * Math.max(0, side[4] * dot(out, SUN) + side[5] * dot(axis, SUN)), warm = side[4] < 0 ? 0.3f : 0;
        int rgb = 0;
        for (int shift = 16; shift >= 0; shift -= 8)
            rgb |= Math.min(255, Math.round((STEEL >> shift & 0xff) * day + (star >> shift & 0xff) * warm)) << shift;
        return rgb;
    }

    private static void point(Brush to, float[] out, float[] axis, float r, float y, int rgb) {
        to.corner(out[0] * r + axis[0] * y, UP + out[1] * r + axis[1] * y, out[2] * r + axis[2] * y, rgb, FULL, 0, 0, RING, 0, 0, 1, 0);
    }
}
