package com.lumina.bridge.legacy;

import java.util.EnumSet;

import org.jetbrains.annotations.Nullable;

import com.lumina.bridge.Pos;
import com.lumina.bridge.network.NetworkNode;
import com.lumina.bridge.network.NetworkService;

import appeng.api.AEApi;
import appeng.api.networking.GridFlags;
import appeng.api.networking.GridNotification;
import appeng.api.networking.IGrid;
import appeng.api.networking.IGridBlock;
import appeng.api.networking.IGridConnection;
import appeng.api.networking.IGridHost;
import appeng.api.networking.IGridNode;
import appeng.api.networking.security.IActionHost;
import appeng.api.util.AECableType;
import appeng.api.util.AEColor;
import appeng.api.util.DimensionalCoord;
//? if >=1.8 {
import appeng.api.util.AEPartLocation;
import net.minecraft.util.EnumFacing;
//?} else {
/*import net.minecraftforge.common.util.ForgeDirection;
*///?}

import net.minecraft.item.ItemStack;
import net.minecraft.world.WorldServer;

/** One of our blocks in an ME network. */
class Ae2Node implements NetworkNode, IGridHost, IGridBlock, IActionHost {
    final WorldServer world;
    final Spec spec;
    final IGridNode node;
    private final Pos pos;
    boolean gone;
    /** What the network's tools show for it. */
    @Nullable ItemStack picture = Stacks.EMPTY;
    /** The network's security does not let it in. */
    Runnable refused = this::destroy;

    /** In no network until {@link #join}. */
    Ae2Node(WorldServer world, Pos pos, Spec spec) {
        this.world = world;
        this.pos = pos;
        this.spec = spec;
        //? if >=1.8 {
        node = AEApi.instance().grid().createGridNode(this);
        //?} else {
        /*node = AEApi.instance().createGridNode(this);
        *///?}
    }

    /** @param owner AE2's number for the player whose it is, -1 for none */
    void join(int owner) {
        node.setPlayerID(owner);
        node.updateState();
    }

    public void destroy() {
        if (!gone) {
            node.destroy();
            gone = true;
        }
    }

    // ── NetworkNode ──

    private @Nullable IGridConnection to(NetworkNode other) {
        if (!gone)
            for (IGridConnection c : node.getConnections())
                if (c.getOtherSide(node) == ((Ae2Node) other).node)
                    return c;
        return null;
    }

    boolean linkTo(IGridNode there) {
        try {
            //? if >=1.8 {
            AEApi.instance().grid().createGridConnection(node, there);
            //?} else {
            /*AEApi.instance().createGridConnection(node, there);
            *///?}
            return true;
        } catch (Exception e) {     // AE2's own, of another package in each version: no permission there
            return false;
        }
    }

    @Override
    public boolean link(NetworkNode other) {
        return !gone && !((Ae2Node) other).gone && (to(other) != null || linkTo(((Ae2Node) other).node));
    }

    @Override
    public void unlink(NetworkNode other) {
        IGridConnection c = to(other);
        if (c != null)
            c.destroy();
    }

    @Override
    public boolean isLinked(NetworkNode other) {
        return to(other) != null;
    }

    @Override
    public boolean hasChannel() {
        return !gone && node.meetsChannelRequirements();
    }

    @Override
    public boolean isActive() {
        return !gone && node.isActive();
    }

    @Override
    public @Nullable NetworkService service() {
        IGrid grid = gone ? null : node.getGrid();
        return grid == null ? null : ((Ae2Engine) grid.getCache(Ae2Engine.class)).engine();
    }

    // ── what AE2 asks ──

    @Override
    public IGridNode getActionableNode() {
        return node;
    }

    //? if >=1.8 {
    @Override
    public IGridNode getGridNode(AEPartLocation side) {
        return node;
    }

    @Override
    public AECableType getCableConnectionType(AEPartLocation side) {
        return spec.cables() ? AECableType.SMART : AECableType.NONE;
    }

    @Override
    public EnumSet<EnumFacing> getConnectableSides() {
        return spec.cables() ? EnumSet.allOf(EnumFacing.class) : EnumSet.noneOf(EnumFacing.class);
    }
    //?} else {
    /*@Override
    public IGridNode getGridNode(ForgeDirection side) {
        return node;
    }

    @Override
    public AECableType getCableConnectionType(ForgeDirection side) {
        return spec.cables() ? AECableType.SMART : AECableType.NONE;
    }

    @Override
    public EnumSet<ForgeDirection> getConnectableSides() {
        return spec.cables() ? EnumSet.range(ForgeDirection.DOWN, ForgeDirection.EAST) : EnumSet.noneOf(ForgeDirection.class);
    }
    *///?}

    @Override
    public void securityBreak() {
        refused.run();
    }

    @Override
    public double getIdlePowerUsage() {
        return 1;
    }

    @Override
    public EnumSet<GridFlags> getFlags() {
        EnumSet<GridFlags> flags = EnumSet.noneOf(GridFlags.class);
        if (spec.channel())
            flags.add(GridFlags.REQUIRE_CHANNEL);
        if (spec.dense())
            flags.add(GridFlags.DENSE_CAPACITY);
        return flags;
    }

    @Override
    public boolean isWorldAccessible() {
        return spec.cables();
    }

    @Override
    public DimensionalCoord getLocation() {
        return new DimensionalCoord(world, pos.x(), pos.y(), pos.z());
    }

    @Override
    public AEColor getGridColor() {
        //? if >=1.8 {
        return AEColor.TRANSPARENT;
        //?} else {
        /*return AEColor.Transparent;
        *///?}
    }

    @Override
    public void onGridNotification(GridNotification notification) {
    }

    @Override
    public void setNetworkStatus(IGrid grid, int channelsInUse) {
    }

    @Override
    public IGridHost getMachine() {
        return this;
    }

    @Override
    public void gridChanged() {
    }

    @Override
    public @Nullable ItemStack getMachineRepresentation() {
        return picture;
    }
}
