package com.lumina.ae2_gvt.elevator;

/**
 * The space elevator's shape: 160 tall and 81 across, a smaller take (2026-12-25) on the 319-tall one of 2026-11-06 with the same
 * parts.
 * <p>
 * Coordinates: x and z from -40 to 40 round the tower's axis (x east, z south), y from 0 (the bottom layer) to 159. Each cell
 * holds a role id; 0 = not part of the structure.
 * <ul>
 *   <li>base: an outer ring hall (r31..39) on the ground and an inner one (r12..18) on a podium 5 tall (r20), a door 3 wide and
 *       3 tall through each on all four sides, and slab ramps up the podium</li>
 *   <li>four legs on the diagonals, each growing out of three feet on the outer hall's roof, curving in and ending round the
 *       spire without touching it</li>
 *   <li>the core (9x9, then 7x7), hollow, and the spire; a lower and an upper ring, both inside the legs</li>
 * </ul>
 * Every pattern is mirror- and 90-degree-symmetric; only the controller, on the core's south face, breaks it.
 */
public final class SpaceElevatorShape {
    public static final int R = 40, W = 2 * R + 1, H = 160;
    public static final byte SHELL = 1, DARK = 2, FRAME = 3, LIGHT = 4, SLAB = 5, CTRL = 6;
    /** Role names, by id (index 0 unused). */
    public static final String[] ROLE_NAMES = {null, "shell", "dark", "frame", "light", "slab", "controller"};

    private static final int OUTER_IN = 31, OUTER_OUT = 39, PODIUM_R = 20, PODIUM = 5, INNER_IN = 12, INNER_OUT = 18;
    private static final int CORE = 4, CORE_UPPER = 3;
    private static final int LOWER_Y = 36, LOWER_IN = 12, LOWER_OUT = 18, UPPER_Y = 106, UPPER_IN = 7, UPPER_OUT = 11;
    /** Where the 7x7 core ends, and where the spire's 5x5 foot does. */
    private static final int CORE_TOP = 122, SPIRE_FOOT_TOP = 139;
    private static final int LEG_BOTTOM = 6, LEG_TOP = 142, FEET_H = 11;
    private static final double LEG_R = 34, LEG_R_UPPER = 15, LEG_R_TOP = 7.6;
    /** The controller's cell. */
    public static final int CTRL_X = 0, CTRL_Y = PODIUM + 1, CTRL_Z = CORE;

    private static byte[] grid;

    private SpaceElevatorShape() {
    }

    /** Role id at (x, y, z); 0 outside the structure or the box. */
    public static int role(int x, int y, int z) {
        if (x < -R || x > R || z < -R || z > R || y < 0 || y >= H) return 0;
        return grid()[(y * W + (z + R)) * W + (x + R)];
    }

    /** Whether an assembly may stand in for the casing here: the lowest rows of the core's front, either side of the controller. */
    static boolean takesAssembly(int x, int y, int z) {
        return z == CTRL_Z && Math.abs(x) < CORE && y >= CTRL_Y && y < CTRL_Y + 3 && role(x, y, z) == DARK;
    }

    private static synchronized byte[] grid() {
        if (grid == null) grid = new Gen().run();
        return grid;
    }

    /** Which cells of a layer: see {@link Cell}. */
    private interface Where {
        boolean at(Cell c);
    }

    /** A column of the box, folded onto one eighth of it, so whatever is asked of it is symmetric. */
    private static final class Cell {
        /** distance from the axis; the larger and the smaller of |x| and |z| */
        final double d;
        final int max, min;
        /** along a leg's diagonal and across it */
        final double along, across;

        Cell(int x, int z) {
            int ax = Math.abs(x), az = Math.abs(z);
            d = Math.sqrt(x * x + z * z);
            max = Math.max(ax, az);
            min = Math.min(ax, az);
            along = (ax + az) / Math.sqrt(2);
            across = Math.abs(ax - az) / Math.sqrt(2);
        }

        boolean ring(int r) {
            return Math.abs(d - r) < 0.5;
        }

        boolean band(int in, int out) {
            return d >= in - 0.5 && d < out + 0.5;
        }

