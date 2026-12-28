package com.lumina.bridge.network;

import com.lumina.bridge.key.Key;

import java.util.Map;
import java.util.function.BiConsumer;

/** How the engine would make something, as an order screen shows it. AE2 counts in longs: larger amounts stop at the largest long. */
public interface NetworkOrder {
    Key what();

    long amount();

    /** Nothing is missing. */
    boolean isComplete();

    /** How much of the hub's capacity it takes. */
    long size();

    /** What it takes out of the network. */
    void used(BiConsumer<Key, Long> each);

    void missing(BiConsumer<Key, Long> each);

    /** All it makes, what is made on the way too. */
    void made(BiConsumer<Key, Long> each);

    /** How often each pattern is used, by {@link NetworkPattern#source()}. */
    Map<Object, Long> runs();
}
