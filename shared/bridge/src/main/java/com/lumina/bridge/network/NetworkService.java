package com.lumina.bridge.network;

import com.lumina.bridge.data.Data;
import com.lumina.bridge.key.Key;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.Future;
import java.util.function.BiConsumer;

/** The engine on one network, as the bridge calls it: for AE2's network, and for AE2's own screens. Server thread only. */
public interface NetworkService {
    void added(NetworkHost host);

    /** Its jobs go with it. */
    void removed(NetworkHost host);

    /** The jobs to save with the host's block; null when they are not its or there are none. */
    @Nullable Data jobsOf(NetworkHost host);

    /** The host's block is broken: all its jobs end, back into the network, and to {@code rest} what does not fit there. */
    void broken(NetworkHost host, BiConsumer<Key, Long> rest);

    /** Once a tick. */
    void tick();

    /** Something comes into the network: returns how much of it jobs wait for and take. */
    long insert(Key key, long amount, boolean simulate);

    // ── orders ──

    /** The network has a hub that works: orders of players are the engine's then. */
    boolean hasHub();

    /**
     * How to make it with what the network has now; made in the background.
     *
     * @param bestEffort as many as there is material for
     */
    Future<? extends NetworkOrder> order(Key what, long amount, boolean bestEffort);

    /** What came of starting an order. */
    record Submitted(@Nullable NetworkJob job, @Nullable Refusal refusal) {
    }

    /**
     * @param player  who ordered it, or null
     * @param anyway  although materials are missing: they are taken when they turn up in the network
     */
    Submitted submit(NetworkOrder order, @Nullable UUID player, boolean anyway);

    List<? extends NetworkJob> jobs();

    /** How much of it jobs wait for. */
    long requested(Key key);

    /** What the hub can still hold; the largest long when that is without limit. */
    long freeCapacity();

    /** Runs a tick each job may have; the largest int when that is without limit. */
    int parallelism();
}
