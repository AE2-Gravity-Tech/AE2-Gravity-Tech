package com.lumina.ae2_gvt.hub;

import appeng.blockentity.grid.AENetworkedBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Hub port: an ME cable connects here, on the hub's outer circle or in the foot plate of the fusion generator. Its
 * grid node is joined to the controller's by a link of its own while the structure is formed (the
 * controller makes and drops the link), so the whole network reaches it without a cable run to the
 * middle. Takes no channel.
 */
public class HubPortBlockEntity extends AENetworkedBlockEntity {
    public HubPortBlockEntity(BlockPos pos, BlockState state) {
        super(HubStructureBlocks.PORT_ENTITY.get(), pos, state);
        getMainNode().setVisualRepresentation(HubStructureBlocks.PORT.get());
    }
}
