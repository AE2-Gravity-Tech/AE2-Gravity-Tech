package com.maixr.ae2_gvt.ore;

import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.level.block.DropExperienceBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;

/**
 * A crystal ore of the Shattered Starfield. Drops 3-7 experience like diamond ore; the actual drops
 * (and silk touch / fortune) are defined by the block loot table.
 */
public final class CrystalOreBlock extends DropExperienceBlock {
    public static final int MIN_XP = 3;
    public static final int MAX_XP = 7;

    public CrystalOreBlock(BlockBehaviour.Properties properties) {
        super(UniformInt.of(MIN_XP, MAX_XP), properties);
    }
}
