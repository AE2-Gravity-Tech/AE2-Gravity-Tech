package com.lumina.bridge.modern;

import appeng.api.networking.GridHelper;
import appeng.api.networking.IGridNode;
import appeng.api.networking.IInWorldGridNodeHost;
import appeng.api.stacks.AEItemKey;
import appeng.api.util.AECableType;
import com.lumina.bridge.Face;
import com.lumina.bridge.ModId;
import com.lumina.bridge.Pos;
import com.lumina.bridge.Positions;
import com.lumina.bridge.content.BlockSpec;
import com.lumina.bridge.content.Machine;
import com.lumina.bridge.content.Site;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.data.Nbt;
import com.lumina.bridge.effect.EffectSpec;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.network.HostNode;
import com.lumina.bridge.network.NetworkHost;
import com.lumina.bridge.network.NetworkNode;
import com.lumina.bridge.network.PatternHolder;
import com.lumina.bridge.network.ProviderNode;
import com.lumina.bridge.port.Energy;
import appeng.api.crafting.IPatternDetails;
import appeng.api.implementations.blockentities.ICraftingMachine;
import appeng.api.implementations.blockentities.PatternContainerGroup;
import appeng.api.stacks.KeyCounter;
import com.lumina.bridge.port.FluidTanks;
import com.lumina.bridge.port.ItemSlots;
import com.lumina.bridge.port.World;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
//? if >=26.1 {
/*import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
*///?} elif >=1.21 {
import net.minecraft.core.HolderLookup;
import net.neoforged.neoforge.items.IItemHandler;
//?} else {
/*import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.items.IItemHandler;
*///?}
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/** Where a {@link Machine} stands: passes on what the game asks of its block. On the player's computer there is no machine. */
public final class MachineEntity extends BlockEntity implements Standing, IInWorldGridNodeHost {
    private static final String TAG = "machine";
    private static final int MOST_STACKS = 4096;

    private final MachineBlock block;
    private @Nullable Machine machine;
    /** What was saved, until there is a machine to read it: it is made when the block has its world. */
    private Data saved = new Data();
    private boolean running;
    private final List<Ae2Node> nodes = new ArrayList<>();
    private int ticks;

    MachineEntity(MachineBlock block, BlockPos pos, BlockState state) {
        super(block.type, pos, state);
        this.block = block;
    }

    public BlockSpec spec() {
        return block.spec;
    }

    /** Its structure is formed; on the player's computer. */
    public boolean looksFormed() {
        return ModernLooks.ROOM.isFormed(ModId.ID + ":" + block.spec.id(), pos());
    }

    /** All that its effect reaches. */
    public AABB effectBox() {
        EffectSpec effect = block.spec.effect();
        BlockPos at = getBlockPos();
        return effect == null ? new AABB(at)
                : new AABB(at.getX() - effect.reach(), at.getY(), at.getZ() - effect.reach(), at.getX() + effect.reach() + 1, at.getY() + effect.up(), at.getZ() + effect.reach() + 1);
    }

    //? if <1.21 {
    /*@Override
    public AABB getRenderBoundingBox() {
        return effectBox();
    }
    *///?}

    /** On the server only. */
    @Override
    public Machine machine() {
        if (machine == null) {
            machine = block.spec.machine().apply(this);
            machine.load(saved);
            saved = new Data();
        }
        return machine;
    }

    @Override
    public void onLoad() {
        super.onLoad();
        // the blocks round it may not be there yet, and a node looks at them
        if (level instanceof ServerLevel)
            GridHelper.onFirstTick(this, MachineEntity::start);
        else
            ModernLooks.SEEN.computeIfAbsent(ModId.ID + ":" + block.spec.id(), id -> java.util.concurrent.ConcurrentHashMap.newKeySet()).add(this);
    }

    private void start() {
        if (!running) {
            running = true;
            machine().started();
        }
    }

    private void unseen() {
        java.util.Set<MachineEntity> seen = ModernLooks.SEEN.get(ModId.ID + ":" + block.spec.id());
        if (seen != null)
            seen.remove(this);
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        unseen();
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        unseen();
        if (running) {
            running = false;
            machine().stopped();
            nodes.forEach(Ae2Node::destroy);        // jobs are handed to the machine here
            nodes.clear();
        }
    }

