package com.lumina.bridge.port;

import com.lumina.bridge.key.Key;
import org.jetbrains.annotations.Nullable;

/** The item slots a block shows at one of its sides (or at none): only what each slot holds, takes and gives. What a slot is for is worked out above. */
public interface ItemSlots {
    int size();

    /** What lies in the slot, null when it is empty. */
    @Nullable Key key(int slot);

    int count(int slot);

    /** The most the slot holds, whatever the item's own stack size. */
    int limit(int slot);

    /** Whether the slot's own rule lets in what lies in it now. Only asked for a slot that is not empty. */
    boolean accepts(int slot);

    /** Whether the slot's rule lets the item in, if the slot were empty. */
    default boolean takes(int slot, Key key) {
        return insert(slot, key, 1, true) > 0;
    }

    /** Returns how many went in. */
    int insert(int slot, Key key, int amount, boolean simulate);

    /** Into any slot, those that hold it already first; returns how many went in at one go. */
    int insert(Key key, int amount, boolean simulate);

    /** Takes from the slot what lies in it; returns how many came out. */
    int extract(int slot, int amount, boolean simulate);

    /** This and nothing else lies in the slot now, null for nothing; whatever its rules for {@link #extract} are. Only Minecraft 1.7.10's pipes do this. */
    default void set(int slot, @Nullable Key key, int count) {
        extract(slot, count(slot), false);
        if (key != null)
            insert(slot, key, count, false);
    }

    /** The container behind it: the same one seen from two sides counts once. */
    Object source();
}
