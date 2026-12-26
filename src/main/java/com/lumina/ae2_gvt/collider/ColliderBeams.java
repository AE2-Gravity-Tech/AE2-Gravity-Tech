package com.lumina.ae2_gvt.collider;

/**
 * What moves in a graviton collider at work, as soft round sprites for its renderer. Black cores shoot dark particles and white
 * ones bright particles round the ring's hollow; they meet behind the glass in the middle of each side, front and back in turn with
 * left and right. The splinters fly in through the inner glass and feed what floats in the ring's middle: a dark ball for gravitons, a bright one for
 * antigravitons.
 * <p>
 * Coordinates: from the ring's middle, for a controller on the +z side. Nothing of Minecraft in here.
 */
public final class ColliderBeams {
    /** Kinds of sprite, as collider_glow.fsh draws them. */
    public static final int GLOW = 0, DARK = 1, BRIGHT = 2, WAVE = 3;
    /** Products, as bits. */
    public static final int GRAVITON = 1, ANTIGRAVITON = 2;
    public static final int VIOLET = 0x9A5CFF, ICE = 0xBFEFFF;

    /** Ticks from one shot of a side to its next, and when in that time the particles meet. */
    private static final double PERIOD = 32, MEET = 0.55;
    /** Where a flying splinter arrives, in the same time (into the next shot). */
    private static final double ARRIVE = 1.0;
    private static final int TAIL = 9, SPLINTERS = 6, SPLINTER_TAIL = 7;
    private static final double SPACING = 0.11, BALL = 0.78, APART = 1.15;

    /** From the face of the core at (4, 4) through the hollow to the middle of the side z = 6; the cells touch only by their edges twice. */
    private static final double[][] WAY = smooth(smooth(new double[][] {{3.5, 4.5}, {3, 5}, {2, 5}, {1.5, 5.5}, {1, 6}, {0, 6}}));
    private static final double LENGTH = length();

    public interface Sprites {
        void add(double x, double y, double z, double radius, int kind, int rgb, double alpha);
    }

    private ColliderBeams() {
    }

    /** @param strength 0 to 1, how far it has started up */
    public static void draw(double ticks, int products, double strength, Sprites to) {
        for (int side = 0; side < 4; side++) {
            double shot = ticks / PERIOD + (side & 1) * 0.5, t = shot - Math.floor(shot);
            long number = (long) Math.floor(shot) * 4 + side;
            for (int half = 0; half < 2; half++)
                beam(side, half, t, strength, to);
            if (t >= MEET)
                hit(side, (t - MEET) / (1 - MEET), strength, to);
            if (t >= MEET)
                splinters(side, number, (t - MEET) / (ARRIVE - MEET), products, strength, to);
        }
        middle(ticks, products, strength, to);
    }

    // ── in the hollow ──

    private static void beam(int side, int half, double t, double strength, Sprites to) {
        // the cores at (4, 4) and (-4, -4) are white, the other two black; sides are quarter turns of z = 6
        boolean dark = (side + half & 1) == 1;
        int rgb = dark ? VIOLET : ICE;
        for (double s = 0; s <= LENGTH; s += SPACING) {
            double[] p = place(side, half, s);
            to.add(p[0], 0, p[1], 0.17, GLOW, rgb, 0.20 * strength);
        }
        if (t >= MEET)
            return;
        double run = t / MEET, head = LENGTH * run * run;
        for (int i = TAIL; i >= 0; i--) {
            double s = head - i * (0.05 + 0.13 * run);
            if (s < 0) continue;
            double[] p = place(side, half, s);
            double fade = 1 - i / (TAIL + 1.0);
            if (i == 0)
                to.add(p[0], 0, p[1], 0.34, dark ? DARK : BRIGHT, rgb, strength);
            else
                to.add(p[0], 0, p[1], 0.12 + 0.16 * fade, GLOW, rgb, 0.75 * fade * strength);
        }
    }

    private static void hit(int side, double since, double strength, Sprites to) {
        double[] p = turned(side, 0, 6);
        double flash = Math.pow(1 - since, 3);
        to.add(p[0], 0, p[1], 0.8 + 1.4 * since, GLOW, 0xFFFFFF, flash * strength);
        to.add(p[0], 0, p[1], 0.35 + 2.1 * (1 - (1 - since) * (1 - since)), WAVE, VIOLET, flash * strength);
    }

    // ── in the open middle ──

