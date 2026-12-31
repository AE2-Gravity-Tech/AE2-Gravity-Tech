package com.lumina.ae2_gvt.annihilation;

import java.util.Random;

/** Smooth noise in space, from -1 to 1: the same in every version, unlike the games' own. */
public final class Simplex {
    private static final int[][] SLOPES = {{1, 1, 0}, {-1, 1, 0}, {1, -1, 0}, {-1, -1, 0}, {1, 0, 1}, {-1, 0, 1}, {1, 0, -1}, {-1, 0, -1}, {0, 1, 1}, {0, -1, 1}, {0, 1, -1}, {0, -1, -1}};
    private final int[] order = new int[512];

    public Simplex(long seed) {
        Random random = new Random(seed);
        int[] all = new int[256];
        for (int i = 0; i < 256; i++)
            all[i] = i;
        for (int i = 255; i > 0; i--) {
            int j = random.nextInt(i + 1), was = all[i];
            all[i] = all[j];
            all[j] = was;
        }
        for (int i = 0; i < 512; i++)
            order[i] = all[i & 255];
    }

    private static int floor(double v) {
        int i = (int) v;
        return v < i ? i - 1 : i;
    }

    private double corner(int hash, double x, double y, double z) {
        double t = 0.6 - x * x - y * y - z * z;
        if (t < 0)
            return 0;
        int[] slope = SLOPES[hash % 12];
        return t * t * t * t * (slope[0] * x + slope[1] * y + slope[2] * z);
    }

    public double at(double x, double y, double z) {
        double skew = (x + y + z) / 3;
        int i = floor(x + skew), j = floor(y + skew), k = floor(z + skew);
        double back = (i + j + k) / 6.0, x0 = x - i + back, y0 = y - j + back, z0 = z - k + back;
        int i1 = x0 >= y0 && x0 >= z0 ? 1 : 0, j1 = y0 > x0 && y0 >= z0 ? 1 : 0, k1 = 1 - i1 - j1;
        int i2 = x0 < y0 && x0 < z0 ? 0 : 1, j2 = y0 <= x0 && y0 < z0 ? 0 : 1, k2 = 2 - i2 - j2;
        int a = i & 255, b = j & 255, c = k & 255;
        return 32 * (corner(order[a + order[b + order[c]]], x0, y0, z0)
                + corner(order[a + i1 + order[b + j1 + order[c + k1]]], x0 - i1 + 1 / 6.0, y0 - j1 + 1 / 6.0, z0 - k1 + 1 / 6.0)
                + corner(order[a + i2 + order[b + j2 + order[c + k2]]], x0 - i2 + 1 / 3.0, y0 - j2 + 1 / 3.0, z0 - k2 + 1 / 3.0)
                + corner(order[a + 1 + order[b + 1 + order[c + 1]]], x0 - 0.5, y0 - 0.5, z0 - 0.5));
    }
}
