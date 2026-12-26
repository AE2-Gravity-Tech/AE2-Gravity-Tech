package com.lumina.ae2_gvt.factory;

import com.lumina.ae2_gvt.hub.HubUnits;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.TransparentBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Paradox crystal glass, the large gravity factory's window: paradox casing border round a pane, joined to its neighbours. */
public class ParadoxWindowBlock extends TransparentBlock {
    public ParadoxWindowBlock(Properties properties) {
        super(properties);
    }

    /** No pane towards a black hole core: a formed factory hides its cores, and the inner panes would stand in front of the hole. */
    @Override
    protected boolean skipRendering(BlockState state, BlockState adjacent, Direction side) {
        return adjacent.is(HubUnits.BLACK_HOLE_CORE.get().getBlock()) || super.skipRendering(state, adjacent, side);
    }
}
