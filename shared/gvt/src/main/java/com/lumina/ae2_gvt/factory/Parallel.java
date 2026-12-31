package com.lumina.ae2_gvt.factory;

import com.lumina.ae2_gvt.Settings;
import java.math.BigInteger;

/**
 * The large factory's parallel: doubled with every step the player sets, without a limit, and what it costs of each kind of graviton in a tick the machine
 * runs. The first 16 steps cost 32 more each, the next 16 twice that, and so on.
 */
final class Parallel {
    private static long first() {
        return Settings.PARALLEL_COST.whole();
    }

    static int block() {
        return Settings.PARALLEL_DOUBLING.number();
    }

    /** Beyond this the cost is more than an amount can be: no network could pay it. The full blocks together are 2^blocks - 1 times the first. */
    static int last() {
        return block() * (63 - Long.numberOfLeadingZeros(Long.MAX_VALUE / (block() * first()) + 1));
    }

    private Parallel() {
    }

    /** Runs of a recipe a line does at once; an order never has more than a long. */
    static long runs(int steps) {
        return steps >= 63 ? Long.MAX_VALUE : 1L << steps;
    }

    /** As {@link #runs}, exact. */
    static BigInteger exact(int steps) {
        return BigInteger.ONE.shiftLeft(steps);
    }

    /** What that step, counted from 1, adds to the cost; the most a long can be if it is more than that. */
    static long costOfStep(int step) {
        int doubled = (step - 1) / block();
        return doubled >= 63 || first() > Long.MAX_VALUE >> doubled ? Long.MAX_VALUE : first() << doubled;
    }

    /** Gravitons, and as many anti-gravitons, for a tick; up to {@link #last}. */
    static long cost(int steps) {
        int blocks = steps / block();
        return ((1L << blocks) - 1) * block() * first() + (first() << blocks) * (steps % block());
    }

    /** The most steps, up to {@code wanted}, that so many gravitons of each kind pay for. */
    static int payable(int wanted, long gravitons) {
        int steps = 0;
        while (steps < Math.min(wanted, last()) && cost(steps + 1) <= gravitons)
            steps++;
        return steps;
    }
}
