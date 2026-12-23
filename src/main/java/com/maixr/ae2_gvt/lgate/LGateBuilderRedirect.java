package com.maixr.ae2_gvt.lgate;

import com.lumina.ae2_gvt.AE2GravityTech;
import com.lumina.lmb.api.Multiblocks;
import com.lumina.lmb.builder.BuilderItem;
import com.maixr.ae2_gvt.hole.StellarHolePartBlock;
import com.maixr.ae2_gvt.hole.StellarHoles;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * The invisible 26-cell placeholder shell surrounds the L-Gate core, so aiming at the visible gate
 * usually hits a placeholder rather than the core. Lumina's builder looks up the structure by the
 * clicked position and would report "not a controller"; redirect a builder click on any L-Gate
 * placeholder to the real core at the centre.
 */
@EventBusSubscriber(modid = AE2GravityTech.MODID)
public final class LGateBuilderRedirect {
    private LGateBuilderRedirect() {
    }

    @SubscribeEvent
    static void onRightClick(PlayerInteractEvent.RightClickBlock event) {
        Player player = event.getEntity();
        if (!player.isShiftKeyDown())
            return;
        ItemStack stack = event.getItemStack();
        if (!(stack.getItem() instanceof BuilderItem builder))
            return;
        Level level = event.getLevel();
        BlockState clicked = level.getBlockState(event.getPos());
        if (!clicked.is(StellarHoles.PART.get()) || !StellarHolePartBlock.isLGate(clicked))
            return;
        BlockPos core = StellarHolePartBlock.corePos(event.getPos(), clicked);
        if (!level.getBlockState(core).is(StellarHoles.L_GATES.get()))
            return;
        if (level instanceof net.minecraft.server.level.ServerLevel serverLevel) {
            // A freshly placed core is picked up by the engine on the next tick; make sure a very quick
            // click still resolves the structure instead of falling through to "not a controller".
            var engine = Multiblocks.engine(serverLevel);
            if (engine != null && engine.at(core.asLong()) == null) {
                engine.markDirty(core.asLong());
                engine.tick();
            }
        }
        BlockHitResult original = event.getHitVec();
        BlockHitResult hit = new BlockHitResult(original.getLocation(), event.getFace(), core, false);
        InteractionResult result = builder.useOn(new UseOnContext(player, event.getHand(), hit));
        event.setCanceled(true);
        event.setCancellationResult(result);
    }
}
