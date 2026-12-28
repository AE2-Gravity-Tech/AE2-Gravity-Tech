package com.lumina.bridge.look;

import com.lumina.bridge.Pos;
import com.lumina.bridge.data.Data;
import org.jetbrains.annotations.Nullable;

/** Which blocks are drawn otherwise than they are, on a player's computer. The world itself is never changed by it. */
public interface Looks {
    /**
     * A structure is as the server says, or gone (null). The game's own thread.
     *
     * @return the corners of all that has to be drawn anew, lowest x, y, z and highest; null for nothing
     */
    int @Nullable [] changed(Pos structure, @Nullable Data shown);

    /** Another world: none is left. The game's own thread. */
    void cleared();

    /** Whose formed look the block {@code id} at {@code pos} has: its own, or that of the one it stands in for. Null as long as it looks as it is. Any thread. */
    @Nullable String at(Pos pos, String id);
}
