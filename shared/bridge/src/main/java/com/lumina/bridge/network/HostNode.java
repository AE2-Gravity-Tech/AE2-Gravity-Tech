package com.lumina.bridge.network;

import com.lumina.bridge.Face;
import com.lumina.bridge.Pos;
import org.jetbrains.annotations.Nullable;

/** A {@link NetworkHost}'s place in a network. */
public interface HostNode {
    /** Joins the network of what stands at {@code pos}, at its side {@code face}; false when there is nothing to join. */
    boolean connect(Pos pos, Face face);

    /** The engine of the network it is in; null when it is in none. */
    @Nullable NetworkService service();

    /** The patterns the host holds are others now. */
    void patternsChanged();

    /** Leaves the network for good; the host is given its jobs first. */
    void destroy();
}
