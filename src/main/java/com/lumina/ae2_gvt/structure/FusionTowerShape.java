package com.lumina.ae2_gvt.structure;

/**
 * The fusion tower's shape (approved 2026-12-24): four curved towers on a round two-layer base, 61 x 59 x 61.
 * <p>
 * Coordinates: x and z from -30 to 30 round the middle, y from 0 (the foot plate) to 58. Each cell is a role id;
 * 0 = not part of the structure. It is the same from all four sides, the controller in its middle included.
 */
public final class FusionTowerShape {
    public static final int R = 30, W = 2 * R + 1, H = 59;
    /** The controller stands on a cross in the middle of the base, under the star. */
    public static final int CTRL_Y = 3;
    /** The middle of the star, above the foot plate's lower side. */
    public static final double STAR_Y = 29.5;

    /** Whole blocks. {@link #PART} is frame round the controller where the ports and assemblies may go. */
    public static final int FRAME = 1, SIDE = 2, BASE = 3, LIGHT = 4, PART = 5, CTRL = 6;
    /** A frame slab in the lower or the upper half. */
    public static final int SLAB_BOTTOM = 7, SLAB_TOP = 8;
    /** Frame stairs: + 4 for the upside-down ones, + which way the full side looks (0 -x, 1 +x, 2 -z, 3 +z). */
    public static final int STAIRS = 9;
    public static final int ROLES = STAIRS + 8;

    /** The plate's radius, and how far out the towers' inner edge stands above the star. */
    private static final int BASE_R = 22;
    /** How far from the controller the parts may be, across. */
    private static final int PART_R = 2;
    private static final double INNER = 12.5;
    /** The design's own size is 77 from the middle to a tower's foot; every length below is in its units. */
    private static final double SCALE = R / 77.0;
    /** A tower from the side: heights, and its inner and outer edge there. */
    private static final double[] HEIGHTS = scaled(0, 3, 10, 22, 47, 90, 125, 150);
    private static final double[] INSIDE = {15 * SCALE, 18 * SCALE, 22 * SCALE, 27 * SCALE, INNER, INNER, INNER, INNER};
    private static final double[] OUTSIDE = {77 * SCALE, 73 * SCALE, 62 * SCALE, 52 * SCALE, 43.5 * SCALE, INNER + 4, INNER + 3, INNER + 3};
    /** Rows of a tower (it starts on the foot plate), the last {@link #TIP} of them its thin tip. */
    private static final int ROWS = H - 1, TIP = 4, TIP_AT = 14;

    private static byte[] grid;

    private FusionTowerShape() {
    }

    /** Role id at (x, y, z); 0 outside the structure or the box. */
    public static int role(int x, int y, int z) {
        if (x < -R || x > R || z < -R || z > R || y < 0 || y >= H) return 0;
        return grid()[idx(x, y, z)];
    }

    private static int idx(int x, int y, int z) {
        return (y * W + (z + R)) * W + (x + R);
    }

    private static synchronized byte[] grid() {
        if (grid == null) grid = build();
        return grid;
    }

    private static byte[] build() {
        byte[] g = new byte[W * W * H];
        for (int z = -R; z <= R; z++)
            for (int x = -R; x <= R; x++) {
                double d = Math.sqrt(x * x + z * z);
                if (d <= BASE_R + 0.4) g[idx(x, 0, z)] = SIDE;
                g[idx(x, 1, z)] = (byte) floor(d);
            }
        tower(g);
        for (int z = -PART_R; z <= PART_R; z++)
            for (int x = -PART_R; x <= PART_R; x++) {
                int off = Math.abs(x) + Math.abs(z);
                // the cross, and the floor that it leaves open; its middle cannot be reached
                if (off <= 1)
                    g[idx(x, CTRL_Y - 1, z)] = (byte) (off == 0 ? FRAME : PART);
                else
                    g[idx(x, CTRL_Y - 2, z)] = PART;
            }
        g[idx(0, CTRL_Y, 0)] = CTRL;
        return g;
    }

    /** The base's upper layer: rings of light and casing round the place in the middle. */
    private static int floor(double d) {
        if (d < 6.4) return FRAME;
        if (Math.abs(d - 7.2) < 0.55) return LIGHT;
        if (Math.abs(d - BASE_R * 0.62) < 0.55) return SIDE;
        if (Math.abs(d - BASE_R * 0.80) < 0.55) return LIGHT;
        if (d > BASE_R - 0.6) return 0;
        return d > BASE_R - 1.7 ? FRAME : BASE;
    }

