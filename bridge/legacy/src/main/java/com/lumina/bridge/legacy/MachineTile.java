package com.lumina.bridge.legacy;

import java.util.ArrayList;
import java.util.List;

import org.jetbrains.annotations.Nullable;

import com.lumina.bridge.Face;
import com.lumina.bridge.ModId;
import com.lumina.bridge.Pos;
import com.lumina.bridge.content.BlockSpec;
import com.lumina.bridge.content.Machine;
import com.lumina.bridge.content.Site;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.data.Nbt;
import com.lumina.bridge.effect.EffectSpec;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.key.Keys;
import com.lumina.bridge.network.HostNode;
import com.lumina.bridge.network.NetworkHost;
import com.lumina.bridge.network.NetworkNode;
import com.lumina.bridge.network.PatternHolder;
import com.lumina.bridge.network.ProviderNode;
import com.lumina.bridge.port.Energy;
import com.lumina.bridge.port.ItemSlots;
import com.lumina.bridge.port.World;

import appeng.api.AEApi;
import appeng.api.implementations.tiles.ICraftingMachine;
import appeng.api.networking.IGridHost;
import appeng.api.networking.crafting.ICraftingPatternDetails;
import appeng.api.networking.IGridNode;
import appeng.api.util.AECableType;

import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.WorldServer;
//? if >=1.8 {
import com.lumina.bridge.Positions;

import appeng.api.util.AEPartLocation;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ITickable;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import net.minecraftforge.items.CapabilityItemHandler;
//?} else {
/*import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.block.Block;
import net.minecraft.inventory.ISidedInventory;
import net.minecraft.util.AxisAlignedBB;
import net.minecraftforge.common.util.ForgeDirection;
*///?}

/** Where a {@link Machine} stands: passes on what the game asks of its block. On the player's computer there is no machine. */
//? if >=1.8 {
public final class MachineTile extends TileEntity implements Standing, IGridHost, ICraftingMachine, ITickable {
//?} else {
/*@cpw.mods.fml.common.Optional.InterfaceList({@cpw.mods.fml.common.Optional.Interface(iface = "cofh.api.energy.IEnergyReceiver", modid = "CoFHAPI|energy"),
        @cpw.mods.fml.common.Optional.Interface(iface = "cofh.api.energy.IEnergyProvider", modid = "CoFHAPI|energy")})
public final class MachineTile extends TileEntity implements Standing, IGridHost, ICraftingMachine, ISidedInventory, net.minecraftforge.fluids.IFluidHandler,
        cofh.api.energy.IEnergyReceiver, cofh.api.energy.IEnergyProvider {
*///?}
    private static final String TAG = "machine", OWNER = "owner";
    private static final int MOST_STACKS = 4096;

    private @Nullable MachineBlock block;
    private @Nullable Machine machine;
    /** What was saved, until there is a machine to read it: it is made when the block has its world. */
    private Data saved = new Data();
    private boolean running;
    private final List<Ae2Node> nodes = new ArrayList<>();
    /** AE2's number for the player who placed it: a network with a security terminal asks whose it is. */
    private int owner = -1;
    private int ticks;

    /** For the game, which reads it from a save then. */
    public MachineTile() {
    }

    MachineTile(MachineBlock block) {
        this.block = block;
    }

    net.minecraft.world.World level() {
        //? if >=1.8 {
        return world;
        //?} else {
        /*return worldObj;
        *///?}
    }

    BlockSpec spec() {
        if (block == null)
            block = (MachineBlock) getBlockType();
        return block.spec;
    }

    /** Its structure is formed; on the player's computer. */
    boolean looksFormed() {
        return LegacyLooks.ROOM.isFormed(ModId.ID + ":" + spec().id(), pos());
    }

    private static final double FARTHEST = 512;

    @Override
    @SideOnly(Side.CLIENT)
    public double getMaxRenderDistanceSquared() {
        return spec().effect() == null ? super.getMaxRenderDistanceSquared() : FARTHEST * FARTHEST;
    }

