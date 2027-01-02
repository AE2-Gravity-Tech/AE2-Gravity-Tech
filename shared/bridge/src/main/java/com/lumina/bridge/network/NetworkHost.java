package com.lumina.bridge.network;

import com.lumina.bridge.data.Data;
import com.lumina.bridge.key.Key;
import org.jetbrains.annotations.Nullable;

import java.math.BigInteger;
import java.util.List;

/** What puts the engine on a network: the hub's block. The first one on a network has the jobs. */
public interface NetworkHost {
    /** White hole: runs a tick each job may have, of any size; null = unlimited. */
    @Nullable BigInteger parallelism();

    /** Black hole: items all running jobs may hold at once, of any size; null = unlimited. */
    @Nullable BigInteger capacity();

    /** Where it stands, to say so; null when that is not known. */
    default com.lumina.bridge.@Nullable Place place() {
        return null;
    }

    /** False while it cannot work (not formed, no units). */
    boolean isActive();

    /** The pattern items it holds itself; only recipes of the game are used of them. */
    default List<Key> patterns() {
        return List.of();
    }

    /** The jobs it is left with when it leaves its network (the chunk unloads, the network splits): it saves them. Null: none. */
    void park(@Nullable Data jobs);

    /** The parked jobs, which it has no more then; null when there are none. */
    @Nullable Data takeParked();

    /** Takes a written pattern to its others; false when it has no room or keeps none. */
    default boolean store(Key pattern) {
        return false;
    }

    /** What the player attached to the network's patterns, kept with the first hub; null when there is nothing. */
    default @Nullable Data patternBook() {
        return null;
    }

    default void patternBook(@Nullable Data book) {
    }

    /** What the network is to have in stock, kept with the first hub; null when there is nothing. */
    default @Nullable Data requests() {
        return null;
    }

    default void requests(@Nullable Data requests) {
    }

    /** The jobs changed: the block has to be saved, or an older state would come back. */
    void changed();
}