    /** One tower's profile (distance from the middle, height), laid out in all four directions, three blocks thick. */
    private static void tower(byte[] g) {
        int[][] parts = new int[R + 1][ROWS];
        for (int p = 0; p <= R; p++)
            for (int y = 0; y < ROWS - TIP; y++)
                parts[p][y] = part(p, y);
        // the lights run up behind the inner edge; where it steps back they fill the step, so that they never break
        boolean[][] light = new boolean[R + 1][ROWS];
        for (int y = 2; y < ROWS - TIP - 1; y++) {
            int first = innermost(parts, y) + 1;
            for (int p = first; p <= Math.max(first, innermost(parts, y + 1)); p++)
                light[p][y] = true;
        }
        for (int p = 0; p <= R; p++)
            for (int y = 0; y < ROWS; y++) {
                if (y >= ROWS - TIP) {
                    if (p == TIP_AT) put(g, p, y + 1, 0, FRAME);
                } else if (light[p][y] || inside(parts, p, y)) {
                    put(g, p, y + 1, 0, light[p][y] ? LIGHT : SIDE);
                } else if (parts[p][y] != 0) {
                    for (int t = -1; t <= 1; t++)
                        put(g, p, y + 1, t, parts[p][y]);
                }
            }
    }

    /**
     * What stands at a distance and height: which quarters of the cell (inner / outer, lower / upper) the profile covers, rounded to
     * what can be built. Stairs come back as {@link #STAIRS} for a tower in +x, see {@link #put}.
     */
    private static int part(int p, int y) {
        int covered = 0;
        for (int q = 0; q < 2; q++)
            for (int h = 0; h < 2; h++) {
                double at = p - 0.25 + 0.5 * q, height = y + 0.25 + 0.5 * h;
                if (at >= edge(INSIDE, height) && at <= edge(OUTSIDE, height)) covered |= 1 << (q * 2 + h);
            }
        return switch (covered) {
            case 0 -> 0;
            case 0b0001, 0b0100, 0b0101 -> SLAB_BOTTOM;
            case 0b0010, 0b1000, 0b1010 -> SLAB_TOP;
            case 0b0111 -> STAIRS;          // the outer upper quarter is open: the full side looks in
            case 0b1101 -> STAIRS + 1;
            case 0b1011 -> STAIRS + 4;
            case 0b1110 -> STAIRS + 5;
            default -> FRAME;               // no block is an upright half
        };
    }

    private static int innermost(int[][] parts, int y) {
        for (int p = 0; p <= R; p++)
            if (parts[p][y] != 0) return p;
        return 0;
    }

    /** Whole, with whole blocks on all four sides: a tower's side wall, one block deeper than its frame. */
    private static boolean inside(int[][] parts, int p, int y) {
        return p > 0 && p < R && y > 0 && y < ROWS - 1 && parts[p][y] == FRAME && parts[p - 1][y] == FRAME && parts[p + 1][y] == FRAME
                && parts[p][y - 1] == FRAME && parts[p][y + 1] == FRAME;
    }

    private static void put(byte[] g, int p, int y, int t, int role) {
        // half a block of tower over half a block of floor cannot be built: a whole one
        if (role >= SLAB_BOTTOM && g[idx(p, y, t)] != 0) role = FRAME;
        g[idx(p, y, t)] = (byte) role;
        g[idx(-p, y, t)] = (byte) turned(role, 1, 0);
        g[idx(t, y, p)] = (byte) turned(role, 2, 3);
        g[idx(t, y, -p)] = (byte) turned(role, 3, 2);
    }

    /** Stairs of the +x tower for another one: {@code in} and {@code out} are the ways to and from the middle there. */
    private static int turned(int role, int in, int out) {
        if (role < STAIRS) return role;
        int i = role - STAIRS;
        return STAIRS + (i & 4) + ((i & 1) == 0 ? in : out);
    }

    /** A profile's edge at a height, straight between the given heights. */
    private static double edge(double[] at, double height) {
        for (int i = 1; i < HEIGHTS.length; i++)
            if (height <= HEIGHTS[i])
                return at[i - 1] + (at[i] - at[i - 1]) * (height - HEIGHTS[i - 1]) / (HEIGHTS[i] - HEIGHTS[i - 1]);
        return at[at.length - 1];
    }

    private static double[] scaled(double... v) {
        for (int i = 0; i < v.length; i++) v[i] *= SCALE;
        return v;
    }
}
