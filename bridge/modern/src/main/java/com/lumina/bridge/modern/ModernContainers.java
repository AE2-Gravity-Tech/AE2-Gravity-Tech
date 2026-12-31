package com.lumina.bridge.modern;

import appeng.api.behaviors.ExternalStorageStrategy;
import appeng.api.behaviors.GenericInternalInventory;
import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.AEKeyType;
import appeng.api.storage.MEStorage;
import appeng.parts.automation.StackWorldBehaviors;
import com.lumina.bridge.Face;
import com.lumina.bridge.Pos;
import com.lumina.bridge.Positions;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.key.Keys;
import com.lumina.bridge.port.Containers;
import com.lumina.bridge.port.Contents;
import com.lumina.bridge.port.Energy;
import com.lumina.bridge.port.FluidTanks;
import com.lumina.bridge.port.ItemSlots;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;
//? if >=26.1 {
/*import appeng.api.AECapabilities;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandlerUtil;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;
*///?} elif >=1.21 {
import appeng.api.AECapabilities;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
//?} else {
/*import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.energy.IEnergyStorage;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemHandlerHelper;
*///?}

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;

/** The containers blocks show through capabilities, and AE2's own for the kinds of things it does not know as items or fluids. */
final class ModernContainers implements Containers {
    private final ModernWorld world;
    /** AE2's strategies of the kinds other than items and fluids, per block and face. Made once: each holds a cache the level keeps a listener for. */
    private final Map<Pos, List<List<ExternalStorageStrategy>>> strategies = new HashMap<>();

    ModernContainers(ModernWorld world) {
        this.world = world;
    }

    private static @Nullable Direction mc(@Nullable Face face) {
        return face == null ? null : Positions.toMc(face);
    }

    //? if <1.21 {
    /*private <T> @Nullable T capability(Pos pos, @Nullable Face face, Capability<T> cap) {
        BlockEntity be = world.level().getBlockEntity(Positions.toMc(pos));
        return be == null ? null : be.getCapability(cap, mc(face)).resolve().orElse(null);
    }
    *///?}

    @Override
    public @Nullable ItemSlots items(Pos pos, @Nullable Face face) {
        //? if >=26.1 {
        /*var h = world.level().getCapability(Capabilities.Item.BLOCK, Positions.toMc(pos), mc(face));
        *///?} elif >=1.21 {
        var h = world.level().getCapability(Capabilities.ItemHandler.BLOCK, Positions.toMc(pos), mc(face));
        //?} else {
        /*var h = capability(pos, face, ForgeCapabilities.ITEM_HANDLER);
        *///?}
        return h == null ? null : new Items(h);
    }

    //? if >=26.1 {
    /*@Override
    public @Nullable Energy energy(Pos pos, @Nullable Face face) {
        var h = world.level().getCapability(Capabilities.Energy.BLOCK, Positions.toMc(pos), mc(face));
        return h == null ? null : new Fe(h);
    }

    private record Fe(net.neoforged.neoforge.transfer.energy.EnergyHandler h) implements Energy {
        @Override
        public long insert(long amount, boolean simulate) {
            try (Transaction t = Transaction.openRoot()) {
                int in = h.insert((int) Math.min(Integer.MAX_VALUE, amount), t);
                if (!simulate)
                    t.commit();
                return in;
            }
        }

        @Override
        public long extract(long amount, boolean simulate) {
            try (Transaction t = Transaction.openRoot()) {
                int out = h.extract((int) Math.min(Integer.MAX_VALUE, amount), t);
                if (!simulate)
                    t.commit();
                return out;
            }
        }

        // it does not say: one that takes some now is one that takes
        @Override
        public boolean gives() {
            return extract(1, true) > 0;
        }

        @Override
        public boolean takes() {
            return insert(1, true) > 0;
        }

        @Override
        public long stored() {
            return h.getAmountAsLong();
        }

        @Override
        public long capacity() {
            return h.getCapacityAsLong();
        }
    }
    *///?} else {
    @Override
    public @Nullable Energy energy(Pos pos, @Nullable Face face) {
        //? if >=1.21 {
        var h = world.level().getCapability(Capabilities.EnergyStorage.BLOCK, Positions.toMc(pos), mc(face));
        //?} else {
        /*var h = capability(pos, face, ForgeCapabilities.ENERGY);
        *///?}
        return h == null ? null : new Fe(h);
    }

    private record Fe(IEnergyStorage h) implements Energy {
        @Override
        public long insert(long amount, boolean simulate) {
            return h.canReceive() ? h.receiveEnergy((int) Math.min(Integer.MAX_VALUE, amount), simulate) : 0;
        }

        @Override
        public long extract(long amount, boolean simulate) {
            return h.canExtract() ? h.extractEnergy((int) Math.min(Integer.MAX_VALUE, amount), simulate) : 0;
        }

        @Override
        public boolean gives() {
            return h.canExtract();
        }

        @Override
        public boolean takes() {
            return h.canReceive();
        }

