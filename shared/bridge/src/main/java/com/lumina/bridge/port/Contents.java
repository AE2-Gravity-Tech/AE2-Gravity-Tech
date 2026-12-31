package com.lumina.bridge.port;

import com.lumina.bridge.key.Key;

import java.util.function.BiConsumer;

/** A container without slots: another kind of thing than items and fluids (Mekanism's chemicals), or one that takes any amount at once. */
public interface Contents {
    void forEach(BiConsumer<Key, Long> each);

    long insert(Key key, long amount, boolean simulate);

    long extract(Key key, long amount, boolean simulate);

    /** It gives any amount of it and never has less. */
    default boolean isEndless(Key key) {
        return false;
    }
}
