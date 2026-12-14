package com.lumina.ae2_gvt.storage;

/** Adding to one of AE2's long counts without running past either end. */
public final class SaturatingCount {
    private SaturatingCount() {
    }

    /** The part of {@code amount} that still fits on top of {@code count}. */
    public static long fitting(long count, long amount) {
        long sum = count + amount;
        if (((count ^ sum) & (amount ^ sum)) >= 0)
            return amount;
        return (amount > 0 ? Long.MAX_VALUE : Long.MIN_VALUE) - count;
    }
}
