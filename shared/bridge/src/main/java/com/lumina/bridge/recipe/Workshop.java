package com.lumina.bridge.recipe;

import com.lumina.bridge.key.Key;
import com.lumina.bridge.network.NetworkPattern.Stack;
import com.lumina.bridge.port.World;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** The game's own recipes, and AE2's patterns of them, for the tools of developers. On the server. */
public interface Workshop {
    /**
     * A recipe of the crafting table, or of the stonecutter.
     *
     * @param type as the game names it
     * @param grid what may lie in each place, the first the usual one; none for an empty place. 9 of them, or 1 to cut
     * @param left what stays in the grid when it was made
     */
    record Table(String id, String type, boolean cutting, List<List<Key>> grid, Stack made, List<Stack> left) {
    }

    /** What the server thinks of a recipe that a viewer shows. */
    enum Sort {
        UNKNOWN,
        /** one of {@link #tables} */
        TABLE,
        /** a pattern on armour */
        TRIM,
        /** what it makes depends on the very things */
        SPECIAL, FINE
    }

    List<Table> tables();

    Sort sort(@Nullable String id);

    /** What kind of recipe it is; "?" when that is not known. */
    String type(@Nullable String id);

    /** With anything that fits instead of the usual; null when AE2 does not take it. */
    @Nullable Key pattern(Table of, World world);

    /** For a machine; null when AE2 does not take it. */
    @Nullable Key pattern(List<Stack> in, List<Stack> out, World world);
}
