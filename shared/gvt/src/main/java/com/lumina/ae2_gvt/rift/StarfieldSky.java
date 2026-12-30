package com.lumina.ae2_gvt.rift;

import com.lumina.bridge.effect.Brush;
import com.lumina.bridge.effect.Pass;
import com.lumina.bridge.effect.SceneSpec;

import java.util.Collections;

/**
 * The sky of the shattered starfield: stars crossed by the cracks of a broken sky. Far too much to work out for each frame, so its six sides are drawn once
 * into a picture, three beside each other in two rows; only the glow of the cracks moves.
 */
final class StarfieldSky {
    private static final int SIDE = 1536, COLUMNS = 3, ROWS = 2, WHITE = 0xFFFFFF, FULL = 255;
    private static final float FAR = 50;
    /** The corners of a side in turn. */
    private static final int[][] TURN = {{0, 0}, {1, 0}, {1, 1}, {0, 1}};
    private static final int[][][] CUBE = {
            {{-1, -1, -1}, {1, -1, -1}, {1, 1, -1}, {-1, 1, -1}}, {{-1, -1, 1}, {1, -1, 1}, {1, 1, 1}, {-1, 1, 1}},
            {{-1, -1, -1}, {-1, -1, 1}, {-1, 1, 1}, {-1, 1, -1}}, {{1, -1, -1}, {1, -1, 1}, {1, 1, 1}, {1, 1, -1}},
            {{-1, -1, -1}, {1, -1, -1}, {1, -1, 1}, {-1, -1, 1}}, {{-1, 1, -1}, {1, 1, -1}, {1, 1, 1}, {-1, 1, 1}}};
    /** So far in from the edge of its place a side is read, that no pixel of the next one comes in. */
    private static final float IN = 0.5f / SIDE;
    private static final Pass PASS = new Pass("starfield_sky", Pass.Way.SKY, new Pass.Picture("starfield_bake", SIDE * COLUMNS, SIDE * ROWS, StarfieldSky::picture));
    static final SceneSpec SPEC = new SceneSpec(Collections.singletonList(PASS), (view, to) -> to.draw(PASS, 0, 0, 0, FAR, StarfieldSky::box));

    private StarfieldSky() {
    }

    private static float across(int side, int end, float in) {
        return (side % COLUMNS + (end == 0 ? in : 1 - in)) / COLUMNS;
    }

    private static float up(int side, int end, float in) {
        return (side / COLUMNS + (end == 0 ? in : 1 - in)) / ROWS;
    }

    /** What each place of the picture looks at goes with it as its normal; those are kept in small numbers, so all are of one length. */
    private static void picture(Brush to) {
        for (int side = 0; side < CUBE.length; side++)
            for (int k = 0; k < TURN.length; k++) {
                int[] c = CUBE[side][k];
                to.corner(across(side, TURN[k][0], 0) * 2 - 1, up(side, TURN[k][1], 0) * 2 - 1, 0, WHITE, FULL, 0, 0, 0, 0, c[0], c[1], c[2]);
            }
    }

    private static void box(Brush to) {
        for (int side = 0; side < CUBE.length; side++)
            for (int k = 0; k < TURN.length; k++) {
                int[] c = CUBE[side][k];
                to.corner(c[0] * FAR, c[1] * FAR, c[2] * FAR, WHITE, FULL, across(side, TURN[k][0], IN), up(side, TURN[k][1], IN), 0, 0, 0, 1, 0);
            }
    }
}
