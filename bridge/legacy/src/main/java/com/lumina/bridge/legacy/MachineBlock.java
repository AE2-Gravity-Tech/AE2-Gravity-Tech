package com.lumina.bridge.legacy;

import com.lumina.bridge.Face;
import com.lumina.bridge.content.BlockSpec;

import net.minecraft.block.ITileEntityProvider;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
//? if >=1.8 {
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
//?} else {
/*import net.minecraft.block.Block;
*///?}

/** A block with a machine in it. */
final class MachineBlock extends SpecBlock implements ITileEntityProvider {
    MachineBlock(BlockSpec spec) {
        super(spec);
    }

    @Override
    public @org.jetbrains.annotations.Nullable TileEntity createNewTileEntity(World world, int number) {
        return part(number) > 0 ? null : new MachineTile(this);
    }

    private static boolean used(World world, TileEntity tile, EntityPlayer player, int side) {
        if (world.isRemote)
            return true;        // the machine is only on the server
        return tile instanceof MachineTile machine && player instanceof EntityPlayerMP who
                && machine.machine().used(new LegacyPlayer(who), Face.values()[side]);
    }

    private static void placed(TileEntity tile, EntityLivingBase placer, ItemStack stack) {
        if (tile instanceof MachineTile machine && placer instanceof EntityPlayerMP && stack.getTagCompound() != null)
            machine.machine().placed(com.lumina.bridge.data.Nbt.fromNbt(stack.getTagCompound()));
        if (tile instanceof MachineTile machine && placer instanceof EntityPlayerMP player)
            machine.placedBy(player);
    }

    //? if >=1.8 {
    @Override
    public boolean hasTileEntity(IBlockState state) {
        return part(getMetaFromState(state)) == 0;
    }

    @Override
    public void onBlockPlacedBy(World world, BlockPos pos, IBlockState state, EntityLivingBase placer, ItemStack stack) {
        super.onBlockPlacedBy(world, pos, state, placer, stack);
        placed(world.getTileEntity(pos), placer, stack);
    }

    @Override
    public boolean onBlockActivated(World world, BlockPos pos, IBlockState state, EntityPlayer player, EnumHand hand, EnumFacing side, float x, float y, float z) {
        return hand == EnumHand.MAIN_HAND && used(world, world.getTileEntity(pos), player, side.ordinal());
    }

    @Override
    public void breakBlock(World world, BlockPos pos, IBlockState state) {
        if (!world.isRemote && world.getTileEntity(pos) instanceof MachineTile tile)
            tile.broken(this);
        super.breakBlock(world, pos, state);
        world.removeTileEntity(pos);
    }
    //?} else {
    /*@Override
    public boolean hasTileEntity(int number) {
        return part(number) == 0;
    }

    @Override
    public void onBlockPlacedBy(World world, int x, int y, int z, EntityLivingBase placer, ItemStack stack) {
        super.onBlockPlacedBy(world, x, y, z, placer, stack);
        placed(world.getTileEntity(x, y, z), placer, stack);
    }

    @Override
    public boolean onBlockActivated(World world, int x, int y, int z, EntityPlayer player, int side, float hitX, float hitY, float hitZ) {
        return used(world, world.getTileEntity(x, y, z), player, side);
    }

    @Override
    public void breakBlock(World world, int x, int y, int z, Block block, int number) {
        if (!world.isRemote && world.getTileEntity(x, y, z) instanceof MachineTile tile)
            tile.broken(this);
        super.breakBlock(world, x, y, z, block, number);
        world.removeTileEntity(x, y, z);
    }
    *///?}
}
