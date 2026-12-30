package com.lumina.ae2_gvt.rift;

import com.lumina.ae2_gvt.GravityTech;
import com.lumina.ae2_gvt.hole.Turn;
import com.lumina.bridge.Pos;
import com.lumina.bridge.effect.Brush;
import com.lumina.bridge.effect.Canvas;
import com.lumina.bridge.effect.Pass;
import com.lumina.bridge.effect.Scene;
import com.lumina.bridge.effect.SceneSpec;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

/** Tears as they look: a jagged slit full of stars that turns to whoever looks, the world bent away from its edges, and broken pieces of space adrift round it. */
final class RiftScene implements Scene {
    private static final Pass SHARDS = new Pass("hole_body", Pass.Way.SOLID), TEAR = new Pass("space_rift", Pass.Way.BENT);
    static final SceneSpec SPEC = new SceneSpec(Arrays.asList(SHARDS, TEAR), new RiftScene());
    /** Half the pane it is drawn on, in blocks; space_rift.fsh has the first, too. */
    private static final float WIDE = 3.5f, TALL = 4.5f;
    private static final double RANGE = 128;
    private static final int MOST = 4, PIECES = 48, FULL = 255, ROUGHLY = 8;
    /** The sides of a piece, by its corners. */
    private static final int[][] SIDES = {{0, 1, 2}, {0, 3, 1}, {0, 2, 3}, {1, 3, 2}};

    private RiftScene() {
    }

    @Override
    public void draw(View view, Canvas to) {
        List<Pos> tears = new ArrayList<>();
        for (Pos pos : view.seen().apply(GravityTech.ID + ":space_rift"))
            if (far(pos, view) < RANGE)
                tears.add(pos);
        tears.sort((a, b) -> Double.compare(far(b, view), far(a, view)));
        for (Pos pos : tears.subList(Math.max(0, tears.size() - MOST), tears.size())) {
            float x = (float) (pos.x() + 0.5 - view.x()), y = (float) (pos.y() + 0.5 - view.y()), z = (float) (pos.z() + 0.5 - view.z());
            int own = (pos.y() + pos.z() * 31) * 31 + pos.x();
            // first, so that the tear bends those behind it
            to.draw(SHARDS, x, y, z, ROUGHLY, b -> pieces(b, x, y, z, own, view.time()));
            float across = (float) Math.sqrt(x * x + z * z), rx = across < 0.01f ? WIDE : -z / across * WIDE, rz = across < 0.01f ? 0 : x / across * WIDE;
            to.draw(TEAR, x, y, z, ROUGHLY, b -> {
                for (int k = 0; k < 4; k++) {
                    int a = k == 1 || k == 2 ? 1 : -1, up = k < 2 ? -1 : 1;
                    b.corner(x + rx * a, y + TALL * up, z + rz * a, (own & 255) << 16 | 0xFFFF, FULL, a, up, 0, 0, 0, 0, 1);
                }
            });
        }
    }

    private static double far(Pos pos, View view) {
        double x = pos.x() + 0.5 - view.x(), y = pos.y() + 0.5 - view.y(), z = pos.z() + 0.5 - view.z();
        return Math.sqrt(x * x + y * y + z * z);
    }

    private static float half(Random random) {
        return random.nextFloat() - 0.5f;
    }

    /** Always the same round the same tear, most near the slit, turning slowly. */
    private static void pieces(Brush to, float x, float y, float z, int own, double time) {
        Random random = new Random(own);
        for (int i = 0; i < PIECES; i++) {
            float hx = half(random), hz = half(random);
            float px = x + hx * Math.abs(hx) * 12, py = y + half(random) * 10, pz = z + hz * Math.abs(hz) * 12;
            float size = 0.05f + 0.3f * random.nextFloat() * random.nextFloat(), speed = 0.004f + 0.012f * random.nextFloat(), begins = random.nextFloat() * 6.283f;
            double ax = half(random), ay = half(random), az = half(random), long1 = Math.max(1e-3, Math.sqrt(ax * ax + ay * ay + az * az));
            Turn turn = new Turn(ax / long1, ay / long1, az / long1, time * speed * 3 + begins);
            py += (float) Math.sin(time * speed + begins) * 0.35f;
            float[][] corners = new float[4][];
            for (int c = 0; c < 4; c++) {
                corners[c] = turn.of(new float[]{half(random) * size * 2.4f, half(random) * size * 2.4f, half(random) * size * 2.4f});
            }
            for (int[] side : SIDES) {
                float[] a = corners[side[0]], b = corners[side[1]], c = corners[side[2]];
                double nx = (b[1] - a[1]) * (c[2] - a[2]) - (b[2] - a[2]) * (c[1] - a[1]), ny = (b[2] - a[2]) * (c[0] - a[0]) - (b[0] - a[0]) * (c[2] - a[2]),
                        nz = (b[0] - a[0]) * (c[1] - a[1]) - (b[1] - a[1]) * (c[0] - a[0]), n = Math.max(1e-9, Math.sqrt(nx * nx + ny * ny + nz * nz));
                for (int k = 0; k < 4; k++) {       // three corners, and the last once more
                    float[] p = k == 0 ? a : k == 1 ? b : c;
                    to.corner(px + p[0], py + p[1], pz + p[2], 0, FULL, 0, 0, 0, 0, (float) (nx / n), (float) (ny / n), (float) (nz / n));
                }
            }
        }
    }
}
