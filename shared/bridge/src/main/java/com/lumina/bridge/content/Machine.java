package com.lumina.bridge.content;

import com.lumina.bridge.Face;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.port.FluidTanks;
import com.lumina.bridge.port.ItemSlots;
import org.jetbrains.annotations.Nullable;

import java.util.function.BiConsumer;

/** What stands in one placed block. Written once; the version's block entity only passes calls on. Server thread only. */
public interface Machine {
    /** What {@link #save} wrote; empty when it was just placed. */
    default void load(Data saved) {
    }

    default void save(Data out) {
    }

    /** It is in the world now: placed, or its chunk loaded. After {@link #load}. */
    default void started() {
    }

    /** Its chunk unloads or it is gone; {@link #save} is still asked after an unload. Not when the whole server ends. */
    default void stopped() {
    }

    /** Ticks from one {@link #tick} to the next; 0 = never. */
    default int every() {
        return 0;
    }

    default void tick() {
    }

    /** Broken: what falls out besides the block. Before {@link #stopped}. */
    default void broken(BiConsumer<Key, Long> drops) {
    }

    /** Right click; true when it did something. */
    default boolean used(Player player, Face face) {
        return false;
    }

    /** What hoppers and pipes see at a side; the same one each time. Null for nothing. */
    default @Nullable ItemSlots slots(@Nullable Face side) {
        return null;
    }

    /** The same for fluids. */
    default @Nullable FluidTanks tanks(@Nullable Face side) {
        return null;
    }
}