    private static void splinters(int side, long number, double since, int products, double strength, Sprites to) {
        for (int i = 0; i < SPLINTERS; i++) {
            boolean dark = products == GRAVITON || products != ANTIGRAVITON && (i & 1) == 0;
            double late = 0.25 * i / SPLINTERS, bow = 0.55 * (hash(number * 31 + i) - 0.5), swing = 1.5 + 0.9 * hash(number * 17 + i);
            for (int j = SPLINTER_TAIL; j >= 0; j--) {
                double e = (since - late) / (1 - late) - j * 0.022;
                if (e <= 0 || e >= 1) continue;
                double r = 6 * (1 - Math.pow(e, 1.5)), turn = swing * e * e * e;
                double[] p = turned(side, r * Math.sin(turn), r * Math.cos(turn));
                double fade = 1 - j / (SPLINTER_TAIL + 1.0);
                to.add(p[0], bow * e * Math.sin(Math.PI * e), p[1], j == 0 ? 0.26 : 0.19 * fade, j == 0 ? dark ? DARK : BRIGHT : GLOW,
                        dark ? VIOLET : ICE, fade * Math.min(1, (1 - e) * 5) * strength);
            }
        }
    }

    private static void middle(double ticks, int products, double strength, Sprites to) {
        // splinters arrive twice a period: the balls swell a little with each
        double beat = ticks / PERIOD * 2, swell = 1 + 0.13 * Math.exp(-6 * (beat - Math.floor(beat)));
        boolean both = products == (GRAVITON | ANTIGRAVITON);
        double turn = ticks / 26;
        for (int kind = 0; kind < 2; kind++) {
            if ((products & 1 << kind) == 0) continue;
            boolean dark = kind == 0;
            double far = both ? APART : 0, x = far * Math.cos(turn + kind * Math.PI), z = far * Math.sin(turn + kind * Math.PI);
            double y = 0.1 * Math.sin(ticks / 17), size = BALL * swell * strength * (both ? 0.8 : 1);
            to.add(x, y, z, size * 2.6, GLOW, dark ? VIOLET : ICE, 0.45 * strength);
            to.add(x, y, z, size * 1.6, dark ? DARK : BRIGHT, dark ? VIOLET : ICE, strength);
            // two motes round it, each on a leaning circle
            for (int mote = 0; mote < 2; mote++)
                for (int j = 6; j >= 0; j--) {
                    double a = (dark ? -1 : 1) * (ticks - j * 0.9) / 7 + mote * Math.PI, r = size * 1.75;
                    to.add(x + r * Math.cos(a), y + r * 0.45 * Math.sin(a + 0.7), z + r * Math.sin(a), 0.16 - 0.014 * j, GLOW,
                            dark ? VIOLET : ICE, (1 - j / 7.0) * strength);
                }
        }
    }

    // ── places ──

    private static double[] place(int side, int half, double s) {
        double left = s * (WAY.length - 1) / LENGTH;     // the points are about evenly apart
        int i = Math.min((int) left, WAY.length - 2);
        double f = left - i, x = WAY[i][0] + (WAY[i + 1][0] - WAY[i][0]) * f, z = WAY[i][1] + (WAY[i + 1][1] - WAY[i][1]) * f;
        return turned(side, half == 0 ? x : -x, z);
    }

    /** Quarter turns from the side z = 6. */
    private static double[] turned(int side, double x, double z) {
        return switch (side) {
            case 0 -> new double[] {x, z};
            case 1 -> new double[] {z, -x};
            case 2 -> new double[] {-x, -z};
            default -> new double[] {-z, x};
        };
    }

    private static double length() {
        double sum = 0;
        for (int i = 1; i < WAY.length; i++)
            sum += Math.hypot(WAY[i][0] - WAY[i - 1][0], WAY[i][1] - WAY[i - 1][1]);
        return sum;
    }

    /** Cuts the corners; the ends stay. */
    private static double[][] smooth(double[][] p) {
        double[][] q = new double[2 * p.length][];
        q[0] = p[0];
        q[q.length - 1] = p[p.length - 1];
        for (int i = 0; i < p.length - 1; i++) {
            q[2 * i + 1] = mix(p[i], p[i + 1], 0.25);
            q[2 * i + 2] = mix(p[i], p[i + 1], 0.75);
        }
        return q;
    }

    private static double[] mix(double[] a, double[] b, double f) {
        return new double[] {a[0] + (b[0] - a[0]) * f, a[1] + (b[1] - a[1]) * f};
    }

    private static double hash(long n) {
        double v = Math.sin(n * 12.9898) * 43758.5453;
        return v - Math.floor(v);
    }
}
