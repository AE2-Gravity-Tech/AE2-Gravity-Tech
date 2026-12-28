package com.lumina.bridge.legacy;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;

import org.jetbrains.annotations.Nullable;

import com.lumina.bridge.key.Key;
import com.lumina.bridge.key.Keys;
import com.lumina.bridge.port.Contents;

import appeng.api.AEApi;
import appeng.api.config.Actionable;
import appeng.api.networking.IGrid;
import appeng.api.networking.crafting.ICraftingPatternDetails;
import appeng.api.networking.security.IActionHost;
import appeng.api.networking.storage.IStorageGrid;
import appeng.api.storage.IMEInventory;
import appeng.api.storage.data.IAEFluidStack;
import appeng.api.storage.data.IAEItemStack;
import appeng.api.storage.data.IAEStack;
import appeng.api.storage.data.IItemList;
//? if >=1.8 {
import appeng.api.networking.security.IActionSource;
import appeng.api.storage.channels.IFluidStorageChannel;
import appeng.api.storage.channels.IItemStorageChannel;
import appeng.me.helpers.MachineSource;
//?} else {
/*import appeng.api.networking.security.BaseActionSource;
import appeng.api.networking.security.MachineSource;
*///?}

/** AE2's stacks, which carry an amount, as {@link Key}s, which do not; and a network's storage through them. */
final class Ae2Stacks {
    private Ae2Stacks() {
    }

    //? if >=1.8 {
    static IItemStorageChannel items() {
        return AEApi.instance().storage().getStorageChannel(IItemStorageChannel.class);
    }

    static IFluidStorageChannel fluids() {
        return AEApi.instance().storage().getStorageChannel(IFluidStorageChannel.class);
    }
    //?}

    static Key key(IAEStack<?> stack) {
        if (stack instanceof IAEFluidStack fluid)
            return Keys.of(fluid.getFluidStack());
        //? if >=1.8 {
        return Keys.of(((IAEItemStack) stack).createItemStack());
        //?} else {
        /*return Keys.of(((IAEItemStack) stack).getItemStack());
        *///?}
    }

    /** Null for what is no item. */
    static @Nullable IAEItemStack item(Key key, long amount) {
        Keys.ItemHandle h = key.handle(Keys.ItemHandle.class);
        if (h == null)
            return null;
        //? if >=1.8 {
        IAEItemStack s = items().createStack(h.toStack(1));
        //?} else {
        /*IAEItemStack s = AEApi.instance().storage().createItemStack(h.toStack(1));
        *///?}
        s.setStackSize(amount);
        return s;
    }

    static @Nullable IAEFluidStack fluid(Key key, long amount) {
        Keys.FluidHandle h = key.handle(Keys.FluidHandle.class);
        if (h == null)
            return null;
        //? if >=1.8 {
        IAEFluidStack s = fluids().createStack(h.toStack(1));
        //?} else {
        /*IAEFluidStack s = AEApi.instance().storage().createFluidStack(h.toStack(1));
        *///?}
        s.setStackSize(amount);
        return s;
    }

    /** @param as in whose name; asked each time */
    static Contents storage(IGrid grid, java.util.function.Supplier<@Nullable IActionHost> as) {
        return new Contents() {
            private IStorageGrid storage() {
                return grid.getCache(IStorageGrid.class);
            }

            private IMEInventory<IAEItemStack> itemStore() {
                //? if >=1.8 {
                return storage().getInventory(items());
                //?} else {
                /*return storage().getItemInventory();
                *///?}
            }

            private IMEInventory<IAEFluidStack> fluidStore() {
                //? if >=1.8 {
                return storage().getInventory(fluids());
                //?} else {
                /*return storage().getFluidInventory();
                *///?}
            }

            @Override
            public void forEach(BiConsumer<Key, Long> each) {
                //? if >=1.8 {
                all(itemStore().getAvailableItems(items().createList()), each);
                all(fluidStore().getAvailableItems(fluids().createList()), each);
                //?} else {
                /*all(itemStore().getAvailableItems(AEApi.instance().storage().createItemList()), each);
                all(fluidStore().getAvailableItems(AEApi.instance().storage().createFluidList()), each);
                *///?}
            }

            private <T extends IAEStack<T>> void all(IItemList<T> list, BiConsumer<Key, Long> each) {
                for (T s : list)
                    if (s.getStackSize() > 0)
                        each.accept(key(s), s.getStackSize());
            }

            @Override
            public long insert(Key key, long amount, boolean simulate) {
                IAEItemStack item = item(key, amount);
                if (item != null)
                    return amount - size(itemStore().injectItems(item, mode(simulate), source()));
                IAEFluidStack fluid = fluid(key, amount);
                return fluid == null ? 0 : amount - size(fluidStore().injectItems(fluid, mode(simulate), source()));
            }

            @Override
            public long extract(Key key, long amount, boolean simulate) {
                IAEItemStack item = item(key, amount);
                if (item != null)
                    return size(itemStore().extractItems(item, mode(simulate), source()));
                IAEFluidStack fluid = fluid(key, amount);
                return fluid == null ? 0 : size(fluidStore().extractItems(fluid, mode(simulate), source()));
            }

            //? if >=1.8 {
            private static final IActionSource NOBODY = new appeng.me.helpers.BaseActionSource();

            private IActionSource source() {
                return as.get() == null ? NOBODY : new MachineSource(as.get());
            }
            //?} else {
            /*private static final BaseActionSource NOBODY = new BaseActionSource();

            private BaseActionSource source() {
                return as.get() == null ? NOBODY : new MachineSource(as.get());
            }
            *///?}
        };
    }

    private static Actionable mode(boolean simulate) {
        return simulate ? Actionable.SIMULATE : Actionable.MODULATE;
    }

    static long size(@Nullable IAEStack<?> stack) {
        return stack == null ? 0 : stack.getStackSize();
    }

    /** The pattern's slots, empty ones null; on 1.7.10 they may be fluids too. */
    static IAEStack<?>[] inputs(ICraftingPatternDetails details) {
        //? if >=1.8 {
        return details.getInputs();
        //?} else {
        /*return details.getAEInputs();
        *///?}
    }

    static IAEStack<?>[] outputs(ICraftingPatternDetails details) {
        //? if >=1.8 {
        return details.getOutputs();
        //?} else {
        /*return details.getAEOutputs();
        *///?}
    }

    static List<IAEStack<?>> present(IAEStack<?>[] slots) {
        List<IAEStack<?>> out = new ArrayList<>();
        for (IAEStack<?> s : slots)
            if (s != null)
                out.add(s);
        return out;
    }
}