        /** Distance to the nearest of {@code n} pillars spread round a circle; {@code shift} 0.5 puts a gap on the axes. */
        double toPillar(int r, int n, double shift) {
            double f = StrictMath.atan2(min, max) / (2 * Math.PI) * n + shift;
            f -= Math.floor(f);
            return Math.min(f, 1 - f) * 2 * Math.PI * r / n;
        }
    }

    private static final class Gen {
        final byte[] g = new byte[W * W * H];
        final Cell[] cells = new Cell[W * W];

        Gen() {
            for (int z = -R; z <= R; z++)
                for (int x = -R; x <= R; x++) cells[(z + R) * W + x + R] = new Cell(x, z);
        }

        void put(int y, int role, Where where) {
            for (int i = 0; i < cells.length; i++)
                if (where.at(cells[i])) g[y * W * W + i] = (byte) role;
        }

        void hall(int in, int out, int y0, int height, int windows) {
            put(y0, DARK, c -> c.band(in, out));
            for (int r : new int[]{in, out}) {
                int n = r == out ? windows : windows - 8;
                for (int h = 1; h < height; h++) {
                    put(y0 + h, SHELL, c -> c.ring(r));
                    if (h >= 2 && h <= height - 2) put(y0 + h, LIGHT, c -> c.ring(r) && c.toPillar(r, n, 0.5) > 1.2);
                }
            }
            put(y0 + height, DARK, c -> c.band(in, out));
            put(y0 + height, SHELL, c -> c.ring(in) || c.ring(out));
            for (int h = 1; h < 4; h++) put(y0 + h, 0, c -> c.min <= 1 && c.d >= in - 1 && c.d <= out + 1);
            for (int h = 1; h < height; h++) put(y0 + h, SHELL, c -> c.min == 2 && (c.ring(in) || c.ring(out)));
        }

        void base() {
            put(0, DARK, c -> c.d < OUTER_OUT + 0.5);
            put(0, LIGHT, c -> Math.abs(c.d - (PODIUM_R + 8 + OUTER_IN) / 2.0) < 0.5);
            hall(OUTER_IN, OUTER_OUT, 0, 5, 24);
            for (int y = 1; y <= PODIUM; y++) {
                put(y, y == PODIUM ? DARK : 0, c -> c.d < PODIUM_R + 0.5);
                put(y, y == 1 || y == PODIUM ? SHELL : y == (PODIUM + 1) / 2 ? LIGHT : DARK, c -> c.ring(PODIUM_R));
            }
            // the ramps: half a block up for each block in
            for (int i = 0; i < 2 * PODIUM; i++) {
                int r = PODIUM_R + 2 * PODIUM - i, full = (i + 1) / 2;
                Where step = c -> c.min <= 1 && c.max == r;
                for (int y = 1; y <= full; y++) put(y, SHELL, step);
                if (i % 2 == 0) put(full + 1, SLAB, step);
            }
            hall(INNER_IN, INNER_OUT, PODIUM, 5, 16);
        }

        void core() {
            for (int y = PODIUM + 1; y < H; y++) {
                int h = y <= LOWER_Y + 4 ? CORE : y <= CORE_TOP ? CORE_UPPER : y <= SPIRE_FOOT_TOP ? CORE_UPPER - 1 : 0;
                if (h == 0) {
                    put(y, (y - CORE_TOP) % 6 != 0 || y == H - 1 ? LIGHT : SHELL, c -> c.max == 0);
                    continue;
                }
                boolean floor = y % 12 == 0 || y == LOWER_Y + 4 || y == CORE_TOP || y == SPIRE_FOOT_TOP;
                put(y, floor ? DARK : 0, c -> c.max <= h);
                put(y, DARK, c -> c.max == h);
                put(y, SHELL, c -> c.max == h && c.min == h);
                put(y, LIGHT, c -> c.max == h && c.min == 0);
                if (y % 12 == 0) put(y, SHELL, c -> c.max == h);
            }
            for (int[] collar : new int[][]{{CORE_TOP + 3, CORE_UPPER + 3}, {SPIRE_FOOT_TOP, CORE_UPPER + 1}}) {
                put(collar[0], FRAME, c -> c.d < collar[1] + 0.5 && c.max > 1);
                put(collar[0], SHELL, c -> c.ring(collar[1]));
            }
        }

