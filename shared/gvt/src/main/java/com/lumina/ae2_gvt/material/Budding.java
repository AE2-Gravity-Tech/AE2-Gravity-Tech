package com.lumina.ae2_gvt.material;

import com.lumina.bridge.Face;
import com.lumina.bridge.Pos;
import com.lumina.bridge.content.BlockSpec;
import com.lumina.bridge.content.Structures;
import com.lumina.bridge.content.Structures.Block;
import com.lumina.bridge.content.Structures.Half;
import com.lumina.bridge.port.World;
import com.lumina.lmb.world.Multiblocks;

import java.util.function.IntUnaryOperator;

/** The four tiers of budding paradox, best first. Buds grow on all its sides; now and then that costs it a tier, and the last one falls back to fluix. */
enum Budding implements BlockSpec.Growth {
    ALMOST_FLAWLESS, FLAWED, CHIPPED, DAMAGED;

    static final String CRYSTAL = "paradox", FLUIX = "ae2:fluix_block";
    /** One in so many. */
    private static final int GROWS = 5, DECAYS = 12;

    String id() {
        return name().toLowerCase(java.util.Locale.ROOT) + "_budding_paradox";
    }

    /** The best one cannot be carried away, as AE2's flawless one. */
    BlockSpec.Loot loot() {
        return new BlockSpec.Loot(Materials.full(this == DAMAGED ? CRYSTAL + "_block" : values()[ordinal() + 1].id()), this != ALMOST_FLAWLESS, false);
    }

    @Override
    public void grow(World world, Pos pos, IntUnaryOperator below) {
        if (below.applyAsInt(GROWS) != 0)
            return;
        Structures blocks = Multiblocks.game();
        Face side = Face.values()[below.applyAsInt(6)];
        Pos at = pos.offset(side.dx, side.dy, side.dz);
        int next = -1;
        if (blocks.isOpen(world, at)) {
            next = 0;
        } else {
            Block there = blocks.at(world, at);
            for (int age = 0; age < 3 && there != null && there.front() == side; age++)
                if (there.id().equals(Materials.full(Materials.bud(CRYSTAL, age))))
                    next = age + 1;
        }
        if (next < 0 || !blocks.place(world, at, new Block(Materials.full(Materials.bud(CRYSTAL, next)), side, Half.WHOLE)))
            return;
        if (below.applyAsInt(DECAYS) == 0)
            blocks.place(world, pos, new Block(this == DAMAGED ? FLUIX : Materials.full(values()[ordinal() + 1].id()), null, Half.WHOLE));
    }
}
