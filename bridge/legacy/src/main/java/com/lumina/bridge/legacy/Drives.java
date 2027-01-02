package com.lumina.bridge.legacy;

import com.lumina.bridge.content.Cell;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.port.Contents;
import com.lumina.bridge.port.IBigStorage;
import com.lumina.bridge.port.Pouring;

import appeng.api.AEApi;
import appeng.api.config.Actionable;
import appeng.api.implementations.tiles.IChestOrDrive;
import appeng.api.networking.IGrid;
import appeng.api.networking.IGridHost;
import appeng.api.networking.IGridNode;
import appeng.api.networking.storage.IStorageGrid;
import appeng.api.storage.data.IAEFluidStack;
import appeng.api.storage.data.IAEItemStack;
import appeng.api.storage.data.IAEStack;
import appeng.items.storage.ItemCreativeStorageCell;
import appeng.tile.AEBaseInvTile;
import net.minecraft.item.ItemStack;

//? if >=1.8 {
import appeng.me.helpers.BaseActionSource;
import appeng.api.storage.IMEInventoryHandler;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.IItemHandlerModifiable;
//?} else {
/*import appeng.api.networking.security.BaseActionSource;
import appeng.api.storage.IMEInventoryHandler;
import appeng.util.item.AEItemStackType;
import net.minecraft.inventory.IInventory;
*///?}

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Predicate;

/** What AE2 does not say of what lies in a network's drives: exact amounts, and what never runs out. Looked at once a tick at most. */
final class Drives {
    private static final int POUR_TICKS = 10;
    private final IGrid grid;
    private final List<IBigStorage> big = new ArrayList<>();
    private final List<Predicate<Key>> endless = new ArrayList<>();
    private int ticks, looked = -1;

    Drives(IGrid grid) {
        this.grid = grid;
    }

    private interface Slot {
        /** @param empty makes it so */
        void at(ItemStack stack, appeng.api.storage.ISaveProvider drive, Runnable empty);
    }

    private void each(Slot to) {
        for (Class<? extends IGridHost> kind : grid.getMachinesClasses())
            if (IChestOrDrive.class.isAssignableFrom(kind))
                for (IGridNode node : grid.getMachines(kind)) {
                    if (!node.isActive() || !(node.getMachine() instanceof AEBaseInvTile tile))
                        continue;
                    //? if >=1.8 {
                    IItemHandler slots = tile.getInternalInventory();
                    int size = slots.getSlots();
                    //?} else {
                    /*IInventory slots = tile.getInternalInventory();
                    int size = slots.getSizeInventory();
                    *///?}
                    for (int i = 0; i < size; i++) {
                        int slot = i;
                        ItemStack stack = slots.getStackInSlot(i);
                        if (!Stacks.isEmpty(stack))
                            to.at(stack, (IChestOrDrive) tile, () -> {
                                //? if >=1.8 {
                                ((IItemHandlerModifiable) slots).setStackInSlot(slot, ItemStack.EMPTY);
                                //?} else {
                                /*slots.setInventorySlotContents(slot, null);
                                *///?}
                            });
                    }
                }
    }

    /** Every cell in a drive or chest that works. */
    void cells(java.util.function.BiConsumer<ItemStack, Object> to) {
        each((stack, drive, empty) -> to.accept(stack, drive));
    }

    static boolean neverRunsOut(ItemStack cell, Key key) {
        return cell.getItem() instanceof ItemCreativeStorageCell && gives(cell, key);
    }