        /** How far out a leg is: falling off exponentially to the upper ring, then bending in over the spire. */
        static double legR(int y) {
            if (y > UPPER_Y) {
                double t = (double) (y - UPPER_Y) / (LEG_TOP - UPPER_Y);
                return LEG_R_UPPER - (LEG_R_UPPER - LEG_R_TOP) * t * t;
            }
            double s = (double) (y - LEG_BOTTOM) / (UPPER_Y - LEG_BOTTOM), e = StrictMath.exp(-3);
            return LEG_R_UPPER + (LEG_R - LEG_R_UPPER) * (StrictMath.exp(-3 * s) - e) / (1 - e);
        }

        void legs() {
            for (int y = LEG_BOTTOM; y <= LEG_TOP; y++) {
                double r = legR(y);
                if (y < LEG_BOTTOM + FEET_H) {
                    double u = (double) (y - LEG_BOTTOM) / FEET_H, apart = 1 - u * u * (3 - 2 * u);
                    boolean foot = y < LEG_BOTTOM + 2;
                    double half = foot ? 1.5 + 0.7 : 1.5;
                    put(y, !foot && y % 3 == 0 ? DARK : SHELL, c -> {
                        double q = c.along - r;
                        return Math.max(Math.abs(q - 3 * apart), c.across) <= half
                                || Math.max(Math.abs(q + 2.5 * apart), Math.abs(c.across - 5 * apart)) <= half;
                    });
                    continue;
                }
                double w = y < LOWER_Y + 6 ? 2.5 : y < UPPER_Y ? 1.875 : 1, deep = y < UPPER_Y ? 1 : 0.8;
                Where leg = c -> c.across <= w + 0.5 && Math.abs(c.along - r) <= deep + 0.5;
                put(y, FRAME, leg);
                put(y, SHELL, c -> leg.at(c) && c.across > w - 0.5);
                put(y, LIGHT, c -> leg.at(c) && c.across < 0.8 && c.along > r);
                if (y % 12 == 0) put(y, SHELL, leg);
            }
            double end = legR(LEG_TOP);
            put(LEG_TOP, LIGHT, c -> Math.hypot(c.along - end, c.across) < 1.2);
        }

        /** One of the two rings, with the spokes to the core and the braces to the legs. */
        void ring(int y0, int in, int out, int pillars) {
            put(y0 - 2, DARK, c -> c.band(in, out));
            put(y0 + 2, SHELL, c -> c.band(in, out));
            put(y0 + 3, FRAME, c -> c.ring(out));
            for (int r : new int[]{in, out}) {
                for (int y = -1; y <= 1; y++) put(y0 + y, y == 0 ? LIGHT : SHELL, c -> c.ring(r));
                put(y0, SHELL, c -> c.ring(r) && c.toPillar(r, pillars, 0) < 0.8);
            }
            Where spoke = c -> (c.min <= 1 || c.across <= 1.2) && c.d < in - 0.4 && c.max > CORE_UPPER;
            put(y0 - 1, DARK, spoke);
            put(y0, FRAME, c -> spoke.at(c) && (c.min == 1 || Math.abs(c.across - 1) < 0.5));
            double leg = legR(y0);
            Where brace = c -> c.across <= 1.2 && c.d > out + 0.4 && c.along < leg - 0.5;
            put(y0, DARK, brace);
            put(y0 - 1, FRAME, c -> brace.at(c) && c.across < 0.6);
        }

        byte[] run() {
            base();
            core();
            legs();
            ring(LOWER_Y, LOWER_IN, LOWER_OUT, 16);
            ring(UPPER_Y, UPPER_IN, UPPER_OUT, 8);
            g[(CTRL_Y * W + (CTRL_Z + R)) * W + (CTRL_X + R)] = CTRL;
            return g;
        }
    }
}