    /** All that its effect reaches. */
    @Override
    @SideOnly(Side.CLIENT)
    public AxisAlignedBB getRenderBoundingBox() {
        EffectSpec effect = spec().effect();
        if (effect == null)
            return super.getRenderBoundingBox();
        int x = pos().x(), y = pos().y(), z = pos().z(), reach = effect.reach();
        //? if >=1.8 {
        return new AxisAlignedBB(x - reach, y, z - reach, x + reach + 1, y + effect.up(), z + reach + 1);
        //?} else {
        /*return AxisAlignedBB.getBoundingBox(x - reach, y, z - reach, x + reach + 1, y + effect.up(), z + reach + 1);
        *///?}
    }

    /** On the server only. */
    @Override
    public Machine machine() {
        if (machine == null) {
            machine = spec().machine().apply(this);
            machine.load(saved);
            saved = new Data();
        }
        return machine;
    }

    void placedBy(EntityPlayer player) {
        owner = AEApi.instance().registries().players().getID(player);
    }

    private void start() {
        if (!running) {
            running = true;
            machine().started();
        }
    }

    private void stop() {
        if (running) {
            running = false;
            machine().stopped();
            nodes.forEach(Ae2Node::destroy);        // jobs are handed to the machine here
            nodes.clear();
        }
    }

    @Override
    public void invalidate() {
        super.invalidate();
        stop();
    }

    @Override
    public void onChunkUnload() {
        super.onChunkUnload();
        stop();
    }

    private void tick() {
        if (level().isRemote)
            return;
        // not before the first tick: the blocks round it may not be there yet, and a node looks at them
        start();
        int every = machine().every();
        if (every > 0 && ++ticks % every == 0)
            machine().tick();
    }

    /** @param was the block it stood in, which is not in the world any more */
    private boolean vanishes;

    /** It goes with all that is in it. */
    void vanish() {
        vanishes = true;
    }

    void broken(MachineBlock was) {
        if (vanishes)
            return;
        block = was;
        Pos at = pos();
        machine().broken((key, amount) -> {
            // what a job held may be more than the world can take
            long most = Math.min(amount, (long) MOST_STACKS * key.stackLimit());
            for (long left = most; key.handle(Keys.ItemHandle.class) != null && left > 0; left -= key.stackLimit()) {
                ItemStack stack = Stacks.of(key, (int) Math.min(left, key.stackLimit()));
                EntityItem item = new EntityItem(level(), at.x() + 0.5, at.y() + 0.5, at.z() + 0.5, stack);
                //? if >=1.8 {
                item.setDefaultPickupDelay();
                level().spawnEntity(item);
                //?} else {
                /*item.delayBeforeCanPickup = 10;
                level().spawnEntityInWorld(item);
                *///?}
            }
        });
    }

    // ── the number for its effect, from here to the players' computers ──

    private static final String SHOWN = "shown";
    private int shown;

    @Override
    public void shows(int number) {
        if (shown == number)
            return;
        shown = number;
        //? if >=1.8 {
        IBlockState state = world.getBlockState(getPos());
        world.notifyBlockUpdate(getPos(), state, state, 2);
        //?} else {
        /*level().markBlockForUpdate(xCoord, yCoord, zCoord);
        *///?}
    }

    int shown() {
        return shown;
    }

    private NBTTagCompound told(NBTTagCompound tag) {
        tag.setInteger(SHOWN, shown);
        return tag;
    }

    //? if >=1.8 {
    @Override
    public net.minecraft.network.play.server.@Nullable SPacketUpdateTileEntity getUpdatePacket() {
        return spec().effect() == null ? null : new net.minecraft.network.play.server.SPacketUpdateTileEntity(getPos(), 0, told(new NBTTagCompound()));
    }

    @Override
    public NBTTagCompound getUpdateTag() {
        return told(super.getUpdateTag());
    }

    @Override
    public void handleUpdateTag(NBTTagCompound tag) {
        super.handleUpdateTag(tag);
        shown = tag.getInteger(SHOWN);
    }

