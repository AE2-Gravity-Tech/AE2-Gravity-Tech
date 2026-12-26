package com.lumina.ae2_gvt.factory;

/** What the steps of the parallel cost: {@code first} each, and after every {@code block} of them twice as much each. */
record ParallelCost(long first, int block) {
    /** What the steps are paid for: the runs a line does at once. */
    static long runs(int steps) {
        return steps >= 63 ? Long.MAX_VALUE : 1L << steps;
    }

    /** Beyond this the cost is more than an amount can be: no network could pay it. */
    int lastPayableStep() {
        // the full blocks together: 2^blocks - 1 times the first
        long times = Long.MAX_VALUE / (block * first);
        return block * (63 - Long.numberOfLeadingZeros(times + 1));
    }

    /** What that step, counted from 1, adds to the cost; the most a long can be if it is more than that. */
    long costOfStep(int step) {
        int doubled = (step - 1) / block;
        return doubled >= 63 || first > Long.MAX_VALUE >> doubled ? Long.MAX_VALUE : first << doubled;
    }

    /** All the steps together, up to {@link #lastPayableStep}. */
    long cost(int steps) {
        int blocks = steps / block;
        // the full blocks are 512, 1024, 2048... for 32 and 16
        return ((1L << blocks) - 1) * block * first + (first << blocks) * (steps % block);
    }

    /** The most steps, up to {@code wanted}, that so many gravitons of each kind pay for. */
    int payable(int wanted, long gravitons) {
        int steps = 0, most = Math.min(wanted, lastPayableStep());
        while (steps < most && cost(steps + 1) <= gravitons)
            steps++;
        return steps;
    }
}