        @Override
        public long stored() {
            return h.getEnergyStored();
        }

        @Override
        public long capacity() {
            return h.getMaxEnergyStored();
        }
    }

    //?}

    @Override
    public @Nullable FluidTanks fluids(Pos pos, @Nullable Face face) {
        //? if >=26.1 {
        /*var h = world.level().getCapability(Capabilities.Fluid.BLOCK, Positions.toMc(pos), mc(face));
        *///?} elif >=1.21 {
        var h = world.level().getCapability(Capabilities.FluidHandler.BLOCK, Positions.toMc(pos), mc(face));
        //?} else {
        /*var h = capability(pos, face, ForgeCapabilities.FLUID_HANDLER);
        *///?}
        return h == null ? null : new Fluids(h);
    }

    //? if >=26.1 {
    /*private record Items(ResourceHandler<ItemResource> source) implements ItemSlots {
        public int size() {
            return source.size();
        }

        public @Nullable Key key(int slot) {
            ItemResource in = source.getResource(slot);
            return in.isEmpty() || source.getAmountAsLong(slot) <= 0 ? null : Keys.of(AEItemKey.of(in.toStack(1)));
        }

        public int count(int slot) {
            return source.getAmountAsInt(slot);
        }

        public int limit(int slot) {
            return source.getCapacityAsInt(slot, source.getResource(slot));
        }

        public boolean accepts(int slot) {
            return source.isValid(slot, source.getResource(slot));
        }

        public int insert(int slot, Key key, int amount, boolean simulate) {
            try (Transaction t = Transaction.openRoot()) {
                int in = source.insert(slot, ItemResource.of(stack(key, 1)), amount, t);
                if (!simulate)
                    t.commit();
                return in;
            }
        }

        public int insert(Key key, int amount, boolean simulate) {
            try (Transaction t = Transaction.openRoot()) {
                int in = ResourceHandlerUtil.insertStacking(source, ItemResource.of(stack(key, 1)), amount, t);
                if (!simulate)
                    t.commit();
                return in;
            }
        }

        public int extract(int slot, int amount, boolean simulate) {
            ItemResource what = source.getResource(slot);
            if (what.isEmpty())
                return 0;
            try (Transaction t = Transaction.openRoot()) {
                int out = source.extract(slot, what, amount, t);
                if (!simulate)
                    t.commit();
                return out;
            }
        }
    }

    private record Fluids(ResourceHandler<FluidResource> source) implements FluidTanks {
        public int size() {
            return source.size();
        }

        public @Nullable Key key(int tank) {
            FluidResource in = source.getResource(tank);
            return in.isEmpty() || source.getAmountAsLong(tank) <= 0 ? null : Keys.of(AEFluidKey.of(in.toStack(1)));
        }

        public int amount(int tank) {
            return source.getAmountAsInt(tank);
        }

        public boolean accepts(int tank) {
            return source.isValid(tank, source.getResource(tank));
        }

        public int fill(Key key, int amount, boolean simulate) {
            try (Transaction t = Transaction.openRoot()) {
                int in = ResourceHandlerUtil.insertStacking(source, FluidResource.of(key.handle(AEFluidKey.class).toStack(1)), amount, t);
                if (!simulate)
                    t.commit();
                return in;
            }
        }

        public int drain(Key key, int amount, boolean simulate) {
            try (Transaction t = Transaction.openRoot()) {
                int out = source.extract(FluidResource.of(key.handle(AEFluidKey.class).toStack(1)), amount, t);
                if (!simulate)
                    t.commit();
                return out;
            }
        }
    }
    *///?} else {
    private record Items(IItemHandler source) implements ItemSlots {
        public int size() {
            return source.getSlots();
        }

        public @Nullable Key key(int slot) {
            ItemStack in = source.getStackInSlot(slot);
            return in.isEmpty() ? null : Keys.of(AEItemKey.of(in));
        }

        public int count(int slot) {
            return source.getStackInSlot(slot).getCount();
        }

        public int limit(int slot) {
            return source.getSlotLimit(slot);
        }

        public boolean accepts(int slot) {
            return source.isItemValid(slot, source.getStackInSlot(slot));
        }

        public int insert(int slot, Key key, int amount, boolean simulate) {
            return amount - source.insertItem(slot, stack(key, amount), simulate).getCount();
        }

        public int insert(Key key, int amount, boolean simulate) {
            return amount - ItemHandlerHelper.insertItemStacked(source, stack(key, amount), simulate).getCount();
        }

        public int extract(int slot, int amount, boolean simulate) {
            return source.extractItem(slot, amount, simulate).getCount();
        }
    }

    private record Fluids(IFluidHandler source) implements FluidTanks {
        public int size() {
            return source.getTanks();
        }

        public @Nullable Key key(int tank) {
            FluidStack in = source.getFluidInTank(tank);
            return in.isEmpty() ? null : Keys.of(AEFluidKey.of(in));
        }

        public int amount(int tank) {
            return source.getFluidInTank(tank).getAmount();
        }