    void tick() {
        int every = machine().every();
        if (every > 0 && ++ticks % every == 0)
            machine().tick();
    }

    private boolean vanishes;

    /** It goes with all that is in it. */
    void vanish() {
        vanishes = true;
    }

    void broken() {
        if (vanishes)
            return;
        BlockPos at = getBlockPos();
        machine().broken((key, amount) -> {
            AEItemKey item = key.handle(AEItemKey.class);
            // what a job held may be more than the world can take
            long most = Math.min(amount, (long) MOST_STACKS * key.stackLimit());
            for (long left = most; item != null && left > 0; left -= key.stackLimit())
                Containers.dropItemStack(level, at.getX(), at.getY(), at.getZ(), item.toStack((int) Math.min(left, key.stackLimit())));
        });
    }

    // ── saving ──

    private CompoundTag written() {
        if (machine == null)
            return Nbt.toNbt(saved);
        Data out = new Data();
        machine.save(out);
        return Nbt.toNbt(out);
    }

    // ── the number for its effect, from here to the players' computers ──

    private static final String SHOWN = "shown";
    private int shown;

    @Override
    public void shows(int number) {
        if (shown == number)
            return;
        shown = number;
        level.sendBlockUpdated(getBlockPos(), getBlockState(), getBlockState(), net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
    }

    public int shown() {
        return shown;
    }

    private CompoundTag told(CompoundTag tag) {
        if (block.spec.effect() != null)
            tag.putInt(SHOWN, shown);
        return tag;
    }

    @Override
    public net.minecraft.network.protocol.@Nullable Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getUpdatePacket() {
        return block.spec.effect() == null ? null : net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }

    //? if >=26.4 {
    /*@Override
    public CompoundTag getUpdateTag(net.minecraft.core.HolderGetter.Provider registries) {
        return told(super.getUpdateTag(registries));
    }
    *///?} elif >=1.21 {
    @Override
    public CompoundTag getUpdateTag(net.minecraft.core.HolderLookup.Provider registries) {
        return told(super.getUpdateTag(registries));
    }
    //?} else {
    /*@Override
    public CompoundTag getUpdateTag() {
        return told(super.getUpdateTag());
    }
    *///?}

    private void read(CompoundTag tag) {
        Data in = Nbt.fromNbt(tag);
        if (machine == null)
            saved = in;
        else
            machine.load(in);
    }

    //? if >=26.1 {
    /*@Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.store(TAG, CompoundTag.CODEC, written());
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        shown = input.getIntOr(SHOWN, shown);
        read(input.read(TAG, CompoundTag.CODEC).orElseGet(CompoundTag::new));
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (level instanceof ServerLevel)
            broken();
    }
    *///?} elif >=1.21 {
    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put(TAG, written());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains(SHOWN))
            shown = tag.getInt(SHOWN);
        read(tag.getCompound(TAG));
    }
    //?} else {
    /*@Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.put(TAG, written());
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.contains(SHOWN))
            shown = tag.getInt(SHOWN);
        read(tag.getCompound(TAG));
    }
    *///?}

    // ── hoppers and pipes ──

    private @Nullable ItemSlots slots(@Nullable Direction side) {
        return level instanceof ServerLevel ? machine().slots(side == null ? null : Positions.of(side)) : null;
    }

    //? if >=26.1 {
    /*@Nullable ResourceHandler<ItemResource> items(@Nullable Direction side) {
        ItemSlots slots = slots(side);
        return slots == null ? null : new SlotHandler(slots);
    }
    *///?} else {
    @Nullable IItemHandler items(@Nullable Direction side) {
        ItemSlots slots = slots(side);
        return slots == null ? null : new SlotHandler(slots);
    }
    //?}

    private @Nullable FluidTanks tanks(@Nullable Direction side) {
        return level instanceof ServerLevel ? machine().tanks(side == null ? null : Positions.of(side)) : null;
    }

    //? if >=26.1 {
    /*@Nullable ResourceHandler<net.neoforged.neoforge.transfer.fluid.FluidResource> fluids(@Nullable Direction side) {
        FluidTanks tanks = tanks(side);
        return tanks == null ? null : new TankHandler(tanks);
    }
    *///?} elif >=1.21 {
    net.neoforged.neoforge.fluids.capability.@Nullable IFluidHandler fluids(@Nullable Direction side) {
        FluidTanks tanks = tanks(side);
        return tanks == null ? null : new TankHandler(tanks);
    }
    //?}

    //? if <1.21 {
    /*// by side, the last for no side; who asked keeps it until it is said to be over
    @SuppressWarnings("unchecked")
    private final LazyOptional<IItemHandler>[] given = new LazyOptional[7];

    @Override
    public <T> LazyOptional<T> getCapability(Capability<T> what, @Nullable Direction side) {
        if (what == ForgeCapabilities.ENERGY && !isRemoved() && energy(side) != null)
            return LazyOptional.of(() -> new Cables(energy(side))).cast();
        if (what == appeng.capabilities.Capabilities.CRAFTING_MACHINE && !isRemoved() && handed(side) != null)
            return LazyOptional.of(() -> handed(side)).cast();
        FluidTanks tanks = what == ForgeCapabilities.FLUID_HANDLER && !isRemoved() ? tanks(side) : null;
        if (tanks != null)
            return LazyOptional.of(() -> new TankHandler(tanks)).cast();
        if (what != ForgeCapabilities.ITEM_HANDLER || isRemoved())
            return super.getCapability(what, side);
        int at = side == null ? 6 : side.ordinal();
        if (given[at] == null) {
            IItemHandler items = items(side);
            if (items == null)
                return super.getCapability(what, side);
            given[at] = LazyOptional.of(() -> items);
        }
        return given[at].cast();
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        for (int i = 0; i < given.length; i++)
            if (given[i] != null) {
                given[i].invalidate();
                given[i] = null;
            }
    }
    *///?}

    // ── ME network ──

    @Override
    public NetworkNode node(NetworkNode.Spec spec) {
        return join(new Ae2Node((ServerLevel) level, pos(), spec));
    }

    @Override
    public ProviderNode provider(NetworkNode.Spec spec, PatternHolder holder) {
        return join(new Ae2Provider((ServerLevel) level, pos(), spec, holder, block));
    }

    @Override
    public void working(boolean on) {
        if (getBlockState().getValue(SpecBlock.WORKING) != on)
            level.setBlock(getBlockPos(), getBlockState().setValue(SpecBlock.WORKING, on), net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
    }

    /** On the player's computer. */
    public boolean looksWorking() {
        return getBlockState().hasProperty(SpecBlock.WORKING) && getBlockState().getValue(SpecBlock.WORKING);
    }

    // ── energy ──

    private @Nullable Energy energy(@Nullable Direction side) {
        return level instanceof ServerLevel ? machine().energy(side == null ? null : Positions.of(side)) : null;
    }

    //? if >=26.1 {
    /*net.neoforged.neoforge.transfer.energy.@Nullable EnergyHandler cables(@Nullable Direction side) {
        Energy energy = energy(side);
        return energy == null ? null : new Cables(energy);
    }

    // what came in is remembered until the transaction is over
    private static final class Cables extends net.neoforged.neoforge.transfer.transaction.SnapshotJournal<long[]> implements net.neoforged.neoforge.transfer.energy.EnergyHandler {
        private final Energy energy;
        private long coming, going;

        Cables(Energy energy) {
            this.energy = energy;
        }

        @Override
        protected long[] createSnapshot() {
            return new long[]{coming, going};
        }

        @Override
        protected void revertToSnapshot(long[] before) {
            coming = before[0];
            going = before[1];
        }

        @Override
        protected void onRootCommit(long[] before) {
            if (coming > 0)
                energy.insert(coming, false);
            if (going > 0)
                energy.extract(going, false);
            coming = going = 0;
        }

        @Override
        public long getAmountAsLong() {
            return energy.gives() ? energy.stored() - going : energy.stored() + coming;
        }

        @Override
        public long getCapacityAsLong() {
            return energy.capacity();
        }

        @Override
        public int insert(int amount, net.neoforged.neoforge.transfer.transaction.TransactionContext transaction) {
            int in = (int) Math.max(0, energy.insert(coming + amount, true) - coming);
            if (in > 0) {
                updateSnapshots(transaction);
                coming += in;
            }
            return in;
        }

        @Override
        public int extract(int amount, net.neoforged.neoforge.transfer.transaction.TransactionContext transaction) {
            int out = energy.gives() ? (int) Math.max(0, energy.extract(going + amount, true) - going) : 0;
            if (out > 0) {
                updateSnapshots(transaction);
                going += out;
            }
            return out;
        }
    }
    *///?} elif >=1.21 {
    net.neoforged.neoforge.energy.@Nullable IEnergyStorage cables(@Nullable Direction side) {
        Energy energy = energy(side);
        return energy == null ? null : new Cables(energy);
    }

    private record Cables(Energy energy) implements net.neoforged.neoforge.energy.IEnergyStorage {
    //?} else {
    /*private record Cables(Energy energy) implements net.minecraftforge.energy.IEnergyStorage {
    *///?}
        //? if <26.1 {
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
    //?}

    java.util.List<com.lumina.bridge.content.Text> about() {
        return level instanceof ServerLevel ? machine().about() : java.util.List.of();
    }

    // ── whole patterns from a provider beside it ──

    public boolean takesPatterns() {
        return machine().takesPatterns();
    }

    /** So many runs of it at once; {@code one} is what one run takes. */
    public boolean pushCopies(IPatternDetails pattern, KeyCounter[] one, int runs) {
        return machine().push(Ae2Grid.read(pattern), Ae2Provider.sum(one), runs);
    }

    @Nullable ICraftingMachine handed(@Nullable Direction side) {
        return level instanceof ServerLevel && machine().takesPatterns() ? new Handed(this) : null;
    }

    private record Handed(MachineEntity to) implements ICraftingMachine {
        @Override
        public PatternContainerGroup getCraftingMachineInfo() {
            return new PatternContainerGroup(AEItemKey.of(new net.minecraft.world.item.ItemStack(to.block)), to.block.getName(), List.of());
        }

        @Override
        public boolean pushPattern(IPatternDetails details, KeyCounter[] inputs, Direction back) {
            return to.machine().push(Ae2Grid.read(details), Ae2Provider.sum(inputs), 1);
        }

        /** Always: a provider told no here would put the things in as a pipe does. */
        @Override
        public boolean acceptsPlans() {
            return true;
        }
    }

    @Override
    public HostNode host(NetworkNode.Spec spec, NetworkHost host) {
        return join(new Ae2Host((ServerLevel) level, pos(), spec, host));
    }

    private <T extends Ae2Node> T join(T node) {
        node.node.setVisualRepresentation(block);
        nodes.add(node);
        node.join();
        return node;
    }

    @Override
    public @Nullable IGridNode getGridNode(Direction side) {
        for (Ae2Node node : nodes)
            if (node.spec.cables() && (node.spec.only() == null || Positions.toMc(node.spec.only()) == side))
                return node.node.getNode();
        return null;
    }

    @Override
    public AECableType getCableConnectionType(Direction side) {
        return AECableType.SMART;
    }

    // ── Site ──

    @Override
    public World world() {
        return Worlds.of((ServerLevel) level);
    }

    @Override
    public Pos pos() {
        return Positions.of(getBlockPos());
    }

    @Override
    public Face front() {
        return getBlockState().hasProperty(SpecBlock.FACING) ? Positions.of(getBlockState().getValue(SpecBlock.FACING)) : Face.NORTH;
    }

    @Override
    public void changed() {
        setChanged();
    }

    @Override
    public boolean isNear(net.minecraft.world.entity.player.Player player) {
        return !isRemoved() && level == player.level() && getBlockPos().distToCenterSqr(player.position()) <= 64;
    }

    @Override
    public net.minecraft.network.chat.Component title() {
        return getBlockState().getBlock().getName();
    }
}
