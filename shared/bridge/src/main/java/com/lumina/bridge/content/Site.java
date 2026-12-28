package com.lumina.bridge.content;

import com.lumina.bridge.Face;
import com.lumina.bridge.Pos;
import com.lumina.bridge.port.World;

/** A machine's place in the world: what it can ask of the block it stands in. */
public interface Site {
    World world();

    Pos pos();

    /** Where its front looks; north for a block that does not turn. */
    Face front();

    /** Has to be saved. */
    void changed();
}
