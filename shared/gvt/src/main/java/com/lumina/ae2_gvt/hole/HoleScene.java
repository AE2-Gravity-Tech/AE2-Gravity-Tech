package com.lumina.ae2_gvt.hole;

import com.lumina.ae2_gvt.GravityTech;
import com.lumina.ae2_gvt.Options;
import com.lumina.bridge.Pos;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.effect.Brush;
import com.lumina.bridge.effect.Canvas;
import com.lumina.bridge.effect.Pass;
import com.lumina.bridge.effect.Scene;
import com.lumina.bridge.effect.SceneSpec;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Holes as they look. From far to near, so that a nearer one bends those behind it: the world behind it is drawn bent (a black one is a lens with a ring of
 * light round it, a white one a magnifying glass), then a ball of stars, then a tilted disc of what spirals in or is thrown out, then now and then a small
 * wave that runs out and only bends what is behind. One that was blown up sends out a big wave, and annihilation TNT a white flash with it.
 */
final class HoleScene implements Scene {
    private static final Pass BENT = new Pass("hole_lens", Pass.Way.BENT), RINGS = new Pass("hole_rings", Pass.Way.OVER), BALL = new Pass("hole_body", Pass.Way.SOLID),
            DISC = new Pass("hole_body", Pass.Way.OVER), WAVE = new Pass("hole_ripple", Pass.Way.BENT), FLASH = new Pass("plain", Pass.Way.OVER);
    static final SceneSpec SPEC = new SceneSpec(Arrays.asList(BENT, RINGS, BALL, DISC, WAVE, FLASH), new HoleScene());

    private static final float RADIUS = (float) Hole.RADIUS;
    /** In radii of a hole: half the pane that is bent, and the disc; hole_lens.fsh and hole_body.fsh have them, too. */
    private static final float PANE = 7, DISC_IN = 1.25f, DISC_OUT = 2.7f;
    /** By the player's choice of detail. How far holes are drawn, and how far they still bend: farther off that is a few pixels, and only the rings are left. */
    private static final int[] RANGE = {48, 72, 96}, BENDS = {0, 40, 64}, LATITUDES = {10, 16, 24}, LONGITUDES = {14, 22, 32}, DISC_PARTS = {24, 40, 64};
    private static final int WAVES = 2, WAVE_RANGE = 32;
    /** The rings alone are so much nearer than the hole: ground right below it would cut them in half. */
    private static final float FORWARD = 2.5f;
    /** Small waves: ticks from one to the next, how far they run, how far they push at first; in blocks. */
    private static final float EVERY = 50, REACH = 6, PUSH = 0.12f, GLOW = 0.03f;
    /** Big ones: ticks they last; their push, and what is between their three shells, for one that runs 48 blocks. */
    private static final float LASTS = 60, BIG_PUSH = 1, BIG_GAP = 1.4f, BIG_GLOW = 0.12f, USUAL = Ripples.HOLE_REACH;
    /** The first shell pushes out, the next pulls in, the last pushes a little: a wave, no step. */
    private static final float[] SHELLS = {1, -0.6f, 0.3f};
    /** One that runs so far comes with a flash, for so many ticks. Waves and flashes are seen from so many times their reach. */
    private static final float FLASHES = 100, FLASH_LASTS = 24, SEEN = 3.4f;
    private static final int WHITE = 0xFFFFFF, IS_WHITE = 0xFF0000, IS_DISC = 0x00FF00, FULL = 255;

    private record Big(double x, double y, double z, double start, float reach) {
    }

    private final List<Big> big = new ArrayList<>();

    private static int hash(Pos pos) {
        return (pos.y() + pos.z() * 31) * 31 + pos.x();
    }

    private record Seen(Pos pos, boolean white, float x, float y, float z, double far) {
        static Seen of(Pos pos, boolean white, View view) {
            float x = (float) (pos.x() + 0.5 - view.x()), y = (float) (pos.y() + 0.5 - view.y()), z = (float) (pos.z() + 0.5 - view.z());
            return new Seen(pos, white, x, y, z, Math.sqrt(x * x + y * y + z * z));
        }
    }

    @Override
    public void told(Pos at, Data what, double time) {
        big.add(new Big(at.x() + 0.5, at.y() + 0.5, at.z() + 0.5, time, what.getInt("reach")));
    }

    @Override
    public void draw(View view, Canvas to) {
        int detail = Options.detail();
        List<Seen> holes = new ArrayList<>();
        for (int white = 0; white < 2; white++)
            for (Pos pos : view.seen().apply(GravityTech.ID + (white == 1 ? ":white_hole" : ":black_hole"))) {
                Seen hole = Seen.of(pos, white == 1, view);
                if (hole.far < RANGE[detail])
                    holes.add(hole);
            }
        holes.sort((a, b) -> Double.compare(b.far, a.far));
        for (Seen hole : holes)
            hole(hole, view, to, detail);
        big.removeIf(b -> view.time() - b.start > LASTS || view.time() < b.start - 1);
        for (Big each : big)
            big(each, view, to);
    }

