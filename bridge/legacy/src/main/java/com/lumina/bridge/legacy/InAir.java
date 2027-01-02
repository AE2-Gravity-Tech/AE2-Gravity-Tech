package com.lumina.bridge.legacy;

import com.lumina.bridge.Pos;
import com.lumina.bridge.content.HeldBlock;

import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
//? if >=1.8 {
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
//?} else {
/*import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
*///?}
import org.jetbrains.annotations.Nullable;

/** Puts a block down with none aimed at, as {@link HeldBlock} says. */
public final class InAir {
    private static final double REACH = 4.5, CREATIVE_REACH = 5;

    /** Where a click goes, and the side of the block there; no side for one in mid-air. */
    record Aim(Pos at, int side) {
    }

    /** The block a stack is, by its id; null for none. */
    static @Nullable String held(@Nullable ItemStack stack) {
        return stack == null || !(stack.getItem() instanceof ItemBlock) ? null : LegacyStructures.id(Block.getBlockFromItem(stack.getItem()));
    }

    static Aim aim(EntityPlayer player) {
        double reach = player.capabilities.isCreativeMode ? CREATIVE_REACH : REACH;
        //? if >=1.8 {
        Vec3d eye = player.getPositionEyes(1), look = player.getLook(1);
        RayTraceResult hit = player.world.rayTraceBlocks(eye, eye.add(look.scale(reach)));
        if (hit != null && hit.typeOfHit == RayTraceResult.Type.BLOCK)
            return new Aim(Pos.of(hit.getBlockPos().getX(), hit.getBlockPos().getY(), hit.getBlockPos().getZ()), hit.sideHit.ordinal());
        BlockPos ahead = new BlockPos(eye.add(look.scale(HeldBlock.AHEAD)));
        return new Aim(Pos.of(ahead.getX(), ahead.getY(), ahead.getZ()), -1);
        //?} else {
        /*// the player's own computer counts its height from the eyes, the server from the feet
        double x = player.posX, y = player.boundingBox.minY + (player.isSneaking() ? 1.54 : 1.62), z = player.posZ;
        Vec3 look = player.getLook(1);
        MovingObjectPosition hit = player.worldObj.rayTraceBlocks(Vec3.createVectorHelper(x, y, z),
                Vec3.createVectorHelper(x + look.xCoord * reach, y + look.yCoord * reach, z + look.zCoord * reach));
        if (hit != null && hit.typeOfHit == MovingObjectPosition.MovingObjectType.BLOCK)
            return new Aim(Pos.of(hit.blockX, hit.blockY, hit.blockZ), hit.sideHit);
        double ahead = HeldBlock.AHEAD;
        return new Aim(Pos.of((int) Math.floor(x + look.xCoord * ahead), (int) Math.floor(y + look.yCoord * ahead), (int) Math.floor(z + look.zCoord * ahead)), -1);
        *///?}
    }

    /** Nothing is there, or only what a block put there takes the place of. */
    static boolean isFree(World world, Pos pos) {
        //? if >=1.8 {
        BlockPos at = new BlockPos(pos.x(), pos.y(), pos.z());
        return world.getBlockState(at).getBlock().isReplaceable(world, at);
        //?} else {
        /*return world.getBlock(pos.x(), pos.y(), pos.z()).isReplaceable(world, pos.x(), pos.y(), pos.z());
        *///?}
    }

    //? if >=1.8 {
    @SubscribeEvent
    public void clicked(PlayerInteractEvent.RightClickItem event) {
        EntityPlayer player = event.getEntityPlayer();
        ItemStack stack = event.getItemStack();
        if (player.isSpectator() || !HeldBlock.Line.goesInAir(held(stack)))
            return;
        Aim aim = aim(player);
        BlockPos at = new BlockPos(aim.at().x(), aim.at().y(), aim.at().z());
        if (aim.side() >= 0 || !player.world.isBlockModifiable(player, at))
            return;
        int count = stack.getCount();
        // by way of the stack, as a click on a block goes: the mods that protect land have their say
        EnumActionResult result = stack.onItemUse(player, player.world, at, event.getHand(), EnumFacing.UP, 0.5f, 0.5f, 0.5f);
        if (result != EnumActionResult.SUCCESS)
            return;
        if (player.capabilities.isCreativeMode)
            stack.setCount(count);
        event.setCancellationResult(result);
        event.setCanceled(true);
    }
    //?} else {
    /*// the server alone: a click that is stopped on the player's computer never gets there
    @SubscribeEvent
    public void clicked(PlayerInteractEvent event) {
        EntityPlayer player = event.entityPlayer;
        ItemStack stack = player.getCurrentEquippedItem();
        if (event.action != PlayerInteractEvent.Action.RIGHT_CLICK_AIR || player.worldObj.isRemote || !HeldBlock.Line.goesInAir(held(stack)))
            return;
        Aim aim = aim(player);
        Pos at = aim.at();
        if (aim.side() >= 0 || !player.worldObj.canMineBlock(player, at.x(), at.y(), at.z()))
            return;
        int count = stack.stackSize;
        if (!stack.tryPlaceItemIntoWorld(player, player.worldObj, at.x(), at.y(), at.z(), 1, 0.5f, 0.5f, 0.5f))
            return;
        if (player.capabilities.isCreativeMode)
            stack.stackSize = count;
        else if (stack.stackSize <= 0)
            player.inventory.setInventorySlotContents(player.inventory.currentItem, null);
        event.setCanceled(true);
    }
    *///?}
}
