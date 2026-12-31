package com.lumina.bridge.port;

import com.lumina.bridge.key.Key;

import java.math.BigInteger;
import java.util.LinkedHashMap;
import java.util.Map;

/** Moves exact amounts into something that counts in longs. */
public final class Pouring {
    private static final BigInteger LONG_MAX = BigInteger.valueOf(Long.MAX_VALUE);

    private Pouring() {
    }

    /** At most a long of each; what is refused stays. */
    public static void pour(IBigStorage from, Contents to) {
        Map<Key, BigInteger> all = new LinkedHashMap<>();
        from.forEachStored(all::put);
        all.forEach((key, amount) -> {
            long in = to.insert(key, amount.min(LONG_MAX).longValue(), false);
            if (in > 0)
                from.extractBig(key, BigInteger.valueOf(in), false);
        });
    }
}
