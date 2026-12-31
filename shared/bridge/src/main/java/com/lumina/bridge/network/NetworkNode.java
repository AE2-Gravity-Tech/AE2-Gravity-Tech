package com.lumina.bridge.network;

import com.lumina.bridge.port.ItemSlots;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** A block of ours in an ME network. Gone with the machine that has it: then it is in no network and joined to nothing. */
public interface NetworkNode {
    /**
     * @param cables  cables and AE2's blocks beside it reach it
     * @param channel needs one
     * @param dense   lets 32 channels through instead of 8
     * @param source  what it adds to its network; null for nothing
     * @param only    cables reach it at that side alone; null for all
     */
    record Spec(boolean cables, boolean channel, boolean dense, @Nullable Source source, com.lumina.bridge.@Nullable Face only) {
        public Spec(boolean cables, boolean channel, boolean dense, @Nullable Source source) {
            this(cables, channel, dense, source, null);
        }

        /** One side of a block whose sides are not joined, for 32 channels. */
        public static Spec side(com.lumina.bridge.Face side) {
            return new Spec(true, false, true, null, side);
        }


        public Spec(boolean cables, boolean channel, boolean dense) {
            this(cables, channel, dense, null);
        }
    }

    /**
     * @param storage      lies in the network as what a drive holds does
     * @param endlessPower the network never runs out of it
     */
    record Source(com.lumina.bridge.port.Contents storage, boolean endlessPower) {
    }

    /** The networks of both would go on once they are joined: not two that each have an ME controller. */
    boolean mayLink(NetworkNode other);

    /** Joins two of ours without a cable; true when they are joined now. */
    boolean link(NetworkNode other);

    void unlink(NetworkNode other);

    /** Joins it with the ME controller there; false when it cannot be now. */
    default boolean linkTo(com.lumina.bridge.port.World world, com.lumina.bridge.Pos controller) {
        return false;
    }

    /** Ends what {@link #link} and {@link #linkTo} made. */
    default void unlinkAll() {
    }

    boolean isLinked(NetworkNode other);

    /** Has a channel, or needs none. */
    boolean hasChannel();

    /** Power, a channel where it needs one, and the network is up. */
    boolean isActive();

    /** The engine of the network it is in; null when it is in none. */
    @Nullable NetworkService service();

    /** The pattern slots of its network that AE2's pattern (interface) terminal shows, one for each provider; without ours. */
    List<ItemSlots> shelves();
}