        public boolean accepts(int tank) {
            return source.isFluidValid(tank, source.getFluidInTank(tank));
        }

        private static IFluidHandler.FluidAction action(boolean simulate) {
            return simulate ? IFluidHandler.FluidAction.SIMULATE : IFluidHandler.FluidAction.EXECUTE;
        }

        public int fill(Key key, int amount, boolean simulate) {
            return source.fill(key.handle(AEFluidKey.class).toStack(amount), action(simulate));
        }

        public int drain(Key key, int amount, boolean simulate) {
            return source.drain(key.handle(AEFluidKey.class).toStack(amount), action(simulate)).getAmount();
        }
    }
    //?}

    private static ItemStack stack(Key key, int amount) {
        return key.handle(AEItemKey.class).toStack(amount);
    }

    private static Actionable mode(boolean simulate) {
        return simulate ? Actionable.SIMULATE : Actionable.MODULATE;
    }

    @Override
    public @Nullable Contents whole(Pos pos, @Nullable Face face, Key key) {
        //? if >=1.21 {
        GenericInternalInventory inv = world.level().getCapability(AECapabilities.GENERIC_INTERNAL_INV, Positions.toMc(pos), mc(face));
        //?} else {
        /*GenericInternalInventory inv = capability(pos, face, appeng.capabilities.Capabilities.GENERIC_INTERNAL_INV);
        *///?}
        return inv == null ? null : new Whole(inv);
    }

    private record Whole(GenericInternalInventory inv) implements Contents {
        @Override
        public void forEach(BiConsumer<Key, Long> each) {
            for (int s = 0; s < inv.size(); s++)
                if (inv.getKey(s) != null)
                    each.accept(Keys.of(inv.getKey(s)), inv.getAmount(s));
        }

        /** The slots that hold the key first, then empty ones, as inserting stack by stack would. */
        @Override
        public long insert(Key key, long amount, boolean simulate) {
            AEKey what = Keys.toAe(key);
            //? if >=1.21 {
            boolean takes = inv.canInsert() && inv.isSupportedType(what);
            //?} else {
            /*boolean takes = inv.canInsert() && inv.isAllowed(what);
            *///?}
            if (!takes)
                return 0;
            long left = amount;
            if (!simulate)
                inv.beginBatch();
            for (boolean empty : new boolean[]{false, true})
                for (int s = 0; s < inv.size() && left > 0; s++) {
                    AEKey there = inv.getKey(s);
                    if (empty ? there == null : what.equals(there))
                        left -= inv.insert(s, what, left, mode(simulate));
                }
            if (!simulate)
                inv.endBatch();
            return amount - left;
        }

        @Override
        public long extract(Key key, long amount, boolean simulate) {
            AEKey what = Keys.toAe(key);
            long got = 0;
            for (int s = 0; s < inv.size() && got < amount; s++)
                if (what.equals(inv.getKey(s)))
                    got += inv.extract(s, what, amount - got, mode(simulate));
            return got;
        }
    }

    @Override
    public List<Contents> others(Pos pos, Face face, boolean givesOnly) {
        List<List<ExternalStorageStrategy>> byFace = strategies.computeIfAbsent(pos, p -> {
            List<List<ExternalStorageStrategy>> out = new ArrayList<>();
            for (Face f : Face.values()) {
                List<ExternalStorageStrategy> list = new ArrayList<>();
                StackWorldBehaviors.createExternalStorageStrategies(world.level(), Positions.toMc(p), Positions.toMc(f)).forEach((type, strategy) -> {
                    if (type != AEKeyType.items() && type != AEKeyType.fluids())
                        list.add(strategy);
                });
                out.add(list);
            }
            return out;
        });
        List<Contents> out = new ArrayList<>();
        for (ExternalStorageStrategy strategy : byFace.get(face.ordinal())) {
            MEStorage storage = strategy.createWrapper(givesOnly, () -> {
            });
            if (storage != null)
                out.add(new Other(storage));
        }
        return out;
    }

    private record Other(MEStorage storage) implements Contents {
        @Override
        public void forEach(BiConsumer<Key, Long> each) {
            for (var e : storage.getAvailableStacks())
                each.accept(Keys.of(e.getKey()), e.getLongValue());
        }

        @Override
        public long insert(Key key, long amount, boolean simulate) {
            return storage.insert(Keys.toAe(key), amount, mode(simulate), IActionSource.empty());
        }

        @Override
        public long extract(Key key, long amount, boolean simulate) {
            return storage.extract(Keys.toAe(key), amount, mode(simulate), IActionSource.empty());
        }
    }

    @Override
    public void forget(Pos pos) {
        strategies.remove(pos);
    }

    @Override
    public String nameOf(Pos pos) {
        BlockPos at = Positions.toMc(pos);
        BlockEntity be = world.level().getBlockEntity(at);
        return "方塊 " + BuiltInRegistries.BLOCK.getKey(world.level().getBlockState(at).getBlock()) + "，方塊實體 " + (be == null ? "無" : be.getClass().getSimpleName());
    }
}
