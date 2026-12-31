package com.lumina.ae2_gvt.fusion;

import com.lumina.ae2_gvt.Settings;

/** The numbers of the star: how hot it gets of what is burnt, what comes back, and its colour. */
final class Plasma {
    /** Kelvin without any energy, and for each FE a tick that is burnt. */
    static double ambient() {
        return Settings.FUSION_AMBIENT.real();
    }

    private static double kelvinPerFe() {
        return Settings.FUSION_KELVIN_PER_FE.real();
    }

    /** Kelvin, then red, green, blue; far stronger than those of real stars. */
    private static final double[][] COLOURS = {{1500, 200, 30, 10}, {3000, 255, 90, 20}, {5000, 255, 190, 60}, {8000, 255, 245, 210}, {12000, 150, 220, 255}, {20000, 60, 120, 255},
            {40000, 110, 50, 255}, {80000, 170, 40, 255}};

    private Plasma() {
    }

    /** Where it settles. */
    static double settles(long burnt) {
        return ambient() + burnt * kelvinPerFe();
    }

    /** What has to be burnt in a tick to hold it. */
    static long burntFor(double kelvin) {
        return Math.max(0, Math.round((kelvin - ambient()) / kelvinPerFe()));
    }

    static double next(double now, double goal) {
        double next = now + (goal - now) * Settings.FUSION_HEATING_RATE.real();
        // that way alone never arrives, and a target of just what a reaction needs has to
        return Math.abs(goal - next) < 1 ? goal : next;
    }

    /** FE a tick that come back of what is burnt: that once, and for each of the reactions its gain on top. */
    static long given(long burnt, long runs, Reaction reaction) {
        double all = burnt * (runs * (reaction.power() - 1) + 1), needed = Math.max(0, reaction.temperature() - ambient()) / kelvinPerFe();
        return (long) Math.max(0, Math.min(all, Settings.FUSION_OUTPUT_LIMIT.real() * needed * reaction.power()));
    }

    static int colour(double kelvin) {
        double k = Math.max(COLOURS[0][0], Math.min(COLOURS[COLOURS.length - 1][0], kelvin));
        int i = 0;
        while (i < COLOURS.length - 2 && k > COLOURS[i + 1][0])
            i++;
        double[] a = COLOURS[i], b = COLOURS[i + 1];
        double t = Math.log(k / a[0]) / Math.log(b[0] / a[0]);
        int rgb = 0;
        for (int c = 1; c <= 3; c++)
            rgb = rgb << 8 | (int) Math.round(a[c] + (b[c] - a[c]) * t);
        return rgb;
    }
}
