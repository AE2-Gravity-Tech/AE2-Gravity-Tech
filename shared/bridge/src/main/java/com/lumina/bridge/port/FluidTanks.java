package com.lumina.bridge.port;

import com.lumina.bridge.key.Key;
import org.jetbrains.annotations.Nullable;

/** The tanks a block shows at one of its sides (or at none), as {@link ItemSlots} for fluids. Amounts are in thousandths of a bucket. */
public interface FluidTanks {
    int size();

    @Nullable Key key(int tank);

    int amount(int tank);

    /** Whether the tank would let in what is in it now. Only asked for a tank that is not empty. */
    boolean accepts(int tank);

    int fill(Key key, int amount, boolean simulate);

    int drain(Key key, int amount, boolean simulate);

    Object source();
}
