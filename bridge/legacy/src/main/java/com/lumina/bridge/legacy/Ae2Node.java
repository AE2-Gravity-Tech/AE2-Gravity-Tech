package com.lumina.bridge.legacy;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;

import org.jetbrains.annotations.Nullable;

import com.lumina.bridge.Pos;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.network.NetworkNode;
import com.lumina.bridge.network.NetworkService;
import com.lumina.bridge.port.ItemSlots;

import appeng.api.AEApi;
import appeng.api.networking.GridFlags;
import appeng.api.networking.GridNotification;
import appeng.api.networking.IGrid;
import appeng.api.networking.IGridBlock;
import appeng.api.networking.IGridConnection;
import appeng.api.networking.IGridHost;
import appeng.api.networking.IGridNode;
import appeng.api.networking.pathing.ControllerState;
import appeng.api.networking.security.IActionHost;
import appeng.api.util.AECableType;
import appeng.api.util.AEColor;
import appeng.api.util.DimensionalCoord;
//? if >=1.8 {
import appeng.api.config.Settings;
import appeng.api.config.YesNo;
import appeng.api.util.AEPartLocation;
import appeng.helpers.DualityInterface;
import appeng.helpers.IInterfaceHost;
import net.minecraft.util.EnumFacing;
import net.minecraftforge.items.IItemHandler;
//?} else {
/*import appeng.api.util.IInterfaceViewable;
import net.minecraft.inventory.IInventory;
import net.minecraftforge.common.util.ForgeDirection;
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

    Pos at() {
        return pos;
    }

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

    /** For a part of a cable, whose place in the network AE2 makes and takes away itself. */
    Ae2Node(WorldServer world, Pos pos, Spec spec, IGridNode node) {
        this.world = world;
        this.pos = pos;
        this.spec = spec;
        this.node = node;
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
    public boolean mayLink(NetworkNode other) {
        IGridNode there = ((Ae2Node) other).node;
        return !gone && !((Ae2Node) other).gone && (state(node) == ControllerState.NO_CONTROLLER || state(there) == ControllerState.NO_CONTROLLER)
                && state(node) != ControllerState.CONTROLLER_CONFLICT && state(there) != ControllerState.CONTROLLER_CONFLICT;
    }

    private static ControllerState state(IGridNode node) {
        return node.getGrid().<appeng.api.networking.pathing.IPathingGrid>getCache(appeng.api.networking.pathing.IPathingGrid.class).getControllerState();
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
    public boolean linkTo(com.lumina.bridge.port.World world, Pos controller) {
        IGridNode there = OwnController.node(((LegacyWorld) world).world, controller);
        if (gone || there == null)
            return false;
        for (IGridConnection c : node.getConnections())
            if (c.getOtherSide(node) == there)
                return true;
        return linkTo(there);
    }

    private static List<IGridConnection> copy(Iterable<IGridConnection> of) {
        List<IGridConnection> out = new ArrayList<>();
        of.forEach(out::add);
        return out;
    }

    @Override
    public void unlinkAll() {
        if (!gone)
            for (IGridConnection c : copy(node.getConnections()))
                if (!c.hasDirection())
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

    /** Listed first: a pattern taken out changes its provider, and the network is not walked through meanwhile. */
    @Override
    public List<ItemSlots> shelves() {
        List<ItemSlots> out = new ArrayList<>();
        IGrid grid = gone ? null : node.getGrid();
        if (grid != null)
            for (Class<? extends IGridHost> kind : grid.getMachinesClasses())
                //? if >=1.8 {
                if (IInterfaceHost.class.isAssignableFrom(kind))
                    for (IGridNode at : grid.getMachines(kind)) {
                        DualityInterface provider = ((IInterfaceHost) at.getMachine()).getInterfaceDuality();
                        if (at.isActive() && provider.getConfigManager().getSetting(Settings.INTERFACE_TERMINAL) != YesNo.NO)
                            out.add(new Shelf(provider.getPatterns()));
                    }
                //?} else {
                /*if (IInterfaceViewable.class.isAssignableFrom(kind))
                    for (IGridNode at : grid.getMachines(kind)) {
                        IInterfaceViewable provider = (IInterfaceViewable) at.getMachine();
                        if (at.isActive() && provider.shouldDisplay())
                            out.add(new Shelf(provider.getPatterns()));
                    }
                *///?}
        return out;
    }

    //? if >=1.8 {
    private record Shelf(IItemHandler source) implements ItemSlots {
        @Override
        public int size() {
            return source.getSlots();
        }

        @Override
        public @Nullable Key key(int slot) {
            return Stacks.key(source.getStackInSlot(slot));
        }

        @Override
        public int count(int slot) {
            return Stacks.count(source.getStackInSlot(slot));
        }

        @Override
        public int limit(int slot) {
            return source.getSlotLimit(slot);
        }

        @Override
        public int insert(int slot, Key key, int amount, boolean simulate) {
            return amount - Stacks.count(source.insertItem(slot, Stacks.of(key, amount), simulate));
        }

        @Override
        public int extract(int slot, int amount, boolean simulate) {
            return Stacks.count(source.extractItem(slot, amount, simulate));
        }
    //?} else {
    /*private record Shelf(IInventory source) implements ItemSlots {
        @Override
        public int size() {
            return source.getSizeInventory();
        }

        @Override
        public @Nullable Key key(int slot) {
            return Stacks.key(source.getStackInSlot(slot));
        }

        @Override
        public int count(int slot) {
            return Stacks.count(source.getStackInSlot(slot));
        }

        @Override
        public int limit(int slot) {
            return source.getInventoryStackLimit();
        }

        @Override
        public int insert(int slot, Key key, int amount, boolean simulate) {
            int in = count(slot) > 0 || !source.isItemValidForSlot(slot, Stacks.of(key, amount)) ? 0 : Math.min(amount, limit(slot));
            if (in > 0 && !simulate)
                source.setInventorySlotContents(slot, Stacks.of(key, in));
            return in;
        }

        @Override
        public int extract(int slot, int amount, boolean simulate) {
            return simulate ? Math.min(amount, count(slot)) : Stacks.count(source.decrStackSize(slot, amount));
        }
    *///?}

        @Override
        public boolean accepts(int slot) {
            return true;
        }

        @Override
        public int insert(Key key, int amount, boolean simulate) {
            int in = 0;
            for (int i = 0; i < size() && in < amount; i++)
                in += insert(i, key, amount - in, simulate);
            return in;
        }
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
        if (spec.only() != null)
            return EnumSet.of(com.lumina.bridge.Positions.toMc(spec.only()));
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
        if (spec.only() != null)
            return EnumSet.of(com.lumina.bridge.Positions.toMc(spec.only()));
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
