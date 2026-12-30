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
import com.lumina.bridge.port.ItemSlots;
import com.lumina.bridge.port.World;

import appeng.api.AEApi;
import appeng.api.networking.IGridHost;
import appeng.api.networking.IGridNode;
import appeng.api.util.AECableType;

import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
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
public final class MachineTile extends TileEntity implements Standing, IGridHost, ITickable {
//?} else {
/*public final class MachineTile extends TileEntity implements Standing, IGridHost, ISidedInventory, net.minecraftforge.fluids.IFluidHandler {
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

    // ── hoppers and pipes ──

    private @Nullable ItemSlots slots(@Nullable EnumFacing side) {
        return level() instanceof WorldServer ? machine().slots(side == null ? null : Positions.of(side)) : null;
    }

    private static final Capability<net.minecraftforge.fluids.capability.IFluidHandler> FLUIDS = net.minecraftforge.fluids.capability.CapabilityFluidHandler.FLUID_HANDLER_CAPABILITY;

    private com.lumina.bridge.port.@Nullable FluidTanks tanks(@Nullable EnumFacing side) {
        return level() instanceof WorldServer ? machine().tanks(side == null ? null : Positions.of(side)) : null;
    }

    @Override
    public boolean hasCapability(Capability<?> what, @Nullable EnumFacing side) {
        return what == CapabilityItemHandler.ITEM_HANDLER_CAPABILITY && slots(side) != null || what == FLUIDS && tanks(side) != null || super.hasCapability(what, side);
    }

    @Override
    public <T> @Nullable T getCapability(Capability<T> what, @Nullable EnumFacing side) {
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
            s.extract(i, s.count(i), false);
            return Stacks.isEmpty(stack) ? 0 : s.insert(i, Keys.of(stack), stack.stackSize, false);
        });
    }

    @Override
    public boolean isItemValidForSlot(int slot, ItemStack stack) {
        return !Stacks.isEmpty(stack) && at(slot, 0, (s, i) -> s.insert(i, Keys.of(stack), 1, true)) > 0;
    }

    @Override
    public boolean canInsertItem(int slot, ItemStack stack, int side) {
        return isItemValidForSlot(slot, stack);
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

    // ── ME network ──

    @Override
    public NetworkNode node(NetworkNode.Spec spec) {
        return join(new Ae2Node((WorldServer) level(), pos(), spec));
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

    private @Nullable IGridNode cabled() {
        for (Ae2Node node : nodes)
            if (node.spec.cables())
                return node.node;
        return null;
    }

    //? if >=1.8 {
    @Override
    public @Nullable IGridNode getGridNode(AEPartLocation side) {
        return cabled();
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
        return cabled();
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
