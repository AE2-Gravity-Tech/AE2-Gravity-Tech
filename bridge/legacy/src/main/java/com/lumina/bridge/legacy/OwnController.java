package com.lumina.bridge.legacy;

import com.lumina.bridge.Pos;
import com.lumina.bridge.content.ControllerSpec;
import com.lumina.bridge.network.Channels;

import appeng.api.networking.IGrid;
import appeng.api.networking.IGridNode;
import appeng.api.networking.pathing.ControllerState;
import appeng.api.networking.pathing.IPathingGrid;
import appeng.block.networking.BlockController;
import appeng.core.AEConfig;
import appeng.core.features.AEFeature;
import appeng.me.cache.PathGridCache;
import appeng.tile.networking.TileController;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import org.jetbrains.annotations.Nullable;

//? if >=1.8 {
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
//?} else {
/*import cpw.mods.fml.relauncher.ReflectionHelper;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.util.IIcon;
import net.minecraftforge.common.util.ForgeDirection;
*///?}

/** AE2's controller with a look of ours: its machine is AE2's own, so that AE2 takes it for one. */
final class OwnController extends BlockController {
    private static final int SIDES = 6, A_SIDE = 32, WITHOUT = 8;
    final ControllerSpec spec;

    OwnController(ControllerSpec spec) {
        this.spec = spec;
        setTileEntity(TileController.class);
    }

    private void used(World world, EntityPlayer player, Pos pos) {
        if (player instanceof EntityPlayerMP who)
            spec.used().by(new LegacyPlayer(who), Worlds.of((WorldServer) world), pos);
    }

    //? if >=1.8 {
    @Override
    public IBlockState getActualState(IBlockState state, IBlockAccess world, BlockPos pos) {
        return super.getActualState(state, world, pos).withProperty(CONTROLLER_TYPE, ControllerRenderType.valueOf(
                ControllerSpec.look(pos.getX(), pos.getY(), pos.getZ(), (x, y, z) -> world.getBlockState(new BlockPos(x, y, z)).getBlock() == this)));
    }

    @Override
    public boolean onBlockActivated(World world, BlockPos pos, IBlockState state, EntityPlayer player, EnumHand hand, EnumFacing side, float x, float y, float z) {
        if (player.isSneaking())
            return super.onBlockActivated(world, pos, state, player, hand, side, x, y, z);
        used(world, player, Pos.of(pos.getX(), pos.getY(), pos.getZ()));
        return true;
    }
    //?} else {
    /*@Override
    public boolean onBlockActivated(World world, int x, int y, int z, EntityPlayer player, int side, float hitX, float hitY, float hitZ) {
        if (player.isSneaking())
            return super.onBlockActivated(world, x, y, z, player, side, hitX, hitY, hitZ);
        used(world, player, Pos.of(x, y, z));
        return true;
    }

    String look(IBlockAccess world, int x, int y, int z) {
        return ControllerSpec.look(x, y, z, (bx, by, bz) -> world.getBlock(bx, by, bz) == this);
    }

    @Override
    public int getRenderType() {
        return com.gtnewhorizon.gtnhlib.client.model.ModelISBRH.JSON_ISBRH_ID;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void registerBlockIcons(IIconRegister register) {
        blockIcon = register.registerIcon("appliedenergistics2:BlockController");
    }

    @Override
    @SideOnly(Side.CLIENT)
    public IIcon getIcon(int side, int number) {
        return blockIcon;
    }
    *///?}

    // ── networks of controllers ──

    /** Of a controller, AE2's or ours; null while it has none. */
    static @Nullable IGridNode node(WorldServer world, Pos pos) {
        Object tile = tile(world, pos);
        return tile instanceof TileController controller ? controller.getProxy().getNode() : null;
    }

    private static @Nullable Object tile(WorldServer world, Pos pos) {
        //? if >=1.8 {
        BlockPos at = new BlockPos(pos.x(), pos.y(), pos.z());
        return world.isBlockLoaded(at) ? world.getTileEntity(at) : null;
        //?} else {
        /*return world.blockExists(pos.x(), pos.y(), pos.z()) ? world.getTileEntity(pos.x(), pos.y(), pos.z()) : null;
        *///?}
    }

    static @Nullable Channels channels(WorldServer world, Pos pos) {
        IGridNode node = node(world, pos);
        if (node == null && tile(world, pos) instanceof MachineTile ours)
            //? if >=1.8 {
            node = ours.getGridNode(appeng.api.util.AEPartLocation.UP);
            //?} else {
            /*node = ours.getGridNode(ForgeDirection.UP);
            *///?}
        IGrid grid = node == null ? null : node.getGrid();
        if (grid == null)
            return null;
        PathGridCache paths = grid.getCache(IPathingGrid.class);
        boolean whole = paths.getControllerState() == ControllerState.CONTROLLER_ONLINE;
        //? if >=1.8 {
        boolean counted = AEConfig.instance().isFeatureEnabled(AEFeature.CHANNELS);
        int used = paths.getChannelsInUse(), side = AEConfig.instance().getDenseChannelCapacity(), without = AEConfig.instance().getNormalChannelCapacity();
        //?} else {
        /*boolean counted = AEConfig.instance.isFeatureEnabled(AEFeature.Channels);
        int used = ReflectionHelper.<Integer, PathGridCache>getPrivateValue(PathGridCache.class, paths, "channelsInUse"), side = A_SIDE, without = WITHOUT;
        *///?}
        return new Channels(node.isActive(), used, !counted ? -1 : whole ? (long) grid.getMachines(TileController.class).size() * SIDES * side : without);
    }
}
