package com.lumina.bridge.legacy;

import java.util.List;

import org.jetbrains.annotations.Nullable;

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

import net.minecraft.inventory.IInventory;
import net.minecraft.inventory.ISidedInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.WorldServer;
import net.minecraftforge.fluids.FluidStack;
//? if >=1.8 {
import net.minecraft.util.EnumFacing;
import net.minecraftforge.fluids.capability.CapabilityFluidHandler;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.fluids.capability.IFluidTankProperties;
import net.minecraftforge.items.CapabilityItemHandler;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemHandlerHelper;
import net.minecraftforge.items.wrapper.InvWrapper;
import net.minecraftforge.items.wrapper.SidedInvWrapper;
//?} else {
/*import net.minecraft.block.BlockChest;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.fluids.FluidTankInfo;
import net.minecraftforge.fluids.IFluidHandler;
*///?}

/** The containers blocks show: capabilities on 1.12.2 (or a plain inventory), the inventory and tank interfaces themselves on 1.7.10. */
final class LegacyContainers implements Containers {
    private final WorldServer world;

    LegacyContainers(WorldServer world) {
        this.world = world;
    }

    private @Nullable TileEntity tile(Pos pos) {
        //? if >=1.8 {
        return world.getTileEntity(Positions.toMc(pos));
        //?} else {
        /*return world.getTileEntity(pos.x(), pos.y(), pos.z());
        *///?}
    }

    //? if >=1.8 {
    @Override
    public @Nullable ItemSlots items(Pos pos, @Nullable Face face) {
        TileEntity tile = tile(pos);
        if (tile == null)
            return null;
        EnumFacing side = face == null ? null : Positions.toMc(face);
        IItemHandler h = tile.hasCapability(CapabilityItemHandler.ITEM_HANDLER_CAPABILITY, side)
                ? tile.getCapability(CapabilityItemHandler.ITEM_HANDLER_CAPABILITY, side) : null;
        if (h == null && tile instanceof ISidedInventory sided && side != null)
            h = new SidedInvWrapper(sided, side);
        else if (h == null && tile instanceof IInventory inv)
            h = new InvWrapper(inv);
        return h == null ? null : new Items(h);
    }

    @Override
    public @Nullable Energy energy(Pos pos, @Nullable Face face) {
        TileEntity tile = tile(pos);
        EnumFacing side = face == null ? null : Positions.toMc(face);
        net.minecraftforge.energy.IEnergyStorage h = tile == null || !tile.hasCapability(net.minecraftforge.energy.CapabilityEnergy.ENERGY, side) ? null
                : tile.getCapability(net.minecraftforge.energy.CapabilityEnergy.ENERGY, side);
        return h == null ? null : new Fe(h);
    }

    private record Fe(net.minecraftforge.energy.IEnergyStorage h) implements Energy {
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

    @Override
    public @Nullable FluidTanks fluids(Pos pos, @Nullable Face face) {
        TileEntity tile = tile(pos);
        EnumFacing side = face == null ? null : Positions.toMc(face);
        if (tile == null || !tile.hasCapability(CapabilityFluidHandler.FLUID_HANDLER_CAPABILITY, side))
            return null;
        IFluidHandler h = tile.getCapability(CapabilityFluidHandler.FLUID_HANDLER_CAPABILITY, side);
        return h == null ? null : new Fluids(h);
    }

    private record Items(IItemHandler source) implements ItemSlots {
        public int size() {
            return source.getSlots();
        }

        public @Nullable Key key(int slot) {
            return Stacks.key(source.getStackInSlot(slot));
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
            return amount - source.insertItem(slot, Stacks.of(key, amount), simulate).getCount();
        }

        public int insert(Key key, int amount, boolean simulate) {
            return amount - ItemHandlerHelper.insertItemStacked(source, Stacks.of(key, amount), simulate).getCount();
        }

        public int extract(int slot, int amount, boolean simulate) {
            return source.extractItem(slot, amount, simulate).getCount();
        }
    }

    private record Fluids(IFluidHandler source) implements FluidTanks {
        private IFluidTankProperties tank(int i) {
            return source.getTankProperties()[i];
        }

        public int size() {
            return source.getTankProperties().length;
        }

        public @Nullable Key key(int i) {
            FluidStack in = tank(i).getContents();
            return in == null || in.amount <= 0 ? null : Keys.of(in);
        }

