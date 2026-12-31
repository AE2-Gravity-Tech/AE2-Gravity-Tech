package com.lumina.bridge.content;

import com.lumina.bridge.Face;
import com.lumina.bridge.Pos;
import com.lumina.bridge.network.HostNode;
import com.lumina.bridge.network.NetworkHost;
import com.lumina.bridge.network.NetworkNode;
import com.lumina.bridge.network.PatternHolder;
import com.lumina.bridge.network.ProviderNode;
import com.lumina.bridge.port.World;
import org.jetbrains.annotations.Nullable;

/** A machine's place in the world: what it can ask of the block it stands in. */
public interface Site {
    World world();

    Pos pos();

    /** Where its front looks; north for a block that does not turn. */
    Face front();

    /** Of the block it is on, for a part on a cable; null for one that is a block itself. */
    default @Nullable Face side() {
        return null;
    }

    /** Has to be saved. */
    void changed();

    /** Its place in the ME network, from {@link Machine#started} on; it leaves when the machine has {@link Machine#stopped}. */
    NetworkNode node(NetworkNode.Spec spec);

    /** The same for what offers patterns. */
    ProviderNode provider(NetworkNode.Spec spec, PatternHolder holder);

    /** Its block looks as one at work, or not; for one that has such a look. */
    default void working(boolean on) {
    }

    /** A number its {@link com.lumina.bridge.effect.Effect} gets on the players' computers; for one that has such. Not saved. */
    default void shows(int number) {
    }

    /** The same for what brings the engine. */
    HostNode host(NetworkNode.Spec spec, NetworkHost host);
}
