package com.lumina.bridge.port;

import com.lumina.bridge.Face;
import com.lumina.bridge.Pos;
import com.lumina.bridge.key.Key;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** The containers of the blocks in one world, as each version has them. {@link ContainerStorage} does the rest. */
public interface Containers {
    /** Null when the block shows no item slots there; {@code face} null: no side. */
    @Nullable ItemSlots items(Pos pos, @Nullable Face face);

    @Nullable FluidTanks fluids(Pos pos, @Nullable Face face);

    /** Something of AE2's own that takes a whole amount of {@code key} at once (an ME interface); null when there is none. */
    @Nullable Contents whole(Pos pos, @Nullable Face face, Key key);

    /** What the block holds besides items and fluids, at {@code face}; {@code givesOnly}: only what can be taken from outside. */
    List<Contents> others(Pos pos, Face face, boolean givesOnly);

    /** What cables of energy see there. */
    default @Nullable Energy energy(Pos pos, @Nullable Face face) {
        return null;
    }

    /** The block is not used any more. */
    void forget(Pos pos);

    /** The block and what is behind it, for the debug log. */
    String nameOf(Pos pos);
}
