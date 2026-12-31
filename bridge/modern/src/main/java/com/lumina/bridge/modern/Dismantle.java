package com.lumina.bridge.modern;

import appeng.api.util.DimensionalBlockPos;
import appeng.util.InteractionUtil;
import appeng.util.Platform;
import com.lumina.bridge.content.BlockSpec;
import net.minecraft.world.InteractionResult;
//? if >=1.21 {
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
//?} else {
/*import net.minecraftforge.event.entity.player.PlayerInteractEvent;
*///?}

/** Sneaking with a wrench takes one of our blocks apart, as it does AE2's own; not the crystals, which have to be mined. */
final class Dismantle {
    private Dismantle() {
    }

    static void clicked(PlayerInteractEvent.RightClickBlock event) {
        var player = event.getEntity();
        BlockSpec spec = Ours.of(event.getLevel().getBlockState(event.getPos()).getBlock());
        if (spec == null || spec.needsTool() || event.isCanceled() || player.isSpectator() || !InteractionUtil.isInAlternateUseMode(player)
                || !InteractionUtil.canWrenchDisassemble(player.getItemInHand(event.getHand())))
            return;
        if (!event.getLevel().isClientSide() && Platform.hasPermissions(new DimensionalBlockPos(event.getLevel(), event.getPos()), player))
            event.getLevel().destroyBlock(event.getPos(), true, player);
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
    }
}
