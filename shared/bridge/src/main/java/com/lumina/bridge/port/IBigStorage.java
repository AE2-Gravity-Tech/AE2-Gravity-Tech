package com.lumina.bridge.port;

import com.lumina.bridge.key.Key;

import java.math.BigInteger;
import java.util.function.BiConsumer;

/**
 * Network storage that counts in BigInteger. AE2 still sees it through its long-based MEStorage
 * (amounts saturate there); the twin-star engine talks to it directly, so astronomical amounts go
 * in and out in one call. Implemented by the owner of a grid node; the engine finds it on the grid.
 */
public interface IBigStorage {
    BigInteger getAmount(Key key);

    /** It gives any amount of {@code key} and never has less: no stock to count. */
    default boolean isEndless(Key key) {
        return false;
    }

    /** @return what was (or, simulated, would be) taken in */
    BigInteger insertBig(Key key, BigInteger amount, boolean simulate);

    /** @return what was (or, simulated, would be) taken out */
    BigInteger extractBig(Key key, BigInteger amount, boolean simulate);

    void forEachStored(BiConsumer<Key, BigInteger> action);
}
