package com.lumina.bridge.port;

import com.lumina.bridge.Face;
import com.lumina.bridge.Pos;
import com.lumina.bridge.key.Key;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** What lies and stands in the cells of one world, for {@link PlayerActions}. */
public interface Cells {
    boolean isLoaded(Pos cell);

    /** The items lying in the cell, one entry for each heap. */
    List<Heap> lying(Pos cell);

    /** One item entity. */
    interface Heap {
        Key key();

        int count();

        /** 0: it is gone. */
        void setCount(int count);

        /** It never despawns. */
        void keep();
    }

    /** Lays a heap in the cell, lying still and never despawning. {@code count} is at most {@link #mostInHeap}. */
    void lay(Pos cell, Key key, int count);

    /** The most one heap of {@code key} may hold and still be saved whole. */
    int mostInHeap(Key key);

    /** The block in the cell as its item; null for air and for a block that has none. */
    @Nullable Key block(Pos cell);

    /** The block keeps something of its own, which would be lost with it. */
    boolean hasContents(Pos cell);

    /** Takes the block away, dropping nothing. */
    boolean remove(Pos cell);

    boolean isBlockItem(Key key);

    /** Places one of {@code key} as a block; false when there is no room or it is not a block. */
    boolean place(Pos cell, Key key);

    /** The way the block faces; null when it has no facing. */
    @Nullable Face facing(Pos pos);
}