    /** How much of it a cell of AE2's holds. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    static long inside(ItemStack cell, Key key) {
        boolean fluid = key.kind() == Key.Kind.FLUID;
        //? if >=1.8 {
        IMEInventoryHandler inside = AEApi.instance().registries().cell().getCellInventory(cell, null, (appeng.api.storage.IStorageChannel) (fluid ? Ae2Stacks.fluids() : Ae2Stacks.items()));
        //?} else {
        /*IMEInventoryHandler inside = AEApi.instance().registries().cell().getCellInventory(cell, null, fluid ? appeng.util.item.AEFluidStackType.FLUID_STACK_TYPE : AEItemStackType.ITEM_STACK_TYPE);
        *///?}
        return inside == null ? 0 : Places.listed(inside, key);
    }

    private void look() {
        if (looked == ticks)
            return;
        looked = ticks;
        big.clear();
        endless.clear();
        each((stack, drive, empty) -> {
            if (stack.getItem() instanceof CellItem) {
                CellItem.Inside inside = CellItem.open(stack, drive);
                if (inside == null)
                    return;
                if (inside.open.exact() != null)
                    big.add(new Exact(inside.open.exact()));
                endless.add(inside.open::isEndless);
            } else if (stack.getItem() instanceof ItemCreativeStorageCell)
                endless.add(key -> gives(stack, key));
        });
        for (Class<? extends IGridHost> kind : grid.getMachinesClasses())
            if (Ae2Node.class.isAssignableFrom(kind))
                for (IGridNode node : grid.getMachines(kind))
                    if (node.isActive() && ((Ae2Node) node.getMachine()).spec.source() != null) {
                        endless.add(((Ae2Node) node.getMachine()).spec.source().storage()::isEndless);
                        if (((Ae2Node) node.getMachine()).spec.source().storage() instanceof IBigStorage exact)
                            big.add(new Exact(exact));
                    }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static boolean gives(ItemStack cell, Key key) {
        IAEItemStack one = Ae2Stacks.item(key, 1);
        //? if >=1.8 {
        IMEInventoryHandler inside = AEApi.instance().registries().cell().getCellInventory(cell, null, Ae2Stacks.items());
        //?} else {
        /*IMEInventoryHandler inside = AEApi.instance().registries().cell().getCellInventory(cell, null, AEItemStackType.ITEM_STACK_TYPE);
        *///?}
        return one != null && inside != null && inside.extractItems(one, Actionable.SIMULATE, new BaseActionSource()) != null;
    }

    List<IBigStorage> big() {
        look();
        return big;
    }

    boolean isEndless(Key key) {
        look();
        for (Predicate<Key> each : endless)
            if (each.test(key))
                return true;
        return false;
    }

    /** What pours out in its drive does so. */
    void tick(Contents network) {
        if (++ticks % POUR_TICKS != 0)
            return;
        List<Runnable> gone = new ArrayList<>();
        List<IBigStorage> full = new ArrayList<>();
        each((stack, drive, empty) -> {
            if (!(stack.getItem() instanceof CellItem item) || !item.cell.poursOut())
                return;
            CellItem.Inside inside = CellItem.open(stack, drive);
            if (inside == null)
                return;
            if (inside.open.state() == Cell.State.EMPTY)
                gone.add(empty);
            else
                full.add(new Exact(inside.open.exact()));
        });
        full.forEach(each -> Pouring.pour(each, network));
        gone.forEach(Runnable::run);
    }

    /** It tells AE2, which keeps a list of what there is. */
    private final class Exact implements IBigStorage {
        private final IBigStorage in;

        Exact(IBigStorage in) {
            this.in = in;
        }

        private BigInteger tell(Key key, BigInteger moved, boolean out, boolean simulate) {
            if (simulate || moved.signum() == 0)
                return moved;
            long change = moved.min(BigInteger.valueOf(Long.MAX_VALUE)).longValue();
            IStorageGrid storage = grid.getCache(IStorageGrid.class);
            IAEItemStack item = Ae2Stacks.item(key, out ? -change : change);
            IAEFluidStack fluid = item == null ? Ae2Stacks.fluid(key, out ? -change : change) : null;
            List<? extends IAEStack<?>> changes = Collections.singletonList(item != null ? item : fluid);
            //? if >=1.8 {
            storage.postAlterationOfStoredItems(item != null ? Ae2Stacks.items() : Ae2Stacks.fluids(), changes, new BaseActionSource());
            //?} else {
            /*storage.postAlterationOfStoredItems(item != null ? appeng.api.storage.StorageChannel.ITEMS : appeng.api.storage.StorageChannel.FLUIDS, changes, new BaseActionSource());
            *///?}
            return moved;
        }

        @Override
        public BigInteger getAmount(Key key) {
            return in.getAmount(key);
        }

        @Override
        public BigInteger insertBig(Key key, BigInteger amount, boolean simulate) {
            return tell(key, in.insertBig(key, amount, simulate), false, simulate);
        }

        @Override
        public BigInteger extractBig(Key key, BigInteger amount, boolean simulate) {
            return tell(key, in.extractBig(key, amount, simulate), true, simulate);
        }

        @Override
        public void forEachStored(BiConsumer<Key, BigInteger> action) {
            in.forEachStored(action);
        }
    }
}
