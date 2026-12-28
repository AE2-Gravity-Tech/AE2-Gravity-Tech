package com.lumina.bridge.legacy;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.jetbrains.annotations.Nullable;

import com.lumina.bridge.Face;
import com.lumina.bridge.Pos;
import com.lumina.bridge.Positions;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.key.Keys;
import com.lumina.bridge.network.HostNode;
import com.lumina.bridge.network.NetworkHost;
import com.lumina.bridge.network.NetworkService;

import appeng.api.config.AccessRestriction;
import appeng.api.config.Actionable;
import appeng.api.networking.IGrid;
import appeng.api.networking.IGridHost;
import appeng.api.networking.IGridNode;
import appeng.api.networking.crafting.ICraftingPatternDetails;
import appeng.api.networking.crafting.ICraftingProvider;
import appeng.api.networking.crafting.ICraftingProviderHelper;
import appeng.api.networking.events.MENetworkCellArrayUpdate;
import appeng.api.networking.events.MENetworkCraftingPatternChange;
import appeng.api.storage.ICellContainer;
import appeng.api.storage.IMEInventory;
import appeng.api.storage.IMEInventoryHandler;
import appeng.api.storage.data.IAEFluidStack;
import appeng.api.storage.data.IAEItemStack;
import appeng.api.storage.data.IAEStack;
import appeng.api.storage.data.IItemList;
//? if >=1.8 {
import java.util.concurrent.Future;

import com.google.common.collect.ImmutableCollection;
import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableSet;

import appeng.api.networking.IGridStorage;
import appeng.api.networking.crafting.ICraftingCPU;
import appeng.api.networking.crafting.ICraftingCallback;
import appeng.api.networking.crafting.ICraftingGrid;
import appeng.api.networking.crafting.ICraftingJob;
import appeng.api.networking.crafting.ICraftingLink;
import appeng.api.networking.crafting.ICraftingRequester;
import appeng.api.networking.security.IActionSource;
import appeng.api.storage.ICellInventory;
import appeng.api.storage.IStorageChannel;
import appeng.api.util.AEPartLocation;
import net.minecraft.world.World;
//?} else {
/*import appeng.api.networking.security.BaseActionSource;
import appeng.api.storage.StorageChannel;
*///?}

import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.WorldServer;

/**
 * A hub's node. It is also a storage of the network, of the highest priority, that takes only what jobs wait for: so what machines make
 * comes to the jobs and not into the drives. And it offers the patterns the hub holds, which nothing can be sent to: AE2's own CPUs
 * plan with them too, but only the engine makes them.
 */
final class Ae2Host extends Ae2Node implements HostNode, ICellContainer, ICraftingProvider {
    final NetworkHost host;
    private boolean wasActive;
    /** by the pattern's item: AE2 and the engine ask often, and there may be 50,000 */
    private Map<Key, ICraftingPatternDetails> read = new HashMap<>();

    Ae2Host(WorldServer world, Pos pos, Spec spec, NetworkHost host) {
        super(world, pos, spec);
        this.host = host;
    }

    @Override
    public NetworkHost host() {
        return host;
    }

    /** AE2 looks at a storage and at patterns again only when it is told. */
    void tick() {
        boolean active = isActive();
        if (active != wasActive) {
            wasActive = active;
            node.getGrid().postEvent(new MENetworkCellArrayUpdate());
            patternsChanged();
        }
    }

    // ── the node ──

    @Override
    public boolean connect(Pos at, Face face) {
        //? if >=1.8 {
        TileEntity tile = world.getTileEntity(Positions.toMc(at));
        IGridNode there = tile instanceof IGridHost other ? other.getGridNode(AEPartLocation.fromFacing(Positions.toMc(face))) : null;
        //?} else {
        /*TileEntity tile = world.getTileEntity(at.x(), at.y(), at.z());
        IGridNode there = tile instanceof IGridHost other ? other.getGridNode(Positions.toMc(face)) : null;
        *///?}
        if (there == null || gone)
            return false;
        return linkTo(there);
    }

    @Override
    public void patternsChanged() {
        if (!gone && node.getGrid() != null)
            node.getGrid().postEvent(new MENetworkCraftingPatternChange(this, node));
    }

    // ── the patterns the hub holds ──

    @Override
    public void provideCrafting(ICraftingProviderHelper to) {
        Map<Key, ICraftingPatternDetails> now = new HashMap<>();
        for (Key item : host.patterns()) {
            if (item.handle(Keys.ItemHandle.class) == null)
                continue;
            ICraftingPatternDetails details = read.get(item);
            if (details == null)
                details = Ae2Grid.pattern(Stacks.of(item, 1), world);
            if (details != null) {
                now.put(item, details);
                to.addCraftingOption(this, details);
            }
        }
        read = now;
    }

    @Override
    public boolean pushPattern(ICraftingPatternDetails details, InventoryCrafting materials) {
        return false;
    }

    @Override
    public boolean isBusy() {
        return true;
    }

    // ── the storage that takes what jobs wait for ──

    //? if >=1.8 {
    @Override
    @SuppressWarnings("rawtypes")
    public List<IMEInventoryHandler> getCellArray(IStorageChannel<?> channel) {
        if (channel == Ae2Stacks.items())
            return Collections.singletonList(new CraftingReturns<IAEItemStack>(channel));
        return channel == Ae2Stacks.fluids() ? Collections.singletonList(new CraftingReturns<IAEFluidStack>(channel)) : Collections.emptyList();
    }

