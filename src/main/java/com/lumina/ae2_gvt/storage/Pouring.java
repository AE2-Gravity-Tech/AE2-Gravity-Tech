package com.lumina.ae2_gvt.storage;

import java.math.BigInteger;
import java.util.Map;
import java.util.function.ToLongBiFunction;

/** Moves exact amounts into something that takes longs. */
final class Pouring {
    private static final BigInteger LONG_MAX = BigInteger.valueOf(Long.MAX_VALUE);

    private Pouring() {
    }

    /**
     * Offers each entry to {@code into}, at most a long at a time, and takes what was accepted out of {@code contents};
     * what is refused stays. Returns whether anything went.
     */
    static <K> boolean pour(Map<K, BigInteger> contents, ToLongBiFunction<K, Long> into) {
        boolean moved = false;
        for (K key : contents.keySet().toArray((K[]) new Object[0])) {
            BigInteger have = contents.get(key);
            long taken = into.applyAsLong(key, have.min(LONG_MAX).longValue());
            if (taken <= 0)
                continue;
            moved = true;
            BigInteger left = have.subtract(BigInteger.valueOf(taken));
            if (left.signum() > 0)
                contents.put(key, left);
            else
                contents.remove(key);
        }
        return moved;
    }
}
