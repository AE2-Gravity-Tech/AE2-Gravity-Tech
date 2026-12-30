package com.lumina.bridge.legacy;

import com.lumina.bridge.content.BlockSpec;

import appeng.util.Platform;
import net.minecraft.block.Block;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
//? if >=1.8 {
import net.minecraft.util.EnumActionResult;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
//?} else {
/*import cpw.mods.fml.common.eventhandler.SubscribeEvent;
*///?}

/** Sneaking with a wrench takes one of our blocks apart, as it does AE2's own; not the crystals, which have to be mined. */
public final class Dismantle {
    private static boolean goes(Block block) {
        BlockSpec spec = Ours.of(block);
        return spec != null && !spec.needsTool();
    }

    //? if >=1.8 {
    @SubscribeEvent
    public void clicked(PlayerInteractEvent.RightClickBlock event) {
        if (!event.getEntityPlayer().isSneaking() || !Platform.isWrench(event.getEntityPlayer(), event.getItemStack(), event.getPos())
                || !goes(event.getWorld().getBlockState(event.getPos()).getBlock()))
            return;
        if (!event.getWorld().isRemote)
            event.getWorld().destroyBlock(event.getPos(), true);
        event.setCanceled(true);
        event.setCancellationResult(EnumActionResult.SUCCESS);
    }
    //?} else {
    /*@SubscribeEvent
    public void clicked(PlayerInteractEvent event) {
        if (event.action != PlayerInteractEvent.Action.RIGHT_CLICK_BLOCK || !event.entityPlayer.isSneaking()
                || !Platform.isWrench(event.entityPlayer, event.entityPlayer.getCurrentEquippedItem(), event.x, event.y, event.z) || !goes(event.world.getBlock(event.x, event.y, event.z)))
            return;
        if (event.world.isRemote)
            return;     // a click that is stopped here never gets to the server
        event.world.func_147480_a(event.x, event.y, event.z, true);
        event.setCanceled(true);
    }
    *///?}
}
