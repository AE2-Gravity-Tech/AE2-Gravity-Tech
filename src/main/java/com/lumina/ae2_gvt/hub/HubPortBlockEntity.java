package com.lumina.ae2_gvt.hub;

import appeng.blockentity.grid.AENetworkedBlockEntity;
import appeng.api.networking.GridFlags;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Hub port: an ME cable connects here, on the hub's outer circle or by the controller of the fusion generator. Its
 * grid node is joined to the controller's by a link of its own while the structure is formed (the
 * controller makes and drops the link), so the whole network reaches it without a cable run to the
 * middle. Takes a channel, and the controller works only through a port that has got one.
 */
public class HubPortBlockEntity extends AENetworkedBlockEntity {
    public HubPortBlockEntity(BlockPos pos, BlockState state) {
        super(HubStructureBlocks.PORT_ENTITY.get(), pos, state);
        getMainNode().setVisualRepresentation(HubStructureBlocks.PORT.get());
        // dense: the other parts of its machine may get theirs through it
        getMainNode().setFlags(GridFlags.REQUIRE_CHANNEL, GridFlags.DENSE_CAPACITY);
    }
}
