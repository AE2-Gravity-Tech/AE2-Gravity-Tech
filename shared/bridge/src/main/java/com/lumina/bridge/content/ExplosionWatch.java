package com.lumina.bridge.content;

import com.lumina.bridge.port.World;

import java.util.List;

/** Asked of each explosion before it does anything, with the items on the ground that it reaches. */
public interface ExplosionWatch {
    enum Spared {
        NOTHING,
        /** the items on the ground */
        ITEMS,
        /** those, and all blocks */
        ALL
    }

    Spared exploded(World world, List<Life.Lying> items);
}