    private static void hole(Seen hole, View view, Canvas to, int detail) {
        int colour = hole.white ? IS_WHITE : 0;
        float half = PANE * RADIUS;
        if (hole.far < BENDS[detail]) {
            to.draw(BENT, hole.x, hole.y, hole.z, half, b -> pane(b, view, hole.x, hole.y, hole.z, half, PANE, colour));
        } else {
            float near = hole.far > FORWARD + 0.5f ? (float) ((hole.far - FORWARD) / hole.far) : 1;     // as large on the screen
            to.draw(RINGS, hole.x, hole.y, hole.z, half, b -> pane(b, view, hole.x * near, hole.y * near, hole.z * near, half * near, PANE, colour));
        }
        to.draw(BALL, hole.x, hole.y, hole.z, RADIUS, b -> ball(b, hole.x, hole.y, hole.z, RADIUS, LATITUDES[detail], LONGITUDES[detail], colour, 0, 0));
        to.draw(DISC, hole.x, hole.y, hole.z, DISC_OUT * RADIUS, b -> disc(b, hole, DISC_PARTS[detail], colour | IS_DISC));
        if (detail >= WAVES && hole.far < WAVE_RANGE) {
            double t = (view.time() + Math.floorMod(hash(hole.pos), (int) EVERY)) % EVERY / EVERY;
            float fade = (float) ((1 - t) * (1 - t) * Math.min(1, t / 0.08)), radius = RADIUS + (float) t * (REACH - RADIUS);
            to.draw(WAVE, hole.x, hole.y, hole.z, radius, b -> ball(b, hole.x, hole.y, hole.z, radius, 24, 48, WHITE, PUSH * fade, GLOW * fade));
        }
    }

    private static void big(Big wave, View view, Canvas to) {
        float x = (float) (wave.x - view.x()), y = (float) (wave.y - view.y()), z = (float) (wave.z - view.z());
        double far = Math.sqrt(x * x + y * y + z * z) / (wave.reach * SEEN), ticks = Math.max(0, view.time() - wave.start), t = ticks / LASTS;
        if (far > 1)
            return;
        float out = (float) (1 - Math.pow(1 - t, 2.5)), fade = (float) Math.pow(1 - t, 1.5), size = wave.reach / USUAL;     // fast at first
        to.draw(WAVE, x, y, z, out * wave.reach, b -> {
            for (int k = 0; k < SHELLS.length; k++) {
                float radius = out * wave.reach - k * BIG_GAP * size;
                if (radius > 0.2f)
                    ball(b, x, y, z, radius, 48, 96, WHITE, BIG_PUSH * size * SHELLS[k] * fade, k == 0 ? BIG_GLOW * fade : 0);
            }
        });
        if (wave.reach >= FLASHES && ticks < FLASH_LASTS) {
            int alpha = (int) (FULL * (1 - ticks / FLASH_LASTS) * (1 - far));
            float[] r = view.right(), u = view.up();        // straight ahead is the one across the other
            float ax = u[1] * r[2] - u[2] * r[1], ay = u[2] * r[0] - u[0] * r[2], az = u[0] * r[1] - u[1] * r[0], near = 0.2f;
            to.draw(FLASH, ax * near, ay * near, az * near, 1, b -> pane(b, view, ax * near, ay * near, az * near, 1, 1, WHITE, alpha));
        }
    }

    // ── shapes ──

    static void pane(Brush to, View view, float x, float y, float z, float half, float reads, int colour) {
        pane(to, view, x, y, z, half, reads, colour, FULL);
    }

    /** Across the view; {@code reads} is what its shader reads at its edge. */
    private static void pane(Brush to, View view, float x, float y, float z, float half, float reads, int colour, int alpha) {
        float[] r = view.right(), u = view.up();
        for (int k = 0; k < 4; k++) {
            int a = k == 1 || k == 2 ? 1 : -1, b = k < 2 ? -1 : 1;
            to.corner(x + (r[0] * a + u[0] * b) * half, y + (r[1] * a + u[1] * b) * half, z + (r[2] * a + u[2] * b) * half, colour, alpha, a * reads, b * reads, 0, 0, 0, 0, 1);
        }
    }

    private static void ball(Brush to, float x, float y, float z, float radius, int latitudes, int longitudes, int colour, float u, float v) {
        for (int i = 0; i < latitudes; i++)
            for (int j = 0; j < longitudes; j++)
                for (int k = 0; k < 4; k++) {
                    double down = Math.PI * (i + (k < 2 ? 0 : 1)) / latitudes, round = 2 * Math.PI * (j + (k == 1 || k == 2 ? 1 : 0)) / longitudes;
                    float nx = (float) (Math.sin(down) * Math.cos(round)), ny = (float) Math.cos(down), nz = (float) (Math.sin(down) * Math.sin(round));
                    to.corner(x + nx * radius, y + ny * radius, z + nz * radius, colour, FULL, u, v, 0, 0, nx, ny, nz);
                }
    }

    /** Each leans its own way, by where it is. */
    private static void disc(Brush to, Seen hole, int parts, int colour) {
        int id = Math.floorMod(hash(hole.pos), 100_000);
        Turn round = new Turn(0, 1, 0, Math.toRadians(id * 47 % 360)), leans = new Turn(1, 0, 0, Math.toRadians(18 + id * 13 % 22));
        float[] n = round.of(leans.of(new float[]{0, 1, 0}));
        for (int i = 0; i < parts; i++)
            for (int k = 0; k < 4; k++) {
                double angle = 2 * Math.PI * (i + (k < 2 ? 0 : 1)) / parts;
                float out = k == 0 || k == 3 ? DISC_IN : DISC_OUT, u = (float) (out * Math.cos(angle)), v = (float) (out * Math.sin(angle));
                float[] p = round.of(leans.of(new float[]{u * RADIUS, 0, v * RADIUS}));
                to.corner(hole.x + p[0], hole.y + p[1], hole.z + p[2], colour, FULL, u, v, 0, 0, n[0], n[1], n[2]);
            }
    }
}
