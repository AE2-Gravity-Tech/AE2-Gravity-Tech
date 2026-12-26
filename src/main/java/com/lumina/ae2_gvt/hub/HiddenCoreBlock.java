package com.lumina.ae2_gvt.hub;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The black hole core. A formed large gravity factory draws none of it, so its neighbours must keep the faces
 * towards it, lit and unshaded as next to air.
 */
public class HiddenCoreBlock extends Block {
    public HiddenCoreBlock(Properties properties) {
        super(properties.noOcclusion());
    }

    @Override
    protected float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) {
        return 1f;
    }
}
