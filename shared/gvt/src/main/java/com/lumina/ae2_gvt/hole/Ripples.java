package com.lumina.ae2_gvt.hole;

import com.lumina.bridge.Pos;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.port.World;
import com.lumina.lmb.world.Multiblocks;

/** The waves in space that a hole sends out when it goes. */
public final class Ripples {
    /** Blocks. */
    public static final int HOLE_REACH = 48;

    private Ripples() {
    }

    static void burst(World world, Pos at) {
        burst(world, at, HOLE_REACH);
    }

    /** One that runs so far. */
    public static void burst(World world, Pos at, int reach) {
        Multiblocks.game().tell(world, at, new Data().putInt("reach", reach));
    }
}
