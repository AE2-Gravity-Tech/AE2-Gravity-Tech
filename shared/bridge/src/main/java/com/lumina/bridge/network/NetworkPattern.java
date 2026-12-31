package com.lumina.bridge.network;

import com.lumina.bridge.key.Key;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/** One pattern on an ME network, read out of whatever the version keeps it in. */
public interface NetworkPattern {
    enum Kind {
        /** a recipe of the game that AE2 looked up itself: what it says it makes is true */
        RECIPE,
        /** what the player wrote for a machine */
        PROCESSING,
        /** another mod's own kind */
        OTHER
    }

    record Stack(Key key, long amount) {
    }

    /**
     * One slot of the pattern, for one run.
     *
     * @param options      what may go in, the pattern's own choice first
     * @param left         what crafting leaves of that choice (a bucket; the thing itself when it is not used up), or null
     * @param perOperation how much of it AE2 moves for one unit of energy
     */
    record Input(List<Stack> options, @Nullable Key left, long perOperation) {
    }

    /** The version's own object: equal for the same pattern, handed back to the bridge and never looked into elsewhere. */
    Object source();

    Kind kind();

    /** Slot by slot: a run's materials are handed over in this order. */
    List<Input> inputs();

    List<Stack> outputs();

    /** What it takes as the player wrote it: slots with the same material stay apart, although {@link #inputs} may put them together. */
    default List<Stack> slots() {
        List<Stack> out = new ArrayList<>();
        for (Input in : inputs())
            out.add(in.options().get(0));
        return out;
    }

    /** The encoded pattern; null when it has none. */
    default @Nullable Key item() {
        return null;
    }
}