        public int amount(int i) {
            FluidStack in = tank(i).getContents();
            return in == null ? 0 : in.amount;
        }

        public boolean accepts(int i) {
            return tank(i).canFillFluidType(tank(i).getContents());
        }

        public int fill(Key key, int amount, boolean simulate) {
            return source.fill(key.handle(Keys.FluidHandle.class).toStack(amount), !simulate);
        }

        public int drain(Key key, int amount, boolean simulate) {
            FluidStack out = source.drain(key.handle(Keys.FluidHandle.class).toStack(amount), !simulate);
            return out == null ? 0 : out.amount;
        }
    }
    //?} else {
    /*@Override
    public @Nullable ItemSlots items(Pos pos, @Nullable Face face) {
        TileEntity tile = tile(pos);
        if (!(tile instanceof IInventory inv))
            return null;
        if (world.getBlock(pos.x(), pos.y(), pos.z()) instanceof BlockChest chest) {
            // both halves of a double chest; null when something sits on it, which stops a player but not a pipe
            IInventory both = chest.func_149951_m(world, pos.x(), pos.y(), pos.z());
            inv = both != null ? both : inv;
        }
        int[] slots;
        if (face != null && inv instanceof ISidedInventory sided) {
            slots = sided.getAccessibleSlotsFromSide(face.ordinal());
            if (slots == null)
                slots = new int[0];
        } else {
            slots = new int[inv.getSizeInventory()];
            for (int i = 0; i < slots.length; i++)
                slots[i] = i;
        }
        return new Items(inv, slots, face == null ? -1 : face.ordinal(), tile);
    }

    @Override
    public @Nullable Energy energy(Pos pos, @Nullable Face face) {
        TileEntity tile = tile(pos);
        return tile == null || !(Rf.IS_THERE || tile instanceof MachineTile) ? null : Rf.of(tile, face == null ? ForgeDirection.UNKNOWN : Positions.toMc(face));
    }

    // RF, whose classes some other mod brings, or none
    private static final class Rf {
        static final boolean IS_THERE = cpw.mods.fml.common.ModAPIManager.INSTANCE.hasAPI("CoFHAPI|energy");

        static @Nullable Energy of(TileEntity tile, ForgeDirection side) {
            if (tile instanceof MachineTile ours)
                return ours.energy(side);
            boolean takes = tile instanceof cofh.api.energy.IEnergyReceiver, gives = tile instanceof cofh.api.energy.IEnergyProvider;
            if (!takes && !gives)
                return null;
            return new Energy() {
                @Override
                public long insert(long amount, boolean simulate) {
                    return takes ? ((cofh.api.energy.IEnergyReceiver) tile).receiveEnergy(side, (int) Math.min(Integer.MAX_VALUE, amount), simulate) : 0;
                }

                @Override
                public long extract(long amount, boolean simulate) {
                    return gives ? ((cofh.api.energy.IEnergyProvider) tile).extractEnergy(side, (int) Math.min(Integer.MAX_VALUE, amount), simulate) : 0;
                }

                @Override
                public boolean gives() {
                    return gives;
                }

                @Override
                public boolean takes() {
                    return takes;
                }

                @Override
                public long stored() {
                    return takes ? ((cofh.api.energy.IEnergyReceiver) tile).getEnergyStored(side) : ((cofh.api.energy.IEnergyProvider) tile).getEnergyStored(side);
                }

                @Override
                public long capacity() {
                    return takes ? ((cofh.api.energy.IEnergyReceiver) tile).getMaxEnergyStored(side) : ((cofh.api.energy.IEnergyProvider) tile).getMaxEnergyStored(side);
                }
            };
        }
    }

    @Override
    public @Nullable FluidTanks fluids(Pos pos, @Nullable Face face) {
        return tile(pos) instanceof IFluidHandler h ? new Fluids(h, face == null ? ForgeDirection.UNKNOWN : Positions.toMc(face)) : null;
    }

    // side -1: none, so no side's own rules. The source is new for each side: sides of one inventory show other slots
    private static final class Items implements ItemSlots {
        private final IInventory inv;
        private final int[] slots;
        private final int side;
        private final Object source;

        Items(IInventory inv, int[] slots, int side, TileEntity tile) {
            this.inv = inv;
            this.slots = slots;
            this.side = side;
            this.source = side >= 0 && inv instanceof ISidedInventory ? this : tile;
        }

        public Object source() {
            return source;
        }

        public int size() {
            return slots.length;
        }

        public @Nullable Key key(int slot) {
            return Stacks.key(inv.getStackInSlot(slots[slot]));
        }

        public int count(int slot) {
            return Stacks.count(inv.getStackInSlot(slots[slot]));
        }

        public int limit(int slot) {
            return inv.getInventoryStackLimit();
        }

        public boolean accepts(int slot) {
            return inv.isItemValidForSlot(slots[slot], inv.getStackInSlot(slots[slot]));
        }

        public int insert(int slot, Key key, int amount, boolean simulate) {
            int s = slots[slot];
            ItemStack stack = Stacks.of(key, amount), there = inv.getStackInSlot(s);
            int had = Stacks.count(there);
            if (had > 0 && !Stacks.same(there, stack) || !inv.isItemValidForSlot(s, stack)
                    || side >= 0 && inv instanceof ISidedInventory sided && !sided.canInsertItem(s, stack, side))
                return 0;
            int in = Math.min(amount, Math.min(inv.getInventoryStackLimit(), stack.getMaxStackSize()) - had);
            if (in <= 0)
                return 0;
            if (!simulate) {
                inv.setInventorySlotContents(s, Stacks.withCount(stack, had + in));
                inv.markDirty();
            }
            return in;
        }

        public int insert(Key key, int amount, boolean simulate) {
            int left = amount;
            for (boolean empty : new boolean[]{false, true})
                for (int i = 0; i < slots.length && left > 0; i++)
                    if ((count(i) == 0) == empty)
                        left -= insert(i, key, left, simulate);
            return amount - left;
        }

        public int extract(int slot, int amount, boolean simulate) {
            int s = slots[slot];
            ItemStack there = inv.getStackInSlot(s);
            int n = Math.min(amount, Stacks.count(there));
            if (n <= 0 || side >= 0 && inv instanceof ISidedInventory sided && !sided.canExtractItem(s, there, side))
                return 0;
            if (simulate)
                return n;
            int out = Stacks.count(inv.decrStackSize(s, n));
            inv.markDirty();
            return out;
        }
    }

    private record Fluids(IFluidHandler of, ForgeDirection side) implements FluidTanks {
        // each side of a cable has a part of its own; any other block shows the same tanks all round
        public Object source() {
            return of instanceof appeng.api.parts.IPartHost ? this : of;
        }

        private @Nullable FluidStack in(int tank) {
            FluidTankInfo[] all = of.getTankInfo(side);
            return all == null || tank >= all.length || all[tank] == null ? null : all[tank].fluid;
        }

        public int size() {
            FluidTankInfo[] all = of.getTankInfo(side);
            return all == null ? 0 : all.length;
        }

        public @Nullable Key key(int tank) {
            FluidStack in = in(tank);
            return in == null || in.amount <= 0 ? null : Keys.of(in);
        }

        public int amount(int tank) {
            FluidStack in = in(tank);
            return in == null ? 0 : in.amount;
        }

        public boolean accepts(int tank) {
            return of.canFill(side, in(tank).getFluid());
        }

        public int fill(Key key, int amount, boolean simulate) {
            return of.fill(side, key.handle(Keys.FluidHandle.class).toStack(amount), !simulate);
        }

        public int drain(Key key, int amount, boolean simulate) {
            FluidStack out = of.drain(side, key.handle(Keys.FluidHandle.class).toStack(amount), !simulate);
            return out == null ? 0 : out.amount;
        }
    }
    *///?}

    /** Nothing in these versions of AE2 takes a whole amount from outside. */
    @Override
    public @Nullable Contents whole(Pos pos, @Nullable Face face, Key key) {
        return null;
    }

    /** Nor does it know other kinds of things than items and fluids. */
    @Override
    public List<Contents> others(Pos pos, Face face, boolean givesOnly) {
        return List.of();
    }

    @Override
    public void forget(Pos pos) {
    }

    @Override
    public String nameOf(Pos pos) {
        TileEntity tile = tile(pos);
        return "方塊實體 " + (tile == null ? "無" : tile.getClass().getSimpleName());
    }
}