    @Override
    public void onDataPacket(net.minecraft.network.NetworkManager from, net.minecraft.network.play.server.SPacketUpdateTileEntity packet) {
        shown = packet.getNbtCompound().getInteger(SHOWN);
    }
    //?} else {
    /*@Override
    public net.minecraft.network.Packet getDescriptionPacket() {
        return spec().effect() == null ? null : new net.minecraft.network.play.server.S35PacketUpdateTileEntity(xCoord, yCoord, zCoord, 0, told(new NBTTagCompound()));
    }

    @Override
    public void onDataPacket(net.minecraft.network.NetworkManager from, net.minecraft.network.play.server.S35PacketUpdateTileEntity packet) {
        shown = packet.func_148857_g().getInteger(SHOWN);
    }
    *///?}

    // ── saving ──

    private NBTTagCompound written() {
        if (machine == null)
            return Nbt.toNbt(saved);
        Data out = new Data();
        machine.save(out);
        return Nbt.toNbt(out);
    }

    @Override
    public void readFromNBT(NBTTagCompound tag) {
        super.readFromNBT(tag);
        if (tag.hasKey(OWNER))
            owner = tag.getInteger(OWNER);
        Data in = Nbt.fromNbt(tag.getCompoundTag(TAG));
        if (machine == null)
            saved = in;
        else
            machine.load(in);
    }

