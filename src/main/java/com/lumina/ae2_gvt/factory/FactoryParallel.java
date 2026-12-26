package com.lumina.ae2_gvt.factory;

import com.lumina.ae2_gvt.config.ServerConfig;

import java.math.BigInteger;

/**
 * The large gravity factory's parallel: doubled with every step the player sets, without a limit, and what it costs of
 * each kind of graviton in a tick the machine runs. The first 16 steps cost 32 more each, the next 16 twice that, and
 * so on (both numbers are in the config).
 */
public final class FactoryParallel {
    private FactoryParallel() {
    }

    private static ParallelCost now() {
        return new ParallelCost(ServerConfig.of(ServerConfig.PARALLEL_COST), block());
    }

    /** So many steps cost the same each. */
    public static int block() {
        return ServerConfig.of(ServerConfig.PARALLEL_DOUBLING);
    }

    /** Beyond this the cost is more than an amount can be: no network could pay it. */
    public static int lastPayableStep() {
        return now().lastPayableStep();
    }

    /** Runs of a recipe a line does at once; an order never has more than a long. */
    public static long runs(int steps) {
        return ParallelCost.runs(steps);
    }

    /** As {@link #runs}, exact. */
    public static BigInteger exact(int steps) {
        return BigInteger.ONE.shiftLeft(steps);
    }

    /** What that step, counted from 1, adds to the cost. */
    public static long costOfStep(int step) {
        return now().costOfStep(step);
    }

    /** Gravitons, and as many anti-gravitons, for a tick; a setting from before the config was changed may be past the last step. */
    public static long cost(int steps) {
        ParallelCost now = now();
        return now.cost(Math.min(steps, now.lastPayableStep()));
    }

    /** The most steps, up to {@code wanted}, that so many gravitons of each kind pay for. */
    public static int payable(int wanted, long gravitons) {
        return now().payable(wanted, gravitons);
    }
}