    @Override
    public void blinkCell(int slot) {
    }

    @Override
    public void saveChanges(@Nullable ICellInventory<?> cell) {
    }
    //?} else {
    /*@Override
    @SuppressWarnings("rawtypes")
    public List<IMEInventoryHandler> getCellArray(StorageChannel channel) {
        if (channel == StorageChannel.ITEMS)
            return Collections.singletonList(new Returns<IAEItemStack>(channel));
        return channel == StorageChannel.FLUIDS ? Collections.singletonList(new Returns<IAEFluidStack>(channel)) : Collections.emptyList();
    }

    @Override
    public void blinkCell(int slot) {
    }

    @Override
    @SuppressWarnings("rawtypes")
    public void saveChanges(IMEInventory cell) {
    }
    *///?}

    @Override
    public int getPriority() {
        return Integer.MAX_VALUE;
    }

    private long take(IAEStack<?> what, long amount, boolean simulate) {
        NetworkService engine = service();
        return engine == null ? 0 : engine.insert(Ae2Stacks.key(what), amount, simulate);
    }

    private class Returns<T extends IAEStack<T>> implements IMEInventoryHandler<T> {
        //? if >=1.8 {
        private final IStorageChannel<?> channel;

        Returns(IStorageChannel<?> channel) {
            this.channel = channel;
        }

        @Override
        @SuppressWarnings("unchecked")
        public IStorageChannel<T> getChannel() {
            return (IStorageChannel<T>) channel;
        }

        @Override
        public @Nullable T injectItems(T input, Actionable type, IActionSource source) {
            return rest(input, type);
        }

        @Override
        public @Nullable T extractItems(T request, Actionable mode, IActionSource source) {
            return null;
        }

        //?} else {
        /*private final StorageChannel channel;

        Returns(StorageChannel channel) {
            this.channel = channel;
        }

        @Override
        public StorageChannel getChannel() {
            return channel;
        }

        @Override
        public T injectItems(T input, Actionable type, BaseActionSource source) {
            return rest(input, type);
        }

        @Override
        public T extractItems(T request, Actionable mode, BaseActionSource source) {
            return null;
        }

        // first of all, and what jobs do not take goes on to the drives, as with AE2's own crafting
        @Override
        public boolean isAutoCraftingInventory() {
            return true;
        }
        *///?}

        private @Nullable T rest(T input, Actionable type) {
            long took = take(input, input.getStackSize(), type == Actionable.SIMULATE);
            if (took <= 0)
                return input;
            if (took >= input.getStackSize())
                return null;
            T left = input.copy();
            left.setStackSize(input.getStackSize() - took);
            return left;
        }

        @Override
        public IItemList<T> getAvailableItems(IItemList<T> out) {
            return out;
        }

        @Override
        public AccessRestriction getAccess() {
            return AccessRestriction.WRITE;
        }

        @Override
        public boolean isPrioritized(T input) {
            return canAccept(input);
        }

        @Override
        public boolean canAccept(T input) {
            return take(input, 1, true) > 0;
        }

        @Override
        public int getPriority() {
            return Integer.MAX_VALUE;
        }

        @Override
        public int getSlot() {
            return 0;
        }

        @Override
        public boolean validForPass(int pass) {
            return pass == 1;
        }
    }

    //? if >=1.8 {
    // AE2 asks crafting first of all, and passes what it does not take on to the drives; it knows crafting by this type and nothing else
    private final class CraftingReturns<T extends IAEStack<T>> extends Returns<T> implements ICraftingGrid {
        CraftingReturns(IStorageChannel<?> channel) {
            super(channel);
        }

        @Override
        public ImmutableCollection<ICraftingPatternDetails> getCraftingFor(IAEItemStack what, ICraftingPatternDetails details, int slot, World world) {
            return ImmutableList.of();
        }

        @Override
        public @Nullable Future<ICraftingJob> beginCraftingJob(World world, IGrid grid, IActionSource source, IAEItemStack what, ICraftingCallback callback) {
            return null;
        }

        @Override
        public @Nullable ICraftingLink submitJob(ICraftingJob job, ICraftingRequester requester, ICraftingCPU cpu, boolean prioritizePower, IActionSource source) {
            return null;
        }

        @Override
        public ImmutableSet<ICraftingCPU> getCpus() {
            return ImmutableSet.of();
        }

        @Override
        public boolean canEmitFor(IAEItemStack what) {
            return false;
        }

        @Override
        public boolean isRequesting(IAEItemStack what) {
            return false;
        }

        @Override
        public long requesting(IAEItemStack what) {
            return 0;
        }

        @Override
        public void onUpdateTick() {
        }

        @Override
        public void removeNode(IGridNode node, IGridHost machine) {
        }

        @Override
        public void addNode(IGridNode node, IGridHost machine) {
        }

        @Override
        public void onSplit(IGridStorage storage) {
        }

        @Override
        public void onJoin(IGridStorage storage) {
        }

        @Override
        public void populateGridStorage(IGridStorage storage) {
        }
    }
    //?}
}
