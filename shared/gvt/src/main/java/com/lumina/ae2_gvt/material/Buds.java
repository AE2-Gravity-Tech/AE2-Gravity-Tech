package com.lumina.ae2_gvt.material;

import com.lumina.bridge.Face;
import com.lumina.bridge.Pos;
import com.lumina.bridge.content.Structures;
import com.lumina.bridge.content.Structures.Block;
import com.lumina.bridge.content.Structures.Half;
import com.lumina.bridge.port.World;
import com.lumina.lmb.world.Multiblocks;

/** Crystals that grow on the sides of a block. */
public final class Buds {
    private Buds() {
    }

    /** One step on that side: a new bud, or the one there grows. False when there is no room, or it is grown. */
    public static boolean grow(World world, Pos on, Face side, String crystal) {
        Structures blocks = Multiblocks.game();
        Pos at = on.relative(side, 1);
        int next = -1;
        if (blocks.isOpen(world, at)) {
            next = 0;
        } else {
            Block there = blocks.at(world, at);
            for (int age = 0; age < 3 && there != null && there.front() == side; age++)
                if (there.id().equals(Materials.full(Materials.bud(crystal, age))))
                    next = age + 1;
        }
        return next >= 0 && blocks.place(world, at, new Block(Materials.full(Materials.bud(crystal, next)), side, Half.WHOLE));
    }
}
