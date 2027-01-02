package com.lumina.bridge.network;

import com.lumina.bridge.content.Text;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.port.Contents;
import com.lumina.bridge.port.PatternSites;
import com.lumina.bridge.port.Power;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;

/** One ME network as the engine sees it. Server thread only. */
public interface Network {
    /**
     * A pattern the network offers.
     *
     * @param priority the highest of those that offer it
     * @param inHub    a hub offers it: the engine makes it itself
     */
    record Offer(NetworkPattern pattern, int priority, boolean inHub) {
    }

    /** All of them, each once. Costs as much as there are patterns. */
    List<Offer> patterns();

    /** Who takes runs of a pattern. */
    PatternSites sites();

    /** All the network stores, under the hub's name. */
    Contents storage();

    /** Those that count beyond a long; what they hold is in {@link #storage} too, as far as that counts. */
    default List<com.lumina.bridge.port.IBigStorage> bigStorages() {
        return List.of();
    }

    /** Something in the network gives any amount of it. */
    default boolean isEndless(Key key) {
        return false;
    }

    /**
     * A place where a thing lies.
     *
     * @param at      null when that is not known
     * @param look    the cell, or the block a storage bus reads
     * @param outside it is read out of a block, not kept in a cell
     */
    record Holder(com.lumina.bridge.@Nullable Place at, @Nullable Key look, java.math.BigInteger amount, boolean endless, boolean outside) {
    }

    /** Where it lies. Looks into every cell. */
    default List<Holder> holders(Key key) {
        return List.of();
    }

    /** Where a machine of the network stands; null when that cannot be told. */
    default com.lumina.bridge.@Nullable Place place(Object machine) {
        return null;
    }

    /** Where its cables and machines are. */
    default java.util.Set<com.lumina.bridge.Place> places() {
        return java.util.Set.of();
    }

    Power power();

    /** The hub's part of the network has power (and a channel, where it needs one). */
    boolean isActive(NetworkHost host);

    /** Has AE2's own CPUs make it, while the network has no hub; null when they cannot be asked now. */
    default @Nullable Craft craft(Key what, long amount) {
        return null;
    }

    /**
     * How much of it all jobs of the network wait for, the engine's and those of AE2's own CPUs; where AE2 only says that some do, the largest long.
     */
    default long requested(Key key) {
        return 0;
    }

    /** Places in the network that work on jobs: AE2's own CPUs and the hub. */
    default int crafters() {
        return 0;
    }

    /** It only stands for something else ({@link com.lumina.bridge.content.ItemSpec#drawnAs}): never a real product or material. */
    default boolean isMark(Key key) {
        return false;
    }

    /** Tell the player who placed an order, if still online. */
    void tell(UUID player, Text message);

    /** The same for what {@link com.lumina.bridge.screen.Beside} shows. */
    default void show(UUID player, Data data) {
    }

    // ── for saving: as the items they are ──

    Data writeKey(Key key);

    /** Null when what it was is not in the game any more. */
    @Nullable Key readKey(Data data);

    @Nullable Data writePattern(Object source);

    /** The pattern's source; the pattern item itself when it cannot be read now, so that it is not lost from the save. Null when the item is gone. */
    @Nullable Object readPattern(Data data);
}