    //? if >=1.8 {
    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound tag) {
        super.writeToNBT(tag);
        tag.setTag(TAG, written());
        tag.setInteger(OWNER, owner);
        return tag;
    }

    @Override
    public void update() {
        tick();
    }

    /** Turned, it is still the same machine. */
    @Override
    public boolean shouldRefresh(net.minecraft.world.World world, BlockPos pos, IBlockState was, IBlockState now) {
        return was.getBlock() != now.getBlock();
    }

    // ── energy ──

    private @Nullable Energy energy(@Nullable EnumFacing side) {
        return level() instanceof WorldServer ? machine().energy(side == null ? null : Positions.of(side)) : null;
    }

    private record Cables(Energy energy) implements net.minecraftforge.energy.IEnergyStorage {
        @Override
        public int receiveEnergy(int most, boolean simulate) {
            return (int) energy.insert(most, simulate);
        }

        @Override
        public int extractEnergy(int most, boolean simulate) {
            return (int) energy.extract(most, simulate);
        }

        @Override
        public int getEnergyStored() {
            return (int) Math.min(Integer.MAX_VALUE, energy.stored());
        }

        @Override
        public int getMaxEnergyStored() {
            return (int) Math.min(Integer.MAX_VALUE, energy.capacity());
        }

        @Override
        public boolean canExtract() {
            return energy.gives();
        }

        @Override
        public boolean canReceive() {
            return true;
        }
    }

    @Override
    public boolean pushPattern(ICraftingPatternDetails details, InventoryCrafting materials, EnumFacing back) {
        return handed(details);
    }

    // ── hoppers and pipes ──

    private @Nullable ItemSlots slots(@Nullable EnumFacing side) {
        return level() instanceof WorldServer ? machine().slots(side == null ? null : Positions.of(side)) : null;
    }

    private static final Capability<net.minecraftforge.energy.IEnergyStorage> ENERGY = net.minecraftforge.energy.CapabilityEnergy.ENERGY;
    private static final Capability<net.minecraftforge.fluids.capability.IFluidHandler> FLUIDS = net.minecraftforge.fluids.capability.CapabilityFluidHandler.FLUID_HANDLER_CAPABILITY;

    private com.lumina.bridge.port.@Nullable FluidTanks tanks(@Nullable EnumFacing side) {
        return level() instanceof WorldServer ? machine().tanks(side == null ? null : Positions.of(side)) : null;
    }

    @Override
    public boolean hasCapability(Capability<?> what, @Nullable EnumFacing side) {
        return what == CapabilityItemHandler.ITEM_HANDLER_CAPABILITY && slots(side) != null || what == FLUIDS && tanks(side) != null || what == ENERGY && energy(side) != null || super.hasCapability(what, side);
    }

    @Override
    public <T> @Nullable T getCapability(Capability<T> what, @Nullable EnumFacing side) {
        if (what == ENERGY && energy(side) != null)
            return ENERGY.cast(new Cables(energy(side)));
        if (what == FLUIDS && tanks(side) != null)
            return FLUIDS.cast(new TankHandler(tanks(side)));
        ItemSlots slots = what == CapabilityItemHandler.ITEM_HANDLER_CAPABILITY ? slots(side) : null;
        return slots == null ? super.getCapability(what, side) : CapabilityItemHandler.ITEM_HANDLER_CAPABILITY.cast(new SlotHandler(slots));
    }
    //?} else {
    /*@Override
    public void writeToNBT(NBTTagCompound tag) {
        super.writeToNBT(tag);
        tag.setTag(TAG, written());
        tag.setInteger(OWNER, owner);
    }

    @Override
    public void updateEntity() {
        tick();
    }

    // turned, it is still the same machine
    @Override
    public boolean shouldRefresh(Block was, Block now, int wasNumber, int nowNumber, net.minecraft.world.World world, int x, int y, int z) {
        return was != now;
    }

    // ── energy ──

    @Nullable Energy energy(ForgeDirection side) {
        return level() instanceof WorldServer ? machine().energy(side == ForgeDirection.UNKNOWN ? null : Face.values()[side.ordinal()]) : null;
    }

    @Override
    public int receiveEnergy(ForgeDirection from, int most, boolean simulate) {
        return energy(from) == null ? 0 : (int) energy(from).insert(most, simulate);
    }

    @Override
    public int extractEnergy(ForgeDirection from, int most, boolean simulate) {
        return energy(from) == null ? 0 : (int) energy(from).extract(most, simulate);
    }

    @Override
    public int getEnergyStored(ForgeDirection from) {
        return energy(from) == null ? 0 : (int) Math.min(Integer.MAX_VALUE, energy(from).stored());
    }

    @Override
    public int getMaxEnergyStored(ForgeDirection from) {
        return energy(from) == null ? 0 : (int) Math.min(Integer.MAX_VALUE, energy(from).capacity());
    }

    @Override
    public boolean canConnectEnergy(ForgeDirection from) {
        return spec().machine() != null && energy(from) != null;
    }

    @Override
    public boolean pushPattern(ICraftingPatternDetails details, InventoryCrafting materials, ForgeDirection back) {
        return handed(details);
    }

    // ── hoppers and pipes: a block's slots have one numbering here, so what its sides show lies one after the other ──

    private static final Face[] SIDES = {null, Face.DOWN, Face.UP, Face.NORTH, Face.SOUTH, Face.WEST, Face.EAST};

    private List<ItemSlots> parts() {
        List<ItemSlots> out = new ArrayList<>();
        if (level() instanceof WorldServer)
            for (Face side : SIDES) {
                ItemSlots slots = machine().slots(side);
                if (slots != null && !out.contains(slots))
                    out.add(slots);
            }
        return out;
    }

    private interface At<T> {
        T slot(ItemSlots slots, int slot);
    }

    private <T> T at(int slot, T none, At<T> what) {
        for (ItemSlots slots : parts()) {
            if (slot < slots.size())
                return what.slot(slots, slot);
            slot -= slots.size();
        }
        return none;
    }

    private @Nullable TankHandler tanks(ForgeDirection side) {
        com.lumina.bridge.port.FluidTanks tanks = level() instanceof WorldServer ? machine().tanks(side == ForgeDirection.UNKNOWN ? null : Face.values()[side.ordinal()]) : null;
        return tanks == null ? null : new TankHandler(tanks);
    }

    @Override
    public int fill(ForgeDirection from, net.minecraftforge.fluids.FluidStack stack, boolean really) {
        return tanks(from) == null ? 0 : tanks(from).fill(stack, really);
    }

    @Override
    public net.minecraftforge.fluids.FluidStack drain(ForgeDirection from, net.minecraftforge.fluids.FluidStack stack, boolean really) {
        return tanks(from) == null ? null : tanks(from).drain(stack, really);
    }

    @Override
    public net.minecraftforge.fluids.FluidStack drain(ForgeDirection from, int most, boolean really) {
        return tanks(from) == null ? null : tanks(from).drain(most, really);
    }

    @Override
    public boolean canFill(ForgeDirection from, net.minecraftforge.fluids.Fluid fluid) {
        return tanks(from) != null;
    }

    @Override
    public boolean canDrain(ForgeDirection from, net.minecraftforge.fluids.Fluid fluid) {
        return tanks(from) != null;
    }

    @Override
    public net.minecraftforge.fluids.FluidTankInfo[] getTankInfo(ForgeDirection from) {
        return tanks(from) == null ? new net.minecraftforge.fluids.FluidTankInfo[0] : tanks(from).info();
    }

    @Override
    public int getSizeInventory() {
        int size = 0;
        for (ItemSlots slots : parts())
            size += slots.size();
        return size;
    }

    @Override
    public int[] getAccessibleSlotsFromSide(int side) {
        ItemSlots shown = level() instanceof WorldServer ? machine().slots(Face.values()[side]) : null;
        int first = 0;
        for (ItemSlots slots : parts()) {
            if (slots == shown) {
                int[] out = new int[slots.size()];
                for (int i = 0; i < out.length; i++)
                    out[i] = first + i;
                return out;
            }
            first += slots.size();
        }
        return new int[0];
    }

    @Override
    public ItemStack getStackInSlot(int slot) {
        return at(slot, null, (s, i) -> s.key(i) == null ? null : Stacks.of(s.key(i), s.count(i)));
    }

    @Override
    public ItemStack decrStackSize(int slot, int amount) {
        return at(slot, null, (s, i) -> {
            Key key = s.key(i);
            int out = key == null ? 0 : s.extract(i, amount, false);
            return out == 0 ? null : Stacks.of(key, out);
        });
    }

    @Override
    public ItemStack getStackInSlotOnClosing(int slot) {
        return null;
    }

    @Override
    public void setInventorySlotContents(int slot, ItemStack stack) {
        at(slot, 0, (s, i) -> {
            s.set(i, Stacks.isEmpty(stack) ? null : Keys.of(stack), Stacks.isEmpty(stack) ? 0 : stack.stackSize);
            return 0;
        });
    }

    @Override
    public boolean isItemValidForSlot(int slot, ItemStack stack) {
        return !Stacks.isEmpty(stack) && at(slot, 0, (s, i) -> s.insert(i, Keys.of(stack), 1, true)) > 0;
    }

    @Override
    public boolean canInsertItem(int slot, ItemStack stack, int side) {
        // a hopper adds to the very stack it was shown, which is only a copy: it may fill empty slots, not add to others
        return at(slot, false, (s, i) -> s.key(i) == null) && isItemValidForSlot(slot, stack);
    }

    @Override
    public boolean canExtractItem(int slot, ItemStack stack, int side) {
        return at(slot, 0, (s, i) -> s.extract(i, 1, true)) > 0;
    }

    @Override
    public int getInventoryStackLimit() {
        int least = 64;
        for (ItemSlots slots : parts())
            for (int i = 0; i < slots.size(); i++)
                least = Math.min(least, slots.limit(i));
        return least;
    }

    @Override
    public String getInventoryName() {
        return getBlockType().getUnlocalizedName() + ".name";
    }

    @Override
    public boolean hasCustomInventoryName() {
        return false;
    }

    @Override
    public boolean isUseableByPlayer(EntityPlayer player) {
        return false;       // it has a screen of its own
    }

    @Override
    public void openInventory() {
    }

    @Override
    public void closeInventory() {
    }
    *///?}

    // ── whole patterns from an interface beside it ──

    private boolean handed(ICraftingPatternDetails details) {
        return !details.isCraftable() && machine().push(Ae2Grid.read(details, (WorldServer) level()), Ae2Provider.sum(details), 1);
    }

    @Override
    public boolean acceptsPlans() {
        return level() instanceof WorldServer && machine().takesPatterns();
    }

    // ── ME network ──

    @Override
    public ProviderNode provider(NetworkNode.Spec spec, PatternHolder holder) {
        return join(new Ae2Provider((WorldServer) level(), pos(), spec, holder, this));
    }

    @Override
    public void working(boolean on) {
        if (looksWorking() == on)
            return;
        //? if >=1.8 {
        world.setBlockState(getPos(), world.getBlockState(getPos()).withProperty(SpecBlock.WORKING, on), 2);
        //?} else {
        /*level().setBlockMetadataWithNotify(xCoord, yCoord, zCoord, level().getBlockMetadata(xCoord, yCoord, zCoord) ^ SpecBlock.WORKS, 2);
        *///?}
    }

    boolean looksWorking() {
        //? if >=1.8 {
        IBlockState state = world.getBlockState(getPos());
        return state.getPropertyKeys().contains(SpecBlock.WORKING) && state.getValue(SpecBlock.WORKING);
        //?} else {
        /*return spec().nature().works() && (level().getBlockMetadata(xCoord, yCoord, zCoord) & SpecBlock.WORKS) != 0;
        *///?}
    }

    @Override
    public NetworkNode node(NetworkNode.Spec spec) {
        return join(spec.source() != null ? new Ae2Source((WorldServer) level(), pos(), spec) : new Ae2Node((WorldServer) level(), pos(), spec));
    }

    @Override
    public HostNode host(NetworkNode.Spec spec, NetworkHost host) {
        return join(new Ae2Host((WorldServer) level(), pos(), spec, host));
    }

    private <T extends Ae2Node> T join(T node) {
        node.picture = new ItemStack(block);
        node.refused = this::securityBreak;
        nodes.add(node);
        node.join(owner);
        return node;
    }

    private @Nullable IGridNode cabled(int side) {
        for (Ae2Node node : nodes)
            if (node.spec.cables() && (node.spec.only() == null || node.spec.only().ordinal() == side))
                return node.node;
        return null;
    }

    //? if >=1.8 {
    @Override
    public @Nullable IGridNode getGridNode(AEPartLocation side) {
        return cabled(side.ordinal());
    }

    @Override
    public AECableType getCableConnectionType(AEPartLocation side) {
        return AECableType.SMART;
    }

    @Override
    public void securityBreak() {
        world.destroyBlock(pos, true);
    }
    //?} else {
    /*@Override
    public IGridNode getGridNode(ForgeDirection side) {
        return cabled(side.ordinal());
    }

    @Override
    public AECableType getCableConnectionType(ForgeDirection side) {
        return AECableType.SMART;
    }

    @Override
    public void securityBreak() {
        worldObj.func_147480_a(xCoord, yCoord, zCoord, true);
    }
    *///?}

    // ── Site ──

    @Override
    public World world() {
        return Worlds.of((WorldServer) level());
    }

    @Override
    public Pos pos() {
        //? if >=1.8 {
        return Positions.of(getPos());
        //?} else {
        /*return Pos.of(xCoord, yCoord, zCoord);
        *///?}
    }

    @Override
    public Face front() {
        return block != null && !block.turns() ? Face.NORTH : SpecBlock.front(getBlockMetadata());
    }

    @Override
    public void changed() {
        markDirty();
    }

    @Override
    public boolean isNear(EntityPlayer player) {
        return !player.isDead && !isInvalid() && level() == player.getEntityWorld() && player.getDistanceSq(pos().x() + 0.5, pos().y() + 0.5, pos().z() + 0.5) <= 64;
    }

    @Override
    public void open(net.minecraft.entity.player.EntityPlayerMP player, com.lumina.bridge.screen.ScreenSpec screen) {
        LegacyScreens.open(player, screen, this, 0);
    }
}
