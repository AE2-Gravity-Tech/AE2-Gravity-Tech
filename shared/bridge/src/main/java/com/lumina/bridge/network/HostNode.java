package com.lumina.bridge.network;

import com.lumina.bridge.Face;
import com.lumina.bridge.Pos;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.key.Key;
import org.jetbrains.annotations.Nullable;

import java.util.function.BiConsumer;

/** A {@link NetworkHost}'s place in a network. */
public interface HostNode extends NetworkNode {
    /** Joins the network of what stands at {@code pos}, at its side {@code face}; false when there is nothing to join. */
    boolean connect(Pos pos, Face face);

    /** The patterns the host holds are others now. */
    void patternsChanged();

    /** Its jobs as they are now, to be saved with the block; null when there are none, or it is in no network and has been given them. */
    default @Nullable Data jobs() {
        NetworkService service = service();
        return service == null ? null : service.jobsOf(host());
    }

    /** The block is broken: its jobs end, and what they held goes back into the network, or to {@code drops} where it does not fit. */
    default void giveBack(BiConsumer<Key, Long> drops) {
        NetworkService service = service();
        if (service != null)
            service.broken(host(), drops);
    }

    NetworkHost host();

    /** Leaves the network for good; the host is given its jobs first. */
    void destroy();
}
